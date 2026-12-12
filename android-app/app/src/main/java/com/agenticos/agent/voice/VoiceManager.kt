package com.agenticos.agent.voice

import ai.picovoice.porcupine.Porcupine
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import androidx.core.content.ContextCompat
import com.agenticos.agent.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale

class VoiceManager(private val context: Context) {
    companion object {
        private const val TAG = "VoiceManager"
        private const val TTS_READY_WAIT_MS = 5_000L
        private const val COMMAND_LISTEN_TIMEOUT_MS = 30_000L
    }

    @Volatile
    private var hotwordDetector: HotwordDetector? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var isListening = false
    private val ttsQueue = Channel<String>(capacity = 10)
    private val recognitionChannel = Channel<String>(capacity = 1)

    // TTS State
    private var ttsReady = false
    private var currentUtteranceId: String? = null

    // TTS processor coroutine scope for proper cleanup
    private var ttsProcessorJob: Job? = null
    private var _isTTSProcessorActive = false

    init {
        initTTS()
        initSpeechRecognizer()
        startTTSProcessor()
    }

    private fun initTTS() {
        tts =
            TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    val langResult = tts?.setLanguage(Locale.getDefault())
                    if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        // Fallback to US English
                        tts?.setLanguage(Locale.US)
                    }
                    // Set speech rate and pitch
                    tts?.setSpeechRate(1.0f)
                    tts?.setPitch(1.0f)
                }
            }

        tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String) {
                    currentUtteranceId = utteranceId
                }

                override fun onDone(utteranceId: String) {
                    if (utteranceId == currentUtteranceId) currentUtteranceId = null
                }

                override fun onError(utteranceId: String) {
                    if (utteranceId == currentUtteranceId) currentUtteranceId = null
                }
            },
        )
    }

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer?.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {}

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    recognitionChannel.trySend("ERROR:$error")
                }

                override fun onResults(results: android.os.Bundle?) {
                    isListening = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull() ?: ""
                    recognitionChannel.trySend(text)
                }

                override fun onPartialResults(partialResults: android.os.Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: android.os.Bundle?,
                ) {}
            },
        )
    }

    private fun startTTSProcessor() {
        _isTTSProcessorActive = true
        ttsProcessorJob =
            CoroutineScope(Dispatchers.IO).launch {
                for (text in ttsQueue) {
                    if (!isActive) break
                    val readyBy = System.currentTimeMillis() + TTS_READY_WAIT_MS
                    while (isActive && !ttsReady && System.currentTimeMillis() < readyBy) {
                        delay(50)
                    }
                    val engine = tts
                    if (engine != null && ttsReady) {
                        val utteranceId = "utterance_${System.currentTimeMillis()}"
                        val params =
                            android.os.Bundle().apply {
                                putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                            }
                        engine.speak(text, TextToSpeech.QUEUE_ADD, params, utteranceId)
                    }
                }
                _isTTSProcessorActive = false
            }
    }

    // ===== PUBLIC API =====

    /** Start listening for a single command (after hotword) */
    suspend fun listenForCommand(): String =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
            if (speechRecognizer == null) return@withContext "ERROR: SpeechRecognizer not available"

            val intent =
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Listening...")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500)
                }

            isListening = true
            speechRecognizer?.startListening(intent)

            return@withContext try {
                withTimeout(COMMAND_LISTEN_TIMEOUT_MS) {
                    recognitionChannel.receive()
                }
            } catch (e: TimeoutCancellationException) {
                "ERROR: Speech recognition timed out"
            } finally {
                isListening = false
            }
        }

    /**
     * Start Porcupine hotword detection.
     * Returns false and calls [onUnavailable] if unconfigured or lacking RECORD_AUDIO.
     */
    @Synchronized
    fun startHotwordDetection(
        onHotword: (String) -> Unit,
        onUnavailable: (String) -> Unit = {},
    ): Boolean {
        if (hotwordDetector != null) return true
        if (BuildConfig.PICOVOICE_ACCESS_KEY.isBlank()) {
            onUnavailable("Porcupine not configured: set PICOVOICE_ACCESS_KEY in gradle.properties")
            return false
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onUnavailable("RECORD_AUDIO permission not granted")
            return false
        }
        return try {
            val detector =
                HotwordDetector(
                    context = context,
                    accessKey = BuildConfig.PICOVOICE_ACCESS_KEY,
                    keywordName = BuildConfig.PICOVOICE_KEYWORD,
                    onHotword = onHotword,
                )
            detector.start()
            hotwordDetector = detector
            Log.d(TAG, "Hotword detection started")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start hotword detection", e)
            onUnavailable("Porcupine engine failed to start: ${e.message}")
            false
        }
    }

    /** Stop hotword detection. */
    @Synchronized
    fun stopHotwordDetection() {
        hotwordDetector?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                Log.e(TAG, "Error stopping hotword detection", e)
            }
        }
        hotwordDetector = null
    }

    /** Whether the Porcupine detector is currently running. */
    @Synchronized
    fun isHotwordActive(): Boolean = hotwordDetector != null

    /** Speak text (queued) */
    fun speak(text: String) {
        if (text.isNotBlank()) {
            ttsQueue.trySend(text)
        }
    }

    /** Interrupt current speech */
    fun stopSpeaking() {
        tts?.stop()
        currentUtteranceId = null
        // Clear queue
        while (!ttsQueue.isClosedForSend) {
            ttsQueue.tryReceive()?.let { /* discard */ } ?: break
        }
    }

    /** Check if currently speaking */
    fun isSpeaking(): Boolean = currentUtteranceId != null

    /** Set language */
    fun setLanguage(locale: Locale): Boolean {
        return tts?.setLanguage(locale) == TextToSpeech.SUCCESS
    }

    /** Set speech rate (0.5 - 2.0) */
    fun setSpeechRate(rate: Float) {
        tts?.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
    }

    /** Set pitch (0.5 - 2.0) */
    fun setPitch(pitch: Float) {
        tts?.setPitch(pitch.coerceIn(0.5f, 2.0f))
    }

    /** Shutdown */
    fun shutdown() {
        ttsProcessorJob?.cancel()
        ttsProcessorJob = null
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.shutdown()
        tts = null
        ttsQueue.close()
        recognitionChannel.close()
    }
}

