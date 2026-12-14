package com.vybed.app.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.POST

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
    fun `seat routes are the native-api seats routes`() {
        // Regression: the app used the old Worker routes
        // (/rooms/{id}/seat, /seat-request) which do not exist on
        // native-api — every seat sync 404'd, the seat reverted and
        // gift recipients never formed.
        fun postPath(name: String): String =
            BackendService::class.java.methods
                .first { it.name == name }
                .getAnnotation(POST::class.java).value
        assertEquals("/api/rooms/{id}/seats/take", postPath("takeSeat"))
        assertEquals("/api/rooms/{id}/seats/leave", postPath("leaveSeat"))
        assertEquals("/api/rooms/{id}/seats/mute", postPath("muteSeat"))
        assertEquals("/api/rooms/{id}/seats/lock", postPath("lockSeat"))
        assertEquals("/api/rooms/{id}/seats/unlock", postPath("unlockSeat"))
        assertEquals("/api/rooms/{id}/seats/request", postPath("requestRoomSeat"))
        assertEquals("/api/rooms/{id}/seats/resolve", postPath("resolveRoomSeatRequest"))
        assertEquals("/api/rooms/{id}/seats/invite", postPath("inviteSeat"))
        assertEquals("/api/rooms/{id}/seats/accept-invite", postPath("acceptSeatInvite"))
        assertEquals("/api/rooms/{id}/seats/chat-ban", postPath("chatBanSeat"))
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
