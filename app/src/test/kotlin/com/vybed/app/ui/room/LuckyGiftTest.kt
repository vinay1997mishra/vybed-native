package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.random.Random

/**
 * Lucky gift display tests (2026-12-08, reference video).
 *
 * Pure JVM tests — the win math lives in [LuckyGift.kt] with no
 * Android, no coroutines, no I/O, so a seeded [Random] makes every
 * roll deterministic. The ViewModel wiring (coins cut first, then
 * this same computation, then the strip/banner state) is the code in
 * [RoomViewModel.applyGiftSend] / [RoomViewModel.claimLuckyWin],
 * which a plain JVM test cannot construct (AppState needs an Android
 * Context + SharedPreferences) — same documented limit as
 * [GiftComboFastTest].
 *
 * What this file does NOT cover (needs a phone / Robolectric, not a
 * plain JVM test): the strip actually rendering, the receive button
 * crediting the wallet balance, the banner auto-dismissing after 6s,
 * or the Combo button re-sending. Those are UI + ViewModel wiring.
 */
class LuckyGiftTest {

    private val luckyCherry = GiftItem(
        id = "glass-cherry",
        name = "Cherry",
        emoji = "\uD83C\uDF52",
        coinCost = 10L,
        vipLevel = 0,
        category = "lucky",
    )

    private val luckyBoat = GiftItem(
        id = "glass-boat",
        name = "Origami Boat",
        emoji = "\u26F5",
        coinCost = 3000L,
        vipLevel = 0,
        category = "lucky",
    )

    private val normalRose = GiftItem(
        id = "rose",
        name = "Rose",
        emoji = "\uD83C\uDF39",
        coinCost = 100L,
        vipLevel = 0,
        category = "normal",
    )

    private fun winFor(
        gift: GiftItem = luckyCherry,
        count: Int = 1,
        seed: Long = 42L,
    ): LuckyWin = LuckyWin(
        id = 1L,
        senderName = "You",
        gift = gift,
        count = count,
        multiplier = 2.0,
        winCoins = gift.coinCost * count * 2L,
    )

    @Test
    fun nonLuckyGift_neverWins() {
        // A normal gift (or any non-"lucky" category) never wins:
        // multiplier 0, win 0, pool 0 — whatever the seed.
        val result = computeLuckyWin(normalRose, count = 5, random = Random(1L))
        assertEquals(0.0, result.multiplier, 0.0)
        assertEquals(0L, result.winCoins)
        assertEquals(0L, result.poolContribution)
        assertFalse(isLuckyGift(normalRose))
        assertTrue(isLuckyGift(luckyCherry))
    }

    @Test
    fun luckyGift_winIsSpendTimesMultiplier_cappedAt1000x() {
        // Win = floor(spend x multiplier), multiplier in [0.2, 1000].
        val count = 14
        val spend = luckyBoat.coinCost * count
        val result = computeLuckyWin(luckyBoat, count, random = Random(7L))
        assertTrue(result.multiplier >= 0.2)
        assertTrue(result.multiplier <= LUCKY_MAX_MULTIPLIER)
        assertEquals(floor(spend.toDouble() * result.multiplier).toLong(), result.winCoins)
        assertTrue(result.winCoins >= 0L)
    }

    @Test
    fun luckyGift_sameSeed_sameWin() {
        // Seeded rolls are deterministic: same seed, same win.
        val first = computeLuckyWin(luckyBoat, 14, random = Random(123L))
        val second = computeLuckyWin(luckyBoat, 14, random = Random(123L))
        assertEquals(first, second)
    }

    @Test
    fun multiplier_neverExceeds1000x_overManyDraws() {
        // 20,000 seeded draws: the cap holds, and most wins stay
        // small (0.2x–3x is the 85% tier, like the video's
        // 12,000–81,000 wins on a 42,000 spend).
        var max = 0.0
        var small = 0
        val draws = 20_000
        val random = Random(20261208L)
        repeat(draws) {
            val multiplier = rollLuckyMultiplier(random)
            assertTrue(multiplier >= 0.2)
            assertTrue(multiplier <= LUCKY_MAX_MULTIPLIER)
            if (multiplier > max) max = multiplier
            if (multiplier < 3.0) small++
        }
        assertTrue(max <= LUCKY_MAX_MULTIPLIER)
        val smallShare = small.toDouble() / draws
        assertTrue(smallShare > 0.70)
        assertTrue(smallShare < 0.95)
    }

