package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up BGM audio work.
 * No Android framework needed: the mm:ss formatter and the STOP
 * permission rule are plain Kotlin. MediaStore queries and the Media3
 * player are compile-checked by CI only (and need a device to hear).
 */
class BgmLibraryTest {

    @Test
    fun formatDurationMs_formatsMinutesAndSeconds() {
        assertEquals("0:00", formatDurationMs(0L))
        assertEquals("0:01", formatDurationMs(1000L))
        assertEquals("0:59", formatDurationMs(59_000L))
        assertEquals("1:01", formatDurationMs(61_000L))
        assertEquals("3:24", formatDurationMs(204_000L))
        assertEquals("59:59", formatDurationMs(3_599_000L))
        assertEquals("60:00", formatDurationMs(3_600_000L))
    }

    @Test
    fun formatDurationMs_negativeIsZero() {
        assertEquals("0:00", formatDurationMs(-1L))
        assertEquals("0:00", formatDurationMs(-60_000L))
    }

    @Test
    fun canStopBgm_onlyBroadcasterOwnerOrAdmin() {
        assertFalse(canStopBgm(isOwner = false, isAdmin = false, isBroadcasting = false))
        assertTrue(canStopBgm(isOwner = true, isAdmin = false, isBroadcasting = false))
        assertTrue(canStopBgm(isOwner = false, isAdmin = true, isBroadcasting = false))
        assertTrue(canStopBgm(isOwner = false, isAdmin = false, isBroadcasting = true))
        assertTrue(canStopBgm(isOwner = true, isAdmin = true, isBroadcasting = true))
    }

    @Test
    fun bgmSong_uriDefaultsToEmpty() {
        val song = BgmSong("Title", "Singer", "3:24")
        assertEquals("", song.uri)
        assertEquals("content://media/external/audio/media/42", BgmSong("T", "S", "1:00", "content://media/external/audio/media/42").uri)
    }
}
