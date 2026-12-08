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
 * THE fixed big-win multipliers (Mr. Wrong, 2026-12-08): a big Lucky
 * win is NEVER a random number — it is always one of these ten:
 * ×100, ×200, ×250, ×300, ×400, ×500, ×550, ×700, ×750, ×1000.
 * (×250 was only ever one example.) ONE place: the roll, the banner
 * and the tests all read this list, never a hardcoded copy.
 */
val LUCKY_BANNER_MULTIPLIERS: List<Double> =
    listOf(100.0, 200.0, 250.0, 300.0, 400.0, 500.0, 550.0, 700.0, 750.0, 1000.0)

/**
 * Picks one big-win multiplier from the fixed set (100x–750x — the
 * 1000x jackpot is rolled separately, see [rollLuckyMultiplier]).
 * Uniform over the nine non-jackpot values.
 */
fun rollBigWinMultiplier(random: Random): Double {
    val big = LUCKY_BANNER_MULTIPLIERS.filter { it < LUCKY_MAX_MULTIPLIER }
    return big[random.nextInt(big.size)]
}

/**
 * Rolls one Lucky multiplier (0.2x–1000x). Mostly small, like the
 * video (a 3,000-coin gift winning roughly 0.4x–2x of the batch
 * spend); big multipliers are rare and 1000x is the jackpot:
 * 85% -> 0.2–3x, 10% -> 3–25x, 4% -> 25–100x (continuous, under
 * 100x), 0.9% -> one of the FIXED big multipliers 100x–750x (see
 * [LUCKY_BANNER_MULTIPLIERS]), 0.1% -> exactly 1000x. Never above
 * [LUCKY_MAX_MULTIPLIER]. The rolled multiplier is THE multiplier
 * everywhere: the win coins ([computeLuckyWin]), the top banner and
 * the win orb all use this same value, so they can never disagree.
 */
fun rollLuckyMultiplier(random: Random): Double {
    val roll = random.nextDouble()
    return when {
        roll < 0.85 -> 0.2 + random.nextDouble() * 2.8
        roll < 0.95 -> 3.0 + random.nextDouble() * 22.0
        roll < 0.99 -> 25.0 + random.nextDouble() * 75.0
        roll < 0.999 -> rollBigWinMultiplier(random)
        else -> LUCKY_MAX_MULTIPLIER
    }.coerceIn(0.0, LUCKY_MAX_MULTIPLIER)
}

/**
 * Top-banner gradient colours by multiplier tier — ONE place (one
 * function): change a colour here and every banner follows. Returns
 * ARGB hex (0xAARRGGBB) so the mapping is pure Kotlin and
 * unit-testable on the plain JVM; [LuckyTopBanner] converts each
 * with `Color(hex)`.
 *
 * Tiers — SENSIBLE DEFAULT until Mr. Wrong confirms the exact
 * mapping (2026-12-08 order): 100–250 = purple, 300–500 = gold,
 * 550–750 = red/orange, 1000 = special rainbow/gold-red. The
 * banner is someone ELSE's win broadcast (another room's win, or
 * your own — it shows in every room), and its colour follows the
 * win's multiplier tier.
 */
fun luckyBannerGradientHex(multiplier: Double): List<Long> = when {
    multiplier >= 1000.0 -> listOf(0xFFD32F2FL, 0xFFFFD54AL, 0xFF7B1FA2L, 0xFFFF8F00L)
    multiplier >= 550.0 -> listOf(0xFFD32F2FL, 0xFFFF8F00L, 0xFFB71C1CL)
    multiplier >= 300.0 -> listOf(0xFFFF8F00L, 0xFFFFD54AL, 0xFFB8860BL)
    else -> listOf(0xFF7B1FA2L, 0xFF37275CL, 0xFF1E0B33L)
}

/** Prize-pool share of one Lucky spend (10%, integer division). */
fun poolContributionFor(spendCoins: Long): Long =
    if (spendCoins <= 0L) 0L else spendCoins / LUCKY_POOL_SHARE_DIVISOR

