package com.agenticos.agent.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agenticos.agent.ui.theme.AgenticColors
import com.agenticos.agent.ui.theme.AgenticTextStyles
import com.agenticos.agent.ui.theme.AgenticTheme
import com.agenticos.agent.ui.theme.CustomShapes
import com.agenticos.agent.ui.theme.GradientBackground
import com.agenticos.agent.ui.theme.GlassSurface

// ===== ONBOARDING DATA =====
data class OnboardingStep(
    val index: Int,
    val key: String,
    val title: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accentColor: Color,
)

val OnboardingSteps = listOf(
    OnboardingStep(
        0, "welcome", "Welcome to Agentic OS",
        "Your personal phone assistant that runs entirely on-device.\nPrivate. Fast. No cloud required.",
        Icons.Default.Mic, AgenticColors.GradientStart
    ),
    OnboardingStep(
        1, "communication", "Communication",
        "Calls, SMS & Contacts\nSend texts, make calls, read messages, and auto-reply to missed calls.",
        Icons.Default.Phone, AgenticColors.GradientStart
    ),
    OnboardingStep(
        2, "location", "Location",
        "Location Triggers\nAutomate actions when you arrive at work, leave home, or enter geofences.",
        Icons.Default.LocationOn, AgenticColors.GradientAccentStart
    ),
    OnboardingStep(
        3, "media", "Media & Files",
        "Photos, Music & Backups\nPlay music, backup photos automatically, and control media playback.",
        Icons.Default.Photo, AgenticColors.GradientAccentStart
    ),
    OnboardingStep(
        4, "system", "System Controls",
        "Alarms, WiFi, Bluetooth & More\nSet alarms, toggle system settings, get notifications, and use voice commands.",
        Icons.Default.Settings, AgenticColors.GradientStart
    ),
    OnboardingStep(
        5, "special", "Special Access",
        "Accessibility & Notifications\nRequired for screen reading, auto-reply, and notification monitoring.\nThese need manual enable in Settings.",
        Icons.Default.Lock, AgenticColors.GradientAccentStart
    ),
    OnboardingStep(
        6, "ready", "You're All Set!",
        "Agentic OS is ready.\nTap the mic button or say the wake word to start.",
        Icons.Default.CheckCircle, AgenticColors.StatusReady
    ),
)

// ===== ONBOARDING SCREEN =====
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

    GradientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(step.accentColor.copy(alpha = 0.03f))
            .verticalScroll(scrollState)
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Progress indicator
            ProgressIndicator(
                currentStep = currentStep,
                totalSteps = steps.size,
            )

            // Step content card
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                content = {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Icon
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .align(Alignment.CenterHorizontally),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = step.accentColor.copy(alpha = 0.15f),
                                modifier = Modifier.size(100.dp),
                            ) {
                                Icon(
                                    imageVector = step.icon,
                                    contentDescription = null,
                                    tint = step.accentColor,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Text(
                            text = step.title,
                            style = AgenticTextStyles.StepTitle,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = step.description,
                            style = AgenticTextStyles.StepDescription,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        // Permission checklist for steps 1-4
                        if (step.index in 1..4) {
                            Spacer(modifier = Modifier.height(24.dp))
                            PermissionChecklist(
                                stepIndex = step.index,
                                permissionStates = permissionStates,
                                isChecking = isChecking,
                                onRequest = onRequestPermissions,
                                accentColor = step.accentColor,
                            )
                        }

                        // Special permissions for step 5
                        if (step.index == 5) {
                            Spacer(modifier = Modifier.height(24.dp))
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
            )

            // Navigation buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (currentStep > 0) {
                    OutlinedButton(
                        onClick = onPrevious,
                        modifier = Modifier.padding(start = 8.dp),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Back")
                    }
                } else {
                    Box(modifier = Modifier.weight(1f).padding(start = 8.dp))
                }

                if (currentStep < steps.lastIndex) {
                    Button(
                        onClick = onNext,
                        modifier = Modifier.padding(end = 8.dp).fillMaxWidth(0.5f),
                        shape = MaterialTheme.shapes.small,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = step.accentColor,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(if (currentStep == steps.lastIndex - 1) "Get Started" else "Continue")
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(Icons.Default.ArrowForward, contentDescription = null)
                    }
                } else {
                    Button(
                        onClick = onStartAssistant,
                        modifier = Modifier.padding(end = 8.dp).fillMaxWidth(0.5f),
                        shape = MaterialTheme.shapes.small,
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = AgenticColors.StatusReady,
                            contentColor = Color.White,
                        ),
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Assistant")
                    }
                }
            }
        }
    }
}

