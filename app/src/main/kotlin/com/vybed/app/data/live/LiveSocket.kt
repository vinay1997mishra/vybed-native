package com.vybed.app.data.live

import com.vybed.app.data.AppContext
import com.vybed.app.data.api.ApiOrigin
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Live socket — Cloudflare Durable Objects WebSocket (Phase 1, Part B,
 * restored ready-only in the Phase 8 follow-up).
 *
 * READY-ONLY: the client, channels, reconnect and ping are built and
 * unit-tested, but NOTHING in the app constructs it yet — no session
 * token exists locally, no socket is opened, no event is sent or
 * received. The connect step (Phase 9 API client for the token +
 * one wiring call) turns it live with no rework: the constructor takes
 * a token provider + an origin provider, so no prefs object or
 * singleton is needed.
 *
 * Restored from `parked-backend/data/live/LiveSocket.kt` with ONE
 * change: the parked constructor took the parked `AppPrefs` (the
 * Flutter-shared prefs file); this one takes providers, so the live
 * client does not depend on any prefs file. Everything else —
 * backoff, URL building, ping, reconnect, handlers — is verbatim.
 *
 * Mirrors the Dart `LiveSocket` (`lib/infra/live_socket.dart`):
 * one `LiveChannel` Durable Object per channel, channels
 * `room:<roomId>`, `user:<userId>`, `game:<gameKey>`. URL: the Worker
 * origin with `https://` -> `wss://`, path `/ws/rooms/<id>` |
 * `/ws/users/<id>` | `/ws/games/<key>`, query `?token=<session JWT>`.
 *
 * The client sends only `{"type":"ping"}` (every 25 s; the server
 * answers `{"type":"pong"}`). All real events arrive because the
 * Worker broadcasts to the DO right after the matching HTTP write
 * succeeds. Live scope: room messages, DM, games, DP, name, entry
 * effect, frame, chat bubble, seats, room DP/name, game bets, wallet,
 * gifts. NOT live: diamonds (6 s poll).
 *
 * Reconnect: exponential backoff, 1 s doubling to max 30 s
 * ([backoffDelayMs]). Several channels can be live at once, and
 * several handlers can listen to the same channel — handlers are a
 * set per channel.
 *
 * Threading: OkHttp invokes the listener (and therefore the
 * handlers) on its own reader thread. Handlers must post to the main
 * thread themselves if they touch UI/state. [disconnectAll] is for
 * sign-out.
 */
