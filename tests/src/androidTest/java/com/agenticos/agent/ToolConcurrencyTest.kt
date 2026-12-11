package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ToolConcurrencyTest {
    
    private lateinit var context: Context
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        toolRegistry = ToolRegistry(context)
    }
    
    @Test
    fun concurrentOpenAppCallsDoNotCrash() = runBlocking {
        val results = mutableListOf<ToolResult>()
        val errors = mutableListOf<Throwable>()
        
        coroutineScope {
            repeat(100) { i ->
                async {
                    try {
                        val result = toolRegistry.execute(ToolCall(
                            tool = "list_apps",
                            params = emptyMap()
                        ))
                        results.add(result)
                    } catch (e: Exception) {
                        errors.add(e)
                    }
                }
            }
        }
        
        assertEquals(100, results.size)
        assertTrue(errors.isEmpty())
    }
}
