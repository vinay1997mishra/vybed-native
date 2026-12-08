package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lucky win-effects tests (2026-12-08, reference video UPDATE §3–§4, §7).
 *
 * Pure JVM tests — the trigger rules, the orb text and the strip
 * accumulation live in [LuckyGift.kt] with no Android, no coroutines,
 * no I/O. What this file does NOT cover (needs a phone / Robolectric,
 * not a plain JVM test): the [RoomViewModel] actually setting
 * `winOrb` / `coinRain` (it needs an Android Context + SharedPreferences
 * via AppState — same documented limit as [LuckyGiftTest]), the rain
 * / orb actually rendering, or the 3s auto-dismiss firing. Those are
 * one-line StateFlow assignments + the UI LaunchedEffect timers in
 * [GoldCoinRain] / [WinOrbPopup] (see the Part A report).
 */
class LuckyWinEffectsTest {

    private val luckyBoat = GiftItem(
        id = "glass-boat",
        name = "Origami Boat",
        emoji = "\u26F5",
        coinCost = 3000L,
        vipLevel = 0,
        category = "lucky",
    )

    private fun winFor(
        id: Long = 1L,
        count: Int = 1,
        multiplier: Double = 30.0,
        winCoins: Long = 90_000L,
        claimed: Boolean = false,
    ): LuckyWin = LuckyWin(
        id = id,
        senderName = "You",
        gift = luckyBoat,
        count = count,
        multiplier = multiplier,
        winCoins = winCoins,
        claimed = claimed,
    )

    // ---- Gold coin rain trigger (video UPDATE §3) ----

    @Test
    fun coinRain_onlyOnBigWin_100xAndAbove() {
        // Big win threshold is the same 100x as the top banner.
        assertTrue(shouldShowCoinRain(100.0))
        assertTrue(shouldShowCoinRain(250.0))
        assertTrue(shouldShowCoinRain(1000.0))
    }

    @Test
    fun coinRain_notBelow100x() {
        // 99x is a good win but NOT a big win: no rain.
        assertFalse(shouldShowCoinRain(99.0))
        assertFalse(shouldShowCoinRain(99.9))
        assertFalse(shouldShowCoinRain(25.0))
        assertFalse(shouldShowCoinRain(3.0))
        assertFalse(shouldShowCoinRain(0.5))
        assertFalse(shouldShowCoinRain(0.0))
    }

    // ---- Win orb (video UPDATE §4) ----

    @Test
    fun winOrb_showsOnAnyWinAboveZero() {
        // Any win > 0 gets the centre orb — not just big wins.
        assertTrue(shouldShowWinOrb(winFor(winCoins = 90_000L)))
        assertTrue(shouldShowWinOrb(winFor(winCoins = 3_000L)))
        assertTrue(shouldShowWinOrb(winFor(winCoins = 1L)))
    }

    @Test
    fun winOrb_hiddenWithNoWinOrZeroWin() {
        assertFalse(shouldShowWinOrb(null))
        assertFalse(shouldShowWinOrb(winFor(winCoins = 0L)))
    }

    @Test
    fun winOrbText_matchesVideoFormat() {
        // Video: "Win 90000, 30 Times" / "Win 30000, 10 Times" /
        // "Win 60000, 20 Times".
        assertEquals("Win 90000, 30 Times", formatWinOrbText(winFor(winCoins = 90_000L, multiplier = 30.0)))
        assertEquals("Win 30000, 10 Times", formatWinOrbText(winFor(winCoins = 30_000L, multiplier = 10.0)))
        assertEquals("Win 60000, 20 Times", formatWinOrbText(winFor(winCoins = 60_000L, multiplier = 20.0)))
    }

    @Test
    fun winOrbText_smallMultiplierKeepsDecimal() {
        assertEquals("Win 40, 0.5 Times", formatWinOrbText(winFor(winCoins = 40L, multiplier = 0.5)))
        assertEquals("30", formatWinOrbMultiplierText(30.0))
        assertEquals("0.5", formatWinOrbMultiplierText(0.5))
    }

    // ---- Strip ×N accumulates (verify-only Part C fix 1) ----

    @Test
    fun stripCount_accumulatesAcrossSends() {
        // Video: the blue strip's ×N grows ×114 → ×120 → ×130,
        // it never resets while the win is still unclaimed.
        val first = accumulateLuckyWin(
            pending = winFor(id = 1L, count = 114, winCoins = 270_000L),
            id = 2L,
            senderName = "You",
            gift = luckyBoat,
            count = 6,
            multiplier = 30.0,
            winCoins = 15_000L,
        )
        assertEquals(120, first.count)
        val second = accumulateLuckyWin(
            pending = first,
            id = 3L,
            senderName = "You",
            gift = luckyBoat,
            count = 10,
            multiplier = 10.0,
            winCoins = 30_000L,
        )
        assertEquals(130, second.count)
        // The coins accumulate with the count (existing behaviour).
        assertEquals(270_000L + 15_000L + 30_000L, second.winCoins)
        // The multiplier is always the LATEST roll.
        assertEquals(10.0, second.multiplier, 0.0)
        assertEquals(3L, second.id)
    }

    @Test
    fun stripCount_noPending_startsAtThisSend() {
        val win = accumulateLuckyWin(
            pending = null,
            id = 1L,
            senderName = "You",
            gift = luckyBoat,
            count = 14,
            multiplier = 2.0,
            winCoins = 84_000L,
        )
        assertEquals(14, win.count)
        assertEquals(84_000L, win.winCoins)
    }

    // ---- "Total won" session total + chat line (verify-only Part C fix 2) ----

    @Test
    fun totalWon_growsWithEveryWin() {
        var total = 0L
        total = accumulateTotalWon(total, 90_000L)
        assertEquals(90_000L, total)
        total = accumulateTotalWon(total, 1_410_000L)
        assertEquals(1_500_000L, total)
        total = accumulateTotalWon(total, 13_500_000L)
        assertEquals(15_000_000L, total)
    }

    @Test
    fun totalWonLine_matchesVideoFormat() {
        // Video: "Total won 1500000 by sending 1x250000 coins" /
        // "Total won 15000000 by sending 12x250000 coins".
        assertEquals(
            "Total won 1500000 by sending 1x250000 coins",
            totalWonChatLine(1_500_000L, 1, 250_000L),
        )
        assertEquals(
            "Total won 15000000 by sending 12x250000 coins",
            totalWonChatLine(15_000_000L, 12, 250_000L),
        )
    }
}
