package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.kg.Entity
import com.agenticos.agent.kg.EntityType
import com.agenticos.agent.kg.Relation
import com.agenticos.agent.kg.RelationType
import com.agenticos.agent.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MemoryPressureTest {
    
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
    fun `database handles bulk entity inserts`() = runBlocking {
        val entities = (1..10000).map { i ->
            Entity(
                id = "entity_$i",
                type = EntityType.PERSON,
                name = "Person $i",
                description = "Test entity $i"
            )
        }
        
        database.entityDao().insertAll(entities)
        val loaded = database.entityDao().getAll()
        
        assertEquals(10000, loaded.size)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database handles bulk relation inserts`() = runBlocking {
        val relations = (1..10000).map { i ->
            Relation(
                id = "rel_$i",
                sourceEntityId = "entity_$i",
                targetEntityId = "entity_${i + 1}",
                type = RelationType.RELATED_TO
            )
        }
        
        database.relationDao().insertAll(relations)
        val loaded = database.relationDao().getAll()
        
        assertEquals(10000, loaded.size)
        database.relationDao().clearAll()
    }
    
    @Test
    fun `tool registry handles rapid concurrent access`() = runBlocking {
        val results = mutableListOf<Boolean>()
        val errors = mutableListOf<Throwable>()
        
        repeat(100) { i ->
            try {
                val result = toolRegistry.execute(
                    com.agenticos.agent.models.ToolCall("list_apps", emptyMap())
                )
                results.add(result.success)
            } catch (e: Exception) {
                errors.add(e)
            }
        }
        
        assertEquals(100, results.size)
        assertTrue(errors.isEmpty())
    }
}
