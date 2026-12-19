package dev.vitals.net

import dev.vitals.Conn
import dev.vitals.Snapshot
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.serialization.json.Json
import okhttp3.*
import java.util.concurrent.TimeUnit

/** One WebSocket session with auto-reconnect. Emits snapshots, connection state and ping RTT. */
class VitalsClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(15, TimeUnit.SECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }

    val state = MutableStateFlow<Conn>(Conn.Idle)
    val pingMs = MutableStateFlow<Int?>(null)

    sealed interface Event { data class Snap(val s: Snapshot) : Event; data class Pong(val rttMs: Int) : Event }

    fun stream(host: String, port: Int = 8765): Flow<Snapshot> = callbackFlow {
        var attempt = 0
        var ws: WebSocket? = null
        var pinger: Job? = null
        var closed = false
        val sentAt = HashMap<Long, Long>()

        fun connect() {
            if (closed) return
            state.value = Conn.Connecting(host)
            ws = http.newWebSocket(Request.Builder().url("ws://$host:$port/ws").build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    attempt = 0; state.value = Conn.Live(host)
                    pinger?.cancel()
                    pinger = launch {
                        var n = 0L
                        while (isActive) {
                            n++; sentAt[n] = System.nanoTime(); webSocket.send("ping:$n"); delay(2000)
                        }
                    }
                }
                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (text.startsWith("pong:")) {
                        val n = text.substring(5).toLongOrNull() ?: return
                        sentAt.remove(n)?.let { pingMs.value = ((System.nanoTime() - it) / 1_000_000).toInt() }
                        return
                    }
                    runCatching { json.decodeFromString<Snapshot>(text) }.onSuccess { trySend(it) }
                }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = retry(t.message ?: "error")
                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = retry("closed")
            })
        }
        fun scheduleReconnect() {
            launch { delay((1000L * (1 shl attempt.coerceAtMost(4))).coerceAtMost(15000)); attempt++; connect() }
        }
        retryHook = { reason ->
            pinger?.cancel(); pingMs.value = null
            if (!closed) { state.value = Conn.Failed(host, reason); scheduleReconnect() }
        }
        connect()
        awaitClose { closed = true; pinger?.cancel(); ws?.close(1000, null); state.value = Conn.Idle; pingMs.value = null }
    }

    private var retryHook: (String) -> Unit = {}
    private fun retry(reason: String) = retryHook(reason)
}
