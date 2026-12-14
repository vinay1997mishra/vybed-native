package com.vybed.app.ui.h5

import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Mega Wheel H5 bridge protocol (2026-12-14) — pure parsing, no
 * Android classes, unit-tested. Same `window.a` channel and
 * `window.__dvxGameResult(...)` reply shape as Aviator (see
 * [AviatorBridgeLogic]): the backend body is spread at the top
 * level and also carried untouched in `data`, `req` is echoed so
 * the page can correlate, and `request_id` is echoed on spin.
 *
 * The page posts one JSON string through `window.a.postMessage(...)`:
 * `{req, action:'state'|'spin'|'my_spins'|'balance'|'open_recharge',
 *   amount?, request_id?}`.
 */

/** One parsed bridge message. [action] is normalised (see below). */
data class MegaWheelBridgeRequest(
    val action: String,
    /** Page correlation id (`req`), echoed in every reply. */
    val req: String = "",
    val amount: Long = 0L,
    val requestId: String = "",
)

/** `my-spins` / `mySpins` / `open-recharge` land on contract names. */
fun normalizeMegaWheelAction(raw: String?): String =
    when (raw?.trim()?.lowercase()?.replace('-', '_')) {
        "state" -> "state"
        "spin" -> "spin"
        "my_spins", "myspins" -> "my_spins"
        "balance" -> "balance"
        "open_recharge", "openrecharge", "recharge" -> "open_recharge"
        else -> ""
    }

/** Parse one `window.a.postMessage` JSON string; null = no action. */
fun parseMegaWheelBridgeRequest(json: String): MegaWheelBridgeRequest? {
    val action = normalizeMegaWheelAction(jsonStringField(json, "action"))
    if (action.isEmpty()) return null
    return MegaWheelBridgeRequest(
        action = action,
        req = jsonStringField(json, "req").orEmpty().trim(),
        amount = jsonLongField(json, "amount"),
        requestId = (jsonStringField(json, "request_id")
            ?: jsonStringField(json, "requestId")).orEmpty().trim(),
    )
}

/** `open_recharge` answer: the sheet is opening, nothing to confirm. */
fun megawheelOpenRechargeJson(req: String = ""): String = buildJsonObject {
    put("ok", true)
    put("action", "open_recharge")
    if (req.isNotBlank()) put("req", req)
}.toString()
