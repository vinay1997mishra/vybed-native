package com.vybed.app.ui.family

import com.vybed.app.data.state.WalletTx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Phase 7 family vault + weekly rules (no Android needed). */
class FamilyRulesTest {

    // ---- Vault: level-up rewards (Flutter family_rules.dart) ----

    @Test
    fun upgradeVaultReward_levels() {
        assertEquals(0L, familyUpgradeVaultReward(1))
        assertEquals(6_075_000L, familyUpgradeVaultReward(2))
        assertEquals(8_100_000L, familyUpgradeVaultReward(3))
        assertEquals(10_125_000L, familyUpgradeVaultReward(4))
        assertEquals(12_150_000L, familyUpgradeVaultReward(5))
        assertEquals(13_500_000L, familyUpgradeVaultReward(10))
        assertEquals(16_875_000L, familyUpgradeVaultReward(15))
        assertEquals(20_250_000L, familyUpgradeVaultReward(20))
        assertEquals(28_350_000L, familyUpgradeVaultReward(25))
        assertEquals(40_500_000L, familyUpgradeVaultReward(30))
        assertEquals(56_700_000L, familyUpgradeVaultReward(35))
        assertEquals(81_000_000L, familyUpgradeVaultReward(40))
        assertEquals(101_250_000L, familyUpgradeVaultReward(45))
        assertEquals(121_500_000L, familyUpgradeVaultReward(50))
    }

    // ---- Vault: monthly top-10 rewards ----

    @Test
    fun monthlyVaultReward_ranks() {
        assertEquals(40_500_000L, familyMonthlyVaultReward(1))
        assertEquals(24_300_000L, familyMonthlyVaultReward(2))
        assertEquals(16_200_000L, familyMonthlyVaultReward(3))
        assertEquals(8_100_000L, familyMonthlyVaultReward(4))
        assertEquals(8_100_000L, familyMonthlyVaultReward(6))
        assertEquals(4_050_000L, familyMonthlyVaultReward(7))
        assertEquals(4_050_000L, familyMonthlyVaultReward(10))
        assertEquals(0L, familyMonthlyVaultReward(11))
        assertEquals(0L, familyMonthlyVaultReward(0))
    }

    // ---- Weekly: tiers ----

    @Test
    fun weeklyTierFor_thresholds() {
        assertEquals(0, familyWeeklyTierFor(0L))
        assertEquals(0, familyWeeklyTierFor(148_499_999L))
        assertEquals(1, familyWeeklyTierFor(148_500_000L))
        assertEquals(1, familyWeeklyTierFor(200_000_000L))
        assertEquals(2, familyWeeklyTierFor(315_000_000L))
        assertEquals(3, familyWeeklyTierFor(765_000_000L))
        assertEquals(3, familyWeeklyTierFor(1_000_000_000L))
    }

    // ---- Weekly: top-15 coins ----

    @Test
    fun weeklyTopCoins_ranks() {
        assertEquals(2_400_000L, familyWeeklyTopCoins(1))
        assertEquals(1_800_000L, familyWeeklyTopCoins(2))
        assertEquals(1_065_000L, familyWeeklyTopCoins(3))
        assertEquals(390_000L, familyWeeklyTopCoins(4))
        assertEquals(135_000L, familyWeeklyTopCoins(15))
        assertEquals(0L, familyWeeklyTopCoins(16))
        assertEquals(0L, familyWeeklyTopCoins(0))
    }

    // ---- Weekly: gift total from the wallet ledger ----
    //
    // Week of Mon 2026-12-07 (UTC+3): Monday 00:00 UTC+3 is
    // 2026-12-06 21:00 UTC = 1796590800000 ms. "Now" is Wed
    // 2026-12-09 12:00 UTC+3 = 1796806800000 ms.

    private val nowMillis = 1_796_806_800_000L

    private fun tx(label: String, coinsDelta: Long, timeMillis: Long) =
        WalletTx(id = label, timeMillis = timeMillis, label = label, coinsDelta = coinsDelta, diamondsDelta = 0L)

    @Test
    fun weeklyGiftsTotal_countsOnlyThisWeeksGiftSends() {
        val monday = 1_796_626_800_000L // Mon 2026-12-07 10:00 UTC+3
        val wednesday = 1_796_806_800_000L // Wed 2026-12-09 12:00 UTC+3
        val lastSunday = 1_796_576_400_000L // Sun 2026-12-06 20:00 UTC+3 (before the week)
        val txs = listOf(
            tx("Sent Rose x1", -100L, monday),
            tx("Gift sent: Crown to Zara in Royal Darbar", -200L, wednesday),
            tx("Sent Rose x1", -500L, lastSunday),
            tx("VIP daily reward", 5_000L, monday),
            tx("Lucky Number entry (1-9)", -1_000L, monday),
            tx("Sent Rose x1 (backpack)", 0L, monday),
        )
        assertEquals(300L, weeklyGiftsTotal(txs, nowMillis))
    }

