package com.agenticos.agent.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore-backed key manager for database passphrase protection.
 *
 * Ciphertext format:
 * [version:1 byte | IV:12 bytes | ciphertext+tag: (len+16) bytes]
 *
 * - version = 1 → AES-256-GCM
 * - version = 0 → legacy XOR (migration only, see LegacyXorCrypto)
 *
 * This class is JVM-testable when constructed with a [SecretKey] directly.
 * On Android, use [DatabaseKeyManager] (the Android-specific subclass) which
 * additionally handles Keystore key generation and file I/O.
 */
class SecretBox(
    private val key: SecretKey,
    private val aad: ByteArray,
) {
    companion object {
        const val VERSION_GCM = 1
        const val IV_LENGTH = 12
        const val GCM_TAG_BITS = 128
        const val LEGACY_VERSION = 0

        /** Legacy XOR-encrypted passphrase length (32 bytes). */
        const val LEGACY_XOR_LENGTH = 32
    }

    class EncryptionException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

    /**
     * Encrypts [plaintext] and returns a versioned, self-describing ciphertext.
     */
    fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        // Android Keystore doesn't support caller-provided IVs for GCM mode.
        // Let the cipher generate the IV internally.
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(aad)
        val ciphertextAndTag = cipher.doFinal(plaintext)
        val iv = cipher.iv
        return byteArrayOf(VERSION_GCM.toByte()) + iv + ciphertextAndTag
    }

    /**
     * Decrypts a versioned ciphertext. Returns [plaintext] after verifying the
     * GCM authentication tag. Throws [EncryptionException] on tampering or
     * unknown versions.
     */
    fun decrypt(ciphertext: ByteArray): ByteArray {
        if (ciphertext.isEmpty() || ciphertext[0] != VERSION_GCM.toByte()) {
            throw EncryptionException("Unknown or missing ciphertext version")
        }
        if (ciphertext.size < 1 + IV_LENGTH + 1) {
            throw EncryptionException("Ciphertext too short")
        }
        val iv = ciphertext.copyOfRange(1, 1 + IV_LENGTH)
        val encrypted = ciphertext.copyOfRange(1 + IV_LENGTH, ciphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(aad)
        return try {
            cipher.doFinal(encrypted)
        } catch (e: Exception) {
            throw EncryptionException("GCM authentication failed (tampered or wrong key)", e)
        }
    }
}

/**
 * Legacy XOR implementation retained only for one-time migration.
 *
 * The original `AgenticDatabase.kt` XOR-encrypted the passphrase using a key derived
 * from SHA-256("AgenticOSEncryption${ANDROID_ID}"). This class reproduces that
 * key so that existing on-disk ciphertexts can be decrypted, re-encrypted with
 * AES-256-GCM, and atomically replaced.
 *
 * Marked @Deprecated — must be removed after all known legacy files are migrated.
 */
@Deprecated("Migrate to SecretBox AES-GCM; do not use in new code", ReplaceWith("SecretBox"))
object LegacyXorCrypto {
    fun encrypt(
        passphrase: ByteArray,
        androidId: String,
    ): ByteArray {
        val key = sha256("AgenticOSEncryption$androidId")
        return passphrase.mapIndexed { i, b ->
            (b.toInt() xor key[i % key.size].toInt()).toByte()
        }.toByteArray()
    }

    fun decrypt(
        ciphertext: ByteArray,
        androidId: String,
    ): ByteArray {
        val key = sha256("AgenticOSEncryption$androidId")
        return ciphertext.mapIndexed { i, b ->
            (b.toInt() xor key[i % key.size].toInt()).toByte()
        }.toByteArray()
    }

    private fun sha256(value: String): ByteArray = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
}

/**
 * Android-specific key manager: generates/retrieves a non-exportable
 * AndroidKeyStore AES-256 key, persists an encrypted passphrase to
 * `db_passphrase.key`, and migrates legacy XOR files.
 */
class DatabaseKeyManager(context: Context) {
    companion object {
        private const val TAG = "DatabaseKeyManager"
        const val KEY_ALIAS = "com.agenticos.agent.db_passphrase_key"
        const val PASSPHRASE_FILE = "db_passphrase.key"
        const val AAD = "AgenticOS/SQLCipherPassphrase/v1"

        /** Legacy XOR passphrase length: 32 bytes (SHA-256 digest). */
        const val LEGACY_LENGTH = 32
    }

