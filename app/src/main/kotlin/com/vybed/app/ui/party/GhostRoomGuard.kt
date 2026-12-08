package com.vybed.app.ui.party

/**
 * Ghost-room guard — CONSOLIDATED CHECK item 1
 * (Mr. Wrong, 2026-12-08 ~14:53 IST).
 *
 * The Tinni Seat bug: the server had NO room, but the app put a stale
 * cached room back into the list — the user entered a ghost room and
 * every seat / action failed with "Room not found".
 *
 * Pure list rules (no Android class, JVM-testable) for the two places
 * a ghost room can come back in the native app. They are NOT wired
 * into any ViewModel here — the wiring is a coordinator step (see the
 * snippets in the task report); these functions are the rules the
 * wiring calls.
 *
 * 1. LOCAL DELETE (the gap found in this check): deleting a room
 *    today only closes the room screen — the room stays in
 *    `PartyViewModel.createdRooms`, so the next pull-to-refresh
 *    rebuilds the list from `createdRooms + placeholderRooms()` and
 *    the deleted room REAPPEARS (Party list + Mine tab). The fix is
 *    [dropRoomById]: remove the room from the list at delete time,
 *    so a refresh can never resurrect it.
 * 2. BACKEND RECONCILE (when the backend connects): the server list
 *    is the truth. An owned room that is NOT in the server list is a
 *    ghost — [reconcileOwnedRooms] drops it instead of re-inserting
 *    it. Precondition: only call this with the authoritative server
 *    list AFTER locally created rooms have been synced to the server
 *    — a room created this session but not yet on the server would
 *    also be dropped as a ghost.
 */
fun dropRoomById(rooms: List<RoomItem>, roomId: String): List<RoomItem> =
    rooms.filterNot { it.id == roomId }

/**
 * Keeps only the owned rooms the server still knows about.
 * [serverRoomIds] is the set of room ids from the authoritative
 * server list; any owned room missing from it is a ghost and is
 * dropped. Order is kept; a room listed twice on the server side
 * still appears once (owned rooms are unique by id).
 */
fun reconcileOwnedRooms(
    serverRoomIds: Set<String>,
    ownedRooms: List<RoomItem>,
): List<RoomItem> = ownedRooms.filter { it.id in serverRoomIds }

/** True when [roomId] is NOT in the server list — i.e. a ghost room. */
fun isGhostRoom(roomId: String, serverRoomIds: Set<String>): Boolean =
    roomId !in serverRoomIds
