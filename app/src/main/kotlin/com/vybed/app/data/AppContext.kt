package com.vybed.app.data

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Per-app identity + fail-closed flags (2026-12-12).
 *
 * This build is its OWN app: every API request carries
 * `X-App-Id: native`, every H5 page loads with `?app=native`, and
 * every WebSocket connects with `?app=native`. Data of another app
 * must never appear here, and this app's data must never leak into
 * another app — the app id is a build constant, never taken from a
 * URL, a server response, or user input.
 *
 * Backend login is ON (2026-12-12 connect order): Google sign-in
 * goes through this app's own backend and a failed server login
 * signs nobody in. Money stays OFF (fail-closed) until its own
 * blockers clear (Play product, data home, session secret): the
 * offer bridge answers "unavailable" honestly and nothing is
 * ever credited locally.
 */
object AppContext {
    const val APP_ID: String = "native"
    const val HEADER_NAME: String = "X-App-Id"

    /** Money movement through the backend: OFF, fail-closed. */
    const val MONEY_ENABLED: Boolean = false

    /** Backend session login: ON — real Google flow, no placeholder. */
    const val BACKEND_LOGIN_ENABLED: Boolean = true

    /**
     * Coin scale FINAL (2026-12-12): $1 = 9,000,000 coins for THIS
     * app only. Another app's scale must never be used, mixed or
     * converted here; the server enforces the same lock.
     */
    const val COINS_PER_USD: Long = 9_000_000L

    /** True only for this app's exact final scale (or no claim). */
    fun isValidCoinScale(claimed: Long?): Boolean =
        claimed == null || claimed == COINS_PER_USD

    // One-time offer (final amounts for this app): the server is the
    // only place that credits; the client never decides amounts.
    const val OFFER_PRODUCT_ID: String = "ludo_one_time_offer"
    const val OFFER_LUDO_TOKENS: Long = 3_000_000L
    const val OFFER_COINS: Long = 3_000_000L
    const val OFFER_PRICE_USD: String = "0.20"

    fun isValidAppId(value: String?): Boolean = value?.trim() == APP_ID

    /** The `app` query value of [url], URL-decoded, or null. */
    fun appParam(url: String): String? {
        val beforeFragment = url.substringBefore('#')
        val query = beforeFragment.substringAfter('?', "")
        if (query.isEmpty()) return null
        for (part in query.split('&')) {
            val key = part.substringBefore('=')
            if (key.equals("app", ignoreCase = true)) {
                val raw = part.substringAfter('=', "")
                return runCatching {
                    URLDecoder.decode(raw, StandardCharsets.UTF_8.name())
                }.getOrDefault(raw)
            }
        }
        return null
    }

    fun hasValidAppParam(url: String): Boolean = isValidAppId(appParam(url))

    /**
     * [url] with exactly one `app=native` param: an existing `app`
     * value (missing/invalid/other app) is replaced in place, a
     * missing one is appended, the fragment stays last, and every
     * other param is left byte-for-byte alone.
     */
    fun withNativeAppParam(url: String): String {
        if (url.isBlank()) return url
        val hashIndex = url.indexOf('#')
        val beforeFragment = if (hashIndex >= 0) url.substring(0, hashIndex) else url
        val fragment = if (hashIndex >= 0) url.substring(hashIndex) else ""
        val queryIndex = beforeFragment.indexOf('?')
        if (queryIndex < 0) return "$beforeFragment?app=$APP_ID$fragment"
        val base = beforeFragment.substring(0, queryIndex)
        val query = beforeFragment.substring(queryIndex + 1)
        val parts = query.split('&').filter { it.isNotEmpty() }
        val hasApp = parts.any {
            it.substringBefore('=').equals("app", ignoreCase = true)
        }
        val newParts = if (hasApp) {
            parts.map { part ->
                if (part.substringBefore('=').equals("app", ignoreCase = true)) {
                    "app=$APP_ID"
                } else {
                    part
                }
            }
        } else {
            parts + "app=$APP_ID"
        }
        return "$base?${newParts.joinToString("&")}$fragment"
    }

    /** Shared H5 bucket page (the pages that call the game API). */
    fun isSharedH5Url(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("https://storage.googleapis.com/darkvibex-h5/") ||
            lower.startsWith("http://storage.googleapis.com/darkvibex-h5/")
    }

    /**
     * A shared H5 page must never load (and therefore never make a
     * request) with a missing/invalid/other-app `?app=` — block the
     * navigation instead of letting it run in another app's context.
     */
    fun shouldBlockH5Navigation(url: String): Boolean =
        isSharedH5Url(url) && !hasValidAppParam(url)

    fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}

/**
 * Money-request idempotency safety net (pure, unit-testable).
 *
 * Money models already carry `idempotency_key`; this covers the
 * money POSTs whose models do not, so a retried money request can
 * never move money twice. A body that already has a key is returned
 * unchanged (retry of the same attempt reuses the same key).
 */
object MoneyRequestGuard {
    private val MONEY_PATH_FRAGMENTS = listOf(
        "/gifts/send", "/wallet/", "/transfer", "/withdraw",
        "/exchange", "/purchase", "/play/verify", "/bet",
        "/claim", "/spin", "/draw", "/ludo/offer",
        "/red-envelope", "/lucky-pouch", "/lucky-number",
        "/lucky-game", "/daily-reward", "/weekly-signin",
        "/claim-reward", "/convert",
    )

    fun isMoneyPath(path: String): Boolean {
        val lower = path.lowercase()
        return MONEY_PATH_FRAGMENTS.any { lower.contains(it) }
    }

    /**
     * [jsonBody] with `idempotency_key` added when absent; null when
     * the body is not a JSON object (uploads etc. are left alone).
     */
    fun ensureIdempotencyKey(jsonBody: String, key: String): String? {
        val trimmed = jsonBody.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
        if (trimmed.contains("\"idempotency_key\"")) return jsonBody
        val inner = trimmed.substring(1, trimmed.length - 1).trim()
        val field = "\"idempotency_key\":\"$key\""
        return if (inner.isEmpty()) "{$field}" else "{$field,$inner}"
    }
}
