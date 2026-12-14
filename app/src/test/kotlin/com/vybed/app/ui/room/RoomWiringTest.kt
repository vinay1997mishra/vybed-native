package com.vybed.app.ui.room

import com.vybed.app.data.api.BannerRow
import com.vybed.app.data.api.BannersResponse
import com.vybed.app.data.api.ClaimLuckyPouchResponse
import com.vybed.app.data.api.CreateLuckyPouchResponse
import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.GiftEventRow
import com.vybed.app.data.api.GiftRankingRow
import com.vybed.app.data.api.GlobalBannersResponse
import com.vybed.app.data.api.JoinRequestRow
import com.vybed.app.data.api.LuckyGamePlayer
import com.vybed.app.data.api.LuckyGameResponse
import com.vybed.app.data.api.LuckyGameState
import com.vybed.app.data.api.LuckyPouch
import com.vybed.app.data.api.LuckyPouchResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.data.api.RocketRewardResponse
import com.vybed.app.data.api.RoomBgm
import com.vybed.app.data.api.RoomBgmResponse
import com.vybed.app.data.api.RoomBlacklistResponse
import com.vybed.app.data.api.RoomBlacklistRow
import com.vybed.app.data.api.RoomControlResponse
import com.vybed.app.data.api.RoomControlsResponse
import com.vybed.app.data.api.RoomGiftEventsResponse
import com.vybed.app.data.api.RoomGiftRankingResponse
import com.vybed.app.data.api.RoomJoinModeResponse
import com.vybed.app.data.api.RoomJoinRequestsResponse
import com.vybed.app.data.api.RoomMember
import com.vybed.app.data.api.RoomMembersResponse
import com.vybed.app.data.api.RoomMessageRow
import com.vybed.app.data.api.RoomMessagesResponse
import com.vybed.app.data.api.RoomSettings
import com.vybed.app.data.api.RoomSettingsResponse
import com.vybed.app.data.api.SeatControlRow
import com.vybed.app.data.api.SeatInviteRow
import com.vybed.app.data.api.SeatRequestRow
import com.vybed.app.data.api.SendRoomMessageResponse
import com.vybed.app.ui.party.RoomItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1a room-wiring tests (2026-12-08).
 *
 * Pure JVM tests — no Android runtime, no coroutines test dispatcher:
 * a real [RoomViewModel] needs an Android Context + SharedPreferences
 * (AppState), so the tests drive the testable wiring core instead —
 * the same pattern the existing room tests use (they pin the pure
 * transitions; the ViewModel methods are thin shells over them).
 * The fake is the shared [FakeBackendApi] (test source set): it
 * records every call and returns null unless a handler is installed
 * — exactly the transport-failure value the real client returns.
 *
 * What is proved here, per the batch contract:
 * (a) null client -> local behaviour unchanged: the sync helpers
 *     never invoke the call, and [syncRoomFromServer] returns the
 *     state untouched with `failed = false`.
 * (b) fake client -> the right [BackendApi] method is called with the
 *     right args: asserted on [FakeBackendApi.calls].
 * (c) null / error response -> last-known state kept + error shown:
 *     the pure `withXxxApplied` transitions return `this` unchanged,
 *     the sync helpers return [RoomCallResult.Failed], and the
 *     refresh result carries `failed = true` with the first error
 *     code (mapped to friendly text by [mapServerError]).
 */
class RoomWiringTest {

    /** A [FakeBackendApi] with one constant-response handler per method. */
    private fun fakeApi(stubs: Map<String, Any?> = emptyMap()): FakeBackendApi {
        val fake = FakeBackendApi()
        stubs.forEach { (method, response) ->
            fake.handlers[method] = { response }
        }
        return fake
    }

    /** A [FakeBackendApi] whose handler for [method] throws. */
    private fun throwingFake(method: String): FakeBackendApi {
        val fake = FakeBackendApi()
        fake.handlers[method] = { throw RuntimeException("boom") }
        return fake
    }

    private fun baseState() = RoomUiState(
        room = RoomItem(
            id = "r1",
            displayId = null,
            name = "Music Room",
            ownerName = "Owner",
            ownerUserId = "owner1",
            online = 3,
            seatCount = 12,
            avatarKey = null,
            partyMode = "",
            roomMode = "Friends-making Party",
            vipOnlyLevel = 0,
        ),
        seatedUserIds = setOf("owner1"),
        muted = false,
        messages = listOf(
            LocalChatMessage(senderName = "", text = "Welcome to Music Room!", isSystem = true),
            LocalChatMessage(senderName = "You", text = "unsent hello", isMine = true),
        ),
        roomName = "Music Room",
        seatCount = 12,
        roomMode = "Friends-making Party",
        joinMode = JoinMode.DIRECT,
        themeId = RoomTheme.OFFICIAL.id,
        vipOnlyLevel = 0,
        announcement = "",
        isPrivate = false,
        publicScreenEnabled = false,
        giftCombo = 0,
        lastGiftName = null,
        bgmPlaying = false,
        bgmMuted = false,
        bgmVolume = 0.8f,
        bgmRepeat = BgmRepeat.OFF,
        bgmTrackIndex = 0,
        bgmBroadcast = false,
        soundMuted = false,
        blockGiftEffects = false,
        blockFrameEffects = false,
        blockEntryEffects = false,
        blockVehicleEffects = false,
        counterEnabled = false,
        counterValue = 0,
        bannedUserIds = emptySet(),
        mutedUserIds = emptySet(),
        adminUserIds = emptySet(),
        lockedSeats = emptySet(),
        seatRequests = emptyList(),
        seatInvites = emptyList(),
        luckyPrice = 0,
        luckyRange = "1-9",
        luckyJoinedIds = emptySet(),
        luckyNumbers = emptyMap(),
        luckyPhase = LuckyPhase.IDLE,
        luckyJoinOpen = false,
        luckyJoinEndsAt = 0L,
        luckyDrawEndsAt = 0L,
        luckyPot = 0L,
        luckyPayout = null,
        luckyRecords = emptyList(),
        luckyError = null,
        pouchActive = false,
        pouchTotalCoins = 0,
        pouchSlots = 1,
        pouchClaimed = false,
        rocketLevel = 1,
        rocketLaunched = false,
        rocketChestClaimed = false,
        rocketRecords = emptyList(),
        dmMessages = emptyList(),
        reported = false,
    )

