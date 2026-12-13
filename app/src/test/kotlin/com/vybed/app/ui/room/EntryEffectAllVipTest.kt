package com.vybed.app.ui.room

import com.vybed.app.data.api.ApiOrigin
import com.vybed.app.ui.me.VipCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Entry effect har VIP level 1-18 par, frame/bubble/DP helpers. */
class EntryEffectAllVipTest {

    @Test
    fun entryEmoji_everyVipLevel1to18_nonBlank() {
        for (level in 1..18) {
            assertTrue("VIP$level", VipCatalog.entryEmojiForVipLevel(level).isNotBlank())
            assertTrue("VIP$level", entryEmojiFor(null, null, level).isNotBlank())
        }
        assertEquals("", VipCatalog.entryEmojiForVipLevel(0))
        assertEquals("", entryEmojiFor(null, null, 0))
    }

    @Test
    fun entryEmoji_equippedEntryWinsOverVehicleAndVip() {
        val equipped = entryEmojiFor("entry-rocket-star", "vehicle_dragon", 18)
        assertEquals("🚀", equipped)
        assertEquals("🐉", entryEmojiFor(null, "vehicle_dragon", 5))
    }

    @Test
    fun entryFullScreen_onlyVip16to18() {
        for (level in 1..15) assertFalse(VipCatalog.entryFullScreenForVipLevel(level))
        for (level in 16..18) assertTrue(VipCatalog.entryFullScreenForVipLevel(level))
    }

    @Test
    fun entryVideo_vip5to18VehicleMp4_vip1to4BannerOnly() {
        for (level in 1..4) {
            assertEquals("", VipCatalog.entryVideoKeyForVipLevel(level))
            assertTrue(VipCatalog.entryBannerKeyForVipLevel(level).endsWith(".png"))
        }
        for (level in 5..18) {
            val key = VipCatalog.entryVideoKeyForVipLevel(level)
            assertTrue("VIP$level $key", key.startsWith("vehicles/vip$level-") && key.endsWith(".mp4"))
            assertTrue(VipCatalog.entryBannerKeyForVipLevel(level).isNotBlank())
        }
        assertEquals("vip/vip17-entry.webp", VipCatalog.entryBannerKeyForVipLevel(17))
        assertEquals("", VipCatalog.entryVideoKeyForVipLevel(0))
        assertEquals("", VipCatalog.entryBannerKeyForVipLevel(0))
    }

    @Test
    fun entryVideo_serverKeyWinsOverVipVehicle() {
        assertEquals(
            "vehicles/custom.mp4",
            entryVideoKeyFor("vehicles/custom.mp4", "vehicles/other.mp4", 18),
        )
        assertEquals(
            "vehicles/other.mp4",
            entryVideoKeyFor(null, "vehicles/other.mp4", 18),
        )
        assertEquals(
            VipCatalog.entryVideoKeyForVipLevel(18),
            entryVideoKeyFor(null, null, 18),
        )
        assertEquals("", entryVideoKeyFor(null, null, 3))
    }

    @Test
    fun bubbleColor_equippedBubbleOnly() {
        assertTrue(bubbleColorFor("bubble-gold") != null)
        assertTrue(bubbleColorFor("bubble-dragon") != null)
        assertEquals(null, bubbleColorFor(null))
        assertEquals(null, bubbleColorFor("unknown"))
    }

    @Test
    fun fileUrl_dpAndFrameKeys() {
        assertEquals("", ApiOrigin.fileUrlForKey(null, "https://x.example"))
        assertEquals("", ApiOrigin.fileUrlForKey("  ", "https://x.example"))
        assertEquals(
            "https://x.example/api/files?key=frames/vip5.png",
            ApiOrigin.fileUrlForKey("frames/vip5.png", "https://x.example"),
        )
        assertEquals(
            "https://x.example/api/user-files?key=users/91000001/dp/a.gif",
            ApiOrigin.fileUrlForKey("users/91000001/dp/a.gif", "https://x.example"),
        )
        assertEquals(
            "https://cdn.example/a.gif",
            ApiOrigin.fileUrlForKey("https://cdn.example/a.gif", "https://x.example"),
        )
    }
}
