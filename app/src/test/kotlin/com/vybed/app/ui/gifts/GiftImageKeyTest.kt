package com.vybed.app.ui.gifts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sent-gift photo keys — a sent gift below the SVGA gate (every
 * Lucky gift, cheap Normal gifts) must show its real photo, never
 * a transparent blank box and never an emoji.
 */
class GiftImageKeyTest {

    @Test
    fun luckyGift_photoIsGlassPng_thumbIsWebp() {
        val gift = giftById("glass-rose")!!
        assertEquals("gifts/glass/rose.png", giftImageKey(gift))
        assertEquals("gifts/thumb/glass/rose.webp", giftThumbKey(gift))
    }

    @Test
    fun normalGift_photoIsNormal3dPng_thumbIsWebp() {
        val gift = giftById("rose")!!
        assertEquals("gifts/normal-3d/rose.png", giftImageKey(gift))
        assertEquals("gifts/thumb/normal-3d/rose.webp", giftThumbKey(gift))
    }

    @Test
    fun normalGift_photoNameFollowsSvgaBaseName() {
        // id hot-biryani ships as royal-biryani (SVGA + photo alike).
        val gift = giftById("hot-biryani")!!
        assertEquals("gifts/normal-3d/royal-biryani.png", giftImageKey(gift))
        assertEquals("gifts/thumb/normal-3d/royal-biryani.webp", giftThumbKey(gift))
    }

    @Test
    fun everyNormalAndLuckyGift_hasPhotoAndThumb() {
        val real = allGifts().filter { it.category == "normal" || it.category == "lucky" }
        assertEquals(98, real.size)
        real.forEach { gift ->
            assertTrue(gift.id, giftImageKey(gift).endsWith(".png"))
            assertTrue(gift.id, giftThumbKey(gift).startsWith("gifts/thumb/"))
            assertTrue(gift.id, giftThumbKey(gift).endsWith(".webp"))
        }
    }

    @Test
    fun serverAssetKey_winsOverDerivedKey() {
        val gift = GiftItem(
            id = "brand-new", name = "Brand New", emoji = "", coinCost = 999L,
            vipLevel = 0, category = "exclusive",
            assetKey = "uploads/brand-new.png",
        )
        assertEquals("uploads/brand-new.png", giftImageKey(gift))
        // No guessed thumb outside the mirrored gift tree.
        assertEquals("", giftThumbKey(gift))
        val mirrored = gift.copy(assetKey = "gifts/normal-3d/brand-new.png")
        assertEquals("gifts/thumb/normal-3d/brand-new.webp", giftThumbKey(mirrored))
    }

    @Test
    fun noPhotoCategories_stayBlankNeverEmoji() {
        // Blank key -> designed fallback art in GiftImage, never emoji.
        allGifts().filter { it.category != "normal" && it.category != "lucky" }
            .forEach { gift ->
                assertEquals(gift.id, "", giftImageKey(gift))
                assertEquals(gift.id, "", giftThumbKey(gift))
            }
    }
}
