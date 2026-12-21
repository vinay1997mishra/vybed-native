package com.vybed.app.ui.room

/**
 * Server error-string mapper — CONSOLIDATED CHECK item 1
 * (Mr. Wrong, 2026-12-08 ~14:53 IST).
 *
 * The Tinni Seat bug: the server does NOT send short codes, it sends
 * plain sentences ("Seat is locked", "Room not found",
 * "Seat is already occupied") — and the app only checked 2 codes, so
 * everything else fell into one generic "Seat is not available".
 * This mapper turns any server error string into the right user
 * message, so a known error NEVER shows a generic message again.
 *
 * Pure function — no Android class, JVM-testable. It sits ALONGSIDE
 * the existing local seat join ([tryTakeSeat] + [SeatJoinResult] in
 * `UserDedup.kt` / `RoomViewModel.kt:666`, with the RoomScreen
 * messages "That seat is locked." etc.) — it does NOT replace them.
 * The local path answers from local state; this mapper answers when
 * the backend connects and a server error string comes back instead.
 *
 * Rules:
 * - Case-insensitive, substring match — a code buried inside a
 *   server sentence ("error: seat_locked, please retry") still maps.
 * - Occupied: the seat number is pulled out when present
 *   ("Seat 5 ...", "seat #12 ...", "seat 3 is occupied") so the
 *   message names the seat; without a number it is generic-occupied.
 * - Unknown / blank / null -> "Something went wrong. Please try
 *   again." — NEVER the old generic "Seat is not available".
 */
fun mapServerError(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return SERVER_ERROR_GENERIC
    val lower = text.lowercase()

    // Room gone first: "Room not found" also contains "room", and a
    // ghost-room error must never be misread as a seat error.
    if (lower.contains("room not found") ||
        lower.contains("room_not_found") ||
        lower.contains("room no longer exists") ||
        lower.contains("no longer exists") ||
        lower.contains("room does not exist") ||
        lower.contains("room is gone") ||
        lower.contains("room unavailable") ||
        lower.contains("room_unavailable")
    ) {
        return SERVER_ERROR_ROOM_GONE
    }

    // Chat ban (typing abuse, 2026-12-21) before the room-ban
    // branch: clear 2-hour message, first abusive message itself.
    if (lower.contains("chat_banned") || lower.contains("chat banned")) {
        return SERVER_ERROR_CHAT_BANNED
    }

    // Banned before locked/occupied: a banned user gets the ban
    // message even if the sentence also names a seat.
    if (lower.contains("banned") ||
        lower.contains("you are blocked") ||
        lower.contains("blocked") ||
        lower.contains("user_banned")
    ) {
        return SERVER_ERROR_BANNED
    }

    if (lower.contains("seat is locked") ||
        lower.contains("seat_locked") ||
        // Bare "locked" — but NOT "unlocked" (which contains
        // "locked" as a substring) and NOT "blocked" (handled above).
        (lower.contains("locked") && !lower.contains("unlocked"))
    ) {
        return SERVER_ERROR_SEAT_LOCKED
    }

    if (lower.contains("seat is already occupied") ||
        lower.contains("seat_occupied") ||
        lower.contains("already occupied") ||
        lower.contains("occupied") ||
        lower.contains("seat is taken") ||
        lower.contains("already taken")
    ) {
        val seatNumber = extractSeatNumber(text)
        return if (seatNumber != null) {
            "Seat $seatNumber is occupied."
        } else {
            SERVER_ERROR_SEAT_OCCUPIED
        }
    }

    return SERVER_ERROR_GENERIC
}

/** "This seat is locked." */
const val SERVER_ERROR_SEAT_LOCKED: String = "This seat is locked."

/** "This room no longer exists. Please leave and rejoin." */
const val SERVER_ERROR_ROOM_GONE: String =
    "This room no longer exists. Please leave and rejoin."

/** "This seat is occupied." (no seat number in the server string). */
const val SERVER_ERROR_SEAT_OCCUPIED: String = "This seat is occupied."

/** "Your chat is banned for 2 hours." */
const val SERVER_ERROR_CHAT_BANNED: String =
    "Your chat is banned for 2 hours."

/** "You are banned from this room." */
const val SERVER_ERROR_BANNED: String = "You are banned from this room."

/** "Something went wrong. Please try again." (unknown / blank error). */
const val SERVER_ERROR_GENERIC: String = "Something went wrong. Please try again."

/**
 * Pulls the seat number out of a server sentence, or null when the
 * sentence names no seat number. Accepts "Seat 5", "seat #12",
 * "seat 3 is occupied", "seat number 7" and "5th seat is occupied".
 * Only digits attached to the word "seat" count — a room id or any
 * other number in the sentence ("Room 123, seat occupied") must NOT
 * be mistaken for the seat number.
 */
fun extractSeatNumber(raw: String): Int? {
    val text = raw.trim()
    if (text.isEmpty()) return null
    // "Seat 5" / "seat #12" / "seat 3 is occupied".
    Regex("""(?i)seat\s*#?\s*(\d+)""").find(text)?.let {
        return it.groupValues[1].toIntOrNull()
    }
    // "seat number 7".
    Regex("""(?i)seat\s+number\s+(\d+)""").find(text)?.let {
        return it.groupValues[1].toIntOrNull()
    }
    // "5th seat is occupied" / "12th seat is taken".
    Regex("""(?i)(\d+)(?:st|nd|rd|th)\s+seat""").find(text)?.let {
        return it.groupValues[1].toIntOrNull()
    }
    return null
}