    private fun ok(): OkResponse = OkResponse(ok = true)

    private fun controlOk(): RoomControlResponse = RoomControlResponse(ok = true)

    private fun callsTo(fake: FakeBackendApi, method: String): List<FakeBackendApi.Call> =
        fake.callsTo(method)

    // ---- (a) Null client: local behaviour unchanged, nothing called ----

    @Test
    fun nullClient_fetchNeverRunsTheCall() = runBlocking {
        val result = fetchRoomCall<String>(null) { error("must not run") }
        assertNull(result)
    }

    @Test
    fun nullClient_syncIsLocalOnlyAndNeverRunsTheCall() = runBlocking {
        val result = syncRoomCall(null) { error("must not run") }
        assertEquals(RoomCallResult.LocalOnly, result)
    }

    @Test
    fun nullClient_fullRefreshKeepsStateUntouched() = runBlocking {
        val base = baseState()
        val result = syncRoomFromServer(null, "r1", "me", base, giftEventsAfter = 0)
        assertEquals(base, result.state)
        assertFalse(result.failed)
        assertNull(result.error)
        assertEquals(0, result.giftEventsAfter)
    }

    // ---- (b) Fake client: the right method, the right args ----

    @Test
    fun takeSeat_callsSetSeatWithRoomUserSeatAndMic() = runBlocking {
        val fake = fakeApi(mapOf("setSeat" to ok()))
        assertEquals(RoomCallResult.Ok, syncTakeSeat(fake, "r1", "u1", 3, false))
        assertEquals(
            listOf(FakeBackendApi.Call("setSeat", listOf("r1", "u1", 3, false))),
            fake.calls,
        )
    }

    @Test
    fun leaveSeat_callsSetSeatWithNullIndex() = runBlocking {
        val fake = fakeApi(mapOf("setSeat" to ok()))
        assertEquals(RoomCallResult.Ok, syncLeaveSeat(fake, "r1", "u1", false))
        assertEquals(
            listOf(FakeBackendApi.Call("setSeat", listOf("r1", "u1", null, false))),
            fake.calls,
        )
    }

    @Test
    fun requestSeat_callsRequestRoomSeat() = runBlocking {
        val fake = fakeApi(mapOf("requestRoomSeat" to ok()))
        assertEquals(RoomCallResult.Ok, syncRequestSeat(fake, "r1", "u1", 2))
        assertEquals(
            listOf(FakeBackendApi.Call("requestRoomSeat", listOf("r1", "u1", 2))),
            fake.calls,
        )
    }

    @Test
    fun resolveSeatRequest_approveCallsWithTrue() = runBlocking {
        val fake = fakeApi(mapOf("resolveRoomSeatRequest" to ok()))
        assertEquals(
            RoomCallResult.Ok,
            syncResolveSeatRequest(fake, "r1", "u1", "u2", approved = true),
        )
        assertEquals(
            listOf(
                FakeBackendApi.Call("resolveRoomSeatRequest", listOf("r1", "u1", "u2", true)),
            ),
            fake.calls,
        )
    }

    @Test
    fun setRoomAdmin_callsWithActorTargetAndFlag() = runBlocking {
        val fake = fakeApi(mapOf("setRoomAdmin" to ok()))
        assertEquals(RoomCallResult.Ok, syncSetRoomAdmin(fake, "r1", "u1", "u2", true))
        assertEquals(
            listOf(FakeBackendApi.Call("setRoomAdmin", listOf("r1", "u1", "u2", true))),
            fake.calls,
        )
    }

    @Test
    fun removeMember_banTrueCallsWithBanTrue() = runBlocking {
        val fake = fakeApi(mapOf("removeRoomMember" to ok()))
        assertEquals(
            RoomCallResult.Ok,
            syncRemoveRoomMember(fake, "r1", "u1", "u2", ban = true),
        )
        assertEquals(
            listOf(FakeBackendApi.Call("removeRoomMember", listOf("r1", "u1", "u2", true))),
            fake.calls,
        )
    }

    @Test
    fun removeMember_kickCallsWithBanFalse() = runBlocking {
        val fake = fakeApi(mapOf("removeRoomMember" to ok()))
        assertEquals(
            RoomCallResult.Ok,
            syncRemoveRoomMember(fake, "r1", "u1", "u2", ban = false),
        )
        assertEquals(
            listOf(FakeBackendApi.Call("removeRoomMember", listOf("r1", "u1", "u2", false))),
            fake.calls,
        )
    }

