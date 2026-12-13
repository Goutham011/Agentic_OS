package com.agenticos.agent.companion

import android.content.Context
import android.util.Log
import com.agenticos.agent.core.api.AgentEngine
import com.agenticos.agent.core.companion.CompanionDevice
import com.agenticos.agent.core.companion.CompanionGateway
import com.agenticos.agent.core.companion.CompanionMessage
import com.agenticos.agent.core.companion.CompanionPayload
import com.agenticos.agent.core.companion.DeviceState
import com.agenticos.agent.core.companion.DeviceType
import com.agenticos.agent.core.companion.IncomingCompanionMessage
import com.agenticos.agent.core.companion.CONNECTION_TIMEOUT_MS
import com.agenticos.agent.core.companion.HEARTBEAT_INTERVAL_MS
import com.agenticos.agent.core.companion.MAX_MESSAGE_SIZE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Phone-side companion gateway.
 *
 * Handles communication with Wear OS watches and desktop companions.
 * The phone is the brain; this gateway routes commands and events.
 */
@Suppress("TooManyFunctions", "UnusedParameter")
class PhoneCompanionGateway(
    @Suppress("UnusedPrivateProperty") private val context: Context,
    private val agentEngine: AgentEngine,
) : CompanionGateway {
    @Suppress("UnusedPrivateProperty")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }

    // Device registry
    private val devices = ConcurrentHashMap<String, CompanionDevice>()
    private val messageIds = ConcurrentHashMap<String, Long>()

    // Flows
    private val _incomingMessages =
        MutableSharedFlow<IncomingCompanionMessage>(
            extraBufferCapacity = 128,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    private val _deviceStates = MutableStateFlow<List<DeviceState>>(emptyList())

    override val incomingMessages: Flow<IncomingCompanionMessage> = _incomingMessages.asSharedFlow()
    override val deviceStates: Flow<List<DeviceState>> = _deviceStates.asStateFlow()

    // Transports
    private val wearableTransport = WearableDataLayerTransport(context, scope)
    private val desktopTransport = DesktopWebSocketTransport(scope)

    // Background connection jobs
    private val connectionJobs = ConcurrentHashMap<String, Job>()

    init {
        // Heartbeat monitoring
        scope.launch {
            while (isActive) {
                checkHeartbeats()
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }

        // Listen for inbound Wear OS messages
        scope.launch {
            wearableTransport.incoming.collect { msg ->
                _incomingMessages.tryEmit(IncomingCompanionMessage(msg, "wear"))
            }
        }

        // Listen for inbound desktop messages
        scope.launch {
            desktopTransport.incoming.collect { msg ->
                _incomingMessages.tryEmit(IncomingCompanionMessage(msg, "desktop"))
            }
        }

        // Start Wear OS listener
        wearableTransport.startListening()
    }

    override suspend fun registerDevice(device: CompanionDevice): String {
        val deviceId = device.id.ifEmpty { UUID.randomUUID().toString() }
        devices[deviceId] = device.copy(id = deviceId, connected = true)
        updateDeviceState(deviceId, true, null)
        Log.d(TAG, "Registered ${device.type} device: $deviceId")
        return deviceId
    }

    override suspend fun unregisterDevice(deviceId: String) {
        devices.remove(deviceId)
        connectionJobs.remove(deviceId)?.cancel()
        updateDeviceState(deviceId, false, "Unregistered")
        Log.d(TAG, "Unregistered device: $deviceId")
    }

    override suspend fun sendMessage(
        deviceId: String,
        payload: CompanionPayload,
    ): String {
        val device =
            devices[deviceId]
                ?: return ""

        val messageId = UUID.randomUUID().toString()
        val message =
            CompanionMessage(
                id = messageId,
                deviceId = deviceId,
                timestamp = System.currentTimeMillis(),
                payload = payload,
            )

        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        if (encoded.length > MAX_MESSAGE_SIZE) return ""

        when (device.type) {
            DeviceType.WEAR_OS -> {
                wearableTransport.send(deviceId, message)
            }
            DeviceType.DESKTOP -> {
                desktopTransport.send(message)
            }
        }

        return messageId
    }

    override suspend fun getConnectedDevices(): List<CompanionDevice> {
        return devices.values.filter { it.connected }.toList()
    }

    override suspend fun isDeviceConnected(deviceId: String): Boolean {
        return devices[deviceId]?.connected == true
    }

    override suspend fun handleIncoming(message: CompanionMessage): CompanionMessage {
        val deviceId = message.deviceId
        val payload = message.payload

        val lastSeen = messageIds[message.id]
        if (lastSeen != null && System.currentTimeMillis() - lastSeen < 5000L) {
            return CompanionMessage(
                id = UUID.randomUUID().toString(),
                deviceId = deviceId,
                timestamp = System.currentTimeMillis(),
                payload = CompanionPayload.Ack(message.id, true),
            )
        }
        messageIds[message.id] = System.currentTimeMillis()

        val result =
            when (payload) {
                is CompanionPayload.Command -> handleCommand(payload)
                is CompanionPayload.Notification -> handleNotification(payload)
                is CompanionPayload.ClipboardSync -> handleClipboardSync(payload)
                is CompanionPayload.MediaControl -> handleMediaControl(payload)
                is CompanionPayload.VoiceInput -> handleVoiceInput(payload)
                is CompanionPayload.Status -> handleStatus(payload)
                is CompanionPayload.Heartbeat -> handleHeartbeat(deviceId, payload)
                is CompanionPayload.Ack -> handleAck(message)
            }

        val responseMessage =
            CompanionMessage(
                id = UUID.randomUUID().toString(),
                deviceId = deviceId,
                timestamp = System.currentTimeMillis(),
                payload = result,
            )

        when (devices[deviceId]?.type) {
            DeviceType.WEAR_OS -> wearableTransport.send(deviceId, responseMessage)
            DeviceType.DESKTOP -> desktopTransport.send(responseMessage)
            else -> {}
        }

        return responseMessage
    }

    override suspend fun close() {
        wearableTransport.stopListening()
        desktopTransport.disconnect()
        devices.keys.toList().forEach { unregisterDevice(it) }
        devices.clear()
    }

    // ===== Payload handlers =====

    private suspend fun handleCommand(cmd: CompanionPayload.Command): CompanionPayload {
        val commandText = cmd.name + " " + cmd.args.entries.joinToString(" ") { "${it.key}=${it.value}" }
        val result = agentEngine.processCommand(commandText, emptyMap())
        return CompanionPayload.Ack(cmd.name, result.success, result.result?.error)
    }

    private fun handleNotification(notif: CompanionPayload.Notification): CompanionPayload {
        return CompanionPayload.Ack(notif.toString(), true)
    }

    private fun handleClipboardSync(clip: CompanionPayload.ClipboardSync): CompanionPayload {
        return CompanionPayload.Ack(clip.toString(), true)
    }

    private suspend fun handleMediaControl(media: CompanionPayload.MediaControl): CompanionPayload {
        val commandText =
            when (media.action) {
                "play" -> "play_media ${media.query ?: ""}"
                "pause" -> "pause_media"
                "next" -> "next_track"
                "previous" -> "previous_track"
                else -> "media_control ${media.action}"
            }
        val result = agentEngine.processCommand(commandText, emptyMap())
        return CompanionPayload.Ack(media.action, result.success, result.result?.error)
    }

    private suspend fun handleVoiceInput(voice: CompanionPayload.VoiceInput): CompanionPayload {
        val result = agentEngine.processCommand(voice.text, emptyMap())
        return CompanionPayload.Ack(voice.text, result.success, result.result?.error)
    }

    private fun handleStatus(status: CompanionPayload.Status): CompanionPayload {
        return CompanionPayload.Ack(status.state, true)
    }

    private fun handleHeartbeat(
        deviceId: String,
        _heartbeat: CompanionPayload.Heartbeat,
    ): CompanionPayload {
        updateDeviceState(deviceId, true, null)
        return CompanionPayload.Heartbeat(System.currentTimeMillis())
    }

    private fun handleAck(message: CompanionMessage): CompanionPayload {
        val ack = (message.payload as CompanionPayload.Ack)
        return CompanionPayload.Ack(ack.messageId, true)
    }

    // ===== Heartbeat monitoring =====

    private fun checkHeartbeats() {
        val now = System.currentTimeMillis()
        devices.values.forEach { device ->
            if (device.connected) {
                val lastHeartbeat = messageIds[device.id] ?: 0L
                if (now - lastHeartbeat > CONNECTION_TIMEOUT_MS * 6) {
                    devices[device.id] = device.copy(connected = false)
                    updateDeviceState(device.id, false, "Connection timeout")
                    Log.w(TAG, "Device ${device.id} timed out")
                }
            }
        }
    }

    private fun updateDeviceState(
        deviceId: String,
        connected: Boolean,
        error: String?,
    ) {
        val current = _deviceStates.value
        val newState =
            current.find { it.deviceId == deviceId }?.copy(
                connected = connected,
                lastHeartbeat = System.currentTimeMillis(),
                error = error,
            ) ?: DeviceState(deviceId, connected, System.currentTimeMillis(), error)
        _deviceStates.value = current.filterNot { it.deviceId == deviceId } + newState
    }

    companion object {
        private const val TAG = "PhoneCompanionGateway"
        val serializer = CompanionMessage.serializer()
    }
}
