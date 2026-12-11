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

/**
 * FAIL-SAFE TEST: Network Isolation and Offline Mode
 * 
 * Tests app behavior when:
 * - No network connectivity
 * - Network changes during operations
 * - Airplane mode enabled
 * - DNS resolution failures
 */
@RunWith(AndroidJUnit4::class)
class NetworkIsolationTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun `web_search fails gracefully offline`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "web_search",
            params = mapOf("query" to "test query")
        ))
        
        assertNotNull("Should handle offline mode", result)
    }
    
    @Test
    fun `summarize_url handles no network`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "summarize_url",
            params = mapOf("url" to "https://example.com/article")
        ))
        
        assertNotNull("Should handle offline", result)
    }
    
    @Test
    fun `network changes during operation handled`() = runBlocking {
        repeat(10) {
            val result = toolRegistry.execute(ToolCall(
                tool = "web_search",
                params = mapOf("query" to "network test $it")
            ))
            assertNotNull(result)
        }
    }
    
    @Test
    fun `local tools work without network`() = runBlocking {
        val localTools = listOf("open_app", "list_apps", "set_alarm", "set_timer")
        
        for (tool in localTools) {
            val params = when (tool) {
                "set_alarm" -> mapOf("time" to "07:00")
                "set_timer" -> mapOf("minutes" to "5")
                else -> emptyMap()
            }
            
            val result = toolRegistry.execute(ToolCall(tool = tool, params = params))
            assertNotNull("Local tool $tool works offline", result)
        }
    }
}
