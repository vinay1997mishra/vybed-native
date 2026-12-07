package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Phase 7 VIP catalogue (no Android needed). */
class VipCatalogTest {

    @Test
    fun frames_18_withAnimals() {
        val frames = VipCatalog.frames()
        assertEquals(18, frames.size)
        assertEquals("cat", frames[0].animal)
        assertEquals("swan", frames[1].animal)
        assertEquals("dolphin", frames[2].animal)
        assertEquals("fox", frames[3].animal)
        assertEquals("deer", frames[4].animal)
        assertEquals("dragon", frames[17].animal)
        // Animated video only for VIP5-18.
        assertEquals(14, frames.count { it.animated })
        assertTrue(frames.take(4).none { it.animated })
        assertTrue(frames.drop(4).all { it.animated })
    }

    @Test
    fun tags_18_sameAnimalsAsFrames() {
        val tags = VipCatalog.tags()
        assertEquals(18, tags.size)
        assertEquals(
            VipCatalog.frames().map { it.animal },
            tags.map { it.animal },
        )
    }

    @Test
    fun medals_vip18_rocket18() {
        assertEquals(18, VipCatalog.vipMedals().size)
        assertEquals(18, VipCatalog.rocketMedals().size)
        assertEquals("First Light", VipCatalog.vipMedals()[0].name)
        assertEquals("VybeD Apex", VipCatalog.vipMedals()[17].name)
        assertEquals("Launch", VipCatalog.rocketMedals()[0].tier)
        assertEquals("Orbit King", VipCatalog.rocketMedals()[17].tier)
    }

    @Test
    fun vehicles_14_vip5to18_tiers1to14() {
        val vehicles = VipCatalog.vehicles()
        assertEquals(14, vehicles.size)
        assertEquals((5..18).toList(), vehicles.map { it.minVipLevel })
        assertEquals((1..14).toList(), vehicles.map { it.tier })
        assertEquals("Deer", vehicles.first().name)
        assertEquals("Dragon", vehicles.last().name)
        // Full-screen only for VIP16-18.
        assertEquals(3, vehicles.count { it.fullScreen })
        assertTrue(vehicles.take(11).none { it.fullScreen })
        // Every vehicle has a superpower description.
        assertTrue(vehicles.all { it.description.isNotBlank() })
    }

    @Test
    fun entryEffects_18_profileCards_18() {
        assertEquals(18, VipCatalog.entryEffects().size)
        assertEquals(18, VipCatalog.profileCards().size)
        assertEquals(14, VipCatalog.profileCards().count { it.animated })
        assertEquals("phoenix", VipCatalog.entryEffects()[16].animal)
    }

    @Test
    fun dailyReward_serverFormula() {
        // Below VIP5: no daily reward.
        assertEquals(0L, VipCatalog.dailyRewardCoinsForLevel(0))
        assertEquals(0L, VipCatalog.dailyRewardCoinsForLevel(4))
        // VIP5: $150 x 0.70 / 30 days x 8,000,000 = 28,000,000.
        assertEquals(28_000_000L, VipCatalog.dailyRewardCoinsForLevel(5))
        // VIP10: $2,800 -> 522,666,666 (floored).
        assertEquals(522_666_666L, VipCatalog.dailyRewardCoinsForLevel(10))
        // VIP18: $10,000 -> 1,866,666,666 (floored).
        assertEquals(1_866_666_666L, VipCatalog.dailyRewardCoinsForLevel(18))
        // Validity: 30 days VIP1-15, 60 days VIP16-18.
        assertEquals(30, VipCatalog.validityDaysForLevel(15))
        assertEquals(60, VipCatalog.validityDaysForLevel(16))
    }

    @Test
    fun uniqueIdCatalog_6_free() {
        assertEquals(6, UNIQUE_ID_CATALOG.size)
        assertTrue(UNIQUE_ID_CATALOG.all { it.priceCoins == 0L })
        val permanent = UNIQUE_ID_CATALOG.single { it.permanent }
        assertEquals("131313", permanent.publicId)
        assertEquals(listOf("1111", "2222", "7777", "8888", "9999", "131313"),
            UNIQUE_ID_CATALOG.map { it.publicId })
    }

    @Test
    fun sayHiWordCount_countsWords() {
        assertEquals(0, sayHiWordCount(""))
        assertEquals(0, sayHiWordCount("   "))
        assertEquals(1, sayHiWordCount("Hello"))
        assertEquals(3, sayHiWordCount("Hello  beautiful   world"))
        assertEquals(30, sayHiWordCount((1..30).joinToString(" ") { "word" }))
        assertEquals(31, sayHiWordCount((1..31).joinToString(" ") { "word" }))
    }
}
