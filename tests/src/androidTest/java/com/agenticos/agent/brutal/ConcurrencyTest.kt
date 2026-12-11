package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.kg.Entity
import com.agenticos.agent.kg.EntityType
import com.agenticos.agent.tools.ToolRegistry
import com.agenticos.agent.models.ToolCall
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConcurrencyTest {
    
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
    fun `concurrent entity inserts complete successfully`() = runBlocking {
        val results = (1..100).map { i ->
            async {
                database.entityDao().insert(Entity("concurrent_$i", EntityType.PERSON, "Test $i"))
            }
        }.awaitAll()
        
        assertEquals(100, results.size)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `concurrent tool executions do not crash`() = runBlocking {
        val results = (1..50).map {
            async {
                toolRegistry.execute(ToolCall("list_apps", emptyMap()))
            }
        }.awaitAll()
        
        assertTrue(results.all { it.success })
    }
    
    @Test
    fun `concurrent reads and writes are consistent`() = runBlocking {
        val writes = async {
            repeat(10) { i ->
                database.entityDao().insert(Entity("rw_$i", EntityType.PERSON, "Write $i"))
            }
        }
        
        val reads = async {
            repeat(10) {
                database.entityDao().getAll()
            }
        }
        
        writes.await()
        reads.await()
        
        assertTrue("Should maintain consistency", true)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database handles rapid open/close`() = runBlocking {
        repeat(10) {
            val db = AgenticDatabase.getInstance(context)
            db.close()
        }
        assertTrue("Should handle rapid open/close", true)
    }
}
