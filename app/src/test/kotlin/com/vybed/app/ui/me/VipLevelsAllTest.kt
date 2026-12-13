package com.vybed.app.ui.me

import com.vybed.app.ui.components.vipFrameIsAnimated
import com.vybed.app.ui.store.StoreCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every VIP level 1-18, checked level by level:
 * EXP $1 = 150, thresholds 450 (VIP1) to 1,500,000 (VIP18),
 * items come automatically with the level (frame/tag/entry/profile
 * card per level), store labels carry no VIP word, name colour
 * VIP5-17 solid + VIP18 gradient, animated frame/profile card
 * VIP5-18 and still VIP1-4.
 */
class VipLevelsAllTest {

    private val thresholds = listOf(
        450L, 1_200L, 3_000L, 7_500L, 22_500L, 60_000L, 135_000L,
        225_000L, 315_000L, 420_000L, 510_000L, 615_000L, 705_000L,
        810_000L, 975_000L, 1_140_000L, 1_320_000L, 1_500_000L,
    )

    @Test
    fun expPerDollar_is150() {
        assertEquals(150L, VipCatalog.EXP_PER_DOLLAR)
        assertEquals(150L, VipCatalog.expForDollars(1L))
        assertEquals(1_500L, VipCatalog.expForDollars(10L))
        assertEquals(0L, VipCatalog.expForDollars(0L))
    }

    @Test
    fun thresholds_everyLevel_450to1500000() {
        assertEquals(18, thresholds.size)
        for (level in 1..18) {
            assertEquals(
                "level $level threshold",
                thresholds[level - 1],
                VipCatalog.totalExpForLevel(level),
            )
        }
        // Strictly increasing, first 450, last 1,500,000.
        assertEquals(450L, thresholds.first())
        assertEquals(1_500_000L, thresholds.last())
        assertTrue(thresholds.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun levelForExp_everyLevelBoundary() {
        assertEquals(0, VipCatalog.levelForExp(0L))
        assertEquals(0, VipCatalog.levelForExp(449L))
        for (level in 1..18) {
            val at = thresholds[level - 1]
            assertEquals("exp $at", level, VipCatalog.levelForExp(at))
            if (level > 1) {
                assertEquals("exp ${at - 1}", level - 1, VipCatalog.levelForExp(at - 1))
            }
        }
        assertEquals(18, VipCatalog.levelForExp(9_999_999L))
    }

    @Test
    fun itemsComeWithLevel_everyLevel() {
        val frames = VipCatalog.frames()
        val tags = VipCatalog.tags()
        val entries = VipCatalog.entryEffects()
        val cards = VipCatalog.profileCards()
        for (level in 1..18) {
            assertEquals(level, frames[level - 1].level)
            assertEquals(level, tags[level - 1].level)
            assertEquals(level, entries[level - 1].level)
            assertEquals(level, cards[level - 1].level)
            assertTrue(VipData.levelName(level).isNotBlank())
            assertTrue(VipCatalog.animalForLevel(level).isNotBlank())
            assertTrue(VipData.privilegesFor(level).isNotEmpty())
        }
    }

    @Test
    fun animatedFrameAndProfileCard_vip5to18_stillVip1to4() {
        for (level in 1..18) {
            val animated = level >= 5
            assertEquals("frame $level", animated, vipFrameIsAnimated(level))
            assertEquals("card $level", animated, VipCatalog.profileCards()[level - 1].animated)
            assertEquals("frame item $level", animated, VipCatalog.frames()[level - 1].animated)
        }
        assertEquals(14, VipCatalog.profileCards().count { it.animated })
    }

    @Test
    fun nameColour_vip5to17Solid_vip18Gradient_noneBelow5() {
        for (level in 1..4) {
            assertNull("colour $level", VipData.nameColourArgbForLevel(level))
            assertNull("gradient $level", VipData.nameGradientArgbForLevel(level))
        }
        for (level in 5..17) {
            assertNotNull("colour $level", VipData.nameColourArgbForLevel(level))
            assertNull("gradient $level", VipData.nameGradientArgbForLevel(level))
        }
        assertNull(VipData.nameColourArgbForLevel(18))
        val gradient = VipData.nameGradientArgbForLevel(18)
        assertNotNull(gradient)
        assertEquals(2, gradient!!.size)
    }

    @Test
    fun vehicles_autoWithLevel_vip5to18() {
        val vehicles = VipCatalog.vehicles()
        assertEquals(14, vehicles.size)
        assertEquals((5..18).toList(), vehicles.map { it.minVipLevel })
        assertEquals("", VipCatalog.vehicleEmojiForVipLevel(4))
        for (level in 5..18) {
            assertTrue(VipCatalog.vehicleEmojiForVipLevel(level).isNotBlank())
        }
        assertTrue(vehicles.filter { it.minVipLevel >= 16 }.all { it.fullScreen })
        assertTrue(vehicles.filter { it.minVipLevel <= 15 }.none { it.fullScreen })
    }

    @Test
    fun storeLabels_haveNoVipWord() {
        for ((label, _) in StoreCatalog.categories) {
            assertFalse("category $label", label.contains("VIP", ignoreCase = true))
        }
        for (item in StoreCatalog.allItems()) {
            assertFalse("item ${item.name}", item.name.contains("VIP", ignoreCase = true))
        }
    }

    @Test
    fun validity_30days_vip16to18_60days() {
        for (level in 1..15) assertEquals(30, VipCatalog.validityDaysForLevel(level))
        for (level in 16..18) assertEquals(60, VipCatalog.validityDaysForLevel(level))
    }
}