/**
 * Lucky 20% rule — RECEIVED value (Mr. Wrong, 2026-12-09 01:05 IST):
 * a Lucky gift's receiver gets only 20% of its coin value (a 100-coin
 * Lucky gift -> 20 diamonds); a normal gift's receiver gets 100%.
 * The sender always spends 100% — the 20% never touches the spend.
 * The Lucky WIN is NOT cut: the win (spend x multiplier, see
 * [computeLuckyWin]) goes in FULL to the sender's wallet
 * ([RoomViewModel.claimLuckyWin]) — no 20% calculation on the win
 * (100 coins, 100x -> 10,000 coins to the sender).
 * ONE place: room ranking, rocket / rocket-exp, the seat-heart
 * calculator and the gift-history ledger all read this, never a
 * hardcoded 20% copy. The server applies the same rule
 * (native-backend `RECEIVED_COINS_SQL`); this is the app-side mirror
 * for every received value the app computes locally.
 */
const val LUCKY_RECEIVER_SHARE_PERCENT: Int = 20

/** Received value of a gift send: 20% when Lucky, 100% otherwise. */
fun luckyReceivedCoins(totalCoins: Long, isLucky: Boolean): Long {
    if (totalCoins <= 0L) return 0L
    return if (isLucky) totalCoins * LUCKY_RECEIVER_SHARE_PERCENT / 100L else totalCoins
}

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

/**
 * Top-banner animation (Mr. Wrong, 2026-12-08 ~13:37 IST, CORRECTED:
 * "2sec rukegi 3 nhi"): RIGHT se aao → 2 sec ruko → LEFT me jao.
 * [LUCKY_TOP_BANNER_HOLD_MS] is the hold time (2 seconds, NOT 3 —
 * the first 3s value was wrong); [LUCKY_TOP_BANNER_SLIDE_MS] is the
 * slide-in/out duration each way. Applies to EVERY top banner
 * (Lucky, rocket, game — same animation for all). The banner NEVER
 * stays on screen permanently: a new win replaces the old banner
 * (single slot in the shared flow — banners never stack).
 * ONE place: RoomScreen's banner slot + auto-dismiss effect read
 * these constants.
 */
const val LUCKY_TOP_BANNER_HOLD_MS: Long = 2_000L
const val LUCKY_TOP_BANNER_SLIDE_MS: Int = 400

/**
 * Top-banner trigger value (Mr. Wrong, 2026-12-08, CORRECTED 13:25
 * IST: "Haa" — combo total value rule): the top Lucky banner runs
 * only when the COMBO run's TOTAL value (gift price × accumulated
 * combo count — the strip's ×N) is 400,000 coins or more — NOT the
 * single gift's unit price, and NOT one send's recipient total. A
 * cheap gift in a big combo can trigger it (e.g. price 4,000 ×
 * combo 100 = 400,000 → banner). Separate constant from
 * BIG_GIFT_COIN_THRESHOLD (200k = big gift display, unit price).
 * Tinni's threshold is 20,000 (different coin scale) — noted only,
 * Tinni is queued.
 */
const val LUCKY_BANNER_MIN_TOTAL_VALUE: Long = 400_000L

/**
 * Combo-count trigger (Mr. Wrong, 2026-12-08 ~13:27 IST: "77 combo
 * per Patti chalegi gift chota ya bada"): a 77-combo ALWAYS runs the
 * banner — gift small or big, no price check at 77. This is separate
 * from the total-value threshold above: EITHER trigger runs it.
 */
const val LUCKY_BANNER_COMBO_TRIGGER: Int = 77

/**
 * True when this win earns the top Lucky banner: a big multiplier
 * (>= 100x, from the fixed set) AND (this COMBO run's total value
 * ([totalSendValue] = gift price × accumulated combo count — the
 * strip's ×N, which grows across consecutive sends, NOT one send's
 * recipient count) at least [LUCKY_BANNER_MIN_TOTAL_VALUE], OR the
 * combo count is exactly [LUCKY_BANNER_COMBO_TRIGGER] — at 77 combo
 * the banner always runs, gift small or big, with NO price check).
 * The multiplier gate stays: 77 combo with a small multiplier is
 * not a big win.
 */
fun shouldShowLuckyBanner(multiplier: Double, totalSendValue: Long, count: Int): Boolean =
    multiplier >= LUCKY_BIG_WIN_MULTIPLIER &&
        (totalSendValue >= LUCKY_BANNER_MIN_TOTAL_VALUE || count == LUCKY_BANNER_COMBO_TRIGGER)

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

