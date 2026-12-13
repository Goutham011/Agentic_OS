package com.agenticos.agent.companion

import android.content.Context
import android.util.Log
import com.agenticos.agent.core.companion.CompanionMessage
import com.agenticos.agent.core.companion.MAX_MESSAGE_SIZE
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Node
import com.google.android.gms.wearable.Wearable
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
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Wear OS DataLayer transport using Google Play Services Wearable API.
 *
 * Sends/receives messages to connected Wear OS nodes via the
 * Wearable MessageClient API (datagram-style, fire-and-forget).
 */
class WearableDataLayerTransport(
    private val context: Context,
    private val scope: CoroutineScope,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client: MessageClient = Wearable.getMessageClient(context)
    private val nodesCache = java.util.concurrent.ConcurrentHashMap<String, Node>()
    private val nodeMutex = Mutex()

    // Inbound messages from Wear OS nodes
    private val _incoming = Channel<CompanionMessage>(Channel.BUFFERED)
    val incoming: Flow<CompanionMessage> = _incoming.receiveAsFlow()

    // Connected state (true if at least one node is reachable)
    private val _connected = MutableStateFlow(false)
    val connected = _connected.asStateFlow()

    init {
        // Initial node discovery
        scope.launch(Dispatchers.IO) {
            discoverNodes()
        }
    }

    /**
     * Discover connected Wear OS nodes and cache them.
     */
    private suspend fun discoverNodes() {
        nodeMutex.withLock {
            val nodesTask = Wearable.getNodeClient(context).connectedNodes
            try {
                val nodes = Tasks.await(nodesTask, 5, TimeUnit.SECONDS)
                nodesCache.clear()
                nodes.forEach { nodesCache[it.id] = it }
                _connected.value = nodes.isNotEmpty()
                Log.d(TAG, "Discovered ${nodes.size} Wear OS nodes")
            } catch (e: ExecutionException) {
                Log.w(TAG, "Node discovery failed: ${e.cause?.message ?: e.message}")
                _connected.value = false
            } catch (e: TimeoutException) {
                @Suppress("SwallowedException")
                Log.w(TAG, "Node discovery timed out")
                _connected.value = false
            } catch (e: CancellationException) {
                @Suppress("SwallowedException")
                Log.w(TAG, "Node discovery cancelled")
                _connected.value = false
            }
        }
    }

    /**
     * Send a message to a specific Wear OS node by its ID.
     * Returns true if the message was queued for send.
     */
    suspend fun send(
        deviceId: String,
        message: CompanionMessage,
    ): Boolean {
        return nodeMutex.withLock {
            val node = nodesCache[deviceId]
            if (node == null) {
                Log.w(TAG, "No connected node for deviceId=$deviceId")
                false
            } else {
                val encoded = json.encodeToString(CompanionMessage.serializer(), message)
                if (encoded.length > MAX_MESSAGE_SIZE) {
                    false
                } else {
                    val bytes = encoded.toByteArray()
                    client.sendMessage(node.id, "/companion/message", bytes)
                        .addOnFailureListener { e ->
                            Log.w(TAG, "Send to Wear OS node ${node.id} failed: ${e.message}")
                        }
                    true
                }
            }
        }
    }

    /**
     * Broadcast a message to all connected Wear OS nodes.
     */
    suspend fun broadcast(message: CompanionMessage): Int {
        val encoded = json.encodeToString(CompanionMessage.serializer(), message)
        if (encoded.length > MAX_MESSAGE_SIZE) return 0
        val bytes = encoded.toByteArray()
        var sent = 0
        nodeMutex.withLock {
            nodesCache.values.forEach { node ->
                client.sendMessage(node.id, "/companion/message", bytes)
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Broadcast to ${node.id} failed: ${e.message}")
                    }
                sent++
            }
        }
        return sent
    }

    /**
     * Start listening for incoming messages from Wear OS nodes.
     * Called by the gateway when a Wear OS node is expected to send data.
     */
    fun startListening() {
        scope.launch(Dispatchers.IO) {
            client.addListener(listener())
        }
    }

    fun stopListening() {
        scope.launch(Dispatchers.IO) {
            client.removeListener(listener())
        }
    }

    private fun listener() =
        object : MessageClient.OnMessageReceivedListener {
            override fun onMessageReceived(messageEvent: com.google.android.gms.wearable.MessageEvent) {
                if (messageEvent.path != "/companion/message") return
                try {
                    val text = String(messageEvent.data)
                    val companionMessage = json.decodeFromString(CompanionMessage.serializer(), text)
                    _incoming.trySend(companionMessage)
                } catch (e: kotlinx.serialization.SerializationException) {
                    Log.w(TAG, "Failed to decode Wear OS message: ${e.message}")
                } catch (e: IllegalArgumentException) {
                    Log.w(TAG, "Invalid message data: ${e.message}")
                }
            }
        }

    companion object {
        private const val TAG = "WearableDataLayer"
    }
}
