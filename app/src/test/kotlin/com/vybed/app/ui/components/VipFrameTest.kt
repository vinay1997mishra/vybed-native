package com.vybed.app.ui.components

import com.vybed.app.ui.me.VipCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 Canvas-polish tests (pure logic, no Android runtime):
 *
 * - Animated frames exist for VIP5–18 only; VIP1–4 are stills.
 * - The vehicle a level rides in on: none below VIP5, deer at 5,
 *   dragon at 18 (highest unlocked vehicle).
 */
class VipFrameTest {

    @Test
    fun animatedFrames_areVip5To18Only() {
        assertEquals(false, vipFrameIsAnimated(0))
        assertEquals(false, vipFrameIsAnimated(1))
        assertEquals(false, vipFrameIsAnimated(4))
        assertEquals(true, vipFrameIsAnimated(5))
        assertEquals(true, vipFrameIsAnimated(18))
    }

    @Test
    fun vehicleEmojiForVipLevel_matchesCatalogue() {
        assertEquals("", VipCatalog.vehicleEmojiForVipLevel(0))
        assertEquals("", VipCatalog.vehicleEmojiForVipLevel(4))
        assertEquals("🦌", VipCatalog.vehicleEmojiForVipLevel(5))
        assertEquals("🦁", VipCatalog.vehicleEmojiForVipLevel(10))
        assertEquals("🐉", VipCatalog.vehicleEmojiForVipLevel(18))
    }

    @Test
    fun vehicles_areFourteenWithFullScreenOnlyAt16Plus() {
        val vehicles = VipCatalog.vehicles()
        assertEquals(14, vehicles.size)
        assertTrue(vehicles.filter { it.fullScreen }.all { it.minVipLevel >= 16 })
        assertTrue(vehicles.filter { !it.fullScreen }.all { it.minVipLevel <= 15 })
    }
}
