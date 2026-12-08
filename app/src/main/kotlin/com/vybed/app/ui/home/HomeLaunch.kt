package com.vybed.app.ui.home

import android.content.Context
import android.content.SharedPreferences

/**
 * HomeShell launch behaviours (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity (`screens/home_shell.dart`, verified read-only):
 * - `_scheduleWeeklySignIn` (:171): once per launch, when the weekly
 *   state is ready and today is not claimed yet.
 * - `_scheduleVipDailyReward`: once per app open, VIP5+ who has not
 *   claimed today (`vip_daily_reward_dialog.dart` — "Shown once per
 *   app open by the home shell").
 * - `_scheduleWelcomePack`: once ever (the pack itself is once-ever).
 * - `_scheduleInviteCodePrompt` (:250): once ever, only while the
 *   48h invite window is open and no code is bound yet.
 * - CP invite poll (:84): `Timer.periodic(30s, _checkCpInvite)` +
 *   a check on resume — the invite pops the moment it arrives.
 * - `_anyDialogOpen`: only one launch dialog is ever open at a time;
 *   a dialog that finds one open waits for the next turn.
 *
 * All local-only here: no server calls, no live token. The weekly
 * screen, VIP daily claim, welcome pack claim and invite-code entry
 * all run on the existing local stores (`MeLocalStore`,
 * `WeeklySignInScreen` helpers); the CP poll checks a local pending
 * flag that only a live connection can set (connect-time hook), so
 * it stays dormant until then. Nothing here invents a reward.
 */

/** CP invite poll interval, seconds (Flutter `Timer.periodic(30s)`). */
const val CP_INVITE_POLL_SECONDS: Long = 30L

/** One launch dialog at a time, in Flutter schedule order. */
enum class HomeLaunchStep {
    WEEKLY_SIGN_IN,
    VIP_DAILY_REWARD,
    WELCOME_PACK,
    INVITE_CODE_PROMPT,
    DONE,
}

/** Everything the launch decision needs (all local state). */
data class HomeLaunchState(
    /** Weekly sign-in ready (local streak state exists) and today unclaimed. */
    val weeklyReady: Boolean = false,
    val weeklyClaimedToday: Boolean = false,
    /** Current VIP level (0 = no VIP). */
    val vipLevel: Int = 0,
    /** VIP daily reward already claimed today (local record). */
    val vipDailyClaimedToday: Boolean = false,
    /** Welcome pack already claimed (once-ever). */
    val welcomePackClaimed: Boolean = false,
    /** Invite-code prompt already shown (once-ever). */
    val invitePromptShown: Boolean = false,
    /** The 48h invite window is still open (local: false until connected). */
    val inviteWindowOpen: Boolean = false,
    /** A code is already bound (local: false until connected). */
    val inviteBound: Boolean = false,
    /** Launch steps already shown/dismissed this launch. */
    val shownSteps: Set<HomeLaunchStep> = emptySet(),
)

/**
 * The next launch dialog to show, or [HomeLaunchStep.DONE].
 * Order is Flutter's: weekly → VIP daily → welcome pack → invite
 * prompt. A step is skipped when it does not apply (already
 * claimed / not eligible / already shown this launch) — exactly
 * like the Flutter `_schedule*` guards.
 */
fun nextHomeLaunchStep(state: HomeLaunchState): HomeLaunchStep {
    if (HomeLaunchStep.WEEKLY_SIGN_IN !in state.shownSteps &&
        state.weeklyReady && !state.weeklyClaimedToday
    ) {
        return HomeLaunchStep.WEEKLY_SIGN_IN
    }
    if (HomeLaunchStep.VIP_DAILY_REWARD !in state.shownSteps &&
        state.vipLevel >= 5 && !state.vipDailyClaimedToday
    ) {
        return HomeLaunchStep.VIP_DAILY_REWARD
    }
    if (HomeLaunchStep.WELCOME_PACK !in state.shownSteps && !state.welcomePackClaimed) {
        return HomeLaunchStep.WELCOME_PACK
    }
    if (HomeLaunchStep.INVITE_CODE_PROMPT !in state.shownSteps &&
        !state.invitePromptShown && !state.inviteBound && state.inviteWindowOpen
    ) {
        return HomeLaunchStep.INVITE_CODE_PROMPT
    }
    return HomeLaunchStep.DONE
}

/** Marks [step] as shown this launch (pure — the next call moves on). */
fun HomeLaunchState.withStepShown(step: HomeLaunchStep): HomeLaunchState =
    copy(shownSteps = shownSteps + step)

/**
 * Tiny local store for the launch flags that live outside
 * [MeLocalStore]: the once-ever invite-code prompt + the pending
 * CP-invite flag the 30s poll checks. The pending flag is only ever
 * set by a live connection (connect-time hook) — locally it stays
 * false, so the poll never fires a dialog on its own.
 */
class HomeLaunchStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun invitePromptShown(): Boolean = prefs.getBoolean(KEY_INVITE_PROMPT_SHOWN, false)

    fun markInvitePromptShown() {
        prefs.edit().putBoolean(KEY_INVITE_PROMPT_SHOWN, true).apply()
    }

    /** A CP invite is waiting (set only by a live connection). */
    fun pendingCpInvite(): Boolean = prefs.getBoolean(KEY_CP_INVITE_PENDING, false)

    fun setPendingCpInvite(pending: Boolean) {
        prefs.edit().putBoolean(KEY_CP_INVITE_PENDING, pending).apply()
    }

    companion object {
        const val PREFS_NAME: String = "vybed_local"
        const val KEY_INVITE_PROMPT_SHOWN: String = "home_invite_prompt_shown"
        const val KEY_CP_INVITE_PENDING: String = "home_cp_invite_pending"
    }
}
