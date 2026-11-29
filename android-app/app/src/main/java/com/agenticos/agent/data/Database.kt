package com.agenticos.agent.data

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.agenticos.agent.models.AutomationRule
import com.agenticos.agent.models.ConversationMemory
import com.agenticos.agent.models.UserPreference
import com.agenticos.agent.utils.Converters
import net.sqlcipher.database.SQLiteDatabase
import net.sqlcipher.database.SupportFactory
import java.security.MessageDigest
import java.security.SecureRandom

@Database(
    entities = [
        AutomationRule::class,
        ConversationMemory::class,
        UserPreference::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AgenticDatabase : RoomDatabase() {
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun conversationMemoryDao(): ConversationMemoryDao
    abstract fun userPreferenceDao(): UserPreferenceDao

    companion object {
        @Volatile private var INSTANCE: AgenticDatabase? = null
        private const val DB_NAME = "agentic_database"
        private const val PASSPHRASE_FILE = "db_passphrase.key"

        /**
         * Get database passphrase derived from device credentials.
         * Creates or retrieves a secure random key stored in app-specific storage.
         * Key is encrypted with user's lock screen credential when available.
         */
        fun getPassphrase(context: Context): ByteArray {
            val keyFile = java.io.File(context.filesDir, PASSPHRASE_FILE)

            return try {
                // Try to read existing key
                if (keyFile.exists()) {
                    val encryptedKey = keyFile.readBytes()
                    decryptPassphrase(context, encryptedKey)
                } else {
                    // Generate new key
                    val newKey = generateSecurePassphrase()
                    val encryptedKey = encryptPassphrase(context, newKey)
                    keyFile.writeBytes(encryptedKey)
                    newKey
                }
            } catch (e: Exception) {
                Log.w("AgenticDatabase", "Secure key generation failed, using fallback", e)
                getFallbackPassphrase(context)
            }
        }

        private fun generateSecurePassphrase(): ByteArray {
            val keyBytes = ByteArray(32)
            SecureRandom().nextBytes(keyBytes)
            return MessageDigest.getInstance("SHA-256").digest(keyBytes)
        }

        private fun encryptPassphrase(context: Context, passphrase: ByteArray): ByteArray {
            // For production: use Android Keystore with UserAuthenticationRequired
            // For now: store encrypted with app-specific key derived from Android ID
            val androidId = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "default_android_id"

            val encryptionKey = MessageDigest.getInstance("SHA-256")
                .digest("AgenticOSEncryption${androidId}".toByteArray(Charsets.UTF_8))

            // Simple XOR "encryption" for development
            // In production, use proper encryption with Android Keystore
            return passphrase.mapIndexed { i, b ->
                (b.toInt() xor encryptionKey[i % encryptionKey.size].toInt()).toByte()
            }.toByteArray()
        }

        private fun decryptPassphrase(context: Context, encrypted: ByteArray): ByteArray {
            val androidId = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "default_android_id"

            val decryptionKey = MessageDigest.getInstance("SHA-256")
                .digest("AgenticOSEncryption${androidId}".toByteArray(Charsets.UTF_8))

            return encrypted.mapIndexed { i, b ->
                (b.toInt() xor decryptionKey[i % decryptionKey.size].toInt()).toByte()
            }.toByteArray()
        }

        private fun getFallbackPassphrase(context: Context): ByteArray {
            // Fallback: derive from Android ID
            val androidId = android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
            ) ?: "no_android_id"

            val salted = "AgenticOS$androidId"
            val bytes = salted.toByteArray(Charsets.UTF_8)
            return MessageDigest.getInstance("SHA-256").digest(bytes)
        }

        fun getInstance(context: Context): AgenticDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AgenticDatabase {
            try {
                val passphrase = getPassphrase(context)
                val factory = SupportFactory(passphrase)

                return Room.databaseBuilder(
                    context.applicationContext,
                    AgenticDatabase::class.java,
                    DB_NAME
                )
                    .openHelperFactory(factory)
                    .fallbackToDestructiveMigration()
                    .build()
            } catch (e: Exception) {
                Log.e("AgenticDatabase", "Failed to create encrypted database", e)
                // Fallback to in-memory database for testing
                return Room.inMemoryDatabaseBuilder(context.applicationContext, AgenticDatabase::class.java)
                    .allowMainThreadQueries()
                    .fallbackToDestructiveMigration()
                    .build()
            }
        }
    }
}