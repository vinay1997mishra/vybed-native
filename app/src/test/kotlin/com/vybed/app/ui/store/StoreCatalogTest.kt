package com.vybed.app.ui.store

import com.vybed.app.ui.me.VipCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Phase 7 native Store catalogue (no Android needed). */
class StoreCatalogTest {

    @Test
    fun total_70_items_exact() {
        assertEquals(70, StoreCatalog.allItems().size)
        assertEquals(25, StoreCatalog.itemsForKind(StoreCatalog.KIND_FRAME).size)
        assertEquals(14, StoreCatalog.itemsForKind(StoreCatalog.KIND_VEHICLE).size)
        assertEquals(7, StoreCatalog.itemsForKind(StoreCatalog.KIND_PROFILE_CARD).size)
        assertEquals(3, StoreCatalog.itemsForKind(StoreCatalog.KIND_RING).size)
        assertEquals(3, StoreCatalog.itemsForKind(StoreCatalog.KIND_PROFILE_BACKGROUND).size)
        assertEquals(10, StoreCatalog.itemsForKind(StoreCatalog.KIND_ENTRY).size)
        assertEquals(8, StoreCatalog.itemsForKind(StoreCatalog.KIND_BUBBLE).size)
    }

    @Test
    fun noDuplicateIds_allPricesZero() {
        val items = StoreCatalog.allItems()
        assertEquals(items.size, items.map { it.id }.distinct().size)
        assertTrue(items.all { it.priceCoins == 0L })
    }

    @Test
    fun vehicles_matchVipCatalog() {
        val storeVehicles = StoreCatalog.itemsForKind(StoreCatalog.KIND_VEHICLE)
        assertEquals(
            VipCatalog.vehicles().map { it.id },
            storeVehicles.map { it.id },
        )
        assertEquals(
            VipCatalog.vehicles().map { it.minVipLevel },
            storeVehicles.map { it.minVipLevel },
        )
    }

    @Test
    fun rewardOnlyFrames_areRocketFrames() {
        val rewardOnly = StoreCatalog.allItems().filter { it.rewardOnly }
        assertEquals(4, rewardOnly.size)
        assertTrue(rewardOnly.all { it.id.startsWith("rocket_frame_") })
        assertTrue(rewardOnly.all { it.kind == StoreCatalog.KIND_FRAME })
    }

    @Test
    fun frames_permanent_others_30days() {
        val frames = StoreCatalog.itemsForKind(StoreCatalog.KIND_FRAME)
        assertTrue(frames.all { it.permanent })
        val cards = StoreCatalog.itemsForKind(StoreCatalog.KIND_PROFILE_CARD)
        assertTrue(cards.all { it.durationDays == 30 })
        // Nature Bubble is the one permanent bubble (Worker: duration 0).
        val nature = StoreCatalog.itemById("bubble-nature")
        assertEquals(true, nature?.permanent)
        assertEquals(7, StoreCatalog.itemsForKind(StoreCatalog.KIND_BUBBLE).count { !it.permanent })
    }

    @Test
    fun categories_flutterOrder() {
        assertEquals(
            listOf("Profile", "Unique ID", "Ring", "Entrance", "Vehicles", "VIP Banner", "Chat Box", "Profile Background", "Frame", "Room Theme"),
            StoreCatalog.categories.map { it.first },
        )
    }

    @Test
    fun remainingText_permanent_days_hours_expired() {
        val now = 1_700_000_000_000L
        val day = 24L * 60L * 60L * 1000L
        assertEquals("Permanent", cosmeticRemainingText(0L, now))
        assertEquals("Expired", cosmeticRemainingText(now - 1000L, now))
        assertEquals("30d left", cosmeticRemainingText(now + 30L * day, now))
        assertEquals("2d 5h left", cosmeticRemainingText(now + 2L * day + 5L * 60L * 60L * 1000L, now))
        assertEquals("5h left", cosmeticRemainingText(now + 5L * 60L * 60L * 1000L, now))
        assertEquals("30m left", cosmeticRemainingText(now + 30L * 60L * 1000L, now))
    }
}
