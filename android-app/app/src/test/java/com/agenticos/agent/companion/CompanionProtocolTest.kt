package com.agenticos.agent.companion

import com.agenticos.agent.core.companion.CompanionDevice
import com.agenticos.agent.core.companion.CompanionMessage
import com.agenticos.agent.core.companion.CompanionPayload
import com.agenticos.agent.core.companion.DeviceType
import com.agenticos.agent.core.companion.MAX_MESSAGE_SIZE
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Protocol serialization round-trip tests for companion messages.
 * Validates the wire format shared by phone, Wear OS and desktop nodes.
 */
class CompanionProtocolTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testCommandPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m1",
                deviceId = "watch-1",
                timestamp = 1234L,
                payload = CompanionPayload.Command("open_app", mapOf("app" to "spotify")),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testNotificationPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m2",
                deviceId = "desktop-1",
                timestamp = 5678L,
                payload = CompanionPayload.Notification("WhatsApp", "Hi", "Hello there", 91011L),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testVoiceInputPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m3",
                deviceId = "watch-1",
                timestamp = 1111L,
                payload = CompanionPayload.VoiceInput("play music", 0.95f),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testMediaControlPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m4",
                deviceId = "desktop-1",
                timestamp = 2222L,
                payload = CompanionPayload.MediaControl("play", "jazz"),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testAckPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m5",
                deviceId = "watch-1",
                timestamp = 3333L,
                payload = CompanionPayload.Ack("m4", true, null),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testHeartbeatPayloadRoundTrip() {
        val message =
            CompanionMessage(
                id = "m6",
                deviceId = "desktop-1",
                timestamp = 4444L,
                payload = CompanionPayload.Heartbeat(5555L),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals(message, decoded)
    }

    @Test
    fun testDeviceSerialization() {
        val device =
            CompanionDevice(
                id = "w-1",
                type = DeviceType.WEAR_OS,
                name = "Pixel Watch",
                capabilities = setOf("voice", "media"),
                connected = true,
            )
        val encoded = json.encodeToString(CompanionDevice.serializer(), device)
        val decoded = json.decodeFromString(CompanionDevice.serializer(), encoded)
        assertEquals(device, decoded)
    }

    @Test
    fun testLargeMessageExceedsLimit() {
        val largeCommand = CompanionPayload.Command("x", mapOf("data" to "a".repeat(MAX_MESSAGE_SIZE + 10)))
        val message =
            CompanionMessage(
                id = "big",
                deviceId = "d-1",
                timestamp = 1L,
                payload = largeCommand,
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        assertTrue(encoded.length > MAX_MESSAGE_SIZE)
    }

    @Test
    fun testPolymorphicDiscriminator() {
        // Verify the actual discriminator value used for polymorphic payload serialization
        val message =
            CompanionMessage(
                id = "d1",
                deviceId = "d-1",
                timestamp = 1L,
                payload = CompanionPayload.Command("test", emptyMap()),
            )
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        // Re-decode to prove the wire format is stable across versions
        val decoded = json.decodeFromString(CompanionMessage.serializer(), encoded)
        assertEquals("d1", decoded.id)
        assertTrue(encoded.contains("Command"))
    }
}
