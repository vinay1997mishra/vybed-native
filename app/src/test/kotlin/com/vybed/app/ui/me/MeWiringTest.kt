package com.vybed.app.ui.me

import com.vybed.app.data.api.BindInvitationResponse
import com.vybed.app.data.api.IdLevelResponse
import com.vybed.app.data.api.IdLevelStatus
import com.vybed.app.data.api.InviteBinding
import com.vybed.app.data.api.InviteSummaryResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.data.api.SocialStats
import com.vybed.app.data.api.SocialStatsResponse
import com.vybed.app.data.api.SocialUserRow
import com.vybed.app.data.api.PurchaseUniqueIdResponse
import com.vybed.app.data.api.UniqueIdCatalogEntry
import com.vybed.app.data.api.UniqueIdCatalogResponse
import com.vybed.app.data.api.VipDailyRewardResponse
import com.vybed.app.data.api.VipStatus
import com.vybed.app.data.api.VipStatusResponse
import com.vybed.app.data.api.VisitorsResponse
import com.vybed.app.data.api.WeeklySignInClaimResponse
import com.vybed.app.data.api.WeeklySignInResponse
import com.vybed.app.data.api.WithdrawInviteDollarsResponse
import com.vybed.app.ui.wallet.FakeBackendApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1e wiring tests — Me screens (weekly / welcome / ID level /
 * unique ID / invite / visitors / VIP daily reward / social stats).
 *
 * Every helper is exercised three ways against [FakeBackendApi]:
 * (a) null client → null, no call recorded;
 * (b) fake client answering `ok = true` → the right method is called
 * with the right arguments and the mapped result comes back;
 * (c) null / `ok = false` / throwing answer → null (last-known
 * state, never an exception).
 *
 * No Android framework needed: the helpers are plain suspend / pure
 * functions. The composables themselves are compile-checked only.
 */
class MeWiringTest {

    // ---- weekly sign-in ----