class LiveSocket(
    private val tokenProvider: () -> String?,
    private val originProvider: () -> String,
    private val okHttpClient: OkHttpClient = OkHttpClient(),
) {

    companion object {
        /** Ping interval — 25 s, same as Dart. */
        const val PING_INTERVAL_SECONDS: Long = 25L

        const val MIN_BACKOFF_MS: Long = 1_000L
        const val MAX_BACKOFF_MS: Long = 30_000L

        /**
         * Pure backoff math (unit-testable): attempt 0 -> 1 s, then
         * doubling, clamped at 30 s. Sequence: 1000, 2000, 4000,
         * 8000, 16000, 30000, 30000, ...
         */
        fun backoffDelayMs(attempt: Int): Long {
            if (attempt <= 0) return MIN_BACKOFF_MS
            val shift = minOf(attempt, 5)
            return minOf(MIN_BACKOFF_MS * (1L shl shift), MAX_BACKOFF_MS)
        }

        /**
         * Pure URL building (unit-testable): origin + channel + token
         * -> the WebSocket URL. Mirrors the Dart `_open()` logic.
         */
        fun buildWebSocketUrl(origin: String, channel: String, token: String): String {
            val wsOrigin = ApiOrigin.toWebSocketOrigin(origin)
            val path = when {
                channel.startsWith("room:") ->
                    "rooms/${URLEncoder.encode(channel.substring(5), "UTF-8")}"
                channel.startsWith("user:") ->
                    "users/${URLEncoder.encode(channel.substring(5), "UTF-8")}"
                else ->
                    "games/${URLEncoder.encode(channel.substring(5), "UTF-8")}"
            }
            return "$wsOrigin/ws/$path?app=${AppContext.APP_ID}" +
                "&token=${URLEncoder.encode(token, "UTF-8")}"
        }
    }

    private class ChannelConn {
        var socket: WebSocket? = null
        var opening: Boolean = false
        var pingFuture: ScheduledFuture<*>? = null
        var reconnectFuture: ScheduledFuture<*>? = null
        val handlers = mutableSetOf<(String) -> Unit>()
        var wantConnected: Boolean = false
        var reconnectAttempt: Int = 0
    }

    private val lock = Any()
    private val channels = mutableMapOf<String, ChannelConn>()

    /** Single-thread scheduler for pings + reconnect timers. */
    private val scheduler: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "vybed-live-socket").apply { isDaemon = true }
        }

    fun isConnected(channel: String): Boolean =
        synchronized(lock) { channels[channel]?.socket != null }

    /**
     * Opens (or reuses) the socket for [channel]. Idempotent: calling
     * it twice for the same channel does not open a second socket.
     * Handlers are registered separately with [setHandler].
     * Does nothing when there is no session token (mirrors Dart).
     */
    fun connect(channel: String) {
        synchronized(lock) {
            channels.getOrPut(channel) { ChannelConn() }.also { it.wantConnected = true }
        }
        open(channel)
    }

    /**
     * Registers [handler] for [channel]. The handler receives the raw
     * event JSON string. May be called before [connect] — the handler
     * is kept and used once the socket opens. Multiple handlers per
     * channel are allowed (several screens can share one channel).
     */
    fun setHandler(channel: String, handler: (String) -> Unit) {
        synchronized(lock) {
            channels.getOrPut(channel) { ChannelConn() }.handlers.add(handler)
        }
    }

    /** Removes one [handler] from [channel] (no-op when absent). */
    fun removeHandler(channel: String, handler: (String) -> Unit) {
        synchronized(lock) {
            channels[channel]?.handlers?.remove(handler)
        }
    }

    /** Drops the whole channel: stops reconnects, closes the socket. */
    fun disconnect(channel: String) {
        val conn = synchronized(lock) { channels.remove(channel) } ?: return
        conn.wantConnected = false
        conn.reconnectFuture?.cancel(false)
        conn.pingFuture?.cancel(false)
        try {
            conn.socket?.close(1000, "disconnect")
        } catch (_: Exception) {
        }
        conn.socket = null
    }

    /** Drops every channel. Used on sign-out. */
    fun disconnectAll() {
        val names = synchronized(lock) { channels.keys.toList() }
        for (channel in names) disconnect(channel)
    }

    private fun open(channel: String) {
        val token = tokenProvider()?.trim().orEmpty()
        if (token.isEmpty()) return
        val origin = originProvider()
        if (origin.isBlank()) return
        // Guard against two threads opening the same channel at once.
        synchronized(lock) {
            val conn = channels[channel] ?: return
            if (!conn.wantConnected || conn.socket != null || conn.opening) return
            conn.opening = true
        }
        val url = buildWebSocketUrl(origin, channel, token)
        val request = Request.Builder().url(url)
            .header(AppContext.HEADER_NAME, AppContext.APP_ID)
            .build()
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val conn = synchronized(lock) { channels[channel] } ?: return
                synchronized(lock) {
                    conn.socket = webSocket
                    conn.opening = false
                    conn.reconnectAttempt = 0
                    conn.pingFuture?.cancel(false)
                    conn.pingFuture = scheduler.scheduleAtFixedRate(
                        Runnable {
                            try {
                                conn.socket?.send("""{"type":"ping"}""")
                            } catch (_: Exception) {
                            }
                        },
                        PING_INTERVAL_SECONDS,
                        PING_INTERVAL_SECONDS,
                        TimeUnit.SECONDS,
                    )
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val handlers = synchronized(lock) {
                    channels[channel]?.handlers?.toList().orEmpty()
                }
                for (handler in handlers) {
                    try {
                        handler(text)
                    } catch (_: Exception) {
                        // One bad handler must not kill the socket.
                    }
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                synchronized(lock) { channels[channel]?.opening = false }
                scheduleReconnect(channel)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                synchronized(lock) { channels[channel]?.opening = false }
                scheduleReconnect(channel)
            }
        }
        try {
            okHttpClient.newWebSocket(request, listener)
        } catch (_: Exception) {
            synchronized(lock) { channels[channel]?.opening = false }
            scheduleReconnect(channel)
        }
    }

    private fun scheduleReconnect(channel: String) {
        val conn = synchronized(lock) { channels[channel] } ?: return
        synchronized(lock) {
            conn.socket = null
            conn.pingFuture?.cancel(false)
            conn.pingFuture = null
            if (!conn.wantConnected) return
            conn.reconnectFuture?.cancel(false)
            val delayMs = backoffDelayMs(conn.reconnectAttempt)
            conn.reconnectAttempt++
            conn.reconnectFuture = scheduler.schedule(
                Runnable {
                    val stillWanted = synchronized(lock) {
                        channels[channel]?.wantConnected == true
                    }
                    if (stillWanted) open(channel)
                },
                delayMs,
                TimeUnit.MILLISECONDS,
            )
        }
    }
}
