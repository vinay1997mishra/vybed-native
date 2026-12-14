package com.vybed.app.ui.party

import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.BannerRow
import com.vybed.app.data.api.BannersResponse
import com.vybed.app.data.api.CreateRoomResponse
import com.vybed.app.data.api.FamilyListResponse
import com.vybed.app.data.api.FamilyListRow
import com.vybed.app.data.api.RoomListResponse
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.api.SearchResponse
import com.vybed.app.data.api.SetRoomAvatarResponse
import com.vybed.app.data.api.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 1b Party/Discover wiring tests (FUNCTION-MATCH-AUDIT §1).
 *
 * Proves, with a fake [BackendApi]:
 * (a) null client -> local / placeholder behavior unchanged,
 * (b) fake client -> the right method is called with the right args,
 * (c) null / error response -> last-known state kept.
 *
 * The ViewModel's Main dispatcher is the test scheduler (virtual time),
 * so the 600ms simulated local load costs no real time. No live
 * connection, no network: the fake answers in-memory only.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PartyWiringTest {

    /** One wiring test on the test scheduler; Main is reset afterwards. */
    private fun wiringTest(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }

    /** Builds the ViewModel without an Android Context (flow constructor). */
    private fun TestScope.viewModel(
        api: BackendApi? = null,
        userId: String? = "91000001",
        displayName: String? = "Tester",
    ): PartyViewModel =
        PartyViewModel(MutableStateFlow(userId), MutableStateFlow(displayName), api)

    private fun serverRoom(
        id: String,
        name: String = "Room $id",
        ownerName: String = "Owner $id",
        ownerUserId: String = "owner-$id",
        online: Int = 50,
        seatCount: Int = 12,
    ) = RoomSummary(
        id = id,
        displayId = id,
        name = name,
        ownerName = ownerName,
        ownerUserId = ownerUserId,
        online = online,
        seatCount = seatCount,
        avatarKey = null,
        partyMode = "Friends-making Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    )

    private fun roomItem(
        id: String,
        ownerUserId: String = "other",
        online: Int = 5,
    ) = RoomItem(
        id = id,
        displayId = id,
        name = "Room $id",
        ownerName = "Owner",
        ownerUserId = ownerUserId,
        online = online,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Friends-making Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    )

    // -- (a) null client: local / placeholder behavior unchanged ---------

    @Test
    fun `null client loads placeholder rooms unchanged`() = wiringTest {
        val vm = viewModel()
        assertFalse(vm.isConnected)
        advanceUntilIdle()
        val state = vm.uiState.value
        // List order (2026-12-12): gifting + people score desc;
        // placeholders have no gifting, so online desc.
        assertEquals(
            placeholderRooms().sortedByDescending { it.online }.map { it.id },
            state.rooms.map { it.id },
        )
        assertTrue(state.myRooms.isEmpty())
        assertEquals(
            listOf("10000002", "10000003", "10000005"),
            state.recentRooms.map { it.id },
        )
        assertEquals(
            setOf("10000001", "10000004", "10000007"),
            state.followedRooms.map { it.id }.toSet(),
        )
        assertTrue(state.serverBanners.isEmpty())
        assertTrue(state.topFamilies.isEmpty())
        assertEquals(null, state.searchResults)
        assertFalse(state.isLoading)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `null client search filters locally by name owner and room number`() = wiringTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.search("10000004")
        assertEquals(listOf("10000004"), vm.uiState.value.searchResults?.map { it.id })
        assertEquals("10000004", vm.uiState.value.searchQuery)
        vm.search("MEERA")
        assertEquals(listOf("10000002"), vm.uiState.value.searchResults?.map { it.id })
        vm.search("a")
        // Every placeholder matches "a" (name or owner); online DESC.
        assertEquals(
            listOf(
                "10000004", "10000007", "10000001", "10000002", "10000008",
                "10000003", "10000005", "10000010", "10000006", "10000009",
            ),
            vm.uiState.value.searchResults?.map { it.id },
        )
        vm.search("zzz-no-match")
        assertEquals(emptyList<String>(), vm.uiState.value.searchResults?.map { it.id })
        vm.search("   ")
        assertEquals(null, vm.uiState.value.searchResults)
        assertEquals("", vm.uiState.value.searchQuery)
    }

    @Test
    fun `null client createRoom creates locally`() = wiringTest {
        val vm = viewModel()
        advanceUntilIdle()
        assertTrue(vm.createRoom("My Room", 12, "Friends-making Party", "voice", 0))
        val state = vm.uiState.value
        assertEquals("91000001", state.rooms.first().id)
        assertEquals("91000001", state.rooms.first().displayId)
        assertEquals("My Room", state.rooms.first().name)
        assertEquals(listOf(state.rooms.first().id), state.myRooms.map { it.id })
    }

    @Test
    fun `recordRecent moves room to front and caps at four`() = wiringTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.recordRecent("10000005")
        assertEquals(
            listOf("10000005", "10000002", "10000003"),
            vm.uiState.value.recentRooms.map { it.id },
        )
        vm.recordRecent("10000001")
        vm.recordRecent("10000004")
        vm.recordRecent("10000007")
        assertEquals(
            listOf("10000007", "10000004", "10000001", "10000005"),
            vm.uiState.value.recentRooms.map { it.id },
        )
        vm.recordRecent("10000002")
        assertEquals(4, vm.uiState.value.recentRooms.size)
        assertEquals("10000002", vm.uiState.value.recentRooms.first().id)
        vm.recordRecent("unknown-id")
        assertEquals(4, vm.uiState.value.recentRooms.size)
    }

    @Test
    fun `toggleFollow flips the local followed list`() = wiringTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.toggleFollow("10000002")
        assertEquals(
            setOf("10000001", "10000004", "10000007", "10000002"),
            vm.uiState.value.followedRooms.map { it.id }.toSet(),
        )
        vm.toggleFollow("10000001")
        assertEquals(
            setOf("10000004", "10000007", "10000002"),
            vm.uiState.value.followedRooms.map { it.id }.toSet(),
        )
    }

    // -- (b) fake client: right method, right args ------------------------

    @Test
    fun `fake client refresh loads server rooms banners and families`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(
                serverRoom("20000001", "Server One", online = 40),
                serverRoom("20000002", "Offline Other", online = 0),
                serverRoom("", "Blank Id", online = 10),
                serverRoom("91000001", "My Server Room", ownerUserId = "91000001", online = 0),
            ),
        )
        api.followedRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One", online = 40)),
        )
        api.activeBannersResult = BannersResponse(
            ok = true,
            banners = listOf(
                BannerRow(id = "b1", name = "Sale", assetKey = "a", link = "room:20000001"),
                BannerRow(id = "b2", name = "Event", assetKey = "b", link = ""),
            ),
        )
        api.familyListResult = FamilyListResponse(
            ok = true,
            families = listOf(
                FamilyListRow(id = "f1", name = "Small", experience = 10L),
                FamilyListRow(id = "f2", name = "Big", experience = 500L),
            ),
        )
        val vm = viewModel(api)
        assertTrue(vm.isConnected)
        advanceUntilIdle()
        val state = vm.uiState.value
        // Blank-id and offline-stranger rows are dropped; my offline room stays.
        assertEquals(listOf("20000001", "91000001"), state.rooms.map { it.id })
        assertEquals(listOf("91000001"), state.myRooms.map { it.id })
        assertEquals(listOf("20000001"), state.followedRooms.map { it.id })
        assertEquals(listOf("b1", "b2"), state.serverBanners.map { it.id })
        // Families sort EXP DESC (Dart _loadTopFamilies).
        assertEquals(listOf("f2", "f1"), state.topFamilies.map { it.id })
        assertEquals(1, api.listRoomsCalls)
        assertEquals(listOf("91000001"), api.followedRoomsCalls)
        assertEquals(1, api.activeBannersCalls)
        assertEquals(listOf(null), api.familyListCalls)
    }

    @Test
    fun `followedRooms is not called without a user id`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        val vm = viewModel(api, userId = null)
        advanceUntilIdle()
        assertEquals(listOf("20000001"), vm.uiState.value.rooms.map { it.id })
        assertTrue(api.followedRoomsCalls.isEmpty())
    }

    @Test
    fun `recordRecent ignores offline rooms`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(
                serverRoom("91000001", "My Offline Room", ownerUserId = "91000001", online = 0),
                serverRoom("20000001", "Online Room", online = 10),
            ),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        // Score order: online room first, my offline room kept last.
        assertEquals(
            listOf("20000001", "91000001"),
            vm.uiState.value.rooms.map { it.id },
        )
        vm.recordRecent("91000001")
        assertTrue(vm.uiState.value.recentRooms.isEmpty())
        vm.recordRecent("20000001")
        assertEquals(listOf("20000001"), vm.uiState.value.recentRooms.map { it.id })
    }

    @Test
    fun `removeRoom keeps server rooms`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        vm.removeRoom("20000001") // Not a created room -> no-op.
        assertEquals(listOf("20000001"), vm.uiState.value.rooms.map { it.id })
        vm.createRoomLocal("Local", 12, "Friends-making Party", "voice", 0)
        val localId = vm.uiState.value.rooms.first().id
        vm.removeRoom(localId)
        assertEquals(listOf("20000001"), vm.uiState.value.rooms.map { it.id })
    }

    @Test
    fun `fake client createRoom calls server with the right args`() = wiringTest {
        val api = FakeBackendApi()
        api.createRoomResult = CreateRoomResponse(ok = true, roomId = "91000001")
        val vm = viewModel(api)
        advanceUntilIdle()
        assertTrue(vm.createRoom("My Server Room", 16, "Singing Party", "voice", 1))
        assertEquals(1, api.createRoomCalls.size)
        val call = api.createRoomCalls.first()
        assertEquals("91000001", call.ownerUserId)
        assertEquals("Tester", call.ownerName)
        assertEquals("My Server Room", call.name)
        assertEquals(16, call.seatCount)
        assertEquals("Singing Party", call.partyMode)
        assertEquals("voice", call.roomMode)
        assertEquals(1, call.vipOnly)
        val state = vm.uiState.value
        assertEquals("91000001", state.rooms.first().id)
        assertEquals("91000001", state.myRooms.first().id)
        assertTrue(api.uploadImageCalls.isEmpty())
        assertTrue(api.setRoomAvatarCalls.isEmpty())
    }

    @Test
    fun `fake client createRoom with avatar uploads and sets it`() = wiringTest {
        val api = FakeBackendApi()
        api.createRoomResult = CreateRoomResponse(ok = true, roomId = "91000001")
        api.uploadImageResult = "rooms/91000001/avatar-123.png"
        api.setRoomAvatarResult =
            SetRoomAvatarResponse(ok = true, avatarKey = "rooms/91000001/avatar-123.png")
        val vm = viewModel(api)
        advanceUntilIdle()
        val bytes = "fake-png-bytes".toByteArray()
        assertTrue(
            vm.createRoom("Pic Room", 12, "Friends-making Party", "voice", 0, bytes, "image/png"),
        )
        advanceUntilIdle() // photo upload peeche chalta hai
        assertEquals(1, api.uploadImageCalls.size)
        val upload = api.uploadImageCalls.first()
        assertTrue(upload.key.startsWith("rooms/91000001/avatar-"))
        assertTrue(upload.key.endsWith(".png"))
        assertEquals("image/png", upload.contentType)
        assertTrue(upload.bytes.contentEquals(bytes))
        assertEquals(
            listOf(Triple("91000001", "91000001", "rooms/91000001/avatar-123.png")),
            api.setRoomAvatarCalls,
        )
    }

    @Test
    fun `fake client search calls server and sorts online desc`() = wiringTest {
        val api = FakeBackendApi()
        api.searchResult = SearchResponse(
            ok = true,
            rooms = listOf(
                serverRoom("30000001", "Chai House", online = 30),
                serverRoom("30000002", "Chai Point", online = 90),
            ),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        vm.search("chai")
        advanceUntilIdle()
        assertEquals(listOf("chai"), api.searchCalls)
        assertEquals(
            listOf("30000002", "30000001"),
            vm.uiState.value.searchResults?.map { it.id },
        )
    }

    // -- (c) null / error response: last-known state kept -----------------

    @Test
    fun `fake client null responses keep last-known state`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        api.followedRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        api.activeBannersResult = BannersResponse(
            ok = true,
            banners = listOf(BannerRow(id = "b1", name = "Sale")),
        )
        api.familyListResult = FamilyListResponse(
            ok = true,
            families = listOf(FamilyListRow(id = "f1", name = "Fam")),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        val before = vm.uiState.value
        api.listRoomsResult = null
        api.followedRoomsResult = null
        api.activeBannersResult = null
        api.familyListResult = null
        vm.refresh()
        advanceUntilIdle()
        val after = vm.uiState.value
        assertEquals(before.rooms, after.rooms)
        assertEquals(before.followedRooms, after.followedRooms)
        assertEquals(before.serverBanners, after.serverBanners)
        assertEquals(before.topFamilies, after.topFamilies)
        assertFalse(after.isLoading)
        assertFalse(after.isRefreshing)
    }

    @Test
    fun `fake client error payloads keep last-known state`() = wiringTest {
        val api = FakeBackendApi()
        api.listRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        api.followedRoomsResult = RoomListResponse(
            ok = true,
            rooms = listOf(serverRoom("20000001", "Server One")),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        val before = vm.uiState.value
        api.listRoomsResult = RoomListResponse(ok = false, rooms = emptyList(), error = "boom")
        api.followedRoomsResult = RoomListResponse(ok = false, rooms = emptyList(), error = "boom")
        api.activeBannersResult = BannersResponse(ok = false, banners = emptyList(), error = "boom")
        api.familyListResult = FamilyListResponse(ok = false, families = emptyList(), error = "boom")
        vm.refresh()
        advanceUntilIdle()
        val after = vm.uiState.value
        assertEquals(before.rooms, after.rooms)
        assertEquals(before.followedRooms, after.followedRooms)
        assertEquals(before.serverBanners, after.serverBanners)
        assertEquals(before.topFamilies, after.topFamilies)
    }

    @Test
    fun `fake client createRoom null response returns false and keeps the list`() = wiringTest {
        val api = FakeBackendApi()
        api.createRoomResult = null
        val vm = viewModel(api)
        advanceUntilIdle()
        assertFalse(vm.createRoom("Nope", 12, "Friends-making Party", "voice", 0))
        assertTrue(vm.uiState.value.rooms.isEmpty())
        assertEquals(1, api.createRoomCalls.size)
    }

    @Test
    fun `fake client createRoom error payload returns false`() = wiringTest {
        val api = FakeBackendApi()
        api.createRoomResult = CreateRoomResponse(ok = false, roomId = null, error = "denied")
        val vm = viewModel(api)
        advanceUntilIdle()
        assertFalse(vm.createRoom("Nope", 12, "Friends-making Party", "voice", 0))
        assertTrue(vm.uiState.value.rooms.isEmpty())
    }

    @Test
    fun `fake client search null response keeps last-known results`() = wiringTest {
        val api = FakeBackendApi()
        api.searchResult = SearchResponse(
            ok = true,
            rooms = listOf(serverRoom("30000001", "Chai House", online = 30)),
        )
        val vm = viewModel(api)
        advanceUntilIdle()
        vm.search("chai")
        advanceUntilIdle()
        assertEquals(listOf("30000001"), vm.uiState.value.searchResults?.map { it.id })
        api.searchResult = null
        vm.search("chai")
        advanceUntilIdle()
        assertEquals(listOf("30000001"), vm.uiState.value.searchResults?.map { it.id })
        assertEquals(2, api.searchCalls.size)
        vm.search("")
        assertEquals(null, vm.uiState.value.searchResults)
    }

    // -- Pure mapping helpers --------------------------------------------

    @Test
    fun `toRoomItem maps every server field`() {
        val row = RoomSummary(
            id = "1",
            displayId = "1",
            name = "N",
            ownerName = "O",
            ownerUserId = "u1",
            online = 7,
            seatCount = 42,
            avatarKey = "k",
            partyMode = "P",
            roomMode = "game",
            vipOnlyLevel = 5,
        )
        val item = row.toRoomItem()
        assertEquals("1", item.id)
        assertEquals("1", item.displayId)
        assertEquals("N", item.name)
        assertEquals("O", item.ownerName)
        assertEquals("u1", item.ownerUserId)
        assertEquals(7, item.online)
        assertEquals(42, item.seatCount)
        assertEquals("k", item.avatarKey)
        assertEquals("P", item.partyMode)
        assertEquals("game", item.roomMode)
        assertEquals(5, item.vipOnlyLevel)
    }

    @Test
    fun `visibleRooms drops blank ids and offline strangers but keeps my offline room`() {
        val rooms = listOf(
            roomItem("", online = 5),
            roomItem("off", ownerUserId = "other", online = 0),
            roomItem("mine-off", ownerUserId = "me", online = 0),
            roomItem("on", ownerUserId = "other", online = 3),
        )
        // My offline room stays (Mine exception) but orders by score.
        assertEquals(listOf("on", "mine-off"), visibleRooms(rooms, "me").map { it.id })
    }

    @Test
    fun `mergeRooms dedupes by id preferring the server row`() {
        val created = listOf(
            roomItem("local-1"),
            roomItem("s1", ownerUserId = "me").copy(name = "Local copy"),
        )
        val remote = listOf(roomItem("s1", ownerUserId = "me").copy(name = "Server copy"))
        val merged = mergeRooms(created, remote)
        assertEquals(listOf("local-1", "s1"), merged.map { it.id })
        assertEquals("Server copy", merged[1].name)
    }
}

/**
 * Fake [BackendApi] for the Party/Discover wiring tests.
 *
 * The 8 Party/Discover call sites record their calls and return their
 * configurable `*Result` var (null by default = no server answer). The
 * other 213 interface methods are no-ops returning null / Unit — they
 * were generated from the real interface (see /tmp/gen_fake_party.py),
 * so this class stays complete if the interface grows only by editing
 * the generated block below.
 */
class FakeBackendApi : BackendApi {

    data class CreateRoomCall(
        val ownerUserId: String,
        val ownerName: String,
        val name: String,
        val seatCount: Int,
        val partyMode: String,
        val roomMode: String,
        val vipOnly: Int,
    )

    data class UploadImageCall(
        val key: String,
        val bytes: ByteArray,
        val contentType: String,
    )

    var listRoomsResult: RoomListResponse? = null
    var listRoomsCalls = 0
    var followedRoomsResult: RoomListResponse? = null
    val followedRoomsCalls = mutableListOf<String>()
    var activeBannersResult: BannersResponse? = null
    var activeBannersCalls = 0
    var familyListResult: FamilyListResponse? = null
    val familyListCalls = mutableListOf<String?>()
    var searchResult: SearchResponse? = null
    val searchCalls = mutableListOf<String>()
    var createRoomResult: CreateRoomResponse? = null
    val createRoomCalls = mutableListOf<CreateRoomCall>()
    var uploadImageResult: String? = null
    val uploadImageCalls = mutableListOf<UploadImageCall>()
    var setRoomAvatarResult: SetRoomAvatarResponse? = null
    val setRoomAvatarCalls = mutableListOf<Triple<String, String, String>>()

    override suspend fun listRooms(): RoomListResponse? {
        listRoomsCalls++
        return listRoomsResult
    }

    override suspend fun search(query: String): SearchResponse? {
        searchCalls += query
        return searchResult
    }

    override suspend fun followedRooms(userId: String): RoomListResponse? {
        followedRoomsCalls += userId
        return followedRoomsResult
    }

    override suspend fun activeBanners(): BannersResponse? {
        activeBannersCalls++
        return activeBannersResult
    }

    override suspend fun familyList(country: String?): FamilyListResponse? {
        familyListCalls += country
        return familyListResult
    }

    override suspend fun createRoom(ownerUserId: String, ownerName: String, name: String, seatCount: Int, partyMode: String, roomMode: String, vipOnly: Int): CreateRoomResponse? {
        createRoomCalls += CreateRoomCall(
            ownerUserId, ownerName, name, seatCount, partyMode, roomMode, vipOnly,
        )
        return createRoomResult
    }

    override suspend fun uploadImage(key: String, bytes: ByteArray, contentType: String): String? {
        uploadImageCalls += UploadImageCall(key, bytes, contentType)
        return uploadImageResult
    }

    override suspend fun setRoomAvatar(roomId: String, userId: String, avatarKey: String): SetRoomAvatarResponse? {
        setRoomAvatarCalls += Triple(roomId, userId, avatarKey)
        return setRoomAvatarResult
    }

    override suspend fun health(): HealthResponse? = null

    override suspend fun authConfig(): AuthConfig? = null

    override suspend fun apiConfig(): ApiConfig? = null

    override suspend fun startGoogleSession(idToken: String): SessionResponse? = null

    override suspend fun bindGoogleIdentity(idToken: String): BindGoogleResponse? = null

    override suspend fun refreshSession(): SessionResponse? = null

    override suspend fun roomMembers(roomId: String): RoomMembersResponse? = null

    override suspend fun wallet(userId: String): WalletResponse? = null

    override suspend fun userProfile(userId: String, recordVisit: Boolean): UserProfileResponse? = null

    override suspend fun saveUserProfile(request: SaveProfileRequest): SaveProfileResponse? = null

    override suspend fun giftCatalog(userId: String): GiftCatalogResponse? = null

    override suspend fun setUserLanguage(userId: String, language: String): OkResponse? = null

    override suspend fun setUserAvatar(userId: String, avatarKey: String): OkResponse? = null

    override suspend fun userByPublicId(publicId: String): UserByPublicIdResponse? = null

    override suspend fun profileVisitorsSummary(userId: String): VisitorsResponse? = null

    override suspend fun socialStats(userId: String): SocialStatsResponse? = null

    override suspend fun followStatus(userId: String, targetUserId: String): FollowStatusResponse? = null

    override suspend fun setUserFollow(userId: String, targetUserId: String, follow: Boolean): FollowResponse? = null

    override suspend fun followers(userId: String): FollowersResponse? = null

    override suspend fun following(userId: String): FollowingResponse? = null

    override suspend fun blockedUsers(userId: String): BlockedUsersResponse? = null

    override suspend fun setUserBlocked(userId: String, targetUserId: String, blocked: Boolean): BlockResponse? = null

    override suspend fun friends(userId: String): FriendsResponse? = null

    override suspend fun addFriend(userId: String, friendUserId: String): OkResponse? = null

    override suspend fun removeFriend(userId: String, friendUserId: String): OkResponse? = null

    override suspend fun profileMedia(userId: String?): ProfileMediaResponse? = null

    override suspend fun saveProfileMedia(slot: String, assetKey: String): OkResponse? = null

    override suspend fun deleteProfileMedia(slot: String): OkResponse? = null

    override suspend fun profileTrends(userId: String, limit: Int): ProfileTrendsResponse? = null

    override suspend fun addProfileTrend(userId: String, text: String): AddProfileTrendResponse? = null

    override suspend fun medals(userId: String): MedalsResponse? = null

    override suspend fun idLevelStatus(userId: String): IdLevelResponse? = null

    override suspend fun shareRoomForIdLevel(userId: String, roomId: String): IdLevelShareResponse? = null

    override suspend fun claimIdLevelReward(userId: String, level: Int): OkResponse? = null

    override suspend fun joinRoom(roomId: String, userId: String, displayName: String, password: String?): OkResponse? = null

    override suspend fun leaveRoom(roomId: String, userId: String): OkResponse? = null

    override suspend fun deleteRoom(roomId: String, userId: String): OkResponse? = null

    override suspend fun setSeat(roomId: String, userId: String, seatIndex: Int?, micMuted: Boolean): OkResponse? = null

    override suspend fun setRoomAdmin(roomId: String, actorUserId: String, targetUserId: String, admin: Boolean): OkResponse? = null

    override suspend fun removeRoomMember(roomId: String, actorUserId: String, targetUserId: String, ban: Boolean): OkResponse? = null

    override suspend fun roomControls(roomId: String): RoomControlsResponse? = null

    override suspend fun setRoomControl(roomId: String, userId: String, action: String, seatIndex: Int?, targetUserId: String?, enabled: Boolean?, locked: Boolean?, muted: Boolean?, banned: Boolean?, accepted: Boolean?, micMode: String?, vipOnly: Int?): RoomControlResponse? = null

    override suspend fun requestRoomSeat(roomId: String, userId: String, seatIndex: Int): OkResponse? = null

    override suspend fun resolveRoomSeatRequest(roomId: String, userId: String, targetUserId: String, approved: Boolean): OkResponse? = null

    override suspend fun roomSettings(roomId: String): RoomSettingsResponse? = null

    override suspend fun saveRoomSettings(roomId: String, userId: String, name: String, seatCount: Int, locked: Boolean, announcement: String, themeId: String, groupPkEnabled: Boolean, welcomeImageKey: String, partyMode: String, roomMode: String, seatThemeId: String): OkResponse? = null

    override suspend fun roomThemes(roomId: String): RoomThemesResponse? = null

    override suspend fun createRoomTheme(roomId: String, name: String, assetKey: String, policyConfirmed: Boolean, durationDays: Int, permanent: Boolean): OkResponse? = null

    override suspend fun roomMessagesState(roomId: String): RoomMessagesResponse? = null

    override suspend fun sendRoomMessage(roomId: String, userId: String, text: String, imageKey: String?): SendRoomMessageResponse? = null

    override suspend fun clearRoomChat(roomId: String, userId: String): OkResponse? = null

    override suspend fun roomGiftEvents(roomId: String, after: Int, afterId: String, eventId: String): RoomGiftEventsResponse? = null

    override suspend fun roomGiftRanking(roomId: String, period: String?): RoomGiftRankingResponse? = null

    override suspend fun globalRanking(kind: String, period: String): GlobalRankingResponse? = null

    override suspend fun roomRocketRewardStatus(roomId: String, rocketLevel: Int): RocketRewardResponse? = null

    override suspend fun claimRoomRocketReward(roomId: String, rocketLevel: Int): RocketRewardResponse? = null

    override suspend fun roomBlacklist(roomId: String): RoomBlacklistResponse? = null

    override suspend fun unblockRoomMember(roomId: String, targetUserId: String): OkResponse? = null

    override suspend fun roomJoinMode(roomId: String): RoomJoinModeResponse? = null

    override suspend fun setRoomJoinMode(roomId: String, joinMode: String): OkResponse? = null

    override suspend fun roomJoinRequests(roomId: String): RoomJoinRequestsResponse? = null

    override suspend fun resolveJoinRequest(roomId: String, targetUserId: String, action: String): OkResponse? = null

    override suspend fun claimRoomReward(roomId: String, type: String): ClaimRoomRewardResponse? = null

    override suspend fun reportRoom(roomId: String, userId: String, reason: String, details: String): OkResponse? = null

    override suspend fun roomFollowStatus(roomId: String, userId: String): RoomFollowStatusResponse? = null

    override suspend fun setRoomFollow(roomId: String, userId: String, follow: Boolean): OkResponse? = null

    override suspend fun roomKickStatus(roomId: String, userId: String): RoomKickStatusResponse? = null

    override suspend fun globalBanners(): GlobalBannersResponse? = null

    override suspend fun getRoomBgm(roomId: String): RoomBgmResponse? = null

    override suspend fun broadcastRoomBgm(roomId: String, songTitle: String, singer: String): OkResponse? = null

    override suspend fun stopRoomBgm(roomId: String): OkResponse? = null

    override suspend fun roomMembersOrNull(roomId: String): RoomMembersResponse? = null

    override suspend fun sendGift(roomId: String?, senderUserId: String, receiverUserId: String, giftId: String, coinCost: Long, count: Int, idempotencyKey: String): SendGiftResponse? = null

    override suspend fun customGifts(userId: String): CustomGiftsResponse? = null

    override suspend fun createCustomGift(): OkResponse? = null

    override suspend fun uniqueIdCatalog(userId: String): UniqueIdCatalogResponse? = null

    override suspend fun purchaseUniqueId(userId: String, publicId: String): PurchaseUniqueIdResponse? = null

    override suspend fun cosmetics(userId: String): CosmeticsResponse? = null

    override suspend fun purchaseCosmetic(userId: String, itemId: String, recipientUserId: String?): PurchaseCosmeticResponse? = null

    override suspend fun equipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? = null

    override suspend fun unequipCosmetic(userId: String, itemId: String): EquipCosmeticResponse? = null

    override suspend fun vipStatus(userId: String): VipStatusResponse? = null

    override suspend fun vipDailyRewardStatus(userId: String): VipDailyRewardResponse? = null

    override suspend fun claimVipDailyReward(userId: String): VipDailyRewardResponse? = null

    override suspend fun updateVipPreference(userId: String, key: String, enabled: Boolean): VipPreferenceResponse? = null

    override suspend fun changeVipUniqueId(userId: String, customId: String): ChangeVipUniqueIdResponse? = null

    override suspend fun sendVipSayHi(userId: String, receiverUserId: String, message: String): VipSayHiResponse? = null

    override suspend fun vipSupportTickets(userId: String): VipSupportTicketsResponse? = null

    override suspend fun createVipSupportTicket(userId: String, subject: String, message: String): CreateVipSupportTicketResponse? = null

    override suspend fun vipSupportTicket(userId: String, ticketId: String): VipSupportTicketResponse? = null

    override suspend fun replyVipSupportTicket(userId: String, ticketId: String, message: String): OkResponse? = null

    override suspend fun rechargeProviders(): RechargeProvidersResponse? = null

    override suspend fun playPacks(): PlayPacksResponse? = null

    override suspend fun verifyPlayPurchase(productId: String, purchaseToken: String): VerifyPlayPurchaseResponse? = null

    override suspend fun coinsHistory(userId: String): CoinsHistoryResponse? = null

    override suspend fun diamondsHistory(userId: String): DiamondsHistoryResponse? = null

    override suspend fun convertDiamonds(userId: String, diamonds: Long): ConvertDiamondsResponse? = null

    override suspend fun roleWalletDetail(userId: String, walletType: String): RoleWalletDetailResponse? = null

    override suspend fun setRoleWalletCredential(userId: String, walletType: String, credential: String, oldCredential: String?): RoleWalletCredentialResponse? = null

    override suspend fun roleWalletCoinTransfer(userId: String, walletType: String, receiverUserId: String, receiverWalletType: String?, coins: Long, credential: String, idempotencyKey: String): RoleWalletTransferResponse? = null

    override suspend fun coinSellerTransfer(sellerUserId: String, receiverUserId: String, coins: Long, pin: String, idempotencyKey: String): RoleWalletTransferResponse? = null

    override suspend fun weeklySignInStatus(userId: String): WeeklySignInResponse? = null

    override suspend fun claimWeeklySignIn(userId: String): WeeklySignInClaimResponse? = null

    override suspend fun mineTasks(userId: String): MineTasksResponse? = null

    override suspend fun claimMineTask(userId: String, taskId: String): ClaimMineTaskResponse? = null

    override suspend fun inviteSummary(userId: String): InviteSummaryResponse? = null

    override suspend fun bindInvitationCode(userId: String, invitationCode: String, deviceKey: String?): BindInvitationResponse? = null

    override suspend fun withdrawInviteDollars(userId: String, providerUserId: String, amountUsdCents: Long, idempotencyKey: String): WithdrawInviteDollarsResponse? = null

    override suspend fun inbox(userId: String): InboxResponse? = null

    override suspend fun messageThread(userId: String, otherUserId: String): MessageThreadResponse? = null

    override suspend fun sendDirectMessage(senderUserId: String, receiverUserId: String, text: String, imageKey: String?): SendDirectMessageResponse? = null

    override suspend fun deleteConversation(userId: String, otherUserId: String): DeleteConversationResponse? = null

    override suspend fun muteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? = null

    override suspend fun unmuteMessageUser(userId: String, mutedUserId: String): MessageMuteResponse? = null

    override suspend fun mutedMessageUsers(userId: String): MutedMessageUsersResponse? = null

    override suspend fun officialMessages(): OfficialMessagesResponse? = null

    override suspend fun activityMessages(userId: String): ActivityMessagesResponse? = null

    override suspend fun markActivityMessagesRead(userId: String, itemIds: List<String>): MarkActivityReadResponse? = null

    override suspend fun inboxRedEnvelopes(userId: String, otherUserId: String): RedEnvelopesResponse? = null

    override suspend fun sendInboxRedEnvelope(senderUserId: String, receiverUserId: String, amount: Long): SendRedEnvelopeResponse? = null

    override suspend fun claimInboxRedEnvelope(userId: String, envelopeId: String): ClaimRedEnvelopeResponse? = null

    override suspend fun startDirectCall(userId: String, receiverUserId: String): DirectCallResponse? = null

    override suspend fun incomingDirectCall(userId: String): DirectCallResponse? = null

    override suspend fun respondDirectCall(userId: String, callId: String, accept: Boolean): DirectCallResponse? = null

    override suspend fun directCallStatus(userId: String, callId: String): DirectCallResponse? = null

    override suspend fun endDirectCall(userId: String, callId: String): DirectCallResponse? = null

    override suspend fun callMuteSettings(userId: String): CallMuteSettingsResponse? = null

    override suspend fun setCallMuteSettings(userId: String, muteAll: Boolean?, ringtone: String?): CallMuteSettingsResponse? = null

    override suspend fun muteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? = null

    override suspend fun unmuteCallUser(userId: String, mutedUserId: String): CallMuteSettingsResponse? = null

    override suspend fun mutedCallUsers(userId: String): MutedCallUsersResponse? = null

    override suspend fun registerPushDevice(userId: String, token: String, enabled: Boolean, deviceKey: String?): PushDeviceResponse? = null

    override suspend fun setMessagePushEnabled(userId: String, enabled: Boolean): PushPreferencesResponse? = null

    override suspend fun fruitPartyRound(): FruitPartyRoundResponse? = null

    override suspend fun fruitPartyMyBets(): FruitPartyMyBetsResponse? = null

    override suspend fun fruitPartyHistory(): FruitPartyHistoryResponse? = null

    override suspend fun fruitPartyBet(userId: String, fruitKey: String, amount: Long, requestId: String): FruitPartyBetResponse? = null

    override suspend fun greedyGirlRound(): GreedyGirlRoundResponse? = null

    override suspend fun greedyGirlMyBets(): GreedyGirlMyBetsResponse? = null

    override suspend fun greedyGirlHistory(): GreedyGirlHistoryResponse? = null

    override suspend fun greedyGirlBet(userId: String, foodKey: String, amount: Long, requestId: String): GreedyGirlBetResponse? = null

    override suspend fun aviatorRound(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun aviatorMyBets(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun aviatorHistory(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun aviatorBet(amount: Long, requestId: String, autoCashout: Double?): kotlinx.serialization.json.JsonElement? = null

    override suspend fun aviatorCashout(requestId: String): kotlinx.serialization.json.JsonElement? = null

    override suspend fun lucky777State(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun lucky777Spin(amount: Long, requestId: String): kotlinx.serialization.json.JsonElement? = null

    override suspend fun lucky777MySpins(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun megawheelState(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun megawheelSpin(amount: Long, requestId: String): kotlinx.serialization.json.JsonElement? = null

    override suspend fun megawheelMySpins(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun dragontigerState(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun dragontigerDeal(amount: Long, choice: String, requestId: String): kotlinx.serialization.json.JsonElement? = null

    override suspend fun dragontigerMyDeals(): kotlinx.serialization.json.JsonElement? = null

    override suspend fun ludoState(roomId: String, playerCount: Int?, colorPair: String?): LudoStateResponse? = null

    override suspend fun ludoRoll(roomId: String): LudoStateResponse? = null

    override suspend fun ludoMove(roomId: String, tokenIndex: Int): LudoStateResponse? = null

    override suspend fun ludoLeave(roomId: String): LudoStateResponse? = null

    override suspend fun ludoReset(roomId: String): LudoStateResponse? = null

    override suspend fun createLuckyGame(roomId: String, price: Long, range: String): LuckyGameResponse? = null

    override suspend fun getLuckyGame(roomId: String): LuckyGameResponse? = null

    override suspend fun joinLuckyGame(roomId: String, gameId: String, seatIndex: Int): LuckyGameResponse? = null

    override suspend fun cancelLuckyGame(roomId: String, gameId: String): LuckyGameResponse? = null

    override suspend fun startLuckyGame(roomId: String, gameId: String): LuckyGameResponse? = null

    override suspend fun drawLuckyGame(roomId: String, gameId: String): LuckyGameResponse? = null

    override suspend fun drawRoomLuckyNumber(roomId: String, price: Long, range: String): LuckyNumberDrawResponse? = null

    override suspend fun luckyNumberEvents(roomId: String): LuckyNumberEventsResponse? = null

    override suspend fun roomLuckyPouch(roomId: String): LuckyPouchResponse? = null

    override suspend fun createRoomLuckyPouch(roomId: String, userId: String, totalCoins: Long, slots: Int, requestId: String): CreateLuckyPouchResponse? = null

    override suspend fun claimRoomLuckyPouch(roomId: String, userId: String): ClaimLuckyPouchResponse? = null

    override suspend fun gameRooms(userId: String): GameRoomsResponse? = null

    override suspend fun createGameRoom(userId: String, name: String): CreateGameRoomResponse? = null

    override suspend fun gameRoom(roomId: String, userId: String): GameRoomResponse? = null

    override suspend fun joinGameRoom(roomId: String, userId: String): JoinGameRoomResponse? = null

    override suspend fun tapGameRoom(roomId: String, userId: String): TapGameRoomResponse? = null

    override suspend fun leaveGameRoom(roomId: String, userId: String): OkResponse? = null

    override suspend fun gameRoomMessages(roomId: String, userId: String): GameRoomMessagesResponse? = null

    override suspend fun sendGameRoomMessage(roomId: String, userId: String, text: String): SendGameRoomMessageResponse? = null

    override suspend fun familyState(userId: String): FamilyStateResponse? = null

    override suspend fun createFamily(userId: String, name: String, tag: String, approvalRequired: Boolean, logoKey: String?, idempotencyKey: String): CreateFamilyResponse? = null

    override suspend fun requestFamilyJoin(userId: String, familyId: String): FamilyJoinRequestResponse? = null

    override suspend fun resolveFamilyJoin(userId: String, targetUserId: String, approve: Boolean): FamilyJoinResolveResponse? = null

    override suspend fun setFamilyAdmin(userId: String, targetUserId: String, admin: Boolean): FamilySetRoleResponse? = null

    override suspend fun setFamilyRole(userId: String, targetUserId: String, role: String): FamilySetRoleResponse? = null

    override suspend fun removeFamilyMember(userId: String, targetUserId: String): OkResponse? = null

    override suspend fun leaveFamily(userId: String): FamilyLeaveResponse? = null

    override suspend fun updateFamilyNameTag(userId: String, name: String?, tag: String?): UpdateFamilyNameTagResponse? = null

    override suspend fun updateFamilyNotice(userId: String, notice: String): FamilyNoticeResponse? = null

    override suspend fun familyWalletTransfers(limit: Int): FamilyWalletTransfersResponse? = null

    override suspend fun sendFamilyCoins(receiverUserId: String, coins: Long, idempotencyKey: String): SendFamilyCoinsResponse? = null

    override suspend fun familyCheckIn(userId: String): FamilyCheckInResponse? = null

    override suspend fun familyDetail(familyId: String): FamilyDetailResponse? = null

    override suspend fun familyMonthlyRanking(familyId: String, kind: String): FamilyMonthlyRankingResponse? = null

    override suspend fun familyTasks(): FamilyTasksResponse? = null

    override suspend fun familyTaskProgress(userId: String, kind: String, minutes: Int): FamilyTaskProgressResponse? = null

    override suspend fun familyVault(familyId: String, limit: Int): FamilyVaultResponse? = null

    override suspend fun familyTrends(familyId: String, limit: Int): FamilyTrendsResponse? = null

    override suspend fun createFamilyTrendPost(userId: String, text: String): CreateFamilyTrendPostResponse? = null

    override suspend fun likeFamilyTrendPost(userId: String, postId: String): LikeFamilyTrendPostResponse? = null

    override suspend fun commentFamilyTrendPost(userId: String, postId: String, text: String): CommentFamilyTrendPostResponse? = null

    override suspend fun familyTrendComments(postId: String): FamilyTrendCommentsResponse? = null

    override suspend fun familyWeekly(familyId: String): FamilyWeeklyResponse? = null

    override suspend fun familyLuckyWheelSpin(userId: String, familyId: String, idempotencyKey: String): FamilyLuckyWheelSpinResponse? = null

    override suspend fun familyLuckyDrawRecords(familyId: String, limit: Int): FamilyLuckyDrawRecordsResponse? = null

    override suspend fun cpState(userId: String): CpResponse? = null

    override suspend fun cpRequest(userId: String, targetUserId: String, idempotencyKey: String): CpRequestResponse? = null

    override suspend fun cpRespond(userId: String, accept: Boolean): CpResponse? = null

    override suspend fun cpDisconnectRequest(userId: String, idempotencyKey: String): CpResponse? = null

    override suspend fun cpDisconnectRespond(userId: String, accept: Boolean): CpResponse? = null

    override suspend fun cpHeartbeat(userId: String, action: String, choice: String?): CpResponse? = null

    override suspend fun cpDisconnect(userId: String, idempotencyKey: String): CpResponse? = null

    override suspend fun cpSetRing(userId: String, ringId: String?): CpResponse? = null

    override suspend fun cpMemories(userId: String): CpMemoriesResponse? = null

    override suspend fun addCpMemory(userId: String, text: String): AddCpMemoryResponse? = null

    override suspend fun cpRanking(limit: Int): CpRankingResponse? = null

    override suspend fun feedbackHistory(userId: String): FeedbackHistoryResponse? = null

    override suspend fun submitFeedback(userId: String, category: String, message: String, deviceInfo: String?, screenshotKey: String?): SubmitFeedbackResponse? = null

    override suspend fun submitCrashReport(userId: String, error: String, stack: String, route: String, deviceInfo: String, appVersion: String): CrashReportResponse? = null

    override suspend fun legalConsentAccepted(version: String): LegalConsentResponse? = null

    override suspend fun acceptLegalConsent(version: String): LegalConsentResponse? = null

    override suspend fun signH5Page(key: String): H5SignResponse? = null

    override suspend fun uploadUserFile(key: String, bytes: ByteArray, contentType: String): String? = null
}
