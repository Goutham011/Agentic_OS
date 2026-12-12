package com.agenticos.agent.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.agenticos.agent.utils.ModelDownloader
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class ModelDownloadActivity : ComponentActivity() {
    private lateinit var downloader: ModelDownloader

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        downloader = ModelDownloader(this)
        setContent {
            MaterialTheme {
                ModelDownloadScreen(
                    downloader = downloader,
                    onDownloadComplete = { finish() },
                )
            }
        }
    }
}

@Composable
fun ModelDownloadScreen(
    downloader: ModelDownloader,
    onDownloadComplete: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var downloadError by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf(0f) }
    var downloadCompleted by remember { mutableStateOf(false) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(downloader) {
        downloader.progress.collectLatest { p ->
            progress = p.progress
            downloadError = p.error
            if (p.isComplete) downloadCompleted = true
        }
    }

    val isDownloading = downloadJob?.isActive == true

    Scaffold { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Download Gemma 2B Model", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "Size: ~2.5GB\nFormat: int8 quantized .tflite\nPurpose: On-device LLM inference",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(modifier = Modifier.height(24.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        downloadError = null
                        downloadCompleted = false
                        downloadJob =
                            scope.launch {
                                downloader.downloadGemma2B()
                            }
                    },
                    enabled = !isDownloading && !downloadCompleted,
                ) {
                    Text(if (downloadCompleted) "Model Downloaded" else "Download Model")
                }
                OutlinedButton(
                    onClick = {
                        downloadJob?.cancel()
                        downloadJob = null
                    },
                    enabled = isDownloading,
                ) {
                    Text("Cancel")
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            downloadError?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (downloadCompleted) {
                Text("Model ready.", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onDownloadComplete) { Text("Continue") }
            }
        }
    }
}
