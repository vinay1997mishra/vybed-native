package com.vybed.app.ui.room

import androidx.compose.ui.unit.dp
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

    // ---- Exact display scale factors (item 9, 2026-12-08 ~14:53 IST) ----
    //
    // FINAL: big gift SVGA x1.488 / static x1.24, small gift SVGA
    // x0.744 / static x0.62 — big/small = 2.0x on both paths. One
    // place: the four GIFT_SCALE_* constants + [giftDisplayScale].

    private val svgaKey = "gifts/svga/rose.svga"

    @Test
    fun scaleFactors_areExact() {
        assertEquals(1.488f, GIFT_SCALE_BIG_SVGA, 0.0001f)
        assertEquals(1.24f, GIFT_SCALE_BIG_STATIC, 0.0001f)
        assertEquals(0.744f, GIFT_SCALE_SMALL_SVGA, 0.0001f)
        assertEquals(0.62f, GIFT_SCALE_SMALL_STATIC, 0.0001f)
    }

    @Test
    fun scale_bigGift_svga1488_static124() {
        assertEquals(1.488f, giftDisplayScale(250_000L, svgaKey), 0.0001f)
        assertEquals(1.488f, giftDisplayScale(200_001L, svgaKey), 0.0001f)
        assertEquals(1.24f, giftDisplayScale(250_000L, ""), 0.0001f)
        assertEquals(1.24f, giftDisplayScale(200_001L, ""), 0.0001f)
    }

    @Test
    fun scale_smallGift_svga0744_static062() {
        assertEquals(0.744f, giftDisplayScale(100_000L, svgaKey), 0.0001f)
        assertEquals(0.744f, giftDisplayScale(200_000L, svgaKey), 0.0001f)
        assertEquals(0.62f, giftDisplayScale(100_000L, ""), 0.0001f)
        assertEquals(0.62f, giftDisplayScale(200_000L, ""), 0.0001f)
    }

    @Test
    fun scale_boundary_200000Small_200001Big_bothPaths() {
        // The boundary comes from the ONE threshold constant
        // ([BIG_GIFT_COIN_THRESHOLD] = 200,000) — the scale rule
        // never hardcodes its own 200k.
        assertEquals(0.744f, giftDisplayScale(BIG_GIFT_COIN_THRESHOLD, svgaKey), 0.0001f)
        assertEquals(0.62f, giftDisplayScale(BIG_GIFT_COIN_THRESHOLD, ""), 0.0001f)
        assertEquals(1.488f, giftDisplayScale(BIG_GIFT_COIN_THRESHOLD + 1, svgaKey), 0.0001f)
        assertEquals(1.24f, giftDisplayScale(BIG_GIFT_COIN_THRESHOLD + 1, ""), 0.0001f)
    }

    @Test
    fun scale_belowSvgaGate_isStaticEvenWithKey() {
        // SVGA plays only at unit price >= 20,000: a cheap gift with
        // an SVGA file still renders static (0.62), never 0.744.
        assertEquals(0.62f, giftDisplayScale(100L, svgaKey), 0.0001f)
        assertEquals(0.62f, giftDisplayScale(19_999L, svgaKey), 0.0001f)
        assertEquals(0.744f, giftDisplayScale(20_000L, svgaKey), 0.0001f)
    }

    @Test
    fun scale_ratio_bigOverSmall_isExactlyTwo_bothPaths() {
        assertEquals(2.0f, GIFT_SCALE_BIG_SVGA / GIFT_SCALE_SMALL_SVGA, 0.001f)
        assertEquals(2.0f, GIFT_SCALE_BIG_STATIC / GIFT_SCALE_SMALL_STATIC, 0.001f)
        assertEquals(
            2.0f,
            giftDisplayScale(250_000L, svgaKey) / giftDisplayScale(100_000L, svgaKey),
            0.001f,
        )
        assertEquals(
            2.0f,
            giftDisplayScale(250_000L, "") / giftDisplayScale(100_000L, ""),
            0.001f,
        )
    }

    @Test
    fun scale_svgaIs1Point2xStatic_withinEachClass() {
        assertEquals(1.2f, GIFT_SCALE_BIG_SVGA / GIFT_SCALE_BIG_STATIC, 0.001f)
        assertEquals(1.2f, GIFT_SCALE_SMALL_SVGA / GIFT_SCALE_SMALL_STATIC, 0.001f)
    }

    @Test
    fun displaySize_base240_timesFactor() {
        // Single base box (240dp) x exact factor — big/small
        // displayed ratio is exactly 2.0x, not 1.5x x 2.0x = 3.0x.
        assertEquals(240.dp, SENT_GIFT_BASE_SIZE)
        assertEquals(128, SENT_GIFT_BASE_EMOJI)
        assertEquals(357.12f, sentGiftDisplaySize(250_000L, svgaKey).value, 0.01f)
        assertEquals(297.6f, sentGiftDisplaySize(250_000L, "").value, 0.01f)
        assertEquals(178.56f, sentGiftDisplaySize(100_000L, svgaKey).value, 0.01f)
        assertEquals(148.8f, sentGiftDisplaySize(100_000L, "").value, 0.01f)
        assertEquals(
            2.0f,
            sentGiftDisplaySize(250_000L, svgaKey).value /
                sentGiftDisplaySize(100_000L, svgaKey).value,
            0.001f,
        )
        assertEquals(
            2.0f,
            sentGiftDisplaySize(250_000L, "").value /
                sentGiftDisplaySize(100_000L, "").value,
            0.001f,
        )
    }
}
