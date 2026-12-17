package com.agenticos.agent.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.agenticos.agent.models.AutomationRule
import com.agenticos.agent.models.ConversationMemory
import com.agenticos.agent.models.UserPreference
import com.agenticos.agent.utils.Converters
import net.sqlcipher.database.SupportFactory

@Database(
    entities = [
        AutomationRule::class,
        ConversationMemory::class,
        UserPreference::class,
        KgEntity::class,
        KgRelation::class,
        KgObservation::class,
        KgEmbedding::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AgenticDatabase : RoomDatabase() {
    abstract fun automationRuleDao(): AutomationRuleDao

    abstract fun conversationMemoryDao(): ConversationMemoryDao

    abstract fun userPreferenceDao(): UserPreferenceDao

    abstract fun knowledgeGraphDao(): KnowledgeGraphDao

    companion object {
        @Volatile private var INSTANCE: AgenticDatabase? = null
        private const val DB_NAME = "agentic_database"

        /**
         * Get database passphrase derived from device credentials.
         * Creates or retrieves a secure random key stored in app-specific storage.
         * Key is encrypted with user's lock screen credential when available.
         */
        fun getPassphrase(context: Context): ByteArray {
            // Keystore-backed AES-256-GCM passphrase (migrates legacy XOR files
            // in place). Throws on unrecoverable migration so callers degrade
            // to no persistence instead of opening an unencrypted database.
            return DatabaseKeyManager(context.applicationContext).getOrCreatePassphrase()
        }

        fun getInstance(context: Context): AgenticDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabaseWithFallback(context).also { INSTANCE = it }
            }
        }

        /** In-memory fallback (no encryption, no persistence) for disaster recovery. */
        fun getInMemoryInstance(context: Context): AgenticDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.inMemoryDatabaseBuilder(
                    context.applicationContext,
                    AgenticDatabase::class.java,
                )
                    .allowMainThreadQueries()
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it as AgenticDatabase }
            }
        }

        private fun buildDatabaseWithFallback(context: Context): AgenticDatabase {
            return try {
                val db = buildDatabase(context)
                // Force-open to verify passphrase NOW (not lazily on background thread later)
                db.openHelper.writableDatabase.close()
                db
            } catch (e: Exception) {
                android.util.Log.w("AgenticDatabase", "Encrypted database failed, deleting files and retrying", e)
                // Delete corrupted files
                val filesDir = context.filesDir
                listOf("db_passphrase.key", "agentic_database", "agentic_database-wal", "agentic_database-shm")
                    .forEach { java.io.File(filesDir, it).delete() }
                // Retry once with fresh files
                try {
                    val db = buildDatabase(context)
                    db.openHelper.writableDatabase.close()
                    db
                } catch (e2: Exception) {
                    android.util.Log.e("AgenticDatabase", "Encrypted database retry failed, using in-memory fallback", e2)
                    // Last resort: in-memory database
                    Room.inMemoryDatabaseBuilder(
                        context.applicationContext,
                        AgenticDatabase::class.java,
                    )
                        .allowMainThreadQueries()
                        .fallbackToDestructiveMigration()
                        .build()
                }
            }
        }

        private fun buildDatabase(context: Context): AgenticDatabase {
            val passphrase = getPassphrase(context)
            val factory = SupportFactory(passphrase)

            return Room.databaseBuilder(
                context.applicationContext,
                AgenticDatabase::class.java,
                DB_NAME,
            )
                .openHelperFactory(factory)
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
