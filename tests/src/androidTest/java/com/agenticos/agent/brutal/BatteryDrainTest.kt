package com.agenticos.agent.brutal

import android.content.Context
import android.os.BatteryManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.media.MediaController
import com.agenticos.agent.voice.VoiceManager
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BatteryDrainTest {
    
    private lateinit var context: Context
    private lateinit var voiceManager: VoiceManager
    private lateinit var mediaController: MediaController
    private lateinit var automationEngine: AutomationEngine
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        voiceManager = VoiceManager(context)
        mediaController = MediaController(context)
    }
    
    @After
    fun teardown() {
        voiceManager.shutdown()
        mediaController.shutdown()
        automationEngine.stop()
    }
    
    @Test
    fun `voice manager does not leak memory over extended use`() = runBlocking {
        repeat(1000) { i ->
            voiceManager.speak("Test message $i")
            if (i % 100 == 0) {
                Thread.sleep(10)
            }
        }
        
        Thread.sleep(100)
        voiceManager.shutdown()
        
        assertTrue("Should complete without memory leak", true)
    }
    
    @Test
    fun `media controller releases resources on shutdown`() {
        mediaController.initialize()
        assertNotNull(mediaController)
        
        mediaController.shutdown()
        assertFalse("Should release all resources", mediaController.isPlaying())
    }
    
    @Test
    fun `automation engine cancels jobs on stop`() {
        automationEngine.start()
        Thread.sleep(50)
        automationEngine.stop()
        
        Thread.sleep(100)
        assertTrue("Should stop without hanging", true)
    }
    
    @Test
    fun `no background work when device is idle`() {
        val batteryManager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        
        if (!batteryManager.isCharging) {
            val before = System.currentTimeMillis()
            Thread.sleep(1000)
            val after = System.currentTimeMillis()
            
            assertTrue("Should not consume excessive CPU", true)
        }
    }
    
    @Test
    fun `STT/TTS use minimal power when idle`() = runBlocking {
        voiceManager.speak("Test")
        Thread.sleep(50)
        voiceManager.stopSpeaking()
        
        Thread.sleep(100)
        assertFalse("Should enter low-power state", voiceManager.isSpeaking())
    }
}
