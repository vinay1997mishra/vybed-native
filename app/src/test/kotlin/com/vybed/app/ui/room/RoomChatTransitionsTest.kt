package com.vybed.app.ui.room

import com.vybed.app.ui.party.RoomItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-transition tests for the Batch 2 part 4 room chat additions. */
class RoomChatTransitionsTest {

    private fun baseState(ownerName: String = "Owner") = RoomUiState(
        room = RoomItem(
            id = "r1", displayId = null, name = "Music Room",
            ownerName = ownerName, ownerUserId = "owner1",
            online = 3, seatCount = 12, avatarKey = null,
            partyMode = "", roomMode = "Friends-making Party", vipOnlyLevel = 0,
        ),
        seatedUserIds = setOf("owner1"),
        muted = false,
        messages = listOf(
            LocalChatMessage(senderName = "", text = "Welcome to Music Room!", isSystem = true),
            LocalChatMessage(senderName = "Owner", text = "Welcome everyone, make yourselves at home!"),
            LocalChatMessage(senderName = "Ara", text = "Hello!"),
        ),
        roomName = "Music Room",
        seatCount = 12,
        roomMode = "Friends-making Party",
        joinMode = JoinMode.DIRECT,
        themeId = "official",
        vipOnlyLevel = 0,
        announcement = "",
        isPrivate = false,
        publicScreenEnabled = false,
        giftCombo = 0,
        lastGiftName = null,
        bgmPlaying = false,
        bgmMuted = false,
        bgmVolume = 0.5f,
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
    fun welcomeOwner_replacesOwnerGreeting_idempotent() {
        val once = baseState().withWelcomeOwnerApplied("Owner", "owner1")
        assertEquals(3, once.messages.size)
        val row = once.messages[1]
        assertTrue(row.isWelcomeOwner)
        assertEquals("Owner", row.senderName)
        assertEquals("owner1", row.senderId)
        assertEquals("Welcome to the room", row.text)
        // Second apply is a no-op.
        assertEquals(once, once.withWelcomeOwnerApplied("Owner", "owner1"))
    }

    @Test
    fun welcomeOwner_suppressedAfterClear_neverReturns() {
        val suppressed = baseState().copy(welcomeSuppressed = true)
        assertEquals(suppressed, suppressed.withWelcomeOwnerApplied("Owner"))
    }

    @Test
    fun welcomeOwner_insertedFirstWhenNoOwnerLine() {
        val state = baseState().copy(
            messages = listOf(
                LocalChatMessage(senderName = "", text = "Welcome!", isSystem = true),
            ),
        )
        val applied = state.withWelcomeOwnerApplied("Owner")
        assertEquals(2, applied.messages.size)
        assertTrue(applied.messages.first().isWelcomeOwner)
    }

    @Test
    fun giftAnnouncement_appendsSystemLine() {
        val after = baseState().withGiftAnnouncement("Ara", "Rose", "Rio")
        assertEquals(4, after.messages.size)
        assertEquals("Ara sent Rose to Rio", after.messages.last().text)
        assertTrue(after.messages.last().isSystem)
    }

    @Test
    fun chatMessageDeleted_dropsOnlyThatId() {
        val state = baseState()
        val id = state.messages[2].id
        val after = state.withChatMessageDeleted(id)
        assertEquals(2, after.messages.size)
        assertTrue(after.messages.none { it.id == id })
    }

    @Test
    fun reactionShown_dedupsSameMessageId_pandaReplacesEmoji() {
        val empty = emptyMap<String, SeatReaction>()
        val shown = empty.withReactionShown("u1", SeatReaction("❤️", false, "m1"))
        assertEquals("❤️", shown["u1"]?.emoji)
        // Same message id again: no change.
        assertEquals(shown, shown.withReactionShown("u1", SeatReaction("🔥", false, "m1")))
        // Panda replaces the emoji.
        val panda = shown.withReactionShown("u1", SeatReaction("[panda:happy]", true, "m2"))
        assertTrue(panda["u1"]?.isPanda == true)
        // Clear only matches the current message id.
        assertEquals(panda, panda.withReactionCleared("u1", "m1"))
        assertTrue(panda.withReactionCleared("u1", "m2").isEmpty())
    }

    @Test
    fun giftLifetimeTotal_accumulatesInWithGiftSendApplied() {
        val state = baseState()
        val gift = com.vybed.app.ui.gifts.GiftItem(
            id = "rose",
            name = "Rose",
            emoji = "🌹",
            coinCost = 100L,
            vipLevel = 0,
            category = "normal",
        )
        val after = state.withGiftSendApplied(gift, listOf("Ara", "Rio"))
        assertEquals(200L, after.giftLifetimeTotal)
        assertEquals(0, roomLevelFromGiftTotal(after.giftLifetimeTotal))
        assertEquals(1, roomLevelFromGiftTotal(10_000_000L))
    }
}
