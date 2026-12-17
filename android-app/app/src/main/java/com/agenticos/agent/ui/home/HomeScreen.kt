package com.agenticos.agent.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agenticos.agent.core.api.ToolCall
import com.agenticos.agent.ui.theme.AgenticColors
import com.agenticos.agent.ui.theme.AgenticTextStyles
import com.agenticos.agent.ui.theme.AgenticTheme
import com.agenticos.agent.ui.theme.GlassSurface
import com.agenticos.agent.ui.theme.GradientBackground

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAssistantScreen(
    modifier: Modifier,
    agentStatus: String,
    hotwordOn: Boolean,
    lastResponse: String,
    awaitingConfirmation: Boolean = false,
    pendingToolCall: ToolCall? = null,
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
    val thinking = agentStatus == "thinking"
    val starting = agentStatus == "starting"

    val micColor = when {
        listening -> AgenticColors.StatusListening
        thinking -> AgenticColors.StatusThinking
        starting -> AgenticColors.StatusThinking
        agentStatus == "error" -> AgenticColors.StatusError
        else -> AgenticColors.StatusIdle
    }

    val statusText = when {
        listening -> "Listening… speak your command"
        thinking -> "Thinking…"
        starting -> "Starting the assistant…"
        agentStatus == "stopped" -> "Assistant stopped"
        agentStatus == "ready" -> "Ready — tap the mic or say the wake word"
        agentStatus == "error" -> "Connection error. Tap to retry."
        else -> "Connecting…"
    }

    if (awaitingConfirmation && pendingToolCall != null) {
        val toolName = pendingToolCall?.tool ?: "unknown"
        AlertDialog(
            onDismissRequest = onDeny,
            title = { Text("Confirm Action", style = MaterialTheme.typography.titleLarge) },
            text = { Text("Tool: $toolName\nTap Confirm to execute.", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(onClick = onConfirm, colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = AgenticColors.GradientStart,
                    contentColor = Color.White,
                )) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = onDeny) { Text("Cancel") }
            },
        )
    }

    GradientBackground(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Status indicator
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(shape = CircleShape, color = micColor, modifier = Modifier.size(10.dp)) {}
                }
                Text(
                    text = statusText,
                    style = AgenticTextStyles.StatusText,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }

            // Main Mic Button
            Surface(
                onClick = onMic,
                shape = CircleShape,
                color = micColor,
                modifier = Modifier.size(140.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = if (listening) "Stop listening" else "Start listening",
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }

            // Control row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleHotword,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(
                        imageVector = if (hotwordOn) Icons.Default.Mic else Icons.Default.MicOff,
                        contentDescription = null,
                        tint = if (hotwordOn) AgenticColors.GradientStart else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (hotwordOn) "Wake Word: On" else "Wake Word: Off")
                }

                OutlinedButton(
                    onClick = onStopService,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Stop")
                }
            }

            // Text command input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = { Text("Type a command…", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors = TextFieldDefaults.outlinedTextFieldColors(
                        focusedBorderColor = AgenticColors.GradientStart,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        cursorColor = AgenticColors.GradientStart,
                    ),
                )
                FilledTonalButton(
                    onClick = {
                        onSendText(commandText)
                        commandText = ""
                    },
                    enabled = commandText.isNotBlank(),
                    shape = MaterialTheme.shapes.small,
                    colors = androidx.compose.material3.ButtonDefaults.filledTonalButtonColors(
                        containerColor = AgenticColors.GradientStart,
                        contentColor = Color.White,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                    ),
                ) {
                    Icon(Icons.Default.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send")
                }
            }

            // Last response card
            if (lastResponse.isNotBlank()) {
                GlassSurface(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Agent",
                                style = AgenticTextStyles.PermissionLabel,
                                color = AgenticColors.GradientStart,
                            )
                            Text(
                                text = "Tap to copy",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        Text(
                            text = lastResponse,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            // Redo setup button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRedoSetup) {
                    Text("Redo Setup")
                }
            }
        }
    }
}