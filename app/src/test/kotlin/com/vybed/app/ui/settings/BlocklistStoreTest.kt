package com.vybed.app.ui.settings

import com.vybed.app.data.api.SocialUserRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up blocklist store.
 * No Android framework needed: parse / serialize / block / unblock are
 * all plain Kotlin. The prefs-backed [BlocklistStore] wrapper is
 * compile-checked by CI only.
 */
class BlocklistStoreTest {

    private fun entry(id: String, at: Long) =
        BlockedUser(userId = id, displayName = "User $id", publicId = id, blockedAtMillis = at)

    @Test
    fun parseBlocklist_emptyAndBlankGiveEmpty() {
        assertEquals(emptyList<BlockedUser>(), parseBlocklist(null))
        assertEquals(emptyList<BlockedUser>(), parseBlocklist(""))
        assertEquals(emptyList<BlockedUser>(), parseBlocklist("   "))
        assertEquals(emptyList<BlockedUser>(), parseBlocklist("not json"))
    }

    @Test
    fun parseBlocklist_roundTripsAndSortsNewestFirst() {
        val entries = listOf(entry("u1", 1000L), entry("u2", 3000L), entry("u3", 2000L))
        val parsed = parseBlocklist(serializeBlocklist(entries))
        assertEquals(listOf("u2", "u3", "u1"), parsed.map { it.userId })
        assertEquals("User u2", parsed[0].displayName)
    }

    @Test
    fun parseBlocklist_skipsRowsWithoutId() {
        val raw = """[{"user_id":"","display_name":"Ghost"},{"user_id":"u9","display_name":"Nine","public_id":"p9","blocked_at":5}]"""
        val parsed = parseBlocklist(raw)
        assertEquals(listOf("u9"), parsed.map { it.userId })
    }

    @Test
    fun parseBlocklist_roundTripsNamesWithQuotes() {
        val weird = BlockedUser(
            userId = "u\"x",
            displayName = "Say \"Hi\" \\ bye",
            publicId = "u\"x",
            blockedAtMillis = 42L,
        )
        val parsed = parseBlocklist(serializeBlocklist(listOf(weird)))
        assertEquals(listOf(weird), parsed)
    }

    @Test
    fun blockEntry_addsNewestFirstAndDedupes() {
        val first = blockEntry(emptyList(), entry("u1", 1000L))
        assertEquals(listOf("u1"), first.map { it.userId })
        val second = blockEntry(first, entry("u2", 2000L))
        assertEquals(listOf("u2", "u1"), second.map { it.userId })
        // Re-blocking refreshes the timestamp instead of duplicating.
        val third = blockEntry(second, entry("u1", 5000L))
        assertEquals(listOf("u1", "u2"), third.map { it.userId })
        assertEquals(2, third.size)
    }

    @Test
    fun unblockEntry_removesOnlyThatUser() {
        val entries = listOf(entry("u1", 1000L), entry("u2", 2000L), entry("u3", 3000L))
        val next = unblockEntry(entries, "u2")
        assertEquals(listOf("u1", "u3"), next.map { it.userId })
        assertEquals(entries, unblockEntry(entries, "nobody"))
        assertTrue(unblockEntry(entries, "u1").none { it.userId == "u1" })
    }

    @Test
    fun mergeBlockedEntries_localWinsAndAddsServerOnly() {
        val local = listOf(entry("u1", 1000L), entry("u2", 3000L))
        val server = listOf(
            BlockedUser(userId = "u2", displayName = "Server Name", publicId = "u2", blockedAtMillis = 9999L),
            BlockedUser(userId = "u3", displayName = "Three", publicId = "u3", blockedAtMillis = 2000L),
        )
        val merged = mergeBlockedEntries(local, server)
        assertEquals(listOf("u2", "u3", "u1"), merged.map { it.userId })
        // Local row wins on conflict: local name + timestamp kept.
        assertEquals("User u2", merged[0].displayName)
        assertEquals(3000L, merged[0].blockedAtMillis)
    }

    @Test
    fun mergeBlockedEntries_serverOnlyRowsSortLast() {
        val merged = mergeBlockedEntries(
            emptyList(),
            listOf(BlockedUser(userId = "u9", displayName = "Nine", publicId = "u9", blockedAtMillis = 0L)),
        )
        assertEquals(listOf("u9"), merged.map { it.userId })
    }

    @Test
    fun blockedUserFromRow_usesExistingTimestampAndName() {
        val row = SocialUserRow(id = "u9", userId = "u9", displayName = "Nine", publicId = "p9")
        val fresh = blockedUserFromRow(row, null)
        assertEquals("u9", fresh.userId)
        assertEquals("Nine", fresh.displayName)
        assertEquals("p9", fresh.publicId)
        assertEquals(0L, fresh.blockedAtMillis)
        // An existing local row keeps its name + timestamp.
        val kept = blockedUserFromRow(row, entry("u9", 4242L))
        assertEquals("User u9", kept.displayName)
        assertEquals(4242L, kept.blockedAtMillis)
    }

    @Test
    fun blockedUserFromRow_blankUserIdFallsBackToId() {
        val row = SocialUserRow(id = "u7", userId = "", displayName = null, publicId = null)
        val parsed = blockedUserFromRow(row, null)
        assertEquals("u7", parsed.userId)
        assertEquals("VybeD User", parsed.displayName)
        assertEquals("u7", parsed.publicId)
    }
}
