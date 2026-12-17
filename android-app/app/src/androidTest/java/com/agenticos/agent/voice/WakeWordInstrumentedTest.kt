package com.agenticos.agent.voice

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation tests for the sherpa-onnx keyword spotting pipeline in [VoiceManager].
 */
@RunWith(AndroidJUnit4::class)
class WakeWordInstrumentedTest {
    private lateinit var context: Context
    private lateinit var voiceManager: VoiceManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        voiceManager = VoiceManager(context)
    }

    @After
    fun tearDown() {
        // Always clean up resources after each test
        voiceManager.shutdown()
    }

    @Test
    fun testStopWithoutStartIsSafe() {
        // Must not throw when no detector was ever created.
        voiceManager.stopHotwordDetection()
        voiceManager.stopHotwordDetection()
    }

    @Test
    fun testShutdownIsSafe() {
        // Shutdown should complete without exception after voice manager creation
        voiceManager.shutdown()
        // Verify post-shutdown state
        assertFalse("Hotword should not be active after shutdown", voiceManager.isHotwordActive())
        assertFalse("Should not be speaking after shutdown", voiceManager.isSpeaking())
    }

    @Test
    fun testDoubleStartDoesNotCreateSecondEngine() {
        val first =
            voiceManager.startHotwordDetection(
                onHotword = { },
                onUnavailable = { },
            )
        // Second call must return the existing detector's state
        val second =
            voiceManager.startHotwordDetection(
                onHotword = { },
                onUnavailable = { },
            )
        assertEquals(first, second)
        voiceManager.stopHotwordDetection()
    }

    @Test
    fun testMicrophonePermissionGate() {
        // If the test harness has no RECORD_AUDIO permission the start path
        // must refuse cleanly.
        val hasMicPermission =
            context.checkSelfPermission(
                android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED

        if (hasMicPermission) return

        var reason: String? = null
        val started =
            voiceManager.startHotwordDetection(
                onHotword = { },
                onUnavailable = { reason = it },
            )
        assertFalse("Must not start without RECORD_AUDIO", started)
        assertTrue(
            "Reason must mention the permission",
            reason?.contains("permission", ignoreCase = true) == true,
        )
    }

    @Test
    fun testModelAssetsExist() {
        // All sherpa-onnx model assets must be present and non-empty,
        // otherwise HotwordDetector fails on first start on device.
        val requiredAssets = listOf("encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt", "keywords.txt")
        for (name in requiredAssets) {
            val size = context.assets.open(name).use { it.available().toLong() }
            assertTrue("$name must exist in assets with content", size > 0)
        }

        // keywords.txt must contain the jarvis wake word
        val keywords =
            context.assets.open("keywords.txt").bufferedReader().readText()
                .lineSequence().filter { it.isNotBlank() }.toList()
        assertTrue("keywords.txt must list a wake word", keywords.any { it.contains("jarvis") })
    }

    @Test
    fun testHotwordDetectionStartsWhenPermissionGranted() {
        // Skip if mic permission not granted (handled by permission gate test)
        val hasMicPermission =
            context.checkSelfPermission(
                android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED

        if (!hasMicPermission) return

        var unavailableReason: String? = null
        val started =
            voiceManager.startHotwordDetection(
                onHotword = { /* detection events are async; none expected during this test */ },
                onUnavailable = { unavailableReason = it },
            )

        if (!started) {
            fail("Hotword detection should start with RECORD_AUDIO permission, reason: $unavailableReason")
        }

        assertTrue("Hotword should be active after successful start", voiceManager.isHotwordActive())

        voiceManager.stopHotwordDetection()
        assertFalse("Hotword should not be active after stop", voiceManager.isHotwordActive())
    }
}