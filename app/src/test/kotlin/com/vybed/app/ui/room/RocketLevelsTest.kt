package com.vybed.app.ui.room

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for rocket levels + per-rank rewards
 * (Flutter `utils/rocket_progress.dart` + `utils/rocket_top_rewards.dart`).
 * No Android framework needed.
 */
class RocketLevelsTest {

    @Test
    fun stageTargets_eighteenIncreasingFirst12MLast250M() {
        assertEquals(18, ROCKET_STAGE_TARGETS.size)
        assertEquals(12_000_000L, ROCKET_STAGE_TARGETS.first())
        assertEquals(250_000_000L, ROCKET_STAGE_TARGETS.last())
        assertEquals(ROCKET_LEVEL_COUNT, ROCKET_STAGE_TARGETS.size)
        for (i in 1 until ROCKET_STAGE_TARGETS.size) {
            assertTrue(ROCKET_STAGE_TARGETS[i] > ROCKET_STAGE_TARGETS[i - 1])
        }
    }

    @Test
    fun progress_zeroStartsAtFirstTarget() {
        val progress = calculateRocketProgress(0L)
        assertEquals(0, progress.completed)
        assertEquals(0L, progress.currentProgress)
        assertEquals(12_000_000L, progress.currentTarget)
        assertEquals(0.0, progress.percent, 0.0)
    }

    @Test
    fun progress_halfwayToFirstTarget() {
        val progress = calculateRocketProgress(6_000_000L)
        assertEquals(0, progress.completed)
        assertEquals(0.5, progress.percent, 0.0001)
    }

    @Test
    fun progress_firstTargetCompletesLevelOne() {
        val progress = calculateRocketProgress(12_000_000L)
        assertEquals(1, progress.completed)
        assertEquals(12_000_000L, progress.currentProgress)
        assertEquals(18_000_000L, progress.currentTarget)
        assertEquals(12_000_000.0 / 18_000_000.0, progress.percent, 0.0001)
    }

    @Test
    fun progress_lastTargetAndAboveAreComplete() {
        val atLast = calculateRocketProgress(250_000_000L)
        assertEquals(18, atLast.completed)
        assertEquals(1.0, atLast.percent, 0.0)
        assertEquals(18, calculateRocketProgress(999_000_000L).completed)
    }

    @Test
    fun progress_negativeCountsAsZero() {
        assertEquals(0, calculateRocketProgress(-5L).completed)
    }

    @Test
    fun levelForTotal_oneUntilFirstTargetThenSteps() {
        assertEquals(1, rocketLevelForTotal(0L))
        assertEquals(1, rocketLevelForTotal(11_999_999L))
        assertEquals(2, rocketLevelForTotal(12_000_000L))
        assertEquals(18, rocketLevelForTotal(250_000_000L))
        assertEquals(18, rocketLevelForTotal(999_000_000L))
    }

    @Test
    fun rewards_levelOneVipOneOneDayBaseCoins() {
        val rewards = rocketTopRewardsForLevel(1)!!
        assertEquals(3, rewards.size)
        assertEquals(RocketTopReward(1, 1, 1, 500_000L), rewards[0])
        assertEquals(RocketTopReward(2, 1, 1, 300_000L), rewards[1])
        assertEquals(RocketTopReward(3, 1, 1, 200_000L), rewards[2])
    }

    @Test
    fun rewards_levelSixVipFourBaseDays() {
        // Lv.6 = VIP 4 (Top 1 for 10 days, Top 2 for 7, Top 3 for 5).
        val rewards = rocketTopRewardsForLevel(6)!!
        assertEquals(RocketTopReward(1, 4, 10, 1_000_000L), rewards[0])
        assertEquals(RocketTopReward(2, 4, 7, 800_000L), rewards[1])
        assertEquals(RocketTopReward(3, 4, 5, 700_000L), rewards[2])
    }

    @Test
    fun rewards_levelEighteenCapsVip8DaysAndCoins() {
        val rewards = rocketTopRewardsForLevel(18)!!
        assertEquals(RocketTopReward(1, 8, 30, 2_200_000L), rewards[0])
        assertEquals(RocketTopReward(2, 8, 21, 1_000_000L), rewards[1])
        assertEquals(RocketTopReward(3, 8, 15, 800_000L), rewards[2])
    }

    @Test
    fun rewards_levelTenMidSteps() {
        val rewards = rocketTopRewardsForLevel(10)!!
        // VIP = 10-2 = 8; days = base + 2*(10-6) = 18/15/13; coins = base + 9L.
        assertEquals(RocketTopReward(1, 8, 18, 1_400_000L), rewards[0])
        assertEquals(RocketTopReward(2, 8, 15, 1_000_000L), rewards[1])
        assertEquals(RocketTopReward(3, 8, 13, 800_000L), rewards[2])
    }

    @Test
    fun rewards_outOfRangeIsNull() {
        assertNull(rocketTopRewardsForLevel(0))
        assertNull(rocketTopRewardsForLevel(19))
        assertNull(rocketTopRewardForRank(1, 0))
        assertNull(rocketTopRewardForRank(1, 4))
        assertNull(rocketTopRewardForRank(0, 1))
        assertEquals(RocketTopReward(1, 1, 1, 500_000L), rocketTopRewardForRank(1, 1))
    }

    @Test
    fun compactCoinCount_matchesFlutter() {
        assertEquals("0", compactCoinCount(0L))
        assertEquals("999", compactCoinCount(999L))
        assertEquals("1.0k", compactCoinCount(1_000L))
        assertEquals("1.5k", compactCoinCount(1_500L))
        assertEquals("128.0k", compactCoinCount(128_000L))
        assertEquals("1.0M", compactCoinCount(1_000_000L))
        assertEquals("12.0M", compactCoinCount(12_000_000L))
        assertEquals("1.5B", compactCoinCount(1_500_000_000L))
        assertEquals("0", compactCoinCount(-10L))
    }

    @Test
    fun formatLakh_wholeAndHalf() {
        assertEquals("5 Lakh", formatLakh(500_000L))
        assertEquals("5.5 Lakh", formatLakh(550_000L))
        assertEquals("1 Lakh", formatLakh(100_000L))
        assertEquals("22 Lakh", formatLakh(2_200_000L))
    }

    @Test
    fun millisUntilMidnight_noonIsTwelveHours() {
        val tz = TimeZone.getTimeZone("UTC")
        val calendar = Calendar.getInstance(tz)
        calendar.set(2026, Calendar.DECEMBER, 8, 12, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        assertEquals(12L * 3_600_000L, millisUntilMidnight(calendar.timeInMillis, tz))
    }

    @Test
    fun millisUntilMidnight_midnightIsFullDayOneSecondBeforeIsOneSecond() {
        val tz = TimeZone.getTimeZone("UTC")
        val calendar = Calendar.getInstance(tz)
        calendar.set(2026, Calendar.DECEMBER, 8, 0, 0, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        assertEquals(24L * 3_600_000L, millisUntilMidnight(calendar.timeInMillis, tz))
        calendar.set(2026, Calendar.DECEMBER, 8, 23, 59, 59)
        assertEquals(1_000L, millisUntilMidnight(calendar.timeInMillis, tz))
    }

    @Test
    fun formatCountdown_hoursMinutesSeconds() {
        assertEquals("00:00:00", formatCountdown(0L))
        assertEquals("01:01:01", formatCountdown(3_661_000L))
        assertEquals("12:00:00", formatCountdown(43_200_000L))
        assertEquals("00:00:00", formatCountdown(-5L))
    }
}
