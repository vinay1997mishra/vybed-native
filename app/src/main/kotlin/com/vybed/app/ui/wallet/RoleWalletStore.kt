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
 * Seller — coin sellers send only to a normal wallet).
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

    fun verifyCredential(type: RoleWalletType, credential: String): Boolean =
        credentialMatches(storedHash(type), credential)

    /**
     * Set a new credential, or change the existing one.
     * Returns false (and changes nothing) when the new credential is
     * invalid, the confirmation does not match, or — when one is already
     * set — the [oldCredential] does not match. Otherwise stores the
     * SHA-256 hash and returns true.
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
        _credentialSet.value = _credentialSet.value + (type to true)
        return true
    }
}
