package com.vybed.app.ui.me

import com.vybed.app.data.api.AddCpMemoryResponse
import com.vybed.app.data.api.CpMemoriesResponse
import com.vybed.app.data.api.CpMemoryRow
import com.vybed.app.data.api.CpRankingResponse
import com.vybed.app.data.api.CpRankingRow
import com.vybed.app.data.api.CpRequestResponse
import com.vybed.app.data.api.CpResponse
import com.vybed.app.data.api.CpState
import com.vybed.app.data.api.FakeBackendApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wiring tests for the Batch 1d CP work (audit §5.15).
 *
 * Everything here runs against [CpRemote] — the Context-free wiring
 * layer [CpStore] delegates to — plus the pure state mappers, with a
 * [FakeBackendApi] standing in for the server. The store itself
 * needs Android prefs, so it is NOT instantiated here; its wrappers
 * are thin delegation over exactly the methods tested below
 * (compile-checked by CI).
 *
 * The three cases the task requires, per call:
 * (a) null client -> no call, null returned, local state unchanged;
 * (b) fake client -> the right BackendApi method, right args;
 * (c) null / not-ok response -> null returned, last-known kept.
 */
class CpWiringTest {

    private val userId = "user-1"
    private val partnerId = "u2"

    private fun activeCp() = CpState(
        userA = userId,
        userB = partnerId,
        state = "active",
        intimacy = 100L,
        level = 2,
        userAName = "Me",
        userBName = "Priya",
        ringId = "ring-1",
        activatedAt = 1_767_000_000_000L,
        disconnectState = "none",
        heartbeatState = "idle",
    )

    // ---- (a) null client: nothing is called ----

    @Test
    fun `null api is disconnected and makes no calls`() = runTest {
        val remote = CpRemote(null)
        assertFalse(remote.isConnected)
        assertNull(remote.state(userId))
        assertNull(remote.request(userId, partnerId))
        assertNull(remote.respond(userId, true))
        assertNull(remote.disconnectRequest(userId))
        assertNull(remote.disconnectRespond(userId, true))
        assertNull(remote.heartbeat(userId, "start"))
        assertNull(remote.heartbeat(userId, "choose", "A"))
        assertNull(remote.setRing(userId, "ring-1"))
        assertNull(remote.memories(userId))
        assertNull(remote.addMemory(userId, "hello"))
        assertNull(remote.ranking())
        assertNull(cpLocalSyncFromState(null, userId))
    }

    // ---- (b) calls go to the right method with the right args ----

