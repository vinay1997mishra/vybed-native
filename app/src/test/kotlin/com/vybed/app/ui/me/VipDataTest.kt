package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Batch 3: VIP privileges (51) + policy numbers — Flutter `vip/vip_policy.dart`. */
class VipDataTest {

    @Test
    fun privileges_all51Present() {
        assertEquals(51, VipData.privileges.size)
    }

    @Test
    fun privileges_sixMissingOnesRestored() {
        val byTitle = VipData.privileges.associateBy { it.title }
        assertEquals("Level-specific VIP identity logo.", byTitle.getValue("VIP Logo").description)
        assertEquals(1, byTitle.getValue("VIP Logo").minLevel)
        assertEquals("Premium avatar headframe that improves with VIP level.", byTitle.getValue("Headframe").description)
        assertEquals(1, byTitle.getValue("Headframe").minLevel)
        assertEquals("Priority placement in online/member lists.", byTitle.getValue("Display at the front").description)
        assertEquals(1, byTitle.getValue("Display at the front").minLevel)
        assertEquals("See profile visitors.", byTitle.getValue("View Visitors").description)
        assertEquals(1, byTitle.getValue("View Visitors").minLevel)
        assertEquals("Earn 1.1x VIP EXP on every coin purchase.", byTitle.getValue("EXP Boost 1.1x").description)
        assertEquals(1, byTitle.getValue("EXP Boost 1.1x").minLevel)
        assertEquals("VIP chat bubble with richer styles at higher levels.", byTitle.getValue("Chat Bubble").description)
        assertEquals(2, byTitle.getValue("Chat Bubble").minLevel)
    }

    @Test
    fun privilegesFor_levelGates() {
        val vip1 = VipData.privilegesFor(1).map { it.title }
        assertTrue(vip1.contains("VIP Logo"))
        assertTrue(vip1.contains("Headframe"))
        assertTrue(vip1.contains("Display at the front"))
        assertTrue(vip1.contains("View Visitors"))
        assertTrue(vip1.contains("EXP Boost 1.1x"))
        assertTrue(vip1.contains("Customized Avatar Frame"))
        assertFalse(vip1.contains("Chat Bubble")) // minLevel 2
        assertFalse(vip1.contains("Daily Rewards")) // minLevel 5
        assertTrue(VipData.privilegesFor(2).map { it.title }.contains("Chat Bubble"))
        assertTrue(VipData.privilegesFor(18).map { it.title }.contains("Gift Discount 30%"))
    }

    @Test
    fun entranceVehicle_descriptionMatchesPolicy() {
        val vehicle = VipData.privileges.first { it.title == "Entrance Vehicle" }
        assertEquals(
            "Level-specific entrance vehicle; higher VIP means more premium vehicles. VIP5-15 bottom 40%, VIP16-18 full-screen.",
            vehicle.description,
        )
    }

    @Test
    fun friendLimitAndBonus() {
        assertNull(VipData.friendLimit(1, active = true))
        assertNull(VipData.friendLimit(18, active = true))
        assertEquals(300, VipData.friendLimit(1, active = false))
        assertEquals(0, VipData.friendBonus(1))
        assertEquals(0, VipData.friendBonus(18))
    }

    @Test
    fun maxRoomSeats_is42() {
        assertEquals(42, VipData.maxRoomSeats(0))
        assertEquals(42, VipData.maxRoomSeats(18))
    }

    @Test
    fun messageRetentionDays_bands() {
        assertEquals(0, VipData.messageRetentionDays(4))
        assertEquals(30, VipData.messageRetentionDays(5))
        assertEquals(30, VipData.messageRetentionDays(7))
        assertEquals(45, VipData.messageRetentionDays(8))
        assertEquals(45, VipData.messageRetentionDays(18))
    }

    @Test
    fun showIdStyleLevel_capsAt14() {
        assertEquals(0, VipData.showIdStyleLevel(4))
        assertEquals(5, VipData.showIdStyleLevel(5))
        assertEquals(14, VipData.showIdStyleLevel(14))
        assertEquals(14, VipData.showIdStyleLevel(15))
        assertEquals(14, VipData.showIdStyleLevel(18))
    }

