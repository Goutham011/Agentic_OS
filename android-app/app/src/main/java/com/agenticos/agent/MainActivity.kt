package com.agenticos.agent

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager
import com.agenticos.agent.core.api.ToolCall
import com.agenticos.agent.core.api.ToolResult
import com.agenticos.agent.service.AgentForegroundService
import com.agenticos.agent.utils.JsonProvider
import kotlinx.coroutines.launch
import kotlin.collections.buildList

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    companion object {
        private const val TAG = "MainActivity"
    }

    // Permission groups
    private val communicationPermissions =
        arrayOf(
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_SMS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
        )

    private val locationPermissions =
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION,
        )

    // Legacy storage permissions only mean anything on API < 33; on newer
    // devices they are auto-denied, so request them there only.
    private val mediaPermissions: Array<String> =
        buildList {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.MEDIA_CONTENT_CONTROL)
            }
        }.toTypedArray()

    private val systemPermissions =
        arrayOf(
            Manifest.permission.CHANGE_WIFI_STATE,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.BLUETOOTH_ADMIN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.ACCESS_NOTIFICATION_POLICY,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.CAMERA,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_CALENDAR,
            Manifest.permission.SCHEDULE_EXACT_ALARM,
            Manifest.permission.USE_EXACT_ALARM,
        )

    // All runtime permissions
    private val allRuntimePermissions = communicationPermissions + locationPermissions + mediaPermissions + systemPermissions

    // Permission request launchers
    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            updatePermissionStates()
        }

    // Special permission launchers
    private val accessibilityLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> updatePermissionStates() }
    private val notificationListenerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> updatePermissionStates() }
    private val usageStatsLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> updatePermissionStates() }
    private val overlayLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> updatePermissionStates() }
    private val exactAlarmLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { _ -> updatePermissionStates() }

    // UI State
    private var currentStep by mutableStateOf(0)
    private var permissionStates by mutableStateOf<Map<String, Boolean>>(emptyMap())
    private var isChecking by mutableStateOf(false)

    // Post-onboarding home screen state
    private var setupCompleted by mutableStateOf(false)
    private var agentStatus by mutableStateOf("idle")
    private var hotwordOn by mutableStateOf(false)
    private var lastResponse by mutableStateOf("")
    private var pendingToolCall by mutableStateOf<com.agenticos.agent.models.ToolCall?>(null)
    private var awaitingConfirmation by mutableStateOf(false)

    private val lbm by lazy { LocalBroadcastManager.getInstance(this) }

    // Receives status/response broadcasts from AgentForegroundService so the
    // home screen reflects what the background agent is doing.
    private val serviceStatusReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    AgentForegroundService.BROADCAST_STATUS -> {
                        val status = intent.getStringExtra(AgentForegroundService.EXTRA_STATUS) ?: "idle"
                        agentStatus = status
                        when (status) {
                            "hotword_enabled" -> hotwordOn = true
                            "hotword_disabled" -> hotwordOn = false
                        }
                    }
                    AgentForegroundService.BROADCAST_AGENT_RESPONSE -> {
                        lastResponse = intent.getStringExtra(AgentForegroundService.EXTRA_SPEAK_TEXT) ?: ""
                    }
                    AgentForegroundService.BROADCAST_TOOL_CALL -> {
                        val json = intent.getStringExtra(AgentForegroundService.EXTRA_TOOL_CALL)
                        if (!json.isNullOrBlank()) {
                            runCatching {
                                pendingToolCall = JsonProvider.json.decodeFromString(ToolCall.serializer(), json)
                                // requiresConfirmation is broadcast by the service alongside the tool call
                                awaitingConfirmation = intent.getBooleanExtra(AgentForegroundService.EXTRA_CONFIRM_REQUIRED, false)
                            }
                        }
                    }
                    AgentForegroundService.BROADCAST_TOOL_RESULT -> {
                        val json = intent.getStringExtra(AgentForegroundService.EXTRA_TOOL_RESULT)
                        if (!json.isNullOrBlank()) {
                            runCatching {
                                val result = JsonProvider.json.decodeFromString(ToolResult.serializer(), json)
                                lastResponse =
                                    if (result.success) {
                                        result.summary ?: "Done (${result.tool})"
                                    } else {
                                        "Failed: ${result.error ?: result.tool}"
                                    }
                            }
                        }
                    }
                }
            }
        }

    private val steps =
        listOf(
            OnboardingStep(
                0, "welcome", "Welcome",
                "Welcome to Agentic OS\nYour personal phone assistant that runs entirely on-device.\nLet's set up permissions so I can help you.",
                Icons.Default.Mic,
            ),
            OnboardingStep(
                1, "communication", "Communication",
                "Calls, SMS & Contacts\nSend texts, make calls, read messages, and auto-reply to missed calls.",
                Icons.Default.Phone,
            ),
            OnboardingStep(
                2, "location", "Location",
                "Location Triggers\nAutomate actions when you arrive at work, leave home, or enter geofences.",
                Icons.Default.LocationOn,
            ),
            OnboardingStep(
                3, "media", "Media & Files",
                "Photos, Music & Backups\nPlay music, backup photos automatically, and control media playback.",
                Icons.Default.Photo,
            ),
            OnboardingStep(
                4, "system", "System",
                "Alarms, WiFi, Bluetooth & More\nSet alarms, toggle system settings, get notifications, and use voice commands.",
                Icons.Default.Settings,
            ),
            OnboardingStep(
                5, "special", "Special Access",
                "Accessibility & Notifications\nRequired for screen reading, auto-reply, " +
                    "and notification monitoring.\nThese need manual enable in Settings.",
                Icons.Default.Lock,
            ),
            OnboardingStep(
                6, "ready", "Ready",
                "You're All Set!\nAgentic OS is ready.\nTap the mic button or say the wake word to start.",
                Icons.Default.CheckCircle,
            ),
        )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setupCompleted =
            getSharedPreferences("agentic_os", Context.MODE_PRIVATE)
                .getBoolean("setup_completed", false)

        val filter =
            IntentFilter().apply {
                addAction(AgentForegroundService.BROADCAST_STATUS)
                addAction(AgentForegroundService.BROADCAST_AGENT_RESPONSE)
                addAction(AgentForegroundService.BROADCAST_TOOL_RESULT)
            }
        lbm.registerReceiver(serviceStatusReceiver, filter)

        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(),
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                title = { Text(if (setupCompleted) "Agentic OS" else "Agentic OS Setup") },
                            )
                        },
                    ) { padding ->
                        if (setupCompleted) {
                            HomeAssistantScreen(
                                modifier = Modifier.padding(padding),
                                agentStatus = agentStatus,
                                hotwordOn = hotwordOn,
                                lastResponse = lastResponse,
                                awaitingConfirmation = awaitingConfirmation,
                                pendingToolCall = pendingToolCall,
                                onMic = { toggleListening() },
                                onToggleHotword = { sendServiceAction(AgentForegroundService.ACTION_TOGGLE_HOTWORD) },
                                onSendText = { text -> sendTextCommand(text) },
                                onStopService = { stopAssistantService() },
                                onRedoSetup = { resetSetup() },
                                onConfirm = { sendServiceAction(AgentForegroundService.ACTION_CONFIRM_TOOL) },
                                onDeny = { sendServiceAction(AgentForegroundService.ACTION_DENY_TOOL) },
                            )
                        } else {
                            OnboardingScreen(
                                modifier = Modifier.padding(padding),
                                currentStep = currentStep,
                                steps = steps,
                                permissionStates = permissionStates,
                                isChecking = isChecking,
                                onNext = { goToNextStep() },
                                onPrevious = { goToPreviousStep() },
                                onRequestPermissions = { requestRuntimePermissions() },
                                onOpenAccessibility = { openAccessibilitySettings() },
                                onOpenNotificationListener = { openNotificationListenerSettings() },
                                onOpenUsageStats = { openUsageStatsSettings() },
                                onOpenOverlay = { openOverlaySettings() },
                                onOpenExactAlarm = { openExactAlarmSettings() },
                                onStartAssistant = { startAssistant() },
                            )
                        }
                    }
                }
            }
        }

        updatePermissionStates()
    }

    private fun goToNextStep() {
        if (currentStep < steps.lastIndex) {
            currentStep++
            if (currentStep == 1) {
                requestRuntimePermissionsForGroup(communicationPermissions)
            } else if (currentStep == 2) {
                requestRuntimePermissionsForGroup(locationPermissions)
            } else if (currentStep == 3) {
                requestRuntimePermissionsForGroup(mediaPermissions)
            } else if (currentStep == 4) {
                requestRuntimePermissionsForGroup(systemPermissions)
            }
        }
    }

    private fun goToPreviousStep() {
        if (currentStep > 0) currentStep--
    }

    private fun requestRuntimePermissions() {
        val toRequest = allRuntimePermissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (toRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun requestRuntimePermissionsForGroup(perms: Array<String>) {
        val toRequest = perms.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (toRequest.isNotEmpty()) {
            requestPermissionsLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun openAccessibilitySettings() {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        accessibilityLauncher.launch(intent)
    }

    private fun openNotificationListenerSettings() {
        val intent = Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")
        notificationListenerLauncher.launch(intent)
    }

    private fun openUsageStatsSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        usageStatsLauncher.launch(intent)
    }

    private fun openOverlaySettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            overlayLauncher.launch(intent)
        }
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            exactAlarmLauncher.launch(intent)
        }
    }

    private fun updatePermissionStates() {
        val states = mutableMapOf<String, Boolean>()

        // Runtime permissions
        for (perm in allRuntimePermissions) {
            states[perm] = ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }

        // Special permissions
        states["accessibility"] = isAccessibilityServiceEnabled()
        states["notification_listener"] = isNotificationListenerEnabled()
        states["usage_stats"] = isUsageStatsEnabled()
        states["overlay"] = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(this) else true
        states["exact_alarm"] =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(android.app.AlarmManager::class.java)?.canScheduleExactAlarms() == true)
            } else {
                true
            }

        permissionStates = states
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityManager = getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        val services = accessibilityManager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
        return services.isNotEmpty() // Check if any accessibility service is enabled
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val nm = getSystemService(NotificationManager::class.java)
        // Check if this package is in the enabled notification listeners
        return try {
            // Try to use reflection for notificationListenerSettings since it might not be available in all build targets
            val settingsClass = Class.forName("android.app.NotificationManager\$NotificationListenerSettings")
            val method = nm!!.javaClass.getMethod("getNotificationListenerSettings")
            val settings = method.invoke(nm)
            val enabledField = settingsClass.getField("enabledNotificationListeners")
            val enabledListeners = enabledField.get(settings) as? String
            if (enabledListeners != null) {
                enabledListeners.split(":").contains(packageName) || enabledListeners.contains(packageName)
            } else {
                true // Assume enabled if we can't check
            }
        } catch (e: Exception) {
            true // Assume enabled if check fails
        }
    }

    private fun isUsageStatsEnabled(): Boolean {
        val appOps = getSystemService(android.app.AppOpsManager::class.java)
        val mode = appOps.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), packageName)
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    private fun startAssistant() {
        // Start the foreground service
        val intent = Intent(this, AgentForegroundService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }

        // Persist setup and switch to the assistant home screen instead of closing
        getSharedPreferences("agentic_os", Context.MODE_PRIVATE)
            .edit().putBoolean("setup_completed", true).apply()
        agentStatus = "starting"
        setupCompleted = true
    }

    private fun resetSetup() {
        getSharedPreferences("agentic_os", Context.MODE_PRIVATE)
            .edit().putBoolean("setup_completed", false).apply()
        setupCompleted = false
        currentStep = 0
    }

    private fun toggleListening() {
        sendServiceAction(
            if (agentStatus == "listening") {
                AgentForegroundService.ACTION_STOP_LISTENING
            } else {
                AgentForegroundService.ACTION_START_LISTENING
            },
        )
    }

    private fun sendServiceAction(action: String) {
        val intent =
            Intent(this, AgentForegroundService::class.java).apply {
                if (action.isNotEmpty()) setAction(action)
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
    }

    private fun sendTextCommand(text: String) {
        if (text.isBlank()) return
        val intent =
            Intent(this, AgentForegroundService::class.java)
                .setAction(AgentForegroundService.ACTION_SUBMIT_TEXT)
                .putExtra(AgentForegroundService.EXTRA_TEXT, text)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        lastResponse = ""
    }

    private fun stopAssistantService() {
        stopService(Intent(this, AgentForegroundService::class.java))
        agentStatus = "stopped"
        hotwordOn = false
    }

    override fun onDestroy() {
        runCatching { lbm.unregisterReceiver(serviceStatusReceiver) }
        super.onDestroy()
    }
}

