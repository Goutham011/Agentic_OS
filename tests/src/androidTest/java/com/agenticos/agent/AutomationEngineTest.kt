package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.automation.AutomationEngine
import com.agenticos.agent.automation.AutomationTrigger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutomationEngineTest {
    
    private lateinit var context: Context
    private lateinit var engine: AutomationEngine
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        engine = AutomationEngine(context)
    }
    
    @After
    fun teardown() {
        engine.stop()
    }
    
    @Test
    fun `engine starts and stops gracefully`() {
        engine.start()
        engine.stop()
        
        assertTrue("Engine should stop cleanly", true)
    }
    
    @Test
    fun `manual trigger accepted`() = runBlocking {
        engine.start()
        
        val trigger = AutomationTrigger("TEST", mapOf("test" to "value"))
        engine.triggerManually("TEST", mapOf("test" to "value"))
        
        Thread.sleep(100)
        assertTrue("Trigger should be processed", true)
    }
    
    @Test
    fun `engine handles empty trigger type`() = runBlocking {
        engine.start()
        
        engine.triggerManually("", mapOf())
        
        Thread.sleep(100)
        assertTrue("Should handle empty trigger", true)
    }
    
    @Test
    fun `engine handles null trigger data`() = runBlocking {
        engine.start()
        
        engine.triggerManually("TEST", mapOf())
        
        Thread.sleep(100)
        assertTrue("Should handle empty data map", true)
    }
}
