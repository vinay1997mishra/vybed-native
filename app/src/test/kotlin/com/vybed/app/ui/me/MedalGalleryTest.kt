package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the 15-tab medal gallery. */
class MedalGalleryTest {

    @Test
    fun fifteenTabs_inFlutterOrder() {
        assertEquals(15, MEDAL_GALLERY_TABS.size)
        assertEquals(
            listOf(
                "VIP 1–18", "Rocket 1–18", "Wealth 1–18", "Fan Club 1–18",
                "Active Star", "Wealth Medal", "Live Stream", "Live Star",
                "Top Gifter", "Fan Power", "Family 1–10", "Charm 1–18",
                "Noble 1–10", "Room Top 3", "Event",
            ),
            MEDAL_GALLERY_TABS.map { it.label },
        )
        assertEquals(
            listOf(18, 18, 18, 18, 10, 10, 10, 10, 10, 10, 10, 18, 10, 3, 1),
            MEDAL_GALLERY_TABS.map { it.count },
        )
        assertEquals(
            listOf("active", "wealth", "live", "livestar", "topgifter", "fanpower"),
            MEDAL_GALLERY_TABS.filter { it.series == MedalSeries.ACHIEVEMENT }
                .map { it.achievement },
        )
    }

    @Test
    fun tileTitles_followFlutter() {
        val vip = MEDAL_GALLERY_TABS[0]
        val room = MEDAL_GALLERY_TABS[13]
        val event = MEDAL_GALLERY_TABS[14]
        assertEquals("VIP 3", medalTileTitle(vip, 3))
        assertEquals("Top 2", medalTileTitle(room, 2))
        assertEquals("Event", medalTileTitle(event, 1))
        assertEquals("Top Gifter 7", medalTileTitle(MEDAL_GALLERY_TABS[8], 7))
    }

    @Test
    fun owned_vipAndRocketByLevel_othersNeverLocally() {
        val vip = MEDAL_GALLERY_TABS[0]
        val rocket = MEDAL_GALLERY_TABS[1]
        val wealth = MEDAL_GALLERY_TABS[2]
        assertTrue(medalOwned(vip, 3, vipLevel = 5, idLevel = 2))
        assertFalse(medalOwned(vip, 6, vipLevel = 5, idLevel = 2))
        assertTrue(medalOwned(rocket, 2, vipLevel = 0, idLevel = 2))
        assertFalse(medalOwned(rocket, 3, vipLevel = 0, idLevel = 2))
        assertFalse(medalOwned(wealth, 1, vipLevel = 18, idLevel = 18))
    }
}
