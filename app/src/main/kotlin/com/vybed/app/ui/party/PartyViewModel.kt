package com.vybed.app.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.BannerRow
import com.vybed.app.data.api.FamilyListRow
import com.vybed.app.data.api.RoomListResponse
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.api.SocialUserRow
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.normalizeOwnerId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Party page ViewModel — wired to [BackendApi] when one is attached,
 * local-only otherwise.
 *
 * - Disconnected (`backendApi == null`, the default): rooms come from
 *   [placeholderRooms] with a short simulated load, exactly as before —
 *   the local-only behaviour is preserved EXACTLY.
 * - Connected (connect-time only; no live client is constructed here):
 *   [refresh] loads `listRooms` + `followedRooms` + `activeBanners` +
 *   `familyList`, [search] calls `search`, [createRoom] calls
 *   `createRoom` (+ `uploadImage` + `setRoomAvatar` when an avatar is
 *   supplied). A null / error response keeps the last-known state —
 *   never a crash, never raw JSON. [BackendApi] itself never throws
 *   (nullable response), and every call is additionally guarded by
 *   `runCatching`, so a misbehaving client cannot break the page.
 *
 * - Filtering mirrors the Dart `_replaceRoomsFromRemote`: rows with an
 *   empty id are dropped, and offline rooms (`online <= 0`) are dropped
 *   unless the room belongs to the current user (see [visibleRooms]).
 * - Rooms created locally via [createRoomLocal] are kept in memory and
 *   prepended on every load, so a pull-to-refresh never wipes a room
 *   the user just created.
 *
 * CONTRACT (local AppState — parallel worker builds
 * `com.vybed.app.data.state.AppState`):
 * - `userId: StateFlow<String?>` (nullable), `displayName: StateFlow<String?>`.
 * The primary constructor takes those flows directly so unit tests can
 * build the ViewModel without an Android Context; the secondary
 * constructor reads them from [AppState] for production use.
 */
data class PartyUiState(
    val rooms: List<RoomItem> = emptyList(),
    /** Rooms owned by the local user (created via createRoomLocal). */
    val myRooms: List<RoomItem> = emptyList(),
    /** Recently viewed rooms — Party rooms (placeholderRooms), local only. */
    val recentRooms: List<RoomItem> = emptyList(),
    /** Followed rooms — Party rooms (placeholderRooms), local only. */
    val followedRooms: List<RoomItem> = emptyList(),
    /** First load, no rooms on screen yet. */
    val isLoading: Boolean = false,
    /** Pull-to-refresh in progress (rooms stay visible). */
    val isRefreshing: Boolean = false,
    /** Last load error; null when the last load succeeded. */
    val error: String? = null,
    /** Server banners (`activeBanners`) — empty while disconnected. */
    val serverBanners: List<BannerRow> = emptyList(),
    /** Top families by EXP (`familyList`) — empty while disconnected. */
    val topFamilies: List<FamilyListRow> = emptyList(),
    /** Search results (server or local); null = no active search. */
    val searchResults: List<RoomItem>? = null,
    /** Global search rooms (server `search`); empty while disconnected. */
    val globalSearchRooms: List<RoomSummary> = emptyList(),
    /** Global search users (server `search`); empty while disconnected. */
    val globalSearchUsers: List<SocialUserRow> = emptyList(),
    /** A global search is in flight. */
    val globalSearching: Boolean = false,
    /** A global search has run at least once. */
    val globalSearched: Boolean = false,
    /** Last submitted search query ("" = none). */
    val searchQuery: String = "",
)

