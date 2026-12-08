package com.vybed.app.ui.family

import android.content.Context
import com.vybed.app.data.state.AppState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Weekly tier claims + launch-popup rule — Phase 7 (LOCAL ONLY).
 *
 * A reached weekly tier can be CLAIMED (local-only for now: the claim
 * is recorded in SharedPreferences; when the backend connects, the
 * server claim replaces this — same tier can never be claimed twice).
 * Claims reset every family week (Monday 00:00, UTC+3), keyed by the
 * week-start date, so last week's claims never leak into this week.
 *
 * Launch popup (Mr. Wrong, 2026-12-08 — "App khule hi aaye lekin
 * isme kuch dikhe to"): Weekly Rewards shows ONCE per app launch,
 * dismissible; after dismiss it only opens again on tap (Family
 * tab -> Weekly). [shouldShowWeeklyOnLaunch] is the pure rule; the
 * per-launch state lives in the caller (HomeShell — see the wiring
 * snippet in [WeeklyRewardsPopup]).
 */

// ---------------------------------------------------------------------------
// Pure claim logic (unit-testable, no Android classes)
// ---------------------------------------------------------------------------

/** Week key for [weekStartMillis] — the UTC+3 week-start date. Claims are stored per key. */
fun weeklyClaimWeekKey(weekStartMillis: Long): String {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("GMT+03:00")
    }
    return format.format(Date(weekStartMillis))
}

/**
 * Can tier [tierNumber] be claimed? Only a REACHED tier (1..[reachedTier])
 * that has not been claimed yet. Unreached tiers show progress, never Claim.
 */
fun canClaimTier(tierNumber: Int, reachedTier: Int, claimedTiers: Set<Int>): Boolean =
    tierNumber in 1..reachedTier && tierNumber !in claimedTiers

/** Claim [tierNumber]: returns the new claimed set (unchanged when it cannot be claimed). */
fun claimTier(claimedTiers: Set<Int>, tierNumber: Int, reachedTier: Int): Set<Int> =
    if (canClaimTier(tierNumber, reachedTier, claimedTiers)) claimedTiers + tierNumber else claimedTiers

/**
 * Launch-popup rule: show Weekly Rewards on app launch only when it
 * has NOT been shown yet this launch AND the user has NOT dismissed
 * it this launch. After either, it opens only on tap.
 */
fun shouldShowWeeklyOnLaunch(shownThisLaunch: Boolean, dismissed: Boolean): Boolean =
    !shownThisLaunch && !dismissed

/** Top-15 hint rule: with no ranked members yet, show the empty hint (never a blank list). */
fun weeklyTop15HintVisible(rankedMemberCount: Int): Boolean = rankedMemberCount == 0

// ---------------------------------------------------------------------------
// Local claim store (SharedPreferences — FamilyStore pattern)
// ---------------------------------------------------------------------------

/**
 * Persists claimed weekly tiers per week. Backend connect will
 * replace this with the server claim; the local store only ever
 * records "claimed", never coins — no money moves here.
 */
class WeeklyClaimStore(context: Context) {
    companion object {
        private const val KEY_WEEK = "weekly_claim_week_v1"
        private const val KEY_CLAIMED = "weekly_claimed_tiers_v1"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)

    /** Claimed tiers for [weekKey] — empty when the stored week is a different (older) week. */
    fun claimedTiersForWeek(weekKey: String): Set<Int> {
        if (prefs.getString(KEY_WEEK, null) != weekKey) return emptySet()
        return prefs.getString(KEY_CLAIMED, null)
            ?.split(",")
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            .orEmpty()
    }

    /** Record tier [tierNumber] as claimed for [weekKey]. False when already claimed. */
    fun claimTier(weekKey: String, tierNumber: Int): Boolean {
        val claimed = claimedTiersForWeek(weekKey)
        if (tierNumber in claimed) return false
        prefs.edit()
            .putString(KEY_WEEK, weekKey)
            .putString(KEY_CLAIMED, (claimed + tierNumber).sorted().joinToString(","))
            .apply()
        return true
    }
}
