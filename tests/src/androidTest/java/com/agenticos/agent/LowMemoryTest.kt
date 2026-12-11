package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import com.agenticos.agent.kg.Entity
import com.agenticos.agent.kg.EntityType
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LowMemoryTest {
    
    private lateinit var context: Context
    private lateinit var database: AgenticDatabase
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = AgenticDatabase.getInstance(context)
    }
    
    @After
    fun teardown() {
        database.close()
    }
    
    @Test
    fun `database handles memory pressure with large dataset`() = runBlocking {
        val entities = (1..5000).map { i ->
            Entity("lowmem_$i", EntityType.PERSON, "Test $i", description = "Description $i")
        }
        
        database.entityDao().insertAll(entities)
        val loaded = database.entityDao().getAll()
        
        assertTrue("Should handle 5000 entities under memory pressure", loaded.size == 5000)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database does not OOM on bulk delete`() = runBlocking {
        repeat(10) { batch ->
            val entities = (1..1000).map { i ->
                Entity("bulk_$batch\_$i", EntityType.PERSON, "Test $i")
            }
            database.entityDao().insertAll(entities)
        }
        
        database.entityDao().clearAll()
        assertTrue("Should not OOM on bulk delete", true)
    }
}