    @Test
    fun expMultiplier_bands() {
        assertEquals(1.0, VipData.expMultiplier(18, active = false), 0.0)
        assertEquals(1.0, VipData.expMultiplier(0, active = true), 0.0)
        assertEquals(1.1, VipData.expMultiplier(1, active = true), 0.0)
        assertEquals(1.1, VipData.expMultiplier(4, active = true), 0.0)
        assertEquals(1.2, VipData.expMultiplier(5, active = true), 0.0)
        assertEquals(1.2, VipData.expMultiplier(10, active = true), 0.0)
        assertEquals(1.4, VipData.expMultiplier(11, active = true), 0.0)
        assertEquals(1.4, VipData.expMultiplier(15, active = true), 0.0)
        assertEquals(1.5, VipData.expMultiplier(16, active = true), 0.0)
        assertEquals(1.5, VipData.expMultiplier(18, active = true), 0.0)
    }

    @Test
    fun coinsBonusRate_bands() {
        assertEquals(0.0, VipData.coinsBonusRate(18, active = false), 0.0)
        assertEquals(0.0, VipData.coinsBonusRate(4, active = true), 0.0)
        assertEquals(0.05, VipData.coinsBonusRate(5, active = true), 0.0)
        assertEquals(0.05, VipData.coinsBonusRate(10, active = true), 0.0)
        assertEquals(0.10, VipData.coinsBonusRate(11, active = true), 0.0)
        assertEquals(0.10, VipData.coinsBonusRate(15, active = true), 0.0)
        assertEquals(0.20, VipData.coinsBonusRate(16, active = true), 0.0)
        assertEquals(0.20, VipData.coinsBonusRate(18, active = true), 0.0)
    }

    @Test
    fun giftDiscountRate_bands() {
        assertEquals(0.0, VipData.giftDiscountRate(18, active = false), 0.0)
        assertEquals(0.0, VipData.giftDiscountRate(7, active = true), 0.0)
        assertEquals(0.10, VipData.giftDiscountRate(8, active = true), 0.0)
        assertEquals(0.10, VipData.giftDiscountRate(13, active = true), 0.0)
        assertEquals(0.20, VipData.giftDiscountRate(14, active = true), 0.0)
        assertEquals(0.20, VipData.giftDiscountRate(17, active = true), 0.0)
        assertEquals(0.30, VipData.giftDiscountRate(18, active = true), 0.0)
    }

    @Test
    fun nameColours_solidAndGradient() {
        assertNull(VipData.nameColourArgbForLevel(4))
        assertEquals(0xFFFFD700L, VipData.nameColourArgbForLevel(5))
        assertEquals(0xFFFF4D00L, VipData.nameColourArgbForLevel(17))
        assertNull(VipData.nameColourArgbForLevel(18)) // gradient, not solid
        assertNull(VipData.nameColourArgbForLevel(19))
        assertNull(VipData.nameGradientArgbForLevel(17))
        assertEquals(listOf(0xFFFFD700L, 0xFFFF2E4DL), VipData.nameGradientArgbForLevel(18))
    }

    @Test
    fun hasAntiMute_vip13PlusActive() {
        assertFalse(VipData.hasAntiMute(12, active = true))
        assertTrue(VipData.hasAntiMute(13, active = true))
        assertTrue(VipData.hasAntiMute(18, active = true))
        assertFalse(VipData.hasAntiMute(18, active = false))
    }

    @Test
    fun canEnterVipOnlyRoom_thresholds() {
        assertTrue(VipData.canEnterVipOnlyRoom(1, active = true, requiredLevel = 1))
        assertFalse(VipData.canEnterVipOnlyRoom(4, active = true, requiredLevel = 5))
        assertTrue(VipData.canEnterVipOnlyRoom(5, active = true, requiredLevel = 5))
        assertFalse(VipData.canEnterVipOnlyRoom(18, active = false, requiredLevel = 1))
    }
}
