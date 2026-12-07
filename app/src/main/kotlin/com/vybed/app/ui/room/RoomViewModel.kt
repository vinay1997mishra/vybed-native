package com.vybed.app.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.party.RoomItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Room screen ViewModel — LOCAL ONLY. Phase 3 part B: the room screen is
 * complete, all buttons/functions at once, app-only UI + local state.
 *
 * No network here: no sockets, no API calls. Everything
 * is local state on this phone: sitting, muting, chat (never saved — Dart
 * parity: room chat is not saved on the server), gifts (local demo
 * catalogue + combo), BGM player state (no real audio yet), Basic Tools
 * state (block-effects toggles, charm counter, room settings, seat
 * requests/locks/kicks, Lucky Number, Lucky Pouch, rocket + chest),
 * and room messages. Real members / server state come with the backend.
 *
 * Seated users are user ids only ([RoomUiState.seatedUserIds]); the room
 * owner sits on seat 0 and two placeholder guests sit next to them so
 * the seats grid looks alive.
 */
data class LocalChatMessage(
    val senderName: String,
    val text: String,
    val isMine: Boolean = false,
    val isSystem: Boolean = false,
)

/** One block-effects toggle kind (Basic Tools -> Block effects). */
enum class BlockEffectKind { GIFT, FRAME, ENTRY, VEHICLE }

/** BGM repeat mode: off -> all -> one. */
enum class BgmRepeat { OFF, ALL, ONE }

/** Join mode for the room (Room settings, local only). */
enum class JoinMode { DIRECT, APPROVAL, PROHIBIT }

/** Local room theme (Room settings -> theme picker). */
enum class RoomTheme(val id: String, val label: String) {
    OFFICIAL("official", "Official"),
    MIDNIGHT("midnight", "Midnight Purple"),
    GOLDEN("golden", "Golden Night"),
    OCEAN("ocean", "Ocean Blue"),
}

data class RoomUiState(
    val room: RoomItem,
    val seatedUserIds: Set<String>,
    val muted: Boolean,
    val messages: List<LocalChatMessage>,
    // Room settings (editable locally, RoomSettingsSheet).
    val roomName: String,
    val seatCount: Int,
    val roomMode: String,
    val joinMode: JoinMode,
    val themeId: String,
    val vipOnlyLevel: Int,
    val announcement: String,
    val isPrivate: Boolean,
    val publicScreenEnabled: Boolean,
    // Gifts.
    val giftCombo: Int,
    val lastGiftName: String?,
    // BGM + room sound.
    val bgmPlaying: Boolean,
    val bgmMuted: Boolean,
    val bgmVolume: Float,
    val bgmRepeat: BgmRepeat,
    val bgmTrackIndex: Int,
    val bgmBroadcast: Boolean,
    val soundMuted: Boolean,
    // Block effects (4 toggles).
    val blockGiftEffects: Boolean,
    val blockFrameEffects: Boolean,
    val blockEntryEffects: Boolean,
    val blockVehicleEffects: Boolean,
    // Charm counter.
    val counterEnabled: Boolean,
    val counterValue: Int,
    // Seat admin (local only).
    val bannedUserIds: Set<String>,
    val mutedUserIds: Set<String>,
    val adminUserIds: Set<String>,
    val lockedSeats: Set<Int>,
    val seatRequests: List<String>,
    val seatInvites: List<String>,
    // Lucky Number game (local only).
    val luckyPrice: Int,
    val luckyRange: String,
    val luckyJoinedIds: Set<String>,
    val luckyStarted: Boolean,
    val luckyWinnerId: String?,
    // Lucky Pouch / red pocket (local only).
    val pouchActive: Boolean,
    val pouchTotalCoins: Int,
    val pouchSlots: Int,
    val pouchClaimed: Boolean,
    // Rocket launch + reward chest (local only).
    val rocketLevel: Int,
    val rocketLaunched: Boolean,
    val rocketChestClaimed: Boolean,
    // Room messages / DM entry (local only).
    val dmMessages: List<LocalChatMessage>,
    val reported: Boolean,
)

