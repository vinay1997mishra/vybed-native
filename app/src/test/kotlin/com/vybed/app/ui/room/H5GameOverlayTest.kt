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
        // Real H5 URLs (GCloud connect, 2026-12-11) — shared bucket
        // + live GCloud API, no vybed.pages.dev left for these pages.
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/girls-party.html" +
                "?app=native&api=https%3A%2F%2Fh5-games-api-707253591834.us-central1.run.app",
            com.vybed.app.ui.h5.H5Pages.urlFor("girls-party"),
        )
        assertTrue(
            com.vybed.app.ui.h5.H5Pages.urlFor("greedy-girl")
                .startsWith("https://storage.googleapis.com/darkvibex-h5/greedy-girl.html?app=native&api="),
        )
    }
}
