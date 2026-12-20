package com.vybed.app.ui.room

import com.vybed.app.data.assetBaseUrl
import com.vybed.app.data.videoUrlForKey
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.gifts.allGifts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the FINAL 100% check (Part B) video gifts.
 * No Android framework needed: the URL builder, the play rule and the
 * catalogue's videoKey field are all plain Kotlin. The actual
 * ExoPlayer/SurfaceView playback is compile-checked by CI only
 * (Android classes cannot run on the JVM).
 */
class VideoGiftTest {

    @Test
    fun videoUrlForKey_joinsBaseAndKey() {
        assertEquals(
            "$assetBaseUrl/gifts/video/rose.mp4",
            videoUrlForKey("gifts/video/rose.mp4"),
        )
    }

    @Test
    fun videoUrlForKey_toleratesStraySlashes() {
        assertEquals(
            "$assetBaseUrl/gifts/video/rose.mp4",
            videoUrlForKey("/gifts/video/rose.mp4"),
        )
    }

    @Test
    fun videoUrlForKey_blankKeyGivesEmpty() {
        assertEquals("", videoUrlForKey(""))
        assertEquals("", videoUrlForKey("   "))
    }

    @Test
    fun shouldPlayVideo_needsNonBlankKey() {
        assertTrue(shouldPlayVideo("gifts/video/rose.mp4"))
        assertFalse(shouldPlayVideo(""))
        assertFalse(shouldPlayVideo("   "))
    }

    @Test
    fun catalogue_noStaticEntryCarriesVideoKey() {
        // Verified against the Worker source (`gift_catalog.js`):
        // BASE_GIFT_CATALOG + extras carry ZERO `video_key` — the value
        // only arrives via owner D1 overrides at runtime. The field
        // exists so server data can flow through; nothing is invented.
        // 102 shown gifts (19 CP dropped from the 121 bundled).
        assertEquals(102, allGifts().size)
        assertTrue(allGifts().all { it.videoKey.isBlank() })
    }

    @Test
    fun giftItem_videoKeyDefaultsBlankAndSurvivesCopy() {
        val gift = GiftItem(
            id = "rose",
            name = "Rose",
            emoji = "🌹",
            coinCost = 100L,
            vipLevel = 0,
            category = "normal",
            svgaKey = "gifts/svga/rose.svga",
        )
        assertEquals("", gift.videoKey)
        val withVideo = gift.copy(videoKey = "gifts/video/rose.mp4")
        assertEquals("gifts/video/rose.mp4", withVideo.videoKey)
        assertTrue(shouldPlayVideo(withVideo.videoKey))
        assertEquals("gifts/svga/rose.svga", withVideo.svgaKey)
    }
}