    @Test
    fun fetchWeeklySignInStatus_fakeOk_callsStatus() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchWeeklySignInStatus(null, "u1"))
        assertTrue(fake.calls.isEmpty())
        fake.weeklySignInStatusResponse = WeeklySignInResponse(
            ok = true, currentDay = 3, claimedThrough = 2, claimedToday = false, canClaim = true,
            rewards = listOf(1_000_000L, 700_000L, 1_000_000L, 1_200_000L, 1_000_000L, 1_400_000L, 2_000_000L),
        )
        val result = fetchWeeklySignInStatus(fake, "u1")
        assertEquals(3, result?.currentDay)
        assertEquals(
            listOf(FakeBackendApi.Call("weeklySignInStatus", listOf("u1"))),
            fake.calls,
        )
        fake.weeklySignInStatusResponse = WeeklySignInResponse(ok = false)
        assertNull(fetchWeeklySignInStatus(fake, "u1"))
    }

    @Test
    fun claimWeeklySignInOnServer_duplicateFlagSurvives() = runTest {
        val fake = FakeBackendApi()
        fake.claimWeeklySignInResponse = WeeklySignInClaimResponse(
            ok = true, duplicate = true, reward = 0L, claimedDay = 3, claimedToday = true,
        )
        val result = claimWeeklySignInOnServer(fake, "u1")
        assertTrue(result?.duplicate == true)
        assertEquals(0L, result?.reward)
        assertEquals(
            listOf(FakeBackendApi.Call("claimWeeklySignIn", listOf("u1"))),
            fake.calls,
        )
        fake.claimWeeklySignInResponse = null
        assertNull(claimWeeklySignInOnServer(fake, "u1"))
        fake.throwingMethods += "claimWeeklySignIn"
        assertNull(claimWeeklySignInOnServer(fake, "u1"))
    }

    // ---- welcome pack (via vipStatus grant_source) ----

    @Test
    fun fetchVipStatus_fakeOk_callsVipStatus() = runTest {
        val fake = FakeBackendApi()
        assertNull(fetchVipStatus(null, "u1"))
        assertTrue(fake.calls.isEmpty())
        fake.vipStatusResponse = VipStatusResponse(
            ok = true,
            vip = VipStatus(grantSource = "welcome_pack", grantExpiresAt = 1_800_000_000_000L),
        )
        val result = fetchVipStatus(fake, "u1")
        assertEquals("welcome_pack", result?.vip?.grantSource)
        assertEquals(listOf(FakeBackendApi.Call("vipStatus", listOf("u1"))), fake.calls)
        fake.vipStatusResponse = VipStatusResponse(ok = false)
        assertNull(fetchVipStatus(fake, "u1"))
    }

    // ---- VIP daily reward ----

    @Test
    fun fetchVipDailyRewardStatus_fakeOk_callsStatus() = runTest {
        val fake = FakeBackendApi()
        fake.vipDailyRewardStatusResponse = VipDailyRewardResponse(
            ok = true, eligible = true, level = 5, amountCoins = 10_000L, claimedToday = false,
        )
        val result = fetchVipDailyRewardStatus(fake, "u1")
        assertEquals(10_000L, result?.amountCoins)
        assertEquals(
            listOf(FakeBackendApi.Call("vipDailyRewardStatus", listOf("u1"))),
            fake.calls,
        )
        assertNull(fetchVipDailyRewardStatus(null, "u1"))
    }

    @Test
    fun claimVipDailyRewardOnServer_fakeOk_callsClaim() = runTest {
        val fake = FakeBackendApi()
        fake.claimVipDailyRewardResponse = VipDailyRewardResponse(
            ok = true, eligible = true, claimedToday = true, reward = 10_000L,
        )
        val result = claimVipDailyRewardOnServer(fake, "u1")
        assertEquals(10_000L, result?.reward)
        assertEquals(
            listOf(FakeBackendApi.Call("claimVipDailyReward", listOf("u1"))),
            fake.calls,
        )
        fake.claimVipDailyRewardResponse = VipDailyRewardResponse(ok = false)
        assertNull(claimVipDailyRewardOnServer(fake, "u1"))
    }

    // ---- ID level ----

    @Test
    fun fetchIdLevelStatus_fakeOk_callsStatus() = runTest {
        val fake = FakeBackendApi()
        fake.idLevelStatusResponse = IdLevelResponse(
            ok = true,
            level = IdLevelStatus(level = 5, exp = 900L, expToNext = 1_000L, claimedLevels = listOf(1, 2)),
        )
        val result = fetchIdLevelStatus(fake, "u1")
        assertEquals(5, result?.level?.level)
        assertEquals(listOf(1, 2), result?.level?.claimedLevels)
        assertEquals(listOf(FakeBackendApi.Call("idLevelStatus", listOf("u1"))), fake.calls)
        assertNull(fetchIdLevelStatus(null, "u1"))
        fake.idLevelStatusResponse = IdLevelResponse(ok = false)
        assertNull(fetchIdLevelStatus(fake, "u1"))
    }

    @Test
    fun claimIdLevelRewardOnServer_fakeOk_callsClaimWithLevel() = runTest {
        val fake = FakeBackendApi()
        fake.claimIdLevelRewardResponse = OkResponse(ok = true)
        assertTrue(claimIdLevelRewardOnServer(fake, "u1", 3)?.ok == true)
        assertEquals(
            listOf(FakeBackendApi.Call("claimIdLevelReward", listOf("u1", 3))),
            fake.calls,
        )
        fake.claimIdLevelRewardResponse = OkResponse(ok = false)
        assertNull(claimIdLevelRewardOnServer(fake, "u1", 3))
    }

    // ---- unique ID ----

    @Test
    fun uniqueIdItemsFromCatalog_mapsServerEntries() {
        val response = UniqueIdCatalogResponse(
            ok = true,
            uniqueIds = listOf(
                UniqueIdCatalogEntry(publicId = "7777", priceCoins = 0L, durationDays = 30),
                UniqueIdCatalogEntry(publicId = "131313", priceCoins = 500_000L, permanent = true),
                UniqueIdCatalogEntry(publicId = "8888", priceCoins = 100_000L, durationDays = null),
            ),
        )
        val items = uniqueIdItemsFromCatalog(response)
        assertEquals(3, items?.size)
        assertEquals(UniqueIdItem("7777", 0L, 30), items?.get(0))
        assertEquals(UniqueIdItem("131313", 500_000L, 0), items?.get(1))
        // Missing duration defaults to 30 days when not permanent.
        assertEquals(UniqueIdItem("8888", 100_000L, 30), items?.get(2))
    }

    @Test
    fun uniqueIdItemsFromCatalog_nullOrNotOkOrEmptyIsNull() {
        assertNull(uniqueIdItemsFromCatalog(null))
        assertNull(uniqueIdItemsFromCatalog(UniqueIdCatalogResponse(ok = false)))
        assertNull(uniqueIdItemsFromCatalog(UniqueIdCatalogResponse(ok = true, uniqueIds = emptyList())))
        assertNull(
            uniqueIdItemsFromCatalog(
                UniqueIdCatalogResponse(
                    ok = true,
                    uniqueIds = listOf(UniqueIdCatalogEntry(publicId = "")),
                ),
            ),
        )
    }

    @Test
    fun purchaseUniqueIdOnServer_fakeOk_callsPurchase() = runTest {
        val fake = FakeBackendApi()
        assertNull(purchaseUniqueIdOnServer(null, "u1", "7777"))
        assertNull(purchaseUniqueIdOnServer(fake, "u1", ""))
        assertTrue(fake.calls.isEmpty())
        fake.purchaseUniqueIdResponse = PurchaseUniqueIdResponse(
            ok = true, publicId = "7777", durationDays = 30,
        )
        val result = purchaseUniqueIdOnServer(fake, "u1", "7777")
        assertEquals("7777", result?.publicId)
        assertEquals(
            listOf(FakeBackendApi.Call("purchaseUniqueId", listOf("u1", "7777"))),
            fake.calls,
        )
        fake.purchaseUniqueIdResponse = PurchaseUniqueIdResponse(ok = false)
        assertNull(purchaseUniqueIdOnServer(fake, "u1", "7777"))
    }

    // ---- invite ----

    @Test
    fun isValidInviteCode_sevenDigitsFirstNonZero() {
        assertTrue(isValidInviteCode("1234567"))
        assertTrue(isValidInviteCode("9999999"))
        assertFalse(isValidInviteCode("0234567"))
        assertFalse(isValidInviteCode("123456"))
        assertFalse(isValidInviteCode("12345678"))
        assertFalse(isValidInviteCode("12345a7"))
        assertFalse(isValidInviteCode(""))
        assertTrue(isValidInviteCode(" 1234567 "))
    }

    @Test
    fun fetchInviteSummary_fakeOk_callsSummary() = runTest {
        val fake = FakeBackendApi()
        fake.inviteSummaryResponse = InviteSummaryResponse(
            ok = true, invitationCode = "7654321", inviteCount = 4,
            referralDollarBalanceUsdCents = 250L,
        )
        val result = fetchInviteSummary(fake, "u1")
        assertEquals("7654321", result?.invitationCode)
        assertEquals(4, result?.inviteCount)
        assertEquals(listOf(FakeBackendApi.Call("inviteSummary", listOf("u1"))), fake.calls)
        assertNull(fetchInviteSummary(null, "u1"))
        fake.inviteSummaryResponse = InviteSummaryResponse(ok = false)
        assertNull(fetchInviteSummary(fake, "u1"))
    }

    @Test
    fun bindInvitationCodeOnServer_invalidCodeNeverCalls() = runTest {
        val fake = FakeBackendApi()
        assertNull(bindInvitationCodeOnServer(fake, "u1", "0234567"))
        assertNull(bindInvitationCodeOnServer(fake, "u1", "123"))
        assertNull(bindInvitationCodeOnServer(null, "u1", "1234567"))
        assertTrue(fake.calls.isEmpty())
    }

    @Test
    fun bindInvitationCodeOnServer_fakeOk_callsBind() = runTest {
        val fake = FakeBackendApi()
        fake.bindInvitationCodeResponse = BindInvitationResponse(
            ok = true,
            binding = InviteBinding(alreadyBound = false, fixedRewardCoins = 800_000L),
        )
        val result = bindInvitationCodeOnServer(fake, "u1", "1234567")
        assertEquals(800_000L, result?.binding?.fixedRewardCoins)
        assertEquals(
            listOf(FakeBackendApi.Call("bindInvitationCode", listOf("u1", "1234567", null))),

            fake.calls,
        )
        fake.bindInvitationCodeResponse = BindInvitationResponse(ok = false)
        assertNull(bindInvitationCodeOnServer(fake, "u1", "1234567"))
    }

    @Test
    fun withdrawInviteDollarsOnServer_fakeOk_passesCents() = runTest {
        val fake = FakeBackendApi()
        assertNull(withdrawInviteDollarsOnServer(fake, "u1", "", 300L))
        assertNull(withdrawInviteDollarsOnServer(fake, "u1", "p1", 0L))
        assertNull(withdrawInviteDollarsOnServer(null, "u1", "p1", 300L))
        assertTrue(fake.calls.isEmpty())
        fake.withdrawInviteDollarsResponse = WithdrawInviteDollarsResponse(ok = true)
        val result = withdrawInviteDollarsOnServer(fake, "u1", "91000002", 500L)
        assertTrue(result?.ok == true)
        assertEquals(1, fake.calls.size)
        val call = fake.calls.single()
        assertEquals("withdrawInviteDollars", call.method)
        assertEquals(listOf("u1", "91000002", 500L), call.args.dropLast(1))
        val key = call.args.last() as String
        assertTrue(key.matches(Regex("""\d+-\d+-\d+""")))
    }

    // ---- visitors + social stats ----

    @Test
    fun fetchVisitorsSummary_fakeOk_callsSummary() = runTest {
        val fake = FakeBackendApi()
        fake.profileVisitorsSummaryResponse = VisitorsResponse(
            ok = true,
            visitors = listOf(SocialUserRow(userId = "v1", displayName = "Visitor", visitCount = 3L)),
            total = 12L,
        )
        val result = fetchVisitorsSummary(fake, "u1")
        assertEquals(12L, result?.total)
        assertEquals(1, result?.visitors?.size)
        assertEquals(
            listOf(FakeBackendApi.Call("profileVisitorsSummary", listOf("u1"))),
            fake.calls,
        )
        assertNull(fetchVisitorsSummary(null, "u1"))
        fake.profileVisitorsSummaryResponse = VisitorsResponse(ok = false)
        assertNull(fetchVisitorsSummary(fake, "u1"))
    }

    @Test
    fun fetchSocialStats_fakeOk_callsStats() = runTest {
        val fake = FakeBackendApi()
        fake.socialStatsResponse = SocialStatsResponse(
            ok = true,
            stats = SocialStats(followingCount = 7L, followersCount = 9L),
        )
        val result = fetchSocialStats(fake, "u1")
        assertEquals(7L, result?.stats?.followingCount)
        assertEquals(9L, result?.stats?.followersCount)
        assertEquals(listOf(FakeBackendApi.Call("socialStats", listOf("u1"))), fake.calls)
        assertNull(fetchSocialStats(null, "u1"))
        fake.socialStatsResponse = SocialStatsResponse(ok = false)
        assertNull(fetchSocialStats(fake, "u1"))
        fake.throwingMethods += "socialStats"
        assertNull(fetchSocialStats(fake, "u1"))
    }
}
