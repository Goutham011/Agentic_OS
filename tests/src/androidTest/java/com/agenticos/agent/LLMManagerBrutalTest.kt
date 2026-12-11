package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.core.LLMManager
import com.agenticos.agent.core.ContextSummary
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LLMManagerBrutalTest {
    
    private lateinit var context: Context
    private lateinit var llmManager: LLMManager
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        llmManager = LLMManager.getInstance(context)
        llmManager.initialize()
    }
    
    @After
    fun teardown() {
        llmManager.shutdown()
    }
    
    @Test
    fun `empty command returns low confidence response`() = runBlocking {
        val result = llmManager.parseCommand("", ContextSummary("", null, emptyList(), null, 100, false))
        
        assertNotNull(result)
        assertTrue(result.confidence < 0.5f)
    }
    
    @Test
    fun `null context handled gracefully`() = runBlocking {
        val result = llmManager.parseCommand("open YouTube", ContextSummary("", null, emptyList(), null, 100, false))
        
        assertNotNull(result)
    }
    
    @Test
    fun `unknown command returns fallback response`() = runBlocking {
        val result = llmManager.parseCommand("xyz abc def", ContextSummary("", null, emptyList(), null, 100, false))
        
        assertNotNull(result)
        assertTrue("Should provide response even for unknown commands", result.text != null || result.toolCall != null)
    }
    
    @Test
    fun `initialize multiple times does not crash`() {
        llmManager.initialize()
        llmManager.initialize()
        llmManager.initialize()
        
        assertTrue("Should remain initialized", llmManager.isInitialized())
    }
    
    @Test
    fun `shutdown multiple times does not crash`() {
        llmManager.shutdown()
        llmManager.shutdown()
        llmManager.shutdown()
    }
    
    @Test
    fun `parseCommand handles special characters`() = runBlocking {
        val result = llmManager.parseCommand("open app?!@#$%^&*()", ContextSummary("", null, emptyList(), null, 100, false))
        
        assertNotNull(result)
    }
}