// ===== DATA CLASS =====

data class OnboardingStep(
    val index: Int,
    val key: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
)

// ===== COMPOSABLES =====

@Composable
fun OnboardingScreen(
    modifier: Modifier,
    currentStep: Int,
    steps: List<OnboardingStep>,
    permissionStates: Map<String, Boolean>,
    isChecking: Boolean,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenUsageStats: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenExactAlarm: () -> Unit,
    onStartAssistant: () -> Unit,
) {
    val step = steps[currentStep]
    val scrollState = rememberScrollState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Progress indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            steps.forEachIndexed { index, s ->
                val isActive = index <= currentStep
                Box(
                    modifier =
                        Modifier
                            .size(40.dp)
                            .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    if (index < currentStep) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = color)
                    } else if (index == currentStep) {
                        Text("${index + 1}", color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    } else {
                        Text("${index + 1}", color = color, fontWeight = FontWeight.Normal, fontSize = 18.sp)
                    }
                }
            }
        }

        // Step content
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(step.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.padding(top = 16.dp))
                Text(step.title, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.padding(top = 8.dp))
                Text(step.description, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)

                // Permission checklist for steps 1-4
                if (step.index in 1..4) {
                    Spacer(modifier = Modifier.padding(top = 16.dp))
                    PermissionChecklist(
                        stepIndex = step.index,
                        permissionStates = permissionStates,
                        isChecking = isChecking,
                        onRequest = onRequestPermissions,
                    )
                }

                // Special permissions for step 5
                if (step.index == 5) {
                    Spacer(modifier = Modifier.padding(top = 16.dp))
                    SpecialPermissionChecklist(
                        permissionStates = permissionStates,
                        onOpenAccessibility = onOpenAccessibility,
                        onOpenNotificationListener = onOpenNotificationListener,
                        onOpenUsageStats = onOpenUsageStats,
                        onOpenOverlay = onOpenOverlay,
                        onOpenExactAlarm = onOpenExactAlarm,
                    )
                }
            }
        }

        // Navigation buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (currentStep > 0) {
                TextButton(onClick = onPrevious) { Text("Back") }
            } else {
                Box(modifier = Modifier.weight(1f))
            }

            if (currentStep < steps.lastIndex) {
                Button(onClick = onNext) {
                    Text(if (currentStep == steps.lastIndex - 1) "Finish" else "Next")
                }
            } else {
                Button(onClick = onStartAssistant) {
                    Text("Start Assistant")
                }
            }
        }
    }
}

