package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 performance-pass tests (pure logic, no Android runtime):
 *
 * - Gift-effect ids are strictly increasing, never the wall clock —
 *   two sends in the same millisecond used to share one id and the
 *   overlay animation never restarted (the gift glitch).
 * - Chat-message ids are unique per construction, so Lazy keys are
 *   stable across append + clear.
 * - Seat sizes are the three fixed Dart tiers (57 / 48 / 40dp).
 */
class RoomPerfTest {

    @Test
    fun giftEffectIds_areStrictlyIncreasing() {
        val ids = (1..1000).map { GiftEffectIds.next() }
        assertEquals(1000, ids.toSet().size)
        assertTrue(ids.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun chatMessageIds_areUniquePerMessage() {
        val ids = (1..100).map {
            LocalChatMessage(senderName = "Ara", text = "hi $it").id
        }
        assertEquals(100, ids.toSet().size)
    }

    @Test
    fun chatMessageCopy_keepsTheSameId() {
        val first = LocalChatMessage(senderName = "Ara", text = "hi")
        val copied = first.copy(text = "hi again")
        assertEquals(first.id, copied.id)
    }

    @Test
    fun seatSizeDp_usesTheThreeFixedTiers() {
        assertEquals(57, seatSizeDp(8).value.toInt())
        assertEquals(57, seatSizeDp(12).value.toInt())
        assertEquals(48, seatSizeDp(13).value.toInt())
        assertEquals(48, seatSizeDp(24).value.toInt())
        assertEquals(40, seatSizeDp(25).value.toInt())
        assertEquals(40, seatSizeDp(42).value.toInt())
    }
}
