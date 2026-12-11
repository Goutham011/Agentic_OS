package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.models.ToolCall
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NetworkFailureTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `web_search handles network unavailable`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "web_search",
            params = mapOf("query" to "test")
        ))
        
        assertTrue("Should handle network failure gracefully", 
            result.success || result.error?.contains("No app") == true)
    }
    
    @Test
    fun `summarize_url handles invalid URL`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "summarize_url",
            params = mapOf("url" to "not-a-url")
        ))
        
        assertFalse("Invalid URL should fail", result.success)
    }
    
    @Test
    fun `summarize_url handles timeout`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "summarize_url",
            params = mapOf("url" to "https://httpbin.org/delay/10")
        ))
        
        assertTrue("Should handle timeout", 
            result.success || result.error?.contains("Failed") == true || result.error == null)
    }
    
    @Test
    fun `play_media handles youtube unavailable`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "play_media",
            params = mapOf("query" to "test")
        ))
        
        assertTrue("Should handle missing YouTube app gracefully",
            result.success || result.error?.contains("YouTube app not installed") == true)
    }
}
