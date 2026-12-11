package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.core.ContextEngine
import com.agenticos.agent.core.LLMManager
import com.agenticos.agent.models.LLMResponse
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: LLM Parser Edge Cases
 * 
 * Tests rule-based parser for:
 * - Ambiguous commands
 * - Multi-intent commands
 * - Partial/broken commands
 * - Language variations
 */
@RunWith(AndroidJUnit4::class)
class LLMParserEdgeCaseTest {
    
    private lateinit var context: Context
    private lateinit var llmManager: LLMManager
    private lateinit var contextEngine: ContextEngine
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        llmManager = LLMManager.getInstance(context)
        contextEngine = ContextEngine(context)
    }
    
    @Test
    fun `parser handles ambiguous open commands`() = runBlocking {
        val ambiguousCommands = listOf(
            "open settings app",
            "launch the browser",
            "start chrome browser",
            "open YouTube app please"
        )
        
        for (cmd in ambiguousCommands) {
            val response = llmManager.parseCommand(cmd, contextEngine.buildContextSummary())
            assertNotNull("Should parse: $cmd", response)
        }
    }
    
    @Test
    fun `parser rejects non-commands`() = runBlocking {
        val nonCommands = listOf(
            "hello there",
            "what is the weather",
            "tell me a joke",
            "random words here",
            "",
            "   "
        )
        
        for (cmd in nonCommands) {
            val response = llmManager.parseCommand(cmd, contextEngine.buildContextSummary())
            assertNotNull("Should handle: $cmd", response)
            if (response.toolCall != null) {
                assertTrue("Confidence should be low for non-commands", response.confidence < 0.7f)
            }
        }
    }
    
    @Test
    fun `parser handles time extraction correctly`() = runBlocking {
        val timeCommands = listOf(
            "set alarm for 07:30",
            "wake me at 7:30 am",
            "alarm at 19:45",
            "remind me at 12:00"
        )
        
        for (cmd in timeCommands) {
            val response = llmManager.parseCommand(cmd, contextEngine.buildContextSummary())
            
            if (response.toolCall?.tool == "set_alarm") {
                val time = response.toolCall?.params?.get("time")
                assertNotNull("Should extract time from: $cmd", time)
            }
        }
    }
    
    @Test
    fun `parser handles media queries`() = runBlocking {
        val mediaCommands = listOf(
            "play music on youtube",
            "play song despacito",
            "play lofi beats",
            "play something on youtube music"
        )
        
        for (cmd in mediaCommands) {
            val response = llmManager.parseCommand(cmd, contextEngine.buildContextSummary())
            
            if (response.toolCall?.tool == "play_media") {
                val query = response.toolCall?.params?.get("query")
                assertNotNull("Should extract query from: $cmd", query)
            }
        }
    }
    
    @Test
    fun `parser handles web search queries`() = runBlocking {
        val searchCommands = listOf(
            "search for kotlin tutorials",
            "google best restaurants nearby",
            "find how to bake bread",
            "look up android development"
        )
        
        for (cmd in searchCommands) {
            val response = llmManager.parseCommand(cmd, contextEngine.buildContextSummary())
            
            if (response.toolCall?.tool == "web_search") {
                val query = response.toolCall?.params?.get("query")
                assertNotNull("Should extract query from: $cmd", query)
            }
        }
    }
}