/**
 * Porcupine-backed hotword detector owning AudioRecord and thread.
 */
private class HotwordDetector(
    context: Context,
    accessKey: String,
    private val keywordName: String,
    private val onHotword: (String) -> Unit,
) {
    private val porcupine: Porcupine =
        Porcupine.Builder()
            .setAccessKey(accessKey)
            .setKeyword(resolveKeyword(keywordName))
            .setSensitivity(0.6f)
            .build(context)

    private var audioRecord: AudioRecord? = null
    private var thread: Thread? = null

    @Volatile
    private var running = false

    private fun resolveKeyword(name: String): Porcupine.BuiltInKeyword =
        try {
            Porcupine.BuiltInKeyword.valueOf(name.trim().uppercase())
        } catch (e: Exception) {
            Porcupine.BuiltInKeyword.JARVIS
        }

    fun start() {
        val sampleRate = porcupine.sampleRate
        val frameLength = porcupine.frameLength
        val minBuffer =
            AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
        audioRecord =
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, frameLength * 4),
            ).apply { startRecording() }

        running = true
        thread =
            Thread({
                val pcm = ShortArray(frameLength)
                while (running) {
                    val read = audioRecord?.read(pcm, 0, pcm.size) ?: -1
                    if (read == pcm.size) {
                        try {
                            if (porcupine.process(pcm) >= 0) onHotword(keywordName)
                        } catch (e: Exception) {
                            break
                        }
                    }
                }
            }, "HotwordDetector").apply { start() }
    }

    fun stop() {
        running = false
        thread?.let {
            try {
                it.join(2_000)
            } catch (_: InterruptedException) {
            }
        }
        thread = null
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
        porcupine.delete()
    }
}
