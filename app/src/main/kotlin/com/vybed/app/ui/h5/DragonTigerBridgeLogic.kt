package com.vybed.app.ui.h5

import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Dragon Tiger H5 bridge protocol (2026-12-14) — pure parsing, no
 * Android classes, unit-tested. Same `window.a` channel and
 * `window.__dvxGameResult(...)` reply shape as Mega Wheel (see
 * [MegaWheelBridgeLogic]): the backend body is spread at the top
 * level and also carried untouched in `data`, `req` is echoed so
 * the page can correlate, and `request_id` is echoed on deal.
 *
 * The page posts one JSON string through `window.a.postMessage(...)`:
 * `{req, action:'state'|'deal'|'my_deals'|'balance'|'open_recharge',
 *   amount?, choice?, request_id?}`. Bets start at 5,000 coins;
 * [choice] is `dragon` / `tiger` / `tie`.
 */

/** One parsed bridge message. [action] is normalised (see below). */
data class DragonTigerBridgeRequest(
    val action: String,
    /** Page correlation id (`req`), echoed in every reply. */
    val req: String = "",
    val amount: Long = 0L,
    val choice: String = "",
    val requestId: String = "",
)

/** `my-deals` / `myDeals` / `open-recharge` land on contract names. */
fun normalizeDragonTigerAction(raw: String?): String =
    when (raw?.trim()?.lowercase()?.replace('-', '_')) {
        "state" -> "state"
        "deal" -> "deal"
        "my_deals", "mydeals" -> "my_deals"
        "balance" -> "balance"
        "open_recharge", "openrecharge", "recharge" -> "open_recharge"
        else -> ""
    }

/** Parse one `window.a.postMessage` JSON string; null = no action. */
fun parseDragonTigerBridgeRequest(json: String): DragonTigerBridgeRequest? {
    val action = normalizeDragonTigerAction(jsonStringField(json, "action"))
    if (action.isEmpty()) return null
    return DragonTigerBridgeRequest(
        action = action,
        req = jsonStringField(json, "req").orEmpty().trim(),
        amount = jsonLongField(json, "amount"),
        choice = jsonStringField(json, "choice").orEmpty().trim().lowercase(),
        requestId = (jsonStringField(json, "request_id")
            ?: jsonStringField(json, "requestId")).orEmpty().trim(),
    )
}

/** `open_recharge` answer: the sheet is opening, nothing to confirm. */
fun dragontigerOpenRechargeJson(req: String = ""): String = buildJsonObject {
    put("ok", true)
    put("action", "open_recharge")
    if (req.isNotBlank()) put("req", req)
}.toString()
