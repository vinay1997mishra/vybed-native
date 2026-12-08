package com.vybed.app.ui.login

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.SessionResponse
import com.vybed.app.data.session.SessionStore
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Login ViewModel — LOCAL-ONLY by default, server-wired when a client
 * is attached (Batch 1e wiring).
 *
 * WIRING CONTRACT: the ViewModel takes an OPTIONAL [BackendApi]
 * (`backendApi`, default null = disconnected). With no client every
 * flow below is exactly the local-only behaviour it always was — no
 * network call anywhere. With a client attached (connect time) the
 * same public methods call the matching `BackendApi` method first:
 *
 *  1. Google: `startGoogleSession(idToken)` — only when the caller
 *     supplies a real Google ID token (the live Google sign-in
 *     supplies it at connect time; there is no Credential Manager
 *     call here and no token is fetched). Without a token the local
 *     placeholder runs, exactly as before.
 *  2. Profile setup: saved locally as before, then pushed with
 *     `AppState.syncProfileToServer` (`saveUserProfile` +
 *     `setUserLanguage`); a failed push never undoes the local save.
 *
 * A null or not-ok server answer always keeps the last-known state:
 * no sign-in happens on a failed server login, no local fallback
 * sign-in is invented, and only a generic "couldn't reach the
 * server" notice is shown — never raw JSON, never a server error
 * code. Nothing here throws.
 *
 * Flows (all local when disconnected):
 *  1. Google: button tap -> `AppState.localSignIn("VybeD User", "google")`.
 *     No Credential Manager call, no ID token. `needsProfileSetup` is
 *     set so the profile form shows right after.
 *  2. Profile setup after first login (name, DOB, country, gender,
 *     language, avatar, terms): saved locally via
 *     `AppState.applyLocalProfile(...)`; avatar bytes stay on-device
 *     (upload comes with the backend).
 *
 * Google sign-in is a local placeholder until the backend lands — the
 * debug-build applicationIdSuffix note from the server flow no longer
 * applies (there is no Google server login now).
 */
data class LoginUiState(
    val busy: Boolean = false,
    val error: String? = null,
    /** True after a local login whose profile is not complete yet. */
    val needsProfileSetup: Boolean = false,
)

/** Profile save is local now: `saveProfile()` calls `AppState.applyLocalProfile`. Avatar upload comes with the backend. */
const val TODO_PROFILE_SAVE: String = "Profile save is local now (saveProfile -> AppState.applyLocalProfile). Avatar upload comes with the backend."

/** Generic notice for a failed answer — never a raw error code or JSON. */
const val SERVER_UNAVAILABLE: String = "Connection failed, dobara try karo"

