package com.vybed.app.ui.room

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.floor

/**
 * Rocket levels + per-rank rewards — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity:
 * - Stage targets + progress (`utils/rocket_progress.dart:26`):
 *   Lv.1 12M … Lv.18 250M cumulative room-gift totals. Each target is
 *   a milestone total, not an amount added to the previous one. The
 *   level and progress run on the DAILY total, so the rocket returns
 *   to level 1 on the new day (Flutter `rocket_room_screen.dart`:
 *   "the rocket returns to level 1 on the new day"); the lifetime
 *   total is only the display total.
 * - Per-rank rewards (`utils/rocket_top_rewards.dart:140`, confirmed
 *   by Mr. Wrong 2026-11-20): NO frames for anyone — every winner
 *   gets random coins only, and Top 1/2/3 ALSO get a Rocket medal
 *   (permanent). The VIP days + launch coins below are DISPLAY ONLY —
 *   they are never granted (the VIP + coins grant was stopped; only
 *   the medal is granted). VIP = Rocket level − 2, floored at VIP 1,
 *   capped at VIP 8. Launch coins = base + 1L per level above Lv.1
 *   for all three ranks (Top 1 reaches 22L at Lv.18). VIP days = base
 *   + 2 per level above Lv.6 (capped Top 1 = 30, Top 2 = 21,
 *   Top 3 = 15 days); below Lv.6 the days step down 2 per level,
 *   floored at 1 day. Lv.6 = VIP 4 (Top 1 for 10 days, Top 2 for 7,
 *   Top 3 for 5).
 * - Compact coins (`_compactCoins`, rocket page + score list): >= 1B
 *   → "x.xB", >= 1M → "x.xM", >= 1000 → "x.xk"/"x.xK" (one decimal,
 *   always shown, e.g. "1.0k").
 */

/** Rocket stage targets, Lv.1 → Lv.18 (Flutter `rocketStageTargets`). */
val ROCKET_STAGE_TARGETS: List<Long> = listOf(
    12_000_000L, 18_000_000L, 25_000_000L, 33_000_000L, 42_000_000L,
    52_000_000L, 63_000_000L, 75_000_000L, 88_000_000L, 102_000_000L,
    117_000_000L, 133_000_000L, 150_000_000L, 168_000_000L, 187_000_000L,
    207_000_000L, 228_000_000L, 250_000_000L,
)

/** Number of rocket levels (== stage targets). */
const val ROCKET_LEVEL_COUNT: Int = 18

/** Rocket progress against the cumulative (daily) room gift total. */
data class RocketProgress(
    val completed: Int,
    val currentProgress: Long,
    val currentTarget: Long,
    val percent: Double,
)

/** One rank's launch reward (Flutter `RocketTopReward`, display only). */
data class RocketTopReward(
    val rank: Int,
    val vipLevel: Int,
    val vipDays: Int,
    val launchCoins: Long,
)

private val ROCKET_BASE_VIP_DAYS: List<Int> = listOf(10, 7, 5)
private val ROCKET_MAX_VIP_DAYS: List<Int> = listOf(30, 21, 15)
private val ROCKET_BASE_LAUNCH_COINS_LAKH: List<Int> = listOf(5, 3, 2)
private val ROCKET_MAX_LAUNCH_COINS_LAKH: List<Int> = listOf(22, 10, 8)

/**
 * Rocket progress for [totalCoins] (Flutter `calculateRocketProgress`).
 * Negative totals count as zero; above the last target everything is
 * complete and the percent is 1.0.
 */
fun calculateRocketProgress(totalCoins: Long): RocketProgress {
    val safeTotal = totalCoins.coerceAtLeast(0L)
    var completed = 0
    for (target in ROCKET_STAGE_TARGETS) {
        if (safeTotal >= target) completed++ else break
    }
    val allComplete = completed == ROCKET_STAGE_TARGETS.size
    val currentTarget =
        if (allComplete) ROCKET_STAGE_TARGETS.last() else ROCKET_STAGE_TARGETS[completed]
    val currentProgress = if (allComplete) ROCKET_STAGE_TARGETS.last() else safeTotal
    val percent =
        if (allComplete) 1.0 else (currentProgress.toDouble() / currentTarget.toDouble())
            .coerceIn(0.0, 1.0)
    return RocketProgress(completed, currentProgress, currentTarget, percent)
}

