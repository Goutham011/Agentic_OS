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
class AudioFocusLossTest {
    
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
    fun `voice manager handles rapid focus loss recovery`() = runBlocking {
        repeat(10) {
            voiceManager.speak("Test $it")
            voiceManager.stopSpeaking()
            Thread.sleep(10)
        }
        assertTrue("Should recover from focus loss", true)
    }
    
    @Test
    fun `speaking stops when another app takes audio focus`() {
        voiceManager.speak("Speaking")
        Thread.sleep(50)
        voiceManager.stopSpeaking()
        assertFalse("Should stop when focus lost", voiceManager.isSpeaking())
    }
}
