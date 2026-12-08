package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Treasury API models — READY-ONLY (Mr. Wrong, 2026-12-08).
 *
 * Shapes for the future Treasury transfer endpoint, so the backend
 * can be wired without changing the local Treasury state. NO live
 * call exists yet — [com.vybed.app.ui.room.TreasuryStore] moves coins
 * only in local state, and no function here makes a request. The
 * server route is not defined yet; the field names follow the
 * existing role-wallet transfer shapes in [ModelsWallet.kt]
 * (`RoleWalletCoinTransferRequest` / `RoleWalletTransferResponse`).
 */

// ---------------------------------------------------------------------------
// Treasury transfer — POST /api/treasury/transfer (route not defined yet)
// ---------------------------------------------------------------------------

/** Transfer direction: `send` = Treasury -> user wallet, `withdraw` = user wallet -> Treasury. */
@Serializable
enum class TreasuryTransferDirection {
    @SerialName("send")
    SEND,

    @SerialName("withdraw")
    WITHDRAW,
}

/**
 * Treasury transfer request: `{owner_user_id, user_id, direction,
 * coins, idempotency_key}`. The owner moves coins between the
 * Treasury (their central wallet) and one user's wallet. Money call:
 * fresh `idempotency_key` per attempt, like the role-wallet
 * transfers.
 */
@Serializable
data class TreasuryTransferRequest(
    @SerialName("owner_user_id")
    val ownerUserId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("direction")
    val direction: TreasuryTransferDirection,
    @SerialName("coins")
    val coins: Long,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * Treasury transfer response: `{ok, transfer_id,
 * treasury_balance, user_coin_balance, error}`. Balances are the
 * server-authoritative values after the move.
 */
@Serializable
data class TreasuryTransferResponse(
    @SerialName("ok")
    val ok: Boolean = false,
    @SerialName("transfer_id")
    val transferId: String? = null,
    @SerialName("treasury_balance")
    val treasuryBalance: Long? = null,
    @SerialName("user_coin_balance")
    val userCoinBalance: Long? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Diamond deduct — POST /api/treasury/diamond-deduct (route not defined yet)
// ---------------------------------------------------------------------------

/**
 * Diamond deduct request: `{owner_user_id, user_id, diamonds,
 * idempotency_key}`. The owner cuts diamonds from one user's
 * diamond balance. Coins are never touched. Money call: fresh
 * `idempotency_key` per attempt.
 */
@Serializable
data class TreasuryDiamondDeductRequest(
    @SerialName("owner_user_id")
    val ownerUserId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("diamonds")
    val diamonds: Long,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * Diamond deduct response: `{ok, transfer_id,
 * user_diamond_balance, error}`.
 */
@Serializable
data class TreasuryDiamondDeductResponse(
    @SerialName("ok")
    val ok: Boolean = false,
    @SerialName("transfer_id")
    val transferId: String? = null,
    @SerialName("user_diamond_balance")
    val userDiamondBalance: Long? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// VIP grant — POST /api/treasury/vip-grant (route not defined yet)
// ---------------------------------------------------------------------------

/**
 * VIP grant request: `{owner_user_id, user_id, vip_level,
 * idempotency_key}`. The owner sets one user's VIP level (0
 * removes VIP, 1..18 grants). Money call: fresh `idempotency_key`
 * per attempt.
 */
@Serializable
data class TreasuryVipGrantRequest(
    @SerialName("owner_user_id")
    val ownerUserId: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("vip_level")
    val vipLevel: Int,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * VIP grant response: `{ok, user_vip_level, error}`.
 */
@Serializable
data class TreasuryVipGrantResponse(
    @SerialName("ok")
    val ok: Boolean = false,
    @SerialName("user_vip_level")
    val userVipLevel: Int? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Treasury status + history — GET /api/treasury/status (route not defined yet)
// ---------------------------------------------------------------------------

/** One Treasury history row, newest first. */
@Serializable
data class TreasuryHistoryRow(
    @SerialName("user_id")
    val userId: String,
    @SerialName("direction")
    val direction: TreasuryTransferDirection,
    @SerialName("coins")
    val coins: Long,
    @SerialName("treasury_balance_after")
    val treasuryBalanceAfter: Long,
    @SerialName("created_at")
    val createdAtMillis: Long,
)

/**
 * Treasury status response: `{ok, treasury_balance, history}` —
 * the owner's central balance plus the transfer ledger, newest
 * first.
 */
@Serializable
data class TreasuryStatusResponse(
    @SerialName("ok")
    val ok: Boolean = false,
    @SerialName("treasury_balance")
    val treasuryBalance: Long? = null,
    @SerialName("history")
    val history: List<TreasuryHistoryRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)
