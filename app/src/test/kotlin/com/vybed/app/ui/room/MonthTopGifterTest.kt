package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-logic tests for the month top-gifter rule: the chip/banner
 * show ONLY while the top gifter is in the room.
 */
class MonthTopGifterTest {

    private val top = MonthTopGifter(
        userId = "91000001",
        displayName = "Ara",
        publicId = "09100001",
        sentCoins = 128_000L,
    )

    @Test
    fun inRoom_shows() {
        assertEquals(top, monthTopGifterInRoom(top, listOf("91000001", "7", "9")))
    }

    @Test
    fun leftRoom_hides() {
        assertNull(monthTopGifterInRoom(top, listOf("7", "9")))
        assertNull(monthTopGifterInRoom(top, emptyList()))
    }

    @Test
    fun nullTop_hides() {
        assertNull(monthTopGifterInRoom(null, listOf("91000001")))
    }

    @Test
    fun blankId_hides() {
        val blank = top.copy(userId = "   ")
        assertNull(monthTopGifterInRoom(blank, listOf("   ")))
    }

    @Test
    fun chipText_namesAndCompacts() {
        assertEquals("Top gifter Ara · 128.0k", monthTopGifterChipText(top))
    }

    @Test
    fun bannerText_namesIdAndTotal() {
        assertEquals(
            "Ara (ID 09100001) · 128.0k sent",
            monthTopGifterBannerText(top),
        )
    }
}