/** LOCAL PLACEHOLDER guest seats — backend later. Id -> display name. */
private val PLACEHOLDER_GUESTS: Map<String, String> = mapOf(
    "local-guest-1" to "Ara",
    "local-guest-2" to "Rio",
)

/** Display name for a placeholder guest id, or null when it is not one. */
fun placeholderGuestName(userId: String): String? = PLACEHOLDER_GUESTS[userId]

/** One gift recipient in the room (seat id + display name). */
data class Recipient(
    val id: String,
    val displayName: String,
)

/**
 * A gift effect to show full-screen ([GiftEffectOverlay]): the gift,
 * how many copies went out, who received them, and a unique id so a
 * new send restarts the overlay animation.
 */
data class GiftEffect(
    val gift: GiftItem,
    val count: Int,
    val recipientNames: List<String>,
    val id: Long,
)

/** Placeholder seat-requesters (local only, SeatManageSheet). */
val PLACEHOLDER_SEAT_REQUESTERS: List<String> = listOf("local-guest-3", "local-guest-4")

/** Display names for placeholder seat-requester ids. */
fun placeholderRequesterName(userId: String): String? = when (userId) {
    "local-guest-3" -> "Mia"
    "local-guest-4" -> "Zed"
    else -> null
}

class RoomViewModel(
    private val room: RoomItem,
    private val appState: AppState,
) : ViewModel() {

    /** Local user id (captured at open; "local-user" when never signed in). */
    val myUserId: String = appState.userId.value ?: "local-user"

    /** Local display name for chat messages I send. */
    val myDisplayName: String =
        appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You"

    /** Coin balance (local demo balance — see AppState). */
    val coins: StateFlow<Long> = appState.coins

    private val _lastGiftEffect = MutableStateFlow<GiftEffect?>(null)
    /** The gift effect the overlay is showing right now, if any. */
    val lastGiftEffect: StateFlow<GiftEffect?> = _lastGiftEffect.asStateFlow()

    /** Clears the current gift effect (the overlay auto-clears too). */
    fun clearGiftEffect() {
        _lastGiftEffect.value = null
    }

    /** Display name for a seated user id (owner / me / placeholder guest). */
    fun recipientDisplayName(userId: String): String = when (userId) {
        room.ownerUserId -> room.ownerName
        myUserId -> myDisplayName
        else -> placeholderGuestName(userId)
            ?: placeholderRequesterName(userId)
            ?: "Guest"
    }

    /**
     * Seated recipients for the gift panel, owner first then the rest
     * sorted. Read fresh from the current state on every access, so
     * it always matches the seats grid.
     */
    val seatedRecipients: List<Recipient>
        get() = _uiState.value.seatedUserIds
            .sortedWith(compareBy<String>({ it != room.ownerUserId }, { it }))
            .map { Recipient(it, recipientDisplayName(it)) }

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
            roomName = room.name,
            seatCount = room.seatCount,
            roomMode = room.roomMode.ifBlank { "Friends-making Party" },
            joinMode = JoinMode.DIRECT,
            themeId = RoomTheme.OFFICIAL.id,
            vipOnlyLevel = room.vipOnlyLevel,
            announcement = "",
            isPrivate = false,
            publicScreenEnabled = false,
            giftCombo = 0,
            lastGiftName = null,
            bgmPlaying = false,
            bgmMuted = false,
            bgmVolume = 0.7f,
            bgmRepeat = BgmRepeat.OFF,
            bgmTrackIndex = 0,
            bgmBroadcast = false,
            soundMuted = false,
            blockGiftEffects = false,
            blockFrameEffects = false,
            blockEntryEffects = false,
            blockVehicleEffects = false,
            counterEnabled = false,
            counterValue = 0,
            bannedUserIds = emptySet(),
            mutedUserIds = emptySet(),
            adminUserIds = emptySet(),
            lockedSeats = emptySet(),
            seatRequests = PLACEHOLDER_SEAT_REQUESTERS,
            seatInvites = emptyList(),
            luckyPrice = 0,
            luckyRange = "1-9",
            luckyJoinedIds = emptySet(),
            luckyStarted = false,
            luckyWinnerId = null,
            pouchActive = false,
            pouchTotalCoins = 0,
            pouchSlots = 1,
            pouchClaimed = false,
            rocketLevel = 1,
            rocketLaunched = false,
            rocketChestClaimed = false,
            dmMessages = listOf(
                LocalChatMessage(
                    senderName = "Ara",
                    text = "Hey! Loved your room tonight.",
                ),
                LocalChatMessage(
                    senderName = "Rio",
                    text = "Can you play that song again?",
                ),
            ),
            reported = false,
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

    /** Adds a system line to the local chat (gift sent, rocket, etc.). */
    fun addSystemMessage(text: String) {
        _uiState.update {
            it.copy(
                messages = it.messages + LocalChatMessage(
                    senderName = "",
                    text = text,
                    isSystem = true,
                ),
            )
        }
    }

    // ---- Gifts ----

    /**
     * Sends one gift to several recipients IN PARALLEL — one coroutine
     * per recipient, all launched at the same time. NEVER one-by-one
     * with delays (Mr. Wrong's rule: sequential 3–4s per recipient is
     * far too slow).
     *
     * Total cost = coinCost x recipient count, cut INSTANTLY via
     * [AppState.adjustCoins] BEFORE any animation or chat line. When
     * the balance is too low, returns false and NOTHING changes — no
     * coins cut, no combo, no chat line, no effect. [fromBackpack]
     * skips the coin cut (a backpack send consumes owned copies
     * instead — the panel checks the count first).
     *
     * On success: combo +1 per send action (not per recipient —
     * combo counts consecutive sends), charm counter +1 per gift,
     * one chat system line, ONE wallet ledger entry for the total,
     * and the gift effect (unless gift effects are blocked).
     */
    fun sendGiftToRecipients(
        gift: GiftItem,
        recipientIds: List<String>,
        fromBackpack: Boolean = false,
    ): Boolean {
        if (recipientIds.isEmpty()) return false
        val totalCost = gift.coinCost * recipientIds.size.toLong()
        // Cut coins FIRST, synchronously — before any animation.
        if (!fromBackpack && !appState.adjustCoins(-totalCost)) return false
        // Parallel fan-out: every recipient is resolved in its own
        // coroutine at the same time (no delays, no sequential waits),
        // then the single send is applied once for all of them.
        viewModelScope.launch {
            val recipientNames = coroutineScope {
                recipientIds.map { id -> async { recipientDisplayName(id) } }
                    .awaitAll()
            }
            applyGiftSend(gift, recipientNames, totalCost, fromBackpack)
        }
        return true
    }

    /** Applies one (already paid-for) multi-recipient gift send. */
    private fun applyGiftSend(
        gift: GiftItem,
        recipientNames: List<String>,
        totalCost: Long,
        fromBackpack: Boolean,
    ) {
        val count = recipientNames.size
        _uiState.update { state ->
            val combo = state.giftCombo + 1
            val counter = if (state.counterEnabled) state.counterValue + count else state.counterValue
            state.copy(
                giftCombo = combo,
                lastGiftName = gift.name,
                counterValue = counter,
                messages = state.messages + LocalChatMessage(
                    senderName = "",
                    text = "You sent ${gift.name} x$count to $count " +
                        "${if (count == 1) "person" else "people"} (local only)",
                    isSystem = true,
                ),
            )
        }
        appState.addTransaction(
            label = if (fromBackpack) {
                "Sent ${gift.name} x$count (backpack)"
            } else {
                "Sent ${gift.name} x$count"
            },
            coinsDelta = if (fromBackpack) 0L else -totalCost,
            diamondsDelta = 0L,
        )
        // Blocked gift effects: the chat line still appears, but no overlay.
        if (!_uiState.value.blockGiftEffects) {
            _lastGiftEffect.value = GiftEffect(
                gift = gift,
                count = count,
                recipientNames = recipientNames,
                id = System.currentTimeMillis(),
            )
        }
    }

    /**
     * Old single-gift entry point, kept for any other callers: sends
     * to all seated users. Now goes through the parallel send, so it
     * cuts coins too.
     */
    fun sendGift(giftName: String, giftCost: Int) {
        val gift = GiftItem(
            id = giftName.lowercase().replace(" ", "-"),
            name = giftName,
            emoji = "\uD83C\uDF81",
            coinCost = giftCost.toLong(),
            vipLevel = 0,
            category = "normal",
        )
        sendGiftToRecipients(gift, seatedRecipients.map { it.id })
    }

    /** Reset the local gift combo (e.g. when the gift panel closes). */
    fun resetGiftCombo() {
        _uiState.update { it.copy(giftCombo = 0, lastGiftName = null) }
    }

    // ---- BGM + room sound (local state only, no real audio yet) ----

    fun toggleBgmPlay() {
        _uiState.update { it.copy(bgmPlaying = !it.bgmPlaying) }
    }

    fun bgmNext() {
        _uiState.update {
            it.copy(bgmTrackIndex = (it.bgmTrackIndex + 1) % BgmSongs.size)
        }
    }

    fun bgmPrevious() {
        _uiState.update {
            it.copy(
                bgmTrackIndex = (it.bgmTrackIndex - 1 + BgmSongs.size) % BgmSongs.size,
            )
        }
    }

    fun setBgmVolume(volume: Float) {
        _uiState.update { it.copy(bgmVolume = volume.coerceIn(0f, 1f)) }
    }

    fun cycleBgmRepeat() {
        _uiState.update {
            it.copy(
                bgmRepeat = when (it.bgmRepeat) {
                    BgmRepeat.OFF -> BgmRepeat.ALL
                    BgmRepeat.ALL -> BgmRepeat.ONE
                    BgmRepeat.ONE -> BgmRepeat.OFF
                },
            )
        }
    }

    fun toggleBgmMute() {
        _uiState.update { it.copy(bgmMuted = !it.bgmMuted) }
    }

    fun toggleBgmBroadcast() {
        _uiState.update { it.copy(bgmBroadcast = !it.bgmBroadcast) }
    }

    fun selectBgmTrack(index: Int) {
        if (index in BgmSongs.indices) {
            _uiState.update { it.copy(bgmTrackIndex = index, bgmPlaying = true) }
        }
    }

    /** Room sound (Basic Tools -> Sound): local mute toggle. */
    fun toggleSound() {
        _uiState.update { it.copy(soundMuted = !it.soundMuted) }
    }

    // ---- Block effects (4 toggles, local only) ----

    fun toggleBlockEffect(kind: BlockEffectKind) {
        _uiState.update {
            when (kind) {
                BlockEffectKind.GIFT -> it.copy(blockGiftEffects = !it.blockGiftEffects)
                BlockEffectKind.FRAME -> it.copy(blockFrameEffects = !it.blockFrameEffects)
                BlockEffectKind.ENTRY -> it.copy(blockEntryEffects = !it.blockEntryEffects)
                BlockEffectKind.VEHICLE -> it.copy(blockVehicleEffects = !it.blockVehicleEffects)
            }
        }
    }

    // ---- Charm counter (Basic Tools -> Counter, local only) ----

    fun toggleCounter() {
        _uiState.update { it.copy(counterEnabled = !it.counterEnabled) }
    }

    // ---- Room settings (all local only) ----

    fun setRoomName(name: String) {
        _uiState.update { it.copy(roomName = name) }
    }

    fun setSeatCount(count: Int) {
        _uiState.update { it.copy(seatCount = count.coerceIn(8, 42)) }
    }

    fun setRoomMode(mode: String) {
        _uiState.update { it.copy(roomMode = mode) }
    }

    fun setJoinMode(mode: JoinMode) {
        _uiState.update { it.copy(joinMode = mode) }
    }

    fun setTheme(themeId: String) {
        _uiState.update { it.copy(themeId = themeId) }
    }

    fun setVipOnlyLevel(level: Int) {
        _uiState.update { it.copy(vipOnlyLevel = level.coerceIn(0, 18)) }
    }

    fun setAnnouncement(text: String) {
        _uiState.update { it.copy(announcement = text) }
    }

    fun togglePrivate() {
        _uiState.update { it.copy(isPrivate = !it.isPrivate) }
    }

    fun togglePublicScreen() {
        _uiState.update { it.copy(publicScreenEnabled = !it.publicScreenEnabled) }
    }

    // ---- Seat admin (local only) ----

    /** Kick a user off their seat locally (removes them from the grid). */
    fun kickUser(userId: String) {
        _uiState.update {
            it.copy(seatedUserIds = it.seatedUserIds - userId)
        }
        addSystemMessage("A guest was removed from their seat (local only).")
    }

    /** Ban a user locally (removes them from seats + remembers the ban). */
    fun banUser(userId: String) {
        _uiState.update {
            it.copy(
                seatedUserIds = it.seatedUserIds - userId,
                bannedUserIds = it.bannedUserIds + userId,
            )
        }
        addSystemMessage("A guest was banned (local only).")
    }

    /** Mute / unmute a seated user locally. */
    fun toggleMuteUser(userId: String) {
        _uiState.update {
            if (userId in it.mutedUserIds) {
                it.copy(mutedUserIds = it.mutedUserIds - userId)
            } else {
                it.copy(mutedUserIds = it.mutedUserIds + userId)
            }
        }
    }

    /** Make / remove a local room admin. */
    fun toggleAdmin(userId: String) {
        _uiState.update {
            if (userId in it.adminUserIds) {
                it.copy(adminUserIds = it.adminUserIds - userId)
            } else {
                it.copy(adminUserIds = it.adminUserIds + userId)
            }
        }
    }

    /** Lock / unlock a seat index locally. */
    fun toggleSeatLock(seatIndex: Int) {
        _uiState.update {
            if (seatIndex in it.lockedSeats) {
                it.copy(lockedSeats = it.lockedSeats - seatIndex)
            } else {
                it.copy(lockedSeats = it.lockedSeats + seatIndex)
            }
        }
    }

    /** Approve a seat request locally: requester sits down. */
    fun approveSeatRequest(userId: String) {
        _uiState.update {
            it.copy(
                seatRequests = it.seatRequests - userId,
                seatedUserIds = it.seatedUserIds + userId,
            )
        }
    }

    /** Decline a seat request locally. */
    fun declineSeatRequest(userId: String) {
        _uiState.update { it.copy(seatRequests = it.seatRequests - userId) }
    }

    /** Invite a user to a seat locally (adds them to the invite list). */
    fun inviteToSeat(userId: String) {
        _uiState.update {
            if (userId in it.seatInvites) it else it.copy(
                seatInvites = it.seatInvites + userId,
            )
        }
    }

    // ---- Room chat clear (Basic Tools -> Chat clear) ----
    // Dart rule: the owner clears for everyone. The local user is the
    // owner in this placeholder, so clear removes all local messages.

    fun clearChat() {
        _uiState.update {
            it.copy(
                messages = listOf(
                    LocalChatMessage(
                        senderName = "",
                        text = "Room chat cleared.",
                        isSystem = true,
                    ),
                ),
            )
        }
    }

    // ---- Lucky Number game (local only) ----

    fun setLuckyPrice(price: Int) {
        _uiState.update {
            it.copy(luckyPrice = price, luckyStarted = false, luckyWinnerId = null)
        }
    }

    fun setLuckyRange(range: String) {
        _uiState.update {
            it.copy(luckyRange = range, luckyStarted = false, luckyWinnerId = null)
        }
    }

    /** Join the Lucky Number game locally (10 seats). */
    fun luckyJoin() {
        _uiState.update {
            if (it.luckyStarted || myUserId in it.luckyJoinedIds) it else it.copy(
                luckyJoinedIds = it.luckyJoinedIds + myUserId,
            )
        }
    }

    /** A placeholder guest joins locally (so Start can turn green). */
    fun luckyGuestJoin(guestId: String) {
        _uiState.update {
            if (it.luckyStarted || guestId in it.luckyJoinedIds) it else it.copy(
                luckyJoinedIds = it.luckyJoinedIds + guestId,
            )
        }
    }

    /** Start the game locally — only when 2+ have joined. */
    fun luckyStart() {
        _uiState.update {
            if (it.luckyJoinedIds.size < 2) it else it.copy(luckyStarted = true)
        }
    }

    /** Draw a winner locally from the joined seats. */
    fun luckyDraw() {
        _uiState.update {
            if (!it.luckyStarted || it.luckyJoinedIds.isEmpty()) it else it.copy(
                luckyWinnerId = it.luckyJoinedIds.sorted().first(),
            )
        }
    }

    /** Reset the Lucky Number game locally. */
    fun luckyReset() {
        _uiState.update {
            it.copy(luckyJoinedIds = emptySet(), luckyStarted = false, luckyWinnerId = null)
        }
    }

    // ---- Lucky Pouch / red pocket (local only) ----

    fun createPouch(totalCoins: Int, slots: Int) {
        _uiState.update {
            it.copy(
                pouchActive = true,
                pouchTotalCoins = totalCoins.coerceAtLeast(0),
                pouchSlots = slots.coerceIn(1, 50),
                pouchClaimed = false,
            )
        }
    }

    fun claimPouch() {
        _uiState.update { it.copy(pouchClaimed = true) }
        addSystemMessage("You claimed a red pocket (local only).")
    }

    // ---- Rocket launch + reward chest (local only) ----

    fun launchRocket() {
        _uiState.update {
            it.copy(
                rocketLaunched = true,
                rocketLevel = (it.rocketLevel + 1).coerceAtMost(18),
                rocketChestClaimed = false,
            )
        }
        addSystemMessage("A rocket launched! (local only)")
    }

    fun claimRocketChest() {
        _uiState.update { it.copy(rocketChestClaimed = true) }
        addSystemMessage("You claimed the rocket reward chest (local only).")
    }

    // ---- Room messages / DM entry (local only) ----

    fun sendDmMessageLocal(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        _uiState.update {
            it.copy(
                dmMessages = it.dmMessages + LocalChatMessage(
                    senderName = myDisplayName,
                    text = trimmed,
                    isMine = true,
                ),
            )
        }
    }

    // ---- Report (local only) ----

    fun reportRoom(reason: String) {
        _uiState.update { it.copy(reported = true) }
        addSystemMessage("Room reported: $reason (local only).")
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

/** Local BGM song catalogue (placeholder rows — no real audio yet). */
data class BgmSong(
    val title: String,
    val singer: String,
    val duration: String,
)

val BgmSongs: List<BgmSong> = listOf(
    BgmSong("Golden Hour", "Aria", "3:24"),
    BgmSong("Purple Rain Nights", "Neon", "4:02"),
    BgmSong("Voice of Stars", "Luna", "2:58"),
    BgmSong("Midnight Drive", "Kai", "3:41"),
    BgmSong("Echoes", "Mira", "3:15"),
    BgmSong("Sunrise Party", "DJ Vox", "2:47"),
)
