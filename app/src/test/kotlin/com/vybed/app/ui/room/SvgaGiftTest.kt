package com.vybed.app.ui.room

import com.vybed.app.data.buildAssetUrl
import com.vybed.app.data.decodeBase64
import com.vybed.app.data.svgaUrlForKey
import com.vybed.app.ui.gifts.allGifts
import com.vybed.app.ui.gifts.giftById
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up SVGA gift playback.
 * No Android framework needed: the URL builder, the >= 20,000 play rule
 * and the catalogue's svgaKey mapping are all plain Kotlin. The actual
 * SVGAImageView/SVGAParser playback is compile-checked by CI only
 * (Android classes cannot run on the JVM).
 */
class SvgaGiftTest {

    @Test
    fun decodeBase64_handWrittenDecoderMatchesStandard() {
        assertEquals("hello", String(decodeBase64("aGVsbG8="), Charsets.UTF_8))
        assertEquals("hello world", String(decodeBase64("aGVsbG8gd29ybGQ="), Charsets.UTF_8))
        assertEquals("", String(decodeBase64(""), Charsets.UTF_8))
    }

    @Test
    fun buildAssetUrl_joinsBaseAndKey() {
        assertEquals(
            "https://example.invalid/assets/x/gifts/svga/rose.svga",
            buildAssetUrl("https://example.invalid/assets/x", "gifts/svga/rose.svga"),
        )
    }

    @Test
    fun buildAssetUrl_toleratesStraySlashes() {
        assertEquals(
            "https://example.invalid/a/b.svga",
            buildAssetUrl("https://example.invalid/a/", "/b.svga"),
        )
    }

    @Test
    fun buildAssetUrl_emptyBaseOrKeyGivesEmpty() {
        assertEquals("", buildAssetUrl("", "gifts/svga/rose.svga"))
        assertEquals("", buildAssetUrl("https://example.invalid/a", ""))
    }

    @Test
    fun shouldPlaySvga_needsKeyAndMinCost() {
        assertTrue(shouldPlaySvga("gifts/svga/rose.svga", 20_000L))
        assertTrue(shouldPlaySvga("gifts/svga/ultimate-royal-universe.svga", 30_000_000L))
        assertFalse(shouldPlaySvga("", 30_000_000L))
        assertFalse(shouldPlaySvga("gifts/svga/rose.svga", 19_999L))
        assertFalse(shouldPlaySvga("gifts/svga/rose.svga", 100L))
    }

    @Test
    fun catalogue_exactly33GiftsHaveSvgaKey() {
        val withSvga = allGifts().filter { it.svgaKey.isNotBlank() }
        assertEquals(33, withSvga.size)
        assertTrue(withSvga.all { it.svgaKey.startsWith("gifts/svga/") })
        assertTrue(withSvga.all { it.svgaKey.endsWith(".svga") })
    }

    @Test
    fun catalogue_svgaKeysMatchWorkerCatalog() {
        assertEquals("gifts/svga/rose.svga", giftById("rose")?.svgaKey)
        assertEquals("gifts/svga/royal-biryani.svga", giftById("hot-biryani")?.svgaKey)
        assertEquals("gifts/svga/galaxy-celebration.svga", giftById("galaxy-celebration")?.svgaKey)
        assertEquals(
            "gifts/svga/ultimate-royal-universe.svga",
            giftById("ultimate-royal-universe")?.svgaKey,
        )
    }

    @Test
    fun catalogue_cheapGiftsNeverPlaySvga() {
        // Rose costs 100 coins: it HAS an SVGA file, but the Flutter
        // >= 20,000 rule means it never plays it — small pop only.
        val rose = giftById("rose")!!
        assertFalse(shouldPlaySvga(rose.svgaKey, rose.coinCost))
        // Lucky/glass gifts have no SVGA file at all.
        assertTrue(allGifts().filter { it.category == "lucky" }.all { it.svgaKey.isBlank() })
    }

    @Test
    fun svgaCacheFileName_isStableAndDistinctPerUrl() {
        val a = svgaCacheFileName("https://example.invalid/gifts/svga/rose.svga")
        val b = svgaCacheFileName("https://example.invalid/gifts/svga/rose.svga")
        val c = svgaCacheFileName("https://example.invalid/gifts/svga/crown.svga")
        assertEquals(a, b)
        assertTrue(a != c)
        assertTrue(a.endsWith(".svga"))
        assertEquals(69, a.length) // 64 hex chars + ".svga"
    }

    @Test
    fun svgaUrlForKey_buildsFullUrlOrEmpty() {
        val url = svgaUrlForKey("gifts/svga/rose.svga")
        assertTrue(url.startsWith("https://"))
        assertTrue(url.endsWith("/gifts/svga/rose.svga"))
        assertEquals("", svgaUrlForKey(""))
        assertEquals("", svgaUrlForKey("   "))
    }
}
