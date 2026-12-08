package com.vybed.app.ui.profile

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-logic tests for the public profile (Flutter `profile_screen.dart`). */
class PublicProfileTest {

    @Test
    fun followButtonLabel() {
        assertEquals("Follow", followButtonLabel(false))
        assertEquals("Following", followButtonLabel(true))
    }

    @Test
    fun publicIdDisplay_hiddenOnlyForOthers() {
        assertEquals("91000001", publicIdDisplay("91000001", false, false))
        assertEquals("Hidden", publicIdDisplay("91000001", true, false))
        assertEquals("91000001", publicIdDisplay("91000001", true, true))
        assertEquals("", publicIdDisplay(null, false, false))
        assertEquals("", publicIdDisplay("  ", false, false))
    }

    @Test
    fun reportReasons_matchFlutter() {
        assertEquals(6, PROFILE_REPORT_REASONS.size)
        assertEquals("Harassment or abuse", PROFILE_REPORT_REASONS.first())
        assertEquals("Other", PROFILE_REPORT_REASONS.last())
    }
}
