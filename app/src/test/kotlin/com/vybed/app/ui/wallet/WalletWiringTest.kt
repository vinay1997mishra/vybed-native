package com.vybed.app.ui.wallet

import com.vybed.app.data.api.CoinsHistoryResponse
import com.vybed.app.data.api.ConvertDiamondsResponse
import com.vybed.app.data.api.DiamondsHistoryResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.data.api.RoleWallet
import com.vybed.app.data.api.RoleWalletCredentialResponse
import com.vybed.app.data.api.RoleWalletDetailResponse
import com.vybed.app.data.api.RoleWalletTransferResponse
import com.vybed.app.data.api.SaveProfileRequest
import com.vybed.app.data.api.SaveProfileResponse
import com.vybed.app.data.api.UserProfile
import com.vybed.app.data.api.UserProfileResponse
import com.vybed.app.data.api.WalletResponse
import com.vybed.app.data.state.fetchWalletBalances
import com.vybed.app.data.state.saveProfileOnServer
import com.vybed.app.data.state.walletBalancesFromResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1e wiring tests — wallet / diamonds / role wallet.
 *
 * Every helper is exercised three ways against [FakeBackendApi]:
 * (a) null client → local behaviour (null result, no call recorded);
 * (b) fake client answering `ok = true` → the right method is called
 * with the right arguments and the mapped result comes back;
 * (c) null / `ok = false` / throwing answer → last-known state
 * (null result, never an exception).
 *
 * No Android framework needed: the helpers are plain suspend
 * functions and the fake is a pure [BackendApi] implementation.
 */
class WalletWiringTest {

    // ---- wallet balances (AppState.refreshWallet path) ----

    @Test
    fun walletBalancesFromResponse_okMapsCoinsAndDiamonds() {
        val response = WalletResponse(
            ok = true,
            wallet = UserProfile(id = "u1", coins = 8_000_000L, diamonds = 120L),
        )
        assertEquals(8_000_000L to 120L, walletBalancesFromResponse(response))
    }

    @Test
    fun walletBalancesFromResponse_notOkOrMissingIsNull() {
        assertNull(walletBalancesFromResponse(null))
        assertNull(walletBalancesFromResponse(WalletResponse(ok = false)))
        assertNull(walletBalancesFromResponse(WalletResponse(ok = true, wallet = null)))
        assertNull(
            walletBalancesFromResponse(
                WalletResponse(ok = true, wallet = UserProfile(id = "u1", coins = null, diamonds = 5L)),
            ),
        )
        assertNull(
            walletBalancesFromResponse(
                WalletResponse(ok = true, wallet = UserProfile(id = "u1", coins = 5L, diamonds = null)),
            ),
        )
    }

