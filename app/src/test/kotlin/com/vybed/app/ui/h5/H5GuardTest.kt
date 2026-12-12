package com.vybed.app.ui.h5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the H5 WebView guard — the Weekly Rewards
 * raw-JSON bug must never reach the screen: no API URL loads in the
 * WebView, no JSON error body renders as a page.
 */
class H5GuardTest {

    // ---- API URLs are blocked ----

    @Test
    fun apiUrl_workerHost_blocked() {
        assertTrue(H5Guard.isApiUrl("https://darkvibex-api.example.workers.dev/api/family/weekly"))
        assertTrue(H5Guard.isApiUrl("https://vybed-api.foo.workers.dev/api/rewards/weekly-signin"))
        assertTrue(H5Guard.isApiUrl("https://something.workers.dev/some-page"))
    }

    @Test
    fun apiUrl_apiPath_blocked() {
        assertTrue(H5Guard.isApiUrl("https://example.com/api/family/weekly"))
        assertTrue(H5Guard.isApiUrl("https://example.com/api"))
        assertTrue(H5Guard.isApiUrl("https://example.com/API/rewards"))
    }

    @Test
    fun apiUrl_apiSubdomain_blocked() {
        assertTrue(H5Guard.isApiUrl("https://api.example.com/family/weekly"))
    }

    @Test
    fun apiUrl_unparseable_blocked() {
        assertTrue(H5Guard.isApiUrl("not a url at all ::"))
        assertTrue(H5Guard.isApiUrl(""))
    }

    // ---- Real H5 pages are allowed ----

    @Test
    fun h5PageUrl_allowed() {
        assertFalse(H5Guard.isApiUrl("https://example.com/vybed-h5/vip"))
        assertFalse(H5Guard.isApiUrl("https://example.com/vybed-h5/weekly-cp"))
        assertFalse(H5Guard.isApiUrl("https://example.com/vybed-h5"))
        assertFalse(H5Guard.isApiUrl("https://vybed.pages.dev/family-top.html"))
        assertFalse(H5Guard.isApiUrl("https://pub-123.r2.dev/family-home.html"))
    }

    // ---- JSON error bodies are detected ----

    @Test
    fun jsonError_forbidden_detected() {
        assertTrue(H5Guard.looksLikeJsonError("""{"ok":false,"error":"forbidden"}"""))
        assertTrue(H5Guard.looksLikeJsonError("""{ "ok": false, "error": "forbidden" }"""))
        assertTrue(H5Guard.looksLikeJsonError("""{"error":"not_found"}"""))
        assertTrue(H5Guard.looksLikeJsonError("""{"ok":false}"""))
    }

    @Test
    fun jsonError_healthyContent_notDetected() {
        assertFalse(H5Guard.looksLikeJsonError("""{"ok":true,"data":{}}"""))
        assertFalse(H5Guard.looksLikeJsonError("<html><body>Weekly rewards</body></html>"))
        assertFalse(H5Guard.looksLikeJsonError(""))
        assertFalse(H5Guard.looksLikeJsonError("   "))
        assertFalse(H5Guard.looksLikeJsonError("[1, 2, 3]"))
    }

    // ---- Auth header plumbing ----

    @Test
    fun authHeaders_noToken_appHeaderOnly() {
        // X-App-Id: native rides on every H5 request; no token means
        // no Authorization header, never a fake one.
        for (headers in listOf(
            H5Guard.h5AuthHeaders(null, null),
            H5Guard.h5AuthHeaders("", "device-1"),
            H5Guard.h5AuthHeaders("   ", "device-1"),
        )) {
            assertEquals("native", headers["X-App-Id"])
            assertFalse(headers.containsKey("Authorization"))
        }
    }

    @Test
    fun authHeaders_tokenAndDevice() {
        val headers = H5Guard.h5AuthHeaders("jwt-token", "device-1")
        assertEquals("Bearer jwt-token", headers["Authorization"])
        assertEquals("device-1", headers["x-device-id"])
    }

    @Test
    fun authHeaders_tokenOnly_noDeviceHeader() {
        val headers = H5Guard.h5AuthHeaders("jwt-token", null)
        assertEquals("Bearer jwt-token", headers["Authorization"])
        assertFalse(headers.containsKey("x-device-id"))
    }
}
