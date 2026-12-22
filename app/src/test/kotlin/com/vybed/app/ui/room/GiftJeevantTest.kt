package com.vybed.app.ui.room

import com.vybed.app.data.api.GiftEventRow
import com.vybed.app.data.api.SendGiftResponse
import com.vybed.app.ui.gifts.GiftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GiftJeevantTest {

    private val balloon = GiftItem(
        id = "glass-balloon",
        name = "Balloon",
        emoji = "",
        coinCost = 10L,
        vipLevel = 0,
        category = "lucky",
    )

    private fun show(id: String, count: Int = 1) = JeevantGiftShow(
        id = id,
        gift = balloon,
        senderName = "Sender",
        receiverName = "Receiver",
        count = count,
        unitCoinCost = 10L,
        isLucky = true,
    )

    @Test
    fun bigGiftIsAlways55To70Percent() {
        assertEquals(0.55f, jeevantGiftWidthFraction(10L, 1.0))
        assertEquals(0.63f, jeevantGiftWidthFraction(10L, 25.0))
        assertEquals(0.70f, jeevantGiftWidthFraction(10L, 250.0))
        assertEquals(0.70f, jeevantGiftWidthFraction(300_000L, 0.0))
    }

    @Test
    fun luckyGiftIsNormalQuarterWidthNormalGiftStaysBig() {
        // Lucky: ~1/4 width whatever the price or multiplier.
        assertEquals(0.25f, LUCKY_GIFT_WIDTH_FRACTION)
        assertEquals(0.25f, jeevantGiftWidthFraction(true, 10L, 1.0))
        assertEquals(0.25f, jeevantGiftWidthFraction(true, 300_000L, 1000.0))
        // Normal gift: the big show is untouched.
        assertEquals(0.55f, jeevantGiftWidthFraction(false, 10L, 1.0))
        assertEquals(0.70f, jeevantGiftWidthFraction(false, 300_000L, 0.0))
    }

    @Test
    fun luckyFlightMovesContinuouslyWithNoStop() {
        // Bottom (800) -> seat DP (200): every step moves, the
        // middle is passed through, never held.
        assertEquals(800f, luckyFlightLerp(800f, 200f, 0f))
        assertEquals(650f, luckyFlightLerp(800f, 200f, 0.25f))
        assertEquals(500f, luckyFlightLerp(800f, 200f, 0.5f))
        assertEquals(350f, luckyFlightLerp(800f, 200f, 0.75f))
        assertEquals(200f, luckyFlightLerp(800f, 200f, 1f))
        // Progress outside 0..1 is clamped, never overshoots.
        assertEquals(800f, luckyFlightLerp(800f, 200f, -1f))
        assertEquals(200f, luckyFlightLerp(800f, 200f, 2f))
    }

    @Test
    fun winOrbOnlyAbove5x() {
        assertFalse(shouldShowJeevantWinOrb(1.0))
        assertFalse(shouldShowJeevantWinOrb(5.0))
        assertTrue(shouldShowJeevantWinOrb(6.0))
        assertTrue(shouldShowJeevantWinOrb(250.0))
    }

    @Test
    fun rainTiersStayLight() {
        assertEquals(0, jeevantRainTier(10L, 2.0))
        assertEquals(1, jeevantRainTier(10L, 10.0))
        assertEquals(2, jeevantRainTier(10L, 100.0))
        assertEquals(18, jeevantRainParticleCount(1))
        assertEquals(34, jeevantRainParticleCount(2))
    }

    @Test
    fun luckyReceiver20Normal100() {
        assertEquals(20L, jeevantReceivedCoins(100L, isLucky = true))
        assertEquals(100L, jeevantReceivedCoins(100L, isLucky = false))
    }

    @Test
    fun exactlyOnceGateDropsDuplicatesAndBlank() {
        val gate = JeevantExactlyOnceGate(cap = 3)
        assertTrue(gate.tryAccept("event-1"))
        assertFalse(gate.tryAccept("event-1"))
        assertFalse(gate.tryAccept(""))
        assertFalse(gate.tryAccept("  "))
        assertTrue(gate.tryAccept("event-2"))
    }

    @Test
    fun parallelShowsUpdateInPlaceAndCap() {
        var shows = addJeevantShowParallel(emptyList(), show("a", 1))
        shows = addJeevantShowParallel(shows, show("b", 1))
        shows = addJeevantShowParallel(shows, show("a", 7))
        assertEquals(2, shows.size)
        assertEquals(7, shows.first { it.id == "a" }.count)
        repeat(10) { i -> shows = addJeevantShowParallel(shows, show("s$i")) }
        assertEquals(6, shows.size)
    }

    @Test
    fun chatCardUpsertsInsteadOfSpamming() {
        val key = jeevantChatCardKey("u1", "u2", "glass-balloon")
        var cards = upsertJeevantChatCard(
            emptyList(),
            JeevantChatCard(key, "Sender", "Receiver", "Balloon", 1, 10L),
        )
        cards = upsertJeevantChatCard(
            cards,
            JeevantChatCard(key, "Sender", "Receiver", "Balloon", 31, 3_100L, 100.0, isHighest = true),
        )
        assertEquals(1, cards.size)
        assertEquals(31, cards[0].count)
        assertTrue(cards[0].isHighest)
    }

    @Test
    fun serverResponseIsTheOnlyWinSource() {
        val response = SendGiftResponse(
            ok = true,
            eventId = "event-9",
            giftCost = 10L,
            giftCount = 31,
            luckyMultiplier = 100,
            luckyWinCoins = 31_000L,
        )
        val built = jeevantShowFromServer(response, balloon, "Sender", "Receiver", "key-1")
        assertEquals("event-9", built?.id)
        assertEquals(100.0, built?.multiplier)
        assertEquals(31_000L, built?.winCoins)
        // Lucky received = 20% of 310.
        assertEquals(62L, built?.receivedCoins)
    }

    @Test
    fun unconfirmedServerResponseShowsNothing() {
        val response = SendGiftResponse(ok = false, error = "insufficient_coins")
        assertNull(jeevantShowFromServer(response, balloon, "Sender", "Receiver", "key-1"))
    }

    @Test
    fun stripAccumulatesPerRun() {
        val first = show("a", 1).copy(senderId = "u1", receiverId = "u2")
        val second = show("b", 1).copy(senderId = "u1", receiverId = "u2", winCoins = 500L)
        val other = show("c", 1).copy(senderId = "u3", receiverId = "u2")
        var strips = accumulateJeevantStrip(emptyList(), first)
        strips = accumulateJeevantStrip(strips, second)
        strips = accumulateJeevantStrip(strips, other)
        assertEquals(2, strips.size)
        val run = strips.first { it.senderId == "u1" }
        assertEquals(2, run.count)
        assertEquals(500L, run.winCoins)
    }

    @Test
    fun eventShowReadsServerValues() {
        val event = GiftEventRow(
            id = "ev-1", senderUserId = "u1", receiverUserId = "u2",
            giftId = "glass-balloon", coinCost = 10L, count = 31,
            luckyMultiplier = 250, luckyWinCoins = 77_500L,
            senderName = "Ara", receiverName = "Rio",
        )
        val built = jeevantShowFromEvent(event, balloon, senderVipLevel = 12)
        assertEquals("ev-1", built?.id)
        assertEquals(250.0, built?.multiplier)
        assertEquals(77_500L, built?.winCoins)
        assertEquals(62L, built?.receivedCoins)
        assertTrue(built?.isPro == true)
        assertNull(jeevantShowFromEvent(event.copy(id = ""), balloon))
    }

    @Test
    fun optimisticShowHasNoInventedWin() {
        val optimistic = jeevantOptimisticShow(
            idempotencyKey = "key-9", gift = balloon,
            senderId = "me", senderName = "Me",
            receiverId = "u2", receiverName = "Rio", count = 5,
        )
        assertTrue(optimistic.optimistic)
        assertEquals(0.0, optimistic.multiplier, 0.0)
        assertEquals(0L, optimistic.winCoins)
        assertEquals(10L, optimistic.receivedCoins)
    }

    @Test
    fun bigGiftThresholdStays200k() {
        assertEquals(200_000L, BIG_GIFT_COIN_THRESHOLD)
        assertFalse(isBigGift(200_000L))
        assertTrue(isBigGift(200_001L))
    }

    @Test
    fun milestonesMatchCountingStrip() {
        assertTrue(isJeevantMilestone(30))
        assertTrue(isJeevantMilestone(700))
        assertFalse(isJeevantMilestone(31))
    }
    @Test
    fun goldenTeaCupSingleGetsFullCentreShowComboStaysFast() {
        assertTrue(isGoldenTeaCupSingle("golden-tea-cup", 1))
        assertFalse(isGoldenTeaCupSingle("golden-tea-cup", 120))
        assertFalse(isGoldenTeaCupSingle("glass-balloon", 1))
        assertEquals(5_800, GOLDEN_TEA_CUP_SHOW_MS)
        assertEquals(6_000L, GOLDEN_TEA_CUP_VISIBLE_MS)
        assertEquals(0.86f, GOLDEN_TEA_CUP_WIDTH_FRACTION)
    }
}