/**
 * Current rocket level for [totalCoins] (Flutter `_currentLevel`):
 * completed stages + 1, capped at 18. Level 1 until the first target.
 */
fun rocketLevelForTotal(totalCoins: Long): Int {
    val completed = calculateRocketProgress(totalCoins).completed
    return if (completed >= ROCKET_STAGE_TARGETS.size) ROCKET_STAGE_TARGETS.size
    else completed + 1
}

private fun rocketTopRewardForRankUnchecked(level: Int, rank: Int): RocketTopReward {
    val index = rank - 1
    val vipLevel = (level - 2).coerceIn(1, 8)
    val vipDays = if (level >= 6) {
        (ROCKET_BASE_VIP_DAYS[index] + 2 * (level - 6))
            .coerceIn(1, ROCKET_MAX_VIP_DAYS[index])
    } else {
        (ROCKET_BASE_VIP_DAYS[index] - 2 * (6 - level)).coerceIn(1, 30)
    }
    val launchCoinsLakh =
        (ROCKET_BASE_LAUNCH_COINS_LAKH[index] + (level - 1))
            .coerceIn(0, ROCKET_MAX_LAUNCH_COINS_LAKH[index])
    return RocketTopReward(
        rank = rank,
        vipLevel = vipLevel,
        vipDays = vipDays,
        launchCoins = launchCoinsLakh * 100_000L,
    )
}

/**
 * Top 1/2/3 launch rewards for [level] (1-18), in rank order
 * (Flutter `rocketTopRewardsForLevel`). Null outside 1-18.
 */
fun rocketTopRewardsForLevel(level: Int): List<RocketTopReward>? {
    if (level < 1 || level > ROCKET_LEVEL_COUNT) return null
    return listOf(
        rocketTopRewardForRankUnchecked(level, 1),
        rocketTopRewardForRankUnchecked(level, 2),
        rocketTopRewardForRankUnchecked(level, 3),
    )
}

/** Launch reward for one rank (1-3) at [level] (1-18), else null. */
fun rocketTopRewardForRank(level: Int, rank: Int): RocketTopReward? {
    if (level < 1 || level > ROCKET_LEVEL_COUNT || rank < 1 || rank > 3) return null
    return rocketTopRewardForRankUnchecked(level, rank)
}

/**
 * Compact coin count (Flutter `_compactCoins`): 1.5B / 12.0M / 1.0k.
 * One decimal, always shown, matching the Flutter format exactly.
 */
fun compactCoinCount(value: Long): String {
    val safe = value.coerceAtLeast(0L)
    return when {
        safe >= 1_000_000_000L -> "${oneDecimal(safe / 1_000_000_000.0)}B"
        safe >= 1_000_000L -> "${oneDecimal(safe / 1_000_000.0)}M"
        safe >= 1_000L -> "${oneDecimal(safe / 1_000.0)}k"
        else -> safe.toString()
    }
}

private fun oneDecimal(value: Double): String = "%.1f".format(value)

/** "5 Lakh" / "5.5 Lakh" (Flutter `_formatLakh`). */
fun formatLakh(coins: Long): String {
    val lakh = coins / 100_000.0
    val text = if (lakh == floor(lakh)) lakh.toInt().toString() else "%.1f".format(lakh)
    return "$text Lakh"
}

/**
 * Millis from [nowMillis] until the next local midnight — the rocket
 * countdown (Flutter `_countdown = nextMidnight.difference(now)`).
 * [timeZone] is injectable so tests can pin it (device default on
 * the phone). Never negative.
 */
fun millisUntilMidnight(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
    val calendar = Calendar.getInstance(timeZone)
    calendar.timeInMillis = nowMillis
    calendar.add(Calendar.DAY_OF_MONTH, 1)
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return (calendar.timeInMillis - nowMillis).coerceAtLeast(0L)
}

/** "HH:MM:SS" countdown text (Flutter `_countdownText` shape). */
fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}
