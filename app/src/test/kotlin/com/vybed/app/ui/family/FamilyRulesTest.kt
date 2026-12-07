package com.vybed.app.ui.family

import com.vybed.app.data.state.WalletTx
import org.junit.Assert.assertEquals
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
}
