package com.example.network

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class SocketConnectionState(val label: String) {
    DISCONNECTED("Standby"),
    CONNECTING("Connecting"),
    CONNECTED("Live"),
    ERROR("Error")
}

data class SocketFrame(
    val direction: Direction,
    val payload: String,
    val timestampMillis: Long = System.currentTimeMillis()
) {
    enum class Direction { IN, OUT, SYSTEM }
}

data class SocketSnapshot(
    val state: SocketConnectionState = SocketConnectionState.DISCONNECTED,
    val endpoint: String = "",
    val lastLatencyMs: Long? = null,
    val framesSent: Int = 0,
    val framesReceived: Int = 0,
    val errorMessage: String? = null
)

class LiveSocketClient {
    private val client = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var lastPingSentAt: Long? = null

    private val _snapshot = MutableStateFlow(SocketSnapshot())
    val snapshot: StateFlow<SocketSnapshot> = _snapshot.asStateFlow()

    private val _frames = MutableSharedFlow<SocketFrame>(extraBufferCapacity = 64)
    val frames: SharedFlow<SocketFrame> = _frames.asSharedFlow()

    private val _recentFrames = MutableStateFlow<List<SocketFrame>>(emptyList())
    val recentFrames: StateFlow<List<SocketFrame>> = _recentFrames.asStateFlow()

    fun connect(rawUrl: String): Result<Unit> {
        val url = rawUrl.trim()
        if (!url.startsWith("wss://") && !url.startsWith("ws://")) {
            val message = "Endpoint must start with wss:// or ws://"
            _snapshot.value = SocketSnapshot(
                state = SocketConnectionState.ERROR,
                endpoint = url,
                errorMessage = message
            )
            return Result.failure(IllegalArgumentException(message))
        }

        disconnect(quiet = true)
        _snapshot.value = SocketSnapshot(
            state = SocketConnectionState.CONNECTING,
            endpoint = url
        )
        recordFrame(SocketFrame(SocketFrame.Direction.SYSTEM, "Dialing $url"))

        val request = try {
            Request.Builder().url(url).build()
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Invalid WebSocket URL"
            _snapshot.value = SocketSnapshot(
                state = SocketConnectionState.ERROR,
                endpoint = url,
                errorMessage = msg
            )
            return Result.failure(e)
        }

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _snapshot.value = _snapshot.value.copy(
                    state = SocketConnectionState.CONNECTED,
                    errorMessage = null
                )
                recordFrame(SocketFrame(SocketFrame.Direction.SYSTEM, "Connected (HTTP ${response.code})"))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val pingAt = lastPingSentAt
                val measuredLatency = if (pingAt != null && text.contains("nexus-ping")) {
                    lastPingSentAt = null
                    (System.currentTimeMillis() - pingAt).coerceAtLeast(1L)
                } else {
                    _snapshot.value.lastLatencyMs
                }
                _snapshot.value = _snapshot.value.copy(
                    framesReceived = _snapshot.value.framesReceived + 1,
                    lastLatencyMs = measuredLatency
                )
                recordFrame(SocketFrame(SocketFrame.Direction.IN, text.take(400)))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                recordFrame(
                    SocketFrame(
                        SocketFrame.Direction.SYSTEM,
                        "Closing ($code): ${reason.ifBlank { "remote close" }}"
                    )
                )
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _snapshot.value = _snapshot.value.copy(state = SocketConnectionState.DISCONNECTED)
                recordFrame(SocketFrame(SocketFrame.Direction.SYSTEM, "Socket closed ($code)"))
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val message = t.localizedMessage ?: "Connection failed"
                _snapshot.value = _snapshot.value.copy(
                    state = SocketConnectionState.ERROR,
                    errorMessage = message
                )
                recordFrame(SocketFrame(SocketFrame.Direction.SYSTEM, "Error: $message"))
            }
        })

        return Result.success(Unit)
    }

    fun send(payload: String): Boolean {
        val clean = payload.trim()
        if (clean.isEmpty()) return false
        val ws = webSocket ?: return false
        val ok = ws.send(clean)
        if (ok) {
            _snapshot.value = _snapshot.value.copy(framesSent = _snapshot.value.framesSent + 1)
            recordFrame(SocketFrame(SocketFrame.Direction.OUT, clean.take(400)))
        }
        return ok
    }

    fun sendPing(): Boolean {
        val stamp = System.currentTimeMillis()
        lastPingSentAt = stamp
        return send("{\"type\":\"nexus-ping\",\"ts\":$stamp}")
    }

    fun disconnect(quiet: Boolean = false) {
        webSocket?.close(1000, "Client disconnected")
        webSocket = null
        if (!quiet) {
            _snapshot.value = _snapshot.value.copy(state = SocketConnectionState.DISCONNECTED)
            recordFrame(SocketFrame(SocketFrame.Direction.SYSTEM, "Disconnected by operator"))
        }
    }

    fun release() {
        disconnect(quiet = true)
        client.dispatcher.executorService.shutdown()
    }

    private fun recordFrame(frame: SocketFrame) {
        _frames.tryEmit(frame)
        val updated = (_recentFrames.value + frame).takeLast(40)
        _recentFrames.value = updated
    }
}
