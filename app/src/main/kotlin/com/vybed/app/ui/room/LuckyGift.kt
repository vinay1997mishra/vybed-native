package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem
import kotlin.math.floor
import kotlin.random.Random

/**
 * Lucky gift display — LOCAL ONLY (2026-12-08, reference video).
 *
 * The video is an EXAMPLE only (how it should look); the other app's
 * name/code is never used. VybeD has NO server Lucky rebate engine —
 * Flutter has none either (`family_rules.dart`: lucky/rebate gifts only
 * count at a 0.1 factor). So the win is computed LOCALLY, on this
 * phone, from the gift that was just sent:
 *
 * - Only category "lucky" gifts win (the LUCKY tab: 65 glass gifts,
 *   10–5,000 coins each — see [GiftCatalog]).
 * - Win = total spend (price x count) x a multiplier, capped at
 *   1000x ("You can get up to 1000 times the coin rebate"). Most
 *   wins are small (0.2x–3x of the spend — like the video: a 3,000
 *   coin gift winning 12,000–81,000 over a batch), big multipliers
 *   are rare, 1000x is the jackpot.
 * - Every Lucky send adds 10% of its spend to the real-time prize
 *   pool, which only grows locally.
 * - The win is claimed with the "receive" button on the blue send
 *   strip: the coins land in the local wallet through the existing
 *   coin-apply path, and a win can only ever be claimed once
 *   ([canClaimLuckyWin] / [LuckyWin.claimed]).
 *
 * Everything in this file is pure Kotlin — no Android, no coroutines,
 * no I/O — so the win math is unit-testable on the plain JVM with a
 * seeded [Random] (deterministic per seed).
 */

/** Hard cap on the Lucky multiplier: never more than 1000x. */
const val LUCKY_MAX_MULTIPLIER: Double = 1000.0

/** A win at this multiplier or above is a "big win": it also gets the
 * top Lucky banner (video: "×250 Times" + Pro badge). */
const val LUCKY_BIG_WIN_MULTIPLIER: Double = 100.0

/** Share of each Lucky spend that joins the real-time prize pool
 * (spend / 10 = 10%). */
const val LUCKY_POOL_SHARE_DIVISOR: Long = 10L

/** The rebate strip line (video, GiftPanel LUCKY tab). */
const val LUCKY_REBATE_TEXT: String = "You can get up to 1000 times the coin rebate"

/**
 * One Lucky win waiting on the blue send strip: who sent it, which
 * gift, how many, the multiplier, and the coins to receive.
 * [claimed] is the double-claim guard — once true, it can never be
 * claimed again (see [canClaimLuckyWin]).
 */
data class LuckyWin(
    val id: Long,
    val senderName: String,
    val gift: GiftItem,
    val count: Int,
    val multiplier: Double,
    val winCoins: Long,
    val claimed: Boolean = false,
)

/** One big Lucky win for the top banner (video: purple-gold strip
 * with wings + crown, winner DP + name + level, "Win X by sending
 * [gift]", big gold "×N Times" + "Pro" badge). */
data class LuckyBanner(
    val winnerName: String,
    val winnerLevel: Int,
    val giftName: String,
    val winCoins: Long,
    val multiplier: Double,
)

/** The result of one Lucky win roll. */
data class LuckyWinResult(
    val multiplier: Double,
    val winCoins: Long,
    val poolContribution: Long,
)

/** True when this gift can win — only the "lucky" category. */
fun isLuckyGift(gift: GiftItem): Boolean = gift.category == "lucky"

/**
 * Rolls one Lucky multiplier (0.2x–1000x). Mostly small, like the
 * video (a 3,000-coin gift winning roughly 0.4x–2x of the batch
 * spend); big multipliers are rare and 1000x is the jackpot:
 * 85% -> 0.2–3x, 10% -> 3–25x, 4% -> 25–100x, 0.9% -> 100–500x,
 * 0.1% -> exactly 1000x. Never above [LUCKY_MAX_MULTIPLIER].
 */
fun rollLuckyMultiplier(random: Random): Double {
    val roll = random.nextDouble()
    return when {
        roll < 0.85 -> 0.2 + random.nextDouble() * 2.8
        roll < 0.95 -> 3.0 + random.nextDouble() * 22.0
        roll < 0.99 -> 25.0 + random.nextDouble() * 75.0
        roll < 0.999 -> 100.0 + random.nextDouble() * 400.0
        else -> LUCKY_MAX_MULTIPLIER
    }.coerceIn(0.0, LUCKY_MAX_MULTIPLIER)
}

/** Prize-pool share of one Lucky spend (10%, integer division). */
fun poolContributionFor(spendCoins: Long): Long =
    if (spendCoins <= 0L) 0L else spendCoins / LUCKY_POOL_SHARE_DIVISOR

/**
 * Computes the Lucky win for sending [count] copies of [gift].
 * Non-Lucky gifts and empty sends never win (multiplier 0, win 0,
 * pool 0). The [random] source is injectable so tests can seed it
 * and get a deterministic roll.
 */
fun computeLuckyWin(
    gift: GiftItem,
    count: Int,
    random: Random = Random.Default,
): LuckyWinResult {
    if (!isLuckyGift(gift) || count <= 0) return LuckyWinResult(0.0, 0L, 0L)
    val spend = gift.coinCost * count.toLong()
    if (spend <= 0L) return LuckyWinResult(0.0, 0L, 0L)
    val multiplier = rollLuckyMultiplier(random)
    val win = floor(spend.toDouble() * multiplier).toLong().coerceAtLeast(0L)
    return LuckyWinResult(multiplier, win, poolContributionFor(spend))
}

/** True when this multiplier earns the top Lucky banner. */
fun shouldShowLuckyBanner(multiplier: Double): Boolean =
    multiplier >= LUCKY_BIG_WIN_MULTIPLIER

/** Display form of a multiplier: "×250" (whole) or "×0.5" (small). */
fun formatLuckyMultiplier(multiplier: Double): String =
    if (multiplier >= 1.0) "\u00D7${multiplier.toInt()}"
    else "\u00D7${"%.1f".format(multiplier)}"

/**
 * The chat line for a Lucky send (video: "to All mics origami boat
 * 14 in total, Win 21000 coins"). [toAll] is true when the gift went
 * to every seated user ("All mics"); otherwise the recipient names
 * are listed.
 */
fun luckyChatLine(
    giftName: String,
    count: Int,
    winCoins: Long,
    toAll: Boolean,
    recipientNames: List<String>,
): String {
    val target = if (toAll) "All mics" else recipientNames.joinToString(", ")
    return "to $target $giftName $count in total, Win $winCoins coins"
}

/** Double-claim guard: only an existing, unclaimed win may be claimed. */
fun canClaimLuckyWin(win: LuckyWin?): Boolean = win != null && !win.claimed

/** Marks a win claimed (the claim itself credits the wallet in the
 * ViewModel — this pure copy only flips the guard). */
fun LuckyWin.claimed(): LuckyWin = copy(claimed = true)