    private val context: Context = context.applicationContext
    private val filesDir: File get() = context.filesDir

    // --- Keystore key management ---

    private fun getOrCreateKey(): SecretKey {
        val keystore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        var key = keystore.getKey(KEY_ALIAS, null) as? SecretKey

        if (key == null) {
            Log.d(TAG, "Generating new AndroidKeyStore AES-256-GCM key: $KEY_ALIAS")
            key = generateKey()
        }
        return key
    }

    private fun generateKey(): SecretKey {
        val kg =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                KeyGenerator.getInstance("AES", "AndroidKeyStore")
            } else {
                @Suppress("DEPRECATION")
                KeyGenerator.getInstance("AES")
            }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @SuppressLint("ObsoleteSdkInt")
            val spec =
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .setUserAuthenticationRequired(false)
                    .build()
            kg.init(spec)
        } else {
            kg.init(256, SecureRandom())
        }

        return kg.generateKey()
    }

    // --- Passphrase operations ---

    /**
     * Returns a 32-byte database passphrase, creating or migrating it as needed.
     *
     * Migration flow:
     *  1. No file → generate passphrase, encrypt with GCM, write atomically.
     *  2. Legacy file (32 bytes) → XOR-decrypt with legacy key, re-encrypt with GCM,
     *     verify round-trip, atomically replace.
     *  3. GCM file → decrypt and verify.
     */
    fun getOrCreatePassphrase(): ByteArray {
        val key = getOrCreateKey()
        val box = SecretBox(key, AAD.toByteArray(Charsets.UTF_8))
        val file = File(filesDir, PASSPHRASE_FILE)

        if (!file.exists()) {
            Log.d(TAG, "Creating new encrypted database passphrase")
            val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
            writeAtomically(file, box.encrypt(passphrase))
            return passphrase
        }

        val stored = file.readBytes()

        if (stored.size == LEGACY_LENGTH) {
            // Legacy XOR file — migrate to GCM
            Log.d(TAG, "Migrating legacy XOR-encrypted passphrase to AES-GCM")
            return migrateLegacyXor(box, file, stored, key)
        }

        // GCM file
        return box.decrypt(stored)
    }

    private fun migrateLegacyXor(
        box: SecretBox,
        file: File,
        legacyCiphertext: ByteArray,
        key: SecretKey,
    ): ByteArray {
        // Legacy XOR requires ANDROID_ID. If unavailable, fail securely.
        val androidId =
            getAndroidId() ?: run {
                throw SecurityException(
                    "Cannot migrate legacy passphrase: ANDROID_ID unavailable. " +
                        "Manual recovery required — see database migration documentation.",
                )
            }

        val legacyPassphrase = LegacyXorCrypto.decrypt(legacyCiphertext, androidId)

        // Verify: re-encrypt and decrypt should round-trip
        val gcmCiphertext = box.encrypt(legacyPassphrase)
        val roundTrip = box.decrypt(gcmCiphertext)
        if (!roundTrip.contentEquals(legacyPassphrase)) {
            throw SecurityException("Migration verification failed: round-trip mismatch")
        }

        writeAtomically(file, gcmCiphertext)
        Log.d(TAG, "Legacy XOR passphrase migrated to AES-GCM")
        return legacyPassphrase
    }

    @SuppressLint("HardwareIds")
    private fun getAndroidId(): String? =
        try {
            android.provider.Settings.Secure.getString(
                context.contentResolver,
                android.provider.Settings.Secure.ANDROID_ID,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read ANDROID_ID", e)
            null
        }

    /**
     * Writes [data] atomically: writes to a temp file first, then renames over
     * [file]. An interrupted migration can be safely retried — a failed rename
     * never corrupts the existing file.
     */
    private fun writeAtomically(
        file: File,
        data: ByteArray,
    ) {
        val tmp = File(filesDir, "${file.name}.tmp")
        tmp.writeBytes(data)
        tmp.setReadable(true, false)
        if (!tmp.renameTo(file)) {
            tmp.delete()
            error("Failed to atomically replace ${file.name}")
        }
    }
}
