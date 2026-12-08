package com.vybed.app.ui.cp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-math tests for CP levels (Flutter `mine_social_screens.dart:1930,1981,2022`). */
class CpLevelMathTest {

    @Test
    fun cpTargetForLevel_150M_250M_plus100M() {
        assertEquals(150_000_000L, cpTargetForLevel(1))
        assertEquals(250_000_000L, cpTargetForLevel(2))
        assertEquals(350_000_000L, cpTargetForLevel(3))
        assertEquals(550_000_000L, cpTargetForLevel(5))
        assertEquals(1_050_000_000L, cpTargetForLevel(10))
    }

    @Test
    fun cpTargetForLevel_invalidLevelClampsToOne() {
        assertEquals(150_000_000L, cpTargetForLevel(0))
        assertEquals(150_000_000L, cpTargetForLevel(-3))
    }

    @Test
    fun cpProgress_clampedZeroToOne() {
        assertEquals(0f, cpProgress(0L, 150_000_000L))
        assertEquals(0.5f, cpProgress(75_000_000L, 150_000_000L))
        assertEquals(1f, cpProgress(150_000_000L, 150_000_000L))
        assertEquals(1f, cpProgress(999_000_000L, 150_000_000L))
        assertEquals(0f, cpProgress(10L, 0L))
    }

    @Test
    fun cpLevelUpReady_needsBothDirections() {
        val target = cpTargetForLevel(1)
        assertFalse(cpLevelUpReady(target, target - 1, target))
        assertFalse(cpLevelUpReady(target - 1, target, target))
        assertTrue(cpLevelUpReady(target, target, target))
        assertTrue(cpLevelUpReady(target + 1, target + 1, target))
    }

    @Test
    fun cpInviteCost_is20M() {
        assertEquals(20_000_000L, CP_INVITE_COST_COINS)
    }

    @Test
    fun cpRules_fiveVerbatim() {
        assertEquals(5, cpRulesSections.size)
        assertEquals("Become CP", cpRulesSections[0].title)
        assertEquals("Sending + receiving required", cpRulesSections[2].title)
        assertTrue(cpRulesSections[2].body.contains("150M sent and 150M received"))
        assertTrue(cpRulesSections[2].body.contains("every next level adds 100M"))
    }
}
