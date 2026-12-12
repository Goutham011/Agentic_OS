package com.agenticos.agent.voice

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumentation tests for the Porcupine wake-word pipeline in [VoiceManager].
 *
 * Behaviour without a configured access key (the normal CI state):
 *  - startHotwordDetection returns false and reports "not configured"
 *  - no crash, no fake detection events, stop/shutdown stay safe
 *
 * Behaviour with a configured key (developer machines, real device):
 *  - engine start/stop cycle works and resources are released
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

    @Test
    fun testStartWithoutAccessKeyReportsUnavailable() {
        if (com.agenticos.agent.BuildConfig.PICOVOICE_ACCESS_KEY.isNotBlank()) {
            // Key is configured on this machine; skip the "missing key" path.
            return
        }

        var reportedReason: String? = null
        val started =
            voiceManager.startHotwordDetection(
                onHotword = {
                    fail("No detection event may fire when the engine is unavailable")
                },
                onUnavailable = { reportedReason = it },
            )

        assertFalse("startHotwordDetection must return false when the key is missing", started)
        assertNotNull(
            "The unavailable reason must be reported, never silent",
            reportedReason,
        )
        assertTrue(
            reportedReason?.contains("not configured", ignoreCase = true) == true,
        )
    }

    @Test
    fun testStopWithoutStartIsSafe() {
        // Must not throw when no detector was ever created.
        voiceManager.stopHotwordDetection()
        voiceManager.stopHotwordDetection()
    }

    @Test
    fun testShutdownIsSafe() {
        voiceManager.shutdown()
    }

    @Test
    fun testDoubleStartDoesNotCreateSecondEngine() {
        if (com.agenticos.agent.BuildConfig.PICOVOICE_ACCESS_KEY.isNotBlank()) {
            val started =
                voiceManager.startHotwordDetection(
                    onHotword = { },
                    onUnavailable = { },
                )
            if (started) {
                // Second call must return the existing detector's state,
                // not spin up a parallel AudioRecord.
                val second =
                    voiceManager.startHotwordDetection(
                        onHotword = { },
                        onUnavailable = { },
                    )
                assertEquals(started, second)
                voiceManager.stopHotwordDetection()
            }
        } else {
            // Without a key, both calls must fail identically and no engine exists.
            val first = voiceManager.startHotwordDetection(onHotword = {})
            val second = voiceManager.startHotwordDetection(onHotword = {})
            assertEquals(first, second)
            assertFalse(second)
        }
    }

    @Test
    fun testMicrophonePermissionGate() {
        // If the test harness has no RECORD_AUDIO permission the start path
        // must refuse cleanly even when a key is configured.
        val hasMicPermission =
            context.checkSelfPermission(
                android.Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED

        if (com.agenticos.agent.BuildConfig.PICOVOICE_ACCESS_KEY.isBlank() || hasMicPermission) {
            // Key-missing case is covered by testStartWithoutAccessKeyReportsUnavailable;
            // and when permission is present the permission gate trivially passes.
            return
        }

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
}
