package com.vybed.app.data.session

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * LiveKit wiring (2026-12-08) — session persistence, Phase 4 ka
 * chhota hissa: LiveKit ko join karne ke liye do cheezein chahiye —
 * session JWT (`Authorization: Bearer`) aur device id
 * (`x-device-id`). Dono ka ek hi ghar hai:
 *
 * - `deviceKey`: pehli baar UUID banta hai, phir hamesha wahi rehta
 *   hai (SharedPreferences `vybed_session`). ApiClient ka
 *   deviceKeyProvider bhi yahi use karega jab backend judega.
 * - `sessionToken`: Google/email login se milta hai
 *   (`SessionResponse.token`, [com.vybed.app.ui.login.LoginViewModel]
 *   use yahan save karta hai). Logout par saaf hota hai — token
 *   khali hote hi [com.vybed.app.data.voice.VoiceController] room
 *   chhod deta hai.
 *
 * Token kabhi log nahi hota, aur ye file koi network call nahi
 * karti — sirf local persistence hai. Bina token ke voice join
 * ki koshish hi nahi hoti (guard:
 * [com.vybed.app.data.voice.voiceJoinReady]).
 */

/** Stored device key wapas do; khaali ho to naya UUID banao. Pure — JVM testable. */
fun deviceKeyFor(stored: String?): String {
    val clean = stored?.trim().orEmpty()
    return if (clean.isEmpty()) UUID.randomUUID().toString() else clean
}

class SessionStore(context: Context) {

    companion object {
        const val PREFS_NAME: String = "vybed_session"
        private const val KEY_DEVICE_KEY: String = "device_key"
        private const val KEY_SESSION_TOKEN: String = "session_token"
    }

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Device id — pehli baar generate hoke save hota hai, uske
     * baad kabhi nahi badalta (server isko device pehchanne ke
     * liye use karta hai).
     */
    val deviceKey: String = deviceKeyFor(prefs.getString(KEY_DEVICE_KEY, null)).also { key ->
        if (prefs.getString(KEY_DEVICE_KEY, null).isNullOrBlank()) {
            prefs.edit().putString(KEY_DEVICE_KEY, key).apply()
        }
    }

    private val _sessionToken = MutableStateFlow(
        prefs.getString(KEY_SESSION_TOKEN, null)?.trim().orEmpty().ifEmpty { null },
    )

    /** Current session JWT, ya null (logged out / kabhi login nahi hua). */
    val sessionToken: StateFlow<String?> = _sessionToken.asStateFlow()

    /** Login par token save karo (khaali token = clear). */
    fun setSessionToken(token: String?) {
        val clean = token?.trim().orEmpty().ifEmpty { null }
        _sessionToken.value = clean
        prefs.edit().putString(KEY_SESSION_TOKEN, clean).apply()
    }

    /** Logout par token saaf karo. */
    fun clearSessionToken() {
        setSessionToken(null)
    }
}
