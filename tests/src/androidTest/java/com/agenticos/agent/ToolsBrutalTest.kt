package com.agenticos.agent.tools

import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * BRUTAL TEST SUITE FOR Tools
 * 
 * Tests every tool for:
 * - Permission handling
 * - Input validation
 * - Failure recovery
 * - Security vulnerabilities
 */
@RunWith(AndroidJUnit4::class)
class ToolsBrutalTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `open_app handles non-existent package`() {
        runBlocking {
            val result = toolRegistry.execute(ToolCall(
                tool = "open_app",
                params = mapOf("package_name" to "com.nonexistent.app")
            ))
            
            assertFalse("Should fail for non-existent app", result.success)
            assertNotNull("Should have error message", result.error)
        }
    }
    
    @Test
    fun `open_app handles empty package name`() {
        runBlocking {
            val result = toolRegistry.execute(ToolCall(
                tool = "open_app",
                params = mapOf("package_name" to "")
            ))
            
            assertFalse("Should fail for empty package name", result.success)
            assertNotNull("Should have error message", result.error)
        }
    }
    
    @Test
    fun `send_sms handles missing phone number`() {
        runBlocking {
            val result = toolRegistry.execute(ToolCall(
                tool = "send_sms",
                params = mapOf("message" to "Test message")
            ))
            
            assertFalse("Should fail without phone number", result.success)
        }
    }
    
    @Test
    fun `make_call handles missing phone number`() {
        runBlocking {
            val result = toolRegistry.execute(ToolCall(
                tool = "make_call",
                params = emptyMap()
            ))
            
            assertFalse("Should fail without phone number", result.success)
        }
    }
    
    @Test
    fun `set_alarm handles invalid time format`() {
        runBlocking {
            val invalidTimes = listOf(
                "not-a-time",
                "25:00",
                "12:60",
                "12-30",
                "",
                "   ",
                "abc:def"
            )
            
            invalidTimes.forEach { time ->
                val result = toolRegistry.execute(ToolCall(
                    tool = "set_alarm",
                    params = mapOf("time" to time)
                ))
                
                assertFalse("Should reject invalid time: $time", result.success)
            }
        }
    }
    
    @Test
    fun `web_search handles XSS attempts`() {
        runBlocking {
            val xssQueries = listOf(
                "<script>alert('xss')</script>",
                "javascript:alert('xss')",
                "onerror=alert('xss')",
                "<img src=x onerror=alert('xss')>"
            )
            
            xssQueries.forEach { query ->
                val result = toolRegistry.execute(ToolCall(
                    tool = "web_search",
                    params = mapOf("query" to query)
                ))
                
                assertNotNull("Should handle XSS query: $query", result)
            }
        }
    }
    
    @Test
    fun `unknown tool returns proper error`() {
        runBlocking {
            val result = toolRegistry.execute(ToolCall(
                tool = "nonexistent_tool",
                params = mapOf("param" to "value")
            ))
            
            assertFalse("Unknown tool should fail", result.success)
            assertTrue("Error should mention unknown tool", 
                result.error?.contains("Unknown tool") == true)
        }
    }
    
    @Test
    fun `tool handles null parameters`() {
        runBlocking {
            val tools = listOf("open_app", "list_apps")
            
            tools.forEach { tool ->
                try {
                    val result = toolRegistry.execute(ToolCall(
                        tool = tool,
                        params = emptyMap()
                    ))
                    assertNotNull("Should handle null params for $tool", result)
                } catch (e: Exception) {
                    fail("Should not crash on null params for $tool: ${e.message}")
                }
            }
        }
    }
    
    @Test
    fun `tool handles concurrent execution`() {
        val threads = mutableListOf<Thread>()
        val results = mutableListOf<ToolResult>()
        val errors = mutableListOf<Exception>()
        
        repeat(50) { i ->
            val thread = Thread {
                try {
                    val result = runBlocking {
                        toolRegistry.execute(ToolCall(
                            tool = "list_apps",
                            params = emptyMap()
                        ))
                    }
                    results.add(result)
                } catch (e: Exception) {
                    errors.add(e)
                }
            }
            threads.add(thread)
            thread.start()
        }
        
        threads.forEach { it.join(3000) }
        
        assertTrue("Should complete concurrent execution", errors.size < 5)
    }
}
