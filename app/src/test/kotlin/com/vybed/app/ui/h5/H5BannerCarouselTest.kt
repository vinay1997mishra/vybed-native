package com.vybed.app.ui.h5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Party banners H5 bridge tests (2026-12-10).
 *
 * Pure tests for [parseBannerMessage] — the `DvxBanners.postMessage`
 * JSON the shared H5 carousel sends. No composables, no WebView: the
 * routing into the native open-handlers lives in [H5BannerCarousel]
 * and is covered by the emulator / phone check (same handlers the
 * native carousel already used).
 */
class H5BannerCarouselTest {

    @Test
    fun `welcome tap parses`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"welcome\",\"bannerIndex\":0}",
        )
        assertEquals("open", msg?.action)
        assertEquals("welcome", msg?.target)
        assertNull(msg?.roomId)
        assertNull(msg?.url)
        assertNull(msg?.initialTab)
    }

    @Test
    fun `official tap parses`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"official\",\"bannerIndex\":1}",
        )
        assertEquals("official", msg?.target)
    }

    @Test
    fun `royal party tap carries initialTab 0`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"rankings\",\"initialTab\":0,\"bannerIndex\":2}",
        )
        assertEquals("rankings", msg?.target)
        assertEquals(0, msg?.initialTab)
    }

    @Test
    fun `weekly star tap carries initialTab 1`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"rankings\",\"initialTab\":1,\"bannerIndex\":3}",
        )
        assertEquals(1, msg?.initialTab)
    }

    @Test
    fun `discover tap parses`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"discover\",\"bannerIndex\":4}",
        )
        assertEquals("discover", msg?.target)
    }

    @Test
    fun `room tap carries the room id`() {
        val msg = parseBannerMessage(
            "{\"action\":\"open\",\"target\":\"room\",\"roomId\":\"10000003\",\"bannerIndex\":5}",
        )
        assertEquals("room", msg?.target)
        assertEquals("10000003", msg?.roomId)
    }

    @Test
    fun `external link parses as openUrl`() {
        val msg = parseBannerMessage(
            "{\"action\":\"openUrl\",\"url\":\"https://example.com/promo\",\"bannerIndex\":5}",
        )
        assertEquals("openUrl", msg?.action)
        assertEquals("https://example.com/promo", msg?.url)
    }

    @Test
    fun `unknown action is ignored`() {
        assertNull(parseBannerMessage("{\"action\":\"close\"}"))
    }

    @Test
    fun `missing action is ignored`() {
        assertNull(parseBannerMessage("{\"target\":\"welcome\"}"))
    }

    @Test
    fun `malformed json is ignored`() {
        assertNull(parseBannerMessage("not json"))
        assertNull(parseBannerMessage(""))
    }
}
