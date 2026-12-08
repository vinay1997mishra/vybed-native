package com.vybed.app.ui.family

import com.vybed.app.data.api.CreateFamilyResponse
import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.FamilyCheckInResponse
import com.vybed.app.data.api.FamilyDetailFamily
import com.vybed.app.data.api.FamilyDetailResponse
import com.vybed.app.data.api.FamilyJoinRequestResponse
import com.vybed.app.data.api.FamilyJoinRequestRow
import com.vybed.app.data.api.FamilyJoinResolveResponse
import com.vybed.app.data.api.FamilyLeaveResponse
import com.vybed.app.data.api.FamilyLevelInfo
import com.vybed.app.data.api.FamilyListResponse
import com.vybed.app.data.api.FamilyListRow
import com.vybed.app.data.api.FamilyLuckyDrawRecordsResponse
import com.vybed.app.data.api.FamilyLuckyWheelSpinResponse
import com.vybed.app.data.api.FamilyMemberRow
import com.vybed.app.data.api.FamilyMonthlyRankingResponse
import com.vybed.app.data.api.FamilyNoticeResponse
import com.vybed.app.data.api.FamilyRoomSummary
import com.vybed.app.data.api.FamilySetRoleResponse
import com.vybed.app.data.api.FamilyStateFamily
import com.vybed.app.data.api.FamilyStateResponse
import com.vybed.app.data.api.FamilyTaskProgressResponse
import com.vybed.app.data.api.FamilyTaskStatusRow
import com.vybed.app.data.api.FamilyTasksResponse
import com.vybed.app.data.api.FamilyTrendPostRow
import com.vybed.app.data.api.FamilyTrendsResponse
import com.vybed.app.data.api.FamilyVaultHistoryRow
import com.vybed.app.data.api.FamilyVaultResponse
import com.vybed.app.data.api.FamilyWalletTransferRow
import com.vybed.app.data.api.FamilyWalletTransfersResponse
import com.vybed.app.data.api.FamilyWeeklyResponse
import com.vybed.app.data.api.FamilyWheelState
import com.vybed.app.data.api.LikeFamilyTrendPostResponse
import com.vybed.app.data.api.CreateFamilyTrendPostResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.data.api.SendFamilyCoinsResponse
import com.vybed.app.data.api.UpdateFamilyNameTagResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wiring tests for the Batch 1d Family/CP/Social work (audit §5).
 *
 * Everything here runs against [FamilyRemote] — the Context-free
 * wiring layer [FamilyStore] delegates to — plus the pure response
 * mappers, with a [FakeBackendApi] standing in for the server. The
 * store itself needs Android prefs, so it is NOT instantiated here;
 * its wrappers are thin delegation over exactly the methods tested
 * below (compile-checked by CI).
 *
 * The three cases the task requires, per call:
 * (a) null client -> no call, local state unchanged;
 * (b) fake client -> the right BackendApi method, right args;
 * (c) null / not-ok response -> last-known state kept.
 */
class FamilyWiringTest {

    private val userId = "user-1"

    private fun localFamily() = Family(
        id = "fam-1",
        name = "Local Fam",
        tag = "LOC",
        level = 5,
        exp = 100L,
        members = listOf(
            FamilyMember("user-1", "Me", FamilyRole.OWNER, 1000L, isYou = true),
            FamilyMember("u2", "Zara", FamilyRole.MEMBER, 500L),
        ),
        walletBalance = 1000L,
        tasks = defaultFamilyTasks(),
    )

    // ---- (a) null client: nothing is called, local state is untouched ----

