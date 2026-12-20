package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Server error-string mapper tests (Mr. Wrong, 2026-12-08,
 * consolidated check item 1 — Tinni Seat bug class).
 *
 * Pure JVM, no Android runtime. Every known server sentence maps to
 * its own user message — nothing known ever falls into the generic
 * "Something went wrong. Please try again.", and the old generic
 * "Seat is not available" is never produced at all.
 */
class ServerErrorMapTest {

    // ---- Locked ----

    @Test
    fun locked_plainSentence_mapsToLocked() {
        assertEquals("This seat is locked.", mapServerError("Seat is locked"))
    }

    @Test
    fun locked_code_mapsToLocked() {
        assertEquals("This seat is locked.", mapServerError("seat_locked"))
    }

    @Test
    fun locked_bareWord_mapsToLocked() {
        assertEquals("This seat is locked.", mapServerError("locked"))
    }

    @Test
    fun locked_codeInsideSentence_mapsToLocked() {
        assertEquals(
            "This seat is locked.",
            mapServerError("error: seat_locked, please retry"),
        )
    }

    // ---- Room not found / ghost room ----

    @Test
    fun roomNotFound_plainSentence_mapsToRoomGone() {
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError("Room not found"),
        )
    }

    @Test
    fun roomNotFound_code_mapsToRoomGone() {
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError("room_not_found"),
        )
    }

    @Test
    fun roomNotFound_noLongerExists_mapsToRoomGone() {
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError("This room no longer exists"),
        )
    }

    // ---- Occupied ----

    @Test
    fun occupied_plainSentenceWithoutNumber_mapsToOccupied() {
        assertEquals("This seat is occupied.", mapServerError("Seat is already occupied"))
    }

    @Test
    fun occupied_code_mapsToOccupied() {
        assertEquals("This seat is occupied.", mapServerError("seat_occupied"))
    }

    @Test
    fun occupied_withSeatNumber_namesTheSeat() {
        assertEquals("Seat 5 is occupied.", mapServerError("Seat 5 is already occupied"))
    }

    @Test
    fun occupied_withHashNumber_namesTheSeat() {
        assertEquals("Seat 12 is occupied.", mapServerError("seat #12 is occupied"))
    }

    @Test
    fun occupied_bareWordWithNumber_namesTheSeat() {
        assertEquals("Seat 3 is occupied.", mapServerError("seat 3 is occupied"))
    }

    @Test
    fun occupied_roomIdIsNotTheSeatNumber() {
        // "Room 123, seat occupied" — 123 is the room, not the seat.
        assertEquals("This seat is occupied.", mapServerError("Room 123, seat occupied"))
    }

    // ---- Banned ----

    @Test
    fun banned_plainWord_mapsToBanned() {
        assertEquals(
            "You are banned from this room.",
            mapServerError("You are banned from this room"),
        )
    }

    @Test
    fun banned_insideSentence_mapsToBanned() {
        assertEquals(
            "You are banned from this room.",
            mapServerError("error: user is banned"),
        )
    }

    @Test
    fun banned_blockedWord_mapsToBanned() {
        // "blocked" contains "locked" as a substring — it must still
        // map to banned, never to the locked message.
        assertEquals(
            "You are banned from this room.",
            mapServerError("You are blocked from this room"),
        )
    }

    @Test
    fun locked_unlockedWord_doesNotMapToLocked() {
        // "unlocked" contains "locked" — not a lock error.
        assertEquals(
            "Something went wrong. Please try again.",
            mapServerError("Seat is unlocked"),
        )
    }

    // ---- Unknown / blank ----

    @Test
    fun unknown_goesGeneric_neverSeatNotAvailable() {
        assertEquals(
            "Something went wrong. Please try again.",
            mapServerError("something exploded on the server"),
        )
    }

    @Test
    fun blank_goesGeneric() {
        assertEquals("Something went wrong. Please try again.", mapServerError("   "))
    }

    @Test
    fun null_goesGeneric() {
        assertEquals("Something went wrong. Please try again.", mapServerError(null))
    }

    @Test
    fun empty_goesGeneric() {
        assertEquals("Something went wrong. Please try again.", mapServerError(""))
    }

    // ---- Case-insensitive + substring ----

    @Test
    fun caseInsensitive_uppercaseLocked() {
        assertEquals("This seat is locked.", mapServerError("SEAT IS LOCKED"))
    }

    @Test
    fun caseInsensitive_mixedCaseRoomNotFound() {
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError("rOoM NoT FoUnD"),
        )
    }

    @Test
    fun caseInsensitive_uppercaseOccupiedWithNumber() {
        assertEquals("Seat 7 is occupied.", mapServerError("SEAT 7 IS ALREADY OCCUPIED"))
    }

    @Test
    fun substring_bannedInsideLongerSentence() {
        assertEquals(
            "You are banned from this room.",
            mapServerError("Join failed: the user has been banned by the owner"),
        )
    }

    // ---- Priority: room-gone beats seat errors ----

    @Test
    fun roomGone_beatsSeatError() {
        // A ghost-room sentence that also names a seat is still a
        // ghost room, not a seat problem.
        assertEquals(
            "This room no longer exists. Please leave and rejoin.",
            mapServerError("Room not found: seat is locked"),
        )
    }

    // ---- Seat number extraction ----

    @Test
    fun extractSeatNumber_plainSeat5() {
        assertEquals(5, extractSeatNumber("Seat 5 is occupied"))
    }

    @Test
    fun extractSeatNumber_hash12() {
        assertEquals(12, extractSeatNumber("seat #12 is occupied"))
    }

    @Test
    fun extractSeatNumber_seatNumber7() {
        assertEquals(7, extractSeatNumber("seat number 7 is occupied"))
    }

    @Test
    fun extractSeatNumber_ordinalFifthSeat() {
        assertEquals(5, extractSeatNumber("5th seat is occupied"))
    }

    @Test
    fun chatBanned_clearTwoHourMessage() {
        // Typing abuse ban (2026-12-21): not the room-ban text.
        assertEquals(
            "Your chat is banned for 2 hours.",
            mapServerError("chat_banned"),
        )
    }

    @Test
    fun extractSeatNumber_noSeatNumber_returnsNull() {
        assertEquals(null, extractSeatNumber("Room 123, seat occupied"))
        assertEquals(null, extractSeatNumber("Seat is already occupied"))
        assertEquals(null, extractSeatNumber(""))
    }
}
