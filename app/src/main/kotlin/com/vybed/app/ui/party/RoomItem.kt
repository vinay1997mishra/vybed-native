package com.vybed.app.ui.party

/**
 * Local room model for the Party / Discover lists.
 *
 * LOCAL PLACEHOLDER DATA — backend later, jab Mr. Wrong kahe. ABHI SIRF
 * APP BANEGA: na backend, na server, na koi API call. These rooms are
 * hard-coded placeholders so the Party page looks and behaves like the
 * real thing; when the backend comes, [placeholderRooms] is replaced by
 * the real room list and this model maps onto the server payload.
 *
 * Field parity with the Dart room-list model (so the later rewire is a
 * straight swap): `id`, `displayId`, `name`, `ownerName`, `ownerUserId`,
 * `online`, `seatCount`, `avatarKey`, `partyMode`, `roomMode`,
 * `vipOnlyLevel` (0 = everyone).
 */
data class RoomItem(
    val id: String,
    val displayId: String?,
    val name: String,
    val ownerName: String,
    val ownerUserId: String,
    val online: Int,
    val seatCount: Int,
    val avatarKey: String?,
    val partyMode: String,
    val roomMode: String,
    val vipOnlyLevel: Int,
    /**
     * Room Pin (Mr. Wrong, 2026-12-12): Owner Panel fixed list
     * number (1..100); 0 = not pinned. Set only from the Owner
     * Panel — there is no pin UI in the app.
     */
    val pinPosition: Int = 0,
    /** Credited gift total for list order (Lucky already at 20%). */
    val giftTotal: Long = 0,
) {
    /**
     * Room number shown in the UI: ALWAYS the internal id
     * (Mr. Wrong, 2026-12-08 ~13:40 IST: "Andar ki id jaisi hi
     * dikhni chahiye"). The display id / public id / padded form is
     * NEVER shown — a second spelling of the same id is what made
     * one user look like two users. [displayId] stays on the model
     * for server parity; it is never used for display.
     */
    val roomNumber: String get() = id
}

/**
 * Single source of truth for the room-id = owner-id rule
 * (Mr. Wrong, 2026-12-08 — FINAL): changing the owner id re-ids
 * the room to the SAME number — [id], [displayId] and [ownerUserId]
 * all move together, so the old number can never show anywhere.
 * [displayId] is kept in sync but is NEVER used for display
 * ([roomNumber] is always the internal id).
 */
fun RoomItem.withOwnerId(newUserId: String): RoomItem =
    copy(id = newUserId, displayId = newUserId, ownerUserId = newUserId)

/**
 * Pure list remap for the Party "My room" sync: only rooms owned by
 * [oldUserId] move to [newUserId] (id + owner together). Rooms owned
 * by anyone else are returned untouched — placeholder rooms are
 * never re-id'd. Pure + unit-testable.
 */
fun syncRoomOwnerId(
    rooms: List<RoomItem>,
    oldUserId: String,
    newUserId: String,
): List<RoomItem> =
    rooms.map { if (it.ownerUserId == oldUserId) it.withOwnerId(newUserId) else it }

/**
 * Placeholder room list — LOCAL ONLY, no network. 10 rooms with
 * different names, owners, online counts, seat counts and party modes;
 * 2 of them are VIP-only. Kept in a function (not a const list) so a
 * later backend swap only replaces this one call site.
 */
fun placeholderRooms(): List<RoomItem> = listOf(
    RoomItem(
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
    ),
    RoomItem(
        id = "10000002",
        displayId = "10000002",
        name = "Midnight Chai Talks",
        ownerName = "Meera",
        ownerUserId = "user_meera",
        online = 96,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Chit-Chat Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000003",
        displayId = "10000003",
        name = "Singing Stars",
        ownerName = "Rohan",
        ownerUserId = "user_rohan",
        online = 74,
        seatCount = 16,
        avatarKey = null,
        partyMode = "Singing Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000004",
        displayId = "10000004",
        name = "Royal Darbar",
        ownerName = "King Khan",
        ownerUserId = "user_kingkhan",
        online = 210,
        seatCount = 24,
        avatarKey = null,
        partyMode = "Royal Party",
        roomMode = "voice",
        vipOnlyLevel = 1,
    ),
    RoomItem(
        id = "10000005",
        displayId = "10000005",
        name = "Comedy Nights",
        ownerName = "Simran",
        ownerUserId = "user_simran",
        online = 58,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Comedy Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000006",
        displayId = "10000006",
        name = "Shayari Mehfil",
        ownerName = "Imran",
        ownerUserId = "user_imran",
        online = 43,
        seatCount = 8,
        avatarKey = null,
        partyMode = "Shayari Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000007",
        displayId = "10000007",
        name = "Game Zone Live",
        ownerName = "Vicky",
        ownerUserId = "user_vicky",
        online = 167,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Gaming Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000008",
        displayId = "10000008",
        name = "VIP Lounge Elite",
        ownerName = "Zara",
        ownerUserId = "user_zara",
        online = 89,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Friends-making Party",
        roomMode = "voice",
        vipOnlyLevel = 5,
    ),
    RoomItem(
        id = "10000009",
        displayId = "10000009",
        name = "Morning Melodies",
        ownerName = "Anita",
        ownerUserId = "user_anita",
        online = 31,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Music Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
    RoomItem(
        id = "10000010",
        displayId = "10000010",
        name = "Late Night Baatein",
        ownerName = "Kabir",
        ownerUserId = "user_kabir",
        online = 52,
        seatCount = 12,
        avatarKey = null,
        partyMode = "Chit-Chat Party",
        roomMode = "voice",
        vipOnlyLevel = 0,
    ),
)