@Composable
fun PermissionChecklist(
    stepIndex: Int,
    permissionStates: Map<String, Boolean>,
    isChecking: Boolean,
    onRequest: () -> Unit,
) {
    val perms =
        when (stepIndex) {
            1 ->
                arrayOf(
                    Manifest.permission.SEND_SMS to "Send SMS",
                    Manifest.permission.READ_SMS to "Read SMS",
                    Manifest.permission.CALL_PHONE to "Make Calls",
                    Manifest.permission.READ_CALL_LOG to "Read Call Log",
                    Manifest.permission.READ_CONTACTS to "Read Contacts",
                )
            2 ->
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION to "Precise Location",
                    Manifest.permission.ACCESS_BACKGROUND_LOCATION to "Background Location",
                )
            3 ->
                when {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ->
                        arrayOf(
                            Manifest.permission.READ_EXTERNAL_STORAGE to "Read Media",
                            Manifest.permission.MEDIA_CONTENT_CONTROL to "Control Media",
                        )
                    else ->
                        arrayOf(
                            Manifest.permission.MEDIA_CONTENT_CONTROL to "Control Media",
                        )
                }
            4 ->
                arrayOf(
                    Manifest.permission.CHANGE_WIFI_STATE to "Toggle WiFi",
                    Manifest.permission.ACCESS_WIFI_STATE to "WiFi State",
                    Manifest.permission.BLUETOOTH_ADMIN to "Bluetooth Admin",
                    Manifest.permission.BLUETOOTH_CONNECT to "Bluetooth Connect",
                    Manifest.permission.ACCESS_NOTIFICATION_POLICY to "Notification Policy",
                    Manifest.permission.RECORD_AUDIO to "Microphone",
                    Manifest.permission.SCHEDULE_EXACT_ALARM to "Exact Alarms",
                    Manifest.permission.POST_NOTIFICATIONS to "Send Notifications",
                )
            else -> emptyArray<Pair<String, String>>()
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        perms.forEach { (perm, label) ->
            val granted = permissionStates[perm] == true
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, fontSize = 14.sp)
                if (isChecking) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp))
                } else {
                    Checkbox(
                        checked = granted,
                        // Read-only; permission is requested via the button
                        onCheckedChange = null,
                        colors =
                            CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                            ),
                    )
                }
            }
        }

        if (perms.isNotEmpty()) {
            Button(onClick = onRequest, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(if (perms.any { permissionStates[it.first] != true }) "Grant Permissions" else "All Granted ✓")
            }
        }
    }
}

