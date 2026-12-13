package com.agenticos.agent.core.companion

import kotlinx.coroutines.flow.Flow

/**
 * Gateway interface for phone-side companion communication.
 *
 * The phone is the authoritative brain; this gateway handles
 * message routing to/from companion devices.
 */
interface CompanionGateway {
    /**
     * Register a companion device connection.
     * Returns the device ID if successful.
     */
    suspend fun registerDevice(device: CompanionDevice): String

    /**
     * Unregister a companion device.
     */
    suspend fun unregisterDevice(deviceId: String)

    /**
     * Send a message to a companion device.
     */
    suspend fun sendMessage(
        deviceId: String,
        payload: CompanionPayload,
    ): String

    /**
     * Flow of messages received from companion devices.
     */
    val incomingMessages: Flow<IncomingCompanionMessage>

    /**
     * Flow of device connection state changes.
     */
    val deviceStates: Flow<List<DeviceState>>

    /**
     * Get currently connected devices.
     */
    suspend fun getConnectedDevices(): List<CompanionDevice>

    /**
     * Check if a specific device is connected.
     */
    suspend fun isDeviceConnected(deviceId: String): Boolean

    /**
     * Handle a received message from a companion device.
     * Returns the acknowledgment message to send back.
     */
    suspend fun handleIncoming(message: CompanionMessage): CompanionMessage

    /**
     * Close the gateway and disconnect all devices.
     */
    suspend fun close()
}

/**
 * A message received from a companion device, with source metadata.
 */
data class IncomingCompanionMessage(
    val message: CompanionMessage,
    // "wear" or "desktop"
    val source: String,
)

/**
 * Current state of a companion device connection.
 */
data class DeviceState(
    val deviceId: String,
    val connected: Boolean,
    val lastHeartbeat: Long = 0L,
    val error: String? = null,
)
