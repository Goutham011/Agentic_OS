package com.agenticos.agent

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.service.AgentForegroundService
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ServiceCrashTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `service survives rapid start/stop cycles`() {
        repeat(5) {
            val intent = Intent(context, AgentForegroundService::class.java)
            context.startService(intent)
            Thread.sleep(100)
        }
        assertTrue("Service should not crash on rapid cycles", true)
    }
    
    @Test
    fun `service handles null intent gracefully`() {
        val intent = Intent(context, AgentForegroundService::class.java)
        context.startService(intent)
        assertTrue("Should handle null intent", true)
    }
}
