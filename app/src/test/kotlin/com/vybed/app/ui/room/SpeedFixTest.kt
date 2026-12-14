package com.vybed.app.ui.room

import com.vybed.app.data.api.ApiClient
import com.vybed.app.ui.party.RoomItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Speed permanent fix (2026-12-15) regression tests. */
class SpeedFixTest {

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


    @Test
    fun dispatcher_allowsRoomFanOutInParallel() {
        val d = ApiClient.fastDispatcher()
        // Room khulte hi 15 call — default 5/host queue me rukta tha.
        assertTrue(d.maxRequestsPerHost >= 15)
        assertTrue(d.maxRequests >= d.maxRequestsPerHost)
    }

    @Test
    fun criticalMerge_showsSeatDpAndLockImmediately() {
        val live = baseState()
        val critical = baseState().copy(
            seatedUserIds = setOf("owner1", "guest1"),
            seatIndexByUserId = mapOf("guest1" to 2),
            memberNames = mapOf("guest1" to "Guest One"),
            memberCosmetics = mapOf(
                "guest1" to MemberCosmetics(avatarKey = "dp/guest1.png"),
            ),
            lockedSeats = setOf(5),
        )
        val merged = mergeCriticalRoomState(live, critical, "me")
        assertEquals(setOf("owner1", "guest1"), merged.seatedUserIds)
        assertEquals("dp/guest1.png", merged.memberCosmetics["guest1"]?.avatarKey)
        assertEquals(setOf(5), merged.lockedSeats)
    }

    @Test
    fun criticalMerge_neverEatsMyOptimisticSeatOrUnmute() {
        val live = baseState().copy(
            seatedUserIds = setOf("owner1", "me"),
            seatIndexByUserId = mapOf("me" to 3),
            mySeatTakenAtMillis = 2_000L,
            muted = false,
            lastLocalUnmuteAtMillis = 2_000L,
            giftCombo = 7,
        )
        val stale = baseState().copy(
            seatedUserIds = setOf("owner1"),
            muted = true,
            mutedUserIds = setOf("me"),
            giftCombo = 0,
        )
        val merged = mergeCriticalRoomState(live, stale, "me")
        assertTrue("me" in merged.seatedUserIds)
        assertEquals(3, merged.seatIndexByUserId["me"])
        assertFalse(merged.muted)
        assertFalse("me" in merged.mutedUserIds)
        // Local gift combo critical merge se reset nahi hota.
        assertEquals(7, merged.giftCombo)
    }
}