class LoginViewModel(
    private val appState: AppState,
    private val backendApi: BackendApi? = null,
    /** LiveKit wiring (2026-12-08): server session ka JWT yahan save hota hai. */
    private val sessionStore: SessionStore? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    /**
     * Applies a server session to [AppState] (real user id, balances,
     * VIP level). Returns false — and changes NOTHING — when the
     * session has no usable user.
     */
    private fun applySession(response: SessionResponse, provider: String): Boolean {
        val user = response.user ?: return false
        // LiveKit wiring (2026-12-08): server session ka JWT save karo
        // — bina iske voice join ki koshish hi nahi hoti. Token khaali
        // ho to purana token rehta hai (logout par VybeDApp saaf karta hai).
        response.token?.takeIf { it.isNotBlank() }?.let { sessionStore?.setSessionToken(it) }
        return appState.applyServerSession(user, provider)
    }

    /**
     * Saves the first-login profile form locally
     * (`AppState.applyLocalProfile`). On success clears
     * `needsProfileSetup` so the app enters Home. The picked avatar
     * bytes are NOT sent anywhere — they stay on-device until the
     * backend avatar upload lands.
     *
     * Batch 1e wiring: with a client attached the profile is also
     * pushed to the server (`saveUserProfile` + `setUserLanguage`
     * via [AppState.syncProfileToServer]). A failed push never
     * undoes the local save — the local profile is the last-known
     * state and the app still enters Home.
     */
    fun saveProfile(
        displayName: String,
        dateOfBirth: String,
        countryCode: String?,
        countryName: String?,
        flagEmoji: String?,
        gender: String?,
        language: String?,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_uiState.value.busy) return
        if (displayName.trim().isEmpty()) {
            _uiState.update { it.copy(error = "Enter your name") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                // LOCAL PLACEHOLDER — backend later. Positional args on
                // purpose: no coupling to the parallel AppState's
                // parameter names, only to the argument order.
                appState.applyLocalProfile(
                    displayName.trim(),
                    dateOfBirth,
                    countryCode,
                    countryName,
                    gender,
                    language,
                )
                if (backendApi != null) {
                    appState.syncProfileToServer(
                        displayName = displayName.trim(),
                        dateOfBirth = dateOfBirth,
                        countryCode = countryCode,
                        countryName = countryName,
                        flagEmoji = flagEmoji,
                        gender = gender,
                        language = language,
                    )
                }
                _uiState.update { it.copy(needsProfileSetup = false) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /**
     * Lets the user enter the app now and finish the profile later
     * (Me -> Edit Profile). Local only — nothing is saved.
     */
    fun enterWithoutSavingProfile() {
        _uiState.update { it.copy(needsProfileSetup = false) }
    }

    // ------------------------------------------------------------------
    // Google sign-in (LOCAL PLACEHOLDER — backend later)
    // ------------------------------------------------------------------

    /**
     * Google sign-in, local placeholder: no Credential Manager call,
     * no ID token — just a local sign-in as "VybeD User" with
     * `needsProfileSetup = true` so the profile form shows next.
     * Returns true when the local sign-in was applied.
     * The [activity] parameter is kept for API compatibility with
     * [LoginScreen]; it is unused until the real Google flow lands.
     *
     * Batch 1e wiring: when a client is attached AND the caller
     * supplies a real Google ID token ([idToken] — the live Google
     * sign-in supplies it at connect time; no token is fetched
     * here), `startGoogleSession(idToken)` runs instead and the
     * server session is applied. A null/not-ok answer signs nobody
     * in and shows a generic error. Without a token the local
     * placeholder runs exactly as before.
     */
    fun signInWithGoogle(
        activity: Activity,
        idToken: String? = null,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                if (backendApi != null && !idToken.isNullOrBlank()) {
                    val session = startGoogleSessionOnServer(backendApi, idToken)
                    if (session != null && applySession(session, "google")) {
                        _uiState.update { it.copy(needsProfileSetup = session.needsProfileSetup) }
                        onDone(true)
                    } else {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                    }
                    return@launch
                }
                // LOCAL PLACEHOLDER — backend later.
                appState.localSignIn("VybeD User", "google")
                _uiState.update { it.copy(needsProfileSetup = true) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // ------------------------------------------------------------------
    // ------------------------------------------------------------------
    // ------------------------------------------------------------------
    companion object {

        fun factory(
            appState: AppState,
            backendApi: BackendApi? = null,
            sessionStore: SessionStore? = null,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
                        return LoginViewModel(appState, backendApi, sessionStore) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (LoginWiringTest).
// Same contract as the AppState helpers: null client = disconnected
// (the caller keeps its exact local behaviour); a null answer, a
// not-ok answer, or a thrown exception all return null — never throw.
// ---------------------------------------------------------------------------

/** `POST /api/session/google` — server session for a Google ID token. */
suspend fun startGoogleSessionOnServer(api: BackendApi?, idToken: String?): SessionResponse? {
    if (api == null || idToken.isNullOrBlank()) return null
    val response = runCatching { api.startGoogleSession(idToken) }.getOrNull()
    return response?.takeIf { it.ok }
}
