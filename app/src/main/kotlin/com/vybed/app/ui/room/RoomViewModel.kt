package com.vybed.app.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.normalizeOwnerId
import com.vybed.app.ui.games.luckyRangeBounds
import com.vybed.app.ui.games.luckySplit
import com.vybed.app.ui.games.resolveDraw
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.withOwnerId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

/**
 * Monotonic ids for room chat messages — a stable Lazy key per message.
 * Without this, the chat list keyed by index: a chat clear replaces the
 * whole list and Compose reuses the wrong item slots (blink / wrong
 * sender on the first rows). With [LocalChatMessage.id], clear + append
 * both reuse correctly.
 */
object RoomMessageIds {
    private val counter = AtomicLong(0L)
    fun next(): Long = counter.incrementAndGet()
}

/**
 * Monotonic ids for gift effects. The old code used
 * `System.currentTimeMillis()` — two sends inside the same millisecond
 * got the SAME id, so `remember(effect.id)` / `LaunchedEffect(effect.id)`
 * in the overlay never restarted and the second gift showed a finished
 * (or frozen) animation: the gift glitch. A counter can never collide.
 */
object GiftEffectIds {
    private val counter = AtomicLong(0L)
    fun next(): Long = counter.incrementAndGet()
}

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
    /** Stable id — every construction gets a fresh one; `copy()` keeps it. */
    val id: Long = RoomMessageIds.next(),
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
    // Lucky Number game (local only) — FINAL design:
    // only owner/admin start; Price Free/10k/20k/30k/50k + Range
    // 1-9/10-99/100-999 + Participate AUTO 10; one floating panel
    // with 10 small seats; users join themselves; wallet checked
    // before join and re-checked at start; 60s to join; Start GRAY
    // until 2 join and GREEN at 2+; coins cut immediately AFTER
    // start, never on Agree; draw 120s, highest wins, tie re-draws;
    // winner 90% of the pot, room owner 5%, company 5%.
    val luckyPrice: Int,
    val luckyRange: String,
    val luckyJoinedIds: Set<String>,
    val luckyNumbers: Map<String, Int>,
    val luckyPhase: LuckyPhase,
    val luckyJoinOpen: Boolean,
    val luckyJoinEndsAt: Long,
    val luckyDrawEndsAt: Long,
    val luckyPot: Long,
    val luckyPayout: LuckyPayout?,
    val luckyRecords: List<LuckyRecord>,
    val luckyError: String?,
    // Lucky Pouch / red pocket (local only).
    val pouchActive: Boolean,
    val pouchTotalCoins: Int,
    val pouchSlots: Int,
    val pouchClaimed: Boolean,
    // Rocket launch + reward chest (local only).
    val rocketLevel: Int,
    val rocketLaunched: Boolean,
    val rocketChestClaimed: Boolean,
    val rocketRecords: List<RocketRecord>,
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

/** Lucky Number game phase (FINAL design — see below). */
enum class LuckyPhase { IDLE, JOINING, DRAWING, DONE }

/** Lucky Number payout: winner 90%, room owner 5%, company 5%. */
data class LuckyPayout(
    val winnerId: String,
    val winnerAmount: Long,
    val ownerAmount: Long,
    val companyAmount: Long,
)

/** One finished Lucky Number game (records list, newest first). */
data class LuckyRecord(
    val winnerName: String,
    val pot: Long,
    val winnerAmount: Long,
    val timeMillis: Long,
)

/** One rocket launch (records list, newest first). */
data class RocketRecord(
    val level: Int,
    val timeMillis: Long,
)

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

/**
 * Pure state transition for one (already paid-for) gift send: combo +1,
 * last gift name, charm counter, one system chat line. Pure so the
 * rapid-send rule is unit-testable on the JVM (no Android runtime):
 * two back-to-back calls with no dispatcher advancement must already
 * show combo 2 — that is the proof the send applies synchronously
 * and never waits for the effect overlay.
 */
internal fun RoomUiState.withGiftSendApplied(
    gift: GiftItem,
    recipientNames: List<String>,
): RoomUiState {
    val count = recipientNames.size
    val counter = if (counterEnabled) counterValue + count else counterValue
    return copy(
        giftCombo = giftCombo + 1,
        lastGiftName = gift.name,
        counterValue = counter,
        messages = messages + LocalChatMessage(
            senderName = "",
            text = "You sent ${gift.name} x$count to $count " +
                "${if (count == 1) "person" else "people"} (local only)",
            isSystem = true,
        ),
    )
}

/**
 * Pure owner-id change transition (Mr. Wrong, 2026-12-08 — FINAL):
 * room ID = owner ID, so changing the owner id re-ids the room to
 * the SAME new number. Every occurrence of any id in [oldUserIds]
 * (the old room-owner id AND the old local-user id — they differ in
 * placeholder rooms, where the owner is "user_aarav" etc. and I am
 * "local-...") becomes [newUserId]: the room id + owner, the seated
 * set, banned / muted / admin sets, seat requests + invites, and the
 * Lucky joined ids + numbers. The old number survives nowhere in
 * the state — [RoomItem.roomNumber] == [newUserId] afterwards.
 * Pure + unit-testable (no Android runtime).
 */
internal fun RoomUiState.withOwnerIdChanged(
    oldUserIds: Set<String>,
    newUserId: String,
): RoomUiState {
    fun remap(ids: Set<String>): Set<String> =
        ids.map { if (it in oldUserIds) newUserId else it }.toSet()
    fun remapList(ids: List<String>): List<String> =
        ids.map { if (it in oldUserIds) newUserId else it }
    return copy(
        room = room.withOwnerId(newUserId),
        seatedUserIds = remap(seatedUserIds),
        bannedUserIds = remap(bannedUserIds),
        mutedUserIds = remap(mutedUserIds),
        adminUserIds = remap(adminUserIds),
        seatRequests = remapList(seatRequests),
        seatInvites = remapList(seatInvites),
        luckyJoinedIds = remap(luckyJoinedIds),
        luckyNumbers = luckyNumbers.mapKeys { (id, _) ->
            if (id in oldUserIds) newUserId else id
        },
    )
}

/**
 * Stale-clear guard for the gift effect overlay. The overlay clears
 * itself when ITS animation finishes — but with fast combo sends a
 * newer effect may already have replaced the old one by then, and an
 * unconditional clear would wipe the NEW gift mid-flight. Only the
 * effect that is still showing may clear itself: [clearingId] must
 * match [currentId]. A null [clearingId] (explicit manual clear)
 * always clears.
 */