class PartyViewModel(
    private val userIdFlow: StateFlow<String?>,
    private val displayNameFlow: StateFlow<String?>,
    /** Null = disconnected: existing local-only behavior, unchanged. */
    private val backendApi: BackendApi? = null,
) : ViewModel() {

    /** Production constructor: reads identity from [AppState]. */
    constructor(appState: AppState, backendApi: BackendApi? = null) : this(
        appState.userId,
        appState.displayName,
        backendApi,
    )

    /** True once a [BackendApi] client is attached (connect-time only). */
    val isConnected: Boolean get() = backendApi != null

    private val _uiState = MutableStateFlow(PartyUiState(isLoading = true))
    val uiState: StateFlow<PartyUiState> = _uiState.asStateFlow()

    /** Rooms the user created locally in this session (kept across refreshes). */
    private val createdRooms = mutableListOf<RoomItem>()

    /**
     * Mine tab lists come from the SAME Party rooms ([placeholderRooms]),
     * never invented rooms (Mr. Wrong, 2026-12-07): Recents = recently
     * viewed Party rooms, My followings = followed Party rooms. Local
     * only — ids kept in memory, gone when the app restarts.
     */
    private val recentRoomIds = MutableStateFlow(
        listOf("10000002", "10000003", "10000005"),
    )
    private val followedRoomIds = MutableStateFlow(
        setOf("10000001", "10000004", "10000007"),
    )

    /**
     * Derives the Mine lists from [createdRooms] + [all] (the currently
     * loaded rooms — placeholders while disconnected, server rows once
     * connected). My room = locally created rooms + rooms owned by me;
     * Recents / followings resolve the kept id sets against the loaded
     * list, so they never invent rooms (Mr. Wrong, 2026-12-07). Ids are
     * kept in memory, gone when the app restarts.
     */
    private fun mineLists(
        all: List<RoomItem>,
        myId: String?,
    ): Triple<List<RoomItem>, List<RoomItem>, List<RoomItem>> {
        val createdIds = createdRooms.map { it.id }.toSet()
        val myRooms = (createdRooms + all.filter { it.ownerUserId == myId && it.id !in createdIds })
            .distinctBy { it.id }
        val recents = recentRoomIds.value.mapNotNull { id ->
            all.firstOrNull { it.id == id }
        }
        val followed = followedRoomIds.value.mapNotNull { id ->
            all.firstOrNull { it.id == id }
        }
        return Triple(myRooms, recents, followed)
    }

    /**
     * Follow / unfollow a Party room, locally (Mine tab toggle). The
     * server follow call (`setRoomFollow`) is NOT wired in this batch,
     * so the toggle still only flips the local set; a later refresh
     * reloads the server followed list when connected.
     */
    fun toggleFollow(roomId: String) {
        val current = followedRoomIds.value.toMutableSet()
        if (!current.add(roomId)) current.remove(roomId)
        followedRoomIds.value = current
        val (_, _, followed) = mineLists(_uiState.value.rooms, userIdFlow.value)
        _uiState.update { it.copy(followedRooms = followed) }
    }

    /**
     * Records a room visit in Recents (Dart `_openRoom`): the room moves
     * to the front, cap 4, online-only. No-op for unknown / offline rooms.
     */
    fun recordRecent(roomId: String) {
        val room = _uiState.value.rooms.firstOrNull { it.id == roomId } ?: return
        if (room.online <= 0) return
        val updated = (listOf(roomId) + recentRoomIds.value.filter { it != roomId }).take(4)
        if (updated == recentRoomIds.value) return
        recentRoomIds.value = updated
        val (_, recents, _) = mineLists(_uiState.value.rooms, userIdFlow.value)
        _uiState.update { it.copy(recentRooms = recents) }
    }

    /** Clears the local Recents list (Mine tab). */
    fun clearRecents() {
        recentRoomIds.value = emptyList()
        _uiState.update { it.copy(recentRooms = emptyList()) }
    }

    init {
        refresh()
    }

    /**
     * Reloads the Party lists. Disconnected: simulated load + placeholder
     * rooms, exactly as before. Connected: `listRooms` + `followedRooms`
     * + `activeBanners` + `familyList` (Dart `_refreshPartyTab`); a null
     * / error response for any one of them keeps that list's last-known
     * state instead of clearing it.
     */
    fun refresh() {
        viewModelScope.launch {
            val hadRooms = _uiState.value.rooms.isNotEmpty()
            _uiState.update {
                it.copy(
                    isLoading = !hadRooms,
                    isRefreshing = hadRooms,
                    error = null,
                )
            }
            val api = backendApi
            if (api == null) {
                // LOCAL ONLY: placeholder data turant, koi nakli der nahi.
                val myId = userIdFlow.value
                val rooms = visibleRooms(createdRooms + placeholderRooms(), myId)
                val (myRooms, recents, followed) = mineLists(rooms, myId)
                _uiState.update {
                    it.copy(
                        rooms = rooms,
                        myRooms = myRooms,
                        recentRooms = recents,
                        followedRooms = followed,
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                }
                return@launch
            }
            // CONNECTED: the server is the source of truth.
            // Speed (2026-12-15): chaaro call parallel — pehle ek ke
            // baad ek chalte the, room list sabse slow call tak ruki
            // rehti thi. Room list aate hi pehle dikha do, baaki
            // peeche bhar jayenge.
            val myId = userIdFlow.value
            var rooms: List<RoomItem>? = null
            var serverFollowedRooms: List<RoomItem>? = null
            var serverBanners: List<BannerRow>? = null
            var topFamilies: List<FamilyListRow>? = null
            coroutineScope {
                val roomsD = async {
                    runCatching { api.listRooms() }.getOrNull()
                        ?.usableRooms()?.map { it.toRoomItem() }
                }
                val followedD = async {
                    if (!myId.isNullOrBlank()) {
                        runCatching { api.followedRooms(myId) }.getOrNull()
                            ?.usableRooms()?.map { it.toRoomItem() }
                    } else {
                        null
                    }
                }
                val bannersD = async {
                    runCatching { api.activeBanners() }.getOrNull()
                        ?.let { if (it.ok || it.banners.isNotEmpty()) it.banners else null }
                }
                val familiesD = async {
                    runCatching { api.familyList() }.getOrNull()
                        ?.let { if (it.ok || it.families.isNotEmpty()) it.families else null }
                        ?.sortedByDescending { it.experience }
                }
                // Rooms pehle screen par (baaki call peeche chal rahe hain).
                val earlyRooms = roomsD.await()
                    ?.let { visibleRooms(mergeRooms(createdRooms, it), myId) }
                if (earlyRooms != null) {
                    val (earlyMine, earlyRecents, _) = mineLists(earlyRooms, myId)
                    _uiState.update {
                        it.copy(
                            rooms = earlyRooms,
                            myRooms = earlyMine,
                            recentRooms = earlyRecents,
                            isLoading = false,
                        )
                    }
                }
                rooms = earlyRooms
                serverFollowedRooms = followedD.await()
                serverBanners = bannersD.await()
                topFamilies = familiesD.await()
            }
            val base = rooms ?: _uiState.value.rooms
            val (myRooms, recents, _) = mineLists(base, myId)
            _uiState.update {
                it.copy(
                    rooms = rooms ?: it.rooms,
                    myRooms = myRooms,
                    recentRooms = recents,
                    followedRooms = serverFollowedRooms ?: it.followedRooms,
                    serverBanners = serverBanners ?: it.serverBanners,
                    topFamilies = topFamilies ?: it.topFamilies,
                    isLoading = false,
                    isRefreshing = false,
                    error = null,
                )
            }
        }
    }

    /**
     * Search (Dart Discover inline search / global search, rooms side).
     * A blank query clears the search. Disconnected: filters the loaded
     * rooms locally (name / owner / room-number, online DESC). Connected:
     * `GET /api/search`; a null / error response keeps the last-known
     * search results. User rows from the global search are not shown
     * here — the global-search screen rides a later batch.
     */
    fun search(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            _uiState.update { it.copy(searchQuery = "", searchResults = null) }
            return
        }
        val api = backendApi
        if (api == null) {
            val results = _uiState.value.rooms
                .filter { matchesSearch(it, q) }
                .sortedByDescending { roomOrderScore(it) }
            _uiState.update { it.copy(searchQuery = q, searchResults = results) }
            return
        }
        viewModelScope.launch {
            val rooms = runCatching { api.search(q) }.getOrNull()
                ?.let { if (it.ok || it.rooms.isNotEmpty()) it.rooms else null }
                ?.map { it.toRoomItem() }
                ?.sortedByDescending { roomOrderScore(it) }
            _uiState.update {
                it.copy(searchQuery = q, searchResults = rooms ?: it.searchResults)
            }
        }
    }

    /**
     * Global search (Batch 2, rooms + users — Flutter
     * `global_search_screen.dart`): server `search` when connected
     * (rooms AND users kept, unlike [search] which keeps rooms only);
     * disconnected: local room filter, no users. Drives
     * [GlobalSearchScreen] via [PartyUiState] globals.
     */
    fun searchGlobal(query: String) {
        val q = query.trim()
        if (q.isEmpty()) {
            _uiState.update {
                it.copy(globalSearchRooms = emptyList(), globalSearchUsers = emptyList(), globalSearching = false)
            }
            return
        }
        val api = backendApi
        if (api == null) {
            val rooms = _uiState.value.rooms
                .filter { matchesSearch(it, q) }
                .sortedByDescending { roomOrderScore(it) }
                .map { room -> room.toRoomSummary() }
            _uiState.update {
                it.copy(
                    globalSearchRooms = rooms,
                    globalSearchUsers = emptyList(),
                    globalSearching = false,
                    globalSearched = true,
                )
            }
            return
        }
        _uiState.update { it.copy(globalSearching = true) }
        viewModelScope.launch {
            val response = runCatching { api.search(q) }.getOrNull()
            _uiState.update {
                it.copy(
                    globalSearchRooms = response?.rooms.orEmpty(),
                    globalSearchUsers = response?.users.orEmpty(),
                    globalSearching = false,
                    globalSearched = true,
                )
            }
        }
    }

    /**
     * Creates a room LOCALLY (no server): prepends a new [RoomItem]
     * owned by the current local user. The owner is in the room, so it
     * starts with `online = 1` and always passes the visibility filter.
     */
    fun createRoomLocal(
        name: String,
        seatCount: Int,
        partyMode: String,
        roomMode: String,
        vipOnly: Int,
    ) {
        val myId = userIdFlow.value.orEmpty()
        val room = RoomItem(
            id = myId,
            displayId = myId,
            name = name.trim(),
            ownerName = displayNameFlow.value?.takeIf { it.isNotBlank() } ?: "You",
            ownerUserId = myId,
            online = 1,
            seatCount = seatCount,
            avatarKey = null,
            partyMode = partyMode,
            roomMode = roomMode,
            vipOnlyLevel = vipOnly,
        )
        createdRooms.add(0, room)
        _uiState.update {
            it.copy(
                rooms = listOf(room) + it.rooms,
                myRooms = createdRooms.toList(),
            )
        }
    }

    /**
     * Creates a room. Disconnected → [createRoomLocal], exactly as before.
     * Connected → `POST /api/rooms` ([BackendApi.createRoom]); the server
     * id (== owner id) is used, the room is prepended, and an avatar —
     * when bytes are supplied — is uploaded (`rooms/{id}/avatar-<ms>.<ext>`,
     * Dart parity) via [BackendApi.uploadImage] + [BackendApi.setRoomAvatar].
     * An avatar failure never fails the room itself. A null / error
     * response keeps the last-known list and returns false. Returns true
     * when the room was created.
     *
     * NOTE: the create sheet has no photo picker yet (audit §1 MISSING),
     * so `avatarBytes` is null from the UI today; the upload path is
     * wired and covered by the PartyWiringTest tests for when the picker
     * lands.
     */
    suspend fun createRoom(
        name: String,
        seatCount: Int,
        partyMode: String,
        roomMode: String,
        vipOnly: Int,
        avatarBytes: ByteArray? = null,
        avatarContentType: String = "image/jpeg",
    ): Boolean {
        val api = backendApi
        if (api == null) {
            createRoomLocal(name, seatCount, partyMode, roomMode, vipOnly)
            return true
        }
        val myId = userIdFlow.value.orEmpty()
        val ownerName = displayNameFlow.value?.takeIf { it.isNotBlank() } ?: "You"
        val res = runCatching {
            api.createRoom(myId, ownerName, name.trim(), seatCount, partyMode, roomMode, vipOnly)
        }.getOrNull()
        val roomId = res?.takeIf { it.ok }?.roomId?.takeIf { it.isNotBlank() } ?: return false
        if (avatarBytes != null) {
            // Photo upload peeche chalega — room bante hi sheet band
            // hogi, badi photo ki wajah se create slow/atka nahi rahega.
            viewModelScope.launch {
                val ext = when (avatarContentType.lowercase()) {
                    "image/png" -> "png"
                    "image/webp" -> "webp"
                    else -> "jpg"
                }
                val key = "rooms/$roomId/avatar-${System.currentTimeMillis()}.$ext"
                val avatarKey = runCatching {
                    api.uploadImage(key, avatarBytes, avatarContentType)
                }.getOrNull()
                if (avatarKey != null) {
                    runCatching { api.setRoomAvatar(roomId, myId, avatarKey) }
                }
            }
        }
        val room = RoomItem(
            id = roomId,
            displayId = roomId,
            name = name.trim(),
            ownerName = ownerName,
            ownerUserId = myId,
            online = 1,
            seatCount = seatCount,
            avatarKey = null,
            partyMode = partyMode,
            roomMode = roomMode,
            vipOnlyLevel = vipOnly,
        )
        createdRooms.add(0, room)
        val rooms = listOf(room) + _uiState.value.rooms.filter { it.id != roomId }
        val (myRooms, _, _) = mineLists(rooms, myId)
        _uiState.update { it.copy(rooms = rooms, myRooms = myRooms) }
        return true
    }

    /**
     * Syncs "My room" after an Owner Panel ID change (Mr. Wrong,
     * 2026-12-08 — FINAL): room ID = owner ID, so every locally
     * created room owned by [oldUserId] is re-id'd to [newUserId]
     * (id + owner together — see [syncRoomOwnerId]). Placeholder
     * rooms are never touched (they belong to other owners), and a
     * later [refresh] rebuilds from the same synced [createdRooms],
     * so the new id survives pull-to-refresh. Called by HomeShell via
     * RoomScreen's onOwnerIdChanged — the Party list itself never
     * invents the change. No-op when the id is invalid, unchanged,
     * or nothing is owned by [oldUserId].
     */
    fun syncOwnerId(oldUserId: String, newUserId: String) {
        val normalized = normalizeOwnerId(newUserId) ?: return
        if (normalized == oldUserId) return
        val updated = syncRoomOwnerId(createdRooms, oldUserId, normalized)
        if (updated == createdRooms) return
        createdRooms.clear()
        createdRooms.addAll(updated)
        // Re-id in the CURRENT list (placeholders while disconnected,
        // server rows once connected) — rebuilding from placeholders
        // would drop server rooms. Placeholder rooms are never touched
        // (they belong to other owners).
        val rooms = syncRoomOwnerId(_uiState.value.rooms, oldUserId, normalized)
        val (myRooms, _, _) = mineLists(rooms, userIdFlow.value)
        _uiState.update { it.copy(rooms = rooms, myRooms = myRooms) }
    }

    /**
     * Removes a deleted room so a later refresh can never resurrect
     * it (ghost-room guard, Mr. Wrong, 2026-12-08 — FINAL): deleting
     * only added a chat line and left [createdRooms] untouched, so
     * the next [refresh] rebuilt the list from it and the deleted
     * room reappeared in Party + Mine, re-enterable. Called by
     * HomeShell via RoomScreen's onRoomDeleted — only the owner can
     * delete (RoomOwnerPanel gates it). No-op for an unknown id.
     */
    fun removeRoom(roomId: String) {
        val updated = dropRoomById(createdRooms, roomId)
        if (updated == createdRooms) return
        createdRooms.clear()
        createdRooms.addAll(updated)
        // Drop from the CURRENT list, not from a rebuilt placeholder
        // list — rebuilding would resurrect nothing here, but it would
        // drop server rooms once connected.
        val rooms = dropRoomById(_uiState.value.rooms, roomId)
        val (myRooms, _, _) = mineLists(rooms, userIdFlow.value)
        _uiState.update { it.copy(rooms = rooms, myRooms = myRooms) }
    }

    companion object {
        fun factory(appState: AppState, backendApi: BackendApi? = null): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PartyViewModel::class.java)) {
                        return PartyViewModel(appState, backendApi) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}

