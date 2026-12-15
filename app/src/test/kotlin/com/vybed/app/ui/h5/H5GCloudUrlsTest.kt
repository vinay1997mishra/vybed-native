package com.vybed.app.ui.h5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for the GCloud connect (2026-12-11, Mr. Wrong: "Okk jaldi
 * complete kar isko connect kar ke"): every shared H5 page resolves
 * to the ONE public bucket (`darkvibex-h5`) with `?app=native` and
 * `?api=<live GCloud API base>`, and game URLs carry `room` /
 * `user` params URL-encoded. No token is ever appended here
 * (app-only — Native has no backend yet).
 */
class H5GCloudUrlsTest {

    // ---- Bucket + api param ----

    @Test
    fun chessLobby_isBucketUrl_withAppAndApi() {
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/chess-lobby.html" +
                "?app=native&api=" + com.vybed.app.ui.h5.H5Pages.GCLOUD_API_ENCODED +
                "&t=2026121400",
            H5Pages.urlFor("chess-lobby", bucket = "2026121400"),
        )
    }

    @Test
    fun ludoLobby_isBucketUrl_withAppAndApi() {
        assertTrue(
            H5Pages.urlFor("ludo-lobby").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/ludo-lobby.html?app=native&api=",
            ),
        )
    }

    @Test
    fun unoLobby_isBucketUrl_withAppAndApi() {
        assertTrue(
            H5Pages.urlFor("uno-lobby").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/uno-lobby.html?app=native&api=",
            ),
        )
    }

    @Test
    fun vipAndStore_areBucketSubdirs() {
        assertTrue(
            H5Pages.urlFor("vip").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/vip/vip.html?app=native&api=",
            ),
        )
        assertTrue(
            H5Pages.urlFor("store").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/store/store.html?app=native&api=",
            ),
        )
    }

    @Test
    fun girlsPartyAndGreedyGirl_areBucketUrls() {
        assertTrue(
            H5Pages.urlFor("girls-party").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/girls-party.html?app=native&api=",
            ),
        )
        assertTrue(
            H5Pages.urlFor("greedy-girl").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/greedy-girl.html?app=native&api=",
            ),
        )
    }

    @Test
    fun everyGcloudPage_resolvesToBucket() {
        for ((key, path) in H5Pages.gcloudPages) {
            val url = H5Pages.urlFor(key)
            assertTrue(
                "key $key should resolve to the shared bucket",
                url.startsWith("https://storage.googleapis.com/darkvibex-h5/$path?app=native&api="),
            )
            assertTrue("key $key must carry this app API base", url.contains(H5Pages.GCLOUD_API_ENCODED))
            assertFalse("key $key must not use the shared backend", url.contains("h5-games-api"))
        }
    }

    // ---- Params (room / user) ----

    @Test
    fun ludoBoard_withRoomAndUser() {
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/ludo.html" +
                "?app=native&api=" + com.vybed.app.ui.h5.H5Pages.GCLOUD_API_ENCODED +
                "&room=10000001&user=91000001&t=2026121400",
            H5Pages.urlFor(
                "ludo",
                mapOf("room" to "10000001", "user" to "91000001"),
                bucket = "2026121400",
            ),
        )
    }

    @Test
    fun chessLobby_withRoomAndUser() {
        val url = H5Pages.urlFor("chess-lobby", mapOf("room" to "10000001", "user" to "91000001"))
        assertTrue(url.contains("&room=10000001&user=91000001"))
        assertTrue(url.startsWith("https://storage.googleapis.com/darkvibex-h5/chess-lobby.html"))
    }

    @Test
    fun params_areUrlEncoded() {
        val url = H5Pages.urlFor("uno", mapOf("user" to "u 1", "name" to "A&B"))
        assertTrue(url.contains("user=u%201"))
        assertTrue(url.contains("name=A%26B"))
        assertFalse(url.contains("u 1"))
    }

    @Test
    fun blankParams_areSkipped() {
        val url = H5Pages.urlFor("ludo", mapOf("room" to "", "user" to "  ", "name" to "Asha"))
        assertFalse(url.contains("room="))
        assertTrue(url.contains("name=Asha"))
    }

    @Test
    fun noTokenParam_isEverAdded() {
        val url = H5Pages.urlFor("chess-lobby", mapOf("room" to "10000001", "user" to "91000001"))
        assertFalse(url.contains("token="))
    }

    // ---- Legacy keys untouched, unknown keys fall back ----

    @Test
    fun legacyEventPages_carryNativeApp() {
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/room-events.html?event=weekly-cp&app=native&t=2026121400",
            H5Pages.urlFor("weekly-cp", bucket = "2026121400"),
        )
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/room-events.html?event=royal-events&app=native&t=2026121400",
            H5Pages.urlFor("royal-events", bucket = "2026121400"),
        )
    }

    @Test
    fun bannerPages_unchanged() {
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/party-banners.html?app=native&t=2026121400",
            H5Pages.urlFor("party-banners", bucket = "2026121400"),
        )
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/room-events-banners.html?app=native&t=2026121400",
            H5Pages.urlFor("room-events-banners", bucket = "2026121400"),
        )
    }

    @Test
    fun unknownKey_fallsBackToRoot() {
        assertEquals(
            "https://storage.googleapis.com/darkvibex-h5/room-events.html?app=native&t=2026121400",
            H5Pages.urlFor("no-such-page", bucket = "2026121400"),
        )
    }

    @Test
    fun aviator_isBucketUrl_withTitle() {
        assertTrue(
            H5Pages.urlFor("aviator").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/aviator.html?app=native&api=",
            ),
        )
        assertEquals("Aviator", H5Pages.titleFor("aviator"))
    }

    @Test
    fun lucky777_isBucketUrl_withTitle() {
        assertTrue(
            H5Pages.urlFor("lucky777").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/lucky777.html?app=native&api=",
            ),
        )
        assertEquals("Lucky 777", H5Pages.titleFor("lucky777"))
    }

    @Test
    fun dragontiger_isBucketUrl_withTitle() {
        assertTrue(
            H5Pages.urlFor("dragontiger").startsWith(
                "https://storage.googleapis.com/darkvibex-h5/dragontiger.html?app=native&api=",
            ),
        )
        assertEquals("Dragon Tiger", H5Pages.titleFor("dragontiger"))
    }

    @Test
    fun titles_coverNewKeys() {
        assertEquals("Chess", H5Pages.titleFor("chess-lobby"))
        assertEquals("Ludo", H5Pages.titleFor("ludo-lobby"))
        assertEquals("Uno", H5Pages.titleFor("uno-lobby"))
        assertEquals("CP", H5Pages.titleFor("cp"))
        assertEquals("Ranking", H5Pages.titleFor("ranking"))
        assertEquals("Weekly Sign-in", H5Pages.titleFor("weekly-signin"))
    }

    // ---- Hourly cache bucket (2026-12-14 Greedy stale design) ----

    @Test
    fun greedyGirl_carriesHourlyBucket() {
        val url = H5Pages.urlFor("greedy-girl", bucket = "2026121400")
        assertTrue(url.endsWith("&t=2026121400"))
        assertTrue(
            url.startsWith(
                "https://storage.googleapis.com/darkvibex-h5/greedy-girl.html?app=native&api=",
            ),
        )
    }

    @Test
    fun hourlyBucket_isUtcYearMonthDayHour() {
        // 2026-12-14T00:30:00Z
        assertEquals("2026121400", H5Pages.hourlyBucket(1797208200000L))
        // One hour later the bucket (and so the URL) changes.
        assertEquals("2026121401", H5Pages.hourlyBucket(1797208200000L + 3600000L))
    }

    @Test
    fun withHourlyBucket_appendsOnce() {
        assertEquals(
            "https://example.com/p.html?t=2026121400",
            H5Pages.withHourlyBucket("https://example.com/p.html", "2026121400"),
        )
        assertEquals(
            "https://example.com/p.html?app=native&t=2026121400",
            H5Pages.withHourlyBucket("https://example.com/p.html?app=native", "2026121400"),
        )
        // Already bucketed URLs are left untouched (no duplicate t=).
        assertEquals(
            "https://example.com/p.html?t=2026121300",
            H5Pages.withHourlyBucket("https://example.com/p.html?t=2026121300", "2026121400"),
        )
    }

    @Test
    fun defaultUrlFor_carriesTenDigitBucket() {
        val url = H5Pages.urlFor("greedy-girl")
        assertTrue(url, Regex("&t=\\d{10}$").containsMatchIn(url))
    }

    // Live fix (2026-12-16): before the server live/native.json
    // refresh lands, the bucket falls back to the hourly bucket, so
    // URLs keep working offline exactly as before.
    @Test
    fun liveBucket_fallsBackToHourlyBeforeRefresh() {
        if (H5Pages.liveVersion == null) {
            assertTrue(Regex("^\\d{10}$").matches(H5Pages.liveBucket()))
        }
    }
}
