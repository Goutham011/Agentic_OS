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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.agenticos.agent.ui.home.HomeAssistantScreen
import com.agenticos.agent.ui.onboarding.OnboardingScreen
import com.agenticos.agent.ui.onboarding.OnboardingStep
import com.agenticos.agent.ui.onboarding.OnboardingSteps
import com.agenticos.agent.ui.theme.AgenticTheme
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
            AgenticTheme {
                Scaffold(
                    topBar = {
                        if (setupCompleted) {
                            TopAppBar(
                                title = { Text("Agentic OS") },
                                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            )
                        } else {
                            TopAppBar(
                                title = { Text("Agentic OS Setup") },
                                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            )
                        }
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
                            steps = OnboardingSteps,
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

        updatePermissionStates()
    }

    private fun goToNextStep() {
        if (currentStep < OnboardingSteps.lastIndex) {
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