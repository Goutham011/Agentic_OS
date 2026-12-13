package com.agenticos.agent.core.companion

import kotlinx.serialization.Serializable

/**
 * Represents a companion device (watch or desktop) connected to the phone.
 */
@Serializable
data class CompanionDevice(
    val id: String,
    val type: DeviceType,
    val name: String,
    val capabilities: Set<String> = emptySet(),
    val connected: Boolean = false,
)

enum class DeviceType {
    WEAR_OS,
    DESKTOP,
}

/**
 * Base message envelope for all companion communications.
 */
@Serializable
data class CompanionMessage(
    val id: String,
    val deviceId: String,
    val timestamp: Long,
    val payload: CompanionPayload,
)

/**
 * All possible payload types for companion messages.
 */
@Serializable
sealed interface CompanionPayload {
    @Serializable
    data class Command(val name: String, val args: Map<String, String>) : CompanionPayload

    @Serializable
    data class Notification(
        val appName: String,
        val title: String,
        val text: String,
        val timestamp: Long,
    ) : CompanionPayload

    @Serializable
    data class ClipboardSync(val text: String, val timestamp: Long) : CompanionPayload

    @Serializable
    data class MediaControl(
        val action: String,
        val query: String? = null,
    ) : CompanionPayload

    @Serializable
    data class VoiceInput(val text: String, val confidence: Float = 0.0f) : CompanionPayload

    @Serializable
    data class Status(val state: String, val detail: String? = null) : CompanionPayload

    @Serializable
    data class Heartbeat(val timestamp: Long) : CompanionPayload

    @Serializable
    data class Ack(val messageId: String, val success: Boolean, val error: String? = null) : CompanionPayload
}

/**
 * Protocol version for compatibility checking.
 */
const val COMPANION_PROTOCOL_VERSION = 1

/**
 * Message types that require acknowledgment.
 */
val ACK_REQUIRED_TYPES =
    setOf(
        CompanionPayload.Command::class.qualifiedName,
        CompanionPayload.MediaControl::class.qualifiedName,
    )

/**
 * Maximum allowed message size in bytes.
 */
const val MAX_MESSAGE_SIZE = 64 * 1024

/**
 * Heartbeat interval in milliseconds.
 */
const val HEARTBEAT_INTERVAL_MS = 30_000L

/**
 * Connection timeout in milliseconds.
 */
const val CONNECTION_TIMEOUT_MS = 10_000L
