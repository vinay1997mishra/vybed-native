package com.vybed.app.ui.h5

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests for [H5Guard.appendAuthToken] — the Weekly Rewards token
 * fix (Mr. Wrong, 2026-12-08, item 7): the session token must reach
 * the H5 URL URL-encoded, and a literal placeholder must NEVER
 * reach a URL (the Flutter bug: a placeholder token was sent, the
 * Worker verify failed with 403, and the WebView showed raw JSON).
 *
 * The placeholder strings below appear ONLY as rejected test inputs
 * — never as values that may be sent.
 */
class H5TokenUrlTest {

    // ---- Real tokens are URL-encoded ----

    @Test
    fun realToken_specialChars_encoded() {
        assertEquals(
            "https://example.com/vybed-h5/weekly?token=a%20b%2Bc%2Fd%3D",
            H5Guard.appendAuthToken("https://example.com/vybed-h5/weekly", "a b+c/d="),
        )
    }

    @Test
    fun realToken_noRawSpecials() {
        val result = H5Guard.appendAuthToken(
            "https://example.com/vybed-h5/weekly",
            "a b+c/d=",
        )!!
        assertFalse(result.contains("a b+c/d="))
        assertFalse(result.contains(" "))
        assertTrue(result.contains("token=a%20b%2Bc%2Fd%3D"))
    }

    @Test
    fun realToken_jwtLike_encoded() {
        val result = H5Guard.appendAuthToken(
            "https://example.com/vybed-h5/weekly",
            "eyJhbGciOiJIUzI1NiJ9.eyJ1aWQiOiI1In0.sig==",
        )!!
        assertFalse(result.contains("=="))
        assertTrue(result.contains("token=eyJhbGciOiJIUzI1NiJ9.eyJ1aWQiOiI1In0.sig%3D%3D"))
    }

    // ---- `?` vs `&` joining, other params untouched ----

    @Test
    fun realToken_noQuery_questionMark() {
        assertEquals(
            "https://example.com/vybed-h5/weekly?token=jwt-abc",
            H5Guard.appendAuthToken("https://example.com/vybed-h5/weekly", "jwt-abc"),
        )
    }

    @Test
    fun realToken_withQuery_ampersand() {
        assertEquals(
            "https://example.com/vybed-h5/weekly?room=5&token=jwt-abc",
            H5Guard.appendAuthToken("https://example.com/vybed-h5/weekly?room=5", "jwt-abc"),
        )
    }

    @Test
    fun realToken_otherParamsUntouched() {
        assertEquals(
            "https://example.com/p?a=1&b=hello%20world&token=xyz",
            H5Guard.appendAuthToken("https://example.com/p?a=1&b=hello%20world", "xyz"),
        )
    }

    @Test
    fun realToken_fragmentStaysLast() {
        assertEquals(
            "https://example.com/p?room=5&token=t#top",
            H5Guard.appendAuthToken("https://example.com/p?room=5#top", "t"),
        )
    }

    // ---- An existing token= is replaced, never doubled ----

    @Test
    fun existingToken_replacedInPlace_singleTokenParam() {
        val result = H5Guard.appendAuthToken(
            "https://example.com/p?token=old123&room=5",
            "new456",
        )!!
        assertEquals("https://example.com/p?token=new456&room=5", result)
        assertEquals(1, result.split("token=").size - 1)
        assertFalse(result.contains("old123"))
    }

    @Test
    fun existingToken_onlyParam_replaced() {
        assertEquals(
            "https://example.com/p?token=new",
            H5Guard.appendAuthToken("https://example.com/p?token=old", "new"),
        )
    }

    @Test
    fun existingToken_firstParam_replaced_restKept() {
        assertEquals(
            "https://example.com/p?token=n&a=1&b=2",
            H5Guard.appendAuthToken("https://example.com/p?token=o&a=1&b=2", "n"),
        )
    }

    // ---- Blank tokens -> null ----

    @Test
    fun blankToken_null() {
        assertNull(H5Guard.appendAuthToken("https://example.com/p", null))
        assertNull(H5Guard.appendAuthToken("https://example.com/p", ""))
        assertNull(H5Guard.appendAuthToken("https://example.com/p", "   "))
    }

    @Test
    fun blankUrl_null() {
        assertNull(H5Guard.appendAuthToken("", "abc"))
        assertNull(H5Guard.appendAuthToken("   ", "abc"))
    }

    // ---- Placeholder tokens -> null (never sent) ----

    @Test
    fun placeholder_redacted_null() {
        val url = "https://example.com/p"
        assertNull(H5Guard.appendAuthToken(url, "<redacted>"))
        assertNull(H5Guard.appendAuthToken(url, "redacted"))
        assertNull(H5Guard.appendAuthToken(url, "REDACTED"))
        assertNull(H5Guard.appendAuthToken(url, "<REDACTED>"))
        assertNull(H5Guard.appendAuthToken(url, "  <redacted>  "))
    }

    @Test
    fun placeholder_token_null() {
        val url = "https://example.com/p"
        assertNull(H5Guard.appendAuthToken(url, "token"))
        assertNull(H5Guard.appendAuthToken(url, "TOKEN"))
        assertNull(H5Guard.appendAuthToken(url, "<token>"))
    }

    @Test
    fun placeholder_nullUndefined_null() {
        val url = "https://example.com/p"
        assertNull(H5Guard.appendAuthToken(url, "null"))
        assertNull(H5Guard.appendAuthToken(url, "NULL"))
        assertNull(H5Guard.appendAuthToken(url, "<null>"))
        assertNull(H5Guard.appendAuthToken(url, "undefined"))
        assertNull(H5Guard.appendAuthToken(url, "Undefined"))
        assertNull(H5Guard.appendAuthToken(url, "<undefined>"))
    }

    @Test
    fun placeholder_doesNotReplaceExistingToken() {
        // A placeholder must not wipe / replace a token already in
        // the URL either — null means "load without a token".
        assertNull(
            H5Guard.appendAuthToken("https://example.com/p?token=real", "<redacted>"),
        )
    }
}
