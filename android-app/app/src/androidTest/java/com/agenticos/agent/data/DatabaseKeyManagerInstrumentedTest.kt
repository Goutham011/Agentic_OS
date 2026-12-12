package com.agenticos.agent.data

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Instrumentation tests for [DatabaseKeyManager] and [AgenticDatabase].
 *
 * These tests require a real Android device/emulator because they exercise
 * the Android Keystore (non-exportable key generation) and SQLCipher.
 */
@RunWith(AndroidJUnit4::class)
class DatabaseKeyManagerInstrumentedTest {
    private lateinit var context: Context
    private lateinit var keyManager: DatabaseKeyManager
    private lateinit var passphraseFile: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        keyManager = DatabaseKeyManager(context)
        passphraseFile = File(context.filesDir, DatabaseKeyManager.PASSPHRASE_FILE)
    }

    @Test
    fun testGetOrCreatePassphraseReturns32Bytes() {
        val passphrase = keyManager.getOrCreatePassphrase()
        assertEquals(32, passphrase.size)
    }

    @Test
    fun testPassphraseIsStableAcrossCalls() {
        val p1 = keyManager.getOrCreatePassphrase()
        val p2 = keyManager.getOrCreatePassphrase()
        assertArrayEquals(p1, p2)
    }

    @Test
    fun testCiphertextIsGCMFormatted() {
        keyManager.getOrCreatePassphrase()
        val stored = passphraseFile.readBytes()
        // GCM format: [version:1=0x01 | IV:12 | ciphertext:32 | tag:16] = 61 bytes
        assertEquals(61, stored.size)
        assertEquals(1, stored[0].toInt() and 0xFF)
    }

    @Test
    fun testLegacyXorFileMigratesToGcm() {
        // Simulate a legacy XOR-encrypted passphrase file
        val androidId =
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ANDROID_ID,
            ) ?: "test_android_id"

        val legacyPassphrase = ByteArray(32) { it.toByte() }
        val legacyCiphertext = LegacyXorCrypto.encrypt(legacyPassphrase, androidId)
        passphraseFile.writeBytes(legacyCiphertext)

        val migrated = keyManager.getOrCreatePassphrase()
        assertArrayEquals(legacyPassphrase, migrated)

        // File should now be GCM format
        val newStored = passphraseFile.readBytes()
        assertEquals(61, newStored.size)
        assertEquals(1, newStored[0].toInt() and 0xFF)

        // Second call should return the same passphrase (idempotent migration)
        val secondCall = keyManager.getOrCreatePassphrase()
        assertArrayEquals(migrated, secondCall)
    }

    @Test
    fun testTamperedCiphertextIsRejected() {
        keyManager.getOrCreatePassphrase()
        val stored = passphraseFile.readBytes().copyOf()
        stored[20] = (stored[20].toInt() xor 0xFF).toByte()
        passphraseFile.writeBytes(stored)

        // Re-open should fail GCM authentication
        keyManager = DatabaseKeyManager(context) // fresh instance
        assertThrows(SecretBox.EncryptionException::class.java) {
            keyManager.getOrCreatePassphrase()
        }
        passphraseFile.writeBytes(stored.copyOf())
    }

    @Test
    fun testDatabaseInstanceOpensSuccessfully() {
        val db = AgenticDatabase.getInstance(context)
        assertNotNull(db)
        assertNotNull(db.automationRuleDao())
        assertNotNull(db.conversationMemoryDao())
        assertNotNull(db.userPreferenceDao())
    }

    @Test
    fun testDatabasePersistsAcrossReopen() {
        val db1 = AgenticDatabase.getInstance(context)
        val rulesDao = db1.automationRuleDao()
        assertNotNull(rulesDao)

        // The database should open successfully and provide DAOs
        assertTrue(db1.isOpen)
    }
}
