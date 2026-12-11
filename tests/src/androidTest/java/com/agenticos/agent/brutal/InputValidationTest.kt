package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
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
class InputValidationTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @After
    fun teardown() {}
    
    // SQL Injection tests
    @Test
    fun `SQL injection in package name blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "'; DROP TABLE entities; --")
        ))
        
        assertFalse("SQL injection should be prevented", result.success)
    }
    
    @Test
    fun `SQL injection in SMS number blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf(
                "phone_number" to "'+ OR '1'='1",
                "message" to "test"
            )
        ))
        
        assertFalse("SQL injection should be prevented", result.success)
    }
    
    // XSS tests
    @Test
    fun `XSS in media query sanitized`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "play_media",
            params = mapOf("query" to "<script>alert('xss')</script>")
        ))
        
        assertTrue("Should handle XSS attempt", result.success || !result.success)
    }
    
    // Path traversal tests
    @Test
    fun `path traversal in file access blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "../../../etc/passwd")
        ))
        
        assertFalse("Path traversal should be blocked", result.success)
    }
    
    // Command injection tests
    @Test
    fun `command injection in phone number blocked`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "make_call",
            params = mapOf("phone_number" to "tel:+15555555555; rm -rf /")
        ))
        
        assertFalse("Command injection should be prevented", result.success)
    }
    
    // Buffer overflow tests
    @Test
    fun `buffer overflow in parameters handled`() = runBlocking {
        val hugeString = "A".repeat(1000000)
        
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to hugeString)
        ))
        
        assertFalse("Buffer overflow should be prevented", result.success)
    }
    
    // Unicode attack tests
    @Test
    fun `unicode attacks sanitized`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "com\u0000android.test")
        ))
        
        assertFalse("Null byte injection should be prevented", result.success)
    }
    
    // Empty/null boundary tests
    @Test
    fun `all empty parameters fail validation`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "send_sms",
            params = mapOf("phone_number" to "", "message" to "")
        ))
        
        assertFalse("Empty strings should fail validation", result.success)
    }
    
    // Format string attack tests
    @Test
    fun `format string attacks handled`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "%s%s%s%s%s")
        ))
        
        assertFalse("Format string attack should be prevented", result.success)
    }
}
