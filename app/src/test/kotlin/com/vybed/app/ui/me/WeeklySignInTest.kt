package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Phase 7 weekly sign-in cycle (no Android needed). */
class WeeklySignInTest {

    @Test
    fun rewards_exact_worker_values() {
        assertEquals(
            listOf(1_000_000L, 700_000L, 1_000_000L, 1_200_000L, 1_000_000L, 1_400_000L, 2_000_000L),
            WEEKLY_SIGN_IN_REWARDS,
        )
    }

    @Test
    fun epochDay_midnightUtc() {
        assertEquals(0L, weeklyEpochDay(0L))
        assertEquals(1L, weeklyEpochDay(86_400_000L))
        assertEquals(20_000L, weeklyEpochDay(20_000L * 86_400_000L + 3_600_000L))
    }

    @Test
    fun currentDay_freshUser_isDay1() {
        assertEquals(1, weeklyCurrentDay(0, -1L, 20_000L))
    }

    @Test
    fun currentDay_claimedToday_staysOnDay() {
        assertEquals(3, weeklyCurrentDay(3, 20_000L, 20_000L))
        assertTrue(weeklyClaimedToday(20_000L, 20_000L))
    }

    @Test
    fun currentDay_claimedYesterday_advances() {
        assertEquals(4, weeklyCurrentDay(3, 19_999L, 20_000L))
        assertFalse(weeklyClaimedToday(19_999L, 20_000L))
    }

    @Test
    fun currentDay_afterDay7_restartsAt1() {
        assertEquals(1, weeklyCurrentDay(7, 19_999L, 20_000L))
    }

    @Test
    fun currentDay_gap_restartsAt1() {
        assertEquals(1, weeklyCurrentDay(5, 19_990L, 20_000L))
    }

    @Test
    fun welcomePack_constants() {
        assertEquals(500_000L, WELCOME_PACK_COINS)
        assertEquals(15, WELCOME_PACK_VIP_DAYS)
    }
}