    @Test
    fun prizePool_growsByTenPercentOfSpend() {
        // Every Lucky send adds 10% of its spend to the pool.
        val spend = luckyBoat.coinCost * 14L // 42,000
        assertEquals(4_200L, poolContributionFor(spend))
        // Two sends accumulate: 10% + 10%.
        val first = computeLuckyWin(luckyBoat, 14, random = Random(3L))
        val second = computeLuckyWin(luckyBoat, 5, random = Random(4L))
        val pool = first.poolContribution + second.poolContribution
        assertEquals(4_200L + 1_500L, pool)
        // A non-Lucky send adds nothing.
        assertEquals(0L, poolContributionFor(0L))
        assertEquals(0L, poolContributionFor(-100L))
    }

    @Test
    fun emptySend_neverWins() {
        val zeroCount = computeLuckyWin(luckyCherry, count = 0, random = Random(1L))
        assertEquals(0L, zeroCount.winCoins)
        assertEquals(0.0, zeroCount.multiplier, 0.0)
        val negativeCount = computeLuckyWin(luckyCherry, count = -2, random = Random(1L))
        assertEquals(0L, negativeCount.winCoins)
    }

    @Test
    fun chatLine_matchesVideoFormat() {
        // Video: "to All mics origami boat 14 in total, Win 21000 coins".
        assertEquals(
            "to All mics Origami Boat 14 in total, Win 21000 coins",
            luckyChatLine(
                giftName = "Origami Boat",
                count = 14,
                winCoins = 21000L,
                toAll = true,
                recipientNames = listOf("Ara", "Rio"),
            ),
        )
        // A send to named recipients lists them instead of "All mics".
        assertEquals(
            "to Ara, Rio Cherry 2 in total, Win 40 coins",
            luckyChatLine(
                giftName = "Cherry",
                count = 2,
                winCoins = 40L,
                toAll = false,
                recipientNames = listOf("Ara", "Rio"),
            ),
        )
    }

    @Test
    fun claimGuard_onlyOneClaimPerWin() {
        // No win -> nothing to claim.
        assertFalse(canClaimLuckyWin(null))
        // An unclaimed win claims exactly once.
        val win = winFor()
        assertTrue(canClaimLuckyWin(win))
        val claimed = win.claimed()
        assertTrue(claimed.claimed)
        assertFalse(canClaimLuckyWin(claimed))
        // Claiming again stays claimed (the guard never flips back).
        assertFalse(canClaimLuckyWin(claimed.claimed()))
        // The claim keeps the win amount (the ViewModel credits it).
        assertEquals(win.winCoins, claimed.winCoins)
    }

    @Test
    fun bigWinBanner_onlyAt100xAndAbove() {
        assertFalse(shouldShowLuckyBanner(0.5))
        assertFalse(shouldShowLuckyBanner(25.0))
        assertFalse(shouldShowLuckyBanner(99.9))
        assertTrue(shouldShowLuckyBanner(100.0))
        assertTrue(shouldShowLuckyBanner(250.0))
        assertTrue(shouldShowLuckyBanner(1000.0))
    }

    @Test
    fun multiplierDisplay_wholeAndSmall() {
        assertEquals("×250", formatLuckyMultiplier(250.0))
        assertEquals("×1000", formatLuckyMultiplier(1000.0))
        assertEquals("×100", formatLuckyMultiplier(100.0))
        assertEquals("×0.5", formatLuckyMultiplier(0.5))
    }

    @Test
    fun videoScenario_3000CoinGiftBatch14() {
        // The video's shape: 3,000-coin gift, 14 in a batch
        // (42,000 spend) — the win stays inside 0.2x–1000x and the
        // pool takes its 10%.
        val result = computeLuckyWin(luckyBoat, 14, random = Random(99L))
        assertTrue(result.winCoins in 8_400L..42_000_000L)
        assertEquals(4_200L, result.poolContribution)
    }
}
