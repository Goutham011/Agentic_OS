package com.agenticos.agent.utils

import android.content.Context
import android.util.Log
import com.agenticos.agent.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import okhttp3.CertificatePinner
import okhttp3.OkHttpClient
import okhttp3.Request
import okio.buffer
import okio.sink
import java.io.File
import java.security.MessageDigest

/**
 * Downloads LLM models with progress tracking and SHA-256 integrity verification.
 *
 * Usage:
 *   val downloader = ModelDownloader(context)
 *   val job = downloader.downloadModel(MODEL_URL, EXPECTED_HASH, DESTINATION_FILE)
 *   downloader.progress.collect { update -> // show progress UI }
 */
class ModelDownloader(
    private val context: Context,
) {
    companion object {
        private const val TAG = "ModelDownloader"
        private const val CHUNK_SIZE = 8 * 1024L // 8KB chunks for progress tracking

        // ===== GEMMA 2B INT8 MODEL CONFIGURATION =====
        // TODO: Update these after downloading the model from HF
        // Download URL: https://huggingface.co/litert-community/Gemma2-2B-IT/resolve/main/<filename>
        // After accepting Gemma license at https://huggingface.co/litert-community/Gemma2-2B-IT
        const val GEMMA_2B_URL = "https://huggingface.co/litert-community/Gemma2-2B-IT/resolve/main/Gemma2-2B-IT_seq128_q8_ekv1280.tflite"

        // Computed SHA-256 hash of the downloaded file - UPDATE AFTER DOWNLOAD
        // Run: shasum -a 256 <downloaded_file>
        val GEMMA_2B_EXPECTED_HASH = BuildConfig.GEMMA_2B_MODEL_HASH

        // Model filename in app's internal storage
        const val GEMMA_2B_FILENAME = "gemma_2b_int8.tflite"

        // Model size estimate (used for progress calculation)
        // Actual size will be determined from Content-Length header
        const val MODEL_SIZE_BYTES = 2_587L * 1024 * 1024 // ~2.5GB for int8 quantized

        // SEC-4: TLS certificate pins for huggingface.co — leaf, Amazon
        // intermediate, and Amazon root (rotation-tolerant: any match passes).
        // Keep in sync with res/xml/network_security_config.xml; see its
        // header comment for the rotation procedure.
        val certificatePinner =
            CertificatePinner.Builder()
                .add(
                    "huggingface.co",
                    "sha256/2MqLa/44pZTt+hMDJgp71yGHBqOjWTnulG4H5xsmyQk=",
                    "sha256/DxH4tt40L+eduF6szpY6TONlxhZhBd+pJ9wbHlQ2fuw=",
                    "sha256/++MBgDH5WGvL9Bcn5Be30cRcL0f5O+NyoXuWtQdX1aI=",
                )
                .build()
    }

    data class DownloadProgress(
        val bytesDownloaded: Long,
        val totalBytes: Long,
        // 0.0 to 1.0
        val progress: Float,
        val isComplete: Boolean = false,
        val error: String? = null,
    )

    private val client =
        OkHttpClient.Builder()
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .certificatePinner(certificatePinner)
            .build()

    private val _progress = MutableStateFlow(DownloadProgress(0, 0, 0f))
    val progress: StateFlow<DownloadProgress> = _progress

    /**
     * Downloads a model file from the given URL and verifies its integrity.
     * @param url Direct download URL (supports HF resolve URLs)
     * @param expectedHash SHA-256 hash for integrity verification
     * @param outputFile Destination file (will be created/overwritten)
     * @return true if download and verification succeeded
     */
    suspend fun downloadModel(
        url: String,
        expectedHash: String,
        outputFile: File,
    ): Boolean {
        if (expectedHash.isBlank()) {
            val error = "Download refused: no expected SHA-256 hash configured (set GEMMA_2B_MODEL_HASH before building)"
            Log.e(TAG, error)
            _progress.value = DownloadProgress(0, 0, 0f, false, error)
            return false
        }
        return try {
            Log.d(TAG, "Starting download from: $url")
            _progress.value = DownloadProgress(0, 0, 0f)

            val token = context.getSharedPreferences("agentic_os", Context.MODE_PRIVATE).getString("hf_model_token", "").orEmpty()

            val request =
                Request.Builder()
                    .url(url)
                    .addHeader("User-Agent", "AgenticOS/1.0")
                    .apply {
                        // Gated HF repos need a token; empty token = anonymous (public files only)
                        if (token.isNotEmpty()) {
                            header("Authorization", "Bearer $token")
                        }
                    }
                    .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                val error = "Download failed: HTTP ${response.code}"
                Log.e(TAG, error)
                _progress.value = DownloadProgress(0, 0, 0f, false, error)
                return false
            }

            val totalSize = response.body?.contentLength() ?: MODEL_SIZE_BYTES
            _progress.value = DownloadProgress(0, totalSize, 0f)

            val sha256 = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L

            // Create parent directories if needed
            outputFile.parentFile?.mkdirs()

            val buffer = ByteArray(CHUNK_SIZE.toInt())
            response.body?.source()?.use { source ->
                val sink = outputFile.sink().buffer()
                while (true) {
                    val read = source.read(buffer)
                    if (read == -1) break

                    sink.write(buffer, 0, read)
                    sha256.update(buffer, 0, read)
                    downloadedBytes += read

                    val progress = if (totalSize > 0) downloadedBytes.toFloat() / totalSize else 0f
                    _progress.value = DownloadProgress(downloadedBytes, totalSize, progress)
                }
                sink.flush()
            }

            // Compute actual hash
            val actualHash = sha256.digest().joinToString("") { "%02x".format(it) }
            Log.d(TAG, "Downloaded: ${outputFile.length()} bytes, SHA-256: $actualHash")

            // Verify hash
            if (actualHash != expectedHash.lowercase()) {
                val error = "Hash mismatch! Expected: $expectedHash, Got: $actualHash"
                Log.e(TAG, error)
                outputFile.delete()
                _progress.value = DownloadProgress(downloadedBytes, totalSize, 0f, false, error)
                return false
            }

            _progress.value = DownloadProgress(downloadedBytes, totalSize, 1f, true)
            Log.i(TAG, "Model downloaded and verified successfully")
            return true
        } catch (e: Exception) {
            val error = "Download error: ${e.message}"
            Log.e(TAG, error, e)
            _progress.value = DownloadProgress(0, 0, 0f, false, error)
            return false
        }
    }

    /**
     * Gets the file path for a model in app's internal files directory
     */
    fun getModelFilePath(modelFilename: String): File {
        return File(context.filesDir, "models/$modelFilename")
    }

    /**
     * Checks if a model file exists and is valid
     */
    fun isModelAvailable(modelFilename: String): Boolean {
        val file = getModelFilePath(modelFilename)
        return file.exists() && file.length() > 1_000_000 // At least 1MB
    }

    /**
     * Deletes a model file (for cache clearing or model updates)
     */
    fun deleteModel(modelFilename: String): Boolean {
        val file = getModelFilePath(modelFilename)
        return if (file.exists()) file.delete() else true
    }

    /**
     * Downloads Gemma 2B model with progress tracking
     */
    suspend fun downloadGemma2B(): Boolean {
        val outputFile = getModelFilePath(GEMMA_2B_FILENAME)
        return downloadModel(GEMMA_2B_URL, GEMMA_2B_EXPECTED_HASH, outputFile)
    }
}
