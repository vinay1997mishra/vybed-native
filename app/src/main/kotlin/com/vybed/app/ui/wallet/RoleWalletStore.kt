package com.vybed.app.ui.wallet

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

/**
 * Role wallets — Phase 8 follow-up (Wallet gaps).
 *
 * Flutter parity (`screens/wallet_detail_screens.dart`, RoleWalletDetailScreen
 * + `screens/wallet_screen.dart`): two wallet types, shown only when the
 * user's server role is `merchant` or `coin_seller`:
 *
 * - Merchant Wallet — credential is free text (6–32 chars, Worker
 *   `role-credential` rule).
 * - Coin Seller Wallet — credential is a 4-digit numeric PIN.
 *
 * Each has a balance, a credential (set/change with confirm + old
 * credential when one is set), and a Send Coins form (receiver VybeD ID,
 * amount, credential; merchants choose the receiver wallet — Normal or
 * Seller — coin sellers send only to a normal wallet). Wrong PIN
 * attempts lock the local PIN: 5 fails → 15 minutes, mirroring the
 * server rule (`wallet_credential_locked`).
 *
 * LOCAL SCOPE (honest split): the credential/PIN management is REAL here
 * — the credential is stored as a SHA-256 hash in local prefs, never in
 * plain text, and set/change/verify all work offline with unit tests.
 * Balances and transfers live on the server: the local balance is 0 and
 * the Send form validates everything locally, then says plainly that the
 * transfer itself needs the backend (nothing is sent, nothing is faked).
 * The user's server role does not exist locally yet, so both wallet rows
 * are shown in the Wallet screen (Flutter gates them by role).
 *
 * Pure functions ([sha256Hex], [isValidCredential], [credentialMatches],
 * [validateSend]) are JVM-testable; the [RoleWalletStore] class only
 * wraps them around prefs.
 */

/** The two role-wallet types (Flutter `walletType`: 'merchant' / 'coin_seller'). */
enum class RoleWalletType(
    val key: String,
    val title: String,
    val subtitle: String,
    val credentialLabel: String,
    val numericOnly: Boolean,
    val maxLength: Int,
) {
    MERCHANT(
        key = "merchant",
        title = "Merchant Wallet",
        subtitle = "Separate merchant coins, USD and permanent ledger",
        credentialLabel = "Merchant credential",
        numericOnly = false,
        maxLength = 32,
    ),
    COIN_SELLER(
        key = "coin_seller",
        title = "Coin Seller Wallet",
        subtitle = "Separate seller coins, USD, PIN and permanent ledger",
        credentialLabel = "4-digit PIN",
        numericOnly = true,
        maxLength = 4,
    ),
}

/** SHA-256 hex of [input] (lowercase). Pure, JVM-safe. */
fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

/**
 * Pure rule: is [credential] acceptable for [type]?
 * Merchant: 6–32 chars of anything (Worker `role-credential` rule:
 * `credential.length >= 6 && credential.length <= 32`, else 400
 * `merchant_credential_invalid`). Coin seller: exactly 4 digits.
 */
fun isValidCredential(type: RoleWalletType, credential: String): Boolean =
    if (type.numericOnly) {
        credential.length == type.maxLength && credential.all { it.isDigit() }
    } else {
        credential.length in 6..type.maxLength
    }

/**
 * PIN lockout — mirrors the server rule (Worker
 * `transfer_idempotency.js`: `PIN_MAX_FAILURES = 5`,
 * `PIN_LOCK_MS = 15*60*1000`, error `wallet_credential_locked`).
 * The server locks on failed *transfer* attempts; the local PIN gates
 * only the local Send form, so the local lock mirrors it here: 5
 * consecutive wrong attempts lock the local PIN for 15 minutes.
 */

/** Max consecutive wrong PIN attempts before the local PIN locks. */
const val PIN_MAX_FAILURES: Int = 5

/** Local PIN lock duration after [PIN_MAX_FAILURES] failed attempts. */
const val PIN_LOCK_MS: Long = 15L * 60L * 1000L