@Composable
fun SpecialPermissionChecklist(
    permissionStates: Map<String, Boolean>,
    onOpenAccessibility: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenUsageStats: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenExactAlarm: () -> Unit,
) {
    val items =
        listOf(
            SpecialItem("accessibility", "Accessibility Service", "Read screen & tap buttons", onOpenAccessibility),
            SpecialItem("notification_listener", "Notification Access", "Auto-reply to calls & read alerts", onOpenNotificationListener),
            SpecialItem("usage_stats", "Usage Stats", "Learn your app patterns", onOpenUsageStats),
            SpecialItem("overlay", "Display Over Apps", "Floating mic button", onOpenOverlay),
            SpecialItem("exact_alarm", "Exact Alarms", "Precise alarm timing", onOpenExactAlarm),
        )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { item ->
            val granted = permissionStates[item.key] == true
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor =
                            if (granted) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                    ),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(item.title, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                        Text(item.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (granted) {
                        Icon(Icons.Default.Check, contentDescription = "Granted", tint = MaterialTheme.colorScheme.primary)
                    } else {
                        Button(onClick = item.onClick) { Text("Enable") }
                    }
                }
            }
        }
    }
}

data class SpecialItem(
    val key: String,
    val title: String,
    val description: String,
    val onClick: () -> Unit,
)

