package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the VIP section extras. */
class VipExtrasTest {

    @Test
    fun sixMissingPrivileges_flutterPolicy() {
        assertEquals(
            listOf(
                "VIP Logo", "Headframe", "Display at the front",
                "View Visitors", "EXP Boost 1.1x", "Chat Bubble",
            ),
            MISSING_VIP_SECTION_PRIVILEGES.map { it.title },
        )
        assertEquals(listOf(1, 1, 1, 1, 1, 2), MISSING_VIP_SECTION_PRIVILEGES.map { it.minLevel })
        assertEquals(5, missingVipSectionPrivilegesFor(1).size)
        assertEquals(6, missingVipSectionPrivilegesFor(2).size)
        assertEquals(0, missingVipSectionPrivilegesFor(0).size)
    }

    @Test
    fun identityItems_coinsBonusSteps() {
        assertEquals(8, vipIdentityItems(1, "Deer").size)
        assertTrue(vipIdentityItemsFor(1, "Deer").any { it.label == "Coins Bonus" })
        assertTrue(vipIdentityItemsFor(5, "Deer").any { it.label == "Coins Bonus +5%" })
        assertTrue(vipIdentityItemsFor(11, "Deer").any { it.label == "Coins Bonus +10%" })
        assertTrue(vipIdentityItemsFor(16, "Dragon").any { it.label == "Coins Bonus +20%" })
        assertTrue(vipIdentityItemsFor(16, "Dragon").any { it.label == "Ride: Dragon" })
        assertEquals(6, vipIdentityItemsFor(2, "Deer").size)
    }

    @Test
    fun expBar_thresholdsAndNextLevel() {
        assertEquals(listOf(450L, 1_200L, 3_000L), vipExpThresholds().take(3))
        assertEquals(1_500_000L, vipExpThresholds().last())
        assertEquals(750L, vipExpToNextLevel(1))
        assertEquals(0L, vipExpToNextLevel(18))
        assertEquals(1f, vipLevelPositionFraction(18), 0.001f)
        assertEquals(0f, vipLevelPositionFraction(0), 0.001f)
    }
}
