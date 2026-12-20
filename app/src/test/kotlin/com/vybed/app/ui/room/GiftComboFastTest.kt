package com.vybed.app.ui.room

import com.vybed.app.data.state.applyCoinDelta
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.party.RoomItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fast-combo + sent-gift size + dragon-default tests (2026-12-08).
 *
 * Pure JVM tests — no Android runtime, no coroutines test dispatcher:
 * that is the point. The rapid-send rule is that two sends apply
 * SYNCHRONOUSLY, one after the other, with no launch / delay / await
 * in between — so the test just calls the real send transition twice
 * in a row and asserts combo 2 is already there. If the send still
 * deferred behind a coroutine, this test could not be written this
 * way at all (it would need runCurrent / advanceTime).
 *
 * What this file does NOT cover (needs a phone / Robolectric, not a
 * plain JVM test): constructing a real RoomViewModel needs an Android
 * Context + SharedPreferences (AppState), and its ledger write uses
 * org.json — both are Android stubs on the JVM. The ViewModel-level
 * wiring (coins cut first, then this same transition, then the
 * effect) is the code in [RoomViewModel.sendGiftToRecipients], which
 * now calls everything inline on the calling thread.
 */
class GiftComboFastTest {

    private val rose = GiftItem(
        id = "rose",
        name = "Rose",
        emoji = "\uD83C\uDF39",
        coinCost = 100L,
        vipLevel = 0,
        category = "normal",
    )

    private fun baseState(combo: Int = 0, counterEnabled: Boolean = true) = RoomUiState(
        room = RoomItem(
            id = "10000001",
            displayId = null,
            name = "Music Room",
            ownerName = "Owner",
            ownerUserId = "owner1",
            online = 3,
            seatCount = 12,
            avatarKey = null,
            partyMode = "",
            roomMode = "Friends-making Party",
            vipOnlyLevel = 0,
        ),
        seatedUserIds = setOf("owner1"),
        muted = false,
        messages = emptyList(),
        roomName = "Music Room",
        seatCount = 12,
        roomMode = "Friends-making Party",
        joinMode = JoinMode.DIRECT,
        themeId = RoomTheme.OFFICIAL.id,
        vipOnlyLevel = 0,
        announcement = "",
        isPrivate = false,
        publicScreenEnabled = false,
        giftCombo = combo,
        lastGiftName = null,
        bgmPlaying = false,
        bgmMuted = false,
        bgmVolume = 0.8f,
        bgmRepeat = BgmRepeat.OFF,
        bgmTrackIndex = 0,
        bgmBroadcast = false,
        soundMuted = false,
        blockGiftEffects = false,
        blockFrameEffects = false,
        blockEntryEffects = false,
        blockVehicleEffects = false,
        counterEnabled = counterEnabled,
        counterValue = 0,
        bannedUserIds = emptySet(),
        mutedUserIds = emptySet(),
        adminUserIds = emptySet(),
        lockedSeats = emptySet(),
        seatRequests = emptyList(),
        seatInvites = emptyList(),
        luckyPrice = 0,
        luckyRange = "1-9",
        luckyJoinedIds = emptySet(),
        luckyNumbers = emptyMap(),
        luckyPhase = LuckyPhase.IDLE,
        luckyJoinOpen = false,
        luckyJoinEndsAt = 0L,
        luckyDrawEndsAt = 0L,
        luckyPot = 0L,
        luckyPayout = null,
        luckyRecords = emptyList(),
        luckyError = null,
        pouchActive = false,
        pouchTotalCoins = 0,
        pouchSlots = 1,
        pouchClaimed = false,
        rocketLevel = 1,
        rocketLaunched = false,
        rocketChestClaimed = false,
        rocketRecords = emptyList(),
        dmMessages = emptyList(),
        reported = false,
    )

    @Test
    fun twoRapidSends_comboIsTwoImmediately() {
        // Two sends, back to back, no dispatcher, no delay, no await:
        // combo must ALREADY be 2 — that is the fast-combo rule.
        val afterFirst = baseState().withGiftSendApplied(rose, listOf("Ara"))
        assertEquals(1, afterFirst.giftCombo)
        assertEquals("Rose", afterFirst.lastGiftName)
        // No chat line per tap — the jeevant card is the record.
        assertEquals(0, afterFirst.messages.size)
        assertEquals(1, afterFirst.counterValue)

        val afterSecond = afterFirst.withGiftSendApplied(rose, listOf("Rio"))
        assertEquals(2, afterSecond.giftCombo)
        assertEquals("Rose", afterSecond.lastGiftName)
        assertEquals(0, afterSecond.messages.size)
        assertEquals(2, afterSecond.counterValue)
    }

