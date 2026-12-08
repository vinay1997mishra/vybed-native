package com.vybed.app.ui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 2 part 4 — create-room pure helpers (PartyScreen.kt):
 * VIP seat cap (Flutter `VipPolicy.maxRoomSeats` — always 42),
 * room-type chips (Flutter `_CreateRoomSheet` modes), photo
 * extension mapping (Flutter `_pickPhoto` jpg/png/webp).
 */
class PartyCreateRoomTest {

    @Test
    fun maxRoomSeats_isAlways42() {
        assertEquals(42, maxRoomSeats(0))
        assertEquals(42, maxRoomSeats(5))
        assertEquals(42, maxRoomSeats(10))
        assertEquals(42, maxRoomSeats(18))
    }

    @Test
    fun roomPartyModes_areTheTwoFlutterModes() {
        assertEquals(
            listOf("Friends-making Party", "Event hosting mode"),
            ROOM_PARTY_MODES,
        )
    }

    @Test
    fun roomPartyModeLabel_matchesFlutterChips() {
        assertEquals("Friends Party", roomPartyModeLabel("Friends-making Party"))
        assertEquals("Event Mode", roomPartyModeLabel("Event hosting mode"))
        // Unknown mode falls back to the Friends label, never blank.
        assertEquals("Friends Party", roomPartyModeLabel("anything else"))
    }

    @Test
    fun photoExtensionFor_mapsFlutterFormats() {
        assertEquals("jpg", photoExtensionFor("image/jpeg"))
        assertEquals("png", photoExtensionFor("image/png"))
        assertEquals("webp", photoExtensionFor("image/webp"))
        // Unknown content types default to jpg (Flutter `_pickPhoto`).
        assertEquals("jpg", photoExtensionFor("image/gif"))
        assertEquals("jpg", photoExtensionFor(""))
        // Case-insensitive.
        assertEquals("png", photoExtensionFor("IMAGE/PNG"))
    }

    @Test
    fun seatRange_is8ToMaxSeats() {
        // The stepper clamps 8..maxSeats; the cap is 42 at every level.
        assertTrue(8 <= 12 && 12 <= maxRoomSeats(0))
        assertEquals(42, maxRoomSeats(0))
    }
}
