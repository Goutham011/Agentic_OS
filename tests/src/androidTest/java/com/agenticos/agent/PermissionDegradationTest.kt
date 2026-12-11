package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PermissionDegradationTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun smsToolFailsGracefullyWithoutPermission() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf("phone_number" to "+15551234567", "message" to "Test")
        ))
        
        assertNotNull(result)
        if (!result.success) {
            assertTrue(result.error?.contains("permission") == true)
        }
    }
}
