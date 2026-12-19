package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lucky display-rule tests — SERVER TRUTH (jeevant, 2026-12-18).
 *
 * The win is never rolled or claimed on the phone: it arrives in
 * the send response / gift event. These tests pin only the display
 * rules that read server values — banner trigger, received
 * 20%/100%, prize-pool share, packages banner, fixed big-win set.
 */
class LuckyGiftTest {

    private val luckyCherry = GiftItem(
        id = "glass-cherry", name = "Cherry", emoji = "",
        coinCost = 10L, vipLevel = 0, category = "lucky",
    )
    private val normalRose = GiftItem(
        id = "rose", name = "Rose", emoji = "",
        coinCost = 100L, vipLevel = 0, category = "normal",
    )

    @Test
    fun onlyLuckyCategoryCanWin() {
        assertTrue(isLuckyGift(luckyCherry))
        assertFalse(isLuckyGift(normalRose))
    }

    @Test
    fun bigWinMultipliers_areTheFixedSet() {
        assertEquals(
            listOf(100.0, 200.0, 250.0, 300.0, 400.0, 500.0, 550.0, 700.0, 750.0, 1000.0),
            LUCKY_BANNER_MULTIPLIERS,
        )
        assertEquals(1000.0, LUCKY_MAX_MULTIPLIER, 0.0)
    }

    @Test
    fun prizePool_growsByTenPercentOfSpend() {
        assertEquals(420L, poolContributionFor(4_200L))
        assertEquals(0L, poolContributionFor(0L))
        assertEquals(0L, poolContributionFor(-100L))
    }

    @Test
    fun bigWinBanner_onlyAt100xAndAboveAnd400kTotal() {
        assertFalse(shouldShowLuckyBanner(0.5, 500_000L, 1))
        assertFalse(shouldShowLuckyBanner(25.0, 500_000L, 1))
        assertFalse(shouldShowLuckyBanner(99.9, 500_000L, 1))
        assertTrue(shouldShowLuckyBanner(100.0, 500_000L, 1))
        assertTrue(shouldShowLuckyBanner(250.0, 500_000L, 1))
        assertTrue(shouldShowLuckyBanner(1000.0, 500_000L, 1))
    }

    @Test
    fun bigWinBanner_needs400kTotalSendValue() {
        assertEquals(400_000L, LUCKY_BANNER_MIN_TOTAL_VALUE)
        assertFalse(shouldShowLuckyBanner(1000.0, 399_999L, 1))
        assertFalse(shouldShowLuckyBanner(250.0, 3_000L, 1))
        assertTrue(shouldShowLuckyBanner(100.0, 400_000L, 1))
        // Combo total: cheap gift x big count reaches the threshold.
        assertTrue(shouldShowLuckyBanner(250.0, 4_000L * 100L, 100))
        assertFalse(shouldShowLuckyBanner(1000.0, 200L * 100L, 100))
    }

    @Test
    fun bigWinBanner_77ComboAlwaysRuns() {
        assertEquals(77, LUCKY_BANNER_COMBO_TRIGGER)
        assertTrue(shouldShowLuckyBanner(1000.0, 100L, 77))
        assertTrue(shouldShowLuckyBanner(250.0, 3_000L, 77))
        assertFalse(shouldShowLuckyBanner(1000.0, 100L, 76))
        assertFalse(shouldShowLuckyBanner(1000.0, 100L, 78))
        // Multiplier gate still holds at 77.
        assertFalse(shouldShowLuckyBanner(25.0, 500_000L, 77))
    }

    @Test
    fun multiplierDisplay_wholeAndSmall() {
        assertEquals("×250", formatLuckyMultiplier(250.0))
        assertEquals("×1000", formatLuckyMultiplier(1000.0))
        assertEquals("×0.5", formatLuckyMultiplier(0.5))
    }

    @Test
    fun packagesBanner_poolAndWinBothNeeded() {
        assertFalse(isLuckyPackagesActive(0L, hasLuckyWinThisSession = true))
        assertFalse(isLuckyPackagesActive(4_200L, hasLuckyWinThisSession = false))
        assertTrue(isLuckyPackagesActive(4_200L, hasLuckyWinThisSession = true))
    }

    @Test
    fun luckyReceivedCoins_twentyPercentForLucky_fullForNormal() {
        assertEquals(20L, luckyReceivedCoins(100L, isLucky = true))
        assertEquals(600L, luckyReceivedCoins(3000L, isLucky = true))
        assertEquals(100L, luckyReceivedCoins(100L, isLucky = false))
        assertEquals(3000L, luckyReceivedCoins(3000L, isLucky = false))
        // Rounding floors, like the server (99 -> 19, never 20).
        assertEquals(19L, luckyReceivedCoins(99L, isLucky = true))
        assertEquals(0L, luckyReceivedCoins(0L, isLucky = true))
        assertEquals(0L, luckyReceivedCoins(-100L, isLucky = true))
    }
}
