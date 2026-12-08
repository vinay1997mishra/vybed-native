package com.vybed.app.ui.me

import com.vybed.app.data.api.MineTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for Tasks / Trends / Wealth (Flutter `mine_social_screens.dart`). */
class TaskTrendsWealthTest {

    // ---- TaskScreen (:467) ----

    private fun task(
        id: String = "t1",
        completed: Boolean = true,
        claimed: Boolean = false,
    ) = MineTask(id = id, title = "Task", rewardCoins = 100, completed = completed, claimed = claimed)

    @Test
    fun isTaskClaimable_completedUnclaimedOnly() {
        assertTrue(isTaskClaimable(task(), null))
        assertFalse(isTaskClaimable(task(completed = false), null))
        assertFalse(isTaskClaimable(task(claimed = true), null))
        assertFalse(isTaskClaimable(task(), "t1"))
        assertFalse(isTaskClaimable(task(id = ""), null))
        // Flutter `TaskScreen`: `if (claiming != null) return` — while
        // ANY task is being claimed, no claim button is enabled.
        assertFalse(isTaskClaimable(task(), "other"))
    }

    // ---- TrendsScreen (:16) ----

    @Test
    fun isValidTrendText_max500() {
        assertEquals(500, TREND_MAX_CHARS)
        assertFalse(isValidTrendText(""))
        assertFalse(isValidTrendText("   "))
        assertTrue(isValidTrendText("hello"))
        assertTrue(isValidTrendText("x".repeat(500)))
        assertFalse(isValidTrendText("x".repeat(501)))
    }

    @Test
    fun formatTrendTime_emptyForNonPositive() {
        assertEquals("", formatTrendTime(0L))
        assertEquals("", formatTrendTime(-100L))
        assertTrue(formatTrendTime(1_700_000_000_000L).isNotEmpty())
    }

    // ---- WealthLevelScreen (:217) ----

    @Test
    fun compactWealth_bmkOneDecimal() {
        assertEquals("999", compactWealth(999))
        assertEquals("1.0K", compactWealth(1_000))
        assertEquals("1.5K", compactWealth(1_500))
        assertEquals("2.5M", compactWealth(2_500_000))
        assertEquals("1.2B", compactWealth(1_200_000_000))
    }

    @Test
    fun dollarsFromCents() {
        assertEquals("\$0.00", dollarsFromCents(0))
        assertEquals("\$1.99", dollarsFromCents(199))
        assertEquals("\$100.50", dollarsFromCents(10_050))
    }
}
