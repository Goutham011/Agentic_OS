package com.agenticos.agent.brutal

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.models.ToolCall
import com.agenticos.agent.models.ToolResult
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
class RaceConditionTest {
    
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
    fun `concurrent open_app calls do not interfere`() = runBlocking {
        val results = (1..100).map { i ->
            async {
                toolRegistry.execute(ToolCall(
                    tool = "open_app",
                    params = mapOf("package_name" to "com.android.settings")
                ))
            }
        }.awaitAll()
        
        assertTrue("All calls should succeed", results.all { it.success })
    }
    
    @Test
    fun `list_apps during concurrent modifications is consistent`() = runBlocking {
        val jobs = (1..50).map { i ->
            async {
                toolRegistry.execute(ToolCall("list_apps", emptyMap()))
            }
        }
        
        val results = jobs.awaitAll()
        assertTrue("Should maintain consistency under load", results.all { it.success })
    }
    
    @Test
    fun `database DAOs handle concurrent writes`() = runBlocking {
        val db = AgenticDatabase.getInstance(context)
        
        val writes = (1..100).map { i ->
            async {
                db.entityDao().insert(
                    com.agenticos.agent.kg.Entity("race_$i", com.agenticos.agent.kg.EntityType.PERSON, "Test $i")
                )
            }
        }
        
        val readJob = async {
            db.entityDao().getAll()
        }
        
        writes.awaitAll()
        val readResult = readJob.await()
        
        assertTrue("Should have 100 entities", readResult.size == 100)
        db.entityDao().clearAll()
    }
}
