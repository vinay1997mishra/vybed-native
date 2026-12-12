package com.vybed.app.data.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure parts of [LiveSocket]: reconnect backoff
 * math and WebSocket URL building. The live socket itself is not
 * exercised here — no network in unit tests.
 */
class LiveSocketTest {

    @Test
    fun `backoff starts at 1s and doubles to a 30s cap`() {
        assertEquals(1_000L, LiveSocket.backoffDelayMs(0))
        assertEquals(1_000L, LiveSocket.backoffDelayMs(-1))
        assertEquals(2_000L, LiveSocket.backoffDelayMs(1))
        assertEquals(4_000L, LiveSocket.backoffDelayMs(2))
        assertEquals(8_000L, LiveSocket.backoffDelayMs(3))
        assertEquals(16_000L, LiveSocket.backoffDelayMs(4))
        assertEquals(30_000L, LiveSocket.backoffDelayMs(5))
        assertEquals(30_000L, LiveSocket.backoffDelayMs(6))
        assertEquals(30_000L, LiveSocket.backoffDelayMs(100))
    }

    @Test
    fun `room channel builds ws rooms url with token`() {
        val url = LiveSocket.buildWebSocketUrl(
            "https://example.workers.dev",
            "room:12345678",
            "jwt-token",
        )
        assertEquals("wss://example.workers.dev/ws/rooms/12345678?app=native&token=jwt-token", url)
    }

    @Test
    fun `user channel builds ws users url`() {
        val url = LiveSocket.buildWebSocketUrl(
            "https://example.workers.dev",
            "user:e_abc123",
            "jwt-token",
        )
        assertEquals("wss://example.workers.dev/ws/users/e_abc123?app=native&token=jwt-token", url)
    }

    @Test
    fun `game channel builds ws games url`() {
        val url = LiveSocket.buildWebSocketUrl(
            "https://example.workers.dev",
            "game:fruit-party",
            "jwt-token",
        )
        assertEquals("wss://example.workers.dev/ws/games/fruit-party?app=native&token=jwt-token", url)
    }

    @Test
    fun `token with special characters is url-encoded`() {
        val url = LiveSocket.buildWebSocketUrl(
            "https://example.workers.dev",
            "room:1",
            "a+b/c=d&e",
        )
        assertTrue(url.startsWith("wss://example.workers.dev/ws/rooms/1?app=native&token="))
        assertTrue(url.contains("token=a%2Bb%2Fc%3Dd%26e"))
    }

    @Test
    fun `http origin becomes ws`() {
        val url = LiveSocket.buildWebSocketUrl("http://localhost:8787", "room:1", "t")
        assertEquals("ws://localhost:8787/ws/rooms/1?app=native&token=t", url)
    }
}
