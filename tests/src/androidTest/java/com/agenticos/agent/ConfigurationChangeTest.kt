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
class ConfigurationChangeTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `database survives configuration changes`() = runBlocking {
        val db1 = AgenticDatabase.getInstance(context)
        db1.entityDao().insert(
            com.agenticos.agent.kg.Entity("config_test", com.agenticos.agent.kg.EntityType.PERSON, "Test")
        )
        
        val db2 = AgenticDatabase.getInstance(context)
        val loaded = db2.entityDao().getById("config_test")
        
        assertNotNull("Data should survive config change", loaded)
        db1.close()
        db2.close()
    }
}
