package com.vybed.app.ui.room

import com.vybed.app.data.state.isValidOwnerId
import com.vybed.app.data.state.normalizeOwnerId
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.syncRoomOwnerId
import com.vybed.app.ui.party.withOwnerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Owner Panel ID change -> Room ID sync tests (Mr. Wrong, 2026-12-08
 * — FINAL). Pure JVM tests — no Android runtime (a real
 * RoomViewModel / AppState needs a Context + SharedPreferences, so
 * the ViewModel-level wiring — [RoomViewModel.changeOwnerId] calling
 * [AppState.updateUserId] then [RoomUiState.withOwnerIdChanged] —
 * is the code path, and these tests pin the pure transitions it
 * applies).
 *
 * Rules:
 * - Room ID = owner ID: one change moves BOTH to the same number.
 * - 1-digit IDs ("5", "7") ARE allowed — NO minimum length, NO
 *   maximum length cap (2026-12-08 ~13:43 IST — supersedes the
 *   "1–9 digits" brief). Digits only.
 * - Empty rejects; letters reject; all-zeros ("0", "000") reject
 *   (normalizing strips leading zeros and nothing is left).
 * - After a change the old ID shows nowhere (roomNumber == new id).
 */
class OwnerIdChangeTest {

    // ---- Validation: 1-digit IDs allowed, no minimum / maximum ----

    @Test
    fun oneDigit_five_accepted() {
        assertTrue(isValidOwnerId("5"))
        assertEquals("5", normalizeOwnerId("5"))
    }

    @Test
    fun oneDigit_seven_accepted() {
        assertTrue(isValidOwnerId("7"))
        assertEquals("7", normalizeOwnerId("7"))
    }

    @Test
    fun empty_rejected() {
        assertFalse(isValidOwnerId(""))
        assertNull(normalizeOwnerId(""))
        assertFalse(isValidOwnerId("   "))
        assertNull(normalizeOwnerId("   "))
    }

    @Test
    fun letters_rejected() {
        assertFalse(isValidOwnerId("abc"))
        assertFalse(isValidOwnerId("12a"))
        assertFalse(isValidOwnerId("9x"))
        assertNull(normalizeOwnerId("12a"))
    }

    @Test
    fun zero_rejected_allZerosNormalizeToEmpty() {
        assertFalse(isValidOwnerId("0"))
        assertNull(normalizeOwnerId("0"))
        assertFalse(isValidOwnerId("000"))
        assertNull(normalizeOwnerId("000"))
    }

    @Test
    fun leadingZeros_strippedNeverPadded() {
        assertEquals("5", normalizeOwnerId("05"))
        assertEquals("7", normalizeOwnerId("007"))
        assertTrue(isValidOwnerId("05"))
    }

    @Test
    fun longId_noMaximumCap() {
        // Beyond the old 9-digit brief: no strict maximum is enforced.
        assertTrue(isValidOwnerId("123456789012"))
        assertEquals("123456789012", normalizeOwnerId("123456789012"))
    }

    @Test
    fun exampleIds_accepted() {
        assertTrue(isValidOwnerId("91000001"))
        assertTrue(isValidOwnerId("92000002"))
    }

    // ---- RoomItem: id + owner move together ----

    private fun myRoom() = RoomItem(
        id = "91000001",
        displayId = "91000001",
        name = "My Room",
        ownerName = "Owner",
        ownerUserId = "91000001",
        online = 3,
        seatCount = 12,
        avatarKey = null,
        partyMode = "",
        roomMode = "Friends-making Party",
        vipOnlyLevel = 0,
    )

    @Test
    fun withOwnerId_example_roomIdEqualsOwnerId() {
        val changed = myRoom().withOwnerId("92000002")
        assertEquals("92000002", changed.id)
        assertEquals("92000002", changed.ownerUserId)
        assertEquals("92000002", changed.roomNumber)
        assertEquals("92000002", changed.displayId)
    }

    @Test
    fun withOwnerId_oneDigit_showsAsIsWithoutPadding() {
        val changed = myRoom().withOwnerId("5")
        assertEquals("5", changed.roomNumber)
        assertEquals("5", changed.ownerUserId)
        assertEquals("5", changed.id)
    }

