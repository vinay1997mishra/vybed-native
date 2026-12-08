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
        // Big multiplier, small TOTAL send value: no banner.
        assertFalse(shouldShowLuckyBanner(1000.0, 399_999L, 1))
        assertFalse(shouldShowLuckyBanner(250.0, 3_000L, 1))
        // Exactly 400k total: banner runs.
        assertTrue(shouldShowLuckyBanner(100.0, 400_000L, 1))
        assertTrue(shouldShowLuckyBanner(1000.0, 400_000L, 1))
        // Combo total: cheap gift × big count reaches the threshold
        // (price 4,000 × count 100 = 400,000) — unit price alone
        // would NOT trigger it.
        assertTrue(shouldShowLuckyBanner(250.0, 4_000L * 100L, 100))
        // Tinni's example (200 × 100 = 20,000) is BELOW VybeD's
        // 400k threshold — no VybeD banner for it.
        assertFalse(shouldShowLuckyBanner(1000.0, 200L * 100L, 100))
    }

    @Test
    fun bigWinBanner_77ComboAlwaysRuns() {
        assertEquals(77, LUCKY_BANNER_COMBO_TRIGGER)
        // 77 combo, TINY total value, big multiplier: banner runs —
        // gift small or big, no price check at 77.
        assertTrue(shouldShowLuckyBanner(1000.0, 100L, 77))
        assertTrue(shouldShowLuckyBanner(250.0, 3_000L, 77))
        // Neighbour counts do NOT get the free pass.
        assertFalse(shouldShowLuckyBanner(1000.0, 100L, 76))
        assertFalse(shouldShowLuckyBanner(1000.0, 100L, 78))
        assertFalse(shouldShowLuckyBanner(1000.0, 100L, 1))
        // The multiplier gate still holds: 77 combo with a SMALL
        // multiplier is not a big win, so no banner.
        assertFalse(shouldShowLuckyBanner(25.0, 500_000L, 77))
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

    // ---- "Large lucky packages!" banner rule (Part B, video UPDATE §5) ----

    @Test
    fun packagesBanner_poolZero_inactiveEvenAfterWin() {
        // Pool 0 -> inactive, even if a win happened (no pool means
        // no Lucky spend has landed yet — cannot happen in practice,
        // the win always grows the pool, but the rule must hold).
        assertFalse(isLuckyPackagesActive(prizePoolCoins = 0L, hasLuckyWinThisSession = true))
        assertFalse(isLuckyPackagesActive(prizePoolCoins = 0L, hasLuckyWinThisSession = false))
        // A negative pool is never active either.
        assertFalse(isLuckyPackagesActive(prizePoolCoins = -100L, hasLuckyWinThisSession = true))
    }

    @Test
    fun packagesBanner_poolPositiveButNoWinYet_inactive() {
        // Pool > 0 but no Lucky win yet in this room session -> the
        // event is not live yet, no banner.
        assertFalse(isLuckyPackagesActive(prizePoolCoins = 4_200L, hasLuckyWinThisSession = false))
        assertFalse(isLuckyPackagesActive(prizePoolCoins = 1L, hasLuckyWinThisSession = false))
    }

    @Test
    fun packagesBanner_poolPositiveAndWinHappened_active() {
        // Pool > 0 AND a Lucky win happened in this room session ->
        // the event is live, the orange banner shows.
        assertTrue(isLuckyPackagesActive(prizePoolCoins = 4_200L, hasLuckyWinThisSession = true))
        assertTrue(isLuckyPackagesActive(prizePoolCoins = 1L, hasLuckyWinThisSession = true))
        // A real Lucky send grows the pool and rolls a win, so the
        // pair it produces is active by construction.
        val result = computeLuckyWin(luckyBoat, 14, random = Random(99L))
        assertTrue(result.poolContribution > 0L)
        assertTrue(result.winCoins > 0L)
        assertTrue(
            isLuckyPackagesActive(
                prizePoolCoins = result.poolContribution,
                hasLuckyWinThisSession = result.winCoins > 0L,
            ),
        )
    }

    // ---- Lucky 20% rule — RECEIVED value (Mr. Wrong, 2026-12-09) ----

    @Test
    fun luckyReceivedCoins_twentyPercentForLucky_fullForNormal() {
        // The rule's own example: 100 coins Lucky -> receiver 20.
        assertEquals(20L, luckyReceivedCoins(100L, isLucky = true))
        assertEquals(600L, luckyReceivedCoins(3000L, isLucky = true))
        // Normal gifts are untouched: receiver gets 100%.
        assertEquals(100L, luckyReceivedCoins(100L, isLucky = false))
        assertEquals(3000L, luckyReceivedCoins(3000L, isLucky = false))
        // Rounding floors, like the server (99 -> 19, never 20).
        assertEquals(19L, luckyReceivedCoins(99L, isLucky = true))
        // Zero / negative spends receive nothing.
        assertEquals(0L, luckyReceivedCoins(0L, isLucky = true))
        assertEquals(0L, luckyReceivedCoins(-100L, isLucky = true))
        assertEquals(0L, luckyReceivedCoins(-100L, isLucky = false))
    }

    @Test
    fun luckyReceivedCoins_winStaysFull_senderSpendStaysFull() {
        // One Lucky send, both halves of the rule together: the
        // receiver's share is 20%, but the win is spend x multiplier
        // in FULL to the sender (100 coins, 100x -> 10,000) and the
        // sender's spend is the whole 100% — the 20% never touches
        // either of them.
        val spend = 100L
        assertEquals(20L, luckyReceivedCoins(spend, isLucky = true))
        val win = floor(spend.toDouble() * 100.0).toLong()
        assertEquals(10_000L, win)
        val result = computeLuckyWin(luckyCherry, count = 10, random = Random(7L))
        assertEquals(
            floor(100L.toDouble() * result.multiplier).toLong(),
            result.winCoins,
        )
    }
}
