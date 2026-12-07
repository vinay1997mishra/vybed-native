package com.vybed.app.ui.login

import android.app.Activity
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Login ViewModel — LOCAL-ONLY (app-only build, no backend, no server).
 *
 * LOCAL PLACEHOLDER — backend later: every flow below signs in against
 * the on-device [AppState] only. There is no network call anywhere in
 * this file — no Credential Manager token, no OTP SMS/email, no session
 * token. When the backend lands, these same public methods get wired to
 * the real API and this header gets rewritten; the UI ([LoginScreen])
 * does not change.
 *
 * Flows (all local):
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

class LoginViewModel(
    private val appState: AppState,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    // LOCAL PLACEHOLDER — backend later: no OTP is ever sent; any
    // 6-digit code is accepted locally once the signup email passed
    // validation. This flag only guards the signup order
    // (verify before complete) inside this ViewModel.
    private var otpVerified: Boolean = false

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    fun setEmailSignupDraft(draft: Boolean, email: String = "") {
        _uiState.update { it.copy(emailSignupDraft = draft, pendingSignupEmail = email) }
    }

    /**
     * Saves the first-login profile form locally
     * (`AppState.applyLocalProfile`). On success clears
     * `needsProfileSetup` so the app enters Home. The picked avatar
     * bytes are NOT sent anywhere — they stay on-device until the
     * backend avatar upload lands.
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
     */
    fun signInWithGoogle(activity: Activity, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.busy) return
        viewModelScope.launch {
            _uiState.update { it.copy(busy = true, error = null) }
            try {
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

        fun factory(appState: AppState): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(LoginViewModel::class.java)) {
                        return LoginViewModel(appState) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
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
