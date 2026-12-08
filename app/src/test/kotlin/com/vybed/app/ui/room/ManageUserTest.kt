package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Manage screen tests (Mr. Wrong, 2026-12-08 — FINAL: "User id se
 * related sab kuch seen aur manage kar sake"). Pure JVM, no Android
 * runtime and no Compose runtime: the section list, the last-login
 * text and the gift-history helpers are pure functions.
 *
 * Covers: all 7 sections present (none missing), section titles,
 * last-login text ("Today" / "1 day ago" / "Never"), gift history
 * (entries show when present, empty when not), and the per-user
 * history filters the sections render.
 */
class ManageUserTest {

    private val nowMs = 1_800_000_000_000L // fixed "now" for last-login math
    private val dayMs = 86_400_000L

    // ---- Sections: none missing ----

    @Test
    fun sections_allSevenPresent_inOrder() {
        assertEquals(
            listOf(
                ManageSection.PROFILE,
                ManageSection.WALLET,
                ManageSection.GIFTS,
                ManageSection.ROOMS,
                ManageSection.MESSAGES,
                ManageSection.BANS_BLOCKS,
                ManageSection.SETTINGS,
            ),
            MANAGE_SECTIONS,
        )
    }

    @Test
    fun sectionTitles_allNonBlankAndDistinct() {
        val titles = MANAGE_SECTIONS.map { manageSectionTitle(it) }
        assertEquals(7, titles.size)
        assertTrue(titles.all { it.isNotBlank() })
        assertEquals(7, titles.toSet().size)
    }

    // ---- Last login ----

    @Test
    fun lastLogin_neverWhenUnknown() {
        assertEquals("Never", formatLastLogin(null, nowMs))
        assertEquals("Never", formatLastLogin(0L, nowMs))
        assertEquals("Never", formatLastLogin(-5L, nowMs))
    }

    @Test
    fun lastLogin_today() {
        assertEquals("Today", formatLastLogin(nowMs, nowMs))
        assertEquals("Today", formatLastLogin(nowMs - 60_000L, nowMs))
        assertEquals("Today", formatLastLogin(nowMs - 23 * 3_600_000L, nowMs))
        // A future timestamp reads as Today, never "in the future".
        assertEquals("Today", formatLastLogin(nowMs + 60_000L, nowMs))
    }

    @Test
    fun lastLogin_oneDayAgo() {
        assertEquals("1 day ago", formatLastLogin(nowMs - dayMs, nowMs))
        assertEquals("1 day ago", formatLastLogin(nowMs - dayMs - 60_000L, nowMs))
    }

    @Test
    fun lastLogin_nDaysAgo() {
        assertEquals("3 days ago", formatLastLogin(nowMs - 3 * dayMs, nowMs))
        assertEquals("30 days ago", formatLastLogin(nowMs - 30 * dayMs, nowMs))
    }

    // ---- Gift history (Gifts section) ----

    private fun giftEntries() = listOf(
        GiftHistoryEntry("Rose", 1_000L, "5", "7", 3_000L),
        GiftHistoryEntry("Rocket", 50_000L, "9", "5", 2_000L),
        GiftHistoryEntry("Crown", 5_000L, "5", "9", 1_000L),
    )

    @Test
    fun gifts_entriesShowWhenPresent_newestFirst() {
        val mine = giftsForUser(giftEntries(), "5")
        assertEquals(3, mine.size)
        assertEquals("Rose", mine[0].giftName)
        assertEquals("Rocket", mine[1].giftName)
        assertEquals("Crown", mine[2].giftName)
    }

    @Test
    fun gifts_emptyWhenNone() {
        assertEquals(emptyList<GiftHistoryEntry>(), giftsForUser(emptyList(), "5"))
        assertEquals(emptyList<GiftHistoryEntry>(), giftsForUser(giftEntries(), "12345"))
        assertEquals(emptyList<GiftHistoryEntry>(), giftsForUser(giftEntries(), "abc"))
    }

    @Test
    fun gifts_sentAndReceivedSplit() {
        val sent = giftsSentByUser(giftEntries(), "5")
        assertEquals(listOf("Rose", "Crown"), sent.map { it.giftName })
        val received = giftsReceivedByUser(giftEntries(), "5")
        assertEquals(listOf("Rocket"), received.map { it.giftName })
    }

    @Test
    fun gifts_recordAppendsNewestAndCaps() {
        val one = recordGiftEntry(
            emptyList(),
            GiftHistoryEntry("Rose", 1_000L, "5", "7", 1_000L),
        )
        assertEquals(1, one.size)
        val two = recordGiftEntry(
            one,
            GiftHistoryEntry("Rocket", 50_000L, "7", "5", 2_000L),
        )
        assertEquals("Rocket", two[0].giftName)
        assertEquals("Rose", two[1].giftName)
    }

    @Test
    fun gifts_invalidEntriesIgnored() {
        val base = giftEntries()
        assertEquals(base, recordGiftEntry(base, GiftHistoryEntry("", 100L, "5", "7", 9_999L)))
        assertEquals(base, recordGiftEntry(base, GiftHistoryEntry("Rose", 0L, "5", "7", 9_999L)))
        assertEquals(base, recordGiftEntry(base, GiftHistoryEntry("Rose", 100L, "abc", "7", 9_999L)))
        assertEquals(base, recordGiftEntry(base, GiftHistoryEntry("Rose", 100L, "5", "0", 9_999L)))
    }

    @Test
    fun gifts_serializeParse_roundTrip() {
        val parsed = parseGiftHistory(serializeGiftHistory(giftEntries()))
        assertEquals(giftEntries(), parsed)
        assertEquals(emptyList<GiftHistoryEntry>(), parseGiftHistory(null))
        assertEquals(emptyList<GiftHistoryEntry>(), parseGiftHistory("not json"))
    }

    @Test
    fun gifts_parse_skipsBadRows() {
        val raw = "[" +
            "{\"gift_name\":\"Rose\",\"coins\":1000,\"from_user_id\":\"5\",\"to_user_id\":\"7\",\"created_at\":1000}," +
            "{\"gift_name\":\"\",\"coins\":1000,\"from_user_id\":\"5\",\"to_user_id\":\"7\",\"created_at\":2000}," +
            "{\"gift_name\":\"Rocket\",\"coins\":0,\"from_user_id\":\"5\",\"to_user_id\":\"7\",\"created_at\":3000}" +
            "]"
        val parsed = parseGiftHistory(raw)
        assertEquals(1, parsed.size)
        assertEquals("Rose", parsed[0].giftName)
    }

    // ---- Per-user history filters the sections render ----

    @Test
    fun treasuryHistory_perUser_onlyThatUser() {
        val state = TreasuryState(
            treasuryBalance = 10_000L,
            history = listOf(
                TreasuryRecord("5", TreasuryDirection.SEND, 100L, 9_900L, 3_000L),
                TreasuryRecord("7", TreasuryDirection.SEND, 200L, 9_700L, 2_000L),
                TreasuryRecord("5", TreasuryDirection.DIAMOND_DEDUCT, 50L, 9_700L, 1_000L),
            ),
        )
        assertEquals(2, historyForUser(state, "5").size)
        assertEquals(1, historyForUser(state, "7").size)
        assertEquals(0, historyForUser(state, "9").size)
    }
}
