package com.vybed.app.ui.h5

import java.net.URI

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
 */
object H5Guard {

    /**
     * True when [url] is an API address, not an H5 page — never load
     * it in the WebView. Blocked: the Worker/API host
     * (`darkvibex-api`, any `*.workers.dev` host, any `api.*` host)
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
     * empty map, so NO header is sent). Never hardcode a token here.
     * Mirrors the ApiClient interceptor (`Authorization: Bearer <JWT>`
     * + `x-device-id`).
     */
    fun h5AuthHeaders(sessionToken: String?, deviceId: String?): Map<String, String> {
        val token = sessionToken?.trim().orEmpty()
        if (token.isEmpty()) return emptyMap()
        val headers = mutableMapOf("Authorization" to "Bearer $token")
        val device = deviceId?.trim().orEmpty()
        if (device.isNotEmpty()) headers["x-device-id"] = device
        return headers
    }
}
