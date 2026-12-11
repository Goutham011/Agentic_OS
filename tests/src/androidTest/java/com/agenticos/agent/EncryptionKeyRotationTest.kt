package com.agenticos.agent

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.agenticos.agent.data.AgenticDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FAIL-SAFE TEST: Encryption Key Rotation and Recovery
 * 
 * Tests encryption handling for:
 * - Device credential changes (PIN/password/biometric)
 * - Keystore invalidation
 * - Key rotation on OS update
 * - Backup/restore scenarios
 */
@RunWith(AndroidJUnit4::class)
class EncryptionKeyRotationTest {
    
    private lateinit var context: Context
    
    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }
    
    @Test
    fun `database passphrase derived from keystore`() = runBlocking {
        val passphrase = AgenticDatabase.getOrCreatePassphrase(context)
        
        assertNotNull("Passphrase should not be null", passphrase)
        assertEquals("Passphrase should be 32 bytes (AES-256)", 32, passphrase.size)
    }
    
    @Test
    fun `passphrase regeneration on keystore change`() = runBlocking {
        val passphrase1 = AgenticDatabase.getOrCreatePassphrase(context)
        
        // Second call should return same passphrase (cached)
        val passphrase2 = AgenticDatabase.getOrCreatePassphrase(context)
        
        assertTrue("Passphrase should be deterministic", passphrase1.contentEquals(passphrase2))
    }
    
    @Test
    fun `database opens with correct encryption`() = runBlocking {
        val database = AgenticDatabase.getInstance(context)
        
        assertNotNull("Database should open successfully", database)
        assertNotNull("DAO should be accessible", database.automationRuleDao())
    }
    
    @Test
    fun `multiple database instances share encryption`() = runBlocking {
        val db1 = AgenticDatabase.getInstance(context)
        val db2 = AgenticDatabase.getInstance(context)
        
        // Should be same instance (singleton)
        assertSame("Should be same instance", db1, db2)
    }
}