    @Test
    fun seatLock_controlActionCarriesActionSeatAndLocked() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        val result = syncSetRoomControl(
            fake, "r1", "u1", action = "seat_lock", seatIndex = 4, locked = true,
        )
        assertEquals(RoomCallResult.Ok, result)
        val call = callsTo(fake, "setRoomControl").single()
        assertEquals("r1", call.args[0])
        assertEquals("u1", call.args[1])
        assertEquals("seat_lock", call.args[2])
        assertEquals(4, call.args[3])
        assertEquals(true, call.args[6])
    }

    @Test
    fun seatInvite_controlActionCarriesTargetAndSeat() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(
                fake, "r1", "u1", action = "seat_invite",
                targetUserId = "u2", seatIndex = 5,
            ),
        )
        val call = callsTo(fake, "setRoomControl").single()
        assertEquals("seat_invite", call.args[2])
        assertEquals(5, call.args[3])
        assertEquals("u2", call.args[4])
    }

    @Test
    fun seatMute_controlActionCarriesSeatAndMuted() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(
                fake, "r1", "u1", action = "seat_mute", seatIndex = 1, muted = true,
            ),
        )
        val call = callsTo(fake, "setRoomControl").single()
        assertEquals("seat_mute", call.args[2])
        assertEquals(1, call.args[3])
        assertEquals(true, call.args[7])
    }

    @Test
    fun chatBan_controlActionCarriesTargetAndBanned() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(
                fake, "r1", "u1", action = "chat_ban",
                targetUserId = "u2", banned = true,
            ),
        )
        val call = callsTo(fake, "setRoomControl").single()
        assertEquals("chat_ban", call.args[2])
        assertEquals("u2", call.args[4])
        assertEquals(true, call.args[8])
    }

    @Test
    fun vipOnlyAndPublicScreen_controlActions() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(fake, "r1", "u1", action = "vip_only", vipOnly = 5),
        )
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(fake, "r1", "u1", action = "public_screen", enabled = false),
        )
        val vip = callsTo(fake, "setRoomControl")[0]
        assertEquals("vip_only", vip.args[2])
        assertEquals(5, vip.args[11])
        val screen = callsTo(fake, "setRoomControl")[1]
        assertEquals("public_screen", screen.args[2])
        assertEquals(false, screen.args[5])
    }

    @Test
    fun inviteRespond_controlActionCarriesAccepted() = runBlocking {
        val fake = fakeApi(mapOf("setRoomControl" to controlOk()))
        assertEquals(
            RoomCallResult.Ok,
            syncSetRoomControl(
                fake, "r1", "u1", action = "seat_invite_respond", accepted = true,
            ),
        )
        val call = callsTo(fake, "setRoomControl").single()
        assertEquals("seat_invite_respond", call.args[2])
        assertEquals(true, call.args[9])
    }

    @Test
    fun saveSettings_callsSaveRoomSettingsWithState() = runBlocking {
        val fake = fakeApi(mapOf("saveRoomSettings" to ok()))
        assertEquals(
            RoomCallResult.Ok,
            syncSaveRoomSettings(
                fake, "r1", "u1", name = "Music Room", seatCount = 12,
                locked = false, announcement = "", themeId = "official",
                partyMode = "Friends-making Party",
            ),
        )
        val call = callsTo(fake, "saveRoomSettings").single()
        assertEquals("r1", call.args[0])
        assertEquals("u1", call.args[1])
        assertEquals("Music Room", call.args[2])
        assertEquals(12, call.args[3])
        assertEquals(false, call.args[4])
        assertEquals("official", call.args[6])
        assertEquals("Friends-making Party", call.args[9])
        assertEquals("voice", call.args[10])
    }

    @Test
    fun setJoinMode_callsSetRoomJoinMode() = runBlocking {
        val fake = fakeApi(mapOf("setRoomJoinMode" to ok()))
        assertEquals(RoomCallResult.Ok, syncSetJoinMode(fake, "r1", "approval"))
        assertEquals(
            listOf(FakeBackendApi.Call("setRoomJoinMode", listOf("r1", "approval"))),
            fake.calls,
        )
    }

    @Test
    fun sendMessage_callsSendRoomMessageWithText() = runBlocking {
        val fake = fakeApi(
            mapOf("sendRoomMessage" to SendRoomMessageResponse(ok = true)),
        )
        assertEquals(RoomCallResult.Ok, syncSendRoomMessage(fake, "r1", "u1", "hello"))
        assertEquals(
            listOf(
                FakeBackendApi.Call("sendRoomMessage", listOf("r1", "u1", "hello", null)),
            ),
            fake.calls,
        )
    }

    @Test
    fun clearChat_callsClearRoomChat() = runBlocking {
        val fake = fakeApi(mapOf("clearRoomChat" to ok()))
        assertEquals(RoomCallResult.Ok, syncClearRoomChat(fake, "r1", "u1"))
        assertEquals(
            listOf(FakeBackendApi.Call("clearRoomChat", listOf("r1", "u1"))),
            fake.calls,
        )
    }

    @Test
    fun resolveJoinRequest_approveAndReject() = runBlocking {
        val fake = fakeApi(mapOf("resolveJoinRequest" to ok()))
        assertEquals(RoomCallResult.Ok, syncResolveJoinRequest(fake, "r1", "u2", "approve"))
        assertEquals(RoomCallResult.Ok, syncResolveJoinRequest(fake, "r1", "u3", "reject"))
        assertEquals(
            listOf(
                FakeBackendApi.Call("resolveJoinRequest", listOf("r1", "u2", "approve")),
                FakeBackendApi.Call("resolveJoinRequest", listOf("r1", "u3", "reject")),
            ),
            fake.calls,
        )
    }

    @Test
    fun unblock_callsUnblockRoomMember() = runBlocking {
        val fake = fakeApi(mapOf("unblockRoomMember" to ok()))
        assertEquals(RoomCallResult.Ok, syncUnblockRoomMember(fake, "r1", "u2"))
        assertEquals(
            listOf(FakeBackendApi.Call("unblockRoomMember", listOf("r1", "u2"))),
            fake.calls,
        )
    }

    @Test
    fun bgmBroadcastAndStop_callRightEndpoints() = runBlocking {
        val fake = fakeApi(
            mapOf("broadcastRoomBgm" to ok(), "stopRoomBgm" to ok()),
        )
        assertEquals(RoomCallResult.Ok, syncBroadcastBgm(fake, "r1", "Song", "Singer"))
        assertEquals(RoomCallResult.Ok, syncStopBgm(fake, "r1"))
        assertEquals(
            listOf(
                FakeBackendApi.Call("broadcastRoomBgm", listOf("r1", "Song", "Singer")),
                FakeBackendApi.Call("stopRoomBgm", listOf("r1")),
            ),
            fake.calls,
        )
    }

    @Test
    fun luckyGame_createJoinStartDrawCancelGet_callRightEndpoints() = runBlocking {
        val game = LuckyGameResponse(ok = true, game = LuckyGameState(id = "g1"))
        val fake = fakeApi(
            mapOf(
                "createLuckyGame" to game,
                "getLuckyGame" to game,
                "joinLuckyGame" to game,
                "startLuckyGame" to game,
                "drawLuckyGame" to game,
                "cancelLuckyGame" to game,
            ),
        )
        assertEquals(game, syncCreateLuckyGame(fake, "r1", 10_000L, "1-9"))
        assertEquals(game, syncGetLuckyGame(fake, "r1"))
        assertEquals(game, syncJoinLuckyGame(fake, "r1", "g1", 2))
        assertEquals(game, syncStartLuckyGame(fake, "r1", "g1"))
        assertEquals(game, syncDrawLuckyGame(fake, "r1", "g1"))
        assertEquals(game, syncCancelLuckyGame(fake, "r1", "g1"))
        assertEquals(
            listOf(
                FakeBackendApi.Call("createLuckyGame", listOf("r1", 10_000L, "1-9")),
                FakeBackendApi.Call("getLuckyGame", listOf("r1")),
                FakeBackendApi.Call("joinLuckyGame", listOf("r1", "g1", 2)),
                FakeBackendApi.Call("startLuckyGame", listOf("r1", "g1")),
                FakeBackendApi.Call("drawLuckyGame", listOf("r1", "g1")),
                FakeBackendApi.Call("cancelLuckyGame", listOf("r1", "g1")),
            ),
            fake.calls,
        )
    }

    @Test
    fun pouch_createClaimAndRocket_statusClaim_callRightEndpoints() = runBlocking {
        val fake = fakeApi(
            mapOf(
                "createRoomLuckyPouch" to CreateLuckyPouchResponse(ok = true, pouchId = "p1"),
                "claimRoomLuckyPouch" to ClaimLuckyPouchResponse(ok = true, amount = 500L),
                "roomRocketRewardStatus" to RocketRewardResponse(ok = true, canClaim = true),
                "claimRoomRocketReward" to RocketRewardResponse(ok = true, canClaim = false),
            ),
        )
        val created = syncCreatePouch(fake, "r1", "u1", 100_000L, 5)
        assertEquals("p1", created?.pouchId)
        val claimed = syncClaimPouch(fake, "r1", "u1")
        assertEquals(500L, claimed?.amount)
        assertTrue(syncRocketRewardStatus(fake, "r1", 2)?.canClaim == true)
        assertTrue(syncClaimRocketReward(fake, "r1", 2)?.canClaim == false)
        assertEquals(
            listOf(
                "createRoomLuckyPouch",
                "claimRoomLuckyPouch",
                "roomRocketRewardStatus",
                "claimRoomRocketReward",
            ),
            fake.calls.map { it.method },
        )
        // The pouch create carries a generated request id as its 5th
        // arg (BackendApi default) — the first four must match exactly.
        val create = callsTo(fake, "createRoomLuckyPouch").single()
        assertEquals(listOf("r1", "u1", 100_000L, 5), create.args.take(4))
        assertTrue((create.args[4] as String).isNotBlank())
        assertEquals(
            listOf("r1", "u1"),
            callsTo(fake, "claimRoomLuckyPouch").single().args,
        )
        assertEquals(
            listOf("r1", 2),
            callsTo(fake, "roomRocketRewardStatus").single().args,
        )
        assertEquals(
            listOf("r1", 2),
            callsTo(fake, "claimRoomRocketReward").single().args,
        )
    }

    // ---- (c) Null / error response: last-known kept + error surfaced ----

    @Test
    fun takeSeat_nullResponse_isFailedWithNoCode() = runBlocking {
        val fake = fakeApi()
        assertEquals(RoomCallResult.Failed(null), syncTakeSeat(fake, "r1", "u1", 3, false))
    }

    @Test
    fun takeSeat_lockedError_keepsCodeAndMapsToFriendlyText() = runBlocking {
        val fake = fakeApi(
            mapOf("setSeat" to OkResponse(ok = false, error = "seat_locked")),
        )
        assertEquals(
            RoomCallResult.Failed("seat_locked"),
            syncTakeSeat(fake, "r1", "u1", 3, false),
        )
        assertEquals("This seat is locked.", mapServerError("seat_locked"))
    }

    @Test
    fun sendMessage_contentBlocked_isFailedWithCode() = runBlocking {
        val fake = fakeApi(
            mapOf(
                "sendRoomMessage" to SendRoomMessageResponse(ok = false, error = "content_blocked"),
            ),
        )
        assertEquals(
            RoomCallResult.Failed("content_blocked"),
            syncSendRoomMessage(fake, "r1", "u1", "hello"),
        )
    }

    @Test
    fun syncCall_transportThrow_isFailedWithNoCode() = runBlocking {
        val fake = throwingFake("setSeat")
        assertEquals(RoomCallResult.Failed(null), syncTakeSeat(fake, "r1", "u1", 3, false))
        assertEquals("Something went wrong. Please try again.", mapServerError(null))
    }

    @Test
    fun fetchCall_transportThrow_isNull() = runBlocking {
        val fake = throwingFake("roomMembers")
        assertNull(fetchRoomCall(fake) { it.roomMembers("r1") })
    }

    // ---- Pure applies: ok applies, null / !ok / empty keeps last-known ----

    @Test
    fun membersApply_mapsSeatsAdminsMutesBansAndNames() {
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "owner1", isOwner = true, seatIndex = 0),
                RoomMember(
                    userId = "u2", displayName = "Ara", seatIndex = 1,
                    isAdmin = true, micMuted = true,
                ),
                RoomMember(userId = "u3", displayName = "Rio", chatBanned = true),
            ),
        )
        val after = baseState().withMembersApplied(response)
        assertEquals(setOf("owner1", "u2"), after.seatedUserIds)
        assertEquals(setOf("u2"), after.adminUserIds)
        assertEquals(setOf("u2"), after.mutedUserIds)
        assertEquals(setOf("u3"), after.chatBannedUserIds)
        assertEquals(mapOf("u2" to "Ara", "u3" to "Rio"), after.memberNames)
    }

    @Test
    fun membersApply_keepsRealSeatNumbers() {
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "owner1", isOwner = true),
                RoomMember(userId = "u2", displayName = "Ara", seatIndex = 5),
            ),
        )
        val after = baseState().withMembersApplied(response)
        assertEquals(mapOf("owner1" to 0, "u2" to 5), after.seatIndexByUserId)
    }

    @Test
    fun membersApply_optimisticSeatSurvivesStalePoll() {
        val base = baseState().copy(
            seatedUserIds = setOf("me1"),
            seatIndexByUserId = mapOf("me1" to 4),
            mySeatTakenAtMillis = 100_000L,
        )
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(RoomMember(userId = "me1", displayName = "Me")),
        )
        val after = base.withMembersApplied(response, myUserId = "me1", nowMillis = 101_000L)
        assertEquals(setOf("me1"), after.seatedUserIds)
        assertEquals(mapOf("me1" to 4), after.seatIndexByUserId)
    }

    @Test
    fun membersApply_nullOrNotOk_keepsState() {
        val base = baseState()
        assertEquals(base, base.withMembersApplied(null))
        assertEquals(base, base.withMembersApplied(RoomMembersResponse(ok = false)))
    }

    @Test
    fun membersApply_stalePollWithinUnmuteGrace_doesNotAutoMuteMe() {
        // Maine 3 second pehle khud unmute kiya; poll me purana
        // mic_muted=1 aaya — meri seat auto-mute nahi hogi, dusra
        // muted user waisa hi rahega.
        val base = baseState().copy(
            muted = false,
            lastLocalUnmuteAtMillis = 100_000L,
        )
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "me1", seatIndex = 1, micMuted = true),
                RoomMember(userId = "u2", seatIndex = 2, micMuted = true),
            ),
        )
        val after = base.withMembersApplied(response, myUserId = "me1", nowMillis = 103_000L)
        assertEquals(setOf("u2"), after.mutedUserIds)
        assertFalse(after.muted)
    }

    @Test
    fun membersApply_afterUnmuteGrace_serverMuteAppliesAgain() {
        // Grace (10s) khatam: server ki baat chalegi — owner/admin
        // mute bhi tab dikhega.
        val base = baseState().copy(
            muted = false,
            lastLocalUnmuteAtMillis = 100_000L,
        )
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "me1", seatIndex = 1, micMuted = true),
            ),
        )
        val after = base.withMembersApplied(response, myUserId = "me1", nowMillis = 111_000L)
        assertEquals(setOf("me1"), after.mutedUserIds)
    }

    @Test
    fun membersApply_locallyMuted_graceDoesNotUnmuteMe() {
        // Maine khud mute kiya hai to grace meri seat ko kholega nahi.
        val base = baseState().copy(
            muted = true,
            lastLocalUnmuteAtMillis = 100_000L,
        )
        val response = RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "me1", seatIndex = 1, micMuted = true),
            ),
        )
        val after = base.withMembersApplied(response, myUserId = "me1", nowMillis = 102_000L)
        assertEquals(setOf("me1"), after.mutedUserIds)
        assertTrue(after.muted)
    }

    @Test
    fun settingsApply_darkThemeFallsBackToOfficial() {
        val response = RoomSettingsResponse(
            ok = true,
            settings = RoomSettings(
                name = "Server Room", seatCount = 20, announcement = "Hi",
                themeId = "dark", partyMode = "Game Night", vipOnly = 5,
                publicScreenEnabled = true,
            ),
        )
        val after = baseState().withSettingsApplied(response)
        assertEquals("Server Room", after.roomName)
        assertEquals(20, after.seatCount)
        assertEquals("official", after.themeId)
        assertEquals("Game Night", after.roomMode)
        assertEquals(5, after.vipOnlyLevel)
        assertEquals("Hi", after.announcement)
        assertTrue(after.publicScreenEnabled)
    }

    @Test
    fun settingsApply_nullOrNotOk_keepsState() {
        val base = baseState()
        assertEquals(base, base.withSettingsApplied(null))
        assertEquals(base, base.withSettingsApplied(RoomSettingsResponse(ok = false)))
    }

    @Test
    fun messagesApply_mapsRowsAndKeepsMyUnsentAndSystemLines() {
        val response = RoomMessagesResponse(
            ok = true,
            messages = listOf(
                RoomMessageRow(userId = "u2", displayName = "Ara", text = "Hello server"),
                RoomMessageRow(userId = "me", displayName = "You", text = "already there"),
            ),
        )
        val after = baseState().withMessagesApplied(response, "me")
        // System welcome + my unsent line survive, then server rows.
        assertEquals(4, after.messages.size)
        assertTrue(after.messages[0].isSystem)
        assertEquals("unsent hello", after.messages[1].text)
        assertEquals("Hello server", after.messages[2].text)
        assertEquals("Ara", after.messages[2].senderName)
        assertFalse(after.messages[2].isMine)
        assertTrue(after.messages[3].isMine)
    }

    @Test
    fun messagesApply_emptyList_keepsState() {
        val base = baseState()
        assertEquals(base, base.withMessagesApplied(RoomMessagesResponse(ok = true), "me"))
        assertEquals(base, base.withMessagesApplied(null, "me"))
    }

    @Test
    fun controlsApply_mapsLocksRequestsMicModeAndInvite() {
        val response = RoomControlsResponse(
            ok = true,
            micMode = "apply",
            publicScreenEnabled = false,
            seatControls = listOf(SeatControlRow(seatIndex = 2, locked = true)),
            seatRequests = listOf(SeatRequestRow(userId = "u9")),
            seatInvite = SeatInviteRow(seatIndex = 3),
        )
        val after = baseState().withControlsApplied(response)
        assertEquals(setOf(2), after.lockedSeats)
        assertEquals(listOf("u9"), after.seatRequests)
        assertEquals("apply", after.micMode)
        assertFalse(after.publicScreenEnabled)
        assertEquals(3, after.incomingSeatInviteSeat)
    }

    @Test
    fun giftRankingApply_replacesList() {
        val response = RoomGiftRankingResponse(
            ok = true,
            ranking = listOf(
                GiftRankingRow(userId = "u2", displayName = "Ara", sentCoins = 1000L, giftCount = 3),
            ),
        )
        val after = baseState().withGiftRankingApplied(response)
        assertEquals(1, after.giftRanking.size)
        assertEquals("u2", after.giftRanking[0].userId)
        val base = baseState()
        assertEquals(base, base.withGiftRankingApplied(null))
    }

    @Test
    fun giftEventsApply_onlyOtherUsersBecomeChatLines() {
        val response = RoomGiftEventsResponse(
            ok = true,
            events = listOf(
                GiftEventRow(senderUserId = "u2", senderName = "Ara", giftId = "rose", count = 2),
                GiftEventRow(senderUserId = "me", senderName = "You", giftId = "rose", count = 1),
            ),
        )
        val after = baseState().withGiftEventsApplied(response, "me")
        assertEquals(2, after.giftEventsSeen)
        assertEquals(3, after.messages.size)
        assertTrue(after.messages.last().isSystem)
        assertTrue(after.messages.last().text.contains("Ara"))
        assertTrue(after.messages.last().text.contains("x2"))
    }

    @Test
    fun bannersApply_dedupesByIdAcrossFeeds() {
        val after = baseState().withBannersApplied(
            BannersResponse(ok = true, banners = listOf(BannerRow(id = "b1", name = "One"))),
            GlobalBannersResponse(
                ok = true,
                items = listOf(
                    BannerRow(id = "b1", name = "One"),
                    BannerRow(id = "b2", name = "Two"),
                ),
            ),
        )
        assertEquals(listOf("b1", "b2"), after.serverBanners.map { it.id })
        val base = baseState()
        assertEquals(base, base.withBannersApplied(null, null))
    }

    @Test
    fun joinMode_mappingAndUnknownFallsBackToDirect() {
        assertEquals(JoinMode.APPROVAL, joinModeFromServer("approval"))
        assertEquals(JoinMode.PROHIBIT, joinModeFromServer("prohibit"))
        assertEquals(JoinMode.DIRECT, joinModeFromServer("direct"))
        assertEquals(JoinMode.DIRECT, joinModeFromServer("weird"))
        assertEquals("approval", joinModeToServer(JoinMode.APPROVAL))
        assertEquals("prohibit", joinModeToServer(JoinMode.PROHIBIT))
        assertEquals("direct", joinModeToServer(JoinMode.DIRECT))
        val after = baseState().withJoinModeApplied(
            RoomJoinModeResponse(ok = true, joinMode = "approval"),
        )
        assertEquals(JoinMode.APPROVAL, after.joinMode)
    }

    @Test
    fun bgmApply_nullBgmClearsNowPlaying() {
        val withBgm = baseState().withBgmApplied(
            RoomBgmResponse(ok = true, bgm = RoomBgm(songTitle = "Song", singer = "Singer")),
        )
        assertEquals("Song", withBgm.roomBgm?.songTitle)
        val cleared = withBgm.withBgmApplied(RoomBgmResponse(ok = true, bgm = null))
        assertNull(cleared.roomBgm)
        val base = baseState()
        assertEquals(base, base.withBgmApplied(null))
    }

    @Test
    fun blacklistApply_replacesBannedSet() {
        val after = baseState().withBlacklistApplied(
            RoomBlacklistResponse(
                ok = true,
                blacklist = listOf(RoomBlacklistRow(userId = "bad1")),
            ),
        )
        assertEquals(setOf("bad1"), after.bannedUserIds)
    }

    @Test
    fun luckyGameApply_joiningSyncsPlayersNumbersAndDeadlines() {
        val response = LuckyGameResponse(
            ok = true,
            game = LuckyGameState(
                id = "g1", status = "joining", price = 10_000L, range = "1-9",
                joinDeadlineAt = 60_000L, drawDeadlineAt = 180_000L, pot = 20_000L,
                players = listOf(
                    LuckyGamePlayer(userId = "u2", seatIndex = 0, drawnNumber = 5),
                    LuckyGamePlayer(userId = "u3", seatIndex = 1, drawnNumber = null),
                ),
            ),
        )
        val after = baseState().withLuckyGameApplied(response)
        assertEquals("g1", after.luckyGameId)
        assertEquals(10_000, after.luckyPrice)
        assertEquals("1-9", after.luckyRange)
        assertEquals(setOf("u2", "u3"), after.luckyJoinedIds)
        assertEquals(mapOf("u2" to 5), after.luckyNumbers)
        assertEquals(LuckyPhase.JOINING, after.luckyPhase)
        assertTrue(after.luckyJoinOpen)
        assertEquals(60_000L, after.luckyJoinEndsAt)
        assertEquals(180_000L, after.luckyDrawEndsAt)
        assertEquals(20_000L, after.luckyPot)
    }

    @Test
    fun luckyGameApply_nullGameOrUnknownStatus_keepsLocalGame() {
        val base = baseState()
        assertEquals(base, base.withLuckyGameApplied(LuckyGameResponse(ok = true, game = null)))
        assertEquals(base, base.withLuckyGameApplied(null))
        assertNull(luckyPhaseFromServer("bogus"))
        assertEquals(LuckyPhase.DRAWING, luckyPhaseFromServer("drawing"))
        assertEquals(LuckyPhase.DONE, luckyPhaseFromServer("finished"))
        assertEquals(LuckyPhase.IDLE, luckyPhaseFromServer("cancelled"))
    }

    @Test
    fun pouchApply_nullPouchMeansNoOpenPouch() {
        val open = baseState().withPouchApplied(
            LuckyPouchResponse(
                ok = true,
                pouch = LuckyPouch(totalCoins = 100_000L, totalSlots = 5, claimed = false),
            ),
        )
        assertTrue(open.pouchActive)
        assertEquals(100_000, open.pouchTotalCoins)
        assertEquals(5, open.pouchSlots)
        val closed = open.withPouchApplied(LuckyPouchResponse(ok = true, pouch = null))
        assertFalse(closed.pouchActive)
        val base = baseState()
        assertEquals(base, base.withPouchApplied(null))
    }

    @Test
    fun rocketRewardApply_syncsClaimableAndReached() {
        val after = baseState().withRocketRewardApplied(
            RocketRewardResponse(ok = true, canClaim = true, reached = true),
        )
        assertTrue(after.rocketCanClaim)
        assertTrue(after.rocketRewardReached)
        val base = baseState()
        assertEquals(base, base.withRocketRewardApplied(null))
    }

    // ---- Full refresh fan-out ----

    private fun fullOkStubs(): Map<String, Any?> = mapOf(
        "roomMembers" to RoomMembersResponse(
            ok = true,
            members = listOf(
                RoomMember(userId = "owner1", isOwner = true, seatIndex = 0),
                RoomMember(userId = "u2", displayName = "Ara", seatIndex = 1, isAdmin = true),
            ),
        ),
        "roomControls" to RoomControlsResponse(
            ok = true, micMode = "free", publicScreenEnabled = true,
            seatControls = listOf(SeatControlRow(seatIndex = 2, locked = true)),
            seatRequests = listOf(SeatRequestRow(userId = "u9")),
        ),
        "roomSettings" to RoomSettingsResponse(
            ok = true,
            settings = RoomSettings(name = "Server Room", seatCount = 20, themeId = "dark"),
        ),
        "roomMessagesState" to RoomMessagesResponse(
            ok = true,
            messages = listOf(
                RoomMessageRow(userId = "u2", displayName = "Ara", text = "Hello server"),
            ),
        ),
        "roomGiftRanking" to RoomGiftRankingResponse(
            ok = true,
            ranking = listOf(GiftRankingRow(userId = "u2", sentCoins = 1000L, giftCount = 3)),
        ),
        "roomGiftEvents" to RoomGiftEventsResponse(
            ok = true,
            events = listOf(
                GiftEventRow(senderUserId = "u2", senderName = "Ara", giftId = "rose", count = 2),
            ),
        ),
        "activeBanners" to BannersResponse(
            ok = true, banners = listOf(BannerRow(id = "b1", name = "One")),
        ),
        "globalBanners" to GlobalBannersResponse(
            ok = true, items = listOf(BannerRow(id = "b2", name = "Two")),
        ),
        "roomJoinMode" to RoomJoinModeResponse(ok = true, joinMode = "approval"),
        "roomJoinRequests" to RoomJoinRequestsResponse(
            ok = true, requests = listOf(JoinRequestRow(userId = "u10")),
        ),
        "getRoomBgm" to RoomBgmResponse(
            ok = true, bgm = RoomBgm(songTitle = "Song", singer = "Singer"),
        ),
        "roomBlacklist" to RoomBlacklistResponse(
            ok = true, blacklist = listOf(RoomBlacklistRow(userId = "bad1")),
        ),
        "getLuckyGame" to LuckyGameResponse(
            ok = true,
            game = LuckyGameState(id = "g1", status = "joining", price = 10_000L, range = "1-9"),
        ),
        "roomLuckyPouch" to LuckyPouchResponse(
            ok = true, pouch = LuckyPouch(totalCoins = 100_000L, totalSlots = 5),
        ),
        "roomRocketRewardStatus" to RocketRewardResponse(
            ok = true, canClaim = true, reached = false,
        ),
    )

    @Test
    fun fullRefresh_allOk_appliesEveryAreaAndAdvancesGiftCursor() = runBlocking {
        val fake = fakeApi(fullOkStubs())
        val result = syncRoomFromServer(fake, "r1", "me", baseState(), giftEventsAfter = 0)
        assertFalse(result.failed)
        assertNull(result.error)
        assertEquals(1, result.giftEventsAfter)
        val state = result.state
        assertEquals(setOf("owner1", "u2"), state.seatedUserIds)
        assertEquals(setOf("u2"), state.adminUserIds)
        assertEquals(setOf(2), state.lockedSeats)
        assertEquals(listOf("u9"), state.seatRequests)
        assertEquals("Server Room", state.roomName)
        assertEquals(20, state.seatCount)
        assertEquals("official", state.themeId)
        assertEquals(1, state.giftRanking.size)
        assertEquals(1, state.giftEventsSeen)
        assertEquals(listOf("b1", "b2"), state.serverBanners.map { it.id })
        assertEquals(JoinMode.APPROVAL, state.joinMode)
        assertEquals(listOf("u10"), state.joinRequests.map { it.userId })
        assertEquals("Song", state.roomBgm?.songTitle)
        assertEquals(setOf("bad1"), state.bannedUserIds)
        assertEquals("g1", state.luckyGameId)
        assertTrue(state.pouchActive)
        assertTrue(state.rocketCanClaim)
        // Every refresh endpoint was called exactly once, in order.
        assertEquals(
            listOf(
                "roomMembers", "roomControls", "roomSettings", "roomMessagesState",
                "roomGiftRanking", "roomGiftEvents", "activeBanners", "globalBanners",
                "roomJoinMode", "roomJoinRequests", "getRoomBgm", "roomBlacklist",
                "getLuckyGame", "roomLuckyPouch", "roomRocketRewardStatus",
            ),
            fake.calls.map { it.method },
        )
    }

    @Test
    fun fullRefresh_allNull_keepsStateAndReportsFailure() = runBlocking {
        val fake = fakeApi()
        val base = baseState()
        val result = syncRoomFromServer(fake, "r1", "me", base, giftEventsAfter = 0)
        assertEquals(base, result.state)
        assertTrue(result.failed)
        assertNull(result.error)
        assertEquals(0, result.giftEventsAfter)
    }

    @Test
    fun fullRefresh_oneError_firstErrorWinsButRestStillApplies() = runBlocking {
        val stubs = fullOkStubs() + mapOf(
            "roomMembers" to RoomMembersResponse(ok = false, error = "room_not_found"),
        )
        val fake = fakeApi(stubs)
        val result = syncRoomFromServer(fake, "r1", "me", baseState(), giftEventsAfter = 0)
        assertTrue(result.failed)
        assertEquals("room_not_found", result.error)
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError(result.error),
        )
        // Members kept last-known (owner still seated alone)...
        assertEquals(setOf("owner1"), result.state.seatedUserIds)
        // ...but settings still applied.
        assertEquals("Server Room", result.state.roomName)
        assertEquals(20, result.state.seatCount)
    }
}
