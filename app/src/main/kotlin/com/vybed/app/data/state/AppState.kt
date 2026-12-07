package com.vybed.app.data.state

import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.UserProfile
import com.vybed.app.data.prefs.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide session + wallet store (Phase 1, Part B).
 *
 * The Kotlin equivalent of the Dart `AppState` session/wallet core
 * (`lib/app/app_state.dart`, 1,783 lines — only the session + wallet
 * slice lives here; rooms, DM, VIP, rewards and the rest arrive with
 * their phases). UI observes the [StateFlow]s; this class owns no UI.
 *
 * ## Rules carried over from Dart
 * - Fresh state starts with `diamonds = 120` (Dart default) and
 *   `coins = 0`, `vipLevel = 0`, unauthenticated.
 * - A saved login is NEVER erased for a network/API hiccup: if the
 *   refresh AND the profile fallback both return null (transport
 *   failure), [restoreSession] returns false and the persisted
 *   session stays put, so the next launch can retry. Only a
 *   terminal server error (`user_not_found`, `invalid_session`,
 *   `session_expired`, `unauthorized`, `forbidden`, `user_banned`,
 *   `user_suspended`) clears it.
 * - The SERVER is the source of truth for money. Coins are NEVER cut
 *   locally on gift send (or anywhere else in this class) — the gift
 *   endpoint cuts them server-side and the balance comes back via
 *   [refreshWallet] / live wallet pushes. [applyWalletUpdate] only
 *   ever applies values the server sent.
 */