/**
 * Maps a server room row onto the local list model (same fields, same
 * id rule: the internal id is what the UI shows).
 */
fun RoomSummary.toRoomItem(): RoomItem = RoomItem(
    id = id,
    displayId = displayId,
    name = name,
    ownerName = ownerName,
    ownerUserId = ownerUserId,
    online = online,
    seatCount = seatCount,
    avatarKey = avatarKey,
    partyMode = partyMode,
    roomMode = roomMode,
    vipOnlyLevel = vipOnlyLevel,
    pinPosition = pinPosition,
    giftTotal = giftTotal,
)

/** Reverse of [RoomSummary.toRoomItem] (global search, local filter). */
fun RoomItem.toRoomSummary(): RoomSummary = RoomSummary(
    id = id,
    displayId = displayId,
    name = name,
    ownerName = ownerName,
    ownerUserId = ownerUserId,
    online = online,
    seatCount = seatCount,
    avatarKey = avatarKey,
    partyMode = partyMode,
    roomMode = roomMode,
    vipOnlyLevel = vipOnlyLevel,
    pinPosition = pinPosition,
    giftTotal = giftTotal,
)

/**
 * Order score for unpinned rooms (Mr. Wrong, 2026-12-12): zyada
 * gifting + zyada log = top. score = online + 10*log10(1+giftTotal),
 * giftTotal = credited gift total (Lucky already at 20%
 * server-side). The log keeps coin totals from drowning the people
 * count while real gifting lifts a room above a busier non-gifting
 * one (online 10 + gift 1,000,000 = 70 beats online 50 + gift 0).
 * SAME formula as the GCloud rooms.js helper — keep both in sync.
 */
