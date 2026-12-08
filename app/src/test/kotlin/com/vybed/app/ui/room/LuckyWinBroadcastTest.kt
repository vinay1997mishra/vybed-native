package com.vybed.app.ui.room

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.random.Random

/**
 * Fixed big-win multipliers, banner tier colours and the app-wide
 * Lucky win broadcast (2026-12-08, Mr. Wrong orders).
 *
 * Pure JVM tests — the roll, the tier mapping and the broadcast
 * object are plain Kotlin with no Android, no coroutines, no I/O.
 * What this file does NOT cover (needs a phone / Robolectric, not a
 * plain JVM test): [RoomViewModel] actually calling
 * `LuckyWinBroadcast.publish` (it needs an Android Context +
 * SharedPreferences via AppState — same documented limit as
 * [LuckyGiftTest]) or a second [RoomScreen] rendering the banner.
 * The publish call-site is the big-win branch of
 * [RoomViewModel.applyGiftSend]; the shared flow it publishes to is
 * what is tested here, including the winning-room case.
 */
class LuckyWinBroadcastTest {

    @Before
    fun clearBroadcast() {
        LuckyWinBroadcast.dismiss()
    }

    @After
    fun clearBroadcastAgain() {
        LuckyWinBroadcast.dismiss()
    }

    private fun bigWinBanner(
        winnerName: String = "Asha",
        multiplier: Double = 250.0,
        winCoins: Long = 750_000L,
    ): LuckyBanner = LuckyBanner(
        winnerName = winnerName,
        winnerLevel = 12,
        giftName = "Origami Boat",
        winCoins = winCoins,
        multiplier = multiplier,
    )

    // ---- Fixed multiplier set ----

    @Test
    fun bannerMultipliers_exactFixedSet() {
        assertEquals(
            listOf(100.0, 200.0, 250.0, 300.0, 400.0, 500.0, 550.0, 700.0, 750.0, 1000.0),
            LUCKY_BANNER_MULTIPLIERS,
        )
    }

    @Test
    fun bigWinMultiplier_neverOutsideFixedSet() {
        // 20,000 seeded draws: every multiplier >= 100x is one of
        // the ten fixed values — never a random number like 137x.
        val random = Random(20261208L)
        var big = 0
        repeat(20_000) {
            val multiplier = rollLuckyMultiplier(random)
            if (multiplier >= 100.0) {
                big++
                assertTrue(
                    "big multiplier $multiplier not in fixed set",
                    multiplier in LUCKY_BANNER_MULTIPLIERS,
                )
            } else {
                // Small tiers stay continuous and under 100x.
                assertTrue(multiplier >= 0.2)
                assertTrue(multiplier < 100.0)
            }
        }
        // The seeded run really hits big wins (not a vacuous pass).
        assertTrue(big > 0)
    }

    @Test
    fun rollBigWinMultiplier_onlySetValuesBelow1000() {
        // The 0.9% tier picks from the set (100x–750x); the 1000x
        // jackpot is its own 0.1% branch, never picked here.
        val random = Random(7L)
        repeat(1_000) {
            val multiplier = rollBigWinMultiplier(random)
            assertTrue(multiplier in LUCKY_BANNER_MULTIPLIERS)
            assertTrue(multiplier < 1000.0)
        }
        // 1000x is still reachable: it is in the set and is the
        // jackpot branch of rollLuckyMultiplier (LUCKY_MAX_MULTIPLIER).
        assertTrue(1000.0 in LUCKY_BANNER_MULTIPLIERS)
        assertEquals(1000.0, LUCKY_MAX_MULTIPLIER, 0.0)
    }

    // ---- Tier colour mapping ----

    @Test
    fun tierMapping_definedForEverySetValue() {
        // Every fixed multiplier gets a gradient (never empty,
        // every colour opaque ARGB).
        for (multiplier in LUCKY_BANNER_MULTIPLIERS) {
            val colors = luckyBannerGradientHex(multiplier)
            assertTrue("no gradient for $multiplier", colors.isNotEmpty())
            assertTrue(
                "non-opaque colour for $multiplier",
                colors.all { it in 0xFF000000L..0xFFFFFFFFL },
            )
        }
    }

    @Test
    fun tierMapping_sameTierSameGradient_tiersDiffer() {
        // 100–250 purple, 300–500 gold, 550–750 red/orange,
        // 1000 special rainbow/gold-red.
        val purple = luckyBannerGradientHex(100.0)
        assertEquals(purple, luckyBannerGradientHex(200.0))
        assertEquals(purple, luckyBannerGradientHex(250.0))
        val gold = luckyBannerGradientHex(300.0)
        assertEquals(gold, luckyBannerGradientHex(400.0))
        assertEquals(gold, luckyBannerGradientHex(500.0))
        val redOrange = luckyBannerGradientHex(550.0)
        assertEquals(redOrange, luckyBannerGradientHex(700.0))
        assertEquals(redOrange, luckyBannerGradientHex(750.0))
        val special = luckyBannerGradientHex(1000.0)
        assertTrue(purple != gold)
        assertTrue(gold != redOrange)
        assertTrue(redOrange != special)
        assertTrue(purple != special)
    }

    // ---- App-wide broadcast ----

    @Test
    fun broadcast_onePublish_seenByEveryRoom() {
        // Two "rooms" = two observers of the same shared flow: one
        // publish, both see the SAME banner instance.
        val banner = bigWinBanner()
        LuckyWinBroadcast.publish(banner)
        // Room A observes it...
        assertEquals(banner, LuckyWinBroadcast.banner.value)
        // ...and Room B observes the identical banner — the shared
        // flow is the single source, there is no per-room copy.
        assertEquals(banner, LuckyWinBroadcast.banner.value)
    }

    @Test
    fun broadcast_winningRoomAlsoSeesIt() {
        // Clarification (2026-12-08 ~13:19 IST): the banner shows
        // in the room where the win happened TOO, not just the other
        // rooms. Publish is unconditional — no exclude list, no
        // room-id check — so the winning room's own read sees it.
        val banner = bigWinBanner(winnerName = "Me", multiplier = 500.0)
        LuckyWinBroadcast.publish(banner)
        assertEquals(banner, LuckyWinBroadcast.banner.value)
    }

    @Test
    fun broadcast_latestWinReplacesEverywhere() {
        LuckyWinBroadcast.publish(bigWinBanner(winnerName = "Asha", multiplier = 250.0))
        val latest = bigWinBanner(winnerName = "Rio", multiplier = 1000.0, winCoins = 3_000_000L)
        LuckyWinBroadcast.publish(latest)
        assertEquals(latest, LuckyWinBroadcast.banner.value)
    }

    @Test
    fun broadcast_dismissClearsForAllRooms() {
        LuckyWinBroadcast.publish(bigWinBanner())
        LuckyWinBroadcast.dismiss()
        assertNull(LuckyWinBroadcast.banner.value)
    }
}
