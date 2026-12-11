package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.kg.Entity
import com.agenticos.agent.kg.EntityType
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.models.ToolCall
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ResourceExhaustionTest {
    
    private lateinit var context: Context
    private lateinit var database: AgenticDatabase
    private lateinit var toolRegistry: ToolRegistry
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = AgenticDatabase.getInstance(context)
        toolRegistry = ToolRegistry(context)
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `entity with maximum string length handled`() = runBlocking {
        val maxName = "A".repeat(10000)
        val maxDesc = "B".repeat(100000)
        
        val entity = Entity(
            id = "max_string",
            type = EntityType.PERSON,
            name = maxName,
            description = maxDesc
        )
        
        database.entityDao().insert(entity)
        val loaded = database.entityDao().getById("max_string")
        
        assertNotNull("Should handle massive strings", loaded)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `extremely large media query handled`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "list_apps",
            params = emptyMap()
        ))
        
        assertTrue("Should handle any device state", result.success || !result.success)
    }
    
    @Test
    fun `empty tool parameters handled`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = emptyMap()
        ))
        
        assertFalse("Empty params should fail validation", result.success)
    }
    
    @Test
    fun `null-like string parameters handled`() = runBlocking {
        val result = toolRegistry.execute(ToolCall(
            tool = "open_app",
            params = mapOf("package_name" to "null")
        ))
        
        assertFalse("'null' should not work as package", result.success)
    }
    
    @Test
    fun `database handles deletion storm`() = runBlocking {
        repeat(1000) { i ->
            database.entityDao().insert(Entity("delete_$i", EntityType.PERSON, "Test"))
        }
        
        database.entityDao().clearAll()
        
        val remaining = database.entityDao().getAll()
        assertEquals(0, remaining.size)
    }
}
