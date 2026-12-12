package com.vybed.app.ui.party

import com.vybed.app.data.api.RoomSummary
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Room Pin ordering (Mr. Wrong, 2026-12-12): pinned room fixed on
 * its number, ALL empty rooms hidden, unpinned order = gifting +
 * people. Same weighting as the GCloud rooms.js helper.
 */
class RoomPinOrderTest {

    private fun room(
        id: String,
        online: Int,
        pin: Int = 0,
        gift: Long = 0,
        owner: String = "owner-$id",
    ) = RoomItem(
        id = id, displayId = id, name = "Room $id", ownerName = owner,
        ownerUserId = owner, online = online, seatCount = 12,
        avatarKey = null, partyMode = "Friends-making Party",
        roomMode = "voice", vipOnlyLevel = 0,
        pinPosition = pin, giftTotal = gift,
    )

    private fun ids(rooms: List<RoomItem>) = rooms.map { it.id }

    @Test
    fun pinStaysOnItsNumberWhateverTheOnlineCount() {
        val rooms = listOf(
            room("a", 100), room("b", 90), room("pin", 1, pin = 3),
            room("c", 80), room("d", 70),
        )
        assertEquals(listOf("a", "b", "pin", "c", "d"),
            ids(applyRoomPinOrder(rooms)))
        val busy = rooms.map {
            if (it.id == "pin") it.copy(online = 9999) else it
        }
        assertEquals(listOf("a", "b", "pin", "c", "d"),
            ids(applyRoomPinOrder(busy)))
    }

    @Test
    fun emptyRoomsHiddenPinnedOrNotAndReturnWhenPeopleCome() {
        val rooms = listOf(
            room("a", 100), room("empty", 0), room("pin", 0, pin = 3),
            room("b", 90), room("c", 80),
        )
        assertEquals(listOf("a", "b", "c"), ids(applyRoomPinOrder(rooms)))
        val back = rooms.map {
            when (it.id) {
                "empty" -> it.copy(online = 95)
                "pin" -> it.copy(online = 2)
                else -> it
            }
        }
        // Pin wapas apne number 3 par, khali wala bhi wapas list me.
        assertEquals(listOf("a", "empty", "pin", "b", "c"),
            ids(applyRoomPinOrder(back)))
    }

    @Test
    fun ordinaryUsersWithoutOwnerAdminStillShowPinAtNumber() {
        // Correction 2026-12-12 23:05: owner/admin shart nahi hai.
        val rooms = listOf(
            room("a", 100), room("users-only", 90),
            room("pin", 5, pin = 2), room("b", 80),
        )
        assertEquals(listOf("a", "pin", "users-only", "b"),
            ids(applyRoomPinOrder(rooms)))
    }

    @Test
    fun ownEmptyRoomStaysVisibleMineException() {
        val rooms = listOf(
            room("a", 100), room("mine", 0, owner = "me"),
            room("other-empty", 0),
        )
        assertEquals(listOf("a", "mine"),
            ids(applyRoomPinOrder(rooms, myId = "me")))
    }

    @Test
    fun giftingLiftsRoomAboveBusierNonGiftingPinUnmoved() {
        val rooms = listOf(
            room("busy", 50, gift = 0),
            room("gifting", 10, gift = 1_000_000),
            room("pin", 5, pin = 3),
            room("huge", 100, gift = 0),
        )
        // score: huge 100, gifting 10+60=70, busy 50; pin fixed at 3.
        assertEquals(70.0, roomOrderScore(rooms[1]), 0.01)
        assertEquals(listOf("huge", "gifting", "pin", "busy"),
            ids(applyRoomPinOrder(rooms)))
    }

    @Test
    fun pinPastEndClampsToLastSlot() {
        val rooms = listOf(room("a", 10), room("pin", 1, pin = 100))
        assertEquals(listOf("a", "pin"), ids(applyRoomPinOrder(rooms)))
    }

    @Test
    fun pinPositionAndGiftTotalParseFromServerJson() {
        val json = Json { ignoreUnknownKeys = true }
        val pinned = json.decodeFromString<RoomSummary>(
            """{"id":"92000001","online":5,"pin_position":3,""" +
                """"gift_total":1000000}""",
        )
        assertEquals(3, pinned.pinPosition)
        assertEquals(1_000_000L, pinned.giftTotal)
        val unpinned = json.decodeFromString<RoomSummary>(
            """{"id":"92000002","online":5,"pin_position":null}""",
        )
        assertEquals(0, unpinned.pinPosition)
        assertEquals(0L, unpinned.giftTotal)
        // Mapping carries both fields into the list model.
        assertEquals(3, pinned.toRoomItem().pinPosition)
        assertEquals(1_000_000L, pinned.toRoomItem().giftTotal)
    }
}
