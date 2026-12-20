package com.vybed.app.ui.gifts

import com.vybed.app.data.state.applyCoinDelta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 5 gift catalogue + wallet math.
 * No Android framework needed: catalogue, category rules, search,
 * total-cost math and coin-delta math are all plain Kotlin.
 */
class GiftCatalogTest {

    @Test
    fun catalogue_has102Gifts_cpDropped() {
        // 121 bundled - 19 CP (dropped, never shown) = 102.
        assertEquals(102, allGifts().size)
        assertTrue(allGifts().none { it.category == "cp" })
        assertNull(giftById("cp-heart"))
    }

    @Test
    fun catalogue_categoryCountsAreExact() {
        val byCategory = allGifts().groupBy { it.category }
        assertEquals(33, byCategory["normal"]?.size)
        assertEquals(65, byCategory["lucky"]?.size)
        assertEquals(null, byCategory["cp"]?.size)
        assertEquals(4, byCategory["exclusive"]?.size)
    }

    @Test
    fun catalogue_hasNoDuplicateIds() {
        val ids = allGifts().map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun catalogue_priceRangesMatchSource() {
        val normal = allGifts().filter { it.category == "normal" }
        assertEquals(100L, normal.minOf { it.coinCost })
        assertEquals(30_000_000L, normal.maxOf { it.coinCost })
        val lucky = allGifts().filter { it.category == "lucky" }
        assertEquals(10L, lucky.minOf { it.coinCost })
        assertEquals(5_000L, lucky.maxOf { it.coinCost })
        assertTrue(allGifts().none { it.category == "cp" })
    }

    @Test
    fun popular_returnsAllGifts() {
        assertEquals(allGifts(), giftsForCategory(GiftCategory.POPULAR))
    }

    @Test
    fun normalLucky_matchExplicitCategory_noCpTab() {
        assertEquals(33, giftsForCategory(GiftCategory.NORMAL).size)
        assertEquals(65, giftsForCategory(GiftCategory.LUCKY).size)
        // CP gifts are dropped: no CP tab exists at all.
        assertTrue(GiftCategory.entries.none { it.label == "CP" })
        assertTrue(giftsForCategory(GiftCategory.NORMAL).all { it.category == "normal" })
        assertTrue(giftsForCategory(GiftCategory.LUCKY).all { it.category == "lucky" })
    }

    @Test
    fun luxury_isLuxuryCategoryOrAtLeastOneMillion() {
        val luxury = giftsForCategory(GiftCategory.LUXURY)
        assertTrue(luxury.isNotEmpty())
        assertTrue(luxury.all { it.category == "luxury" || it.coinCost >= 1_000_000L })
        assertTrue(allGifts().filter { it.coinCost >= 1_000_000L }.all { it in luxury })
    }

    @Test
    fun giftBoxAndCountry_areEmpty_noSuchGiftsExist() {
        assertTrue(giftsForCategory(GiftCategory.GIFT_BOX).isEmpty())
        assertTrue(giftsForCategory(GiftCategory.COUNTRY).isEmpty())
    }

    @Test
    fun exclusive_hasTheFourExtras() {
        val exclusive = giftsForCategory(GiftCategory.EXCLUSIVE)
        assertEquals(
            setOf("basic-star", "vip-rose", "vip-crown", "vip-phoenix"),
            exclusive.map { it.id }.toSet(),
        )
    }

    @Test
    fun backpackAndCustom_passThroughCallerLists() {
        val backpack = listOfNotNull(giftById("rose"))
        val custom = listOf(
            GiftItem("custom-x", "My Gift", "✨", 123L, 0, "custom"),
        )
        assertEquals(backpack, giftsForCategory(GiftCategory.BACKPACK, backpackGifts = backpack))
        assertEquals(custom, giftsForCategory(GiftCategory.CUSTOM, customGifts = custom))
    }

    @Test
    fun search_filtersByNameCaseInsensitive() {
        val found = searchGifts(allGifts(), "rOsE")
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { "rose" in it.name.lowercase() })
        assertTrue(found.any { it.id == "rose" })
        assertTrue(searchGifts(allGifts(), "zzz-no-such-gift").isEmpty())
        assertEquals(allGifts(), searchGifts(allGifts(), "   "))
    }

    @Test
    fun totalGiftCost_multipliesByRecipients() {
        val rose = giftById("rose")!!
        assertEquals(300L, totalGiftCost(rose, 3))
        assertEquals(0L, totalGiftCost(rose, 0))
        val universe = giftById("ultimate-royal-universe")!!
        assertEquals(60_000_000L, totalGiftCost(universe, 2))
    }

    @Test
    fun serverMerge_serverWinsNewAppendedCpDropped() {
        val server = listOf(
            GiftItem("rose", "Rose Server", "", 250L, 0, "normal",
                assetKey = "gifts/normal-3d/rose-v2.png"),
            GiftItem("brand-new", "Brand New", "", 999L, 0, "normal",
                assetKey = "gifts/normal-3d/brand-new.png"),
            GiftItem("cp-heart", "My Heart", "", 44_444L, 0, "cp"),
            GiftItem("rose", "Rose Dup", "", 1L, 0, "normal"),
        )
        val merged = mergeServerGifts(server)
        val rose = merged.first { it.id == "rose" }
        assertEquals(250L, rose.coinCost)
        assertEquals("gifts/normal-3d/rose-v2.png", rose.assetKey)
        assertTrue(merged.any { it.id == "brand-new" })
        assertTrue(merged.none { it.category == "cp" })
        assertEquals(merged.size, merged.map { it.id }.toSet().size)
        // Bundled gifts the server did not mention stay.
        assertTrue(merged.any { it.id == "glass-balloon" })
    }

    @Test
    fun serverEntry_mapsAllFields_blankKeysFallBackToBundled() {
        val entry = com.vybed.app.data.api.GiftCatalogEntry(
            id = "rose", name = "Rose", coinCost = 300L, category = "normal",
            svgaKey = "", assetKey = "gifts/normal-3d/rose.png",
            videoKey = "gifts/video/rose.mp4",
        )
        val gift = entry.toGiftItem()
        assertEquals(300L, gift.coinCost)
        assertEquals("gifts/normal-3d/rose.png", gift.assetKey)
        assertEquals("gifts/video/rose.mp4", gift.videoKey)
        // Blank server SVGA keeps the bundled animation key.
        assertEquals("gifts/svga/rose.svga", gift.svgaKey)
    }

    @Test
    fun catalogCache_roundTrips() {
        val gifts = listOf(
            GiftItem("rose", "Rose", "", 100L, 0, "normal",
                svgaKey = "gifts/svga/rose.svga",
                assetKey = "gifts/normal-3d/rose.png"),
            GiftItem("new-one", "New One", "", 5L, 3, "luxury",
                videoKey = "gifts/video/new-one.mp4",
                assetKey = "uploads/new-one.png"),
        )
        assertEquals(gifts, decodeGiftCatalogCache(encodeGiftCatalogCache(gifts)))
        assertTrue(decodeGiftCatalogCache(null).isEmpty())
        assertTrue(decodeGiftCatalogCache("garbage").isEmpty())
    }

    @Test
    fun applyCoinDelta_blocksGoingBelowZero() {
        assertEquals(7_999_900L, applyCoinDelta(8_000_000L, -100L))
        assertEquals(0L, applyCoinDelta(100L, -100L))
        assertNull(applyCoinDelta(100L, -101L))
        assertNull(applyCoinDelta(0L, -1L))
        assertEquals(0L, applyCoinDelta(0L, 0L))
    }
}
