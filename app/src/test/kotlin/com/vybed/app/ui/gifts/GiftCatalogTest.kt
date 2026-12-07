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
    fun catalogue_has121Gifts() {
        assertEquals(121, allGifts().size)
    }

    @Test
    fun catalogue_categoryCountsAreExact() {
        val byCategory = allGifts().groupBy { it.category }
        assertEquals(33, byCategory["normal"]?.size)
        assertEquals(65, byCategory["lucky"]?.size)
        assertEquals(19, byCategory["cp"]?.size)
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
        val cp = allGifts().filter { it.category == "cp" }
        assertEquals(44_444L, cp.minOf { it.coinCost })
        assertEquals(6_100_000L, cp.maxOf { it.coinCost })
    }

    @Test
    fun popular_returnsAllGifts() {
        assertEquals(allGifts(), giftsForCategory(GiftCategory.POPULAR))
    }

    @Test
    fun normalLuckyCp_matchExplicitCategory() {
        assertEquals(33, giftsForCategory(GiftCategory.NORMAL).size)
        assertEquals(65, giftsForCategory(GiftCategory.LUCKY).size)
        assertEquals(19, giftsForCategory(GiftCategory.CP).size)
        assertTrue(giftsForCategory(GiftCategory.NORMAL).all { it.category == "normal" })
        assertTrue(giftsForCategory(GiftCategory.LUCKY).all { it.category == "lucky" })
        assertTrue(giftsForCategory(GiftCategory.CP).all { it.category == "cp" })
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
    fun applyCoinDelta_blocksGoingBelowZero() {
        assertEquals(7_999_900L, applyCoinDelta(8_000_000L, -100L))
        assertEquals(0L, applyCoinDelta(100L, -100L))
        assertNull(applyCoinDelta(100L, -101L))
        assertNull(applyCoinDelta(0L, -1L))
        assertEquals(0L, applyCoinDelta(0L, 0L))
    }
}