class AppState(
    private val appPrefs: AppPrefs,
    private val backend: BackendApi,
) {

    companion object {
        /** Terminal session errors: the login is really dead, clear it. */
        val TERMINAL_SESSION_ERRORS: Set<String> = setOf(
            "user_not_found",
            "invalid_session",
            "session_expired",
            "unauthorized",
            "forbidden",
            "user_banned",
            "user_suspended",
        )

        /** Fresh-state diamonds, matching the Dart `AppState` default. */
        const val FRESH_DIAMONDS: Long = 120L
    }

    private val _isAuthenticated = MutableStateFlow(false)
    /** True once a session has been applied (login or restore). */
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _coins = MutableStateFlow(0L)
    val coins: StateFlow<Long> = _coins.asStateFlow()

    private val _diamonds = MutableStateFlow(FRESH_DIAMONDS)
    val diamonds: StateFlow<Long> = _diamonds.asStateFlow()

    private val _vipLevel = MutableStateFlow(0)
    val vipLevel: StateFlow<Int> = _vipLevel.asStateFlow()

    private val _displayName = MutableStateFlow<String?>(null)
    val displayName: StateFlow<String?> = _displayName.asStateFlow()

    private val _avatarKey = MutableStateFlow<String?>(null)
    val avatarKey: StateFlow<String?> = _avatarKey.asStateFlow()

    /**
     * Restores the persisted session, mirroring Dart
     * `_restorePersistedSession()`:
     *  1. Read token / provider / user id from [AppPrefs]. If the user
     *     id or provider is missing, there is nothing to restore.
     *  2. Refresh first (`POST /api/session/refresh` with the old
     *     token — the interceptor reads it from prefs), so a normal
     *     7-day token expiry never turns into a logout.
     *  3. If refresh fails, fall back to `GET /api/users/{id}` with
     *     the old token — an unexpired token may still restore.
     *  4. If both fail with a terminal error, clear the session.
     *     If both fail WITHOUT a terminal error (transport failure),
     *     keep the persisted session and return false.
     *
     * Returns true when a session was restored. On success the wallet
     * is refreshed as well, so the home screen opens with fresh
     * balances (Dart does this unawaited in the background; here it is
     * awaited inside this call so callers see fresh balances before
     * showing home — a deliberate, documented difference).
     */
    suspend fun restoreSession(): Boolean {
        val token = appPrefs.sessionToken?.trim().orEmpty()
        val provider = appPrefs.authProvider?.trim().orEmpty()
        val savedUserId = appPrefs.userId?.trim().orEmpty()
        if (savedUserId.isEmpty() || provider.isEmpty()) return false

        if (token.isNotEmpty()) {
            val refreshed = backend.refreshSession()
            val refreshedUser = refreshed?.user
            if (refreshed?.ok == true && !refreshed.token.isNullOrBlank() && refreshedUser != null) {
                applySession(
                    token = refreshed.token,
                    user = refreshedUser,
                    provider = refreshed.provider?.trim()?.takeIf { it.isNotEmpty() } ?: provider,
                )
                refreshWallet()
                return true
            }

            // Refresh unreachable/failed: an unexpired token may still
            // restore normally via the profile endpoint.
            val profile = backend.userProfile(savedUserId)
            val profileUser = profile?.user
            if (profile?.ok == true && profileUser != null) {
                applySession(token = token, user = profileUser, provider = provider)
                refreshWallet()
                return true
            }

            val refreshTerminal = refreshed?.error?.trim() in TERMINAL_SESSION_ERRORS
            val profileTerminal = profile?.error?.trim() in TERMINAL_SESSION_ERRORS
            if (refreshed == null && profile == null || (!refreshTerminal && !profileTerminal)) {
                // Transport failure (or a non-terminal server error):
                // never erase the saved login for a hiccup.
                return false
            }
            // Only a confirmed invalid/revoked account or token clears.
        }

        appPrefs.clearSession()
        resetFlows()
        return false
    }

    /**
     * Re-reads the wallet from the server (`GET /api/wallet/{userId}`)
     * and applies coins / diamonds / VIP level. A null response or a
     * null wallet leaves the current values untouched. No-op when not
     * authenticated (mirrors Dart's `backendConnected` guard).
     */
    suspend fun refreshWallet() {
        if (!_isAuthenticated.value) return
        val currentUserId = _userId.value ?: return
        val response = backend.wallet(currentUserId) ?: return
        val wallet = response.wallet ?: return
        // Nulls mean "not visible / not returned" — never overwrite a
        // known balance with a null.
        wallet.coins?.let { _coins.value = it }
        wallet.diamonds?.let { _diamonds.value = it }
        wallet.vipLevel?.let { _vipLevel.value = it }
    }

    /**
     * Applies a live wallet balance pushed by the server (gift, bet,
     * win, recharge) — mirrors Dart `applyWalletUpdate()`. Only
     * server-sent values are ever applied; nulls are ignored.
     */
    fun applyWalletUpdate(coins: Long?, diamonds: Long?) {
        coins?.let { _coins.value = it }
        diamonds?.let { _diamonds.value = it }
    }

    /** Signs out: clears the persisted session and resets all flows. */
    fun signOut() {
        appPrefs.clearSession()
        resetFlows()
    }

    /**
     * Applies a session (login or restore) to prefs + flows, mirroring
     * Dart `_applySession()`. Null user fields leave the current flow
     * values untouched — except the identity fields (id, display name,
     * avatar), which the session always carries.
     */
    fun applySession(token: String, user: UserProfile, provider: String) {
        appPrefs.sessionToken = token
        appPrefs.authProvider = provider
        appPrefs.userId = user.id
        appPrefs.displayName = user.displayName
        user.dateOfBirth?.let { appPrefs.dateOfBirth = it }

        _userId.value = user.id
        _displayName.value = user.displayName
        _avatarKey.value = user.avatarKey
        user.coins?.let { _coins.value = it }
        user.diamonds?.let { _diamonds.value = it }
        user.vipLevel?.let { _vipLevel.value = it }
        _isAuthenticated.value = true
    }

    private fun resetFlows() {
        _isAuthenticated.value = false
        _userId.value = null
        _coins.value = 0L
        _diamonds.value = FRESH_DIAMONDS
        _vipLevel.value = 0
        _displayName.value = null
        _avatarKey.value = null
    }
}
