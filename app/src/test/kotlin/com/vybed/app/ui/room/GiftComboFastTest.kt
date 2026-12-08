package com.vybed.app.ui.room

import androidx.compose.ui.unit.dp
import com.vybed.app.data.state.applyCoinDelta
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.party.RoomItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertEquals(1, afterFirst.messages.size)
        assertEquals(1, afterFirst.counterValue)

        val afterSecond = afterFirst.withGiftSendApplied(rose, listOf("Rio"))
        assertEquals(2, afterSecond.giftCombo)
        assertEquals("Rose", afterSecond.lastGiftName)
        assertEquals(2, afterSecond.messages.size)
        assertEquals(2, afterSecond.counterValue)
    }

    @Test
    fun twoRapidSends_eachEffectGetsAFreshId() {
        // The effect the VM builds per send must restart the overlay:
        // two sends in the same millisecond still get distinct ids.
        val first = GiftEffect(gift = rose, count = 1, recipientNames = listOf("Ara"), id = GiftEffectIds.next())
        val second = GiftEffect(gift = rose, count = 1, recipientNames = listOf("Rio"), id = GiftEffectIds.next())
        assertTrue(first.id != second.id)
        assertTrue(second.id > first.id)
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
    fun staleEffectClear_doesNotWipeNewerEffect() {
        // Effect 1 finishes late, after send 2 already replaced it:
        // clearing "1" must NOT wipe the showing effect "2".
        assertFalse(shouldClearGiftEffect(currentId = 2L, clearingId = 1L))
        assertFalse(shouldClearGiftEffect(currentId = null, clearingId = 1L))
        // The effect that IS showing may clear itself; a manual clear
        // (no id) always clears.
        assertTrue(shouldClearGiftEffect(currentId = 2L, clearingId = 2L))
        assertTrue(shouldClearGiftEffect(currentId = 2L, clearingId = null))
        assertTrue(shouldClearGiftEffect(currentId = null, clearingId = null))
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
    fun bigSentCount_thirtySendsThenTwentyMore_shows30Then50() {
        // Item 1 (2026-12-08): the big centre number is the LIVE sent
        // count — 30 sends show "30", 20 more sends show "50". The
        // count is giftCombo (+1 per send action, applied synchronously
        // by withGiftSendApplied), formatted by bigSentCountText.
        var state = baseState()
        repeat(30) { state = state.withGiftSendApplied(rose, listOf("Ara")) }
        assertEquals(30, state.giftCombo)
        assertEquals("30", bigSentCountText(state.giftCombo))
        repeat(20) { state = state.withGiftSendApplied(rose, listOf("Rio")) }
        assertEquals(50, state.giftCombo)
        assertEquals("50", bigSentCountText(state.giftCombo))
    }

    @Test
    fun bigSentCount_zeroComboShowsNothing() {
        // No sends yet in this burst -> no big number on screen.
        assertNull(bigSentCountText(0))
        assertEquals("1", bigSentCountText(1))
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
        assertTrue(many.messages.last().text.contains("x154"))
    }

    @Test
    fun sentGiftSizes_followExactScaleFactors() {
        // SUPERSEDED (item 9, 2026-12-08 ~14:53 IST): the old split
        // sizes (small 240dp / big 360dp, ratio 1.5x) are gone — with
        // the exact 2.0x scale factors on top the effective ratio
        // would have been 1.5 x 2.0 = 3.0x. Now there is ONE base box
        // (240dp) and ONE base emoji (128), and the factor alone
        // differentiates big/small — displayed ratio exactly 2.0x:
        // small static 148.8dp, small SVGA 178.56dp, big static
        // 297.6dp, big SVGA 357.12dp (~the old 360dp big size).
        val svgaKey = "gifts/svga/rose.svga"
        assertEquals(240.dp, SENT_GIFT_BASE_SIZE)
        assertEquals(240f, SENT_GIFT_BASE_SIZE.value, 0.001f)
        assertEquals(128, SENT_GIFT_BASE_EMOJI)
        assertEquals(148.8f, sentGiftDisplaySize(100_000L, "").value, 0.01f)
        assertEquals(178.56f, sentGiftDisplaySize(100_000L, svgaKey).value, 0.01f)
        assertEquals(297.6f, sentGiftDisplaySize(250_000L, "").value, 0.01f)
        assertEquals(357.12f, sentGiftDisplaySize(250_000L, svgaKey).value, 0.01f)
        assertEquals(
            2.0f,
            sentGiftDisplaySize(250_000L, svgaKey).value /
                sentGiftDisplaySize(100_000L, svgaKey).value,
            0.001f,
        )
    }
}
