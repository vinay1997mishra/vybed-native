package com.vybed.app.ui.gifts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lucky tab fallback tests (2026-12-08).
 *
 * The Flutter failure this guards against: gifts come from the server
 * (disk cache first, live fetch otherwise) — empty cache + failed
 * fetch -> empty catalogue -> "No gifts available". Native must never
 * do that: the Lucky tab is served by the LOCAL catalogue, and any
 * remote source that fails or returns nothing for the tab falls back
 * to the saved local gifts, with the reason shown.
 *
 * NOTE on the count: the local catalogue holds 65 "lucky" entries
 * (verified: `grep -c 'category = "lucky"'` on GiftCatalog.kt = 65,
 * and GiftCatalogTest.catalogue_categoryCountsAreExact asserts 65) —
 * not 66. The 66th line matching "lucky" is the file-header comment.
 * These tests pin 65.
 *
 * Pure JVM tests — no Android runtime: catalogue, resolver and the
 * empty-state message are all plain Kotlin.
 */
class LuckyTabFallbackTest {

    private fun remoteGift(id: String, category: String) = GiftItem(
        id = id,
        name = id,
        emoji = "\uD83C\uDF81",
        coinCost = 100L,
        vipLevel = 0,
        category = category,
    )

    @Test
    fun luckyTab_localCatalogueFilterGives65LuckyGifts() {
        val lucky = giftsForCategory(GiftCategory.LUCKY)
        assertEquals(65, lucky.size)
        assertTrue(lucky.all { it.category == "lucky" })
    }

    @Test
    fun luckyTab_noRemoteSource_showsLocal65WithoutFallbackFlag() {
        // No server answer yet (remoteGifts = null) -> local catalogue.
        val resolved = resolveCategoryGifts(GiftCategory.LUCKY)
        assertEquals(65, resolved.gifts.size)
        assertFalse(resolved.usedLocalFallback)
    }

    @Test
    fun luckyTab_remoteFetchFails_emptyList_fallsBackToLocal65() {
        // The Flutter case: fetch failed / returned nothing.
        val resolved = resolveCategoryGifts(GiftCategory.LUCKY, remoteGifts = emptyList())
        assertEquals(65, resolved.gifts.size)
        assertTrue(resolved.usedLocalFallback)
        assertTrue(resolved.gifts.all { it.category == "lucky" })
    }

    @Test
    fun luckyTab_remoteReturnsNothingForLucky_fallsBackToLocal65() {
        // Remote answered, but with no Lucky gifts in it.
        val remote = listOf(remoteGift("rose", "normal"))
        val resolved = resolveCategoryGifts(GiftCategory.LUCKY, remoteGifts = remote)
        assertEquals(65, resolved.gifts.size)
        assertTrue(resolved.usedLocalFallback)
    }

    @Test
    fun luckyTab_remoteReturnsLuckyGifts_remoteWinsNoFallback() {
        val remote = listOf(
            remoteGift("lucky-a", "lucky"),
            remoteGift("lucky-b", "lucky"),
            remoteGift("rose", "normal"),
        )
        val resolved = resolveCategoryGifts(GiftCategory.LUCKY, remoteGifts = remote)
        assertEquals(2, resolved.gifts.size)
        assertFalse(resolved.usedLocalFallback)
        assertTrue(resolved.gifts.all { it.category == "lucky" })
    }

    @Test
    fun luckyTab_otherCategories_keepTheirCountsUnderFallback() {
        assertEquals(33, resolveCategoryGifts(GiftCategory.NORMAL, remoteGifts = emptyList()).gifts.size)
        assertEquals(102, resolveCategoryGifts(GiftCategory.POPULAR, remoteGifts = emptyList()).gifts.size)
    }

    @Test
    fun cpTab_remoteCpGifts_neverComeBack() {
        val remote = listOf(remoteGift("cp-heart", "cp"), remoteGift("rose", "normal"))
        val popular = resolveCategoryGifts(GiftCategory.POPULAR, remoteGifts = remote)
        assertTrue(popular.gifts.none { it.category == "cp" })
    }

    @Test
    fun emptyState_showsReasonNeverABareMessage() {
        // Fallback in use -> the reason, not "No gifts available".
        val fallbackMsg = emptyGiftsMessage(GiftCategory.LUCKY, "", true)
        assertTrue(fallbackMsg.contains("saved gifts"))
        // A category with no local entries at all says why it is empty.
        val boxMsg = emptyGiftsMessage(GiftCategory.GIFT_BOX, "", false)
        assertTrue(boxMsg.contains("catalogue"))
        val countryMsg = emptyGiftsMessage(GiftCategory.COUNTRY, "", false)
        assertTrue(countryMsg.contains("catalogue"))
        // A search that matches nothing names the search.
        val searchMsg = emptyGiftsMessage(GiftCategory.LUCKY, "dragon", false)
        assertTrue(searchMsg.contains("dragon"))
        // And the bare Flutter-style line never appears on its own.
        for (msg in listOf(fallbackMsg, boxMsg, countryMsg, searchMsg)) {
            assertFalse(msg == "No gifts available")
        }
    }
}
