package com.vybed.app.ui.profile

import com.vybed.app.data.api.CurrentRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pure-logic tests for the public profile (Flutter `profile_screen.dart`). */
class PublicProfileTest {

    @Test
    fun followButtonLabel() {
        assertEquals("Follow", followButtonLabel(false))
        assertEquals("Following", followButtonLabel(true))
    }

    @Test
    fun publicIdDisplay_hiddenOnlyForOthers() {
        assertEquals("91000001", publicIdDisplay("91000001", false, false))
        assertEquals("Hidden", publicIdDisplay("91000001", true, false))
        assertEquals("91000001", publicIdDisplay("91000001", true, true))
        assertEquals("", publicIdDisplay(null, false, false))
        assertEquals("", publicIdDisplay("  ", false, false))
    }

    @Test
    fun freshCurrentRoom_onlyFreshPresenceShowsChip() {
        val now = 1_700_000_000_000L
        // In the room now: heartbeat seconds old -> chip shows.
        val live = CurrentRoom(roomId = "r1", roomName = "Room", updatedAt = now - 3_000)
        assertEquals(live, freshCurrentRoom(live, now))
        // Exactly at the TTL edge still counts as present.
        val edge = CurrentRoom(roomId = "r1", updatedAt = now - ROOM_CHIP_PRESENCE_TTL_MS)
        assertEquals(edge, freshCurrentRoom(edge, now))
        // Left / app closed: stale membership row -> no chip.
        val stale = CurrentRoom(roomId = "r1", updatedAt = now - ROOM_CHIP_PRESENCE_TTL_MS - 1)
        assertNull(freshCurrentRoom(stale, now))
        assertNull(freshCurrentRoom(CurrentRoom(roomId = "r1", updatedAt = now - 3_600_000), now))
        // No proof of presence -> no chip.
        assertNull(freshCurrentRoom(null, now))
        assertNull(freshCurrentRoom(CurrentRoom(roomId = "r1", updatedAt = 0), now))
        assertNull(freshCurrentRoom(CurrentRoom(roomId = " ", updatedAt = now), now))
        assertNull(freshCurrentRoom(CurrentRoom(roomId = null, updatedAt = now), now))
    }

    @Test
    fun reportReasons_matchFlutter() {
        assertEquals(6, PROFILE_REPORT_REASONS.size)
        assertEquals("Harassment or abuse", PROFILE_REPORT_REASONS.first())
        assertEquals("Other", PROFILE_REPORT_REASONS.last())
    }
}
