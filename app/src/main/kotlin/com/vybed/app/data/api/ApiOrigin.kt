package com.vybed.app.data.api

import com.vybed.app.data.decodeBase64

/**
 * API origin handling (Phase 1, Part B, restored ready-only in the
 * Phase 8 follow-up — LiveSocket needs it for its WebSocket origin).
 *
 * The backend address never appears as a readable URL anywhere in the
 * app — not even as one encoded string. It is stored as several small
 * fragments that are joined and decoded only at runtime, so no single
 * piece of the code holds the full address. This is the same approach
 * as the Flutter app. Since 2026-12-12 this app has its OWN
 * separate backend (per-app isolation): the fragments below decode
 * to that backend only, never another app's.
 *
 * Restored from `parked-backend/data/api/ApiOrigin.kt` with ONE
 * change: the parked `decodeHidden` used `java.util.Base64`, which
 * needs API 26 (minSdk is 24). This one uses the hand-written pure
 * decoder from `data/AssetUrls.kt` ([decodeBase64]), the same decoder
 * the SVGA asset base uses.
 *
 * Pure Kotlin (no Android dependency) so the decode logic is unit
 * testable on the JVM. The decoded origin must never be written to a
 * log, a report, a comment, or any other file — only these fragments.
 */
object ApiOrigin {

    /**
     * Fragments of the backend API address.
     */
    val apiOriginFragments: List<String> = listOf(
        "aHR0cHM6Ly9uYXRp",
        "dmUtYXBpLWlvb292",
        "eTVlN3EtdWMuYS5y",
        "dW4uYXBw",
    )

    /**
     * Joins the fragments and Base64-decodes them into the origin.
     * Mirrors Dart `decodeHidden()`.
     */
    fun decodeHidden(fragments: List<String>): String {
        val bytes = decodeBase64(fragments.joinToString(""))
        return String(bytes, Charsets.UTF_8)
    }

    /** The backend origin, decoded at runtime from [apiOriginFragments]. */
    val origin: String get() = decodeHidden(apiOriginFragments)

    /**
     * Converts an `https://`/`http://` origin to its WebSocket
     * equivalent (`wss://`/`ws://`) for [com.vybed.app.data.live.LiveSocket].
     * Mirrors the Dart live-socket conversion.
     */
    /**
     * Backend file URL for a stored key (DP / frame / bubble asset):
     * private user keys go through /api/user-files, everything else
     * through /api/files — same rule as the Flutter fileUrl. Returns
     * the key itself when it is already an http(s) URL, "" when blank.
     */
    fun fileUrlForKey(key: String?, origin: String = this.origin): String {
        val clean = key?.trim().orEmpty()
        if (clean.isEmpty()) return ""
        if (clean.startsWith("http://") || clean.startsWith("https://")) return clean
        val encoded = clean.split("/").joinToString("/") {
            java.net.URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val route = if (PRIVATE_USER_KEY.matches(clean)) "user-files" else "files"
        return origin.trimEnd('/') + "/api/" + route + "?key=" + encoded
    }

    private val PRIVATE_USER_KEY =
        Regex("^users/[^/]+/(id-number|dp|sms|misc)/[^/]+$")

    fun toWebSocketOrigin(origin: String): String = when {
        origin.startsWith("https://") -> origin.replaceFirst("https://", "wss://")
        origin.startsWith("http://") -> origin.replaceFirst("http://", "ws://")
        else -> origin
    }
}