// ===== PROGRESS INDICATOR =====
@Composable
fun ProgressIndicator(
    currentStep: Int,
    totalSteps: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (0 until totalSteps).forEach { index ->
            val isActive = index <= currentStep
            val isCompleted = index < currentStep
            val progress = if (isCompleted) 1f else if (isActive && index == currentStep) 0.5f else 0f

            val color = if (isCompleted || isActive) AgenticColors.GradientStart else MaterialTheme.colorScheme.outlineVariant

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .width((progress * 100).dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(color, MaterialTheme.shapes.extraSmall),
                    )
                }
            }

            // Step number circle
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isCompleted || isActive) color else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(32.dp),
                ) {
                    if (isCompleted) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            "${index + 1}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.W600,
                            color = if (isActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ===== PERMISSION CHECKLIST =====
@Composable
fun PermissionChecklist(
    stepIndex: Int,
    permissionStates: Map<String, Boolean>,
    isChecking: Boolean,
    onRequest: () -> Unit,
    accentColor: Color,
) {
    val perms = when (stepIndex) {
        1 -> arrayOf(
            Manifest.permission.SEND_SMS to "Send SMS",
            Manifest.permission.READ_SMS to "Read SMS",
            Manifest.permission.CALL_PHONE to "Make Calls",
            Manifest.permission.READ_CALL_LOG to "Read Call Log",
            Manifest.permission.READ_CONTACTS to "Read Contacts",
        )
        2 -> arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION to "Precise Location",
            Manifest.permission.ACCESS_BACKGROUND_LOCATION to "Background Location",
        )
        3 -> when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE to "Read Media",
                Manifest.permission.MEDIA_CONTENT_CONTROL to "Control Media",
            )
            else -> arrayOf(
                Manifest.permission.MEDIA_CONTENT_CONTROL to "Control Media",
            )
        }
        4 -> arrayOf(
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        perms.forEach { (perm, label) ->
            val granted = permissionStates[perm] == true

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = AgenticTextStyles.PermissionLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = accentColor,
                        strokeWidth = 3.dp,
                    )
                } else {
                    Box(
                        modifier = Modifier.size(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Checkbox(
                            checked = granted,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = accentColor,
                                uncheckedColor = MaterialTheme.colorScheme.outline,
                                checkmarkColor = Color.White,
                            ),
                        )
                    }
                }
            }
        }

        if (perms.isNotEmpty()) {
            val allGranted = perms.all { permissionStates[it.first] == true }

            Button(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                shape = MaterialTheme.shapes.small,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = if (allGranted) accentColor.copy(alpha = 0.1f) else accentColor,
                    contentColor = if (allGranted) accentColor else Color.White,
                ),
                enabled = !allGranted || !isChecking,
            ) {
                Text(
                    if (isChecking) "Checking..." else if (allGranted) "All Granted ✓" else "Grant Permissions"
                )
            }
        }
    }
}

// ===== SPECIAL PERMISSION CHECKLIST =====
@Composable
fun SpecialPermissionChecklist(
    permissionStates: Map<String, Boolean>,
    onOpenAccessibility: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenUsageStats: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenExactAlarm: () -> Unit,
) {
    data class SpecialItem(
        val key: String,
        val title: String,
        val description: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector,
        val onClick: () -> Unit,
    )

    val items = listOf(
        SpecialItem("accessibility", "Accessibility Service", "Read screen & automate taps", Icons.Default.Check, onOpenAccessibility),
        SpecialItem("notification_listener", "Notification Access", "Auto-reply to calls & read alerts", Icons.Default.Check, onOpenNotificationListener),
        SpecialItem("usage_stats", "Usage Stats", "Learn your app patterns", Icons.Default.Check, onOpenUsageStats),
        SpecialItem("overlay", "Display Over Apps", "Floating mic button", Icons.Default.Check, onOpenOverlay),
        SpecialItem("exact_alarm", "Exact Alarms", "Precise alarm timing", Icons.Default.Check, onOpenExactAlarm),
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items.forEach { item ->
            val granted = permissionStates[item.key] == true
            val bgColor = if (granted) AgenticColors.GradientStart.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest
            val borderColor = if (granted) AgenticColors.GradientStart else MaterialTheme.colorScheme.outlineVariant

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = bgColor,
                ),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, borderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = if (granted) 2.dp else 0.dp),
                shape = MaterialTheme.shapes.medium,
            ) {
                Row(
                    modifier = Modifier.padding(20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (granted) AgenticColors.GradientStart.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.size(44.dp),
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (granted) AgenticColors.GradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Column {
                            Text(
                                text = item.title,
                                style = AgenticTextStyles.PermissionLabel,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = item.description,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            )
                        }
                    }

                    if (granted) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Granted",
                            tint = AgenticColors.GradientStart,
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        OutlinedButton(
                            onClick = item.onClick,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }
        }
    }
}