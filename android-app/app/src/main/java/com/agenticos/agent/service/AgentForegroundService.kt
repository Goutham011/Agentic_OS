package com.agenticos.agent.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.agenticos.agent.BuildConfig
import com.agenticos.agent.MainActivity
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.core.api.AgentEngine
import com.agenticos.agent.core.api.LLMManager
import com.agenticos.agent.core.api.ToolCall
import com.agenticos.agent.core.api.ToolResult
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.utils.JsonProvider
import com.agenticos.agent.voice.VoiceManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

@AndroidEntryPoint
class AgentForegroundService : Service() {
    companion object {
        private const val TAG = "AgentForegroundService"
        const val CHANNEL_ID = "agentic_os_channel"
        private const val DEFAULT_NOTIFICATION_ID = 1001
        const val ACTION_START_LISTENING = "com.agenticos.agent.START_LISTENING"
        const val ACTION_STOP_LISTENING = "com.agenticos.agent.STOP_LISTENING"
        const val ACTION_TOGGLE_HOTWORD = "com.agenticos.agent.TOGGLE_HOTWORD"
        const val ACTION_SUBMIT_TEXT = "com.agenticos.agent.SUBMIT_TEXT"
        const val ACTION_CONFIRM_TOOL = "com.agenticos.agent.CONFIRM_TOOL"
        const val ACTION_DENY_TOOL = "com.agenticos.agent.DENY_TOOL"
        const val EXTRA_TEXT = "text"

        // Broadcast actions
        const val BROADCAST_AGENT_RESPONSE = "com.agenticos.agent.AGENT_RESPONSE"
        const val BROADCAST_TOOL_CALL = "com.agenticos.agent.TOOL_CALL"
        const val BROADCAST_TOOL_RESULT = "com.agenticos.agent.TOOL_RESULT"
        const val BROADCAST_STATUS = "com.agenticos.agent.STATUS"
        const val EXTRA_SPEAK_TEXT = "speak_text"
        const val EXTRA_TOOL_CALL = "tool_call"
        const val EXTRA_TOOL_RESULT = "tool_result"
        const val EXTRA_CONFIRM_REQUIRED = "confirm_required"
        const val EXTRA_STATUS = "status"

        // Foreground service type names in the manifest ("microphone|dataSync")
        // are parsed by the platform into its own flag values; using the official
        // Service constants keeps code and manifest in lockstep.
        @Suppress("DEPRECATION")
        private val FGS_TYPES =
            android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
    }

    // Hilt-injected dependencies (ARC-2)
    @Inject lateinit var agentEngine: AgentEngine

    @Inject lateinit var voiceManager: VoiceManager

    @Inject lateinit var automationEngine: AutomationEngine

    // Database with Hilt fallback (never null - provider handles recovery)
    @Inject lateinit var database: AgenticDatabase

    @Inject lateinit var llmManager: LLMManager

    @Inject lateinit var toolRegistry: ToolRegistry

    // State - using AtomicBoolean for thread safety across coroutines
    private val isListening = AtomicBoolean(false)
    private val hotwordEnabled = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val commandChannel = kotlinx.coroutines.channels.Channel<String>(capacity = 10)
    private var isInitialized = false

