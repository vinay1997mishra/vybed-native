package com.vybed.app.ui.room

import android.content.Context
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.splitTopLevelObjects
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owner Panel Treasury wallet (Mr. Wrong, 2026-12-08 — FINAL).
 *
 * "Owner panel me treasury bana ki kisi id wallet me coin bhej sake
 * aur nikal bhi sake" — the Treasury is the room owner's central
 * wallet:
 * - SEND: Treasury balance -> a user's wallet (ID + amount, Send).
 * - WITHDRAW: a user's wallet balance -> Treasury back.
 * - Every move is recorded in history (when, which ID, which
 *   direction, how many coins, Treasury balance after) — newest
 *   first, both in full and per user ([historyForUser]).
 * - Manage screen extras (same local ledger): DIAMOND_DEDUCT cuts
 *   a user's diamonds (coins untouched), VIP_GRANT sets a user's
 *   VIP level 0..18 (0 removes VIP) — both recorded in history
 *   with before/after values.
 *
 * DASHBOARD FLOW (Mr. Wrong, 2026-12-08 — FINAL, "jaise VybeD me
 * hai, waise hi"): Dashboard -> ID search -> open the user -> Manage
 * button. The dashboard ([TreasuryDashboard]) searches by internal
 * ID, opens the user card (DP, name, internal ID, wallet balance)
 * and offers Manage, which opens the full Manage screen
 * ([TreasuryManageScreen]) for that user — profile, wallet (the
 * Send/Withdraw form, [TreasurySheet]'s shared [TreasuryCoinsForm]),
 * gifts, rooms, messages, bans/blocks, settings. The search runs over the local
 * directory ([treasuryDirectory]): users with a local wallet balance,
 * users in history, remembered names, plus any known users the caller
 * passes in (room members, once the coordinator wires them). There is
 * no server yet, so an ID nobody local knows is "User not found" —
 * the backend search arrives when the backend connects.
 *
 * LOCAL SCOPE (honest split): coins move only in local state —
 * Treasury balance + per-user wallet balances in SharedPreferences
 * (same "vybed_local" file as [com.vybed.app.ui.wallet.RoleWalletStore]).
 * Nothing is seeded and nothing is faked: the Treasury starts at 0
 * and only holds coins withdrawn back from a user until the backend
 * funds and syncs it. Real user wallets are NOT connected yet — the
 * per-user balances here are the local ledger, synced on backend
 * connect. Ready-only API shapes live in
 * `data/api/TreasuryApiModels.kt`; no live call exists.
 *
 * ID RULE (same as Change-my-ID / Owner Panel): internal ID as-is,
 * no padding. 1-digit IDs ("5", "7") are allowed — no minimum
 * length, no maximum cap, digits only; empty, letters and all-zeros
 * ("0") are rejected. [normalizeUserId] is reused for the key — a
 * second spelling ("05") is the same user as "5".
 *
 * Pure functions ([validateTreasuryUserId], [parseTreasuryAmount],
 * [validateTreasurySend], [validateTreasuryWithdraw],
 * [applyTreasurySend], [applyTreasuryWithdraw],
 * [treasuryDirectory], [findTreasuryUser], [historyForUser] and the
 * serialize/parse helpers) are JVM-testable; the [TreasuryStore]
 * class only wraps them around prefs.
 */

/** SEND = Treasury -> user wallet. WITHDRAW = user wallet -> Treasury. */
enum class TreasuryDirection {
    SEND,
    WITHDRAW,
    /** Diamonds cut from a user's diamond balance (owner-only, Manage screen). */
    DIAMOND_DEDUCT,
    /** VIP level granted / changed / removed for a user (owner-only, Manage screen). */
    VIP_GRANT,
    /**
     * Coins moved from the owner's own wallet into the Treasury
     * (coordinator wiring — otherwise the Treasury starts at 0 and
     * SEND can never work locally; the record's userId is the
     * funder's internal ID so history survives a reload).
     */
    FUND,
}

/**
 * One Treasury / Manage move. [treasuryBalanceAfter] is the Treasury
 * balance right after the move (unchanged for diamond deducts and
 * VIP grants). [previousValue] / [newValue] are the before/after of
 * what the move touched: the user's wallet for SEND/WITHDRAW, their
 * diamonds for DIAMOND_DEDUCT, their VIP level for VIP_GRANT
 * ([amount] is the new VIP level there).
 */
data class TreasuryRecord(
    val userId: String,
    val direction: TreasuryDirection,
    val amount: Long,
    val treasuryBalanceAfter: Long,
    val createdAtMillis: Long,
    val previousValue: Long = 0L,
    val newValue: Long = 0L,
)

/** One user the Treasury knows, for the dashboard search. */
data class TreasuryUser(
    val userId: String,
    val displayName: String,
)

/**
 * Full Treasury state. [userBalances] keys are normalized user ids —
 * a key stays even when the balance returns to 0, so the user stays
 * findable in the dashboard search. [knownUsers] maps a normalized
 * id to a display name ("" = name unknown, shown as "VybeD User").
 * [history] is newest first.
 */
data class TreasuryState(
    val treasuryBalance: Long = 0L,
    val userBalances: Map<String, Long> = emptyMap(),
    val knownUsers: Map<String, String> = emptyMap(),
    val history: List<TreasuryRecord> = emptyList(),
    /** Local per-user diamond balances (0 until the backend syncs them). */
    val diamondBalances: Map<String, Long> = emptyMap(),
    /** Local per-user VIP levels (0 = no VIP). */
    val vipLevels: Map<String, Int> = emptyMap(),
)

/** History cap: only the newest 100 moves are kept. */
const val MAX_TREASURY_HISTORY: Int = 100

/** Highest VIP level the owner can grant (VybeD VIP runs 1..18; 0 removes VIP). */
const val MAX_TREASURY_VIP_LEVEL: Int = 18

/** Pure rule: is [level] a grantable VIP level (0 = remove VIP, 1..18 = grant)? */
fun isValidVipLevel(level: Int): Boolean = level in 0..MAX_TREASURY_VIP_LEVEL

/** Display name used when a user has no known name. */
const val TREASURY_UNKNOWN_NAME: String = "VybeD User"

/**
 * Pure rule: normalize a raw user ID, or null when it is not a usable
 * internal ID. Digits only (spaces are ignored, so "0765 4001" is
 * the same user as "7654001"); 1-digit IDs are fine; empty, letters
 * and all-zeros ("0", "000") are rejected. The result is the
 * [normalizeUserId] key — leading zeros stripped, so "05" and "5"
 * are the same user.
 */
fun validateTreasuryUserId(raw: String): String? {
    val cleaned = raw.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null
    if (!cleaned.all { it.isDigit() }) return null
    val normalized = normalizeUserId(cleaned)
    return normalized.ifEmpty { null }
}

/**
 * Pure rule: parse a coin amount, or null when it is not a usable
 * amount. Must be a whole number above 0 — 0, negatives and
 * non-numbers are rejected. Commas and spaces are ignored, so
 * "10,000" is 10000.
 */
fun parseTreasuryAmount(text: String): Long? {
    val cleaned = text.trim().replace(",", "").replace(" ", "")
    val amount = cleaned.toLongOrNull() ?: return null
    return if (amount > 0L) amount else null
}

/**
 * Pure validation for Send (Treasury -> user). Returns the first
 * problem as a user-facing message, or null when the send may go
 * ahead. Check order: ID, then amount, then Treasury balance.
 */
fun validateTreasurySend(
    treasuryBalance: Long,
    userIdRaw: String,
    amountText: String,
): String? {
    if (validateTreasuryUserId(userIdRaw) == null) {
        return "Enter a user ID — digits only. A 1-digit ID like 5 is fine, but empty, letters and 0 are not allowed."
    }
    val amount = parseTreasuryAmount(amountText)
    if (amount == null) return "Enter a coin amount above 0."
    if (amount > treasuryBalance) return "Not enough coins in the Treasury."
    return null
}

/**
 * Pure validation for Withdraw (user wallet -> Treasury). Returns
 * the first problem as a user-facing message, or null when the
 * withdraw may go ahead. [userBalance] is that user's local wallet
 * balance (0 when the Treasury has never sent them coins).
 */
fun validateTreasuryWithdraw(
    userBalance: Long,
    userIdRaw: String,
    amountText: String,
): String? {
    if (validateTreasuryUserId(userIdRaw) == null) {
        return "Enter a user ID — digits only. A 1-digit ID like 5 is fine, but empty, letters and 0 are not allowed."
    }
    val amount = parseTreasuryAmount(amountText)
    if (amount == null) return "Enter a coin amount above 0."
    if (amount > userBalance) return "That user does not have enough coins in their wallet."
    return null
}

/**
 * Pure rule: the state after sending [amount] coins from the
 * Treasury to [userId] (already normalized). Treasury drops by the
 * amount, the user's local wallet grows by it, and the move is
 * recorded first in history (newest first, capped at
 * [MAX_TREASURY_HISTORY]). Invalid input (amount <= 0, or more
 * than the Treasury holds) returns the state unchanged — callers
 * validate first with [validateTreasurySend].
 */
fun applyTreasurySend(
    state: TreasuryState,
    userId: String,
    amount: Long,
    nowMs: Long,
): TreasuryState {
    if (amount <= 0L || amount > state.treasuryBalance) return state
    val walletBefore = state.userBalances[userId] ?: 0L
    val record = TreasuryRecord(
        userId = userId,
        direction = TreasuryDirection.SEND,
        amount = amount,
        treasuryBalanceAfter = state.treasuryBalance - amount,
        createdAtMillis = nowMs,
        previousValue = walletBefore,
        newValue = walletBefore + amount,
    )
    return state.copy(
        treasuryBalance = state.treasuryBalance - amount,
        userBalances = state.userBalances + (userId to walletBefore + amount),
        history = (listOf(record) + state.history).take(MAX_TREASURY_HISTORY),
    )
}

/**
 * Pure rule: the state after withdrawing [amount] coins from
 * [userId]'s wallet back into the Treasury (already normalized).
 * The user's local wallet drops by the amount, the Treasury grows
 * by it, and the move is recorded first in history (newest first,
 * capped at [MAX_TREASURY_HISTORY]). Invalid input (amount <= 0,
 * or more than the user holds) returns the state unchanged —
 * callers validate first with [validateTreasuryWithdraw].
 */
fun applyTreasuryWithdraw(
    state: TreasuryState,
    userId: String,
    amount: Long,
    nowMs: Long,
): TreasuryState {
    val userBalance = state.userBalances[userId] ?: 0L
    if (amount <= 0L || amount > userBalance) return state
    val record = TreasuryRecord(
        userId = userId,
        direction = TreasuryDirection.WITHDRAW,
        amount = amount,
        treasuryBalanceAfter = state.treasuryBalance + amount,
        createdAtMillis = nowMs,
        previousValue = userBalance,
        newValue = userBalance - amount,
    )
    return state.copy(
        treasuryBalance = state.treasuryBalance + amount,
        userBalances = state.userBalances + (userId to userBalance - amount),
        history = (listOf(record) + state.history).take(MAX_TREASURY_HISTORY),
    )
}

/**
 * Pure rule: the state after funding the Treasury with [amount]
 * coins from the owner's own wallet (already normalized [funderId]
 * — the owner's internal ID, so the record survives a reload).
 * The Treasury grows by the amount and the move is recorded first
 * in history (newest first, capped at [MAX_TREASURY_HISTORY]);
 * [TreasuryRecord.previousValue] / [newValue] are the Treasury
 * balance before/after. Invalid input (amount <= 0) returns the
 * state unchanged — callers validate first.
 */
fun applyTreasuryFund(
    state: TreasuryState,
    funderId: String,
    amount: Long,
    nowMs: Long,
): TreasuryState {
    if (amount <= 0L) return state
    val record = TreasuryRecord(
        userId = funderId,
        direction = TreasuryDirection.FUND,
        amount = amount,
        treasuryBalanceAfter = state.treasuryBalance + amount,
        createdAtMillis = nowMs,
        previousValue = state.treasuryBalance,
        newValue = state.treasuryBalance + amount,
    )
    return state.copy(
        treasuryBalance = state.treasuryBalance + amount,
        history = (listOf(record) + state.history).take(MAX_TREASURY_HISTORY),
    )
}

/** Pure rule: a user's local wallet balance (0 when never sent coins). [userIdRaw] is normalized first. */
fun treasuryUserBalance(state: TreasuryState, userIdRaw: String): Long {
    val userId = validateTreasuryUserId(userIdRaw) ?: return 0L
    return (state.userBalances[userId] ?: 0L).coerceAtLeast(0L)
}

/** Pure rule: a user's local diamond balance (0 until the backend syncs it). [userIdRaw] is normalized first. */
fun treasuryDiamondBalance(state: TreasuryState, userIdRaw: String): Long {
    val userId = validateTreasuryUserId(userIdRaw) ?: return 0L
    return (state.diamondBalances[userId] ?: 0L).coerceAtLeast(0L)
}

/** Pure rule: a user's local VIP level (0 = no VIP). [userIdRaw] is normalized first. */
fun treasuryVipLevel(state: TreasuryState, userIdRaw: String): Int {
    val userId = validateTreasuryUserId(userIdRaw) ?: return 0
    return (state.vipLevels[userId] ?: 0).coerceIn(0, MAX_TREASURY_VIP_LEVEL)
}

/**
 * Pure validation for Diamond Deduct (user diamonds -> cut).
 * Returns the first problem as a user-facing message, or null when
 * the deduct may go ahead. Coins are never touched by a deduct.
 */
fun validateTreasuryDiamondDeduct(
    diamondBalance: Long,
    userIdRaw: String,
    amountText: String,
): String? {
    if (validateTreasuryUserId(userIdRaw) == null) {
        return "Enter a user ID — digits only. A 1-digit ID like 5 is fine, but empty, letters and 0 are not allowed."
    }
    val amount = parseTreasuryAmount(amountText)
    if (amount == null) return "Enter a diamond amount above 0."
    if (amount > diamondBalance) return "That user does not have enough diamonds."
    return null
}

/**
 * Pure rule: the state after deducting [amount] diamonds from
 * [userId] (already normalized). Only diamonds move — coins and the
 * Treasury never change — and the deduct is recorded in history
 * (DIAMOND_DEDUCT, diamonds before/after). Invalid input (amount
 * <= 0, or more than the user holds) returns the state unchanged —
 * callers validate first with [validateTreasuryDiamondDeduct].
 */
fun applyTreasuryDiamondDeduct(
    state: TreasuryState,
    userId: String,
    amount: Long,
    nowMs: Long,
): TreasuryState {
    val diamondsBefore = state.diamondBalances[userId] ?: 0L
    if (amount <= 0L || amount > diamondsBefore) return state
    val record = TreasuryRecord(
        userId = userId,
        direction = TreasuryDirection.DIAMOND_DEDUCT,
        amount = amount,
        treasuryBalanceAfter = state.treasuryBalance,
        createdAtMillis = nowMs,
        previousValue = diamondsBefore,
        newValue = diamondsBefore - amount,
    )
    return state.copy(
        diamondBalances = state.diamondBalances + (userId to diamondsBefore - amount),
        history = (listOf(record) + state.history).take(MAX_TREASURY_HISTORY),
    )
}

/**
 * Pure validation for a VIP grant. Returns the first problem as a
 * user-facing message, or null when the grant may go ahead.
 * [newLevel] 0 removes VIP, 1..18 grants it.
 */
fun validateVipGrant(userIdRaw: String, newLevel: Int): String? {
    if (validateTreasuryUserId(userIdRaw) == null) {
        return "Enter a user ID — digits only. A 1-digit ID like 5 is fine, but empty, letters and 0 are not allowed."
    }
    if (!isValidVipLevel(newLevel)) {
        return "Pick a VIP level from 0 (remove VIP) to $MAX_TREASURY_VIP_LEVEL."
    }
    return null
}

/**
 * Pure rule: the state after granting [newLevel] VIP to [userId]
 * (already normalized; 0 removes VIP). The level is stored locally
 * and the grant is recorded in history (VIP_GRANT, old level ->
 * new level, [amount] = the new level). Coins, diamonds and the
 * Treasury never change. An invalid level returns the state
 * unchanged — callers validate first with [validateVipGrant]. A
 * grant to the level the user already has still records (the owner
 * asked for it), but changes nothing else.
 */
fun applyVipGrant(
    state: TreasuryState,
    userId: String,
    newLevel: Int,
    nowMs: Long,
): TreasuryState {
    if (!isValidVipLevel(newLevel)) return state
    val oldLevel = (state.vipLevels[userId] ?: 0).coerceIn(0, MAX_TREASURY_VIP_LEVEL)
    val record = TreasuryRecord(
        userId = userId,
        direction = TreasuryDirection.VIP_GRANT,
        amount = newLevel.toLong(),
        treasuryBalanceAfter = state.treasuryBalance,
        createdAtMillis = nowMs,
        previousValue = oldLevel.toLong(),
        newValue = newLevel.toLong(),
    )
    val levels = if (newLevel == 0) {
        state.vipLevels - userId
    } else {
        state.vipLevels + (userId to newLevel)
    }
    return state.copy(
        vipLevels = levels,
        history = (listOf(record) + state.history).take(MAX_TREASURY_HISTORY),
    )
}

/**
 * Pure rule: the history for one user only ([userIdRaw] is
 * normalized first), newest first. An unknown/invalid id has no
 * history.
 */
fun historyForUser(state: TreasuryState, userIdRaw: String): List<TreasuryRecord> {
    val userId = validateTreasuryUserId(userIdRaw) ?: return emptyList()
    return state.history.filter { it.userId == userId }
}

/**
 * Pure rule: the dashboard search directory — every user the
 * Treasury knows, keyed by normalized id. Sources: users with a
 * local wallet balance, users in history, remembered names, plus
 * [extraUsers] passed in by the caller (room members, once the
 * coordinator wires them). A real name always beats the
 * "VybeD User" placeholder; a placeholder never overwrites a real
 * name. Unknown names show as [TREASURY_UNKNOWN_NAME].
 */
fun treasuryDirectory(
    state: TreasuryState,
    extraUsers: List<TreasuryUser> = emptyList(),
): Map<String, TreasuryUser> {
    val out = LinkedHashMap<String, TreasuryUser>()
    val ids = LinkedHashSet<String>()
    ids += state.userBalances.keys
    ids += state.history.map { it.userId }
    ids += state.knownUsers.keys
    for (id in ids) {
        val name = state.knownUsers[id].orEmpty().ifEmpty { TREASURY_UNKNOWN_NAME }
        out[id] = TreasuryUser(id, name)
    }
    for (extra in extraUsers) {
        val id = validateTreasuryUserId(extra.userId) ?: continue
        val name = extra.displayName.trim()
        val existing = out[id]
        if (existing == null) {
            out[id] = TreasuryUser(id, name.ifEmpty { TREASURY_UNKNOWN_NAME })
        } else if (name.isNotEmpty() && name != TREASURY_UNKNOWN_NAME) {
            out[id] = TreasuryUser(id, name)
        }
    }
    return out
}

/**
 * Pure rule: find one user in the dashboard directory by internal
 * ID, or null when the ID is invalid or nobody local knows it.
 * "05" finds "5" — the lookup key is the normalized id.
 */
fun findTreasuryUser(
    query: String,
    directory: Map<String, TreasuryUser>,
): TreasuryUser? {
    val id = validateTreasuryUserId(query) ?: return null
    return directory[id]
}

/** Serialize history to the stored JSON array (newest first). */
fun serializeTreasuryHistory(records: List<TreasuryRecord>): String {
    val sb = StringBuilder("[")
    records.forEachIndexed { index, record ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(record.userId)).append("\",")
            .append("\"direction\":\"")
            .append(
                when (record.direction) {
                    TreasuryDirection.SEND -> "send"
                    TreasuryDirection.WITHDRAW -> "withdraw"
                    TreasuryDirection.DIAMOND_DEDUCT -> "diamond_deduct"
                    TreasuryDirection.VIP_GRANT -> "vip_grant"
                    TreasuryDirection.FUND -> "fund"
                },
            )
            .append("\",")
            .append("\"coins\":").append(record.amount).append(",")
            .append("\"treasury_after\":").append(record.treasuryBalanceAfter).append(",")
            .append("\"previous_value\":").append(record.previousValue).append(",")
            .append("\"new_value\":").append(record.newValue).append(",")
            .append("\"created_at\":").append(record.createdAtMillis)
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Parse the stored JSON history array (newest first). Bad rows are skipped. */
fun parseTreasuryHistory(raw: String?): List<TreasuryRecord> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val userId = validateTreasuryUserId(
                jsonStringField(obj, "user_id")?.trim().orEmpty(),
            ) ?: return@mapNotNull null
            val direction = when (jsonStringField(obj, "direction")?.trim().orEmpty()) {
                "send" -> TreasuryDirection.SEND
                "withdraw" -> TreasuryDirection.WITHDRAW
                "diamond_deduct" -> TreasuryDirection.DIAMOND_DEDUCT
                "vip_grant" -> TreasuryDirection.VIP_GRANT
                "fund" -> TreasuryDirection.FUND
                else -> return@mapNotNull null
            }
            val amount = jsonLongField(obj, "coins")
            if (amount <= 0L && direction != TreasuryDirection.VIP_GRANT) return@mapNotNull null
            if (direction == TreasuryDirection.VIP_GRANT && !isValidVipLevel(amount.toInt())) {
                return@mapNotNull null
            }
            TreasuryRecord(
                userId = userId,
                direction = direction,
                amount = amount,
                treasuryBalanceAfter = jsonLongField(obj, "treasury_after").coerceAtLeast(0L),
                createdAtMillis = jsonLongField(obj, "created_at"),
                // Older stored rows have no before/after — they read 0.
                previousValue = jsonLongField(obj, "previous_value"),
                newValue = jsonLongField(obj, "new_value"),
            )
        }.sortedByDescending { it.createdAtMillis }.take(MAX_TREASURY_HISTORY)
    } catch (_: Exception) {
        emptyList()
    }
}