    @Test
    fun fetchWalletBalances_nullClient_callsNothing() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchWalletBalances(null, "u1"))
        assertNull(fetchWalletBalances(fake, null))
        assertNull(fetchWalletBalances(fake, ""))
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun fetchWalletBalances_fakeOk_callsWalletWithUserId() = runTest {
        val fake = FakeBackendApi()
        fake.walletResponse = WalletResponse(
            ok = true,
            wallet = UserProfile(id = "u1", coins = 8_000_000L, diamonds = 120L),
        )
        assertEquals(8_000_000L to 120L, fetchWalletBalances(fake, "u1"))
        assertEquals(listOf(FakeBackendApi.Call("wallet", listOf("u1"))), fake.calls)
    }

    @Test
    fun fetchWalletBalances_nullOrNotOkOrThrowing_keepsLastKnown() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchWalletBalances(fake, "u1"))
        assertEquals(1, fake.calls.size)

        fake.walletResponse = WalletResponse(ok = false)
        assertNull(fetchWalletBalances(fake, "u1"))

        fake.throwingMethods += "wallet"
        assertNull(fetchWalletBalances(fake, "u1"))
    }

    // ---- profile save ----

    @Test
    fun saveProfileOnServer_nullClient_callsNothing() = runTest {
        val fake = FakeBackendApi()
        val request = SaveProfileRequest("u1", "Name", "2000-01-01")
        assertNull(saveProfileOnServer(null, request))
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun saveProfileOnServer_fakeOk_callsSaveUserProfileWithRequest() = runTest {
        val fake = FakeBackendApi()
        fake.saveUserProfileResponse = SaveProfileResponse(ok = true)
        val request = SaveProfileRequest(
            userId = "u1",
            displayName = "Name",
            dateOfBirth = "2000-01-01",
            countryCode = "IN",
            countryName = "India",
            gender = "Male",
            language = "English",
        )
        assertEquals(fake.saveUserProfileResponse, saveProfileOnServer(fake, request))
        assertEquals(listOf(FakeBackendApi.Call("saveUserProfile", listOf(request))), fake.calls)
    }

    @Test
    fun saveProfileOnServer_notOkOrThrowing_returnsNull() = runTest {
        val fake = FakeBackendApi()
        val request = SaveProfileRequest("u1", "Name", "2000-01-01")
        fake.saveUserProfileResponse = SaveProfileResponse(ok = false)
        assertNull(saveProfileOnServer(fake, request))
        fake.throwingMethods += "saveUserProfile"
        assertNull(saveProfileOnServer(fake, request))
    }

    // ---- coins history + profile role ----

    @Test
    fun fetchCoinsHistory_fakeOk_callsCoinsHistory() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchCoinsHistory(null, "u1"))
        assertTrue(fake.calls.isEmpty())

        fake.coinsHistoryResponse = CoinsHistoryResponse(ok = true, currentCoins = 42L)
        val result = fetchCoinsHistory(fake, "u1")
        assertEquals(42L, result?.currentCoins)
        assertEquals(listOf(FakeBackendApi.Call("coinsHistory", listOf("u1"))), fake.calls)

        fake.coinsHistoryResponse = CoinsHistoryResponse(ok = false)
        assertNull(fetchCoinsHistory(fake, "u1"))
    }

    @Test
    fun fetchProfileRole_fakeOk_returnsRoleWithoutRecordingVisit() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchProfileRole(null, "u1"))
        assertTrue(fake.calls.isEmpty())

        fake.userProfileResponse = UserProfileResponse(
            ok = true,
            user = UserProfile(id = "u1", role = "merchant"),
        )
        assertEquals("merchant", fetchProfileRole(fake, "u1"))
        assertEquals(
            listOf(FakeBackendApi.Call("userProfile", listOf("u1", false))),
            fake.calls,
        )
    }

    @Test
    fun fetchProfileRole_noRoleOrNotOk_returnsNull() = runTest {
        val fake = FakeBackendApi()
        fake.userProfileResponse = UserProfileResponse(ok = true, user = UserProfile(id = "u1"))
        assertNull(fetchProfileRole(fake, "u1"))
        fake.userProfileResponse = UserProfileResponse(ok = false)
        assertNull(fetchProfileRole(fake, "u1"))
    }

    // ---- diamonds history + convert ----

    @Test
    fun fetchDiamondsHistory_fakeOk_callsDiamondsHistory() = runTest {
        val fake = FakeBackendApi()
        fake.diamondsHistoryResponse = DiamondsHistoryResponse(ok = true, currentDiamonds = 120L)
        assertEquals(120L, fetchDiamondsHistory(fake, "u1")?.currentDiamonds)
        assertEquals(listOf(FakeBackendApi.Call("diamondsHistory", listOf("u1"))), fake.calls)
        assertNull(fetchDiamondsHistory(null, "u1"))
    }

    @Test
    fun convertDiamondsOnServer_fakeOk_callsConvertWithAmount() = runTest {
        val fake = FakeBackendApi()
        fake.convertDiamondsResponse = ConvertDiamondsResponse(
            ok = true, diamonds = 100L, coins = 60L, currentDiamonds = 20L, currentCoins = 60L,
        )
        val result = convertDiamondsOnServer(fake, "u1", 100L)
        assertEquals(60L, result?.coins)
        assertEquals(listOf(FakeBackendApi.Call("convertDiamonds", listOf("u1", 100L))), fake.calls)
    }

    @Test
    fun convertDiamondsOnServer_nullClientOrNotOk_returnsNull() = runTest {
        val fake = FakeBackendApi()
        assertNull(convertDiamondsOnServer(null, "u1", 100L))
        assertTrue(fake.calls.isEmpty())
        fake.convertDiamondsResponse = ConvertDiamondsResponse(ok = false)
        assertNull(convertDiamondsOnServer(fake, "u1", 100L))
        fake.throwingMethods += "convertDiamonds"
        assertNull(convertDiamondsOnServer(fake, "u1", 100L))
    }

    // ---- role wallet ----

    @Test
    fun fetchRoleWalletDetail_fakeOk_callsDetailWithType() = runTest {
        val fake = FakeBackendApi()
        fake.roleWalletDetailResponse = RoleWalletDetailResponse(
            ok = true,
            wallet = RoleWallet(walletType = "merchant", balanceCoins = 5_000L, credentialSet = true),
        )
        val result = fetchRoleWalletDetail(fake, "u1", "merchant")
        assertEquals(5_000L, result?.wallet?.balanceCoins)
        assertEquals(
            listOf(FakeBackendApi.Call("roleWalletDetail", listOf("u1", "merchant"))),
            fake.calls,
        )
        assertNull(fetchRoleWalletDetail(null, "u1", "merchant"))
    }

    @Test
    fun setRoleWalletCredentialOnServer_fakeOk_passesOldCredential() = runTest {
        val fake = FakeBackendApi()
        fake.setRoleWalletCredentialResponse = RoleWalletCredentialResponse(ok = true, walletType = "coin_seller")
        val result = setRoleWalletCredentialOnServer(fake, "u1", "coin_seller", "1234", "0000")
        assertEquals("coin_seller", result?.walletType)
        assertEquals(
            listOf(
                FakeBackendApi.Call(
                    "setRoleWalletCredential",
                    listOf("u1", "coin_seller", "1234", "0000"),
                ),
            ),
            fake.calls,
        )
        assertNull(setRoleWalletCredentialOnServer(null, "u1", "coin_seller", "1234", null))
        fake.setRoleWalletCredentialResponse = RoleWalletCredentialResponse(ok = false)
        assertNull(setRoleWalletCredentialOnServer(fake, "u1", "coin_seller", "1234", null))
    }

    @Test
    fun transferRoleWalletCoinsOnServer_fakeOk_passesReceiverAndAmount() = runTest {
        val fake = FakeBackendApi()
        fake.roleWalletCoinTransferResponse = RoleWalletTransferResponse(ok = true)
        val result = transferRoleWalletCoinsOnServer(
            fake, "u1", "merchant", "91000001", "coin_seller", 1_000L, "secret-credential",
        )
        assertTrue(result?.ok == true)
        assertEquals(1, fake.calls.size)
        val call = fake.calls.single()
        assertEquals("roleWalletCoinTransfer", call.method)
        // First six args are fixed; the seventh is a fresh idempotency key.
        assertEquals(
            listOf("u1", "merchant", "91000001", "coin_seller", 1_000L, "secret-credential"),
            call.args.dropLast(1),
        )
        val key = call.args.last() as String
        assertTrue(key.matches(Regex("""\d+-\d+-\d+""")))
    }

    @Test
    fun transferRoleWalletCoinsOnServer_nullClientOrNotOk_returnsNull() = runTest {
        val fake = FakeBackendApi()
        assertNull(
            transferRoleWalletCoinsOnServer(fake, null, "merchant", "r1", null, 10L, "x"),
        )
        assertNull(
            transferRoleWalletCoinsOnServer(null, "u1", "merchant", "r1", null, 10L, "x"),
        )
        assertTrue(fake.calls.isEmpty())
        fake.roleWalletCoinTransferResponse = RoleWalletTransferResponse(ok = false)
        assertNull(
            transferRoleWalletCoinsOnServer(fake, "u1", "merchant", "r1", null, 10L, "x"),
        )
    }

    // ---- diamond exchange math (settled: 100 = 60, multiples of 5) ----

    @Test
    fun diamondExchange_rateIs100To60() {
        assertEquals(60L, DiamondExchange.coinsForDiamonds(100L))
        assertEquals(3L, DiamondExchange.coinsForDiamonds(5L))
        assertEquals(0L, DiamondExchange.coinsForDiamonds(0L))
    }

    @Test
    fun diamondExchange_onlyMultiplesOf5AreExact() {
        assertTrue(DiamondExchange.isExactAmount(5L))
        assertTrue(DiamondExchange.isExactAmount(100L))
        assertFalse(DiamondExchange.isExactAmount(7L))
        assertFalse(DiamondExchange.isExactAmount(0L))
        assertFalse(DiamondExchange.isExactAmount(-5L))
    }

    // ---- PIN / credential rules (settled, must not change) ----

    @Test
    fun pinRules_fiveFailsLockFor15Minutes() {
        assertEquals(5, PIN_MAX_FAILURES)
        assertEquals(15L * 60L * 1000L, PIN_LOCK_MS)
        val locked = recordPinAttempt(
            PinAttemptState(failures = 4, lockedUntilMs = 0L),
            matched = false,
            nowMs = 1_000L,
        )
        assertTrue(isPinLocked(locked, 1_000L))
        assertEquals(1_000L + PIN_LOCK_MS, locked.lockedUntilMs)
        assertFalse(isPinLocked(locked, 1_000L + PIN_LOCK_MS))
    }
}
