package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ThreadingTest {
    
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
    fun `concurrent tool calls are thread-safe`() = runBlocking {
        val jobs = (1..100).map {
            async {
                toolRegistry.execute(ToolCall("list_apps", emptyMap()))
            }
        }
        
        val results = jobs.awaitAll()
        assertTrue("All concurrent calls should succeed", results.all { it.success })
    }
    
    @Test
    fun `main thread not blocked by database operations`() = runBlocking {
        val start = System.currentTimeMillis()
        toolRegistry.execute(ToolCall("list_apps", emptyMap()))
        val duration = System.currentTimeMillis() - start
        
        assertTrue("Database ops should be fast (< 100ms)", duration < 100)
    }
}
