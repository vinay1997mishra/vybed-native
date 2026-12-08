package com.vybed.app.ui.party

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ghost-room guard tests (Mr. Wrong, 2026-12-08, consolidated check
 * item 1 — Tinni Seat bug class: a stale cached room re-inserted
 * into the list lets the user enter a room the server does not have).
 *
 * Pure JVM, no Android runtime. A deleted room must never come back
 * on refresh, and an owned room the server list does not know must
 * never be re-inserted.
 */
class GhostRoomGuardTest {

    private fun room(id: String, owner: String = "me") = RoomItem(
        id = id,
        displayId = id,
        name = "Room $id",
        ownerName = "Owner",
        ownerUserId = owner,
        online = 1,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Friends-making Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    )

    // ---- dropRoomById: the local delete path ----

    @Test
    fun dropRoomById_removesOnlyThatRoom() {
        val rooms = listOf(room("1"), room("2"), room("3"))
        val out = dropRoomById(rooms, "2")
        assertEquals(listOf("1", "3"), out.map { it.id })
    }

    @Test
    fun dropRoomById_deletedRoomStaysGoneOnRefreshRebuild() {
        // Refresh rebuilds from (createdRooms + placeholderRooms):
        // once the deleted room is dropped from createdRooms, a
        // rebuild from the remaining list can never resurrect it.
        val createdRooms = listOf(room("local-1"), room("local-2"))
        val afterDelete = dropRoomById(createdRooms, "local-1")
        val rebuilt = afterDelete + listOf(room("10000001"))
        assertEquals(listOf("local-2", "10000001"), rebuilt.map { it.id })
    }

    @Test
    fun dropRoomById_unknownId_changesNothing() {
        val rooms = listOf(room("1"), room("2"))
        assertEquals(rooms, dropRoomById(rooms, "nope"))
    }

    @Test
    fun dropRoomById_emptyListStaysEmpty() {
        assertEquals(emptyList<RoomItem>(), dropRoomById(emptyList(), "1"))
    }

    @Test
    fun dropRoomById_otherOwnersRoomsUntouched() {
        val rooms = listOf(room("1", "me"), room("2", "someone-else"))
        val out = dropRoomById(rooms, "1")
        assertEquals(listOf("2"), out.map { it.id })
    }

    // ---- reconcileOwnedRooms: the backend-connect path ----

    @Test
    fun reconcileOwnedRooms_dropsGhostOwnedRoom() {
        val owned = listOf(room("100"), room("200"))
        val out = reconcileOwnedRooms(setOf("100"), owned)
        assertEquals(listOf("100"), out.map { it.id })
    }

    @Test
    fun reconcileOwnedRooms_allOnServer_keepsAll() {
        val owned = listOf(room("100"), room("200"))
        assertEquals(owned, reconcileOwnedRooms(setOf("100", "200", "300"), owned))
    }

    @Test
    fun reconcileOwnedRooms_emptyServerList_dropsAllOwned() {
        val owned = listOf(room("100"), room("200"))
        assertEquals(emptyList<RoomItem>(), reconcileOwnedRooms(emptySet(), owned))
    }

    @Test
    fun reconcileOwnedRooms_emptyOwnedStaysEmpty() {
        assertEquals(
            emptyList<RoomItem>(),
            reconcileOwnedRooms(setOf("100"), emptyList()),
        )
    }

    @Test
    fun reconcileOwnedRooms_orderKept() {
        val owned = listOf(room("300"), room("100"), room("200"))
        val out = reconcileOwnedRooms(setOf("100", "200", "300"), owned)
        assertEquals(listOf("300", "100", "200"), out.map { it.id })
    }

    // ---- isGhostRoom ----

    @Test
    fun isGhostRoom_missingFromServer_isGhost() {
        assertTrue(isGhostRoom("999", setOf("100", "200")))
    }

    @Test
    fun isGhostRoom_presentOnServer_isNotGhost() {
        assertFalse(isGhostRoom("100", setOf("100", "200")))
    }
}
