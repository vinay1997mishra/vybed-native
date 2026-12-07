package com.vybed.app.ui.party

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Party page ViewModel — mirrors the Dart `_RoomsHomeState` room loading
 * (`home_shell.dart`) + `AppState.refreshRooms` (`app_state.dart`).
 *
 * - Loads rooms from `listRooms()` (`GET /api/rooms`).
 * - KEEPS THE LAST-KNOWN LIST when the call fails: the contract returns
 *   `null` on failure / malformed payload (Dart `listRooms` parity), and
 *   only a real list (including a true empty list) replaces the visible
 *   rooms. A failure with rooms already on screen only sets [PartyUiState.error];
 *   a failure with no rooms yet shows the error state.
 * - Filtering mirrors Dart `_replaceRoomsFromRemote`: rows with an empty
 *   id are dropped, and offline rooms (`online <= 0`) are dropped unless
 *   the room belongs to the current user.
 *
 * CONTRACT ASSUMPTION (data layer does not exist yet — parallel worker):
 * - `suspend fun listRooms(): RoomListResponse?` — null = failure, keep
 *   last-known; `ok == false` is also a failure. `RoomSummary` lives in
 *   `com.vybed.app.data.api` with the Dart fields: `id`, `displayId: String?`, `name`, `ownerName`,
 *   `ownerUserId`, `online: Int`, `seatCount: Int` (default 12),
 *   `avatarKey: String?`, `partyMode` (default "Friends-making Party"),
 *   `roomMode` (default "voice"), `vipOnlyLevel: Int` (default 0,
 *   JSON `vip_only`).
 * - Room avatar images need `fileUrl(avatarKey)` + `fileHeaders` from the
 *   data layer (Dart `BackendApi`); those are NOT in the Phase 1 contract,
 *   so cards show an initial-letter tile until the data layer adds them
 *   (TODO in PartyScreen).
 */
data class PartyUiState(
    val rooms: List<RoomSummary> = emptyList(),
    /** First load, no rooms on screen yet. */
    val isLoading: Boolean = false,
    /** Pull-to-refresh in progress (rooms stay visible). */
    val isRefreshing: Boolean = false,
    /** Last load error; null when the last load succeeded. */
    val error: String? = null,
)

class PartyViewModel(
    private val api: BackendApi,
    private val appState: AppState,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PartyUiState(isLoading = true))
    val uiState: StateFlow<PartyUiState> = _uiState.asStateFlow()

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
            val rows = runCatching { api.listRooms() }.getOrNull()?.takeIf { it.ok }?.rooms
            if (rows == null) {
                // Failure: keep the last-known list (Dart parity).
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = if (it.rooms.isEmpty()) {
                            "Could not load rooms. Check your connection and try again."
                        } else {
                            "Could not refresh rooms."
                        },
                    )
                }
                return@launch
            }
            val myId = appState.userId.value
            val rooms = rows
                .filter { it.id.isNotBlank() }
                .filter { it.online > 0 || it.ownerUserId == myId }
            _uiState.update {
                it.copy(rooms = rooms, isLoading = false, isRefreshing = false, error = null)
            }
        }
    }

    companion object {
        fun factory(api: BackendApi, appState: AppState): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PartyViewModel::class.java)) {
                        return PartyViewModel(api, appState) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}
