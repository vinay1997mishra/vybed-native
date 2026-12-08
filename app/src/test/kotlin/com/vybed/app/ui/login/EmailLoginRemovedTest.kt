package com.vybed.app.ui.login

import com.vybed.app.data.api.BackendApi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Email login is removed — login is Google-only.
 *
 * These tests pin the removal down so it cannot silently come back:
 * no email/OTP/password member on the login ViewModel or its UI state,
 * no email session/OTP helper, no email method on [BackendApi], no
 * email model class, and no email dialog on the login screen. The
 * Google flow they replaced is still present and still wired.
 *
 * Pure reflection — no Android runtime, no Compose runtime needed
 * beyond loading the classes under test.
 */
class EmailLoginRemovedTest {

    private fun assertNoEmailNames(owner: String, names: Collection<String>) {
        for (banned in listOf("email", "otp", "password")) {
            assertFalse(
                "$owner still has a '$banned' member: ${names.filter { it.contains(banned, ignoreCase = true) }}",
                names.any { it.contains(banned, ignoreCase = true) },
            )
        }
    }

    @Test
    fun loginViewModel_hasNoEmailOtpOrPasswordMembers() {
        val names = LoginViewModel::class.java.declaredMethods.map { it.name } +
            LoginViewModel::class.java.declaredFields.map { it.name }
        assertNoEmailNames("LoginViewModel", names)
        assertTrue(names.contains("signInWithGoogle"))
        assertTrue(names.contains("saveProfile"))
        assertTrue(names.contains("enterWithoutSavingProfile"))
    }

    @Test
    fun loginUiState_hasNoEmailDraftFields() {
        val names = LoginUiState::class.java.declaredFields.map { it.name }
        assertNoEmailNames("LoginUiState", names)
        assertTrue(names.contains("needsProfileSetup"))
    }

    @Test
    fun loginWiringHelpers_onlyGoogleRemains() {
        val facade = Class.forName("com.vybed.app.ui.login.LoginViewModelKt")
        val names = facade.declaredMethods.map { it.name }
        assertNoEmailNames("LoginViewModelKt", names)
        assertTrue(names.contains("startGoogleSessionOnServer"))
    }

    @Test
    fun backendApi_hasNoEmailMethods() {
        val names = BackendApi::class.java.declaredMethods.map { it.name }
        assertNoEmailNames("BackendApi", names)
        assertTrue(names.contains("startGoogleSession"))
        assertTrue(names.contains("bindGoogleIdentity"))
    }

    @Test
    fun emailModelClasses_areGone_googleSessionRemains() {
        for (gone in listOf(
            "EmailOtpStartRequest",
            "EmailOtpStartResponse",
            "EmailOtpVerifyRequest",
            "EmailOtpVerifyResponse",
            "EmailCompleteRequest",
            "EmailLoginRequest",
        )) {
            try {
                Class.forName("com.vybed.app.data.api.$gone")
                fail("$gone still exists")
            } catch (expected: ClassNotFoundException) {
                // Removed — expected.
            }
        }
        Class.forName("com.vybed.app.data.api.GoogleSessionRequest")
        Class.forName("com.vybed.app.data.api.SessionResponse")
    }

    @Test
    fun loginScreen_hasNoEmailDialogs() {
        val facade = Class.forName("com.vybed.app.ui.login.LoginScreenKt")
        val names = facade.declaredMethods.map { it.name }
        assertNoEmailNames("LoginScreenKt", names)
        assertTrue(names.contains("LoginScreen"))
    }
}
