package com.vybed.app.ui.party

import com.vybed.app.data.api.FakeBackendApi
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.api.SearchResponse
import com.vybed.app.data.api.SocialUserRow
import com.vybed.app.ui.family.Family
import com.vybed.app.ui.family.FamilyMember
import com.vybed.app.ui.family.FamilyRole
import com.vybed.app.ui.family.monthlyRowsFor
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Batch 2 integration tests: the wiring the coordinator added on
 * `batch2-local` actually behaves — global search (local + server),
 * room <-> summary mapping, family monthly rows, global ranking rows.
 * No live connection, no network.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Batch2IntegrationTest {

    private fun wiringTest(block: suspend TestScope.() -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            block()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.viewModel(api: com.vybed.app.data.api.BackendApi? = null): PartyViewModel =
        PartyViewModel(MutableStateFlow("91000001"), MutableStateFlow("Tester"), api)

    @Test
    fun `searchGlobal local filters rooms and keeps no users`() = wiringTest {
        val vm = viewModel()
        advanceUntilIdle()
        vm.searchGlobal("10000004")
        val state = vm.uiState.value
        assertEquals(listOf("10000004"), state.globalSearchRooms.map { it.id })
        assertTrue(state.globalSearchUsers.isEmpty())
        assertTrue(state.globalSearched)
        vm.searchGlobal("   ")
        assertTrue(vm.uiState.value.globalSearchRooms.isEmpty())
        assertTrue(vm.uiState.value.globalSearchUsers.isEmpty())
    }

    @Test
    fun `searchGlobal server keeps rooms and users`() = wiringTest {
        val api = FakeBackendApi()
        val room = RoomSummary(
            id = "20000001", displayId = "20000001", name = "Server Room",
            ownerName = "Owner", ownerUserId = "91000001", online = 12,
            seatCount = 12, avatarKey = null, partyMode = "Friends-making Party",
            roomMode = "voice", vipOnlyLevel = 0,
        )
        val user = SocialUserRow(
            id = "91000002", userId = "91000002", displayName = "Meera",
            publicId = "91000002", avatarKey = null,
        )
        api.handlers["search"] = { SearchResponse(ok = true, rooms = listOf(room), users = listOf(user)) }
        val vm = viewModel(api)
        advanceUntilIdle()
        vm.searchGlobal("meera")
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(listOf("20000001"), state.globalSearchRooms.map { it.id })
        assertEquals(listOf("91000002"), state.globalSearchUsers.map { it.effectiveId })
        assertTrue(state.globalSearched)
        assertTrue(api.wasCalled("search"))
    }

    @Test
    fun `toRoomSummary round-trips through toRoomItem`() {
        val room = RoomItem(
            id = "10000004", displayId = "10000004", name = "Chai Room",
            ownerName = "Meera", ownerUserId = "91000002", online = 42,
            seatCount = 12, avatarKey = null, partyMode = "Friends-making Party",
            roomMode = "voice", vipOnlyLevel = 0,
        )
        val summary = room.toRoomSummary()
        assertEquals(room.id, summary.id)
        assertEquals(room.name, summary.name)
        assertEquals(room.online, summary.online)
        val back = summary.toRoomItem()
        assertEquals(room, back)
    }

    @Test
    fun `monthlyRowsFor ranks members by contribution desc`() {
        val family = Family(
            id = "f1", name = "Fam", tag = "FAM",
            members = listOf(
                FamilyMember(id = "u1", name = "A", role = FamilyRole.MEMBER, contribution = 100L),
                FamilyMember(id = "u2", name = "B", role = FamilyRole.MEMBER, contribution = 500L),
                FamilyMember(id = "u3", name = "C", role = FamilyRole.MEMBER, contribution = 250L),
            ),
        )
        val rows = monthlyRowsFor(family)
        assertEquals(listOf("u2", "u3", "u1"), rows.map { it.userId })
        assertEquals(listOf(1, 2, 3), rows.map { it.rank })
        assertEquals(500L, rows.first().value)
    }

    @Test
    fun `globalRankingRows ranks rooms by online desc`() {
        val rooms = listOf(
            RoomItem(
                id = "r1", displayId = "r1", name = "One", ownerName = "O1",
                ownerUserId = "o1", online = 5, seatCount = 12, avatarKey = null,
                partyMode = "Friends-making Party", roomMode = "voice", vipOnlyLevel = 0,
            ),
            RoomItem(
                id = "r2", displayId = "r2", name = "Two", ownerName = "O2",
                ownerUserId = "o2", online = 90, seatCount = 12, avatarKey = null,
                partyMode = "Friends-making Party", roomMode = "voice", vipOnlyLevel = 0,
            ),
            RoomItem(
                id = "r3", displayId = "r3", name = "Three", ownerName = "O3",
                ownerUserId = "o3", online = 30, seatCount = 12, avatarKey = null,
                partyMode = "Friends-making Party", roomMode = "voice", vipOnlyLevel = 0,
            ),
        )
        val rows = globalRankingRows(rooms)
        assertEquals(listOf("r2", "r3", "r1"), rows.map { it.roomId })
        assertEquals(90L, rows.first().score)
    }
}
