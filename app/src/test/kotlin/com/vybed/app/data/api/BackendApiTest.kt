package com.vybed.app.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [ApiClient] helpers that do not need a network or a
 * [android.content.Context]: the idempotency-key format. The Retrofit
 * client itself is exercised by the coordinator on CI (no
 * MockWebServer dependency is available in this module).
 */
class BackendApiTest {

    @Test
    fun `idempotency key matches dart format millis-rand-rand`() {
        val key = ApiClient.newIdempotencyKey()
        assertTrue(key.matches(Regex("""\d+-\d+-\d+""")))
        // The millis part is a plausible current timestamp.
        val millis = key.substringBefore("-").toLong()
        assertTrue(millis > 1_700_000_000_000L)
    }

    @Test
    fun `idempotency keys are unique per attempt`() {
        val keys = (1..100).map { ApiClient.newIdempotencyKey() }.toSet()
        assertEquals(100, keys.size)
    }

    @Test
    fun `two consecutive keys differ`() {
        assertNotEquals(ApiClient.newIdempotencyKey(), ApiClient.newIdempotencyKey())
    }
}