/**
 * Pure PIN-attempt state (JVM-testable): consecutive wrong attempts,
 * and until when (epoch ms) the PIN is locked (0 = not locked).
 */
data class PinAttemptState(
    val failures: Int = 0,
    val lockedUntilMs: Long = 0L,
)

/** Pure rule: is the PIN locked at [nowMs]? */
fun isPinLocked(state: PinAttemptState, nowMs: Long): Boolean =
    nowMs < state.lockedUntilMs

/** Pure rule: ms of lock left at [nowMs] (0 when not locked). */
fun pinLockRemainingMs(state: PinAttemptState, nowMs: Long): Long =
    (state.lockedUntilMs - nowMs).coerceAtLeast(0L)

/**
 * Pure rule: the next attempt state after one verify attempt.
 * A correct attempt clears failures + lock. A wrong attempt counts
 * up; the 5th consecutive wrong attempt locks the PIN for 15 minutes.
 * While locked, attempts change nothing (no counting past the lock).
 * A lock that has already expired resets the counter — the next wrong
 * attempt after expiry counts as 1, not 6 (no instant re-lock).
 */
fun recordPinAttempt(
    state: PinAttemptState,
    matched: Boolean,
    nowMs: Long,
): PinAttemptState {
    if (isPinLocked(state, nowMs)) return state
    if (matched) return PinAttemptState()
    val baseFailures = if (state.failures >= PIN_MAX_FAILURES) 0 else state.failures
    val failures = baseFailures + 1
    return if (failures >= PIN_MAX_FAILURES) {
        PinAttemptState(failures = failures, lockedUntilMs = nowMs + PIN_LOCK_MS)
    } else {
        PinAttemptState(failures = failures, lockedUntilMs = 0L)
    }
}

/**
 * Pure rule: does [credential] match the stored SHA-256 [storedHash]?
 * No stored hash (never set) never matches.
 */
fun credentialMatches(storedHash: String?, credential: String): Boolean {
    if (storedHash.isNullOrBlank()) return false
    return sha256Hex(credential) == storedHash
}

/**
 * Pure validation for the Send Coins form. Returns the first problem as a
 * user-facing message, or null when everything local checks out (the
 * transfer itself still needs the server — see [RoleWalletScreen]).
 * [balance] is the role wallet's local balance (0 until the backend
 * syncs it); [credentialValid] comes from [RoleWalletStore.verifyCredential].
 */
fun validateSend(
    balance: Long,
    receiverId: String,
    amountText: String,
    credentialSet: Boolean,
    credentialValid: Boolean,
): String? {
    if (receiverId.isBlank()) return "Enter the receiver VybeD ID."
    val amount = amountText.trim().toLongOrNull()
    if (amount == null || amount <= 0L) return "Enter a coin amount above 0."
    if (!credentialSet) return "Set the wallet credential first."
    if (!credentialValid) return "Wrong credential."
    if (amount > balance) return "Not enough coins in this wallet."
    return null
}

/**
 * Prefs-backed role-wallet state. Same pattern as [GiftFavorites] /
 * [BlocklistStore]: one singleton per process, plain prefs keys (no JSON
 * — the credential is a hash string, the balance a long).
 */