fun roomOrderScore(room: RoomItem): Double =
    room.online.coerceAtLeast(0) +
        10.0 * kotlin.math.log10(1.0 + room.giftTotal.coerceAtLeast(0).toDouble())

/**
 * Room Pin ordering (Mr. Wrong, 2026-12-12): a pinned room sits
 * exactly on its fixed number (1-based, [RoomItem.pinPosition]
 * 1..100) however many/few users it has; unpinned rooms fill the
 * remaining slots by [roomOrderScore] desc (tie: online desc, then
 * giftTotal desc, then input order). ALL empty rooms (online <= 0,
 * pinned or not) disappear. Ordinary users present with no
 * owner/admin still SHOW (correction 2026-12-12 23:05 — no
 * owner/admin condition). Hidden rooms consume no slot; when
 * people come back the room returns, a pinned one to its number.
 * Sole exception (existing behaviour, no regression): the current
 * user's OWN room stays visible even when empty, so Mine never
 * loses it. A pin number past the end of the visible list clamps
 * to the last free slots; duplicate pin numbers (the data home
 * prevents them) demote extras to unpinned, never drop a room.
 */
fun applyRoomPinOrder(rooms: List<RoomItem>, myId: String? = null): List<RoomItem> {
    val visible = rooms.filter { it.id.isNotBlank() }
        .filter { it.online > 0 || it.ownerUserId == myId }
    fun pinOf(room: RoomItem): Int? =
        room.pinPosition.takeIf { it in 1..100 }
    val pinnedBySlot = mutableMapOf<Int, RoomItem>()
    val overflowPins = mutableListOf<RoomItem>()
    val unpinned = mutableListOf<RoomItem>()
    for (room in visible) {
        val pin = pinOf(room)
        when {
            pin == null -> unpinned.add(room)
            pin <= visible.size && pin !in pinnedBySlot ->
                pinnedBySlot[pin] = room
            pin > visible.size &&
                overflowPins.none { pinOf(it) == pin } ->
                overflowPins.add(room)
            else -> unpinned.add(room)
        }
    }
    val sortedUnpinned = unpinned.sortedWith(
        compareByDescending<RoomItem> { roomOrderScore(it) }
            .thenByDescending { it.online }
            .thenByDescending { it.giftTotal },
    )
    val result = MutableList<RoomItem?>(visible.size) { null }
    for ((pin, room) in pinnedBySlot) result[pin - 1] = room
    var tail = result.lastIndex
    for (room in overflowPins.sortedBy { pinOf(it) }) {
        while (tail >= 0 && result[tail] != null) tail--
        if (tail < 0) break
        result[tail] = room
        tail--
    }
    var next = 0
    for (i in result.indices) {
        if (result[i] == null) result[i] = sortedUnpinned[next++]
    }
    return result.filterNotNull()
}