    @Test
    fun weekWindow_startsMondayMidnightUtcPlus3() {
        val (start, end) = familyWeekWindowMillis(nowMillis)
        assertEquals(1_796_590_800_000L, start) // Mon 2026-12-07 00:00 UTC+3
        assertEquals(start + 7L * 24 * 60 * 60 * 1000, end)
    }

    // ---- Batch 3: family EXP table (Flutter family_rules.dart:14,
    // Worker family_rules.js FAMILY_LEVEL_EXP) ----

    @Test
    fun familyLevelExp_table() {
        assertEquals(50, FAMILY_LEVEL_EXP.size)
        assertEquals(0L, FAMILY_LEVEL_EXP[0])
        assertEquals(1_783_000_000L, FAMILY_LEVEL_EXP[1]) // Lv1 -> 2
        assertEquals(3_240_000_000L, FAMILY_LEVEL_EXP[3]) // Lv.4 observed
        assertEquals(157_125_000_000L, FAMILY_LEVEL_EXP[16]) // Lv.17 observed
        assertEquals(2_987_656_185_000_000L, FAMILY_LEVEL_EXP[49]) // Lv.50
        for (i in 1 until FAMILY_LEVEL_EXP.size) {
            assertTrue(FAMILY_LEVEL_EXP[i] > FAMILY_LEVEL_EXP[i - 1])
        }
    }

    @Test
    fun familyLevelForExp_levels() {
        assertEquals(FamilyLevel(1, 1_783_000_000L), familyLevelForExp(0L))
        assertEquals(FamilyLevel(1, 1_783_000_000L), familyLevelForExp(-5L))
        assertEquals(FamilyLevel(1, 1_783_000_000L), familyLevelForExp(1_782_999_999L))
        assertEquals(FamilyLevel(2, 2_404_000_000L), familyLevelForExp(1_783_000_000L))
        assertEquals(FamilyLevel(17, 211_794_000_000L), familyLevelForExp(157_125_000_000L))
        assertEquals(FamilyLevel(50, null), familyLevelForExp(2_987_656_185_000_000L))
        assertEquals(FamilyLevel(50, null), familyLevelForExp(Long.MAX_VALUE))
    }

    @Test
    fun expForNextLevel_totalsToNextLevel() {
        assertEquals(1_783_000_000L, expForNextLevel(1))
        assertEquals(2_404_000_000L, expForNextLevel(2))
        assertEquals(211_794_000_000L, expForNextLevel(17))
        assertEquals(2_987_656_185_000_000L, expForNextLevel(49))
        assertEquals(0L, expForNextLevel(50)) // no next level
        assertEquals(1_783_000_000L, expForNextLevel(0)) // coerced to Lv.1
    }

    @Test
    fun addFamilyExp_levelsUpOnTotals() {
        val base = Family(id = "fam-1", name = "Fam", level = 1, exp = 0L)
        val leveled = addFamilyExp(base, 1_783_000_000L)
        assertEquals(2, leveled.level)
        assertEquals(1_783_000_000L, leveled.exp) // total kept, not spent
        assertEquals(6_075_000L, leveled.vaultBalance) // Lv.2 upgrade reward
        assertEquals("Level-up reward — Lv.2", leveled.vaultHistory[0].label)
        // 3,240,000,000 total = Lv.4: three level-ups, three vault rewards.
        val multi = addFamilyExp(base, 3_240_000_000L)
        assertEquals(4, multi.level)
        assertEquals(6_075_000L + 8_100_000L + 10_125_000L, multi.vaultBalance)
        // A non-positive amount changes nothing.
        assertEquals(base, addFamilyExp(base, 0L))
        // Already maxed: no level-up, EXP still accrues.
        val maxed = addFamilyExp(Family(id = "fam-1", name = "Fam", level = 50, exp = 3_000_000_000_000_000L), 1_000L)
        assertEquals(50, maxed.level)
    }

    // ---- Batch 3: member limit (Flutter family_rules.dart:48) ----

