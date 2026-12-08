package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Batch 3: medal tiers — Flutter `vip/vip_visual_assets.dart` (Worker `medal_types_catalog.js`). */
class MedalTiersTest {

    @Test
    fun medalTypeLevels_series() {
        assertEquals(18, MEDAL_TYPE_LEVELS["wealth"])
        assertEquals(18, MEDAL_TYPE_LEVELS["fanclub"])
        assertEquals(10, MEDAL_TYPE_LEVELS["achievement"])
        assertEquals(10, MEDAL_TYPE_LEVELS["family"])
        assertEquals(18, MEDAL_TYPE_LEVELS["charm"])
        assertEquals(10, MEDAL_TYPE_LEVELS["noble"])
        assertEquals(3, MEDAL_TYPE_LEVELS["room"])
        assertEquals(1, MEDAL_TYPE_LEVELS["event"])
        assertEquals(8, MEDAL_TYPE_LEVELS.size)
        assertNull(medalMaxLevelForType("pk")) // removed by Mr. Wrong
        assertNull(medalMaxLevelForType("unknown"))
    }

    @Test
    fun achievementMedals_sixByTen() {
        assertEquals(
            listOf("active", "wealth", "live", "livestar", "topgifter", "fanpower"),
            ACHIEVEMENT_MEDAL_SLUGS,
        )
        assertEquals(
            listOf(
                "active" to "Active Star",
                "wealth" to "Wealth",
                "live" to "Live Stream",
                "livestar" to "Live Star",
                "topgifter" to "Top Gifter",
                "fanpower" to "Fan Power",
            ),
            ACHIEVEMENT_MEDALS,
        )
        assertEquals(10, medalMaxLevelForType("achievement"))
    }

    @Test
    fun medalTypeKeyForLevel_seriesKeys() {
        assertEquals("medals/wealth-lv01.png", medalTypeKeyForLevel("wealth", 1))
        assertEquals("medals/wealth-lv18.png", medalTypeKeyForLevel("wealth", 18))
        assertEquals("medals/wealth-lv18.png", medalTypeKeyForLevel("wealth", 99)) // clamped
        assertEquals("medals/wealth-lv01.png", medalTypeKeyForLevel("wealth", 0)) // clamped
        assertEquals("medals/fanclub-lv05.png", medalTypeKeyForLevel("fanclub", 5))
        assertEquals("medals/family-lv10.png", medalTypeKeyForLevel("family", 10))
        assertEquals("medals/charm-lv18.png", medalTypeKeyForLevel("charm", 18))
        assertEquals("medals/noble-lv07.png", medalTypeKeyForLevel("noble", 7))
        assertEquals("medals/wealth-lv01.png", medalTypeKeyForLevel("Wealth", 1)) // case-insensitive
        assertEquals("medals/wealth-lv01.png", medalTypeKeyForLevel("  wealth  ", 1)) // trimmed
    }

    @Test
    fun medalTypeKeyForLevel_achievementKeys() {
        assertEquals("medals/achievement-active-lv01.png", medalTypeKeyForLevel("achievement", 1, "active"))
        assertEquals("medals/achievement-topgifter-lv10.png", medalTypeKeyForLevel("achievement", 10, "topgifter"))
        assertEquals("medals/achievement-fanpower-lv03.png", medalTypeKeyForLevel("achievement", 3, "fanpower"))
        assertEquals("medals/achievement-active-lv01.png", medalTypeKeyForLevel("achievement", 1)) // default slug
        assertEquals("medals/achievement-active-lv02.png", medalTypeKeyForLevel("achievement", 2, "nope")) // unknown slug
        assertEquals("medals/achievement-live-lv10.png", medalTypeKeyForLevel("achievement", 99, "live")) // clamped
    }

    @Test
    fun medalTypeKeyForLevel_roomAndEvent() {
        assertEquals("medals/room-top1.png", medalTypeKeyForLevel("room", 1))
        assertEquals("medals/room-top3.png", medalTypeKeyForLevel("room", 3))
        assertEquals("medals/room-top3.png", medalTypeKeyForLevel("room", 9)) // clamped
        assertEquals("medals/event-base.png", medalTypeKeyForLevel("event", 1))
        assertEquals("medals/event-base.png", medalTypeKeyForLevel("event", 5))
        assertNull(medalTypeKeyForLevel("unknown", 1))
        assertNull(medalTypeKeyForLevel("pk", 1))
    }
}
