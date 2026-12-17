package com.agenticos.agent.voice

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
import android.os.Looper
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

class VoiceManager(private val context: Context) {
    companion object {
        private const val TAG = "VoiceManager"
        private const val TTS_READY_WAIT_MS = 5_000L
        private const val COMMAND_LISTEN_TIMEOUT_MS = 30_000L
        private const val SAMPLE_RATE = 16000
        private const val FEATURE_DIM = 80
    }

    @Volatile
    private var hotwordDetector: HotwordDetector? = null

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    @Volatile
    private var isListening = false
    private val ttsQueue = Channel<String>(capacity = 10)
    private val recognitionChannel = Channel<String>(capacity = 1)

    // TTS State
    private var ttsReady = false
    private var currentUtteranceId: String? = null

    // TTS processor coroutine scope for proper cleanup
    private var ttsProcessorJob: Job? = null

    init {
        initTTS()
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
                } else {
                    Log.w(TAG, "TTS initialization failed")
                }
            }

        tts?.setOnUtteranceProgressListener(TtsProgressListener())
    }

    /**
     * TTS progress listener. Uses the deprecated String-based UtteranceProgressListener API
     * (required on pre-Android 14 devices) and tracks utterance state.
     */
    @Suppress("DEPRECATION")
    private inner class TtsProgressListener : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) {
            currentUtteranceId = utteranceId
        }

        override fun onDone(utteranceId: String) {
            if (utteranceId == currentUtteranceId) currentUtteranceId = null
        }

        override fun onError(utteranceId: String) {
            if (utteranceId == currentUtteranceId) currentUtteranceId = null
        }
    }

    private fun initSpeechRecognizer() {
        if (speechRecognizer != null) return // already initialized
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

    private fun ensureSpeechRecognizerInitialized() {
        // Must be called on main thread
        if (Looper.myLooper() != Looper.getMainLooper()) {
            throw IllegalStateException("SpeechRecognizer must be initialized on the main thread")
        }
        initSpeechRecognizer()
    }

    private fun startTTSProcessor() {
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
                    } else if (!isActive) {
                        // TTS not ready but coroutine cancelled, skip
                        break
                    }
                }
            }
    }

    // ===== PUBLIC API =====

    /** Start listening for a single command (after hotword) */
    suspend fun listenForCommand(): String {
        // SpeechRecognizer must be initialized on the main thread
        withContext(Dispatchers.Main) {
            ensureSpeechRecognizerInitialized()
        }

        if (speechRecognizer == null) return "ERROR: SpeechRecognizer not available"

        // Drain any stale messages from previous sessions
        while (recognitionChannel.tryReceive().isSuccess) { /* discard */ }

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

        return try {
            withTimeout(COMMAND_LISTEN_TIMEOUT_MS) {
                recognitionChannel.receive()
            }
        } catch (e: TimeoutCancellationException) {
            speechRecognizer?.stopListening()
            "ERROR: Speech recognition timed out"
        } finally {
            isListening = false
            speechRecognizer?.stopListening()
        }
    }

    /**
     * Start sherpa-onnx keyword detection.
     * Returns false and calls [onUnavailable] if lacking RECORD_AUDIO.
     * Note: This initialization copies model files to internal storage and creates the native
     * KeywordSpotter instance. Call from a background thread to avoid UI jank.
     */
    @Synchronized
    fun startHotwordDetection(
        onHotword: (String) -> Unit,
        onUnavailable: (String) -> Unit = {},
    ): Boolean {
        if (hotwordDetector != null) return true
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onUnavailable("RECORD_AUDIO permission not granted")
            return false
        }
        return try {
            val detector = HotwordDetector(
                context = context,
                sampleRate = SAMPLE_RATE,
                featureDim = FEATURE_DIM,
                tag = TAG,
                onHotword = onHotword,
            )
            detector.start()
            hotwordDetector = detector
            Log.d(TAG, "Hotword detection started (sherpa-onnx)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start hotword detection", e)
            onUnavailable("sherpa-onnx engine failed to start: ${e.message}")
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

    /** Whether the sherpa-onnx detector is currently running. */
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
        // Note: TextToSpeech.stop() stops current utterance; it doesn't have a flush() method
        currentUtteranceId = null
        // Clear queue by draining all items
        while (true) {
            val result = ttsQueue.tryReceive()
            if (result.isFailure) break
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

    /** Shutdown - releases all resources including hotword detector */
    fun shutdown() {
        stopHotwordDetection()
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
 * sherpa-onnx backed keyword spotter owning AudioRecord and thread.
 * Uses file-based model loading (copies assets to internal storage).
 */
private class HotwordDetector(
    context: Context,
    private val sampleRate: Int,
    private val featureDim: Int,
    private val tag: String,
    private val onHotword: (String) -> Unit,
) {
    private val keywordSpotter: KeywordSpotter
    private var audioRecord: AudioRecord? = null
    private var thread: Thread? = null
    private var stream: OnlineStream? = null

    @Volatile
    private var running = false

    init {
        // Copy model files from assets to filesDir for sherpa-onnx file-based loading
        val filesDir = context.filesDir
        val encoderFile = copyAssetToFile(context, "encoder.onnx", File(filesDir, "encoder.onnx"))
        val decoderFile = copyAssetToFile(context, "decoder.onnx", File(filesDir, "decoder.onnx"))
        val joinerFile = copyAssetToFile(context, "joiner.onnx", File(filesDir, "joiner.onnx"))
        val tokensFile = copyAssetToFile(context, "tokens.txt", File(filesDir, "tokens.txt"))
        val keywordsFile = copyAssetToFile(context, "keywords.txt", File(filesDir, "keywords.txt"))

        val config = KeywordSpotterConfig(
            featConfig = com.k2fsa.sherpa.onnx.FeatureConfig(sampleRate = sampleRate, featureDim = featureDim),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = encoderFile.absolutePath,
                    decoder = decoderFile.absolutePath,
                    joiner = joinerFile.absolutePath,
                ),
                tokens = tokensFile.absolutePath,
                numThreads = 1,
                provider = "cpu",
                modelType = "zipformer",
            ),
            maxActivePaths = 4,
            keywordsFile = keywordsFile.absolutePath,
            keywordsScore = 1.0f,
            keywordsThreshold = 0.25f,
            numTrailingBlanks = 1,
        )

        // Use file-based constructor (not assetManager, since we use absolute paths)
        keywordSpotter = KeywordSpotter(config = config)
    }

    private fun copyAssetToFile(context: Context, assetName: String, destFile: File): File {
        // Use atomic write: write to temp file then rename for crash safety
        if (destFile.exists()) return destFile
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        context.assets.open(assetName).use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        }
        if (tempFile.renameTo(destFile)) {
            return destFile
        }
        throw IllegalStateException("Failed to commit $tempFile to $destFile")
    }

    fun start() {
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
                maxOf(minBuffer, 512),
            ).apply { startRecording() }

        stream = keywordSpotter.createStream()

        running = true
        thread =
            Thread({
                val buffer = ShortArray(512)
                while (running) {
                    val read = audioRecord?.read(buffer, 0, buffer.size) ?: -1
                    if (read == buffer.size) {
                        val floatBuffer = buffer.map { it.toFloat() / 32768.0f }.toFloatArray()
                        // API: acceptWaveform(samples: FloatArray, sampleRate: Int)
                        stream?.acceptWaveform(floatBuffer, sampleRate)

                        while (keywordSpotter.isReady(stream!!)) {
                            keywordSpotter.decode(stream!!)
                        }

                        val result = keywordSpotter.getResult(stream!!)
                        // result is KeywordSpotterResult(keyword: String, ...)
                        val keyword = result.keyword
                        if (keyword.isNotEmpty()) {
                            onHotword(keyword)
                            keywordSpotter.reset(stream!!)
                        }
                    } else if (read < 0) {
                        // Audio read error, stop the thread
                        Log.w(tag, "Audio read error: $read")
                        break
                    }
                }
            }, "SherpaKwsDetector").apply { start() }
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
        audioRecord?.apply {
            try {
                stop()
                release()
            } catch (_: Exception) {
            }
        }
        audioRecord = null
        stream?.release()
        stream = null
        keywordSpotter.release()
    }
}