/**
 * Dart `_replaceRoomsFromRemote` filter + Room Pin ordering: rows
 * with an empty id are dropped, empty rooms (online <= 0) are
 * dropped unless the room belongs to the current user, then
 * [applyRoomPinOrder] fixes pinned rooms on their number and
 * orders the rest by gifting + people.
 */
fun visibleRooms(rooms: List<RoomItem>, myId: String?): List<RoomItem> =
    applyRoomPinOrder(rooms, myId)

/**
 * Merges locally created rooms with server rows: a created room the
 * server already lists is kept once (server row wins); created rooms
 * the server does not list yet stay on top.
 */
fun mergeRooms(created: List<RoomItem>, remote: List<RoomItem>): List<RoomItem> {
    val remoteIds = remote.map { it.id }.toSet()
    return created.filter { it.id !in remoteIds } + remote
}

/** Discover local search: name / owner / room-number contains (case-insensitive). */
fun matchesSearch(room: RoomItem, query: String): Boolean {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return true
    return room.name.lowercase().contains(q) ||
        room.ownerName.lowercase().contains(q) ||
        room.id.lowercase().contains(q)
}

/**
 * A list response counts when the server says `ok` OR it carries rows
 * (rows are self-evident success even if the flag is absent). An error
 * payload (`ok=false`, no rows) returns null so the caller keeps the
 * last-known state.
 */
private fun RoomListResponse.usableRooms(): List<RoomSummary>? =
    if (ok || rooms.isNotEmpty()) rooms else null
