package com.vybed.app.ui.login

import android.app.Activity
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.EmailOtpStartResponse
import com.vybed.app.data.api.EmailOtpVerifyResponse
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
 *  2. Email + password: `startEmailSession(email, password)`; the
 *     server session (real user id) is applied on `ok`.
 *  3. Email OTP signup: `startEmailOtp` (purpose "signup") ->
 *     `verifyEmailOtp(requestId, otp)` -> `completeEmailPassword`
 *     (setup token). The 6-digit rule is unchanged.
 *  4. Reset password: `startEmailOtp` (purpose "reset") +
 *     `verifyEmailOtp`. There is NO reset-complete endpoint in
 *     `BackendApi` (nor in Flutter's `backend_api.dart`), so the
 *     new password is not saved server-side yet — the local
 *     sign-in after a verified OTP is the last-known behaviour.
 *  5. Profile setup: saved locally as before, then pushed with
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
 *  2. Email + password: local format checks (valid email, password
 *     >= 8 chars) -> local sign-in, profile setup NOT due.
 *  3. Email OTP signup: email format check -> ANY 6-digit OTP is
 *     accepted locally -> password (min 8) + name + DOB -> local
 *     sign-in with the given name/DOB, profile setup NOT due.
 *  4. Profile setup after first login (name, DOB, country, gender,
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
    /** True while the email-signup draft (profile form first) is open. */
    val emailSignupDraft: Boolean = false,
    val pendingSignupEmail: String = "",
)

/** Profile save is local now: `saveProfile()` calls `AppState.applyLocalProfile`. Avatar upload comes with the backend. */
const val TODO_PROFILE_SAVE: String = "Profile save is local now (saveProfile -> AppState.applyLocalProfile). Avatar upload comes with the backend."

/** Generic notice for a failed server answer — never a raw error code or JSON. */
const val SERVER_UNAVAILABLE: String = "Couldn't reach the server. Try again."

class LoginViewModel(
    private val appState: AppState,
    private val backendApi: BackendApi? = null,
    /** LiveKit wiring (2026-12-08): server session ka JWT yahan save hota hai. */
    private val sessionStore: SessionStore? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    // LOCAL PLACEHOLDER — backend later: no OTP is ever sent; any
    // 6-digit code is accepted locally once the signup email passed
    // validation. This flag only guards the signup order
    // (verify before complete) inside this ViewModel.
    private var otpVerified: Boolean = false

    // Server OTP state (Batch 1e wiring): the `request_id` from
    // `startEmailOtp` and the single-use `setup_token` from
    // `verifyEmailOtp`. Both stay null while disconnected.
    private var otpRequestId: String? = null
    private var emailSetupToken: String? = null

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun setEmailSignupDraft(draft: Boolean, email: String = "") {
        _uiState.update { it.copy(emailSignupDraft = draft, pendingSignupEmail = email) }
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
        _uiState.update { it.copy(needsProfileSetup = false, emailSignupDraft = false) }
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
    // Email + password login (LOCAL PLACEHOLDER — backend later)
    // ------------------------------------------------------------------

    /**
     * Email login, local only: validates the email format and the
     * password length (>= 8), then signs in locally. Profile setup is
     * NOT due for an email login.
     *
     * Batch 1e wiring: with a client attached,
     * `startEmailSession(email, password)` runs instead and the
     * server session is applied on `ok`. A null/not-ok answer signs
     * nobody in and shows a generic error — no local fallback
     * sign-in is invented.
     */
    fun signInWithEmail(email: String, password: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(error = "Enter a valid email address.") }
            onDone(false)
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            _uiState.update { it.copy(error = "Password must be at least 8 characters.") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                if (backendApi != null) {
                    val session = startEmailSessionOnServer(backendApi, cleanEmail, password)
                    if (session != null && applySession(session, "email")) {
                        _uiState.update { it.copy(needsProfileSetup = false) }
                        onDone(true)
                    } else {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                    }
                    return@launch
                }
                // LOCAL PLACEHOLDER — backend later: no password is
                // checked against any server; any >= 8-char password
                // signs in locally.
                val displayName = cleanEmail.substringBefore("@")
                    .trim().ifEmpty { "VybeD User" }
                appState.localSignIn(displayName, "email")
                _uiState.update { it.copy(needsProfileSetup = false) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Email OTP signup: start -> verify -> complete (all local)
    // ------------------------------------------------------------------

    /**
     * Starts the signup: local email-format check only.
     * LOCAL PLACEHOLDER — backend later: no OTP is sent anywhere.
     * Returns true when the email looks valid.
     *
     * Batch 1e wiring: with a client attached,
     * `startEmailOtp(email, purpose = "signup")` runs and the
     * `request_id` is kept for the verify step. A null/not-ok
     * answer shows a generic error and no OTP step opens.
     */
    fun startEmailSignup(email: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        val cleanEmail = email.trim()
        if (!isValidEmail(cleanEmail)) {
            _uiState.update { it.copy(error = "Enter a valid email address.") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                otpVerified = false
                otpRequestId = null
                emailSetupToken = null
                if (backendApi != null) {
                    val started = startEmailOtpOnServer(backendApi, cleanEmail, "signup")
                    val requestId = started?.requestId
                    if (requestId.isNullOrBlank()) {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                        return@launch
                    }
                    otpRequestId = requestId
                }
                _uiState.update { it.copy(pendingSignupEmail = cleanEmail) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /**
     * Verifies the 6-digit OTP locally.
     * LOCAL PLACEHOLDER — backend later: ANY 6-digit code is accepted.
     * Returns true when the code is 6 digits.
     *
     * Batch 1e wiring: with a client attached,
     * `verifyEmailOtp(requestId, otp)` runs and the single-use
     * `setup_token` is kept for the complete step. A null/not-ok
     * answer shows a generic error and the OTP is not accepted.
     */
    fun verifyEmailOtp(otp: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        val cleanOtp = otp.trim()
        if (cleanOtp.length != OTP_LENGTH || !cleanOtp.all { it.isDigit() }) {
            _uiState.update { it.copy(error = "Enter the 6-digit OTP.") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                if (backendApi != null) {
                    val requestId = otpRequestId
                    if (requestId.isNullOrBlank()) {
                        _uiState.update { it.copy(error = "Start the signup first.") }
                        onDone(false)
                        return@launch
                    }
                    val verified = verifyEmailOtpOnServer(backendApi, requestId, cleanOtp)
                    val setupToken = verified?.setupToken
                    if (setupToken.isNullOrBlank()) {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                        return@launch
                    }
                    emailSetupToken = setupToken
                }
                // LOCAL PLACEHOLDER — backend later: no server check.
                otpVerified = true
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    /**
     * Creates the email account locally. Name + DOB are saved with the
     * signup (local `applyLocalProfile`), profile setup is NOT due
     * afterwards, and the signup draft closes.
     * LOCAL PLACEHOLDER — backend later: no account is created on any
     * server; the password is not stored or checked anywhere.
     *
     * Batch 1e wiring: with a client attached,
     * `completeEmailPassword(setupToken, password, name, dob)` runs
     * and the server session is applied on `ok` (the local profile
     * is mirrored too, so a local restore still works). A
     * null/not-ok answer creates nothing and shows a generic error.
     */
    fun completeEmailSignup(
        password: String,
        name: String,
        dateOfBirth: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_uiState.value.busy) return
        if (!otpVerified) {
            _uiState.update { it.copy(error = "Verify the OTP first.") }
            onDone(false)
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            _uiState.update { it.copy(error = "Password must be at least 8 characters.") }
            onDone(false)
            return
        }
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(error = "Enter your name") }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                if (backendApi != null) {
                    val setupToken = emailSetupToken
                    if (setupToken.isNullOrBlank()) {
                        _uiState.update { it.copy(error = "Verify the OTP first.") }
                        onDone(false)
                        return@launch
                    }
                    val session = completeEmailPasswordOnServer(
                        backendApi, setupToken, password, cleanName, dateOfBirth,
                    )
                    if (session == null || !applySession(session, "email")) {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                        return@launch
                    }
                    // Mirror the profile locally too.
                    appState.applyLocalProfile(
                        cleanName,
                        dateOfBirth,
                        null,
                        null,
                        null,
                        null,
                    )
                    _uiState.update {
                        it.copy(
                            needsProfileSetup = false,
                            emailSignupDraft = false,
                            pendingSignupEmail = "",
                        )
                    }
                    otpVerified = false
                    otpRequestId = null
                    emailSetupToken = null
                    onDone(true)
                    return@launch
                }
                // LOCAL PLACEHOLDER — backend later (positional args,
                // same reason as in saveProfile).
                appState.localSignIn(cleanName, "email")
                appState.applyLocalProfile(
                    cleanName,
                    dateOfBirth,
                    null,
                    null,
                    null,
                    null,
                )
                _uiState.update {
                    it.copy(
                        needsProfileSetup = false,
                        emailSignupDraft = false,
                        pendingSignupEmail = "",
                    )
                }
                otpVerified = false
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Reset password (LOCAL PLACEHOLDER — backend later)
    // ------------------------------------------------------------------

    /**
     * Resets the password locally: validates the email, the 6-digit
     * OTP (any code is accepted locally, same rule as the signup OTP),
     * and the new password (>= 8 chars, confirmed by the dialog).
     * On success signs in locally with that email.
     * LOCAL PLACEHOLDER — backend later: no OTP is sent, no password
     * is stored or checked anywhere.
     *
     * Batch 1e wiring: with a client attached, `startEmailOtp`
     * (purpose "reset") + `verifyEmailOtp` run first — a real OTP
     * must arrive and verify before the local sign-in. There is NO
     * reset-complete endpoint in `BackendApi` (nor in Flutter's
     * `backend_api.dart`), so the new password itself is not saved
     * server-side yet; that stays a connect-time gap, not a silent
     * local save. A null/not-ok answer signs nobody in.
     */
    fun resetPasswordLocal(
        email: String,
        otp: String,
        newPassword: String,
        onDone: (Boolean) -> Unit = {},
    ) {
        if (_uiState.value.busy) return
        val error = validateResetPassword(email, otp, newPassword)
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
                if (backendApi != null) {
                    val cleanEmail = email.trim()
                    val started = startEmailOtpOnServer(backendApi, cleanEmail, "reset")
                    val requestId = started?.requestId
                    val verified = if (requestId.isNullOrBlank()) {
                        null
                    } else {
                        verifyEmailOtpOnServer(backendApi, requestId, otp.trim())
                    }
                    if (verified?.setupToken.isNullOrBlank()) {
                        _uiState.update { it.copy(error = SERVER_UNAVAILABLE) }
                        onDone(false)
                        return@launch
                    }
                }
                // LOCAL PLACEHOLDER — backend later.
                val displayName = email.trim().substringBefore("@")
                    .trim().ifEmpty { "VybeD User" }
                appState.localSignIn(displayName, "email")
                _uiState.update { it.copy(needsProfileSetup = false) }
                onDone(true)
            } finally {
                _uiState.update { it.copy(busy = false) }
            }
        }
    }

    // ------------------------------------------------------------------
    // Local validation helpers
    // ------------------------------------------------------------------

    private fun isValidEmail(email: String): Boolean =
        email.isNotBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()

    companion object {
        const val MIN_PASSWORD_LENGTH: Int = 8
        const val OTP_LENGTH: Int = 6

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

/** `POST /api/session/email/login` — server session for email + password. */
suspend fun startEmailSessionOnServer(
    api: BackendApi?,
    email: String,
    password: String,
): SessionResponse? {
    if (api == null) return null
    val response = runCatching { api.startEmailSession(email, password) }.getOrNull()
    return response?.takeIf { it.ok }
}

/** `POST /api/session/email/start` — request an OTP (`purpose` "signup" or "reset"). */
suspend fun startEmailOtpOnServer(
    api: BackendApi?,
    email: String,
    purpose: String,
): EmailOtpStartResponse? {
    if (api == null) return null
    val response = runCatching { api.startEmailOtp(email, purpose) }.getOrNull()
    return response?.takeIf { it.ok }
}

/** `POST /api/session/email/verify` — verify a 6-digit OTP, get a setup token. */
suspend fun verifyEmailOtpOnServer(
    api: BackendApi?,
    requestId: String?,
    otp: String,
): EmailOtpVerifyResponse? {
    if (api == null || requestId.isNullOrBlank()) return null
    val response = runCatching { api.verifyEmailOtp(requestId, otp) }.getOrNull()
    return response?.takeIf { it.ok }
}

/** `POST /api/session/email/complete` — finish an email signup with the setup token. */
suspend fun completeEmailPasswordOnServer(
    api: BackendApi?,
    setupToken: String?,
    password: String,
    displayName: String?,
    dateOfBirth: String?,
): SessionResponse? {
    if (api == null || setupToken.isNullOrBlank()) return null
    val response = runCatching {
        api.completeEmailPassword(setupToken, password, displayName, dateOfBirth)
    }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * Pure reset-password validation (unit-tested): returns the error
 * message, or null when email + OTP + new password are all valid.
 * The OTP rule matches the local signup rule — any 6 digits.
 *
 * NOTE: this deliberately does NOT use `android.util.Patterns`
 * (that class is a stub in JVM unit tests and throws at runtime
 * there); the email check is a plain local rule — one "@", a dot in
 * the domain, nothing blank around it.
 */
fun validateResetPassword(email: String, otp: String, newPassword: String): String? {
    if (!isValidEmailFormat(email)) {
        return "Enter a valid email address."
    }
    val cleanOtp = otp.trim()
    if (cleanOtp.length != LoginViewModel.OTP_LENGTH || !cleanOtp.all { it.isDigit() }) {
        return "Enter the 6-digit OTP."
    }
    if (newPassword.length < LoginViewModel.MIN_PASSWORD_LENGTH) {
        return "Password must be at least 8 characters."
    }
    return null
}

/** Plain JVM-safe email-format check (see [validateResetPassword]). */
fun isValidEmailFormat(email: String): Boolean {
    val clean = email.trim()
    if (clean.isEmpty() || clean.contains(" ")) return false
    val at = clean.indexOf("@")
    if (at <= 0 || at != clean.lastIndexOf("@")) return false
    val domain = clean.substring(at + 1)
    val dot = domain.indexOf(".")
    return dot > 0 && dot < domain.length - 1
}
