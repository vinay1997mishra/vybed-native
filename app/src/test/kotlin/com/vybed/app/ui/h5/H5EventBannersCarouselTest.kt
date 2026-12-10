package com.vybed.app.ui.h5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Room events banners H5 bridge tests (2026-12-10).
 *
 * Pure tests for [parseEventBannerMessage] — the
 * `DvxEventBanners.postMessage` JSON the shared H5 carousel sends.
 * No composables, no WebView: the routing into the native
 * open-handlers lives in [H5EventBannersCarousel] and the events
 * page close bridge in [H5Screen], and both are covered by the
 * emulator / phone check.
 */
class H5EventBannersCarouselTest {

    @Test
    fun `weekly cp tap parses with eventPage`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"open\",\"target\":\"weekly-cp\",\"bannerIndex\":0," +
                "\"eventPage\":\"room-events.html?event=weekly-cp&name=Weekly%20CP&img=events%2Fcp_card_reference.webp&app=vybed\"}",
        )
        assertEquals("open", msg?.action)
        assertEquals("weekly-cp", msg?.target)
        assertEquals(
            "room-events.html?event=weekly-cp&name=Weekly%20CP&img=events%2Fcp_card_reference.webp&app=vybed",
            msg?.eventPage,
        )
        assertNull(msg?.roomId)
        assertNull(msg?.url)
    }

    @Test
    fun `vip celebration tap parses`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"open\",\"target\":\"vip-celebration\",\"bannerIndex\":1," +
                "\"eventPage\":\"room-events.html?event=vip-celebration&name=VIP%20Celebration&img=vip%2Fvip_gold_bg.jpg&app=vybed\"}",
        )
        assertEquals("vip-celebration", msg?.target)
        assertEquals(true, msg?.eventPage?.contains("event=vip-celebration"))
    }

    @Test
    fun `custom event slug tap parses`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"open\",\"target\":\"diwali-party\",\"bannerId\":\"diwali-party\"," +
                "\"bannerName\":\"Diwali Party\",\"bannerIndex\":3," +
                "\"eventPage\":\"room-events.html?event=diwali-party&name=Diwali%20Party&img=events%2Fdiwali.webp&app=vybed\"}",
        )
        assertEquals("diwali-party", msg?.target)
        assertEquals(true, msg?.eventPage?.contains("event=diwali-party"))
    }

    @Test
    fun `family party tap parses`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"open\",\"target\":\"family-party\",\"bannerIndex\":2," +
                "\"eventPage\":\"room-events.html?event=family-party&name=Family%20Party&img=events%2Ffamily_banner_new.webp&app=vybed\"}",
        )
        assertEquals("family-party", msg?.target)
    }

    @Test
    fun `room tap carries the room id and no eventPage`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"open\",\"target\":\"room\",\"roomId\":\"10000003\",\"bannerIndex\":4}",
        )
        assertEquals("room", msg?.target)
        assertEquals("10000003", msg?.roomId)
        assertNull(msg?.eventPage)
    }

    @Test
    fun `external link parses as openUrl`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"openUrl\",\"url\":\"https://example.com/promo\",\"bannerIndex\":5}",
        )
        assertEquals("openUrl", msg?.action)
        assertEquals("https://example.com/promo", msg?.url)
    }

    @Test
    fun `close from the events page parses`() {
        val msg = parseEventBannerMessage(
            "{\"action\":\"close\",\"target\":\"weekly-cp\"}",
        )
        assertEquals("close", msg?.action)
        assertEquals("weekly-cp", msg?.target)
    }

    @Test
    fun `unknown action is ignored`() {
        assertNull(parseEventBannerMessage("{\"action\":\"reload\"}"))
    }

    @Test
    fun `missing action is ignored`() {
        assertNull(parseEventBannerMessage("{\"target\":\"weekly-cp\"}"))
    }

    @Test
    fun `malformed json is ignored`() {
        assertNull(parseEventBannerMessage("not json"))
        assertNull(parseEventBannerMessage(""))
    }
}
