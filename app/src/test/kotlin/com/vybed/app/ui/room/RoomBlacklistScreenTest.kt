package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the room blacklist: ID normalisation, add
 * (deduped), unblock and the per-row chat-ban toggle. The room list
 * is separate from the user-level blocklist (`BlocklistStore`).
 */
class RoomBlacklistScreenTest {

    private fun entries() = listOf(
        RoomBlacklistEntry("5", "Ara", "0005"),
        RoomBlacklistEntry("7", "Rio", "0007", chatBanned = true),
    )

    @Test
    fun normalize_digitsOnly() {
        assertEquals("09100001", normalizeBlacklistIdInput("0910-0001"))
        assertEquals("1234", normalizeBlacklistIdInput("12 34"))
        assertEquals("", normalizeBlacklistIdInput("abc"))
        assertEquals("", normalizeBlacklistIdInput(""))
    }

    @Test
    fun countText_nBlocked() {
        assertEquals("0 blocked", roomBlacklistCountText(0))
        assertEquals("1 blocked", roomBlacklistCountText(1))
        assertEquals("3 blocked", roomBlacklistCountText(3))
    }

    @Test
    fun add_appendsAndDedupesById() {
        val added = addRoomBlacklistEntry(
            entries(),
            RoomBlacklistEntry("9", "Mia", "0009"),
        )
        assertEquals(3, added.size)
        assertEquals("Mia", added.last().displayName)
        // Same id twice → first entry wins, no duplicate row.
        assertEquals(entries(), addRoomBlacklistEntry(entries(), entries()[0]))
        // Blank id refused.
        assertEquals(
            entries(),
            addRoomBlacklistEntry(entries(), RoomBlacklistEntry("", "Nobody", "")),
        )
    }

    @Test
    fun unblock_removesOnlyThatUser() {
        assertEquals(listOf(entries()[1]), unblockRoomBlacklistEntry(entries(), "5"))
        assertEquals(entries(), unblockRoomBlacklistEntry(entries(), "42"))
    }

    @Test
    fun toggleChatBan_flipsOnlyThatRow() {
        val flipped = toggleRoomChatBan(entries(), "5")
        assertTrue(flipped[0].chatBanned)
        assertTrue(flipped[1].chatBanned)
        val flippedBack = toggleRoomChatBan(flipped, "7")
        assertFalse(flippedBack[1].chatBanned)
        assertEquals(entries(), toggleRoomChatBan(entries(), "42"))
    }
}
