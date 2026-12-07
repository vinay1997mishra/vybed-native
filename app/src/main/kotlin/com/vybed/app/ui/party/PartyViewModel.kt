package com.vybed.app.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Party page ViewModel — LOCAL ONLY. ABHI SIRF APP BANEGA: na backend,
 * na server, na koi API call. Rooms come from [placeholderRooms] (local
 * placeholder data) with a short simulated load so the loading /
 * pull-to-refresh states behave like the real thing. When Mr. Wrong
 * says the backend comes, this is the one file that gets rewired to
 * load from the server instead.
 *
 * - Filtering mirrors the Dart `_replaceRoomsFromRemote`: rows with an
 *   empty id are dropped, and offline rooms (`online <= 0`) are dropped
 *   unless the room belongs to the current user.
 * - Rooms created locally via [createRoomLocal] are kept in memory and
 *   prepended on every load, so a pull-to-refresh never wipes a room
 *   the user just created.
 *
 * CONTRACT (local AppState — parallel worker builds
 * `com.vybed.app.data.state.AppState`):
 * - `userId: StateFlow<String?>` (nullable), `displayName: StateFlow<String?>`.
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
)

/** Simulated local load time, so loading / refresh states are visible. */
private const val SIMULATED_LOAD_MS: Long = 600L

class PartyViewModel(
    private val appState: AppState,
) : ViewModel() {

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

    /** Derives the Mine lists from [createdRooms] + [placeholderRooms]. */
    private fun mineLists(): Triple<List<RoomItem>, List<RoomItem>, List<RoomItem>> {
        val all = placeholderRooms()
        val recents = recentRoomIds.value.mapNotNull { id ->
            all.firstOrNull { it.id == id }
        }
        val followed = followedRoomIds.value.mapNotNull { id ->
            all.firstOrNull { it.id == id }
        }
        return Triple(createdRooms.toList(), recents, followed)
    }

    /** Follow / unfollow a Party room, locally (Mine tab toggle). */
    fun toggleFollow(roomId: String) {
        val current = followedRoomIds.value.toMutableSet()
        if (!current.add(roomId)) current.remove(roomId)
        followedRoomIds.value = current
        val (_, _, followed) = mineLists()
        _uiState.update { it.copy(followedRooms = followed) }
    }

    /** Clears the local Recents list (Mine tab). */
    fun clearRecents() {
        recentRoomIds.value = emptyList()
        _uiState.update { it.copy(recentRooms = emptyList()) }
    }

    init {
        refresh()
    }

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
            // LOCAL ONLY: short simulated load, then placeholder data.
            delay(SIMULATED_LOAD_MS)
            val myId = appState.userId.value
            val rooms = (createdRooms + placeholderRooms())
                .filter { it.id.isNotBlank() }
                .filter { it.online > 0 || it.ownerUserId == myId }
            val (myRooms, recents, followed) = mineLists()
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
        val myId = appState.userId.value.orEmpty()
        val room = RoomItem(
            id = "local-${System.currentTimeMillis()}",
            displayId = null,
            name = name.trim(),
            ownerName = appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You",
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

    companion object {
        fun factory(appState: AppState): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PartyViewModel::class.java)) {
                        return PartyViewModel(appState) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}
