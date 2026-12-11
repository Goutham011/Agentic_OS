package com.agenticos.agent.brutal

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
class DatabaseCorruptionTest {
    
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
    fun `entity with null values handled`() = runBlocking {
        val entity = Entity(
            id = "test_null",
            type = EntityType.PERSON,
            name = "",
            description = ""
        )
        
        database.entityDao().insert(entity)
        val loaded = database.entityDao().getById("test_null")
        
        assertNotNull("Should handle empty strings", loaded)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database recovers from close without crash`() = runBlocking {
        database.entityDao().insert(Entity("test", EntityType.PERSON, "Test"))
        database.close()
        
        val newDb = AgenticDatabase.getInstance(context)
        val loaded = newDb.entityDao().getById("test")
        
        assertNotNull("Should recover data", loaded)
        newDb.close()
    }
    
    @Test
    fun `database handles duplicate entity IDs`() = runBlocking {
        val entity = Entity("duplicate", EntityType.PERSON, "Test")
        
        database.entityDao().insert(entity)
        database.entityDao().insert(entity)
        
        val loaded = database.entityDao().getById("duplicate")
        assertNotNull("Should handle duplicate", loaded)
        
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database handles massive timestamps`() = runBlocking {
        val entity = Entity(
            id = "timestamp_test",
            type = EntityType.PERSON,
            name = "Test",
            description = "",
            createdAt = Long.MAX_VALUE
        )
        
        database.entityDao().insert(entity)
        val loaded = database.entityDao().getById("timestamp_test")
        
        assertNotNull("Should handle massive timestamps", loaded)
        database.entityDao().clearAll()
    }
    
    @Test
    fun `database handles unicode characters`() = runBlocking {
        val entity = Entity(
            id = "unicode_test",
            type = EntityType.PERSON,
            name = "日本語 テスト 🎉",
            description = "émojis と 中文"
        )
        
        database.entityDao().insert(entity)
        val loaded = database.entityDao().getById("unicode_test")
        
        assertNotNull("Should handle unicode", loaded)
        database.entityDao().clearAll()
    }
}
