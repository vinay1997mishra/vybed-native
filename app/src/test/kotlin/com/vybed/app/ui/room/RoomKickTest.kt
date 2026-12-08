package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the kick popup (2hrs / 24hrs / 7days /
 * Permanent) and the Global Block room filter. No Android runtime
 * needed: every helper here is plain Kotlin.
 */
class RoomKickTest {

    @Test
    fun kickDuration_labelsAndLengths() {
        assertEquals("2hrs", KickDuration.HOURS_2.label)
        assertEquals("24hrs", KickDuration.HOURS_24.label)
        assertEquals("7days", KickDuration.DAYS_7.label)
        assertEquals("Permanent", KickDuration.PERMANENT.label)
        assertEquals(2L * 60L * 60L * 1000L, KickDuration.HOURS_2.millis)
        assertEquals(24L * 60L * 60L * 1000L, KickDuration.HOURS_24.millis)
        assertEquals(7L * 24L * 60L * 60L * 1000L, KickDuration.DAYS_7.millis)
        assertEquals(null, KickDuration.PERMANENT.millis)
    }

    @Test
    fun kickUntilMillis_addsLength_permanentIsNull() {
        assertEquals(1_000L + 7_200_000L, kickUntilMillis(KickDuration.HOURS_2, 1_000L))
        assertEquals(1_000L + 604_800_000L, kickUntilMillis(KickDuration.DAYS_7, 1_000L))
        assertEquals(null, kickUntilMillis(KickDuration.PERMANENT, 1_000L))
    }

    @Test
    fun timedKick_applyRefreshAndPrune() {
        val kicks = applyTimedKick(emptyMap(), "u1", 5_000L)
        assertTrue(isKickActive(kicks, "u1", 4_999L))
        assertFalse(isKickActive(kicks, "u1", 5_000L))
        assertFalse(isKickActive(kicks, "u2", 1L))
        // Re-kicking refreshes the expiry instead of duplicating.
        val refreshed = applyTimedKick(kicks, "u1", 9_000L)
        assertTrue(isKickActive(refreshed, "u1", 5_000L))
        // Prune drops expired rows only.
        val mixed = applyTimedKick(refreshed, "u2", 100L)
        assertEquals(mapOf("u1" to 9_000L), pruneExpiredKicks(mixed, 1_000L))
    }

    @Test
    fun canSitDown_refusesBannedAndKicked_expiredKickFreesSeat() {
        assertTrue(canSitDown(emptySet(), "u1", emptyMap(), 0L))
        assertFalse(canSitDown(setOf("u1"), "u1", emptyMap(), 0L))
        assertFalse(canSitDown(emptySet(), "u1", mapOf("u1" to 5_000L), 4_999L))
        assertTrue(canSitDown(emptySet(), "u1", mapOf("u1" to 5_000L), 5_000L))
    }

    @Test
    fun filterKickedSeats_dropsBannedAndKicked_keepsExpired() {
        val seated = setOf("owner", "u1", "u2", "u3")
        val kept = filterKickedSeats(seated, setOf("u1"), mapOf("u2" to 5_000L), 4_999L)
        assertEquals(setOf("owner", "u3"), kept)
        assertEquals(
            seated - "u1",
            filterKickedSeats(seated, setOf("u1"), mapOf("u2" to 5_000L), 5_000L),
        )
    }

    @Test
    fun seatJoinResult_kickedBeatsFreeSeat_bannedBeatsKicked() {
        val join = { kicks: Map<String, Long>, banned: Set<String>, now: Long ->
            seatJoinResult(
                seatIndex = 5, seatedCount = 2, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = banned,
                userId = "u1", alreadySeated = false,
                timedKickedUntilMillis = kicks, nowMillis = now,
            )
        }
        assertEquals(SeatJoinResult.KICKED, join(mapOf("u1" to 5_000L), emptySet(), 4_999L))
        assertEquals(SeatJoinResult.OK, join(mapOf("u1" to 5_000L), emptySet(), 5_000L))
        assertEquals(SeatJoinResult.BANNED, join(mapOf("u1" to 9_999L), setOf("u1"), 1L))
        assertFalse(
            canTakeSeat(
                seatIndex = 5, seatedCount = 2, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "u1", alreadySeated = false,
                timedKickedUntilMillis = mapOf("u1" to 5_000L), nowMillis = 4_999L,
            ),
        )
    }

    @Test
    fun filterRoomMessages_hidesBlockedSenders_keepsSystemLines() {
        val messages = listOf(
            LocalChatMessage(senderName = "Ara", text = "hi", senderId = "u1"),
            LocalChatMessage(
                senderName = "", text = "u2 sent a gift x3",
                isSystem = true, senderId = "u2",
            ),
            LocalChatMessage(senderName = "", text = "Welcome!", isSystem = true),
            LocalChatMessage(senderName = "Rio", text = "hello", senderId = "u3"),
        )
        val visible = filterRoomMessages(messages, setOf("u1", "u2"))
        assertEquals(listOf("Welcome!", "hello"), visible.map { it.text })
    }
}
