package com.vybed.app.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-logic tests for the HomeShell launch sequence. */
class HomeLaunchTest {

    private val base = HomeLaunchState(
        weeklyReady = true,
        weeklyClaimedToday = false,
        vipLevel = 5,
        vipDailyClaimedToday = false,
        welcomePackClaimed = false,
        invitePromptShown = false,
        inviteWindowOpen = true,
        inviteBound = false,
    )

    @Test
    fun order_isWeeklyThenVipDailyThenWelcomeThenInvite() {
        var state = base
        assertEquals(HomeLaunchStep.WEEKLY_SIGN_IN, nextHomeLaunchStep(state))
        state = state.withStepShown(HomeLaunchStep.WEEKLY_SIGN_IN)
        assertEquals(HomeLaunchStep.VIP_DAILY_REWARD, nextHomeLaunchStep(state))
        state = state.withStepShown(HomeLaunchStep.VIP_DAILY_REWARD)
        assertEquals(HomeLaunchStep.WELCOME_PACK, nextHomeLaunchStep(state))
        state = state.withStepShown(HomeLaunchStep.WELCOME_PACK)
        assertEquals(HomeLaunchStep.INVITE_CODE_PROMPT, nextHomeLaunchStep(state))
        state = state.withStepShown(HomeLaunchStep.INVITE_CODE_PROMPT)
        assertEquals(HomeLaunchStep.DONE, nextHomeLaunchStep(state))
    }

    @Test
    fun claimedOrIneligible_stepsAreSkipped() {
        val state = base.copy(
            weeklyClaimedToday = true,
            vipLevel = 3,
            welcomePackClaimed = true,
            inviteBound = true,
        )
        assertEquals(HomeLaunchStep.DONE, nextHomeLaunchStep(state))
    }

    @Test
    fun weeklyNotReady_vipDailyFirst() {
        val state = base.copy(weeklyReady = false)
        assertEquals(HomeLaunchStep.VIP_DAILY_REWARD, nextHomeLaunchStep(state))
    }

    @Test
    fun inviteWindowClosed_promptNeverShows() {
        val state = base.copy(
            weeklyClaimedToday = true,
            vipDailyClaimedToday = true,
            welcomePackClaimed = true,
            inviteWindowOpen = false,
        )
        assertEquals(HomeLaunchStep.DONE, nextHomeLaunchStep(state))
    }

    @Test
    fun cpPollInterval_is30Seconds() {
        assertEquals(30L, CP_INVITE_POLL_SECONDS)
    }
}