    @Test
    fun `null api is disconnected and makes no calls`() = runTest {
        val remote = FamilyRemote(null)
        assertFalse(remote.isConnected)
        val local = localFamily()
        assertNull(remote.refreshState(userId, local))
        assertNull(remote.refreshList())
        assertNull(remote.refreshDetail("fam-1", local, userId))
        assertNull(remote.refreshTasks(local))
        assertNull(remote.refreshVault("fam-1", local))
        assertNull(remote.refreshTrends("fam-1", local))
        assertNull(remote.refreshTransfers(userId))
        assertNull(remote.createFamily(userId, "N", "T", true, null))
        assertNull(remote.requestJoin(userId, "fam-9"))
        assertNull(remote.resolveJoin(userId, "u9", true))
        assertNull(remote.setRole(userId, "u2", FamilyRole.MANAGER))
        assertFalse(remote.removeMember(userId, "u2"))
        assertNull(remote.leave(userId))
        assertNull(remote.sendCoins("u2", 500L))
        assertEquals(FamilyCheckInResult(null, null), remote.checkIn(userId, local))
        assertEquals(FamilyWheelSpin(null, null), remote.spinWheel(userId, "fam-1", local))
        assertNull(remote.reportTaskProgress(userId, "stay", 1))
        assertNull(remote.postTrend(userId, "hello"))
        assertNull(remote.likeTrend(userId, "p1"))
        assertFalse(remote.updateNotice(userId, "hi"))
        assertNull(remote.updateNameTag(userId, "New", "NEW"))
        assertNull(remote.monthlyRanking("fam-1", "charm"))
        assertNull(remote.weekly("fam-1"))
        assertNull(remote.drawRecords("fam-1"))
        // And the local family object is exactly what it was.
        assertEquals(localFamily(), local)
    }

    @Test
    fun `null response mappers keep the local family unchanged`() {
        val local = localFamily()
        assertEquals(FamilyCheckInResult(null, null), applyFamilyCheckIn(local, null))
        assertEquals(FamilyWheelSpin(null, null), applyWheelSpin(local, null))
        assertNull(applyFamilyDetail(local, FamilyDetailResponse(ok = false), userId))
        assertNull(applyFamilyTasks(local, null))
        assertNull(applyFamilyVault(local, null))
        assertNull(applyFamilyTrends(local, "fam-1", null))
        assertNull(transfersFromServer(null, userId))
        assertEquals(localFamily(), local)
    }

    // ---- (b) + (c) state / list ----

