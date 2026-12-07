package com.vybed.app.ui.login

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.SaveProfileRequest
import com.vybed.app.data.api.SessionResponse
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Login ViewModel — mirrors the Dart `LoginScreen` + `AppState` auth flow
 * (`login_screen.dart`, `app_state.dart`).
 *
 * Flows:
 *  1. Google: web client id comes from the backend (`authConfig`,
 *     `GET /api/auth/config` -> `google_web_client_id`) — never hardcoded —
 *     then Credential Manager returns an ID token, sent to `startGoogleSession`
 *     (`POST /api/session/google`, body `id_token`).
 *  2. Email + password: `startEmailSession` (`POST /api/session/email/login`).
 *  3. Email OTP signup: `startEmailOtp` (`POST /api/session/email/start`,
 *     purpose "signup" -> `request_id`) -> 6-digit OTP -> `verifyEmailOtp`
 *     (`POST /api/session/email/verify` -> `setup_token`) -> password
 *     (min 8 chars, confirmed) -> `completeEmailPassword`
 *     (`POST /api/session/email/complete`, with display name + DOB).
 *  4. Profile setup after first login (name, DOB, country, gender,
 *     language, avatar, terms): the Dart flow saves it with
 *     `POST /api/users/profile` (`saveUserProfile`). That call is NOT in
 *     the Phase 1 data contract, so the form collects everything but the
 *     save itself is a TODO — see [TODO_PROFILE_SAVE] and the Phase 1
 *     report. The email-signup path saves name + DOB through
 *     `completeEmailPassword`, which IS wired.
 *
 * ---------------------------------------------------------------------------
 * RECONCILED (Phase 1 assembly) — the data layer exists now
 * (`com.vybed.app.data.api`); the real method/type names are:
 * - `suspend fun authConfig(): AuthConfig?`
 *   `AuthConfig.googleWebClientId: String` (JSON `google_web_client_id`).
 * - `suspend fun startEmailOtp(email: String, purpose: String): EmailOtpStartResponse?`
 *   (`ok`, `error`, `requestId` <- `request_id`).
 * - `suspend fun verifyEmailOtp(requestId: String, otp: String): EmailOtpVerifyResponse?`
 *   (`ok`, `error`, `setupToken` <- `setup_token`).
 * - `suspend fun startEmailSession(email: String, password: String): SessionResponse?`
 * - `suspend fun startGoogleSession(idToken: String): SessionResponse?`
 * - `suspend fun completeEmailPassword(setupToken: String, password: String,
 *       displayName: String?, dateOfBirth: String?): SessionResponse?`
 *   `SessionResponse(ok, token, user: UserProfile?, provider, isNewUser,
 *   needsProfileSetup, error)`.
 * All model types live in `com.vybed.app.data.api` next to `BackendApi`.
 *
 * Session apply: the data layer does NOT persist sessions inside the
 * API client — [applySession] below applies a successful login
 * response directly via [AppState.applySession] (token + user +
 * provider). [AppState.restoreSession] is only for app relaunch.
 * ---------------------------------------------------------------------------
 *
 * KNOWN ISSUE (not silently fixed): the debug build has
 * `applicationIdSuffix ".debug"` (`app/build.gradle.kts`), so the debug
 * app id is `com.vybed.app.debug`, but Google Sign-In is registered for
 * `com.vybed.app`. A debug login may therefore fail with
 * `invalid_google_audience` ("Google Login configuration does not match
 * this app build"). The suffix was deliberately NOT changed here.
 */
data class LoginUiState(
    val busy: Boolean = false,
    val error: String? = null,
    /** True after a login whose server response says profile setup is due. */
    val needsProfileSetup: Boolean = false,
    /** True while the email-signup draft (profile form first) is open. */
    val emailSignupDraft: Boolean = false,
    val pendingSignupEmail: String = "",
)

/** Profile save is wired: `saveProfile()` in this file calls `POST /api/users/profile`. */
const val TODO_PROFILE_SAVE: String = "Profile save is wired (saveProfile). Avatar upload still rides POST /api/users/avatar (Phase 2)."

class LoginViewModel(
    private val api: BackendApi,
    private val appState: AppState,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var googleWebClientId: String? = null
    private var otpRequestId: String = ""
    private var otpSetupToken: String = ""

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun setEmailSignupDraft(draft: Boolean, email: String = "") {
        _uiState.update { it.copy(emailSignupDraft = draft, pendingSignupEmail = email) }
    }

    /**
     * Saves the first-login profile form (`POST /api/users/profile`).
     * On success clears `needsProfileSetup` so the app enters Home.
     * Avatar upload is separate (`POST /api/users/avatar`, Phase 2) —
     * the picked avatar bytes are NOT sent here.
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
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val userId = appState.userId.value
                if (userId.isNullOrBlank()) {
                    _uiState.update { it.copy(error = "Login could not be completed.") }
                    onDone(false)
                    return@launch
                }
                val saved = runCatching {
                    api.saveUserProfile(
                        SaveProfileRequest(
                            userId = userId,
                            displayName = displayName,
                            dateOfBirth = dateOfBirth,
                            countryCode = countryCode,
                            countryName = countryName,
                            flagEmoji = flagEmoji,
                            gender = gender,
                            language = language,
                        ),
                    )
                }.getOrNull()
                if (saved?.ok != true) {
                    _uiState.update {
                        it.copy(
                            error = saved?.error?.replace('_', ' ')
                                ?: "Profile could not be saved.",
                        )
                    }
                    onDone(false)
                    return@launch
                }
                _uiState.update { it.copy(needsProfileSetup = false) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /**
     * Phase 1 escape hatch for a first-login profile whose save failed
     * (or a server without profile support): lets the user enter the app
     * now and finish the profile later (Me -> Edit Profile, Phase 2).
    fun enterWithoutSavingProfile() {
        _uiState.update { it.copy(needsProfileSetup = false, emailSignupDraft = false) }
    }

    // ------------------------------------------------------------------
    // Google sign-in
    // ------------------------------------------------------------------

    /**
     * Google sign-in. Fetches the web client id from the backend first
     * (Dart `_ensureGoogleSignInInitialized`), then Credential Manager.
     * Returns true when the session was applied.
     */
    fun signInWithGoogle(activity: Activity, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val clientId = ensureGoogleWebClientId()
                if (clientId.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            busy = false,
                            error = "Google Login is not configured on the server yet.",
                        )
                    }
                    onDone(false)
                    return@launch
                }
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(clientId)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val result = CredentialManager.create(activity)
                    .getCredential(activity, request)
                val credential = result.credential
                val idToken = try {
                    GoogleIdTokenCredential.createFrom(credential.data).idToken
                } catch (_: Exception) {
                    null
                }
                if (idToken.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(busy = false, error = "Google did not return a valid sign-in token.")
                    }
                    onDone(false)
                    return@launch
                }
                val session = runCatching { api.startGoogleSession(idToken) }.getOrNull()
                val ok = applySession(session, providerFallback = "google")
                onDone(ok)
            } catch (e: Exception) {
                // Includes user-cancelled Credential Manager flow.
                val cancelled = e.message?.contains("canceled", ignoreCase = true) == true ||
                    e.message?.contains("cancelled", ignoreCase = true) == true
                _uiState.update {
                    it.copy(
                        busy = false,
                        error = if (cancelled) {
                            "Google Login could not be completed. Please try again."
                        } else {
                            "Google Login failed. Please try again."
                        },
                    )
                }
                onDone(false)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    private suspend fun ensureGoogleWebClientId(): String? {
        googleWebClientId?.takeIf { it.isNotBlank() }?.let { return it }
        val config = runCatching { api.authConfig() }.getOrNull()
        googleWebClientId = config?.googleWebClientId?.trim()?.takeIf { it.isNotEmpty() }
        return googleWebClientId
    }

    // ------------------------------------------------------------------
    // Email + password login
    // ------------------------------------------------------------------

    fun signInWithEmail(email: String, password: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val session = runCatching { api.startEmailSession(email, password) }.getOrNull()
                if (session == null) {
                    _uiState.update { it.copy(error = "Email login could not connect to VybeD.") }
                    onDone(false)
                    return@launch
                }
                val ok = applySession(session, providerFallback = "email")
                onDone(ok)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Email OTP signup: start -> verify -> complete
    // ------------------------------------------------------------------

    /** Sends the signup OTP. Returns true when the server accepted the email. */
    fun startEmailSignup(email: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val started = runCatching { api.startEmailOtp(email, "signup") }.getOrNull()
                if (started?.ok != true) {
                    _uiState.update {
                        it.copy(error = started?.error ?: "OTP could not be sent")
                    }
                    onDone(false)
                    return@launch
                }
                val requestId = started.requestId?.trim().orEmpty()
                if (requestId.isEmpty()) {
                    _uiState.update { it.copy(error = "OTP could not be sent") }
                    onDone(false)
                    return@launch
                }
                otpRequestId = requestId
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Verifies the 6-digit OTP. Returns true when the server accepted it. */
    fun verifyEmailOtp(otp: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val verified = runCatching {
                    api.verifyEmailOtp(otpRequestId, otp)
                }.getOrNull()
                if (verified?.ok != true) {
                    _uiState.update {
                        it.copy(error = verified?.error ?: "OTP verification failed")
                    }
                    onDone(false)
                    return@launch
                }
                val token = verified.setupToken?.trim().orEmpty()
                if (token.isEmpty()) {
                    _uiState.update { it.copy(error = "OTP verification failed") }
                    onDone(false)
                    return@launch
                }
                otpSetupToken = token
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /** Creates the email account. Name + DOB are saved with the signup (Dart parity). */
    fun completeEmailSignup(
        password: String,
        name: String,
        dateOfBirth: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                val session = runCatching {
                    api.completeEmailPassword(otpSetupToken, password, name, dateOfBirth)
                }.getOrNull()
                if (session == null) {
                    _uiState.update { it.copy(error = "Email account could not be created.") }
                    onDone(false)
                    return@launch
                }
                val ok = applySession(session, providerFallback = "email")
                if (ok) {
                    // Signup done: the draft is closed; any remaining
                    // profile fields (country/gender/language) are saved
                    // via the profile form (TODO_PROFILE_SAVE).
                    _uiState.update { it.copy(emailSignupDraft = false, pendingSignupEmail = "") }
                }
                onDone(ok)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    /**
     * Applies a successful auth response: persists it via
     * [AppState.applySession] (token + user + provider) and flips
     * `isAuthenticated`. Returns false (with a mapped error) when the
     * server rejected the login or the response carries no usable
     * session. `providerFallback` is used when the server omits the
     * provider string ("google" / "email").
     */
    private fun applySession(
        session: SessionResponse?,
        providerFallback: String,
    ): Boolean {
        if (session == null) {
            _uiState.update { it.copy(error = "Login could not be completed.") }
            return false
        }
        if (!session.ok) {
            _uiState.update { it.copy(error = mapAuthError(session.error)) }
            return false
        }
        val token = session.token?.trim().orEmpty()
        val user = session.user
        if (token.isEmpty() || user == null) {
            _uiState.update { it.copy(error = "Login could not be completed.") }
            return false
        }
        val provider = session.provider?.trim()?.takeIf { it.isNotEmpty() } ?: providerFallback
        appState.applySession(token, user, provider)
        _uiState.update { it.copy(needsProfileSetup = session.needsProfileSetup) }
        return true
    }

    /** User-facing messages for the server error codes (Dart parity). */
    private fun mapAuthError(code: String?): String = when (code?.trim()) {
        "invalid_email_or_password" -> "Email or VybeD password is incorrect."
        "user_banned" -> "This account is banned."
        "user_suspended" -> "This account is suspended."
        "setup_token_expired" -> "Email verification expired. Verify the OTP again."
        "email_already_registered" -> "This email already has a VybeD ID."
        "password_length" -> "Password must be at least 8 characters."
        "session_secret_not_configured" ->
            "Login server setup is incomplete. Please try again after the server update."
        "google_auth_not_configured" -> "Google Login is not configured on the server yet."
        "invalid_google_audience" ->
            "Google Login configuration does not match this app build."
        "invalid_google_token" -> "Google sign-in token was rejected. Please sign in again."
        "google_identity_conflict" ->
            "This email ID is linked to a different Google account. Sign in with the original Google account or use Email / Gmail Login."
        "google_email_not_verified" -> "This Google account email is not verified."
        "google_session_storage_failed" ->
            "Login storage is being repaired on the server. Please try again."
        "google_session_policy_failed" ->
            "Login reached the server but account checks could not finish."
        "google_session_token_failed" ->
            "Login reached the server but the session token could not be created."
        null, "" -> "Login could not be completed."
        else -> code.replace('_', ' ')
    }

    companion object {
        fun factory(api: BackendApi, appState: AppState): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
                        return LoginViewModel(api, appState) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}
