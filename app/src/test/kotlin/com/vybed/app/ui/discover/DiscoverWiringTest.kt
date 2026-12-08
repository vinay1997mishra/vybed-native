package com.vybed.app.ui.discover

import com.vybed.app.ui.party.matchesSearch
import com.vybed.app.ui.party.placeholderRooms
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1b Discover wiring tests (FUNCTION-MATCH-AUDIT §1).
 *
 * Pure tests for [filterDiscoverRooms] — the list computation Discover
 * shows — and [matchesSearch], the name / owner / room-number predicate
 * shared with [com.vybed.app.ui.party.PartyViewModel.search]. No
 * composables, no network: the server path is covered by
 * [com.vybed.app.ui.party.PartyWiringTest].
 */
class DiscoverWiringTest {

    private val rooms = placeholderRooms()

    @Test
    fun `no query keeps loaded order and applies the category`() {
        assertEquals(
            rooms.map { it.id },
            filterDiscoverRooms(rooms, "", DiscoverCategory.All).map { it.id },
        )
        assertEquals(
            listOf("10000003", "10000009"),
            filterDiscoverRooms(rooms, "", DiscoverCategory.Music).map { it.id },
        )
        assertEquals(
            listOf("10000007"),
            filterDiscoverRooms(rooms, "", DiscoverCategory.Games).map { it.id },
        )
        assertEquals(
            rooms.map { it.id },
            filterDiscoverRooms(rooms, "", DiscoverCategory.Voice).map { it.id },
        )
        assertEquals(
            rooms.map { it.id },
            filterDiscoverRooms(rooms, "", DiscoverCategory.Live).map { it.id },
        )
    }

    @Test
    fun `query matches name owner and room number`() {
        assertEquals(
            listOf("10000004"),
            filterDiscoverRooms(rooms, "10000004", DiscoverCategory.All).map { it.id },
        )
        assertEquals(
            listOf("10000002"),
            filterDiscoverRooms(rooms, "meera", DiscoverCategory.All).map { it.id },
        )
        assertEquals(
            listOf("10000004"),
            filterDiscoverRooms(rooms, "KING", DiscoverCategory.All).map { it.id },
        )
        assertEquals(
            emptyList<String>(),
            filterDiscoverRooms(rooms, "zzz-no-match", DiscoverCategory.All).map { it.id },
        )
    }

    @Test
    fun `query results sort online desc`() {
        // Every placeholder matches "a" (name or owner); online DESC.
        assertEquals(
            listOf(
                "10000004", "10000007", "10000001", "10000002", "10000008",
                "10000003", "10000005", "10000010", "10000006", "10000009",
            ),
            filterDiscoverRooms(rooms, "a", DiscoverCategory.All).map { it.id },
        )
    }

    @Test
    fun `submitted search results replace the browsed list`() {
        val server = listOf(rooms[3], rooms[0]) // Royal Darbar, Dil Se Dosti.
        assertEquals(
            listOf("10000004"),
            filterDiscoverRooms(rooms, "darbar", DiscoverCategory.All, server).map { it.id },
        )
        // The category still applies to server results.
        assertEquals(
            emptyList<String>(),
            filterDiscoverRooms(rooms, "darbar", DiscoverCategory.Games, server).map { it.id },
        )
    }

    @Test
    fun `blank query ignores search results`() {
        val server = listOf(rooms[3])
        assertEquals(
            rooms.map { it.id },
            filterDiscoverRooms(rooms, "", DiscoverCategory.All, server).map { it.id },
        )
        assertEquals(
            rooms.map { it.id },
            filterDiscoverRooms(rooms, "   ", DiscoverCategory.All, server).map { it.id },
        )
    }

    @Test
    fun `matchesSearch matches name owner and id case-insensitively`() {
        val room = rooms[0] // Dil Se Dosti, owner Aarav, id 10000001.
        assertTrue(matchesSearch(room, "dil"))
        assertTrue(matchesSearch(room, "AARAV"))
        assertTrue(matchesSearch(room, "10000001"))
        assertTrue(matchesSearch(room, ""))
        assertTrue(matchesSearch(room, "   "))
        assertFalse(matchesSearch(room, "zzz"))
        assertFalse(matchesSearch(room, "meera"))
    }
}
