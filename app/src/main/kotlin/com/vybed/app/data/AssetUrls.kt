package com.vybed.app.data

/**
 * Asset-store base address + SVGA URL builder — Phase 8 follow-up (SVGA).
 *
 * Flutter parity: the Flutter app (`lib/core/hidden_url.dart`,
 * `kHiddenAssetBaseFragments`) stores the asset address as base64
 * fragments that are joined + decoded ONLY at runtime, so the address
 * never appears as readable text in the app. The R2 bucket is PRIVATE
 * (2026-12-03): assets load ONLY through the Worker at /assets/<secret>/...
 * — the same base feeds H5 pages, images, SVGA and videos there.
 *
 * This file mirrors that pattern EXACTLY — same fragments, same decode.
 * The decoded address is NEVER written out anywhere (code, comments,
 * logs, reports, tests). Only `buildAssetUrl` (pure, JVM-safe) is tested.
 *
 * The base64 decode below is hand-written pure Kotlin on purpose:
 * `java.util.Base64` needs API 26 (minSdk here is 24) and
 * `android.util.Base64` is a stub in JVM unit tests — this decoder works
 * in both.
 */

/** The asset-base fragments, copied verbatim from Flutter `hidden_url.dart`. */
private val ASSET_BASE_FRAGMENTS: List<String> = listOf(
    "aHR0cHM6Ly9kYXJr",
    "dmliZXgtYXBpLm1p",
    "c2hyYWppaTc5OTEu",
    "d29ya2Vycy5kZXYv",
    "YXNzZXRzLzk3OTMz",
    "MGI4M2ViMGRkNTY3",
    "NTUzZjk4YWNkNGMz",
    "N2Fh",
)

/** Standard base64 alphabet value, or -1 for padding/invalid. */
private fun base64Value(c: Char): Int = when (c) {
    in 'A'..'Z' -> c - 'A'
    in 'a'..'z' -> c - 'a' + 26
    in '0'..'9' -> c - '0' + 52
    '+' -> 62
    '/' -> 63
    else -> -1
}

/** Minimal standard-base64 decoder (handles `=` padding, ignores whitespace). */
internal fun decodeBase64(input: String): ByteArray {
    val clean = input.filter { it != '=' && !it.isWhitespace() }
    val out = ByteArray((clean.length * 6) / 8)
    var acc = 0
    var bits = 0
    var pos = 0
    for (c in clean) {
        val v = base64Value(c)
        require(v >= 0) { "Invalid base64 character: $c" }
        acc = (acc shl 6) or v
        bits += 6
        if (bits >= 8) {
            bits -= 8
            out[pos++] = ((acc shr bits) and 0xFF).toByte()
        }
    }
    return out.copyOf(pos)
}

/** Join + base64-decode fragments into the asset base (no trailing slash). */
internal fun decodeAssetBase(fragments: List<String>): String {
    val bytes = decodeBase64(fragments.joinToString(""))
    return String(bytes, Charsets.UTF_8).trimEnd('/')
}

/** The runtime asset base. Empty only if the fragments fail to decode. */
val assetBaseUrl: String
    get() = try {
        decodeAssetBase(ASSET_BASE_FRAGMENTS)
    } catch (_: Exception) {
        ""
    }

/**
 * Pure URL join: base + "/" + key, tolerating stray slashes on either side.
 * `key` is an R2 object key such as "gifts/svga/rose.svga".
 */
fun buildAssetUrl(base: String, key: String): String {
    val cleanBase = base.trimEnd('/')
    val cleanKey = key.trimStart('/')
    if (cleanBase.isEmpty() || cleanKey.isEmpty()) return ""
    return "$cleanBase/$cleanKey"
}

/**
 * Full SVGA file URL for a gift's [svgaKey] (Worker `gift_catalog.js`
 * `svga_key`, e.g. "gifts/svga/rose.svga"), or "" when the key is blank
 * or the asset base is not configured. The player loads this URL — no
 * API call, no auth header, no session: plain asset fetch, same as
 * Flutter's SVGA load.
 */
fun svgaUrlForKey(svgaKey: String): String {
    if (svgaKey.isBlank()) return ""
    return buildAssetUrl(assetBaseUrl, svgaKey.trim())
}

/**
 * Full MP4 file URL for a gift's [videoKey] (Worker `video_key`, e.g.
 * "gifts/video/rose.mp4"), or "" when the key is blank or the asset
 * base is not configured. Same asset base as [svgaUrlForKey] — plain
 * asset fetch, no API call: the same pattern Flutter uses
 * (`backend.fileUrl(videoKey)` → `VideoPlayerController.networkUrl`).
 */
fun videoUrlForKey(videoKey: String): String {
    if (videoKey.isBlank()) return ""
    return buildAssetUrl(assetBaseUrl, videoKey.trim())
}
