package com.vybed.app.ui.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for Weekly tier claims + the launch-popup rule.
 * No Android needed — the store itself is exercised on device/CI
 * only through the screen; the rules below are what it must obey.
 */
class FamilyWeeklyClaimTest {

    // ---- Claim availability: reached tier only ----

    @Test
    fun canClaim_reachedUnclaimed() {
        assertTrue(canClaimTier(1, 1, emptySet()))
        assertTrue(canClaimTier(2, 3, setOf(1)))
        assertTrue(canClaimTier(3, 3, setOf(1, 2)))
    }

    @Test
    fun canClaim_unreached_never() {
        assertFalse(canClaimTier(1, 0, emptySet()))
        assertFalse(canClaimTier(2, 1, emptySet()))
        assertFalse(canClaimTier(3, 2, setOf(1, 2)))
        assertFalse(canClaimTier(0, 3, emptySet()))
        assertFalse(canClaimTier(4, 3, emptySet()))
    }

    @Test
    fun canClaim_alreadyClaimed_never() {
        assertFalse(canClaimTier(1, 3, setOf(1)))
        assertFalse(canClaimTier(2, 3, setOf(1, 2)))
    }

    // ---- Claiming is one-shot ----

    @Test
    fun claimTier_claimsOnce_thenNoOp() {
        val once = claimTier(emptySet(), 1, 1)
        assertEquals(setOf(1), once)
        // Second claim of the same tier changes nothing.
        assertEquals(setOf(1), claimTier(once, 1, 1))
        assertFalse(canClaimTier(1, 1, once))
    }

    @Test
    fun claimTier_unreached_noOp() {
        assertEquals(emptySet<Int>(), claimTier(emptySet(), 2, 1))
        assertEquals(setOf(1), claimTier(setOf(1), 3, 1))
    }

    @Test
    fun claimTier_eachTierSeparately() {
        val claimed = claimTier(claimTier(emptySet(), 1, 3), 2, 3)
        assertEquals(setOf(1, 2), claimed)
        assertTrue(canClaimTier(3, 3, claimed))
    }

    // ---- Week key: claims reset every week ----

    @Test
    fun weekKey_sameWeek_sameKey_nextWeek_differentKey() {
        val now = System.currentTimeMillis()
        val (startThisWeek, _) = familyWeekWindowMillis(now)
        val (startNextWeek, _) = familyWeekWindowMillis(now + 7L * 24 * 60 * 60 * 1000)
        assertEquals(weeklyClaimWeekKey(startThisWeek), weeklyClaimWeekKey(startThisWeek + 1000L))
        assertFalse(weeklyClaimWeekKey(startThisWeek) == weeklyClaimWeekKey(startNextWeek))
    }

    // ---- Launch popup: once per launch, dismissible, tap always works ----

    @Test
    fun launchPopup_firstTime_shows() {
        assertTrue(shouldShowWeeklyOnLaunch(shownThisLaunch = false, dismissed = false))
    }

    @Test
    fun launchPopup_afterShownThisLaunch_hides() {
        assertFalse(shouldShowWeeklyOnLaunch(shownThisLaunch = true, dismissed = false))
    }

    @Test
    fun launchPopup_afterDismiss_hidesSameLaunch() {
        assertFalse(shouldShowWeeklyOnLaunch(shownThisLaunch = false, dismissed = true))
        assertFalse(shouldShowWeeklyOnLaunch(shownThisLaunch = true, dismissed = true))
    }

    // ---- Page is never empty: tiers + progress always exist ----

    @Test
    fun weeklyTiers_alwaysRender() {
        assertEquals(3, FAMILY_WEEKLY_TIERS.size)
        // No gifts: no tier yet, but Tier 1 exists to progress towards.
        assertEquals(0, familyWeeklyTierFor(0L))
        assertTrue(FAMILY_WEEKLY_TIERS[0].first > 0L)
    }

    @Test
    fun weeklyTop15_empty_showsHint() {
        assertTrue(weeklyTop15HintVisible(0))
        assertFalse(weeklyTop15HintVisible(1))
        assertFalse(weeklyTop15HintVisible(15))
    }
}
