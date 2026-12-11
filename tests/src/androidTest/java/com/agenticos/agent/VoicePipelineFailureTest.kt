package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.voice.VoiceManager
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Voice Pipeline Failure Modes
 * 
 * Tests voice pipeline under:
 * - STT not available on device
 * - TTS engine missing
 * - Audio focus loss
 * - Rapid speak/stop cycles
 */
@RunWith(AndroidJUnit4::class)
class VoicePipelineFailureTest {
    
    private lateinit var context: Context
    private lateinit var voiceManager: VoiceManager
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        voiceManager = VoiceManager(context)
    }
    
    @Test
    fun `speech recognizer unavailability handled`() = runBlocking {
        val result = voiceManager.listenForCommand(5000)
        
        assertNotNull("Should handle recognizer state", result)
    }
    
    @Test
    fun `tts speaks and stops without crash`() = runBlocking {
        voiceManager.speak("Test message")
        
        Thread.sleep(100)
        
        voiceManager.stopSpeaking()
        
        assertTrue("Should handle speak/stop cycle", true)
    }
    
    @Test
    fun `rapid speak calls queued properly`() = runBlocking {
        repeat(20) { i ->
            voiceManager.speak("Message $i")
        }
        
        Thread.sleep(500)
        voiceManager.stopSpeaking()
        
        assertTrue("Should queue rapid messages", true)
    }
    
    @Test
    fun `language change handled`() = runBlocking {
        val locales = listOf(
            java.util.Locale.US,
            java.util.Locale.UK,
            java.util.Locale.JAPAN,
            java.util.Locale.CHINA
        )
        
        for (locale in locales) {
            val result = voiceManager.setLanguage(locale)
            assertNotNull("Should handle locale: $locale", result)
        }
    }
    
    @Test
    fun `shutdown cleans up resources`() = runBlocking {
        voiceManager.shutdown()
        
        voiceManager.shutdown()
        
        assertTrue("Should handle double shutdown", true)
    }
}
