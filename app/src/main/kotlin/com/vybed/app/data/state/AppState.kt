package com.vybed.app.data.state

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * LOCAL PLACEHOLDER — backend later, jab Mr. Wrong kahe.
 *
 * APP-ONLY AppState (2026-12-07, Mr. Wrong: "Sirf app banega abhi bas,
 * na backend na server"). No network, no token, no server session.
 * Everything here lives in the local SharedPreferences file
 * "vybed_local" on this phone only.
 *
 * Placeholder balances: coins = 0, diamonds = 120 (Dart default),
 * vipLevel = 0. [refreshWallet] is a local no-op — balances stay
 * as they are until the backend is wired back in.
 *
 * DO NOT add any backend method here and do NOT import anything
 * from the parked backend packages.
 * The parked backend lives in `parked-backend/` (gitignored, local
 * only) and is restored only when Mr. Wrong says so.
 */
class AppState(context: Context) {

    companion object {
        /** Local-only prefs file — never shared with any server. */
        const val PREFS_NAME: String = "vybed_local"

        /** Fresh-state diamonds, matching the Dart `AppState` default. */
        const val FRESH_DIAMONDS: Long = 120L

        private const val KEY_LOGGED_IN = "logged_in"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_DATE_OF_BIRTH = "date_of_birth"
        private const val KEY_COUNTRY_CODE = "country_code"
        private const val KEY_COUNTRY_NAME = "country_name"
        private const val KEY_GENDER = "gender"
        private const val KEY_LANGUAGE = "language"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _isAuthenticated = MutableStateFlow(false)
    /** True once a local sign-in has happened (or was restored). */
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _displayName = MutableStateFlow<String?>(null)
    val displayName: StateFlow<String?> = _displayName.asStateFlow()

    private val _coins = MutableStateFlow(0L)
    val coins: StateFlow<Long> = _coins.asStateFlow()

    private val _diamonds = MutableStateFlow(FRESH_DIAMONDS)
    val diamonds: StateFlow<Long> = _diamonds.asStateFlow()

    private val _vipLevel = MutableStateFlow(0)
    val vipLevel: StateFlow<Int> = _vipLevel.asStateFlow()

    private val _avatarKey = MutableStateFlow<String?>(null)
    val avatarKey: StateFlow<String?> = _avatarKey.asStateFlow()

    /**
     * Restores the locally saved login — reads only the "vybed_local"
     * logged-in flag + saved name/id. NO network call of any kind.
     * Returns true when a local login was restored.
     */
    suspend fun restoreSession(): Boolean {
        if (!prefs.getBoolean(KEY_LOGGED_IN, false)) return false
        val savedUserId = prefs.getString(KEY_USER_ID, null)?.trim().orEmpty()
        if (savedUserId.isEmpty()) return false
        _userId.value = savedUserId
        _displayName.value = prefs.getString(KEY_DISPLAY_NAME, null)?.trim()
            ?.takeIf { it.isNotEmpty() }
        _isAuthenticated.value = true
        return true
    }

    /**
     * Local sign-in (no server): marks the user authenticated, generates
     * a local user id ("local-" + random) and saves the flag + name to
     * prefs. `provider` is only the local label ("google" / "email") —
     * nothing is sent anywhere.
     */
    fun localSignIn(displayName: String, provider: String) {
        val localId = "local-" + UUID.randomUUID().toString()
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, true)
            .putString(KEY_USER_ID, localId)
            .putString(KEY_DISPLAY_NAME, displayName)
            .putString(KEY_PROVIDER, provider)
            .apply()
        _userId.value = localId
        _displayName.value = displayName
        _isAuthenticated.value = true
    }

    /**
     * Saves the first-login profile locally (name, DOB, country, gender,
     * language) and updates the flows. Avatar is NOT handled here —
     * it stays local-only until the avatar work lands.
     */
    fun applyLocalProfile(
        displayName: String,
        dateOfBirth: String,
        countryCode: String?,
        countryName: String?,
        gender: String?,
        language: String?,
    ) {
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, displayName)
            .putString(KEY_DATE_OF_BIRTH, dateOfBirth)
            .putString(KEY_COUNTRY_CODE, countryCode)
            .putString(KEY_COUNTRY_NAME, countryName)
            .putString(KEY_GENDER, gender)
            .putString(KEY_LANGUAGE, language)
            .apply()
        _displayName.value = displayName
    }

    /** Signs out: clears the local flag + saved profile, resets all flows. */
    fun signOut() {
        prefs.edit().clear().apply()
        resetFlows()
    }

    /**
     * Local no-op: placeholder balances stay as they are.
     * Does NOT fetch anything — there is no backend right now.
     */
    fun refreshWallet() {
        // Intentionally empty (LOCAL PLACEHOLDER).
    }

    private fun resetFlows() {
        _isAuthenticated.value = false
        _userId.value = null
        _displayName.value = null
        _coins.value = 0L
        _diamonds.value = FRESH_DIAMONDS
        _vipLevel.value = 0
        _avatarKey.value = null
    }
}
