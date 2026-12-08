package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Big-gift threshold tests — Part D follow-up (2026-12-08).
 *
 * FINAL (Mr. Wrong, 2026-12-08 ~13:21 IST: "200k se upar wala"):
 * a gift is BIG when its price is OVER 200,000 coins — then it gets
 * the big display (360dp + full-screen gold glow). 200,000 or less is
 * a normal gift (240dp, mid-screen pause, then flies to the receiver
 * DP). Category-agnostic: Normal, Lucky, CP, any gift — only the
 * price decides, never the category. Pure JVM tests, no Android
 * runtime: [isBigGift] is the single rule the overlay dispatches on.
 */
class GiftEffectOverlayTest {

    private fun gift(category: String, coinCost: Long) = GiftItem(
        id = "test-$category-$coinCost",
        name = "Test Gift",
        emoji = "\u2728",
        coinCost = coinCost,
        vipLevel = 0,
        category = category,
    )

    @Test
    fun threshold_isExactly200000() {
        // Single source of truth, one place to change. Was 500,000.
        assertEquals(200_000L, BIG_GIFT_COIN_THRESHOLD)
    }

    @Test
    fun boundary_200000IsNormal_200001IsBig() {
        // Strictly OVER 200k is big; exactly 200k is still normal.
        assertFalse(isBigGift(200_000L))
        assertTrue(isBigGift(200_001L))
    }

    @Test
    fun belowThreshold_isNormal() {
        assertFalse(isBigGift(0L))
        assertFalse(isBigGift(100L))
        assertFalse(isBigGift(20_000L))
        assertFalse(isBigGift(199_999L))
    }

    @Test
    fun aboveThreshold_isBig() {
        assertTrue(isBigGift(208_000L))
        assertTrue(isBigGift(250_000L))
        // 500,000 used to be the old boundary — now it is simply big.
        assertTrue(isBigGift(500_000L))
        assertTrue(isBigGift(1_000_000L))
    }

    @Test
    fun categoryAgnostic_normalGiftFollowsPriceOnly() {
        // Normal gift over 200k -> big; at exactly 200k -> normal.
        assertTrue(isBigGift(gift("normal", 200_001L).coinCost))
        assertTrue(isBigGift(gift("normal", 250_000L).coinCost))
        assertFalse(isBigGift(gift("normal", 200_000L).coinCost))
        assertFalse(isBigGift(gift("normal", 100L).coinCost))
    }

    @Test
    fun categoryAgnostic_luckyGiftFollowsPriceOnly() {
        // Lucky gift: same boundary as Normal — no Lucky-only gate.
        assertTrue(isBigGift(gift("lucky", 200_001L).coinCost))
        assertTrue(isBigGift(gift("lucky", 250_000L).coinCost))
        assertFalse(isBigGift(gift("lucky", 200_000L).coinCost))
        assertFalse(isBigGift(gift("lucky", 100L).coinCost))
    }

    @Test
    fun categoryAgnostic_cpAndOtherGiftsFollowPriceOnly() {
        assertTrue(isBigGift(gift("cp", 200_001L).coinCost))
        assertFalse(isBigGift(gift("cp", 200_000L).coinCost))
        assertTrue(isBigGift(gift("luxury", 1_000_000L).coinCost))
        assertFalse(isBigGift(gift("gift_box", 50_000L).coinCost))
    }
}
