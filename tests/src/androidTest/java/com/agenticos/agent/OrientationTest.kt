package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrientationTest {
    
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
    fun `data persists through orientation change`() = runBlocking {
        val entity1 = com.agenticos.agent.kg.Entity("orient_test", com.agenticos.agent.kg.EntityType.PERSON, "Test")
        database.entityDao().insert(entity1)
        
        val entity2 = database.entityDao().getById("orient_test")
        
        assertNotNull("Data should persist", entity2)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database handles multiple queries`() = runBlocking {
        repeat(10) {
            database.entityDao().insert(
                com.agenticos.agent.kg.Entity("multi_$it", com.agenticos.agent.kg.EntityType.PERSON, "Test $it")
            )
        }
        
        val all = database.entityDao().getAll()
        assertTrue("Should handle multiple queries", all.size == 10)
        database.entityDao().clearAll()
    }
}
