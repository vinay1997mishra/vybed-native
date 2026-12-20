package com.vybed.app.ui.room

import com.vybed.app.ui.gifts.GiftItem

/**
 * Lucky gift rules — SERVER TRUTH (jeevant, 2026-12-18).
 *
 * The win is NEVER rolled on this phone and never claimed with a
 * receive button: `POST /api/gifts/send` returns the server's
 * `lucky_multiplier` / `lucky_win_coins` / `event_id` and credits
 * the wallet itself; other users' wins arrive as server gift
 * events with the same fields. This file only holds the display
 * rules that read those server values (banner trigger, received
 * 20%/100%, prize-pool share, packages banner).
 *
 * Everything here is pure Kotlin — no Android, no coroutines,
 * no I/O — so the rules are unit-testable on the plain JVM.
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

/** One big Lucky win for the top banner (purple-gold strip with
 * wings + crown, winner DP + name + level, "Win X by sending
 * [gift]", big gold "×N Times" + "Pro" badge). Built only from a
 * server-confirmed win. */
data class LuckyBanner(
    val winnerName: String,
    val winnerLevel: Int,
    val giftName: String,
    val winCoins: Long,
    val multiplier: Double,
)

/** True when this gift can win — only the "lucky" category. */
fun isLuckyGift(gift: GiftItem): Boolean = gift.category == "lucky"

/**
 * THE fixed big-win multipliers (Mr. Wrong, 2026-12-08): a big Lucky
 * win is NEVER a random number — it is always one of these ten:
 * ×100, ×200, ×250, ×300, ×400, ×500, ×550, ×700, ×750, ×1000.
 * The server rolls from this set; the banner and the tests read
 * this list, never a hardcoded copy.
 */
val LUCKY_BANNER_MULTIPLIERS: List<Double> =
    listOf(100.0, 200.0, 250.0, 300.0, 400.0, 500.0, 550.0, 700.0, 750.0, 1000.0)

/**
 * Top-banner gradient colours by multiplier tier — ONE place (one
 * function): change a colour here and every banner follows. Returns
 * ARGB hex (0xAARRGGBB) so the mapping is pure Kotlin and
 * unit-testable on the plain JVM; [LuckyTopBanner] converts each
 * with `Color(hex)`.
 *
 * Tiers (2026-12-08 order): 100–250 = purple, 300–500 = gold,
 * 550–750 = red/orange, 1000 = special rainbow/gold-red.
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
 * The Lucky WIN is NOT cut: the server's `lucky_win_coins` goes in
 * FULL to the sender's wallet. ONE place: room ranking, rocket,
 * the seat-heart calculator and the gift-history ledger all read
 * this, never a hardcoded 20% copy. The server applies the same
 * rule; this is the app-side mirror for received values the app
 * displays.
 */
const val LUCKY_RECEIVER_SHARE_PERCENT: Int = 20

/** Received value of a gift send: 20% when Lucky, 100% otherwise. */
fun luckyReceivedCoins(totalCoins: Long, isLucky: Boolean): Long {
    if (totalCoins <= 0L) return 0L
    return if (isLucky) totalCoins * LUCKY_RECEIVER_SHARE_PERCENT / 100L else totalCoins
}

/**
 * Top-banner animation (Mr. Wrong, 2026-12-08 ~13:37 IST, CORRECTED:
 * "2sec rukegi 3 nhi"): RIGHT se aao → 2 sec ruko → LEFT me jao.
 * [LUCKY_TOP_BANNER_HOLD_MS] is the hold time (2 seconds, NOT 3);
 * [LUCKY_TOP_BANNER_SLIDE_MS] is the slide-in/out duration each way.
 * Applies to EVERY top banner. The banner NEVER stays on screen
 * permanently: a new win replaces the old banner (single slot in
 * the shared flow — banners never stack).
 */
const val LUCKY_TOP_BANNER_HOLD_MS: Long = 2_000L
const val LUCKY_TOP_BANNER_SLIDE_MS: Int = 400

/**
 * Top-banner trigger value (Mr. Wrong, 2026-12-08, CORRECTED 13:25
 * IST: "Haa" — combo total value rule): the top Lucky banner runs
 * only when the COMBO run's TOTAL value (gift price × accumulated
 * combo count — the counting strip's ×N) is 400,000 coins or more.
 * Separate constant from BIG_GIFT_COIN_THRESHOLD (200k = big gift
 * display, unit price).
 */
const val LUCKY_BANNER_MIN_TOTAL_VALUE: Long = 400_000L

/**
 * Combo-count trigger (Mr. Wrong, 2026-12-08 ~13:27 IST: "77 combo
 * per Patti chalegi gift chota ya bada"): a 77-combo ALWAYS runs the
 * banner — gift small or big, no price check at 77. EITHER trigger
 * runs it; the multiplier gate stays.
 */
const val LUCKY_BANNER_COMBO_TRIGGER: Int = 77

/**
 * True when this server win earns the top Lucky banner: a big
 * multiplier (>= 100x) AND (the combo run's total value at least
 * [LUCKY_BANNER_MIN_TOTAL_VALUE], OR the combo count is exactly
 * [LUCKY_BANNER_COMBO_TRIGGER]).
 */
fun shouldShowLuckyBanner(multiplier: Double, totalSendValue: Long, count: Int): Boolean =
    multiplier >= LUCKY_BIG_WIN_MULTIPLIER &&
        (totalSendValue >= LUCKY_BANNER_MIN_TOTAL_VALUE || count == LUCKY_BANNER_COMBO_TRIGGER)

/** Display form of a multiplier: "×250" (whole) or "×0.5" (small). */
fun formatLuckyMultiplier(multiplier: Double): String =
    if (multiplier >= 1.0) "\u00D7${multiplier.toInt()}"
    else "\u00D7${"%.1f".format(multiplier)}"

/**
 * "Large lucky packages!" banner rule (video UPDATE §5) — the
 * orange banner shows ONLY while a Lucky event/package is live in
 * this room session: the prize pool is above zero AND a
 * server-confirmed Lucky win has happened this session.
 */
fun isLuckyPackagesActive(
    prizePoolCoins: Long,
    hasLuckyWinThisSession: Boolean,
): Boolean = prizePoolCoins > 0L && hasLuckyWinThisSession
