package com.vybed.app.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.party.RoomItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Room screen ViewModel — LOCAL ONLY. LOCAL PLACEHOLDER — backend later.
 *
 * APP-ONLY (Phase 2 part A): no network, no voice, no gifts, no BGM, no
 * games — those ride Phase 3/4. Everything here is local state on this
 * phone: sitting on a seat, muting the local mic, and chat messages that
 * live only in memory (never sent anywhere, never saved — Dart parity:
 * room chat is not saved on the server).
 *
 * Seated users are user ids only ([RoomUiState.seatedUserIds]); the room
 * owner sits on seat 0 and two placeholder guests sit next to them so
 * the seats grid looks alive. Real members / seat requests / invites
 * come with the backend in Phase 3.
 */
data class LocalChatMessage(
    val senderName: String,
    val text: String,
    val isMine: Boolean = false,
    val isSystem: Boolean = false,
)

data class RoomUiState(
    val room: RoomItem,
    val seatedUserIds: Set<String>,
    val muted: Boolean,
    val messages: List<LocalChatMessage>,
)

/** LOCAL PLACEHOLDER guest seats — backend later. Id -> display name. */
private val PLACEHOLDER_GUESTS: Map<String, String> = mapOf(
    "local-guest-1" to "Ara",
    "local-guest-2" to "Rio",
)

/** Display name for a placeholder guest id, or null when it is not one. */
fun placeholderGuestName(userId: String): String? = PLACEHOLDER_GUESTS[userId]

class RoomViewModel(
    private val room: RoomItem,
    private val appState: AppState,
) : ViewModel() {

    /** Local user id (captured at open; "local-user" when never signed in). */
    val myUserId: String = appState.userId.value ?: "local-user"

    /** Local display name for chat messages I send. */
    val myDisplayName: String =
        appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You"

    private val _uiState = MutableStateFlow(
        RoomUiState(
            room = room,
            // LOCAL PLACEHOLDER — backend later: owner on seat 0 + two
            // placeholder guests, so the grid is not empty.
            seatedUserIds = setOf(room.ownerUserId) + PLACEHOLDER_GUESTS.keys,
            muted = false,
            messages = listOf(
                LocalChatMessage(
                    senderName = "",
                    text = "Welcome to ${room.name}!",
                    isSystem = true,
                ),
                LocalChatMessage(
                    senderName = "",
                    // Dart parity: room chat is NOT saved — only DMs are.
                    text = "Room chat is not saved — messages disappear when you leave.",
                    isSystem = true,
                ),
                LocalChatMessage(
                    senderName = room.ownerName,
                    text = "Welcome everyone, make yourselves at home!",
                ),
                LocalChatMessage(
                    senderName = "Ara",
                    text = "Hello! Great to be here.",
                ),
            ),
        ),
    )
    val uiState: StateFlow<RoomUiState> = _uiState.asStateFlow()

    /** Local mic toggle — flips only the local mic icon/state. No voice yet. */
    fun toggleMute() {
        _uiState.update { it.copy(muted = !it.muted) }
    }

    /** Sit down locally: my id joins the seated set. No server call. */
    fun sitDown() {
        _uiState.update { it.copy(seatedUserIds = it.seatedUserIds + myUserId) }
    }

    /** Stand up locally: my id leaves the seated set. No server call. */
    fun standUp() {
        _uiState.update { it.copy(seatedUserIds = it.seatedUserIds - myUserId) }
    }

    /**
     * Adds my message to the LOCAL list only — nothing is sent anywhere
     * (LOCAL PLACEHOLDER — backend later). Blank messages are ignored.
     */
    fun sendMessageLocal(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        _uiState.update {
            it.copy(
                messages = it.messages + LocalChatMessage(
                    senderName = myDisplayName,
                    text = trimmed,
                    isMine = true,
                ),
            )
        }
    }

    companion object {
        fun factory(room: RoomItem, appState: AppState): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(RoomViewModel::class.java)) {
                        return RoomViewModel(room, appState) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
                }
            }
    }
}