    @Test
    fun `state calls cpState with the user id`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpState"] = { CpResponse(ok = true, cp = activeCp()) }
        val response = CpRemote(fake).state(userId)
        assertEquals(listOf(userId), fake.lastCall("cpState")?.args)
        assertEquals("Priya", response?.cp?.partnerName(userId))
    }

    @Test
    fun `request calls cpRequest with target id`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpRequest"] = { CpRequestResponse(ok = true, cp = activeCp(), coinBalance = 1_000L) }
        val response = CpRemote(fake).request(userId, partnerId)
        val args = fake.lastCall("cpRequest")?.args!!
        assertEquals(listOf(userId, partnerId), args.take(2))
        assertTrue((args[2] as String).matches(Regex("""\d+-\d+-\d+""")))
        assertTrue(response!!.ok)
    }

    @Test
    fun `respond calls cpRespond with accept`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpRespond"] = { CpResponse(ok = true, cp = activeCp()) }
        val response = CpRemote(fake).respond(userId, true)
        assertEquals(listOf(userId, true), fake.lastCall("cpRespond")?.args)
        assertTrue(response!!.ok)
    }

    @Test
    fun `disconnect request and respond call with the right args`() = runTest {
        val fake = FakeBackendApi()
        val remote = CpRemote(fake)
        fake.handlers["cpDisconnectRequest"] = { CpResponse(ok = true, cp = activeCp()) }
        fake.handlers["cpDisconnectRespond"] = { CpResponse(ok = true, cp = null) }
        assertTrue(remote.disconnectRequest(userId)!!.ok)
        assertEquals(listOf(userId), fake.lastCall("cpDisconnectRequest")?.args?.take(1))
        val declined = remote.disconnectRespond(userId, true)
        assertTrue(declined!!.ok)
        assertNull(declined.cp)
        assertEquals(listOf(userId, true), fake.lastCall("cpDisconnectRespond")?.args)
    }

    @Test
    fun `heartbeat calls with action and choice`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpHeartbeat"] = { CpResponse(ok = true, cp = activeCp()) }
        val remote = CpRemote(fake)
        assertTrue(remote.heartbeat(userId, "start")!!.ok)
        assertEquals(listOf(userId, "start", null), fake.lastCall("cpHeartbeat")?.args)
        assertTrue(remote.heartbeat(userId, "choose", "A")!!.ok)
        assertEquals(listOf(userId, "choose", "A"), fake.lastCall("cpHeartbeat")?.args)
    }

    @Test
    fun `setRing calls with ring id and with null to clear`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpSetRing"] = { CpResponse(ok = true, cp = activeCp()) }
        val remote = CpRemote(fake)
        assertTrue(remote.setRing(userId, "ring-1")!!.ok)
        assertEquals(listOf(userId, "ring-1"), fake.lastCall("cpSetRing")?.args)
        assertTrue(remote.setRing(userId, null)!!.ok)
        assertEquals(listOf(userId, null), fake.lastCall("cpSetRing")?.args)
    }

    @Test
    fun `memories calls cpMemories and addMemory calls addCpMemory`() = runTest {
        val fake = FakeBackendApi()
        val remote = CpRemote(fake)
        fake.handlers["cpMemories"] = {
            CpMemoriesResponse(
                ok = true,
                memories = listOf(
                    CpMemoryRow(id = "m1", body = "First trip", createdBy = userId, createdAt = 1_767_000_000_000L),
                ),
            )
        }
        fake.handlers["addCpMemory"] = {
            AddCpMemoryResponse(
                ok = true,
                memory = CpMemoryRow(id = "m2", body = "Hello\nWorld", createdBy = userId, createdAt = 1_767_000_000_000L),
            )
        }
        val memories = remote.memories(userId)
        assertEquals(listOf(userId), fake.lastCall("cpMemories")?.args)
        assertEquals(1, memories!!.memories.size)
        assertEquals("First trip", memories.memories[0].body)
        assertTrue(remote.addMemory(userId, "Hello\nWorld")!!.ok)
        assertEquals(listOf(userId, "Hello\nWorld"), fake.lastCall("addCpMemory")?.args)
    }

    @Test
    fun `ranking calls cpRanking with the default limit`() = runTest {
        val fake = FakeBackendApi()
        fake.handlers["cpRanking"] = {
            CpRankingResponse(
                ok = true,
                ranking = listOf(
                    CpRankingRow(userA = userId, userB = partnerId, level = 2, intimacy = 100L, rank = 1),
                ),
            )
        }
        val response = CpRemote(fake).ranking()
        assertEquals(listOf(100), fake.lastCall("cpRanking")?.args)
        assertEquals(1, response!!.ranking.size)
        assertEquals(2, response.ranking[0].level)
    }

    // ---- (c) null response -> null kept ----

    @Test
    fun `no handler returns null for every call`() = runTest {
        val fake = FakeBackendApi()
        val remote = CpRemote(fake)
        assertTrue(remote.isConnected)
        assertNull(remote.state(userId))
        assertNull(remote.respond(userId, true))
        assertNull(remote.heartbeat(userId, "start"))
        assertNull(remote.memories(userId))
        assertNull(remote.ranking())
        assertTrue(fake.wasCalled("cpState"))
    }

    // ---- pure mappers ----

    @Test
    fun `heartbeat mapping follows the server phases`() {
        assertEquals(CpHeartbeat(), cpHeartbeatFromState(activeCp()))
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.MATCHED, myChoice = "A", partnerChoice = "A"),
            cpHeartbeatFromState(activeCp().copy(heartbeatState = "matched", heartbeatChoice = "A", partnerHeartbeatChoice = "A")),
        )
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.MISMATCHED, myChoice = "A", partnerChoice = "B"),
            cpHeartbeatFromState(activeCp().copy(heartbeatState = "failed", heartbeatChoice = "A", partnerHeartbeatChoice = "B")),
        )
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.SELECTING),
            cpHeartbeatFromState(activeCp().copy(heartbeatState = "selecting", heartbeatChoice = null)),
        )
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.WAITING_PARTNER, myChoice = "B"),
            cpHeartbeatFromState(activeCp().copy(heartbeatState = "selecting", heartbeatChoice = "B", partnerHeartbeatChoice = null)),
        )
    }

    @Test
    fun `local sync pending invite from the partner is incoming`() {
        val cp = activeCp().copy(
            state = "pending",
            requestedBy = partnerId,
            userA = partnerId,
            userB = userId,
            userAName = "Aarav",
            userBName = "Me",
            activatedAt = 0L,
        )
        val sync = cpLocalSyncFromState(cp, userId)!!
        assertEquals("Aarav", sync.incomingRequest)
        assertNull(sync.outgoingRequest)
        assertFalse(sync.disconnectOutgoing)
        assertFalse(sync.disconnectIncoming)
    }

    @Test
    fun `local sync pending invite from me is outgoing`() {
        val cp = activeCp().copy(
            state = "pending",
            requestedBy = userId,
            activatedAt = 0L,
        )
        val sync = cpLocalSyncFromState(cp, userId)!!
        assertEquals("Priya", sync.outgoingRequest)
        assertNull(sync.incomingRequest)
    }

    @Test
    fun `local sync active clears requests`() {
        val sync = cpLocalSyncFromState(activeCp(), userId)!!
        assertNull(sync.incomingRequest)
        assertNull(sync.outgoingRequest)
        assertFalse(sync.disconnectOutgoing)
        assertFalse(sync.disconnectIncoming)
        assertEquals(0L, sync.disconnectRequestedAt)
        assertEquals(CpHeartbeatPhase.IDLE, sync.heartbeat.phase)
    }

    @Test
    fun `local sync disconnect ask is outgoing when I asked`() {
        val cp = activeCp().copy(
            disconnectState = "requested",
            disconnectRequestedBy = userId,
            disconnectRequestedAt = 12345L,
        )
        val sync = cpLocalSyncFromState(cp, userId)!!
        assertTrue(sync.disconnectOutgoing)
        assertFalse(sync.disconnectIncoming)
        assertEquals(12345L, sync.disconnectRequestedAt)
    }

    @Test
    fun `local sync disconnect ask is incoming when the partner asked`() {
        val cp = activeCp().copy(
            disconnectState = "requested",
            disconnectRequestedBy = partnerId,
            disconnectRequestedAt = 12345L,
        )
        val sync = cpLocalSyncFromState(cp, userId)!!
        assertFalse(sync.disconnectOutgoing)
        assertTrue(sync.disconnectIncoming)
        assertEquals(12345L, sync.disconnectRequestedAt)
    }

    @Test
    fun `local sync refused disconnect clears both asks`() {
        val cp = activeCp().copy(disconnectState = "refused", disconnectRequestedBy = partnerId, disconnectRequestedAt = 12345L)
        val sync = cpLocalSyncFromState(cp, userId)!!
        assertFalse(sync.disconnectOutgoing)
        assertFalse(sync.disconnectIncoming)
        assertEquals(0L, sync.disconnectRequestedAt)
    }
}
