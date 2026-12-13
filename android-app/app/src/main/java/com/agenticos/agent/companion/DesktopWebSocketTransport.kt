package com.agenticos.agent.companion

import android.util.Log
import com.agenticos.agent.core.companion.CompanionMessage
import com.agenticos.agent.core.companion.MAX_MESSAGE_SIZE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/**
 * Desktop companion WebSocket transport.
 *
 * Acts as the phone-side WebSocket client that connects to a desktop
 * companion server (or accepts inbound connections via [incoming]).
 * Handles connection lifecycle, message routing, and reconnection.
 */
class DesktopWebSocketTransport(
    private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

    // Desktop companion server URL (configurable via SharedPreferences later)
    private val _desktopUrl = MutableStateFlow<String?>(null)
    val desktopUrl = _desktopUrl.asStateFlow()

    // Inbound messages from the desktop
    private val _incoming = Channel<CompanionMessage>(Channel.BUFFERED)
    val incoming: Flow<CompanionMessage> = _incoming.receiveAsFlow()

    // Connection state
    private val _connected = MutableStateFlow(false)
    val connected = _connected.asStateFlow()

    private var webSocket: WebSocket? = null
    private val sendMutex = Mutex()

    /**
     * Configure the desktop companion URL and connect.
     * Expected URL format: "ws://<host>:<port>"
     */
    fun connect(url: String) {
        _desktopUrl.value = url
        scope.launch(Dispatchers.IO) {
            val request =
                Request.Builder()
                    .url(url)
                    .build()
            webSocket = client.newWebSocket(request, desktopListener())
        }
    }

    fun disconnect() {
        webSocket?.close(1000, "Disconnect")
        webSocket = null
        _connected.value = false
    }

    /**
     * Send a message to the desktop companion.
     * Returns true if the message was queued for send.
     */
    suspend fun send(message: CompanionMessage): Boolean {
        val ws = webSocket
        if (ws == null) return false
        if (!_connected.value) return false
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        if (encoded.length > MAX_MESSAGE_SIZE) return false
        sendMutex.withLock { ws.send(encoded) }
        return true
    }

    private fun desktopListener() =
        object : WebSocketListener() {
            override fun onOpen(
                webSocket: WebSocket,
                response: Response,
            ) {
                _connected.value = true
                Log.d(TAG, "Desktop companion connected")
            }

            override fun onMessage(
                webSocket: WebSocket,
                text: String,
            ) {
                try {
                    val message = json.decodeFromString(CompanionMessage.serializer(), text)
                    _incoming.trySend(message)
                } catch (e: kotlinx.serialization.SerializationException) {
                    Log.w(TAG, "Failed to decode desktop message: ${e.message}")
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Invalid message data: ${e.message}")
                }
            }

            override fun onClosing(
                webSocket: WebSocket,
                code: Int,
                reason: String,
            ) {
                _connected.value = false
                webSocket.close(code, reason)
            }

            override fun onFailure(
                webSocket: WebSocket,
                t: Throwable,
                response: Response?,
            ) {
                _connected.value = false
                Log.w(TAG, "Desktop WebSocket failure: ${t.message}")
            }
        }

    companion object {
        private const val TAG = "DesktopWebSocket"
        const val DEFAULT_DESKTOP_PORT = 8765
    }
}
