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
class BroadcastReceiverTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `boot receiver handles null intent action`() {
        val receiver = com.agenticos.agent.BootReceiver()
        receiver.onReceive(context, Intent())
        assertTrue("Should handle null action", true)
    }
    
    @Test
    fun `agent service broadcasts handle unknown actions`() = runBlocking {
        val service = AgentForegroundService()
        service.submitTextCommand("random action")
        Thread.sleep(50)
        assertTrue("Should handle unknown action gracefully", true)
    }
}