    @Test
    fun familyMemberLimit_levels() {
        assertEquals(60, familyMemberLimit(1))
        assertEquals(90, familyMemberLimit(5))
        assertEquals(128, familyMemberLimit(10))
        assertEquals(203, familyMemberLimit(20))
        assertEquals(278, familyMemberLimit(30))
        assertEquals(360, familyMemberLimit(41))
        assertEquals(375, familyMemberLimit(42))
        assertEquals(495, familyMemberLimit(50))
    }

    // ---- Batch 3: gift / game EXP (Flutter family_rules.dart:100-108) ----

    @Test
    fun familyGiftExp_rules() {
        assertEquals(1_000L, familyGiftExp(1_000L, false, "normal"))
        assertEquals(2_000L, familyGiftExp(1_000L, true, "normal"))
        assertEquals(100L, familyGiftExp(1_000L, false, "lucky"))
        assertEquals(200L, familyGiftExp(1_000L, true, "lucky"))
        assertEquals(100L, familyGiftExp(1_000L, false, "rebate"))
        assertEquals(200L, familyGiftExp(1_000L, true, "rebate"))
        assertEquals(0L, familyGiftExp(-50L, true, "normal"))
    }

    @Test
    fun familyGameExp_rules() {
        assertEquals(1L, familyGameExp(100L))
        assertEquals(0L, familyGameExp(99L))
        assertEquals(100L, familyGameExp(10_000L))
        assertEquals(0L, familyGameExp(-1L))
    }

    // ---- Batch 3: daily task rewards + the 6 server rows
    // (Flutter family_detail_screen.dart:991, Worker FAMILY_TASK_REWARDS) ----

    @Test
    fun familyTaskRewards_values() {
        assertEquals(FamilyTaskReward(exp = 405_000L, coins = 8_100L), FAMILY_TASK_REWARDS["signIn"])
        assertEquals(FamilyTaskReward(exp = 1_215_000L, coins = 8_100L), FAMILY_TASK_REWARDS["stay20"])
        assertEquals(FamilyTaskReward(exp = 2_025_000L, coins = 8_100L), FAMILY_TASK_REWARDS["mic10"])
    }

    @Test
    fun defaultFamilyTasks_sixServerRows() {
        val tasks = defaultFamilyTasks()
        assertEquals(listOf("signIn", "stay20", "mic10", "sendGift", "receiveGift", "playGames"), tasks.map { it.id })
        val signIn = tasks[0]
        assertEquals("Sign in", signIn.title)
        assertEquals(1, signIn.target)
        assertEquals(8_100L, signIn.rewardCoins)
        assertEquals(405_000L, signIn.expReward)
        assertEquals(20, tasks[1].target)
        assertEquals(1_215_000L, tasks[1].expReward)
        assertEquals(10, tasks[2].target)
        assertEquals(2_025_000L, tasks[2].expReward)
        // The last three are informational: no coin reward, EXP comes per coin.
        for (task in tasks.subList(3, 6)) {
            assertEquals(0L, task.rewardCoins)
            assertEquals(0L, task.expReward)
            assertFalse(task.done)
        }
    }

    // ---- Batch 3: rank ladder (Flutter family_rules.dart:140-163) ----

    @Test
    fun familyRankForMonthlyExp_ranks() {
        assertEquals(FamilyRankResult("Iron III", 0L, 225_000_000L, "Iron II"), familyRankForMonthlyExp(0L))
        assertEquals(FamilyRankResult("Iron II", 0L, 225_000_000L, "Iron I"), familyRankForMonthlyExp(225_000_000L))
        // Silver III -> Silver II is the observed 11,070,000,000 band.
        assertEquals(
            FamilyRankResult("Silver III", 180_000_000L, 11_070_000_000L, "Silver II"),
            familyRankForMonthlyExp(7_380_000_000L),
        )
        assertEquals(
            FamilyRankResult("Diamond I", 0L, 0L, null),
            familyRankForMonthlyExp(1_155_000_000_000L),
        )
        assertEquals(FamilyRankResult("Iron III", 0L, 225_000_000L, "Iron II"), familyRankForMonthlyExp(-1L))
    }

    // ---- Batch 3: formatters (Flutter family_rules.dart:186,
    // top_families_screen.dart formatCountdown / compact) ----

    @Test
    fun formatFamilyCoins_values() {
        assertEquals("58876.59M", formatFamilyCoins(58_876_590_000L))
        assertEquals("185.85M", formatFamilyCoins(185_850_000L))
        assertEquals("9.09M", formatFamilyCoins(9_090_000L))
        assertEquals("710.00K", formatFamilyCoins(710_000L))
        assertEquals("1.60M", formatFamilyCoins(1_600_000L))
        assertEquals("1.00M", formatFamilyCoins(1_000_000L))
        assertEquals("999", formatFamilyCoins(999L))
        assertEquals("0", formatFamilyCoins(0L))
    }