    // ---- RoomUiState: old ID survives nowhere ----

    private fun baseState() = RoomUiState(
        room = myRoom(),
        seatedUserIds = setOf("91000001", "local-guest-1"),
        muted = false,
        messages = emptyList(),
        roomName = "My Room",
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
        bannedUserIds = setOf("local-guest-9"),
        mutedUserIds = emptySet(),
        adminUserIds = setOf("local-guest-1"),
        lockedSeats = emptySet(),
        seatRequests = listOf("local-me"),
        seatInvites = listOf("91000001"),
        luckyPrice = 0,
        luckyRange = "1-9",
        luckyJoinedIds = setOf("91000001", "local-guest-1"),
        luckyNumbers = mapOf("91000001" to 7, "local-guest-1" to 3),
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

    @Test
    fun withOwnerIdChanged_example_oldIdNowhere() {
        val after = baseState().withOwnerIdChanged(
            oldUserIds = setOf("91000001", "local-me"),
            newUserId = "92000002",
        )
        assertEquals("92000002", after.room.roomNumber)
        assertEquals("92000002", after.room.ownerUserId)
        assertEquals(setOf("92000002", "local-guest-1"), after.seatedUserIds)
        assertEquals(listOf("92000002"), after.seatRequests)
        assertEquals(listOf("92000002"), after.seatInvites)
        assertEquals(setOf("92000002", "local-guest-1"), after.luckyJoinedIds)
        assertEquals(mapOf("92000002" to 7, "local-guest-1" to 3), after.luckyNumbers)
        // The old owner id AND the old local id survive nowhere.
        assertFalse(after.seatedUserIds.contains("91000001"))
        assertFalse(after.seatedUserIds.contains("local-me"))
        assertFalse(after.luckyJoinedIds.contains("91000001"))
        assertFalse(after.luckyNumbers.containsKey("91000001"))
        assertFalse(after.seatRequests.contains("91000001"))
        assertFalse(after.seatRequests.contains("local-me"))
        // Unrelated users are untouched.
        assertEquals(setOf("local-guest-9"), after.bannedUserIds)
        assertEquals(setOf("local-guest-1"), after.adminUserIds)
    }

    @Test
    fun withOwnerIdChanged_oneDigit_roomShowsOneDigit() {
        val after = baseState().withOwnerIdChanged(
            oldUserIds = setOf("91000001", "local-me"),
            newUserId = "5",
        )
        assertEquals("5", after.room.roomNumber)
        assertEquals("5", after.room.ownerUserId)
        assertEquals(setOf("5", "local-guest-1"), after.seatedUserIds)
        assertFalse(after.seatedUserIds.contains("91000001"))
    }

    // ---- Party "My room" sync: only my rooms move ----

    @Test
    fun syncRoomOwnerId_onlyMyRoomsMove() {
        val mine = RoomItem(
            id = "local-123",
            displayId = null,
            name = "My Room",
            ownerName = "You",
            ownerUserId = "91000001",
            online = 1,
            seatCount = 12,
            avatarKey = null,
            partyMode = "",
            roomMode = "Friends-making Party",
            vipOnlyLevel = 0,
        )
        val others = RoomItem(
            id = "10000001",
            displayId = "10000001",
            name = "Dil Se Dosti",
            ownerName = "Aarav",
            ownerUserId = "user_aarav",
            online = 128,
            seatCount = 12,
            avatarKey = null,
            partyMode = "Friends-making Party",
            roomMode = "voice",
            vipOnlyLevel = 0,
        )
        val synced = syncRoomOwnerId(listOf(mine, others), "91000001", "5")
        assertEquals("5", synced[0].id)
        assertEquals("5", synced[0].ownerUserId)
        assertEquals("5", synced[0].roomNumber)
        // The placeholder room is untouched.
        assertEquals(others, synced[1])
    }

    @Test
    fun syncRoomOwnerId_noMatch_noChange() {
        val rooms = listOf(myRoom())
        assertEquals(rooms, syncRoomOwnerId(rooms, "someone-else", "5"))
    }
}