    @Test
    fun twoRapidCoinCuts_bothApplyImmediately() {
        // The coin cut the send path uses is synchronous arithmetic:
        // two cuts back to back both land at once, no waiting.
        val afterFirst = applyCoinDelta(8_000_000L, -100L)
        assertEquals(7_999_900L, afterFirst)
        val afterSecond = applyCoinDelta(afterFirst!!, -100L)
        assertEquals(7_999_800L, afterSecond)
    }

    @Test
    fun normalizeThemeId_unknownFallsBackToOfficial() {
        // A server-side "dark" (or blank / unknown) id must never stick:
        // the room falls back to the OFFICIAL black-dragon default.
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("dark"))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId(""))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("no-such-theme"))
        assertEquals(RoomTheme.OFFICIAL.id, normalizeThemeId("official"))
        assertEquals("midnight", normalizeThemeId("midnight"))
        assertEquals("golden", normalizeThemeId("golden"))
        assertEquals("ocean", normalizeThemeId("ocean"))
    }

    @Test
    fun withGiftSendApplied_copiesScaleComboAndTotal() {
        // Batch 2 integration: one call with copies=77 adds 77 to
        // the combo and charges price x copies x recipients once;
        // copies=1 keeps the old behaviour exactly.
        val rose = GiftItem(id = "rose", name = "Rose", emoji = "🌹", coinCost = 100, vipLevel = 0, category = "normal")
        val one = baseState().withGiftSendApplied(rose, listOf("Ara"))
        assertEquals(1, one.giftCombo)
        assertEquals(100L, one.giftLifetimeTotal)
        val many = baseState().withGiftSendApplied(rose, listOf("Ara", "Rio"), copies = 77)
        assertEquals(77, many.giftCombo)
        assertEquals(100L * 77L * 2L, many.giftLifetimeTotal)
        assertEquals(0, many.messages.size)
    }

    @Test
    fun rollback_restoresComboCounterAndLifetime() {
        val sent = baseState().withGiftSendApplied(rose, listOf("Ara", "Rio"), copies = 3)
        assertEquals(3, sent.giftCombo)
        val rolled = sent.withGiftSendRolledBack(rose, recipientCount = 2, copies = 3)
        assertEquals(0, rolled.giftCombo)
        assertEquals(0, rolled.counterValue)
        assertEquals(0L, rolled.giftLifetimeTotal)
    }

    @Test
    fun chatCard_upsertsOneRowPerRun() {
        val key = jeevantChatCardKey("me", "ara", "rose")
        var state = baseState().withJeevantChatCard(
            JeevantChatCard(key, "Me", "Ara", "Rose", 1, 100L),
        )
        state = state.withJeevantChatCard(
            JeevantChatCard(key, "Me", "Ara", "Rose", 31, 3_100L, 100.0, isHighest = true),
        )
        assertEquals(1, state.messages.size)
        assertEquals(31, state.messages[0].giftCard?.count)
        assertTrue(state.messages[0].giftCard?.isHighest == true)
        // Rollback removal takes the card row away.
        assertEquals(0, state.withJeevantChatCardRemoved(key).messages.size)
    }

    @Test
    fun comboBatchAndSeatFilter() {
        assertFalse(comboBatchReady(19))
        assertTrue(comboBatchReady(20))
        assertEquals(
            listOf("a", "c"),
            comboRecipientsStillSeated(listOf("a", "b", "c"), setOf("a", "c")),
        )
        // Seated list khali (poll glitch): koi drop nahi.
        assertEquals(
            listOf("a", "b"),
            comboRecipientsStillSeated(listOf("a", "b"), emptySet()),
        )
    }

    @Test
    fun luckyStreamCopiesLaunchAndFlight() {
        assertEquals(1, luckyStreamCopies(1))
        assertEquals(30, luckyStreamCopies(120))
        assertEquals(30, luckyStreamCopies(7777))
        // Aakhri copy 600ms launch window ke andar, flight 600ms:
        // pura combo ~1.2s me seat DP par.
        assertTrue(luckyStreamLaunchMs(29, 30) < LUCKY_STREAM_LAUNCH_MS)
        assertEquals(1200, LUCKY_STREAM_TOTAL_MS)
        assertEquals(0f, luckyStreamCopyProgress(0, 29, 30))
        assertEquals(1f, luckyStreamCopyProgress(1200, 29, 30))
        assertEquals(1f, luckyStreamCopyProgress(600, 0, 30))
    }
}
