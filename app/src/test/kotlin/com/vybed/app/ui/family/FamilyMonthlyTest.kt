package com.vybed.app.ui.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for family formatters + monthly ranking + top families
 * (Flutter `family_monthly_ranking_screen.dart`, `top_families_screen.dart`,
 * `family_rules.dart:186`).
 */
class FamilyMonthlyTest {

    // ---- FamilyFormat ----

    @Test
    fun formatCompactNumber_bmkOneDecimal() {
        assertEquals("999", formatCompactNumber(999))
        assertEquals("1.0K", formatCompactNumber(1_000))
        assertEquals("1.5K", formatCompactNumber(1_500))
        assertEquals("2.5M", formatCompactNumber(2_500_000))
        assertEquals("1.2B", formatCompactNumber(1_200_000_000))
    }

    @Test
    fun formatFamilyCoins_twoDecimals() {
        assertEquals("58.88M", formatFamilyCoins(58_876_590.0))
        assertEquals("710.00K", formatFamilyCoins(710_000.0))
        assertEquals("500", formatFamilyCoins(500.0))
        assertEquals("1.23K", formatFamilyCoins(1_234.5))
    }

    @Test
    fun monthRemainingMillis_decemberExample() {
        // 2026-12-08T10:00:00Z → month ends 2026-12-31T21:00:00Z (UTC+3).
        // Remaining: 23 days 11 hours.
        val nowUtc = 1_796_724_000_000L // 2026-12-08T10:00:00Z
        val expected = (23L * 86_400L + 11L * 3_600L) * 1_000L
        assertEquals(expected, monthRemainingMillis(nowUtc))
    }

    @Test
    fun formatMonthCountdown_shape() {
        assertEquals("00 Day 00:00:00", formatMonthCountdown(0L))
        assertEquals("00 Day 00:00:00", formatMonthCountdown(-5L))
        assertEquals("07 Day 03:20:49", formatMonthCountdown(
            (7L * 86_400L + 3L * 3_600L + 20L * 60L + 49L) * 1_000L,
        ))
        assertEquals("23 Day 11:00:00", formatMonthCountdown(
            (23L * 86_400L + 11L * 3_600L) * 1_000L,
        ))
    }

    // ---- FamilyMonthlyScreen value text ----

    @Test
    fun monthlyValueText_activeIsMinutesK() {
        assertEquals("22.17k", monthlyValueText(FamilyMonthlyKind.ACTIVE, 22_170L))
        assertEquals("500", monthlyValueText(FamilyMonthlyKind.ACTIVE, 500L))
        assertEquals("1.00k", monthlyValueText(FamilyMonthlyKind.ACTIVE, 1_000L))
    }

    @Test
    fun monthlyValueText_charmWealthTwoDecimals() {
        assertEquals("1.50M", monthlyValueText(FamilyMonthlyKind.CHARM, 1_500_000L))
        assertEquals("2.50K", monthlyValueText(FamilyMonthlyKind.WEALTH, 2_500L))
        assertEquals("999", monthlyValueText(FamilyMonthlyKind.CHARM, 999L))
    }

    // ---- TopFamiliesExtras filter ----

    private val rows = listOf(
        TopFamilyRow("1", "Dragon Fam", "DRG", "Boss", 42, 1_000_000L, 5),
        TopFamilyRow("2", "Star Club", "STR", "Leader", 10, 500L, 2),
    )

    @Test
    fun filterTopFamilies_nameOrTag() {
        assertEquals(rows, filterTopFamilies(rows, ""))
        assertEquals(listOf(rows[0]), filterTopFamilies(rows, "drag"))
        assertEquals(listOf(rows[0]), filterTopFamilies(rows, "drg"))
        assertEquals(listOf(rows[1]), filterTopFamilies(rows, "STAR"))
        assertEquals(emptyList<TopFamilyRow>(), filterTopFamilies(rows, "zzz"))
    }

    @Test
    fun topFamiliesHelpText() {
        assertTrue(TOP_FAMILIES_HELP_TEXT.contains("total family EXP"))
        assertTrue(TOP_FAMILIES_HELP_TEXT.contains("UTC+3"))
        assertTrue(TOP_FAMILIES_HELP_TEXT.contains("Local"))
    }
}
