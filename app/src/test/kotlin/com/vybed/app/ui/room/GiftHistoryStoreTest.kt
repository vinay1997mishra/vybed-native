package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Gift history ledger tests — pure JVM, no Android runtime.
 *
 * Moved here from `ManageUserTest.kt` (2026-12-08): the Manage
 * screen that displayed these sections is NOT in the app —
 * Treasury/Dashboard/Manage live in the Owner Panel (web) only
 * (Mr. Wrong, 2026-12-08 ~15:51 IST) — but the gift ledger itself
 * stays (`GiftHistoryStore`, recorded by
 * `RoomViewModel.sendGiftToRecipients`), so its behavior tests
 * stay too. Only the Manage-screen tests (sections, last-login)
 * and the Treasury-history test went away with the removed UI.
 *
 * Covers: entries show when present (newest first), empty when
 * not, sent/received split, record appends newest + caps,
 * invalid entries ignored, serialize/parse round-trip and
 * bad-row skipping.
 */
class GiftHistoryStoreTest {

    // ---- Gift history ----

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

    // ---- Lucky 20% rule — RECEIVED value (Mr. Wrong, 2026-12-09) ----

    @Test
    fun gifts_receivedValue_luckyTwentyPercent() {
        val entries = listOf(
            GiftHistoryEntry("Lucky Glass Rose", 3_000L, "5", "7", 3_000L, isLucky = true),
            GiftHistoryEntry("Rose", 100L, "5", "7", 2_000L),
        )
        // Receiver 7 got 600 (20% of the Lucky gift) + 100 = 700.
        assertEquals(600L, entries[0].receivedCoins)
        assertEquals(100L, entries[1].receivedCoins)
        assertEquals(700L, totalReceivedCoinsByUser(entries, "7"))
        // The sender side is untouched: sent value stays 100%.
        assertEquals(3_100L, giftsSentByUser(entries, "5").sumOf { it.coins })
        assertEquals(0L, totalReceivedCoinsByUser(entries, "5"))
        assertEquals(0L, totalReceivedCoinsByUser(emptyList(), "7"))
        assertEquals(0L, totalReceivedCoinsByUser(entries, "abc"))
    }

    @Test
    fun gifts_serializeParse_keepsLuckyFlag() {
        val entries = listOf(
            GiftHistoryEntry("Lucky Glass Rose", 3_000L, "5", "7", 3_000L, isLucky = true),
            GiftHistoryEntry("Rose", 100L, "5", "7", 2_000L),
        )
        val parsed = parseGiftHistory(serializeGiftHistory(entries))
        assertEquals(entries, parsed)
        assertEquals(600L, parsed[0].receivedCoins)
        // Old stored rows without the flag still parse as normal (100%).
        val oldRow = "[{\"gift_name\":\"Rose\",\"coins\":1000,\"from_user_id\":\"5\",\"to_user_id\":\"7\",\"created_at\":1000}]"
        val oldParsed = parseGiftHistory(oldRow)
        assertEquals(1, oldParsed.size)
        assertEquals(false, oldParsed[0].isLucky)
        assertEquals(1_000L, oldParsed[0].receivedCoins)
    }
}
