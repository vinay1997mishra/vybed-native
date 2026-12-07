package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up visitors store.
 * No Android framework needed: parse / serialize / record / time-ago
 * are all plain Kotlin. The prefs-backed [VisitorStore] wrapper is
 * compile-checked by CI only.
 */
class VisitorStoreTest {

    private fun entry(id: String, at: Long) =
        VisitorEntry(userId = id, displayName = "User $id", publicId = id, visitedAtMillis = at)

    @Test
    fun parseVisitors_emptyAndBadGiveEmpty() {
        assertEquals(emptyList<VisitorEntry>(), parseVisitors(null))
        assertEquals(emptyList<VisitorEntry>(), parseVisitors(""))
        assertEquals(emptyList<VisitorEntry>(), parseVisitors("not json"))
    }

    @Test
    fun parseVisitors_roundTripsAndSortsNewestFirst() {
        val entries = listOf(entry("u1", 1000L), entry("u2", 3000L), entry("u3", 2000L))
        val parsed = parseVisitors(serializeVisitors(entries))
        assertEquals(listOf("u2", "u3", "u1"), parsed.map { it.userId })
    }

    @Test
    fun recordVisitor_capsAt50AndCountsDistinctOnly() {
        var entries: List<VisitorEntry> = emptyList()
        var total = 0L
        for (i in 1..55) {
            val (next, nextTotal) = recordVisitor(entries, total, entry("u$i", i * 1000L))
            entries = next
            total = nextTotal
        }
        assertEquals(MAX_VISITORS, entries.size)
        assertEquals(55L, total)
        assertEquals("u55", entries.first().userId)
        assertEquals("u6", entries.last().userId)
        // A repeat visit refreshes the time but does not grow the total.
        val (next, nextTotal) = recordVisitor(entries, total, entry("u10", 99_000L))
        assertEquals(50, next.size)
        assertEquals(55L, nextTotal)
        assertEquals("u10", next.first().userId)
    }

    @Test
    fun timeAgo_buckets() {
        val now = 1_769_000_000_000L
        assertEquals("just now", timeAgo(now, now))
        assertEquals("just now", timeAgo(now - 30_000L, now))
        assertEquals("5m ago", timeAgo(now - 5 * 60_000L, now))
        assertEquals("59m ago", timeAgo(now - 59 * 60_000L, now))
        assertEquals("2h ago", timeAgo(now - 2 * 3_600_000L, now))
        assertEquals("23h ago", timeAgo(now - 23 * 3_600_000L, now))
        assertEquals("3d ago", timeAgo(now - 3 * 86_400_000L, now))
        assertTrue(timeAgo(now + 60_000L, now) == "just now")
    }
}