/**
 * Post-onboarding home screen: the mic button, wake-word toggle, text command
 * input and live status the onboarding "ready" step promises the user.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAssistantScreen(
    modifier: Modifier,
    agentStatus: String,
    hotwordOn: Boolean,
    lastResponse: String,
    awaitingConfirmation: Boolean = false,
    pendingToolCall: com.agenticos.agent.models.ToolCall? = null,
    onMic: () -> Unit,
    onToggleHotword: () -> Unit,
    onSendText: (String) -> Unit,
    onStopService: () -> Unit,
    onRedoSetup: () -> Unit,
    onConfirm: () -> Unit = {},
    onDeny: () -> Unit = {},
) {
    var commandText by remember { mutableStateOf("") }

    val listening = agentStatus == "listening"

    // Confirmation dialog for tools requiring user approval
    if (awaitingConfirmation && pendingToolCall != null) {
        val toolName = pendingToolCall?.tool ?: "unknown"
        val confirmTooltip = "Tool: $toolName\nTap Confirm to execute."
        AlertDialog(
            onDismissRequest = onDeny,
            title = { Text("Confirm Action") },
            text = { Text(confirmTooltip) },
            confirmButton = {
                TextButton(onClick = onConfirm) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = onDeny) { Text("Cancel") }
            },
        )
    }
    val statusText =
        when (agentStatus) {
            "listening" -> "Listening… speak your command"
            "thinking" -> "Thinking…"
            "stopped" -> "Assistant stopped"
            "starting" -> "Starting the assistant…"
            "ready" -> "Ready — tap the mic or say the wake word"
            else -> "Connecting to the assistant…"
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            statusText,
            fontSize = 18.sp,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                onClick = onMic,
                shape = CircleShape,
                color = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(120.dp),
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Mic,
                        contentDescription = if (listening) "Stop listening" else "Start listening",
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(onClick = onToggleHotword, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Mic, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (hotwordOn) "Wake word: On" else "Wake word: Off")
            }
            OutlinedButton(onClick = onStopService, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Stop, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Stop")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = commandText,
                onValueChange = { commandText = it },
                placeholder = { Text("Type a command…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            FilledTonalButton(
                onClick = {
                    onSendText(commandText)
                    commandText = ""
                },
                enabled = commandText.isNotBlank(),
            ) {
                Text("Send")
            }
        }

        if (lastResponse.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Agent",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(lastResponse, fontSize = 15.sp)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onRedoSetup) { Text("Redo setup") }
        }
    }
}
