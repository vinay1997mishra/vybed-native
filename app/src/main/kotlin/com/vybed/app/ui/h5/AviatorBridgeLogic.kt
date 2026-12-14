package com.vybed.app.ui.h5

import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Aviator H5 bridge protocol (2026-12-13) — pure parsing / result
 * building, no Android classes, unit-tested.
 *
 * The page posts one JSON string through `window.a.postMessage(...)`:
 * `{req, action:'round'|'my_bets'|'history'|'bet'|'cashout'|'balance',
 *   amount?, request_id?, auto_cashout?}` — bet amounts come from the
 * server config in the round response (coins, from 5,000). `req` is
 * the page's correlation id and MUST come back in the reply, or the
 * page drops it (same pattern as the Greedy Girl page).
 *
 * The app answers through `window.__dvxGameResult({...})` with the
 * server body spread at the top level (so `result.round`,
 * `result.ok`, `result.error` read directly), plus `action` (the
 * action being answered), `data` (the untouched server body) and
 * the caller's `request_id` echoed back for correlation.
 */

/** One parsed bridge message. [action] is normalised (see below). */
data class AviatorBridgeRequest(
    val action: String,
    /** Page correlation id (`req`), echoed in every reply. */
    val req: String = "",
    val amount: Long = 0L,
    val requestId: String = "",
    val autoCashout: Double? = null,
    val key: String = "",
)

/** `my-bets` / `myBets` / `cash_out` all land on the contract names. */
fun normalizeAviatorAction(raw: String?): String =
    when (raw?.trim()?.lowercase()?.replace('-', '_')) {
        "round" -> "round"
        "my_bets", "mybets" -> "my_bets"
        "history" -> "history"
        "bet" -> "bet"
        "cashout", "cash_out" -> "cashout"
        "balance" -> "balance"
        else -> ""
    }

/** A `"key": 1.25` double field, or null when absent / not a number. */
fun jsonDoubleField(obj: String, key: String): Double? =
    Regex(
        "\"" + Regex.escape(key) + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)",
    ).find(obj)?.groupValues?.get(1)?.toDoubleOrNull()

/** Parse one `window.a.postMessage` JSON string; null = no action. */
fun parseAviatorBridgeRequest(json: String): AviatorBridgeRequest? {
    val action = normalizeAviatorAction(jsonStringField(json, "action"))
    if (action.isEmpty()) return null
    return AviatorBridgeRequest(
        action = action,
        req = jsonStringField(json, "req").orEmpty().trim(),
        amount = jsonLongField(json, "amount"),
        requestId = (jsonStringField(json, "request_id")
            ?: jsonStringField(json, "requestId")).orEmpty().trim(),
        autoCashout = jsonDoubleField(json, "auto_cashout")
            ?: jsonDoubleField(json, "autoCashout"),
        key = (jsonStringField(json, "key")
            ?: jsonStringField(json, "food_key")
            ?: jsonStringField(json, "foodKey")).orEmpty().trim(),
    )
}

/** True when the server body says `ok: true`. */
fun aviatorServerOk(server: JsonElement?): Boolean {
    val ok = (server as? JsonObject)?.get("ok") as? JsonPrimitive
    return ok?.content?.equals("true", ignoreCase = true) == true
}

/**
 * The `__dvxGameResult` payload for one action: server fields spread
 * + `action` + `data` + echoed `request_id`. A null [server] is the
 * transport-failure answer (`ok:false, error:'network'`) — never a
 * fake success.
 */
fun aviatorResultJson(
    action: String,
    requestId: String,
    server: JsonElement?,
    req: String = "",
): String = buildJsonObject {
    if (server is JsonObject) {
        for ((key, value) in server) put(key, value)
        if (!server.containsKey("round")) {
            val alias = server["state"] ?: server["current_round"]
            if (alias != null) put("round", alias)
        }
        if (!server.containsKey("ok") &&
            (server.containsKey("round") || server.containsKey("state") ||
                server.containsKey("current_round"))
        ) {
            put("ok", true)
        }
    }
    if (server == null) {
        put("ok", false)
        put("error", "network")
    } else if (server !is JsonObject) {
        put("ok", true)
    }
    put("action", action)
    if (req.isNotBlank()) put("req", req)
    if (server != null) put("data", server)
    if (requestId.isNotBlank()) put("request_id", requestId)
}.toString()

/** Client-side failure answer (no server call was made). */
fun aviatorErrorJson(
    action: String,
    requestId: String,
    error: String,
    req: String = "",
): String =
    buildJsonObject {
        put("ok", false)
        put("error", error)
        put("action", action)
        if (req.isNotBlank()) put("req", req)
        if (requestId.isNotBlank()) put("request_id", requestId)
    }.toString()

/** `balance` answer: the server-refreshed coin balance. */
fun aviatorBalanceJson(coins: Long, req: String = ""): String = buildJsonObject {
    put("ok", true)
    put("action", "balance")
    if (req.isNotBlank()) put("req", req)
    put("coins", coins)
    put("balance", coins)
    put("wallet_balance", coins)
    put("data", buildJsonObject {
        put("coins", coins)
        put("balance", coins)
    })
}.toString()
