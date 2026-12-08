package com.vybed.app.ui.family

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Shared family formatters — Batch 2, part 1 (pure, unit-tested).
 *
 * Dart references (read-only):
 * - `formatFamilyCoins` (`infra/family_rules.dart:186`): 58876.59M /
 *   710.00K — 2 decimals.
 * - `_compact` (`screens/ranking_screen.dart:77`, `top_families_screen.dart:69`):
 *   B/M/K — 1 decimal.
 * - `formatCountdown` (`top_families_screen.dart:49`) + month-end UTC+3
 *   (`family_monthly_ranking_screen.dart:66`): "07 Day 03:20:49".
 *
 * The audit (§5 §9) found no B/M/K formatter anywhere in native;
 * these are the first ones. They live here so the family screens in
 * this batch share one spelling.
 */

/** B/M/K, 1 decimal — Flutter `_compact`. */
fun formatCompactNumber(value: Long): String {
    val v = value.toDouble()
    return when {
        value >= 1_000_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000_000.0)}B"
        value >= 1_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000.0)}M"
        value >= 1_000L -> "${String.format(Locale.US, "%.1f", v / 1_000.0)}K"
        else -> value.toString()
    }
}

/** Family coins — Flutter `formatFamilyCoins`: 58876.59M / 710.00K. */
fun formatFamilyCoins(value: Double): String {
    return when {
        value >= 1_000_000.0 -> "${String.format(Locale.US, "%.2f", value / 1_000_000.0)}M"
        value >= 1_000.0 -> "${String.format(Locale.US, "%.2f", value / 1_000.0)}K"
        value == value.toLong().toDouble() -> value.toLong().toString()
        else -> String.format(Locale.US, "%.2f", value)
    }
}

/**
 * Milliseconds left until the end of the month in UTC+3 — Flutter
 * `_updateCountdown` (`family_monthly_ranking_screen.dart:66`) and
 * `TopFamiliesScreen.monthRemaining` (`top_families_screen.dart:40`).
 * [nowUtcMillis] is UTC epoch millis; the result is never negative.
 */
fun monthRemainingMillis(nowUtcMillis: Long): Long {
    val nowPlus3 = nowUtcMillis + 3L * 3_600_000L
    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = nowPlus3
    }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val endPlus3 = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        set(year, month + 1, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val endUtc = endPlus3 - 3L * 3_600_000L
    return (endUtc - nowUtcMillis).coerceAtLeast(0L)
}

/** "07 Day 03:20:49" — Flutter `formatCountdown`. */
fun formatMonthCountdown(remainingMillis: Long): String {
    val totalSeconds = (remainingMillis.coerceAtLeast(0L) / 1_000L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    fun two(v: Long): String = v.toString().padStart(2, '0')
    return "${two(days)} Day ${two(hours)}:${two(minutes)}:${two(seconds)}"
}
