package com.agenticos.agent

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
class StateSurvivalTest {
    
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
    fun `tool results are consistent across calls`() = runBlocking {
        val result1 = toolRegistry.execute(ToolCall("list_apps", emptyMap()))
        val result2 = toolRegistry.execute(ToolCall("list_apps", emptyMap()))
        
        assertEquals("Results should be consistent", result1.success, result2.success)
    }
    
    @Test
    fun `database state survives multiple instances`() = runBlocking {
        val db1 = AgenticDatabase.getInstance(context)
        db1.entityDao().insert(
            com.agenticos.agent.kg.Entity("survival_test", com.agenticos.agent.kg.EntityType.PERSON, "Test")
        )
        
        val db2 = AgenticDatabase.getInstance(context)
        val loaded = db2.entityDao().getById("survival_test")
        
        assertNotNull("State should survive", loaded)
        db1.close()
        db2.close()
    }
}