    @Test
    fun `refreshState calls familyState and maps the server family`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyState"] = {
            FamilyStateResponse(
                ok = true,
                family = FamilyStateFamily(
                    id = "fam-9",
                    name = "Royal",
                    tag = "ROY",
                    leaderUserId = "user-1",
                    experience = 9_000_000L,
                    walletCoins = 50_000L,
                    level = 7,
                    myRole = "leader",
                ),
                members = listOf(
                    FamilyMemberRow(userId = "user-1", role = "leader", displayName = "Me"),
                    FamilyMemberRow(userId = "u2", role = "admin", displayName = "Zara"),
                ),
                joinRequests = listOf(
                    FamilyJoinRequestRow(userId = "u9", displayName = "Rohan"),
                ),
                availableFamilies = emptyList(),
            )
        }
        val local = localFamily()
        val sync = FamilyRemote(fake).refreshState(userId, local)
        assertEquals(listOf(userId), fake.lastCall("familyState")?.args)
        assertNotNull(sync)
        val family = sync!!.family!!
        assertEquals("Royal", family.name)
        assertEquals(7, family.level)
        assertEquals(9_000_000L, family.exp)
        assertEquals(50_000L, family.walletBalance)
        assertEquals(FamilyRole.OWNER, family.members[0].role)
        assertTrue(family.members[0].isYou)
        assertEquals(FamilyRole.ADMIN, family.members[1].role)
        // The server member rows carry no EXP: the local
        // contributions are preserved (1000 / 500), not zeroed.
        assertEquals(1000L, family.members[0].contribution)
        assertEquals(500L, family.members[1].contribution)
        assertEquals("u9", family.joinRequests[0].userId)
        assertEquals("Rohan", family.joinRequests[0].name)
        // Local-only state survives the merge.
        assertEquals(local.tasks, family.tasks)
        assertTrue(sync.available.isEmpty())
    }

    @Test
    fun `refreshState null and not-ok responses keep local`() = runTest {
        val fake = FakeBackendApi()
        val remote = FamilyRemote(fake)
        // No handler: the fake returns null (transport failure).
        assertNull(remote.refreshState(userId, localFamily()))
        assertTrue(fake.wasCalled("familyState"))
        // Not-ok: an error body, also kept.
        fake.handlers["familyState"] = { FamilyStateResponse(ok = false, error = "forbidden") }
        assertNull(remote.refreshState(userId, localFamily()))
    }

    @Test
    fun `refreshState with no server family keeps local but updates the join list`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyState"] = {
            FamilyStateResponse(
                ok = true,
                family = null,
                availableFamilies = listOf(
                    FamilyListRow(
                        id = "fam-a",
                        name = "Alpha",
                        tag = "ALP",
                        leaderUserId = "u5",
                        leaderName = "Kabir",
                        experience = 100L,
                        memberCount = 44,
                        level = FamilyLevelInfo(level = 3),
                    ),
                ),
            )
        }
        val sync = FamilyRemote(fake).refreshState(userId, localFamily())
        assertNotNull(sync)
        assertNull(sync!!.family)
        assertEquals(1, sync.available.size)
        assertEquals("Alpha", sync.available[0].name)
        assertEquals(3, sync.available[0].level)
        assertEquals(44, sync.available[0].memberCount)
        assertEquals("Kabir", sync.available[0].members[0].name)
    }

    @Test
    fun `refreshList calls familyList and maps rows`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyList"] = {
            FamilyListResponse(
                ok = true,
                families = listOf(
                    FamilyListRow(
                        id = "fam-a",
                        name = "Alpha",
                        tag = "ALP",
                        leaderUserId = "u5",
                        leaderName = "Kabir",
                        experience = 100L,
                        memberCount = 44,
                        level = FamilyLevelInfo(level = 3),
                    ),
                ),
            )
        }
        val list = FamilyRemote(fake).refreshList()
        assertEquals(listOf(null), fake.lastCall("familyList")?.args)
        assertEquals(1, list!!.size)
        assertEquals(44, list[0].memberCount)
    }

    // ---- check-in ----

    @Test
    fun `checkIn fresh applies server coins and server EXP`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyCheckIn"] = {
            FamilyCheckInResponse(ok = true, alreadyCheckedIn = false, expAwarded = 405_000L, coinsAwarded = 8_100L)
        }
        val local = localFamily()
        val result = FamilyRemote(fake).checkIn(userId, local)
        assertEquals(listOf(userId), fake.lastCall("familyCheckIn")?.args)
        assertEquals(8_100L, result.coinsAwarded)
        val merged = result.family!!
        assertEquals(1000L + 8_100L, merged.walletBalance)
        assertEquals(todayString(), merged.lastCheckInDate)
        // Batch 3: the server EXP (+405,000) IS added locally now —
        // the total-EXP table makes the level-up loop correct.
        assertEquals(100L + 405_000L, merged.exp)
        assertEquals(5, merged.level)
        val signIn = merged.tasks.first { it.id == "signIn" }
        assertEquals(1, signIn.progress)
        assertTrue(signIn.claimed) // awarded already — never payable twice
    }

    @Test
    fun `checkIn already checked in marks today without coins or EXP`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyCheckIn"] = {
            FamilyCheckInResponse(ok = true, alreadyCheckedIn = true, expAwarded = 405_000L, coinsAwarded = 0L)
        }
        val result = FamilyRemote(fake).checkIn(userId, localFamily())
        assertNull(result.coinsAwarded)
        val merged = result.family!!
        assertEquals(1000L, merged.walletBalance)
        assertEquals(todayString(), merged.lastCheckInDate)
        // The original exp_awarded is NOT added a second time.
        assertEquals(100L, merged.exp)
        assertTrue(merged.tasks.first { it.id == "signIn" }.claimed)
    }

    // ---- wheel ----

    @Test
    fun `spinWheel win applies prize and marks server spins used`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyLuckyWheelSpin"] = {
            FamilyLuckyWheelSpinResponse(
                ok = true,
                coins = 5_000L,
                drawsLeft = 2,
                drawsTotal = 5,
                topPrize = 20_000L,
                segments = listOf(100L, 200L, 500L, 1_000L, 2_000L, 5_000L, 10_000L, 20_000L),
            )
        }
        val result = FamilyRemote(fake).spinWheel(userId, "fam-1", localFamily())
        val args = fake.lastCall("familyLuckyWheelSpin")?.args!!
        assertEquals(listOf(userId, "fam-1"), args.take(2))
        assertTrue((args[2] as String).matches(Regex("""\d+-\d+-\d+""")))
        assertEquals(5_000L, result.coins)
        val merged = result.family!!
        assertEquals(1000L + 5_000L, merged.walletBalance)
        assertEquals("+5000 coins", merged.lastWheelPrize)
        assertEquals(0, merged.serverSpinsLeft)
        assertEquals(todayString(), merged.wheelSpinsDate)
        // A wheel spin completes no daily task (the 6 server rows
        // have no wheel row).
        assertEquals(localFamily().tasks, merged.tasks)
    }

    @Test
    fun `spinWheel already spun remembers zero left without touching the wallet`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyLuckyWheelSpin"] = {
            FamilyLuckyWheelSpinResponse(ok = false, error = "already_spun")
        }
        val result = FamilyRemote(fake).spinWheel(userId, "fam-1", localFamily())
        assertNull(result.coins)
        val merged = result.family!!
        assertEquals(0, merged.serverSpinsLeft)
        assertEquals(todayString(), merged.wheelSpinsDate)
        assertEquals(1000L, merged.walletBalance)
    }

    @Test
    fun `spinWheel other errors keep local`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyLuckyWheelSpin"] = {
            FamilyLuckyWheelSpinResponse(ok = false, error = "no_draws_left")
        }
        assertEquals(FamilyWheelSpin(null, null), FamilyRemote(fake).spinWheel(userId, "fam-1", localFamily()))
    }

    // ---- roles ----

    @Test
    fun `role mapping round-trips server strings`() {
        assertEquals(FamilyRole.OWNER, familyRoleFromServer("leader"))
        assertEquals(FamilyRole.MANAGER, familyRoleFromServer("manager"))
        assertEquals(FamilyRole.ADMIN, familyRoleFromServer("admin"))
        assertEquals(FamilyRole.MEMBER, familyRoleFromServer("member"))
        assertEquals(FamilyRole.MEMBER, familyRoleFromServer("weird"))
        assertEquals(FamilyRole.MEMBER, familyRoleFromServer(null))
        assertEquals("leader", familyRoleToServer(FamilyRole.OWNER))
        assertEquals("manager", familyRoleToServer(FamilyRole.MANAGER))
        assertEquals("admin", familyRoleToServer(FamilyRole.ADMIN))
        assertEquals("member", familyRoleToServer(FamilyRole.MEMBER))
    }

    // ---- create / join / resolve / roles / leave / send ----

    @Test
    fun `createFamily calls with name tag approval and no logo`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["createFamily"] = {
            CreateFamilyResponse(ok = true, familyId = "fam-new", priceCoins = 0L, free = true)
        }
        val response = FamilyRemote(fake).createFamily(userId, "New Fam", "NEW", true, null)
        val args = fake.lastCall("createFamily")?.args!!
        assertEquals(listOf(userId, "New Fam", "NEW", true, null), args.take(5))
        assertTrue((args[5] as String).matches(Regex("""\d+-\d+-\d+""")))
        assertEquals("fam-new", response?.familyId)
    }

    @Test
    fun `requestJoin joined vs applied`() = runTest {
        val fake = FakeBackendApi()
        val remote = FamilyRemote(fake)
        fake.handlers["requestFamilyJoin"] = { FamilyJoinRequestResponse(ok = true, joined = true) }
        assertTrue(remote.requestJoin(userId, "fam-9")!!.joined)
        assertEquals(listOf(userId, "fam-9"), fake.lastCall("requestFamilyJoin")?.args)
        fake.handlers["requestFamilyJoin"] = { FamilyJoinRequestResponse(ok = true, joined = false) }
        assertFalse(remote.requestJoin(userId, "fam-9")!!.joined)
    }

    @Test
    fun `resolveJoin setRole removeMember leave call with the right args`() = runTest {
        val fake = FakeBackendApi()
        val remote = FamilyRemote(fake)
        fake.handlers["resolveFamilyJoin"] = { FamilyJoinResolveResponse(ok = true, approved = true) }
        fake.handlers["setFamilyRole"] = { FamilySetRoleResponse(ok = true, role = "manager") }
        fake.handlers["removeFamilyMember"] = { OkResponse(ok = true) }
        fake.handlers["leaveFamily"] = { FamilyLeaveResponse(ok = true, disbanded = false) }
        assertTrue(remote.resolveJoin(userId, "u9", true)!!.ok)
        assertEquals(listOf(userId, "u9", true), fake.lastCall("resolveFamilyJoin")?.args)
        assertEquals("manager", remote.setRole(userId, "u2", FamilyRole.MANAGER)?.role)
        assertEquals(listOf(userId, "u2", "manager"), fake.lastCall("setFamilyRole")?.args)
        assertTrue(remote.removeMember(userId, "u2"))
        assertEquals(listOf(userId, "u2"), fake.lastCall("removeFamilyMember")?.args)
        assertTrue(remote.leave(userId)!!.ok)
        assertEquals(listOf(userId), fake.lastCall("leaveFamily")?.args)
    }

    @Test
    fun `sendCoins calls with receiver id and coins`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["sendFamilyCoins"] = {
            SendFamilyCoinsResponse(ok = true, transferId = "t1", receiverUserId = "u2", coins = 500L)
        }
        val response = FamilyRemote(fake).sendCoins("u2", 500L)
        val args = fake.lastCall("sendFamilyCoins")?.args!!
        assertEquals(listOf("u2", 500L), args.take(2))
        assertTrue(response!!.ok)
    }

    // ---- trends / tasks ----

    @Test
    fun `postTrend returns the server post id and likeTrend returns the liked state`() = runTest {
        val fake = FakeBackendApi()
        val remote = FamilyRemote(fake)
        fake.handlers["createFamilyTrendPost"] = {
            CreateFamilyTrendPostResponse(ok = true, postId = "post-7")
        }
        fake.handlers["likeFamilyTrendPost"] = {
            LikeFamilyTrendPostResponse(ok = true, liked = true)
        }
        assertEquals("post-7", remote.postTrend(userId, "hello"))
        assertEquals(listOf(userId, "hello"), fake.lastCall("createFamilyTrendPost")?.args)
        assertEquals(true, remote.likeTrend(userId, "post-7"))
        assertEquals(listOf(userId, "post-7"), fake.lastCall("likeFamilyTrendPost")?.args)
        // A not-ok answer keeps local (null = no change).
        fake.handlers["likeFamilyTrendPost"] = {
            LikeFamilyTrendPostResponse(ok = false, error = "family_post_not_found")
        }
        assertNull(remote.likeTrend(userId, "post-7"))
    }

    @Test
    fun `reportTaskProgress calls with kind and minutes`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["familyTaskProgress"] = {
            FamilyTaskProgressResponse(ok = true, kind = "stay", minutes = 1, threshold = 20, awarded = false)
        }
        val response = FamilyRemote(fake).reportTaskProgress(userId, "stay", 1)
        assertEquals(listOf(userId, "stay", 1), fake.lastCall("familyTaskProgress")?.args)
        assertEquals(20, response?.threshold)
    }

    // ---- detail / tasks / vault / trends / transfers ----

    @Test
    fun `applyFamilyDetail merges only my family`() {
        val detail = FamilyDetailResponse(
            ok = true,
            family = FamilyDetailFamily(
                id = "fam-1",
                name = "Royal",
                tag = "ROY",
                level = 9,
                experience = 50_000L,
                walletCoins = 77_000L,
                memberCount = 3,
                myRole = "manager",
            ),
            members = listOf(
                FamilyMemberRow(userId = "user-1", role = "manager", displayName = "Me"),
                FamilyMemberRow(userId = "u2", role = "admin", displayName = "Zara"),
            ),
            room = FamilyRoomSummary(id = "10000004", name = "Royal Darbar"),
            wheel = FamilyWheelState(drawsTotal = 5, drawsUsed = 4, drawsLeft = 1, hasSpun = false, spinsLeft = 1, topPrize = 20_000L),
        )
        val local = localFamily()
        val merged = applyFamilyDetail(local, detail, userId)!!
        assertEquals("Royal", merged.name)
        assertEquals(9, merged.level)
        assertEquals(50_000L, merged.exp)
        assertEquals(77_000L, merged.walletBalance)
        assertEquals("10000004", merged.roomId)
        assertEquals("Royal Darbar", merged.roomName)
        assertEquals(1, merged.serverSpinsLeft)
        assertEquals(todayString(), merged.wheelSpinsDate)
        assertEquals(FamilyRole.MANAGER, merged.members.first { it.isYou }.role)
        assertEquals(1000L, merged.members.first { it.isYou }.contribution)
        assertEquals(500L, merged.members.first { it.id == "u2" }.contribution)
        assertEquals(local.tasks, merged.tasks)
        // A detail for a different family must never overwrite mine.
        val other = detail.copy(family = detail.family!!.copy(id = "fam-other"))
        assertNull(applyFamilyDetail(local, other, userId))
        assertNull(applyFamilyDetail(null, detail, userId))
        assertNull(applyFamilyDetail(local, detail.copy(ok = false), userId))
    }

    @Test
    fun `applyFamilyTasks maps sign-in stay and mic from the server`() {
        val local = localFamily()
        val signedIn = applyFamilyTasks(
            local,
            FamilyTasksResponse(
                ok = true,
                signedIn = true,
                stay = FamilyTaskStatusRow(minutes = 5, awarded = false),
                mic = FamilyTaskStatusRow(minutes = 10, awarded = true),
            ),
        )!!
        assertEquals(todayString(), signedIn.lastCheckInDate)
        val signIn = signedIn.tasks.first { it.id == "signIn" }
        assertEquals(1, signIn.progress)
        assertTrue(signIn.claimed) // server already awarded it
        assertEquals(5, signedIn.tasks.first { it.id == "stay20" }.progress)
        assertFalse(signedIn.tasks.first { it.id == "stay20" }.claimed)
        val mic = signedIn.tasks.first { it.id == "mic10" }
        assertEquals(10, mic.progress)
        assertTrue(mic.claimed) // awarded at the 10-min threshold
        // Nothing to report: the same object back, unchanged.
        val notSignedIn = applyFamilyTasks(local, FamilyTasksResponse(ok = true, signedIn = false))
        assertTrue(notSignedIn === local)
        assertNull(applyFamilyTasks(local, FamilyTasksResponse(ok = false)))
    }

    @Test
    fun `applyFamilyVault replaces history and keeps the balance`() {
        val local = localFamily().copy(vaultBalance = 40_500_000L)
        val merged = applyFamilyVault(
            local,
            FamilyVaultResponse(
                ok = true,
                history = listOf(
                    FamilyVaultHistoryRow(id = "h1", kind = "level_up", detail = "Reached Lv.2", coins = 6_075_000L, createdAt = 1_767_000_000_000L),
                ),
            ),
        )!!
        assertEquals(40_500_000L, merged.vaultBalance)
        assertEquals(1, merged.vaultHistory.size)
        assertEquals("Reached Lv.2", merged.vaultHistory[0].label)
        assertEquals(6_075_000L, merged.vaultHistory[0].amount)
        assertNull(applyFamilyVault(local, FamilyVaultResponse(ok = false)))
    }

    @Test
    fun `applyFamilyTrends replaces posts for my family only`() {
        val local = localFamily()
        val trends = FamilyTrendsResponse(
            ok = true,
            posts = listOf(
                FamilyTrendPostRow(id = "p9", displayName = "Zara", text = "hi", likeCount = 3, commentCount = 1, likedByMe = true, createdAt = 1_767_000_000_000L),
            ),
        )
        val merged = applyFamilyTrends(local, "fam-1", trends)!!
        assertEquals(1, merged.posts.size)
        assertEquals("Zara", merged.posts[0].author)
        assertEquals(3, merged.posts[0].likes)
        assertTrue(merged.posts[0].likedByYou)
        assertNull(applyFamilyTrends(local, "fam-other", trends))
    }

    @Test
    fun `transfersFromServer signs amounts from the viewer side`() {
        val response = FamilyWalletTransfersResponse(
            ok = true,
            transfers = listOf(
                FamilyWalletTransferRow(id = "t1", senderUserId = "user-1", receiverUserId = "u2", coins = 500L, senderName = "Me", receiverName = "Zara", createdAt = 1_767_000_000_000L),
                FamilyWalletTransferRow(id = "t2", senderUserId = "u2", receiverUserId = "user-1", coins = 700L, senderName = "Zara", receiverName = "Me", createdAt = 1_767_000_000_000L),
            ),
        )
        val rows = transfersFromServer(response, userId)!!
        assertEquals(-500L, rows[0].amount)
        assertEquals("Sent to Zara", rows[0].label)
        assertEquals(700L, rows[1].amount)
        assertEquals("Received from Zara", rows[1].label)
        assertNull(transfersFromServer(FamilyWalletTransfersResponse(ok = false), userId))
    }

    // ---- read-only passthroughs ----

    @Test
    fun `monthlyRanking weekly drawRecords updateNotice updateNameTag call through`() = runTest {
        val fake = FakeBackendApi()
        val remote = FamilyRemote(fake)
        fake.handlers["familyMonthlyRanking"] = {
            FamilyMonthlyRankingResponse(ok = true, kind = "charm", monthKey = "2026-12", members = emptyList())
        }
        fake.handlers["familyWeekly"] = { FamilyWeeklyResponse(ok = true, familyId = "fam-1") }
        fake.handlers["familyLuckyDrawRecords"] = { FamilyLuckyDrawRecordsResponse(ok = true, records = emptyList()) }
        fake.handlers["updateFamilyNotice"] = { FamilyNoticeResponse(ok = true, notice = "hi") }
        fake.handlers["updateFamilyNameTag"] = { UpdateFamilyNameTagResponse(ok = true, name = "New", tag = "NEW") }
        assertEquals("charm", remote.monthlyRanking("fam-1", "charm")?.kind)
        assertEquals(listOf("fam-1", "charm"), fake.lastCall("familyMonthlyRanking")?.args)
        assertEquals("fam-1", remote.weekly("fam-1")?.familyId)
        assertEquals(listOf("fam-1"), fake.lastCall("familyWeekly")?.args)
        assertTrue(remote.drawRecords("fam-1")!!.ok)
        assertEquals(listOf("fam-1", 100), fake.lastCall("familyLuckyDrawRecords")?.args)
        assertTrue(remote.updateNotice(userId, "hi"))
        assertEquals(listOf(userId, "hi"), fake.lastCall("updateFamilyNotice")?.args)
        assertEquals("New", remote.updateNameTag(userId, "New", "NEW")?.name)
        assertEquals(listOf(userId, "New", "NEW"), fake.lastCall("updateFamilyNameTag")?.args)
    }
}