    // Forwards notification listener events to automation rules.
    private val automationBroadcastReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    "com.agenticos.agent.NOTIFICATION_RECEIVED" -> {
                        val data =
                            mapOf(
                                "package" to (intent.getStringExtra("package") ?: ""),
                                "title" to (intent.getStringExtra("title") ?: ""),
                                "text" to (intent.getStringExtra("text") ?: ""),
                            )
                        automationEngine.triggerManually("NOTIFICATION", data)
                    }
                    "com.agenticos.agent.CALL_DETECTED" -> {
                        val number = intent.getStringExtra("phone_number") ?: ""
                        automationEngine.triggerManually("MISSED_CALL", mapOf("number" to number, "state" to "missed"))
                    }
                }
            }
        }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "AgentForegroundService created")

        try {
            // Create notification channel first
            createNotificationChannel()

            // Initialize components with error handling
            if (!initializeComponents()) {
                Log.e(TAG, "Failed to initialize components - service may not function properly")
                showErrorNotification("Agentic OS failed to start. Please restart the app.")
                runCatching { startForegroundWithNotification() }
                return
            }

            // Start agent loop
            startAgentLoop()

            // Start automation engine
            automationEngine.start()

            // Start foreground service
            startForegroundWithNotification()

            // Forward notification/call events from NotificationListenerServiceImpl
            // into the automation engine (missed-call auto-reply, NOTIFICATION triggers).
            val triggerFilter =
                IntentFilter().apply {
                    addAction("com.agenticos.agent.NOTIFICATION_RECEIVED")
                    addAction("com.agenticos.agent.CALL_DETECTED")
                }
            LocalBroadcastManager.getInstance(this).registerReceiver(automationBroadcastReceiver, triggerFilter)

            // Start wake word detection so the agent can be invoked from the
            // lock screen / background. No-op (with a log) if the Porcupine
            // access key is not configured or RECORD_AUDIO is missing.
            // DISABLED on emulator: sherpa-onnx native lib crashes (OOM/SIGSEGV).
            // Enable on real device by removing this condition.
            val isEmulator = Build.FINGERPRINT.contains("generic") || Build.FINGERPRINT.contains("emulator") ||
                Build.MODEL.contains("Emulator") || Build.MODEL.contains("Android SDK built for") ||
                Build.HARDWARE.contains("goldfish") || Build.HARDWARE.contains("ranchu")
            if (isEmulator) {
                Log.w(TAG, "Emulator detected (fingerprint=${Build.FINGERPRINT}, model=${Build.MODEL}, hardware=${Build.HARDWARE}) - skipping hotword detection")
            } else {
                startHotwordIfIdle()
            }

            isInitialized = true
            Log.d(TAG, "AgentForegroundService initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Uncaught exception in onCreate", e)
            showErrorNotification("Agentic OS crashed. Restart the app.")
            runCatching { startForegroundWithNotification() }
        }
    }

    private fun initializeComponents(): Boolean {
        try {
            // Database is injected via Hilt with fallback (never null)
            // No manual initialization needed (ARC-2)

            setupConversationChannel()

            return true
        } catch (e: Exception) {
            Log.e(TAG, "Component initialization failed", e)
            return false
        }
    }

    /** @deprecated Database recovery is now handled by Hilt provider fallback. */
    @Deprecated("Database recovery is now handled by Hilt provider fallback", ReplaceWith(""))
    private fun recoverDatabase(): Boolean = true

    private fun showErrorNotification(message: String) {
        try {
            val notification =
                NotificationCompat.Builder(this, CHANNEL_ID)
                    .setContentTitle("Agentic OS Error")
                    .setContentText(message)
                    .setSmallIcon(android.R.drawable.ic_dialog_alert)
                    .setAutoCancel(true)
                    .build()

            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(9999, notification)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to show error notification", e)
        }
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                startForeground(DEFAULT_NOTIFICATION_ID, notification, FGS_TYPES)
            } catch (e: SecurityException) {
                // Android 14+ blocks microphone-type FGS starts from the
                // background (boot receiver, package-replaced, no foreground
                // exemption). Fall back to dataSync-only, which is allowed in
                // the background; the full mic type resumes once the user
                // opens the app.
                Log.w(TAG, "Mic-type FGS start blocked in background; using dataSync fallback", e)
                startForeground(
                    DEFAULT_NOTIFICATION_ID,
                    notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
                )
            }
        } else {
            @Suppress("DEPRECATION")
            startForeground(DEFAULT_NOTIFICATION_ID, notification)
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        val action = intent?.action

        when (action) {
            ACTION_START_LISTENING -> startListening()
            ACTION_STOP_LISTENING -> stopListening()
            ACTION_TOGGLE_HOTWORD -> toggleHotword()
            ACTION_SUBMIT_TEXT -> {
                val text = intent?.getStringExtra(EXTRA_TEXT)
                if (!text.isNullOrBlank()) commandChannel.trySend(text)
            }
            ACTION_CONFIRM_TOOL -> handleConfirmTool()
            ACTION_DENY_TOOL -> handleDenyTool()
        }

        // Enter foreground; retry initialization if it previously failed
        if (!isInitialized) {
            startForegroundWithNotification()
            if (initializeComponents()) {
                startAgentLoop()
                automationEngine.start()
                startHotwordIfIdle()
                isInitialized = true
                Log.i(TAG, "AgentForegroundService recovered on start command")
            }
        }

        return START_STICKY
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // FIX #2: Changed from IMPORTANCE_LOW to IMPORTANCE_DEFAULT for better reliability
            // on Android 12+ devices with Doze/OEM restrictions
            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    "Agentic OS Assistant",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Keeps the assistant running in background"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val intent =
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        val pendingIntent =
            PendingIntent.getActivity(
                this, 0, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Agentic OS")
            .setContentText(if (isListening.get()) "Listening..." else "Ready")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation) // Replace with your icon
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_HIGH) // Changed from LOW to HIGH for better reliability
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .addAction(
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_pause,
                    "Stop Listening",
                    PendingIntent.getService(
                        this, 1,
                        Intent(this, AgentForegroundService::class.java).setAction(ACTION_STOP_LISTENING),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).build(),
            )
            .addAction(
                NotificationCompat.Action.Builder(
                    android.R.drawable.ic_media_play,
                    if (hotwordEnabled.get()) "Wake Word: On" else "Wake Word: Off",
                    PendingIntent.getService(
                        this, 2,
                        Intent(this, AgentForegroundService::class.java).setAction(ACTION_TOGGLE_HOTWORD),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                ).build(),
            )
            .build()
    }

    private fun updateNotification() {
        val notification = buildNotification()
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(DEFAULT_NOTIFICATION_ID, notification)
    }

    private fun startAgentLoop() {
        scope.launch {
            while (isActive) {
                try {
                    // Wait for command (voice or manual)
                    val command = commandChannel.receive()

                    if (command.isNotBlank()) {
                        processCommand(command)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Agent loop error", e)
                    delay(1000)
                }
            }
        }
    }

    private fun processCommand(userText: String) {
        scope.launch {
            try {
                // Broadcast status: thinking
                broadcastStatus("thinking")

                // Get context
                val screenContext = getScreenContext()
                val notifications = getRecentNotifications()

                // ARC-3: Delegate command processing to AgentEngine
                // (decouples service from business logic)
                val agentContext =
                    mapOf(
                        "userText" to userText,
                        "screen" to screenContext,
                        "notifications" to notifications,
                        "current_time" to SimpleDateFormat("HH:mm", Locale.US).format(Date()),
                        "battery_level" to getBatteryLevel(),
                    )
                val commandResult = agentEngine.processCommand(userText, agentContext)

                // SEC-2: debug-only diagnostics; stripped from release by R8.
                logInferenceDiagnostics(
                    screenContext = getScreenContext(),
                    notifications = getRecentNotifications(),
                    toolName = commandResult.toolCall?.tool,
                )

                when {
                    commandResult.requiresConfirmation -> {
                        val pendingCall = commandResult.toolCall ?: return@launch
                        broadcastToolCall(pendingCall, requiresConfirmation = true)
                        broadcastStatus("confirm_pending")
                        val speakText = commandResult.speak ?: "Please confirm this action"
                        voiceManager.speak(speakText)
                        broadcastAgentResponse(speakText)
                    }
                    commandResult.toolCall != null -> {
                        val executedCall = commandResult.toolCall!!
                        broadcastToolCall(executedCall, requiresConfirmation = false)
                        commandResult.result?.let { broadcastToolResult(it) }
                        val speakText =
                            commandResult.speak
                                ?: commandResult.result?.summary
                                ?: commandResult.result?.error
                                ?: "Done"
                        voiceManager.speak(speakText)
                        broadcastAgentResponse(speakText)
                    }
                    else -> {
                        val speakText = commandResult.speak ?: "I'm not sure how to help with that."
                        voiceManager.speak(speakText)
                        broadcastAgentResponse(speakText)

                        // Save conversation if database available
                        database?.let { db ->
                            saveConversation(userText, speakText, commandResult.toolCall)
                        }
                    }
                }

                broadcastStatus("ready")
            } catch (e: Exception) {
                Log.e(TAG, "Error processing command", e)
                voiceManager.speak("Sorry, I encountered an error.")
                broadcastStatus("ready")
            }
        }
    }

    private fun getScreenContext(): String {
        return "Screen content unavailable in background"
    }

    private fun getRecentNotifications(): String {
        // In production, query from automation engine's notification cache
        return "No recent notifications"
    }

    /**
     * SEC-2: debug-only diagnostic trace of the inference context. Gated at
     * compile time by [BuildConfig.IS_DEBUG], so R8 removes the whole branch
     * from release builds — no diagnostic data can leak in shipped APKs.
     */
    private fun logInferenceDiagnostics(
        screenContext: String,
        notifications: String,
        toolName: String?,
    ) {
        if (!BuildConfig.IS_DEBUG) return
        Log.d(
            TAG,
            "Inference context: screen=${screenContext.length}B notifications=${notifications.length}B -> tool=${toolName ?: "none"}",
        )
    }

    private fun getBatteryLevel(): Int {
        val intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra("level", -1) ?: -1
        val scale = intent?.getIntExtra("scale", -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100 / scale) else -1
    }

    // FIX #13: Use channel actor to serialize database operations
    private val conversationChannel = Channel<ConversationEntry>(capacity = 5)

    // Will be called after initialization
    private fun setupConversationChannel() {
        scope.launch {
            for (entry in conversationChannel) {
                try {
                    val db = database
                    if (db != null) {
                        val memory =
                            com.agenticos.agent.models.ConversationMemory(
                                userText = entry.userText,
                                agentResponse = entry.agentResponse,
                                toolCallsJson = entry.toolCall?.let { ToolCall.listToJson(listOf(it)) } ?: "[]",
                            )
                        db.conversationMemoryDao().insert(memory)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error saving conversation", e)
                }
            }
        }
    }

    private data class ConversationEntry(
        val userText: String,
        val agentResponse: String,
        val toolCall: ToolCall?,
    )

    private fun saveConversation(
        userText: String,
        agentResponse: String,
        toolCall: ToolCall?,
    ) {
        conversationChannel.trySend(ConversationEntry(userText, agentResponse, toolCall))
    }

    // ===== PUBLIC API =====

    fun startListening() {
        if (isListening.getAndSet(true)) return
        updateNotification()
        broadcastStatus("listening")

        scope.launch {
            val result = voiceManager.listenForCommand()
            if (result.startsWith("ERROR:")) {
                voiceManager.speak("Sorry, I couldn't hear that. Try again.")
            } else {
                commandChannel.trySend(result)
            }
            isListening.set(false)
            updateNotification()
        }
    }

    fun stopListening() {
        isListening.set(false)
        voiceManager.stopSpeaking()
        updateNotification()
        broadcastStatus("ready")
    }

    /** Start wake word detection if it is not already running. Idempotent. */
    private fun startHotwordIfIdle() {
        if (voiceManager.isHotwordActive()) {
            hotwordEnabled.set(true)
            return
        }
        // Must NOT run on main thread: copies model assets, initializes native lib, starts AudioRecord
        scope.launch(Dispatchers.IO) {
            val started =
                voiceManager.startHotwordDetection({ keywordName: String ->
                    scope.launch(Dispatchers.Default) {
                        startListening()
                    }
                }) { reason ->
                    Log.w(TAG, "Hotword detection unavailable: $reason")
                }
            hotwordEnabled.set(started)
            if (started) broadcastStatus("hotword_enabled")
        }
    }

    fun toggleHotword() {
        if (voiceManager.isHotwordActive()) {
            voiceManager.stopHotwordDetection()
            hotwordEnabled.set(false)
            broadcastStatus("hotword_disabled")
        } else {
            startHotwordIfIdle()
        }
    }

    fun submitTextCommand(text: String) {
        commandChannel.trySend(text)
    }

    private fun handleConfirmTool() {
        scope.launch {
            val result = agentEngine.confirmPending(confirmed = true)
            if (result.result != null) {
                broadcastToolResult(result.result!!)
            }
            val speakText = result.speak ?: "Done"
            voiceManager.speak(speakText)
            broadcastAgentResponse(speakText)
        }
        broadcastStatus("ready")
    }

    private fun handleDenyTool() {
        agentEngine.cancelPending()
        voiceManager.speak("Cancelled")
        broadcastAgentResponse("Cancelled")
        broadcastStatus("ready")
    }

    // ===== BROADCASTS =====

    private fun broadcastStatus(status: String) {
        val intent = Intent(BROADCAST_STATUS).putExtra(EXTRA_STATUS, status)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun broadcastAgentResponse(text: String) {
        val intent = Intent(BROADCAST_AGENT_RESPONSE).putExtra(EXTRA_SPEAK_TEXT, text)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun broadcastToolCall(
        call: ToolCall,
        requiresConfirmation: Boolean,
    ) {
        val intent =
            Intent(BROADCAST_TOOL_CALL)
                .putExtra(EXTRA_TOOL_CALL, ToolCall.toJson(call))
                .putExtra(EXTRA_CONFIRM_REQUIRED, requiresConfirmation)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    private fun broadcastToolResult(result: ToolResult) {
        val json = JsonProvider.json.encodeToString(ToolResult.serializer(), result)
        val intent = Intent(BROADCAST_TOOL_RESULT).putExtra(EXTRA_TOOL_RESULT, json)
        LocalBroadcastManager.getInstance(this).sendBroadcast(intent)
    }

    override fun onDestroy() {
        try {
            runCatching { LocalBroadcastManager.getInstance(this).unregisterReceiver(automationBroadcastReceiver) }
            scope.cancel()
            voiceManager.shutdown()
            automationEngine.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Error in onDestroy", e)
        }
        super.onDestroy()
        Log.d(TAG, "AgentForegroundService destroyed")
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