/** Serialize per-user wallet balances to the stored JSON array. */
fun serializeTreasuryBalances(balances: Map<String, Long>): String {
    val sb = StringBuilder("[")
    balances.entries.sortedBy { it.key }.forEachIndexed { index, (userId, coins) ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(userId)).append("\",")
            .append("\"coins\":").append(coins.coerceAtLeast(0L))
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Parse the stored JSON balances array. Bad rows are skipped; later rows win. */
fun parseTreasuryBalances(raw: String?): Map<String, Long> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val out = LinkedHashMap<String, Long>()
        for (obj in splitTopLevelObjects(raw.trim())) {
            val userId = validateTreasuryUserId(
                jsonStringField(obj, "user_id")?.trim().orEmpty(),
            ) ?: continue
            out[userId] = jsonLongField(obj, "coins").coerceAtLeast(0L)
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}

/** Serialize remembered display names to the stored JSON array. */
fun serializeTreasuryKnownUsers(knownUsers: Map<String, String>): String {
    val sb = StringBuilder("[")
    knownUsers.entries.sortedBy { it.key }.forEachIndexed { index, (userId, name) ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(userId)).append("\",")
            .append("\"display_name\":\"").append(jsonEscape(name)).append("\"")
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Parse the stored JSON names array. Rows with a blank name are skipped. */
fun parseTreasuryKnownUsers(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val out = LinkedHashMap<String, String>()
        for (obj in splitTopLevelObjects(raw.trim())) {
            val userId = validateTreasuryUserId(
                jsonStringField(obj, "user_id")?.trim().orEmpty(),
            ) ?: continue
            val name = jsonStringField(obj, "display_name")?.trim().orEmpty()
            if (name.isEmpty()) continue
            out[userId] = name
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}

/** Serialize VIP levels to the stored JSON array. */
fun serializeTreasuryVipLevels(vipLevels: Map<String, Int>): String {
    val sb = StringBuilder("[")
    vipLevels.entries.sortedBy { it.key }.forEachIndexed { index, (userId, level) ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(userId)).append("\",")
            .append("\"level\":").append(level.coerceIn(0, MAX_TREASURY_VIP_LEVEL))
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Parse the stored JSON VIP-level array. Bad rows (bad id, bad level) are skipped; 0 removes. */
fun parseTreasuryVipLevels(raw: String?): Map<String, Int> {
    if (raw.isNullOrBlank()) return emptyMap()
    return try {
        val out = LinkedHashMap<String, Int>()
        for (obj in splitTopLevelObjects(raw.trim())) {
            val userId = validateTreasuryUserId(
                jsonStringField(obj, "user_id")?.trim().orEmpty(),
            ) ?: continue
            val level = jsonLongField(obj, "level").toInt()
            if (!isValidVipLevel(level) || level == 0) continue
            out[userId] = level
        }
        out
    } catch (_: Exception) {
        emptyMap()
    }
}

/**
 * Prefs-backed Treasury state. Same pattern as [GiftFavorites] /
 * [com.vybed.app.ui.wallet.RoleWalletStore]: one singleton per
 * process, plain prefs keys in the shared "vybed_local" file.
 */
class TreasuryStore(context: Context) {
    companion object {
        private var instance: TreasuryStore? = null

        /** Singleton per process — one source of truth for the Treasury. */
        fun get(context: Context): TreasuryStore =
            instance ?: TreasuryStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private fun load(): TreasuryState = TreasuryState(
        treasuryBalance = prefs.getLong("treasury_balance", 0L).coerceAtLeast(0L),
        userBalances = parseTreasuryBalances(prefs.getString("treasury_user_balances", null)),
        knownUsers = parseTreasuryKnownUsers(prefs.getString("treasury_known_users", null)),
        history = parseTreasuryHistory(prefs.getString("treasury_history", null)),
        diamondBalances = parseTreasuryBalances(prefs.getString("treasury_diamond_balances", null)),
        vipLevels = parseTreasuryVipLevels(prefs.getString("treasury_vip_levels", null)),
    )

    private fun save(state: TreasuryState) {
        prefs.edit()
            .putLong("treasury_balance", state.treasuryBalance)
            .putString("treasury_user_balances", serializeTreasuryBalances(state.userBalances))
            .putString("treasury_known_users", serializeTreasuryKnownUsers(state.knownUsers))
            .putString("treasury_history", serializeTreasuryHistory(state.history))
            .putString("treasury_diamond_balances", serializeTreasuryBalances(state.diamondBalances))
            .putString("treasury_vip_levels", serializeTreasuryVipLevels(state.vipLevels))
            .apply()
    }

    private val _state = MutableStateFlow(load())

    /** Full Treasury state — Treasury balance, user wallets, history. */
    val state: StateFlow<TreasuryState> = _state.asStateFlow()

    /** Current Treasury balance (0 until coins are withdrawn back or the backend funds it). */
    fun treasuryBalance(): Long = _state.value.treasuryBalance

    /** A user's local wallet balance (0 when the Treasury never sent them coins). */
    fun userBalance(userIdRaw: String): Long =
        treasuryUserBalance(_state.value, userIdRaw)

    /** A user's local diamond balance (0 until the backend syncs it). */
    fun diamondBalance(userIdRaw: String): Long =
        treasuryDiamondBalance(_state.value, userIdRaw)

    /** A user's local VIP level (0 = no VIP). */
    fun vipLevel(userIdRaw: String): Int =
        treasuryVipLevel(_state.value, userIdRaw)

    /** Dashboard search directory — every user the Treasury knows. */
    fun directory(extraUsers: List<TreasuryUser> = emptyList()): Map<String, TreasuryUser> =
        treasuryDirectory(_state.value, extraUsers)

    /** Dashboard search: find one user by internal ID, or null when not found. */
    fun findUser(
        query: String,
        extraUsers: List<TreasuryUser> = emptyList(),
    ): TreasuryUser? = findTreasuryUser(query, directory(extraUsers))

    /**
     * Send coins from the Treasury to a user's wallet. Returns null
     * on success, or the user-facing problem (bad ID, bad amount,
     * not enough in the Treasury) — nothing moves on failure.
     */
    fun send(
        userIdRaw: String,
        amountText: String,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val error = validateTreasurySend(_state.value.treasuryBalance, userIdRaw, amountText)
        if (error != null) return error
        // Validation passed, so the ID parsed and the amount is valid.
        val userId = validateTreasuryUserId(userIdRaw) ?: return error
        val amount = parseTreasuryAmount(amountText) ?: return error
        val next = applyTreasurySend(_state.value, userId, amount, nowMs)
        _state.value = next
        save(next)
        return null
    }

    /**
     * Withdraw coins from a user's wallet back into the Treasury.
     * Returns null on success, or the user-facing problem (bad ID,
     * bad amount, not enough in that user's wallet) — nothing moves
     * on failure.
     */
    fun withdraw(
        userIdRaw: String,
        amountText: String,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val userId = validateTreasuryUserId(userIdRaw)
        val error = validateTreasuryWithdraw(
            userBalance = if (userId != null) treasuryUserBalance(_state.value, userId) else 0L,
            userIdRaw = userIdRaw,
            amountText = amountText,
        )
        if (error != null) return error
        // Validation passed, so the ID parsed and the amount is valid.
        if (userId == null) return error
        val amount = parseTreasuryAmount(amountText) ?: return error
        val next = applyTreasuryWithdraw(_state.value, userId, amount, nowMs)
        _state.value = next
        save(next)
        return null
    }

    /**
     * Fund the Treasury from the owner's own wallet. Returns null
     * on success, or the user-facing problem (bad funder ID, bad
     * amount) — nothing moves on failure. The owner's wallet itself
     * is cut by the CALLER (RoomScreen, via AppState.adjustCoins)
     * before calling this — this only grows the Treasury and
     * records the move. The caller refunds on failure.
     */
    fun fund(
        funderIdRaw: String,
        amountText: String,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val funderId = validateTreasuryUserId(funderIdRaw)
            ?: return "Enter a valid ID."
        val amount = parseTreasuryAmount(amountText)
            ?: return "Enter an amount above 0."
        if (amount <= 0L) return "Enter an amount above 0."
        val next = applyTreasuryFund(_state.value, funderId, amount, nowMs)
        _state.value = next
        save(next)
        return null
    }

    /**
     * Deduct diamonds from a user's diamond balance. Returns null
     * on success, or the user-facing problem (bad ID, bad amount,
     * not enough diamonds) — nothing moves on failure. Coins and
     * the Treasury are never touched; the deduct is recorded in
     * history.
     */
    fun deductDiamonds(
        userIdRaw: String,
        amountText: String,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val userId = validateTreasuryUserId(userIdRaw)
        val error = validateTreasuryDiamondDeduct(
            diamondBalance = if (userId != null) treasuryDiamondBalance(_state.value, userId) else 0L,
            userIdRaw = userIdRaw,
            amountText = amountText,
        )
        if (error != null) return error
        // Validation passed, so the ID parsed and the amount is valid.
        if (userId == null) return error
        val amount = parseTreasuryAmount(amountText) ?: return error
        val next = applyTreasuryDiamondDeduct(_state.value, userId, amount, nowMs)
        _state.value = next
        save(next)
        return null
    }

    /**
     * Grant a VIP level to a user (0 removes VIP, 1..18 grants).
     * Returns null on success, or the user-facing problem (bad ID,
     * bad level) — nothing changes on failure. The grant is
     * recorded in history (old level -> new level).
     */
    fun grantVip(
        userIdRaw: String,
        newLevel: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): String? {
        val error = validateVipGrant(userIdRaw, newLevel)
        if (error != null) return error
        // Validation passed, so the ID parsed.
        val userId = validateTreasuryUserId(userIdRaw) ?: return error
        val next = applyVipGrant(_state.value, userId, newLevel, nowMs)
        _state.value = next
        save(next)
        return null
    }

    /**
     * Remember a display name for a user id (so the dashboard search
     * shows their name instead of "VybeD User"). Returns false — and
     * remembers nothing — when the ID is invalid or the name is
     * blank. The coordinator calls this with room-member names.
     */
    fun rememberUser(userIdRaw: String, displayName: String): Boolean {
        val userId = validateTreasuryUserId(userIdRaw) ?: return false
        val name = displayName.trim()
        if (name.isEmpty()) return false
        val next = _state.value.copy(
            knownUsers = _state.value.knownUsers + (userId to name),
        )
        _state.value = next
        save(next)
        return true
    }
}
