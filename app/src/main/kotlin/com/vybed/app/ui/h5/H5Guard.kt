package com.vybed.app.ui.h5

import com.vybed.app.data.AppContext
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * H5 WebView guard — pure logic, no Android classes (unit-testable).
 *
 * The Flutter bug (Mr. Wrong, 2026-12-08): the Weekly Rewards page
 * showed a raw JSON error (`{"ok":false,"error":"forbidden"}`) with a
 * "Pretty print" checkbox — the WebView had loaded a raw API URL
 * without auth, and the browser rendered the JSON body as a page.
 * The native app must never do that:
 *
 * 1. An API URL is NEVER a page — [isApiUrl] blocks it before the
 *    WebView loads it, and the screen shows a proper error UI.
 * 2. A page that IS raw JSON (e.g. an error body served with HTTP
 *    200) is never shown as content — [looksLikeJsonError] detects
 *    it and the screen shows a proper error UI instead.
 * 3. When the backend connects, H5 requests carry auth — see
 *    [h5AuthHeaders]. Until then the map is empty and nothing is
 *    sent (LOCAL ONLY — no backend yet).
 * 4. A session token NEVER goes into a URL as a literal placeholder:
 *    [appendAuthToken] URL-encodes a real token into `?token=` /
 *    `&token=` and refuses blank / placeholder tokens outright
 *    (the Flutter Weekly Rewards bug: a literal placeholder string
 *    was sent as the token, the Worker verify failed with 403, and
 *    the WebView showed the raw JSON error).
 */
object H5Guard {

    /**
     * True when [url] is an API address, not an H5 page — never load
     * it in the WebView. Blocked: the backend API host
     * (any `*.workers.dev` host, any `api.*` host)
     * and any `/api` path. Real H5 pages (R2 page URLs) and the
     * local `example.com` placeholders are NOT blocked.
     */
    fun isApiUrl(url: String): Boolean {
        val parsed = runCatching { URI(url.trim()) }.getOrNull() ?: return true
        val scheme = parsed.scheme?.lowercase().orEmpty()
        if (scheme == "about" || url.trim() == "about:blank") return false
        if (scheme != "http" && scheme != "https") return true
        val host = parsed.host?.lowercase().orEmpty()
        if (host.isEmpty()) return true
        if (host.contains("darkvibex-api")) return true
        if (host.endsWith(".workers.dev")) return true
        if (host.endsWith(".run.app")) return true
        if (host == "api" || host.startsWith("api.")) return true
        val path = parsed.path?.lowercase().orEmpty()
        if (path == "/api" || path.startsWith("/api/")) return true
        return false
    }

    /**
     * True when page body text looks like a raw JSON error response
     * (`{"ok":false,"error":"forbidden"}`) instead of page content.
     * The WebView must never render this — show the error UI.
     * A healthy JSON payload (`{"ok":true,...}`) is NOT an error.
     */
    fun looksLikeJsonError(bodyText: String): Boolean {
        val text = bodyText.trim()
        if (!text.startsWith("{")) return false
        if (Regex("\"ok\"\\s*:\\s*false").containsMatchIn(text)) return true
        if (Regex("\"error\"\\s*:").containsMatchIn(text)) return true
        return false
    }

    /**
     * Auth headers for an H5 WebView request — ready plumbing for
     * the backend connect (TODO-connect: the caller passes the real
     * session token + device id from AppState once the backend is
     * wired; until then both are null/blank and this returns an
     * only the app header is sent). Never hardcode a token here.
     * Mirrors the ApiClient interceptor (`Authorization: Bearer <JWT>`
     * + `x-device-id`).
     */
    fun h5AuthHeaders(sessionToken: String?, deviceId: String?): Map<String, String> {
        val headers = mutableMapOf(AppContext.HEADER_NAME to AppContext.APP_ID)
        val token = sessionToken?.trim().orEmpty()
        if (token.isEmpty()) return headers
        headers["Authorization"] = "Bearer $token"
        val device = deviceId?.trim().orEmpty()
        if (device.isNotEmpty()) headers["x-device-id"] = device
        return headers
    }

    /**
     * Appends a session token to an H5 page URL as a `token` query
     * param — the Weekly Rewards fix (Mr. Wrong, 2026-12-08, item 7).
     *
     * Rules (all pure JVM — `java.net.URLEncoder`, no Android class):
     * - the token is URL-encoded (`a b+c/d=` -> `a%20b%2Bc%2Fd%3D`,
     *   space as `%20`, never raw) so the Worker receives the exact
     *   token and verify cannot fail on a special character;
     * - no query yet -> `?token=<encoded>`; a query exists ->
     *   `&token=<encoded>`; a `#fragment` stays at the end, after
     *   the token; every other param is left byte-for-byte alone;
     * - a `token=` param that is already there is REPLACED in place
     *   (never a second `token=` — the URL carries exactly one);
     * - returns null (and the caller must load the URL WITHOUT a
     *   token, never with a fake one) when the token is blank, or a
     *   placeholder: `redacted`, `token`, `null`, `undefined` —
     *   case-insensitive, with or without angle brackets. A literal
     *   placeholder must NEVER reach a URL — that was the Flutter
     *   bug: the Worker verify failed (403) and the WebView showed
     *   raw JSON.
     *
     * TODO-connect: the coordinator passes the real session token
     * from AppState at connect time; until then callers pass null
     * and get null back (LOCAL ONLY — no backend yet).
     */
    fun appendAuthToken(url: String, token: String?): String? {
        val clean = token?.trim().orEmpty()
        if (clean.isEmpty() || isPlaceholderToken(clean)) return null
        if (url.isBlank()) return null
        val encoded = URLEncoder.encode(clean, StandardCharsets.UTF_8)
            .replace("+", "%20")
        // The token goes before any `#fragment`, never after it.
        val hashIndex = url.indexOf('#')
        val beforeFragment = if (hashIndex >= 0) url.substring(0, hashIndex) else url
        val fragment = if (hashIndex >= 0) url.substring(hashIndex) else ""
        val queryIndex = beforeFragment.indexOf('?')
        if (queryIndex < 0) return "$beforeFragment?token=$encoded$fragment"
        val base = beforeFragment.substring(0, queryIndex)
        val query = beforeFragment.substring(queryIndex + 1)
        val parts = query.split('&').filter { it.isNotEmpty() }
        val hasToken = parts.any { isTokenParam(it) }
        val newParts = if (hasToken) {
            parts.map { part -> if (isTokenParam(part)) "token=$encoded" else part }
        } else {
            parts + "token=$encoded"
        }
        return "$base?${newParts.joinToString("&")}$fragment"
    }

    /** True when a `key[=value]` query part is the `token` param. */
    private fun isTokenParam(part: String): Boolean =
        part.substringBefore('=').equals("token", ignoreCase = true)

    /**
     * True for placeholder tokens that must never be sent: `redacted`,
     * `token`, `null`, `undefined` — case-insensitive, angle brackets
     * stripped (the bracketed form counts too).
     */
    private fun isPlaceholderToken(token: String): Boolean {
        val stripped = token.trim().removePrefix("<").removeSuffix(">").trim().lowercase()
        return stripped in setOf("redacted", "token", "null", "undefined")
    }
}
