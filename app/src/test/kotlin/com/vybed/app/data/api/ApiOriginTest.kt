package com.vybed.app.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [ApiOrigin].
 *
 * The decoded origin URL itself is NEVER asserted in full (and never
 * written anywhere): only its shape (scheme + host suffix) is checked,
 * so the address does not leak into test reports.
 */
class ApiOriginTest {

    @Test
    fun `decodeHidden joins fragments and base64-decodes them`() {
        assertEquals("hello", ApiOrigin.decodeHidden(listOf("aGVs", "bG8=")))
        assertEquals("", ApiOrigin.decodeHidden(emptyList()))
    }

    @Test
    fun `decodeHidden handles a single fragment`() {
        assertEquals("hello world", ApiOrigin.decodeHidden(listOf("aGVsbG8gd29ybGQ=")))
    }

    @Test
    fun `api origin fragments decode to this app own https backend`() {
        val origin = ApiOrigin.origin
        assertTrue(origin.startsWith("https://"))
        // Own per-app backend shape only — full host never asserted.
        assertTrue(origin.endsWith(".a.run.app"))
        assertTrue(!origin.contains("workers.dev"))
        assertEquals(ApiOrigin.decodeHidden(ApiOrigin.apiOriginFragments), origin)
    }

    @Test
    fun `toWebSocketOrigin converts https to wss and http to ws`() {
        assertEquals("wss://example.workers.dev", ApiOrigin.toWebSocketOrigin("https://example.workers.dev"))
        assertEquals("ws://localhost:8787", ApiOrigin.toWebSocketOrigin("http://localhost:8787"))
        assertEquals("wss://example.workers.dev/", ApiOrigin.toWebSocketOrigin("https://example.workers.dev/"))
    }
}
