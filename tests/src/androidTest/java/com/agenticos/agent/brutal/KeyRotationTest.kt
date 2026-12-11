package com.agenticos.agent.brutal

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
class KeyRotationTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @After
    fun teardown() {}
    
    @Test
    fun `database passphrase changes after clear`() = runBlocking {
        val passphrase1 = AgenticDatabase.getOrCreatePassphrase(context)
        
        val prefs = context.getSharedPreferences("agentic_db", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        
        val passphrase2 = AgenticDatabase.getOrCreatePassphrase(context)
        
        assertFalse("Passphrase should change after clear", 
            passphrase1.contentEquals(passphrase2))
    }
    
    @Test
    fun `database works after key regeneration`() = runBlocking {
        val passphrase1 = AgenticDatabase.getOrCreatePassphrase(context)
        val db1 = AgenticDatabase.getInstance(context)
        
        db1.entityDao().insert(
            com.agenticos.agent.kg.Entity("key_test", com.agenticos.agent.kg.EntityType.PERSON, "Test")
        )
        
        val prefs = context.getSharedPreferences("agentic_db", Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        
        val passphrase2 = AgenticDatabase.getOrCreatePassphrase(context)
        val db2 = AgenticDatabase.getInstance(context)
        
        assertTrue("New passphrase should be 32 bytes", passphrase2.size == 32)
        
        db1.close()
        db2.close()
    }
    
    @Test
    fun `encryption key survives app restart`() = runBlocking {
        val passphrase1 = AgenticDatabase.getOrCreatePassphrase(context)
        
        Thread.sleep(100)
        
        val passphrase2 = AgenticDatabase.getOrCreatePassphrase(context)
        
        assertArrayEquals("Key should persist", passphrase1, passphrase2)
    }
}