    @Test
    fun formatCountdown_values() {
        assertEquals("00 Day 00:00:00", formatCountdown(0L))
        assertEquals("00 Day 00:00:00", formatCountdown(-1L))
        // 7 days + 3h 20m 49s.
        assertEquals("07 Day 03:20:49", formatCountdown(7L * 86_400_000L + 3L * 3_600_000L + 20L * 60_000L + 49L * 1_000L))
        assertEquals("01 Day 01:01:01", formatCountdown(90_061_000L))
    }

    @Test
    fun compact_values() {
        assertEquals("999", compact(999L))
        assertEquals("1.0K", compact(1_000L))
        assertEquals("1.5K", compact(1_500L))
        assertEquals("1.0M", compact(1_000_000L))
        assertEquals("2.5M", compact(2_500_000L))
        assertEquals("1.0B", compact(1_000_000_000L))
        assertEquals("2.3B", compact(2_300_000_000L))
    }

    // ---- Batch 3: lucky wheel (Worker family_rules.js
    // FAMILY_LUCKY_WHEEL_SEGMENTS / familyWheelLevelFactor /
    // familyLuckyWheelDrawsForRank) ----

    @Test
    fun familyWheelLevelFactor_bands() {
        assertEquals(3.0, familyWheelLevelFactor(1), 0.0)
        assertEquals(3.0, familyWheelLevelFactor(9), 0.0)
        assertEquals(4.5, familyWheelLevelFactor(10), 0.0)
        assertEquals(4.5, familyWheelLevelFactor(19), 0.0)
        assertEquals(6.0, familyWheelLevelFactor(20), 0.0)
        assertEquals(6.0, familyWheelLevelFactor(29), 0.0)
        assertEquals(7.5, familyWheelLevelFactor(30), 0.0)
        assertEquals(7.5, familyWheelLevelFactor(39), 0.0)
        assertEquals(9.0, familyWheelLevelFactor(40), 0.0)
        assertEquals(9.0, familyWheelLevelFactor(49), 0.0)
        assertEquals(12.0, familyWheelLevelFactor(50), 0.0)
    }

    @Test
    fun familyLuckyWheelSegments_levels() {
        val lv1 = familyLuckyWheelSegmentsForLevel(1)
        assertEquals(8, lv1.size)
        assertEquals(104_490L, lv1[0].coins) // 34,830 x3
        assertEquals(653_064L, lv1[7].coins) // 217,688 x3
        assertEquals(653_064L, familyLuckyWheelTopPrize(1))
        val lv10 = familyLuckyWheelSegmentsForLevel(10)
        assertEquals(326_534L, lv10[3].coins) // 72,563 x4.5, half-up
        val lv50 = familyLuckyWheelSegmentsForLevel(50)
        assertEquals(417_960L, lv50[0].coins) // 34,830 x12
        assertEquals(2_612_256L, lv50[7].coins) // 217,688 x12
        // Weights are the base weights, untouched by the level factor.
        assertEquals(listOf(30.0, 25.0, 18.0, 12.0, 7.0, 4.0, 2.5, 1.5), lv1.map { it.weight })
    }

    @Test
    fun familyLuckyWheelRoll_weighted() {
        // Weights total 100: [0, 30) first, [30, 55) second, [98.5, 100) last.
        assertEquals(104_490L, familyLuckyWheelRoll(1) { 0.0 }.coins)
        assertEquals(104_490L, familyLuckyWheelRoll(1) { 0.299 }.coins)
        assertEquals(130_614L, familyLuckyWheelRoll(1) { 0.30 }.coins) // 43,538 x3
        assertEquals(653_064L, familyLuckyWheelRoll(1) { 0.999 }.coins)
    }

    @Test
    fun familyWheelDrawsForRank_ranks() {
        assertEquals(5, familyWheelDrawsForRank("Iron III"))
        assertEquals(6, familyWheelDrawsForRank("Iron II"))
        assertEquals(13, familyWheelDrawsForRank("Silver I"))
        assertEquals(21, familyWheelDrawsForRank("Diamond II"))
        assertEquals(22, familyWheelDrawsForRank("Diamond I"))
        assertEquals(5, familyWheelDrawsForRank("No Such Rank"))
        assertEquals(5, familyWheelDrawsForRank(""))
    }
}
