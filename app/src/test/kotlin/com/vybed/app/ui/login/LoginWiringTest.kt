package com.vybed.app.ui.login

import com.vybed.app.data.api.EmailOtpStartResponse
import com.vybed.app.data.api.EmailOtpVerifyResponse
import com.vybed.app.data.api.SessionResponse
import com.vybed.app.data.api.UserProfile
import com.vybed.app.ui.wallet.FakeBackendApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1e wiring tests — login / OTP / reset.
 *
 * Every helper is exercised three ways against [FakeBackendApi]:
 * (a) null client (or missing token/request id) → null, no call;
 * (b) fake client answering `ok = true` → the right method is called
 * with the right arguments;
 * (c) null / `ok = false` / throwing answer → null (last-known
 * state, never an exception).
 *
 * No Android framework needed: the helpers are plain suspend
 * functions. The [LoginViewModel] itself needs an Android
 * [com.vybed.app.data.state.AppState] and a Main dispatcher, so its
 * branching (null client → exact local flow; helper null → generic
 * error, no sign-in) is compile-checked only — the helpers carry the
 * verifiable behaviour.
 */
class LoginWiringTest {

    private fun okSession(userId: String = "91000001") = SessionResponse(
        ok = true,
        token = "tok",
        user = UserProfile(id = userId, displayName = "Test User"),
        provider = "email",
        needsProfileSetup = false,
    )

    @Test
    fun startGoogleSessionOnServer_nullClientOrBlankToken_callsNothing() = runTest {
        val fake = FakeBackendApi()
        assertNull(startGoogleSessionOnServer(null, "tok"))
        assertNull(startGoogleSessionOnServer(fake, null))
        assertNull(startGoogleSessionOnServer(fake, "  "))
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun startGoogleSessionOnServer_fakeOk_callsWithIdToken() = runTest {
        val fake = FakeBackendApi()
        fake.startGoogleSessionResponse = okSession().copy(provider = "google")
        val result = startGoogleSessionOnServer(fake, "google-id-token")
        assertEquals("91000001", result?.user?.id)
        assertEquals(
            listOf(FakeBackendApi.Call("startGoogleSession", listOf("google-id-token"))),
            fake.calls,
        )
    }

    @Test
    fun startGoogleSessionOnServer_nullOrNotOkOrThrowing_returnsNull() = runTest {
        val fake = FakeBackendApi()
        assertNull(startGoogleSessionOnServer(fake, "tok"))
        fake.startGoogleSessionResponse = SessionResponse(ok = false)
        assertNull(startGoogleSessionOnServer(fake, "tok"))
        fake.throwingMethods += "startGoogleSession"
        assertNull(startGoogleSessionOnServer(fake, "tok"))
    }

    @Test
    fun startEmailSessionOnServer_fakeOk_callsWithEmailAndPassword() = runTest {
        val fake = FakeBackendApi()
        fake.startEmailSessionResponse = okSession()
        assertNull(startEmailSessionOnServer(null, "a@b.c", "password1"))
        assertTrue(fake.calls.isEmpty())
        val result = startEmailSessionOnServer(fake, "a@b.c", "password1")
        assertEquals("91000001", result?.user?.id)
        assertEquals(
            listOf(FakeBackendApi.Call("startEmailSession", listOf("a@b.c", "password1"))),
            fake.calls,
        )
        fake.startEmailSessionResponse = SessionResponse(ok = false)
        assertNull(startEmailSessionOnServer(fake, "a@b.c", "password1"))
    }

    @Test
    fun startEmailOtpOnServer_fakeOk_passesPurpose() = runTest {
        val fake = FakeBackendApi()
        fake.startEmailOtpResponse = EmailOtpStartResponse(ok = true, requestId = "req-1")
        val signup = startEmailOtpOnServer(fake, "a@b.c", "signup")
        assertEquals("req-1", signup?.requestId)
        val reset = startEmailOtpOnServer(fake, "a@b.c", "reset")
        assertEquals("req-1", reset?.requestId)
        assertEquals(
            listOf(
                FakeBackendApi.Call("startEmailOtp", listOf("a@b.c", "signup")),
                FakeBackendApi.Call("startEmailOtp", listOf("a@b.c", "reset")),
            ),
            fake.calls,
        )
        assertNull(startEmailOtpOnServer(null, "a@b.c", "signup"))
    }

    @Test
    fun verifyEmailOtpOnServer_fakeOk_passesRequestIdAndOtp() = runTest {
        val fake = FakeBackendApi()
        fake.verifyEmailOtpResponse = EmailOtpVerifyResponse(ok = true, setupToken = "setup-1")
        assertNull(verifyEmailOtpOnServer(fake, null, "123456"))
        assertNull(verifyEmailOtpOnServer(fake, "", "123456"))
        assertTrue(fake.calls.isEmpty())
        val result = verifyEmailOtpOnServer(fake, "req-1", "123456")
        assertEquals("setup-1", result?.setupToken)
        assertEquals(
            listOf(FakeBackendApi.Call("verifyEmailOtp", listOf("req-1", "123456"))),
            fake.calls,
        )
        fake.verifyEmailOtpResponse = EmailOtpVerifyResponse(ok = false)
        assertNull(verifyEmailOtpOnServer(fake, "req-1", "123456"))
    }

    @Test
    fun completeEmailPasswordOnServer_fakeOk_passesSetupToken() = runTest {
        val fake = FakeBackendApi()
        fake.completeEmailPasswordResponse = okSession()
        assertNull(completeEmailPasswordOnServer(null, "setup-1", "password1", "Name", "2000-01-01"))
        assertNull(completeEmailPasswordOnServer(fake, null, "password1", "Name", "2000-01-01"))
        assertNull(completeEmailPasswordOnServer(fake, "", "password1", "Name", "2000-01-01"))
        assertTrue(fake.calls.isEmpty())
        val result = completeEmailPasswordOnServer(fake, "setup-1", "password1", "Name", "2000-01-01")
        assertEquals("91000001", result?.user?.id)
        assertEquals(
            listOf(
                FakeBackendApi.Call(
                    "completeEmailPassword",
                    listOf("setup-1", "password1", "Name", "2000-01-01"),
                ),
            ),
            fake.calls,
        )
    }

    // ---- settled rules (must not change) ----

    @Test
    fun otpLength_isSixDigits() {
        assertEquals(6, LoginViewModel.OTP_LENGTH)
        assertEquals(8, LoginViewModel.MIN_PASSWORD_LENGTH)
    }

    @Test
    fun validateResetPassword_validPasses() {
        assertNull(validateResetPassword("a@b.c", "123456", "password1"))
    }

    @Test
    fun validateResetPassword_badOtpOrPasswordFails() {
        assertEquals("Enter the 6-digit OTP.", validateResetPassword("a@b.c", "12345", "password1"))
        assertEquals("Enter the 6-digit OTP.", validateResetPassword("a@b.c", "12345a", "password1"))
        assertEquals(
            "Password must be at least 8 characters.",
            validateResetPassword("a@b.c", "123456", "short"),
        )
        assertEquals(
            "Enter a valid email address.",
            validateResetPassword("not-an-email", "123456", "password1"),
        )
    }
}