internal fun shouldClearGiftEffect(currentId: Long?, clearingId: Long?): Boolean =
    clearingId == null || currentId == clearingId

/**
 * Normalises a theme id to a known local theme: unknown ids (e.g. a
 * server-side "dark") fall back to the OFFICIAL black-dragon default
 * instead of being stored and rendering as something else.
 */
internal fun normalizeThemeId(themeId: String): String =
    RoomTheme.entries.firstOrNull { it.id == themeId }?.id ?: RoomTheme.OFFICIAL.id

/**
 * A vehicle entry effect to show in the room ([EntryEffectOverlay]):
 * who entered and on which vehicle. Id is monotonic like the gift
 * effect id, for the same reason (same-millisecond entries).
 */
data class EntryEffect(
    val userName: String,
    val vehicleEmoji: String,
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
    private var room: RoomItem,
    private val appState: AppState,
) : ViewModel() {

    /**
     * Local user id — read LIVE from AppState on every access, never
     * captured at open, so an Owner Panel ID change takes effect at
     * once: the room id, the owner id and my id are one value
     * (Mr. Wrong, 2026-12-08 — FINAL). "local-user" when never
     * signed in.
     */
    val myUserId: String get() = appState.userId.value ?: "local-user"

    /** Local display name for chat messages I send. */
    val myDisplayName: String =
        appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You"

    /** Coin balance (local demo balance — see AppState). */
    val coins: StateFlow<Long> = appState.coins

    private val _lastGiftEffect = MutableStateFlow<GiftEffect?>(null)
    /** The gift effect the overlay is showing right now, if any. */
    val lastGiftEffect: StateFlow<GiftEffect?> = _lastGiftEffect.asStateFlow()

    /**
     * Clears the current gift effect (the overlay auto-clears too).
     * Id-guarded: when [effectId] is given, clears ONLY if that
     * effect is still the one showing — a stale overlay finishing
     * late must never wipe a newer fast-combo gift mid-flight.
     */
    fun clearGiftEffect(effectId: Long? = null) {
        if (shouldClearGiftEffect(_lastGiftEffect.value?.id, effectId)) {
            _lastGiftEffect.value = null
        }
    }

    private val _lastEntryEffect = MutableStateFlow<EntryEffect?>(null)
    /** The vehicle entry effect the overlay is showing right now, if any. */
    val lastEntryEffect: StateFlow<EntryEffect?> = _lastEntryEffect.asStateFlow()

    /**
     * Shows a vehicle entry effect (native animation, Phase 8): the
     * user rides in on their vehicle. Skipped when entry or vehicle
     * effects are blocked (Basic Tools -> Block effects), and when
     * there is no vehicle to ride (below VIP5 with nothing equipped).
     */
    fun showEntryEffect(userName: String, vehicleEmoji: String) {
        if (vehicleEmoji.isBlank()) return
        val state = _uiState.value
        if (state.blockEntryEffects || state.blockVehicleEffects) return
        _lastEntryEffect.value = EntryEffect(
            userName = userName,
            vehicleEmoji = vehicleEmoji,
            id = GiftEffectIds.next(),
        )
    }

    /** Clears the current entry effect (the overlay auto-clears too). */
    fun clearEntryEffect() {
        _lastEntryEffect.value = null
    }

    // ---- Lucky gift display (local only, 2026-12-08, reference video) ----
    //
    // VybeD has NO server Lucky rebate engine (Flutter has none
    // either) — the win is computed locally in [computeLuckyWin]
    // when a category-"lucky" gift is sent (see [applyGiftSend]).
    // The UI only renders these flows, never the win math itself.

    private val _luckyWin = MutableStateFlow<LuckyWin?>(null)
    /** The Lucky win waiting on the blue send strip, if any. */
    val luckyWin: StateFlow<LuckyWin?> = _luckyWin.asStateFlow()

    private val _luckyBanner = MutableStateFlow<LuckyBanner?>(null)
    /** The big-win top banner, if one is showing. */
    val luckyBanner: StateFlow<LuckyBanner?> = _luckyBanner.asStateFlow()

    private val _winOrb = MutableStateFlow<LuckyWin?>(null)
    /**
     * The centre win-orb popup (video UPDATE §4), if one is showing.
     * Set on EVERY Lucky win with winCoins > 0 (this send's own win,
     * not the strip's accumulated total); cleared on dismiss/timeout.
     */
    val winOrb: StateFlow<LuckyWin?> = _winOrb.asStateFlow()

    private val _coinRain = MutableStateFlow(false)
    /**
     * Gold coin rain (video UPDATE §3): true only on a BIG Lucky win
     * (multiplier >= [LUCKY_BIG_WIN_MULTIPLIER]); auto-clears after
     * ~3s. A second big win while it is showing extends it — the
     * generation guard stops the first win's timer clearing the
     * second win's rain.
     */
    val coinRain: StateFlow<Boolean> = _coinRain.asStateFlow()

    /** Generation counter for the coin-rain auto-clear (see above). */
    private var coinRainGeneration = 0L

    /**
     * Room-session total of all Lucky wins (local only): backs the
     * "Total won ..." chat line (video UPDATE §7). Only ever grows
     * while this room is open; a new room starts a fresh ViewModel
     * at 0.
     */
    private var totalLuckyWon = 0L

    private val _luckyPrizePool = MutableStateFlow(0L)
    /** Real-time prize pool (local): 10% of every Lucky spend joins it. */
    val luckyPrizePool: StateFlow<Long> = _luckyPrizePool.asStateFlow()

    private val _luckyPackagesActive = MutableStateFlow(false)
    /** True while a Lucky event/package is live in this room session. */
    val luckyPackagesActive: StateFlow<Boolean> = _luckyPackagesActive.asStateFlow()
    private var hasLuckyWinThisSession = false

    private val _lastSentGift = MutableStateFlow<GiftItem?>(null)
    /** The last gift sent in this room (drives the Combo button). */
    val lastSentGift: StateFlow<GiftItem?> = _lastSentGift.asStateFlow()

    /** Recipients of the last sent gift (for the Combo re-send). */
    private var lastSentRecipientIds: List<String> = emptyList()

    /**
     * Claims the win on the blue send strip — REAL: the win coins
     * land in the local wallet at once through the existing coin-apply
     * path ([AppState.adjustCoins] + one ledger entry). A win can
     * only ever be claimed once: the [canClaimLuckyWin] guard refuses
     * a second claim (and a null win). Returns false when there is
     * nothing claimable — no change.
     */
    fun claimLuckyWin(): Boolean {
        val win = _luckyWin.value
        if (!canClaimLuckyWin(win) || win == null) return false
        if (win.winCoins > 0L) {
            appState.adjustCoins(win.winCoins)
            appState.addTransaction(
                label = "Lucky gift win (${win.gift.name} x${win.count})",
                coinsDelta = win.winCoins,
                diamondsDelta = 0L,
            )
        }
        _luckyWin.value = win.claimed()
        return true
    }

    /** Hides the top Lucky banner (auto-dismissed by the UI after a few seconds). */
    fun dismissLuckyBanner() {
        _luckyBanner.value = null
    }

    /** Hides the centre win orb (auto-dismissed by the UI after ~3s). */
    fun dismissWinOrb() {
        _winOrb.value = null
    }

    /** Hides the gold coin rain (auto-clears ~3s after a big win). */
    fun dismissCoinRain() {
        _coinRain.value = false
    }

    /**
     * Backstop for the orb's UI auto-dismiss: if the UI never calls
     * [dismissWinOrb] (e.g. the popup left composition early), the
     * state still clears ~3s after the win. The id guard stops a
     * stale timer clearing a NEWER win's orb.
     */
    private fun launchWinOrbTimeout(winId: Long) {
        viewModelScope.launch {
            delay(LUCKY_WIN_ORB_VISIBLE_MS)
            if (_winOrb.value?.id == winId) _winOrb.value = null
        }
    }

    /** Backstop for the coin rain: clears ~2.8s after the LATEST big win. */
    private fun launchCoinRainTimeout() {
        val generation = ++coinRainGeneration
        viewModelScope.launch {
            delay(LUCKY_COIN_RAIN_MS)
            if (coinRainGeneration == generation) _coinRain.value = false
        }
    }

    /**
     * Combo button: re-sends the last sent gift to the same recipients
     * through the SAME fast send path ([sendGiftToRecipients] — coins
     * cut instantly, no waiting for the send effect). A Lucky gift
     * re-sent this way rolls a fresh Lucky win, like any other send.
     * Returns false when nothing was ever sent, or the send fails
     * (e.g. not enough coins) — no change.
     */
    fun comboSendLastGift(): Boolean {
        val gift = _lastSentGift.value ?: return false
        if (lastSentRecipientIds.isEmpty()) return false
        return sendGiftToRecipients(gift, lastSentRecipientIds)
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
     * it always matches the seats grid. Deduped by user id
     * ([dedupeRecipients]): one user, one row — a duplicate id can
     * never show twice in the gift box, and no seated user is dropped.
     */
    val seatedRecipients: List<Recipient>
        get() = dedupeRecipients(
            _uiState.value.seatedUserIds
                .sortedWith(compareBy<String>({ it != room.ownerUserId }, { it }))
                .map { Recipient(it, recipientDisplayName(it)) },
        )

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
            // Saved theme for this room (persisted) — a chosen theme
            // survives leaving and re-entering the room; unknown ids
            // (e.g. a server-side "dark") fall back to OFFICIAL, so
            // the theme can never show and then vanish (Mr. Wrong,
            // 2026-12-08 ~13:52 IST). Nothing else in the app writes
            // themeId — no poll / refresh / settings open-close path
            // touches it, so it stays put once set.
            themeId = normalizeThemeId(
                appState.savedRoomThemeId(room.id) ?: RoomTheme.OFFICIAL.id,
            ),
            vipOnlyLevel = room.vipOnlyLevel,
            announcement = "",
            isPrivate = false,
            publicScreenEnabled = false,
            giftCombo = 0,
            lastGiftName = null,
            bgmPlaying = false,
            bgmMuted = appState.bgmMuted.value,
            bgmVolume = appState.bgmVolume.value,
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
            luckyNumbers = emptyMap(),
            luckyPhase = LuckyPhase.IDLE,
            luckyJoinOpen = false,
            luckyJoinEndsAt = 0L,
            luckyDrawEndsAt = 0L,
            luckyPot = 0L,
            luckyPayout = null,
            luckyRecords = emptyList(),
            luckyError = null,
            pouchActive = false,
            pouchTotalCoins = 0,
            pouchSlots = 1,
            pouchClaimed = false,
            rocketLevel = 1,
            rocketLaunched = false,
            rocketChestClaimed = false,
            rocketRecords = emptyList(),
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

    /**
     * Sit down locally: my id joins the seated set. No server call.
     * A banned user cannot sit back down — [canSitDown] refuses.
     * Returns false when banned (the caller shows a notice).
     */
    fun sitDown(): Boolean {
        if (!canSitDown(_uiState.value.bannedUserIds, myUserId)) return false
        _uiState.update { it.copy(seatedUserIds = it.seatedUserIds + myUserId) }
        return true
    }

    /**
     * Take a specific seat ([seatIndex] in the grid) — the checked
     * join: banned / already seated / occupied / locked / full are
     * told apart ([SeatJoinResult]) instead of one flat false, so a
     * free seat NEVER reports "not available" (Tinni bug class) and
     * a locked or full seat reports exactly why. On [SeatJoinResult.OK]
     * my id joins the seated set. Kept separate from [sitDown] (which
     * only knows banned) so its existing callers keep working.
     */
    fun tryTakeSeat(seatIndex: Int): SeatJoinResult {
        val state = _uiState.value
        val result = seatJoinResult(
            seatIndex = seatIndex,
            seatedCount = state.seatedUserIds.size,
            seatCount = state.seatCount,
            lockedSeats = state.lockedSeats,
            bannedUserIds = state.bannedUserIds,
            userId = myUserId,
            alreadySeated = myUserId in state.seatedUserIds,
        )
        if (result == SeatJoinResult.OK) {
            _uiState.update { it.copy(seatedUserIds = it.seatedUserIds + myUserId) }
        }
        return result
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
     * Sends one gift to several recipients at once — every recipient
     * is resolved inline, in order, on the calling thread. NEVER
     * one-by-one with delays (Mr. Wrong's rule: sequential 3–4s per
     * recipient is far too slow).
     *
     * Total cost = coinCost x recipient count, cut INSTANTLY via
     * [AppState.adjustCoins] BEFORE any animation or chat line. When
     * the balance is too low, returns false and NOTHING changes — no
     * coins cut, no combo, no chat line, no effect. [fromBackpack]
     * skips the coin cut (a backpack send consumes owned copies
     * instead — the panel checks the count first).
     *
     * FAST COMBO (2026-12-08): the WHOLE send applies SYNCHRONOUSLY
     * on the calling thread — coins, combo +1, chat line, ledger AND
     * the effect are all set before this function returns. There used
     * to be a `viewModelScope.launch { async { ... }.awaitAll() }`
     * around the apply step: name resolution is a pure `when` (no
     * I/O, nothing to await), so the launch only DEFERRED the combo
     * and the effect behind coroutine dispatch — a rapid second tap
     * could land before the first send's combo/effect existed, and
     * two sends could apply out of order. Nothing in the send path
     * waits for the effect overlay: the overlay is fire-and-forget
     * (it restarts per effect id and clears itself), so the next
     * send goes out immediately. No delay, no await, no launch here.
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
        // One id, one gift: the same id twice must never charge twice
        // or count twice (Tinni gift-box bug class). First occurrence
        // wins, order kept, every distinct recipient stays.
        val ids = dedupeUserIds(recipientIds)
        if (ids.isEmpty()) return false
        val totalCost = gift.coinCost * ids.size.toLong()
        // Cut coins FIRST, synchronously — before any animation.
        if (!fromBackpack && !appState.adjustCoins(-totalCost)) return false
        // Names are a pure lookup — resolve them inline, no coroutine.
        // The whole send (combo, chat, ledger, effect) applies NOW,
        // on this thread, so a second rapid tap already sees combo +1.
        applyGiftSend(gift, ids, ids.map { recipientDisplayName(it) }, totalCost, fromBackpack)
        // Gift history for the Manage screen (Gifts section): one
        // entry per recipient, local only. Placeholder ids
        // ("guest_…", "local-user") are not valid internal IDs, so
        // recordGift skips them — the section stays honestly empty
        // until real user IDs are gifted. Never let the ledger break
        // a gift send.
        try {
            val history = GiftHistoryStore.get(appState.appContext)
            ids.forEach { id ->
                history.recordGift(
                    fromUserId = myUserId,
                    toUserId = id,
                    giftName = gift.name,
                    coins = gift.coinCost,
                )
            }
        } catch (_: Exception) {
            // Ledger is best-effort; the gift already sent.
        }
        return true
    }

    /** Applies one (already paid-for) multi-recipient gift send. */
    private fun applyGiftSend(
        gift: GiftItem,
        recipientIds: List<String>,
        recipientNames: List<String>,
        totalCost: Long,
        fromBackpack: Boolean,
    ) {
        val count = recipientNames.size
        _uiState.update { it.withGiftSendApplied(gift, recipientNames) }
        // The Combo button re-sends this exact gift to these exact
        // recipients — remember them (the panel closing resets the
        // combo count, but the last gift stays for the button).
        _lastSentGift.value = gift
        lastSentRecipientIds = recipientIds
        // Lucky gift display (local only): a category-"lucky" send
        // rolls a win, grows the prize pool, shows the blue send
        // strip (+ the top banner on a big win) and the chat line.
        // Non-Lucky gifts skip all of this — no win, no strip.
        if (isLuckyGift(gift)) {
            val result = computeLuckyWin(gift, count)
            if (result.winCoins > 0L) {
                _luckyPrizePool.value += result.poolContribution
                totalLuckyWon = accumulateTotalWon(totalLuckyWon, result.winCoins)
                // An unclaimed earlier win is never lost: it rolls
                // into the new strip, so one receive claims it all —
                // BOTH the coins AND the ×N count accumulate (video:
                // the strip count grows ×114 → ×268 across sends).
                val pending = _luckyWin.value?.takeIf { !it.claimed }
                _luckyWin.value = accumulateLuckyWin(
                    pending = pending,
                    id = GiftEffectIds.next(),
                    senderName = myDisplayName,
                    gift = gift,
                    count = count,
                    multiplier = result.multiplier,
                    winCoins = result.winCoins,
                )
                // "Large lucky packages!" banner (video UPDATE §5):
                // live once a Lucky win has happened this session
                // AND the prize pool is above zero.
                hasLuckyWinThisSession = true
                _luckyPackagesActive.value =
                    isLuckyPackagesActive(_luckyPrizePool.value, hasLuckyWinThisSession)
                // Win orb (video UPDATE §4): every win with
                // winCoins > 0 gets the centre blue orb — this
                // send's own win, not the strip's accumulated
                // total (video: "Win 90000, 30 Times").
                val orbWin = LuckyWin(
                    id = GiftEffectIds.next(),
                    senderName = myDisplayName,
                    gift = gift,
                    count = count,
                    multiplier = result.multiplier,
                    winCoins = result.winCoins,
                )
                _winOrb.value = orbWin
                launchWinOrbTimeout(orbWin.id)
                // Gold coin rain (video UPDATE §3): big wins only.
                if (shouldShowCoinRain(result.multiplier)) {
                    _coinRain.value = true
                    launchCoinRainTimeout()
                }
                // Banner trigger uses the COMBO run's numbers, not
                // one send's: the strip's accumulated ×N is the combo
                // count (it grows across consecutive sends — video:
                // ×114 → ×268), and the total value is price × that
                // accumulated count. `count` here is only this send's
                // recipient count — never the combo.
                val comboCount = _luckyWin.value?.count ?: count
                val comboTotalValue = gift.coinCost * comboCount.toLong()
                if (shouldShowLuckyBanner(result.multiplier, comboTotalValue, comboCount)) {
                    val banner = LuckyBanner(
                        winnerName = myDisplayName,
                        winnerLevel = appState.vipLevel.value,
                        giftName = gift.name,
                        winCoins = result.winCoins,
                        multiplier = result.multiplier,
                    )
                    // Own-room slot stays as-is...
                    _luckyBanner.value = banner
                    // ...AND the win is broadcast app-wide: the
                    // banner shows in EVERY room, winning room
                    // included (see [LuckyWinBroadcast] dedup rule —
                    // the shared flow is the single rendered source).
                    LuckyWinBroadcast.publish(banner)
                }
                addSystemMessage(
                    luckyChatLine(
                        giftName = gift.name,
                        count = count,
                        winCoins = result.winCoins,
                        toAll = count == _uiState.value.seatedUserIds.size,
                        recipientNames = recipientNames,
                    ),
                )
                // Session total (video UPDATE §7): "Total won
                // 1500000 by sending 1x250000 coins".
                addSystemMessage(
                    totalWonChatLine(totalLuckyWon, count, gift.coinCost),
                )
            }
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
                // Monotonic counter, never the wall clock: two sends in
                // the same millisecond must still restart the overlay.
                id = GiftEffectIds.next(),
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

    // ---- BGM + room sound (real audio via BgmPlayer, owned by the panel) ----

    private val _bgmSongs = MutableStateFlow<List<BgmSong>>(emptyList())
    /** The phone's real songs (MediaStore), loaded by the BGM panel. */
    val bgmSongs: StateFlow<List<BgmSong>> = _bgmSongs.asStateFlow()

    /**
     * Replace the song list (MediaStore query result). Clamps the track
     * index and stops playback when the list becomes empty.
     */
    fun setBgmSongs(songs: List<BgmSong>) {
        _bgmSongs.value = songs
        _uiState.update {
            val index = if (songs.isEmpty()) 0 else it.bgmTrackIndex.coerceIn(0, songs.size - 1)
            it.copy(bgmTrackIndex = index, bgmPlaying = it.bgmPlaying && songs.isNotEmpty())
        }
    }

    /** Add one picked audio file to the list (file-picker fallback). */
    fun addBgmSongFile(uri: String, fileName: String) {
        if (uri.isBlank()) return
        val title = fileName.substringAfterLast('/').substringBeforeLast('.')
            .takeIf { it.isNotBlank() } ?: "Local file"
        _bgmSongs.value = _bgmSongs.value + BgmSong(title, "Local file", "—", uri)
    }

    fun toggleBgmPlay() {
        if (_bgmSongs.value.isEmpty()) return
        _uiState.update { it.copy(bgmPlaying = !it.bgmPlaying) }
    }

    fun bgmNext() {
        val size = _bgmSongs.value.size
        if (size == 0) return
        _uiState.update {
            it.copy(bgmTrackIndex = (it.bgmTrackIndex + 1) % size)
        }
    }

    fun bgmPrevious() {
        val size = _bgmSongs.value.size
        if (size == 0) return
        _uiState.update {
            it.copy(
                bgmTrackIndex = (it.bgmTrackIndex - 1 + size) % size,
            )
        }
    }

    fun setBgmVolume(volume: Float) {
        val safe = volume.coerceIn(0f, 1f)
        _uiState.update { it.copy(bgmVolume = safe) }
        appState.setBgmVolume(safe)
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
        val next = !_uiState.value.bgmMuted
        _uiState.update { it.copy(bgmMuted = next) }
        appState.setBgmMuted(next)
    }

    fun toggleBgmBroadcast() {
        _uiState.update { it.copy(bgmBroadcast = !it.bgmBroadcast) }
    }

    fun selectBgmTrack(index: Int) {
        if (index in _bgmSongs.value.indices) {
            _uiState.update { it.copy(bgmTrackIndex = index, bgmPlaying = true) }
        }
    }

    /**
     * The player auto-advanced to [index] (playlist progression): keep
     * the state's track index in sync so the UI shows the right song.
     */
    fun onBgmTrackChanged(index: Int) {
        if (index in _bgmSongs.value.indices && index != _uiState.value.bgmTrackIndex) {
            _uiState.update { it.copy(bgmTrackIndex = index) }
        }
    }

    /** The playlist truly ended (repeat OFF): stop the playing state. */
    fun bgmEnded() {
        _uiState.update { it.copy(bgmPlaying = false) }
    }

    /**
     * Stop the BGM (Flutter rule, MEMORY.md: small white STOP button;
     * only the broadcaster, the room owner or a room admin may stop —
     * anyone else gets the local equivalent of server 403
     * 'bgm_stop_not_allowed'). Returns false (and changes nothing) when
     * the caller may not stop. On success stops playback + broadcast.
     */
    fun stopBgm(): Boolean {
        val isOwner = myUserId == room.ownerUserId
        val isAdmin = myUserId in _uiState.value.adminUserIds
        val isBroadcasting = _uiState.value.bgmBroadcast
        if (!canStopBgm(isOwner, isAdmin, isBroadcasting)) return false
        _uiState.update { it.copy(bgmPlaying = false, bgmBroadcast = false) }
        return true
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
        // Only a known local theme id sticks; anything else (blank,
        // or a server-side "dark") falls back to the OFFICIAL
        // black-dragon default — the default can never be overwritten
        // by an unknown id. Called only from the theme picker.
        // Persisted per room, so the theme is still there when the
        // room is re-entered (Mr. Wrong, 2026-12-08 ~13:52 IST).
        val safe = normalizeThemeId(themeId)
        appState.saveRoomThemeId(room.id, safe)
        _uiState.update { it.copy(themeId = safe) }
    }

    fun setVipOnlyLevel(level: Int): Boolean {
        val coerced = level.coerceIn(0, 18)
        // Dart rule (same as the create-room sheet): only VIP10+ can
        // mark a room VIP-only. Turning it off (0) is always allowed.
        // Returns false when the caller may not set it — no change.
        if (coerced > 0 && !canMakeVipOnly(appState.vipLevel.value)) return false
        _uiState.update { it.copy(vipOnlyLevel = coerced) }
        return true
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

    /**
     * Am I the room owner? The pure rule is `myUserId == ownerUserId`
     * ([isRoomOwnerId]); local placeholder rooms have placeholder
     * owners ("user_aarav" etc.), so the local user acts as the owner
     * there — the same documented precedent as [isLuckyStarter]. The
     * backend decides for real rooms.
     */
    val isRoomOwner: Boolean
        get() = isRoomOwnerId(myUserId, room.ownerUserId) ||
            room.ownerUserId.startsWith("user_")

    /**
     * Kick a user off their seat locally (removes them from the grid).
     * Owner-or-admin ONLY ([canManageRoom]) — a guest may never kick
     * anyone. Returns false when the caller may not kick — no change.
     */
    fun kickUser(userId: String): Boolean {
        if (!canManageRoom(isRoomOwner, myUserId in _uiState.value.adminUserIds)) return false
        _uiState.update {
            it.copy(seatedUserIds = it.seatedUserIds - userId)
        }
        addSystemMessage("A guest was removed from their seat (local only).")
        return true
    }

    /**
     * Ban a user — OWNER ONLY, and only from the Room Owner Panel
     * (Mr. Wrong, 2026-12-08: delete + ban live ONLY in the owner
     * panel, nowhere else; never for admins, never for the owner
     * themself). Removes them from seats + remembers the ban, so a
     * banned user cannot come back ([sitDown] refuses). Returns false
     * when the caller is not the owner (or the target cannot be banned).
     */
    fun banUser(userId: String): Boolean {
        if (!isRoomOwner || userId == myUserId || userId == room.ownerUserId) return false
        _uiState.update {
            it.copy(
                seatedUserIds = it.seatedUserIds - userId,
                bannedUserIds = banUserIds(it.bannedUserIds, userId),
            )
        }
        addSystemMessage("A guest was banned (local only).")
        return true
    }

    /** Unban a user — OWNER ONLY, from the Room Owner Panel. */
    fun unbanUser(userId: String): Boolean {
        if (!isRoomOwner) return false
        _uiState.update {
            it.copy(bannedUserIds = unbanUserIds(it.bannedUserIds, userId))
        }
        addSystemMessage("A guest was unbanned (local only).")
        return true
    }

    /**
     * Delete this room — OWNER ONLY, and only from the Room Owner
     * Panel, with a confirm step in the panel (Mr. Wrong, 2026-12-08:
     * "User khud apne room delete hi kar sakta" + "Room owner panel
     * se hi delete ho sakta hai" — only the room owner deletes their
     * OWN room, and only from the owner panel; a non-owner never even
     * sees the option). Local-only: the panel leaves via its
     * `onRoomDeleted` callback; the server-side delete syncs when the
     * backend connects. Returns false when the caller is not the owner.
     *
     * NOTE — supersedes the 2026-11-20 note ("only the platform owner
     * deletes rooms, app must NOT offer it"): Mr. Wrong's 2026-12-08
     * rule is the current one — the ROOM owner deletes their own room
     * from the in-app Room Owner Panel.
     */
    fun deleteRoom(): Boolean {
        if (!isRoomOwner) return false
        addSystemMessage("Room deleted (local only).")
        return true
    }

    /**
     * Change my ID — OWNER ONLY, from the Room Owner Panel
     * (Mr. Wrong, 2026-12-08 — FINAL): the room ID IS the owner ID,
     * so both move to the same new number at once — the AppState
     * user id (+ prefs KEY_USER_ID, so login restore keeps it), this
     * room's id + ownerUserId, and every seat / admin / ban reference
     * to the old id ([RoomUiState.withOwnerIdChanged]). 1-digit IDs
     * ("5", "7") are allowed — no minimum length, no maximum cap,
     * digits only; empty and all-zeros ("0") are rejected
     * ([normalizeOwnerId]). Returns false — and changes NOTHING —
     * when the caller is not the owner, the id is invalid, or the id
     * is already the current one. Local only — the server syncs it
     * when the backend connects. The Party "My room" entry is synced
     * by the caller via PartyViewModel.syncOwnerId (see the panel's
     * onOwnerIdChanged callback — RoomScreen/HomeShell wire it).
     */
    fun changeOwnerId(newId: String): Boolean {
        if (!isRoomOwner) return false
        val normalized = normalizeOwnerId(newId) ?: return false
        val oldOwnerId = _uiState.value.room.ownerUserId
        val oldMyId = myUserId
        if (normalized == oldOwnerId && normalized == oldMyId) return false
        if (!appState.updateUserId(normalized)) return false
        room = room.withOwnerId(normalized)
        _uiState.update { it.withOwnerIdChanged(setOf(oldOwnerId, oldMyId), normalized) }
        addSystemMessage("Room ID changed to $normalized (local only).")
        return true
    }

    /**
     * Mute / unmute a seated user locally. Owner-or-admin ONLY
     * ([canManageRoom]). Returns false when the caller may not mute —
     * no change.
     */
    fun toggleMuteUser(userId: String): Boolean {
        if (!canManageRoom(isRoomOwner, myUserId in _uiState.value.adminUserIds)) return false
        _uiState.update {
            if (userId in it.mutedUserIds) {
                it.copy(mutedUserIds = it.mutedUserIds - userId)
            } else {
                it.copy(mutedUserIds = it.mutedUserIds + userId)
            }
        }
        return true
    }

    /**
     * Make / remove a local room admin. Owner-or-admin ONLY
     * ([canManageRoom]). Returns false when the caller may not change
     * admins — no change.
     */
    fun toggleAdmin(userId: String): Boolean {
        if (!canManageRoom(isRoomOwner, myUserId in _uiState.value.adminUserIds)) return false
        _uiState.update {
            if (userId in it.adminUserIds) {
                it.copy(adminUserIds = it.adminUserIds - userId)
            } else {
                it.copy(adminUserIds = it.adminUserIds + userId)
            }
        }
        return true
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
    // Dart rule: the owner clears for everyone; an admin clear leaves
    // the messages visible only to the room owner. Locally there is
    // one message list, so the gate is owner-or-admin and the effect
    // is the same local clear; the admin-visibility nuance needs the
    // backend. Returns false when the caller may not clear.

    fun clearChat(): Boolean {
        val isAdmin = myUserId in _uiState.value.adminUserIds
        if (!canClearChat(isRoomOwner, isAdmin)) return false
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
        return true
    }

    // ---- Lucky Number game (local only) — FINAL design ----
    //
    // Only the room owner or an admin may start. Local placeholder
    // rooms have placeholder owners ("user_aarav" etc.), so the local
    // user acts as the owner here — the backend will decide for real
    // rooms.
    val isLuckyStarter: Boolean
        get() = myUserId == room.ownerUserId ||
            myUserId in _uiState.value.adminUserIds ||
            room.ownerUserId.startsWith("user_")

    /** Display name for a Lucky Number player id (me / owner / guests). */
    fun luckyPlayerName(userId: String): String = when (userId) {
        myUserId -> myDisplayName
        room.ownerUserId -> room.ownerName
        else -> placeholderGuestName(userId)
            ?: placeholderRequesterName(userId)
            ?: if (userId.startsWith("local-guest-")) {
                "Guest ${userId.removePrefix("local-guest-")}"
            } else {
                "Guest"
            }
    }

    fun setLuckyPrice(price: Int) {
        _uiState.update {
            if (it.luckyPhase != LuckyPhase.IDLE) it else it.copy(
                luckyPrice = price,
                luckyError = null,
            )
        }
    }

    fun setLuckyRange(range: String) {
        _uiState.update {
            if (it.luckyPhase != LuckyPhase.IDLE) it else it.copy(
                luckyRange = range,
                luckyError = null,
            )
        }
    }

    /**
     * The floating panel was sent (sheet opened): the 60s join window
     * starts, once per game. Called from the sheet, not from a tap.
     */
    fun luckyPanelOpened() {
        _uiState.update {
            if (it.luckyPhase != LuckyPhase.IDLE) it else it.copy(
                luckyPhase = LuckyPhase.JOINING,
                luckyJoinOpen = true,
                luckyJoinEndsAt = System.currentTimeMillis() + 60_000L,
                luckyError = null,
            )
        }
    }

    /** 1s ticker from the sheet: closes the join window and the draw. */
    fun luckyTick(nowMillis: Long) {
        val state = _uiState.value
        if (state.luckyPhase == LuckyPhase.JOINING &&
            state.luckyJoinOpen && nowMillis >= state.luckyJoinEndsAt
        ) {
            if (state.luckyJoinedIds.size < 2) {
                _uiState.update {
                    it.copy(
                        luckyPhase = LuckyPhase.IDLE,
                        luckyJoinOpen = false,
                        luckyJoinedIds = emptySet(),
                        luckyNumbers = emptyMap(),
                        luckyError = "Not enough players joined in 60s — game reset.",
                    )
                }
                addSystemMessage("Lucky Number closed — not enough players (local only).")
            } else {
                _uiState.update { it.copy(luckyJoinOpen = false) }
            }
        }
        if (state.luckyPhase == LuckyPhase.DRAWING && nowMillis >= state.luckyDrawEndsAt) {
            resolveLuckyDraw()
        }
    }

    private fun rollLuckyNumber(range: String): Int =
        luckyRangeBounds(range).random()

    /**
     * Join the Lucky Number game locally (10 seats). The wallet is
     * checked BEFORE joining — not enough coins and the join is
     * refused, nothing changes. Coins are NOT cut on join (they are
     * cut immediately AFTER start — never on Agree). Each player gets
     * their number at join time.
     */
    fun luckyJoin(): Boolean {
        val state = _uiState.value
        if (state.luckyPhase != LuckyPhase.JOINING || !state.luckyJoinOpen) {
            _uiState.update { it.copy(luckyError = "Joining is closed for this game.") }
            return false
        }
        if (myUserId in state.luckyJoinedIds) return false
        if (state.luckyJoinedIds.size >= 10) {
            _uiState.update { it.copy(luckyError = "All 10 seats are taken.") }
            return false
        }
        if (state.luckyPrice > 0 && appState.coins.value < state.luckyPrice) {
            _uiState.update {
                it.copy(luckyError = "Not enough coins to join — need ${state.luckyPrice}.")
            }
            return false
        }
        _uiState.update {
            it.copy(
                luckyJoinedIds = it.luckyJoinedIds + myUserId,
                luckyNumbers = it.luckyNumbers + (myUserId to rollLuckyNumber(it.luckyRange)),
                luckyError = null,
            )
        }
        return true
    }

    /** A placeholder guest joins locally (so Start can turn green). */
    fun luckyGuestJoin(guestId: String) {
        _uiState.update {
            if (it.luckyPhase != LuckyPhase.JOINING || !it.luckyJoinOpen ||
                guestId in it.luckyJoinedIds || it.luckyJoinedIds.size >= 10
            ) {
                it
            } else {
                it.copy(
                    luckyJoinedIds = it.luckyJoinedIds + guestId,
                    luckyNumbers = it.luckyNumbers + (guestId to rollLuckyNumber(it.luckyRange)),
                )
            }
        }
    }

    /**
     * Participate AUTO 10: fills the empty seats with local guests up
     * to 10 players at once, so the game can start without waiting.
     */
    fun luckyAutoFill() {
        val state = _uiState.value
        if (state.luckyPhase != LuckyPhase.JOINING || !state.luckyJoinOpen) return
        val guests = (1..10).map { "local-guest-$it" }
            .filter { it !in state.luckyJoinedIds }
        guests.forEach { luckyGuestJoin(it) }
    }

    /**
     * Start the game — only the owner/admin, only with 2+ joined.
     * The wallet is re-checked at start, then coins are cut
     * IMMEDIATELY after start (never on Agree): pot = price x
     * players. The 120s draw window starts.
     */
    fun luckyStart(): Boolean {
        val state = _uiState.value
        if (!isLuckyStarter) {
            _uiState.update { it.copy(luckyError = "Only the room owner or an admin can start.") }
            return false
        }
        if (state.luckyPhase != LuckyPhase.JOINING || state.luckyJoinedIds.size < 2) return false
        if (state.luckyPrice > 0 && myUserId in state.luckyJoinedIds) {
            if (appState.coins.value < state.luckyPrice) {
                _uiState.update {
                    it.copy(luckyError = "Not enough coins to start — need ${state.luckyPrice}.")
                }
                return false
            }
            if (!appState.adjustCoins(-state.luckyPrice.toLong())) {
                _uiState.update { it.copy(luckyError = "Not enough coins to start.") }
                return false
            }
            appState.addTransaction(
                label = "Lucky Number entry (${state.luckyRange})",
                coinsDelta = -state.luckyPrice.toLong(),
                diamondsDelta = 0L,
            )
        }
        val pot = state.luckyPrice.toLong() * state.luckyJoinedIds.size
        _uiState.update {
            it.copy(
                luckyPhase = LuckyPhase.DRAWING,
                luckyJoinOpen = false,
                luckyPot = pot,
                luckyDrawEndsAt = System.currentTimeMillis() + 120_000L,
                luckyError = null,
            )
        }
        addSystemMessage("Lucky Number started — ${state.luckyJoinedIds.size} players, pot $pot (local only).")
        return true
    }

    /** Owner/admin may draw now instead of waiting out the 120s. */
    fun luckyDrawNow() {
        if (_uiState.value.luckyPhase != LuckyPhase.DRAWING) return
        if (!isLuckyStarter) {
            _uiState.update { it.copy(luckyError = "Only the room owner or an admin can draw.") }
            return
        }
        resolveLuckyDraw()
    }

    /**
     * Resolves the draw: highest number wins; a tie re-draws the tied
     * players until one is strictly highest. Winner gets 90% of the
     * pot, the room owner 5%, the company 5%. A win for me credits my
     * wallet at once.
     */
    private fun resolveLuckyDraw() {
        val state = _uiState.value
        if (state.luckyPhase != LuckyPhase.DRAWING || state.luckyNumbers.isEmpty()) return
        val (winnerId, _) = resolveDraw(
            numbers = state.luckyNumbers,
            range = luckyRangeBounds(state.luckyRange),
        )
        val split = luckySplit(state.luckyPot)
        if (winnerId == myUserId && split.winner > 0) {
            appState.adjustCoins(split.winner)
            appState.addTransaction(
                label = "Lucky Number win",
                coinsDelta = split.winner,
                diamondsDelta = 0L,
            )
        }
        val winnerName = luckyPlayerName(winnerId)
        _uiState.update {
            it.copy(
                luckyPhase = LuckyPhase.DONE,
                luckyPayout = LuckyPayout(
                    winnerId = winnerId,
                    winnerAmount = split.winner,
                    ownerAmount = split.roomOwner,
                    companyAmount = split.company,
                ),
                luckyRecords = (
                    listOf(
                        LuckyRecord(
                            winnerName = winnerName,
                            pot = it.luckyPot,
                            winnerAmount = split.winner,
                            timeMillis = System.currentTimeMillis(),
                        ),
                    ) + it.luckyRecords
                    ).take(5),
            )
        }
        addSystemMessage(
            "Lucky Number winner: $winnerName — ${split.winner} coins " +
                "(owner ${split.roomOwner}, company ${split.company}) (local only).",
        )
    }

    /** Reset the Lucky Number game locally (records stay). */
    fun luckyReset() {
        _uiState.update {
            it.copy(
                luckyJoinedIds = emptySet(),
                luckyNumbers = emptyMap(),
                luckyPhase = LuckyPhase.IDLE,
                luckyJoinOpen = false,
                luckyJoinEndsAt = 0L,
                luckyDrawEndsAt = 0L,
                luckyPot = 0L,
                luckyPayout = null,
                luckyError = null,
            )
        }
    }

    // ---- Lucky Pouch / red pocket (local only) ----

    /**
     * Creates a red pocket — the total is cut from my coins at once.
     * Returns false (nothing changes) when the balance is too low.
     */
    fun createPouch(totalCoins: Int, slots: Int): Boolean {
        if (totalCoins <= 0) return false
        if (!appState.adjustCoins(-totalCoins.toLong())) return false
        appState.addTransaction(
            label = "Created red pocket",
            coinsDelta = -totalCoins.toLong(),
            diamondsDelta = 0L,
        )
        _uiState.update {
            it.copy(
                pouchActive = true,
                pouchTotalCoins = totalCoins.coerceAtLeast(0),
                pouchSlots = slots.coerceIn(1, 50),
                pouchClaimed = false,
            )
        }
        return true
    }

    /** Claims my share of the pocket — credited to my coins at once. */
    fun claimPouch() {
        val state = _uiState.value
        if (!state.pouchActive || state.pouchClaimed || state.pouchSlots <= 0) return
        val share = state.pouchTotalCoins / state.pouchSlots
        if (share > 0) {
            appState.adjustCoins(share.toLong())
            appState.addTransaction(
                label = "Claimed red pocket",
                coinsDelta = share.toLong(),
                diamondsDelta = 0L,
            )
        }
        _uiState.update { it.copy(pouchClaimed = true) }
        addSystemMessage("You claimed a red pocket — $share coins (local only).")
    }

    // ---- Rocket launch + reward chest (local only) ----

    fun launchRocket() {
        _uiState.update {
            val level = (it.rocketLevel + 1).coerceAtMost(18)
            it.copy(
                rocketLaunched = true,
                rocketLevel = level,
                rocketChestClaimed = false,
                rocketRecords = (
                    listOf(
                        RocketRecord(level = level, timeMillis = System.currentTimeMillis()),
                    ) + it.rocketRecords
                    ).take(5),
            )
        }
        addSystemMessage("A rocket launched! (local only)")
    }

    /** Claims the reward chest — 1,000 coins credited at once. */
    fun claimRocketChest() {
        val state = _uiState.value
        if (!state.rocketLaunched || state.rocketChestClaimed) return
        appState.adjustCoins(1000L)
        appState.addTransaction(
            label = "Rocket reward chest",
            coinsDelta = 1000L,
            diamondsDelta = 0L,
        )
        _uiState.update { it.copy(rocketChestClaimed = true) }
        addSystemMessage("You claimed the rocket reward chest — 1,000 coins (local only).")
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

/** One BGM song. [uri] is the MediaStore content URI ("" = no audio). */
data class BgmSong(
    val title: String,
    val singer: String,
    val duration: String,
    val uri: String = "",
)

/**
 * Pure stop rule (Flutter BGM OFF rule): the broadcaster, the room owner
 * or a room admin may stop the BGM. Anyone else may not.
 */
fun canStopBgm(isOwner: Boolean, isAdmin: Boolean, isBroadcasting: Boolean): Boolean =
    isOwner || isAdmin || isBroadcasting

/**
 * Room Owner Panel rules (Mr. Wrong, 2026-12-08 — FINAL): delete + ban
 * live ONLY in the Room Owner Panel, and ONLY the room owner may do
 * them, only on their OWN room. A non-owner never even sees the option.
 */

/** True when this user IS the room owner (exact id match). */
fun isRoomOwnerId(myUserId: String, ownerUserId: String): Boolean =
    myUserId == ownerUserId

/** Delete is owner-only. */
fun canDeleteRoom(isOwner: Boolean): Boolean = isOwner

/** Ban is owner-only (never for admins). */
fun canBanUser(isOwner: Boolean): Boolean = isOwner

/** Chat clear is owner-or-admin (Dart rule: owner clears for everyone, admin clear leaves messages visible only to the owner). */
fun canClearChat(isOwner: Boolean, isAdmin: Boolean): Boolean = isOwner || isAdmin

/** Room settings + seat management are owner-or-admin (same gate as chat-clear). */
fun canManageRoom(isOwner: Boolean, isAdmin: Boolean): Boolean = isOwner || isAdmin

/** VIP-only rooms need VIP10+ (Dart rule — same gate as the create-room sheet). */
fun canMakeVipOnly(vipLevel: Int): Boolean = vipLevel >= 10

/** Pure ban add (set semantics — banning twice is a no-op). */
fun banUserIds(banned: Set<String>, userId: String): Set<String> = banned + userId

/** Pure unban remove. */
fun unbanUserIds(banned: Set<String>, userId: String): Set<String> = banned - userId

/** True when the user is on the banned list. */
fun isUserBanned(banned: Set<String>, userId: String): Boolean = userId in banned

/** A banned user cannot sit down / come back into the room. */
fun canSitDown(banned: Set<String>, userId: String): Boolean = userId !in banned
