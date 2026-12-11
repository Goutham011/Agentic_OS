package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ToolInjectionTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @After
    fun teardown() {
        // Cleanup if needed
    }
    
    @Test
    fun `command injection in phone number blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "make_call",
            params = mapOf("phone_number" to "tel:+15555555555;rm -rf /")
        ))
        
        assertFalse("Command injection should be prevented", result.success)
    }
    
    @Test
    fun `sql injection in SMS blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf(
                "phone_number" to "+15555555555",
                "message" to "'); DROP TABLE users; --"
            )
        ))
        
        // Should sanitize message content
        assertTrue(result.needsFollowUp || !result.success)
    }
    
    @Test
    fun `path traversal in file operations blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "../../../etc/passwd")
        ))
        
        assertFalse("Path traversal should be blocked", result.success)
    }
    
    @Test
    fun `unknown tool returns error`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "malicious_tool",
            params = emptyMap()
        ))
        
        assertFalse("Unknown tool should fail", result.success)
        assertNotNull(result.error)
    }
    
    @Test
    fun `missing permissions handled gracefully`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "read_call_log",
            params = emptyMap()
        ))
        
        assertFalse("Should fail without permission", result.success)
        assertTrue("Should mention permission", result.error?.contains("permission") == true)
    }
    
    @Test
    fun `empty tool name handled`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "",
            params = emptyMap()
        ))
        
        assertFalse("Empty tool name should fail", result.success)
    }
}
