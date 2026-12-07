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
 * as the Flutter app (`lib/core/hidden_url.dart`:
 * `kHiddenApiOriginFragments` + `decodeHidden()`), with the SAME
 * fragments copied verbatim — the Kotlin app talks to the same Worker.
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
     * Copied verbatim from the Flutter app's `kHiddenApiOriginFragments`.
     */
    val apiOriginFragments: List<String> = listOf(
        "aHR0cHM6Ly9kYXJr",
        "dmliZXgtYXBpLm1p",
        "c2hyYWppaTc5OTEu",
        "d29ya2Vycy5kZXY=",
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
    fun toWebSocketOrigin(origin: String): String = when {
        origin.startsWith("https://") -> origin.replaceFirst("https://", "wss://")
        origin.startsWith("http://") -> origin.replaceFirst("http://", "ws://")
        else -> origin
    }
}