class RoleWalletStore(context: Context) {
    companion object {
        private var instance: RoleWalletStore? = null

        /** Singleton per process — one source of truth for role wallets. */
        fun get(context: Context): RoleWalletStore =
            instance ?: RoleWalletStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private fun hashKey(type: RoleWalletType) = "role_wallet_${type.key}_credential_hash"
    private fun balanceKey(type: RoleWalletType) = "role_wallet_${type.key}_balance"
    private fun failuresKey(type: RoleWalletType) = "role_wallet_${type.key}_pin_failures"
    private fun lockedUntilKey(type: RoleWalletType) = "role_wallet_${type.key}_pin_locked_until"

    private val _credentialSet = MutableStateFlow(
        RoleWalletType.entries.associateWith { isCredentialSet(it) },
    )
    /** Which wallet types have a credential set. */
    val credentialSet: StateFlow<Map<RoleWalletType, Boolean>> = _credentialSet.asStateFlow()

    /** Local balance for [type] — 0 until the backend syncs the real one. */
    fun balance(type: RoleWalletType): Long =
        prefs.getLong(balanceKey(type), 0L).coerceAtLeast(0L)

    fun isCredentialSet(type: RoleWalletType): Boolean =
        !prefs.getString(hashKey(type), null).isNullOrBlank()

    private fun storedHash(type: RoleWalletType): String? =
        prefs.getString(hashKey(type), null)

    /**
     * Stores [credential] as the new hash unconditionally (Batch 1e
     * wiring — server path only: the server already checked the old
     * credential). Used after `setRoleWalletCredential` succeeds so
     * the local hash never goes stale when the server credential was
     * set on another device. A successful replace also clears any
     * PIN lockout, like [setCredential].
     */
    fun replaceCredential(type: RoleWalletType, credential: String) {
        if (!isValidCredential(type, credential)) return
        prefs.edit().putString(hashKey(type), sha256Hex(credential)).apply()
        savePinAttemptState(type, PinAttemptState())
        _credentialSet.value = _credentialSet.value + (type to true)
    }

    /** Current PIN-attempt state for [type] (failures + lock-until). */
    fun pinAttemptState(type: RoleWalletType): PinAttemptState =
        PinAttemptState(
            failures = prefs.getInt(failuresKey(type), 0).coerceAtLeast(0),
            lockedUntilMs = prefs.getLong(lockedUntilKey(type), 0L).coerceAtLeast(0L),
        )

    private fun savePinAttemptState(type: RoleWalletType, state: PinAttemptState) {
        prefs.edit()
            .putInt(failuresKey(type), state.failures)
            .putLong(lockedUntilKey(type), state.lockedUntilMs)
            .apply()
    }

    /** True while this wallet's local PIN is locked (5 fails → 15 min). */
    fun isPinLocked(type: RoleWalletType, nowMs: Long = System.currentTimeMillis()): Boolean =
        isPinLocked(pinAttemptState(type), nowMs)

    /** Ms of PIN lock left for [type] (0 when not locked). */
    fun pinLockRemainingMs(
        type: RoleWalletType,
        nowMs: Long = System.currentTimeMillis(),
    ): Long = pinLockRemainingMs(pinAttemptState(type), nowMs)

    /**
     * Verify [credential] against the stored hash, with the server
     * lockout rule: 5 consecutive wrong attempts lock the local PIN
     * for 15 minutes (further attempts return false without counting).
     * A correct attempt clears failures + lock. When no credential is
     * set, returns false without counting (nothing to lock).
     */
    fun verifyCredential(
        type: RoleWalletType,
        credential: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (!isCredentialSet(type)) return false
        val state = pinAttemptState(type)
        if (isPinLocked(state, nowMs)) return false
        val matched = credentialMatches(storedHash(type), credential)
        savePinAttemptState(type, recordPinAttempt(state, matched, nowMs))
        return matched
    }

    /**
     * Set a new credential, or change the existing one.
     * Returns false (and changes nothing) when the new credential is
     * invalid, the confirmation does not match, or — when one is already
     * set — the [oldCredential] does not match. Otherwise stores the
     * SHA-256 hash and returns true. A successful set/change also
     * clears any PIN lockout (a fresh credential starts fresh).
     */
    fun setCredential(
        type: RoleWalletType,
        newCredential: String,
        confirmCredential: String,
        oldCredential: String?,
    ): Boolean {
        if (!isValidCredential(type, newCredential)) return false
        if (newCredential != confirmCredential) return false
        if (isCredentialSet(type) && !credentialMatches(storedHash(type), oldCredential ?: "")) {
            return false
        }
        prefs.edit().putString(hashKey(type), sha256Hex(newCredential)).apply()
        savePinAttemptState(type, PinAttemptState())
        _credentialSet.value = _credentialSet.value + (type to true)
        return true
    }
}
