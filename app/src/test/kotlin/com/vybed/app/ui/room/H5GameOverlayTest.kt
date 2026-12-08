package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the H5 games overlay. */
class H5GameOverlayTest {

    @Test
    fun overlayIs75Percent() {
        assertEquals(0.75f, H5_GAME_OVERLAY_FRACTION, 0.001f)
    }

    @Test
    fun overlayKeys_areTheTwoH5PartyGames() {
        assertEquals(listOf("girls-party", "greedy-girl"), H5_GAME_OVERLAY_KEYS)
        assertEquals("Girls Party", h5GameOverlayTitle("girls-party"))
        assertEquals("Greedy Girl", h5GameOverlayTitle("greedy-girl"))
        // Placeholder URLs are untouched by this batch.
        assertTrue(com.vybed.app.ui.h5.H5Pages.urlFor("girls-party").startsWith("https://example.com/"))
    }
}
