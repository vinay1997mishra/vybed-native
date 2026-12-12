package com.vybed.app.data.cache

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phone display cache contract: permanent, per-app/per-user scoped,
 * and coins/diamonds/ID never persist on the phone.
 */
class DisplayCacheLogicTest {

    @Test
    fun scope_isOneWayAndPerUser() {
        val a = DisplayCacheLogic.scopeFor("user-key-a")
        assertEquals(a, DisplayCacheLogic.scopeFor("user-key-a"))
        assertNotEquals(a, DisplayCacheLogic.scopeFor("user-key-b"))
        assertEquals(32, a.length)
        assertFalse(a.contains("user-key-a"))
    }

    @Test
    fun key_isAppScoped() {
        assertEquals(
            "dc:v1:native:abc123:profile",
            DisplayCacheLogic.keyFor("abc123", "profile"),
        )
    }

    @Test
    fun forbiddenFields_neverPersist() {
        for (field in listOf(
            "coins", "diamonds", "balance", "wallet", "id", "uid",
            "token", "password", "seed", "session",
        )) {
            assertTrue(field, DisplayCacheLogic.isForbidden(field))
        }
        for (field in DisplayCacheLogic.PROFILE_FIELDS +
            DisplayCacheLogic.ACCOUNT_SETTINGS_FIELDS +
            DisplayCacheLogic.LOCAL_PREFS_FIELDS) {
            assertFalse(field, DisplayCacheLogic.isForbidden(field))
        }
    }

    @Test
    fun mediaPaths_dpPerUser_giftPerApp() {
        assertEquals(
            "display-cache/users/scope1/dp/hash1.png",
            DisplayCacheLogic.mediaRelativePath("dp", "scope1", "hash1", "png"),
        )
        assertEquals(
            "display-cache/gift-media/native/hash2.svga",
            DisplayCacheLogic.mediaRelativePath("gift", null, "hash2", "svga"),
        )
    }
}
