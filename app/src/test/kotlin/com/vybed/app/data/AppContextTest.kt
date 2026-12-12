package com.vybed.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Per-app isolation: this build is always `native`, fail-closed. */
class AppContextTest {

    @Test
    fun identityAndFlags() {
        assertEquals("native", AppContext.APP_ID)
        assertEquals("X-App-Id", AppContext.HEADER_NAME)
        assertFalse(AppContext.MONEY_ENABLED)
        assertTrue(AppContext.BACKEND_LOGIN_ENABLED)
        assertEquals(9_000_000L, AppContext.COINS_PER_USD)
        assertTrue(AppContext.isValidCoinScale(9_000_000L))
        assertTrue(AppContext.isValidCoinScale(null))
        assertFalse(AppContext.isValidCoinScale(8_000_000L))
        assertFalse(AppContext.isValidCoinScale(50_000L))
        assertEquals(3_000_000L, AppContext.OFFER_LUDO_TOKENS)
        assertEquals(3_000_000L, AppContext.OFFER_COINS)
        assertEquals("0.20", AppContext.OFFER_PRICE_USD)
    }

    @Test
    fun appParamParsing() {
        assertEquals("native", AppContext.appParam("https://x.test/p.html?app=native"))
        assertEquals("vybed", AppContext.appParam("https://x.test/p.html?a=1&app=vybed#top"))
        assertNull(AppContext.appParam("https://x.test/p.html"))
        assertNull(AppContext.appParam("https://x.test/p.html?a=1"))
        assertTrue(AppContext.hasValidAppParam("https://x.test/p.html?app=native"))
        assertFalse(AppContext.hasValidAppParam("https://x.test/p.html?app=tinni"))
        assertFalse(AppContext.hasValidAppParam("https://x.test/p.html"))
    }

    @Test
    fun withNativeAppParam_forcesNative() {
        assertEquals(
            "https://x.test/p.html?app=native",
            AppContext.withNativeAppParam("https://x.test/p.html"),
        )
        assertEquals(
            "https://x.test/p.html?event=a&app=native&name=b#frag",
            AppContext.withNativeAppParam("https://x.test/p.html?event=a&app=vybed&name=b#frag"),
        )
        assertEquals(
            "https://x.test/p.html?a=1&app=native",
            AppContext.withNativeAppParam("https://x.test/p.html?a=1"),
        )
        // Already native: unchanged, exactly one app param.
        val url = "https://x.test/p.html?app=native&api=z"
        assertEquals(url, AppContext.withNativeAppParam(url))
    }

    @Test
    fun sharedH5_missingOrOtherApp_blocked() {
        val base = "https://storage.googleapis.com/darkvibex-h5/ludo-lobby.html"
        assertTrue(AppContext.shouldBlockH5Navigation(base))
        assertTrue(AppContext.shouldBlockH5Navigation("$base?app=vybed"))
        assertTrue(AppContext.shouldBlockH5Navigation("$base?app="))
        assertFalse(AppContext.shouldBlockH5Navigation("$base?app=native"))
        assertFalse(AppContext.shouldBlockH5Navigation("https://example.com/page.html"))
    }

    @Test
    fun moneyPaths() {
        assertTrue(MoneyRequestGuard.isMoneyPath("/api/gifts/send"))
        assertTrue(MoneyRequestGuard.isMoneyPath("/api/wallet/role-coins/transfer"))
        assertTrue(MoneyRequestGuard.isMoneyPath("/api/games/fruit-party/bet"))
        assertTrue(MoneyRequestGuard.isMoneyPath("/api/ludo/offer/purchase"))
        assertFalse(MoneyRequestGuard.isMoneyPath("/api/rooms"))
        assertFalse(MoneyRequestGuard.isMoneyPath("/api/social/follow"))
    }

    @Test
    fun idempotencyKey_addedOnlyWhenAbsent() {
        assertEquals(
            "{\"idempotency_key\":\"k1\",\"coins\":5}",
            MoneyRequestGuard.ensureIdempotencyKey("{\"coins\":5}", "k1"),
        )
        assertEquals(
            "{\"idempotency_key\":\"k1\"}",
            MoneyRequestGuard.ensureIdempotencyKey("{}", "k1"),
        )
        val existing = "{\"idempotency_key\":\"old\",\"coins\":5}"
        assertEquals(existing, MoneyRequestGuard.ensureIdempotencyKey(existing, "k1"))
        assertNull(MoneyRequestGuard.ensureIdempotencyKey("not json", "k1"))
        assertNull(MoneyRequestGuard.ensureIdempotencyKey("[1,2]", "k1"))
    }
}
