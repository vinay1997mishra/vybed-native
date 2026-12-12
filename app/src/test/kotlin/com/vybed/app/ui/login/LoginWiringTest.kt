package com.vybed.app.ui.login

import com.vybed.app.data.api.AuthConfig
import com.vybed.app.data.api.SessionResponse
import com.vybed.app.data.api.UserProfile
import com.vybed.app.ui.wallet.FakeBackendApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1e wiring tests — Google login only (email login removed).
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
        provider = "google",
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
    fun fetchGoogleWebClientId_okConfig_returnsId_elseNull() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchGoogleWebClientId(null))
        assertNull(fetchGoogleWebClientId(fake))
        fake.authConfigResponse = AuthConfig(ok = true, googleWebClientId = "web-id")
        assertEquals("web-id", fetchGoogleWebClientId(fake))
        fake.authConfigResponse = AuthConfig(ok = true, googleWebClientId = "  ")
        assertNull(fetchGoogleWebClientId(fake))
        fake.throwingMethods += "authConfig"
        assertNull(fetchGoogleWebClientId(fake))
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

}
