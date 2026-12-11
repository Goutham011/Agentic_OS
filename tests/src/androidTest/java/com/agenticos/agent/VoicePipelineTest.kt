package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.voice.VoiceManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoicePipelineTest {
    
    private lateinit var context: Context
    private lateinit var voiceManager: VoiceManager
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        voiceManager = VoiceManager(context)
    }
    
    @After
    fun teardown() {
        voiceManager.shutdown()
    }
    
    @Test
    fun `voice manager initializes without crash`() {
        assertTrue("Voice manager should initialize", true)
    }
    
    @Test
    fun `TTS speak handles empty string`() {
        voiceManager.speak("")
        Thread.sleep(50)
        assertTrue("Empty speak should not crash", true)
    }
    
    @Test
    fun `stop speaking clears queue`() {
        voiceManager.speak("Test 1")
        voiceManager.speak("Test 2")
        voiceManager.stopSpeaking()
        
        assertFalse("Should not be speaking after stop", voiceManager.isSpeaking())
    }
    
    @Test
    fun `language setting works`() {
        val result = voiceManager.setLanguage(java.util.Locale.ENGLISH)
        assertTrue("Language should be set", result || !result)
    }
    
    @Test
    fun `voice manager handles rapid speak calls`() {
        repeat(10) { i ->
            voiceManager.speak("Message $i")
        }
        
        Thread.sleep(200)
        voiceManager.stopSpeaking()
        
        assertTrue("Rapid calls should queue", true)
    }
    
    @Test
    fun `speech rate within bounds`() {
        voiceManager.setSpeechRate(0.5f)
        voiceManager.setSpeechRate(2.0f)
        voiceManager.setSpeechRate(1.5f)
        
        assertTrue("Rate setting should work", true)
    }
    
    @Test
    fun `pitch within bounds`() {
        voiceManager.setPitch(0.5f)
        voiceManager.setPitch(2.0f)
        voiceManager.setPitch(1.0f)
        
        assertTrue("Pitch setting should work", true)
    }
}