/**
 * "Large lucky packages!" banner rule (video UPDATE §5, crop 09) —
 * the orange banner shows ONLY while a Lucky event/package is live
 * in this room session, defined LOCALLY (no backend):
 *
 * - the real-time prize pool is above zero ([prizePoolCoins] > 0 —
 *   the pool only grows, 10% of every Lucky spend, so a positive
 *   pool means Lucky gifts have been sent), AND
 * - a Lucky win has happened in this room session
 *   ([hasLuckyWinThisSession] — a win was rolled by [computeLuckyWin]
 *   in [RoomViewModel.applyGiftSend]; the pool alone is not enough,
 *   because a pool could be positive from an earlier send whose win
 *   was already claimed).
 *
 * Pure Kotlin, so the rule is unit-testable on the plain JVM. The
 * ViewModel keeps it as a `luckyPackagesActive: StateFlow<Boolean>`
 * (field + update in `applyGiftSend`, see the Part B wiring snippet)
 * and RoomScreen passes it to [LuckyPackagesBanner].
 */
fun isLuckyPackagesActive(
    prizePoolCoins: Long,
    hasLuckyWinThisSession: Boolean,
): Boolean = prizePoolCoins > 0L && hasLuckyWinThisSession

// ---- Gold coin rain + win orb popup (Part A, video UPDATE §3–§4) ----

/** How long the gold coin rain runs (also the ViewModel auto-clear). */
const val LUCKY_COIN_RAIN_MS: Long = 2_800L

/** How long the centre win orb stays up (UI auto-dismiss + ViewModel timeout). */
const val LUCKY_WIN_ORB_VISIBLE_MS: Long = 3_000L

/**
 * True when this multiplier earns the gold coin rain (video UPDATE
 * §3, crop 11): golden coins falling all over the screen + light
 * rays from the centre + confetti — big wins only, same threshold
 * as the top banner ([LUCKY_BIG_WIN_MULTIPLIER] = 100x).
 */
fun shouldShowCoinRain(multiplier: Double): Boolean =
    multiplier >= LUCKY_BIG_WIN_MULTIPLIER

/** True when the centre win orb shows for this win: any win above zero. */
fun shouldShowWinOrb(win: LuckyWin?): Boolean = win != null && win.winCoins > 0L

/** The orb's multiplier as plain text: "30" (whole) or "0.5" (small). */
fun formatWinOrbMultiplierText(multiplier: Double): String =
    if (multiplier >= 1.0) multiplier.toInt().toString()
    else "%.1f".format(multiplier)

/**
 * The win orb's full text (video UPDATE §4): "Win 90000, 30 Times" /
 * "Win 30000, 10 Times" / "Win 60000, 20 Times". The popup renders
 * it on two lines ("Win X" big, "N Times" below) — same words.
 */
fun formatWinOrbText(win: LuckyWin): String =
    "Win ${win.winCoins}, ${formatWinOrbMultiplierText(win.multiplier)} Times"

/**
 * Rolls an unclaimed earlier win into the new send's strip win
 * (video UPDATE §1: the blue strip's ×N keeps growing across sends,
 * ×114 → ×268, it never resets while a win is still unclaimed — and
 * the coins already did the same). [pending] is the still-unclaimed
 * win on the strip, or null; the result carries the accumulated
 * count AND the accumulated coins, with this send's own multiplier
 * (the latest roll) and a fresh [id].
 */
fun accumulateLuckyWin(
    pending: LuckyWin?,
    id: Long,
    senderName: String,
    gift: GiftItem,
    count: Int,
    multiplier: Double,
    winCoins: Long,
): LuckyWin = LuckyWin(
    id = id,
    senderName = senderName,
    gift = gift,
    count = (pending?.count ?: 0) + count,
    multiplier = multiplier,
    winCoins = (pending?.winCoins ?: 0L) + winCoins,
)

/** Adds one win to the room-session Lucky total (never below zero). */
fun accumulateTotalWon(previousTotal: Long, winCoins: Long): Long =
    (previousTotal + winCoins).coerceAtLeast(0L)

/**
 * The session-total chat line (video UPDATE §7): "Total won 1500000
 * by sending 1x250000 coins" / "Total won 15000000 by sending
 * 12x250000 coins". [count] is THIS send's count and [giftPrice]
 * the gift's coin price; [totalWon] is the session total so far.
 */
fun totalWonChatLine(totalWon: Long, count: Int, giftPrice: Long): String =
    "Total won $totalWon by sending ${count}x$giftPrice coins"
