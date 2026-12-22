package com.vybed.app.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vybed.app.data.api.ApiClient
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.BannerRow
import com.vybed.app.data.api.BannersResponse
import com.vybed.app.data.api.ClaimLuckyPouchResponse
import com.vybed.app.data.api.CreateLuckyPouchResponse
import com.vybed.app.data.api.GiftEventRow
import com.vybed.app.data.api.GiftRankingRow
import com.vybed.app.data.api.GlobalBannersResponse
import com.vybed.app.data.api.JoinRequestRow
import com.vybed.app.data.api.LuckyGameResponse
import com.vybed.app.data.api.LuckyGameState
import com.vybed.app.data.api.LuckyPouchResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.data.api.RocketRewardResponse
import com.vybed.app.data.api.RoomBgm
import com.vybed.app.data.api.RoomBgmResponse
import com.vybed.app.data.api.RoomBlacklistResponse
import com.vybed.app.data.api.RoomControlsResponse
import com.vybed.app.data.api.RoomGiftEventsResponse
import com.vybed.app.data.api.RoomGiftRankingResponse
import com.vybed.app.data.api.RoomJoinModeResponse
import com.vybed.app.data.api.RoomJoinRequestsResponse
import com.vybed.app.data.api.RoomMembersResponse
import com.vybed.app.data.api.RoomMessagesResponse
import com.vybed.app.data.api.RoomSettingsResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.normalizeOwnerId
import com.vybed.app.ui.games.luckyRangeBounds
import com.vybed.app.ui.games.luckySplit
import com.vybed.app.ui.games.resolveDraw
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.gifts.decodeGiftCatalogCache
import com.vybed.app.ui.gifts.encodeGiftCatalogCache
import com.vybed.app.ui.gifts.giftById
import com.vybed.app.ui.gifts.mergeServerGifts
import com.vybed.app.ui.gifts.toGiftItem
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.withOwnerId
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.store.StoreCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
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

/** How long one jeevant big-gift show stays on screen. */
internal const val JEEVANT_SHOW_VISIBLE_MS: Long = 3_400L

/** How long a counting strip stays after its run's last tap. */
internal const val JEEVANT_STRIP_VISIBLE_MS: Long = 6_000L

/** Gift-events poll cadence while the room is open. */
internal const val GIFT_EVENTS_POLL_MS: Long = 2_500L

/** Disk-cache key for the merged server gift catalog. */
private const val GIFT_CATALOG_CACHE_KEY = "gift_catalog_cache_v1"

/**
 * Room screen ViewModel. Server state (members, seats, chat,
 * banners, BGM metadata) syncs through [BackendApi] when attached;
 * gifts are server truth (jeevant, 2026-12-18): server catalog,
 * optimistic send + server confirm/rollback, other users' gift
 * events polled live, Lucky win only from the server. Local-only
 * pieces remain where no server route exists yet (Basic Tools
 * toggles, charm counter, Lucky Number/Pouch, rocket chest,
 * backpack consume) — each labelled where it lives.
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
    /** Image key for a photo message (Flutter `_sendRoomImage`); null = text only. */
    val imageKey: String? = null,
    /** Sender's user id (null for system/placeholder lines) — drives owner/admin tags. */
    val senderId: String? = null,
    /** Owner welcome row (Flutter `_applyWelcomeOwner`); shown with the owner's DP. */
    val isWelcomeOwner: Boolean = false,
    /** Sender's equipped chat-bubble id / asset key (server row); null = plain bubble. */
    val bubbleId: String? = null,
    val bubbleAssetKey: String? = null,
    /** Sender DP key (server row) — GIF DP shows beside the name. */
    val avatarKey: String? = null,
    /** Sender VIP level (server row) — VIP tag beside the name. */
    val vipLevel: Int = 0,
    /**
     * Jeevant gift/win card (server gift event) — when set, the chat
     * renders the gradient card instead of a text bubble, and a
     * combo updates THIS row in place (same key), never spam.
     */
    val giftCard: JeevantChatCard? = null,
)

/** One block-effects toggle kind (Basic Tools -> Block effects). */
enum class BlockEffectKind { GIFT, FRAME, ENTRY, VEHICLE }

/** A seat reaction: an emoji (3s) or a panda emote (5s) on a seat. */
data class SeatReaction(
    val emoji: String,
    val isPanda: Boolean,
    val messageId: String,
)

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
    /** Automatic 4-digit room password — sirf room owner ko, dusre ko null. */
    val roomPassword: String? = null,
    /** Owner lock popup: true = locked, false = unlocked, null = hidden (2 sec). */
    val lockPopupLocked: Boolean? = null,
    /** Dusre user ke liye 4-digit entry dialog dikhana hai ya nahi. */
    val needRoomPassword: Boolean = false,
    val roomPasswordError: Boolean = false,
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
    /**
     * Timed kicks (2hrs / 24hrs / 7days): user id -> kick expiry
     * (epoch millis). Local only, this room session — same posture
     * as [bannedUserIds]: the server kick (`removeRoomMember`,
     * ban = false) removes the member row, and while the kick is
     * unexpired [tryTakeSeat] / [sitDown] refuse and the members
     * refresh never re-seats the user ([filterKickedSeats]).
     */
    val timedKickedUntilMillis: Map<String, Long> = emptyMap(),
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
    // ---- Batch 1a: server-synced state (BackendApi, optional) ----
    // All default to the local-only values above, so existing callers
    // (and tests) that build RoomUiState are unaffected. When a
    // BackendApi is attached, refreshRoom() fills these from the
    // server; a null/error response leaves them at last-known values.
    /** True while a server refresh is in flight. */
    val isLoading: Boolean = false,
    /** Small friendly server-error text (via [mapServerError]), or null. */
    val serverError: String? = null,
    /** Room gift ranking (server), newest refresh wins. */
    val giftRanking: List<GiftRankingRow> = emptyList(),
    /** How many server gift events have been applied as chat lines. */
    val giftEventsSeen: Int = 0,
    /** Active + global banners from the server (Batch 2 renders them). */
    val serverBanners: List<BannerRow> = emptyList(),
    /** Pending join-approval requests (server). */
    val joinRequests: List<JoinRequestRow> = emptyList(),
    /** Room now-playing BGM metadata (null = stopped / unknown). */
    val roomBgm: RoomBgm? = null,
    /** Server Lucky game id, when a server game is active. */
    val luckyGameId: String? = null,
    /** Rocket reward claimable / reached (server status). */
    val rocketCanClaim: Boolean = false,
    val rocketRewardReached: Boolean = false,
    /** Users chat-banned in this room (server members + local bans). */
    val chatBannedUserIds: Set<String> = emptySet(),
    /** Room mic mode from the server ("free" / "apply"). */
    val micMode: String = "free",
    /** Seat index of an incoming seat invite for me, if any. */
    val incomingSeatInviteSeat: Int? = null,
    /** Display names from the server member list (id -> name). */
    val memberNames: Map<String, String> = emptyMap(),
    /** Lifetime gift coins sent in this room (drives the room level). */
    val giftLifetimeTotal: Long = 0L,
    /** After a chat clear the welcome-owner row must not come back (Flutter). */
    val welcomeSuppressed: Boolean = false,
    /** VIP level per seated user (server members `active_vip_level`) — speaking ring ka rang (VIP16+ gold). */
    val vipLevelByUserId: Map<String, Int> = emptyMap(),
    /** Equipped cosmetics + DP per member (server member row) — frame / bubble / entry / vehicle. */
    val memberCosmetics: Map<String, MemberCosmetics> = emptyMap(),
    /**
     * Epoch millis of my last LOCAL unmute (0 = never). Members poll
     * me purana `mic_muted=1` aa jaye to 10 second tak wo meri seat
     * ko auto-mute nahi karega ([mutedIdsWithUnmuteGrace]) — server
     * sync usi waqt bhej diya jata hai, grace sirf stale poll ke
     * liye hai.
     */
    val lastLocalUnmuteAtMillis: Long = 0L,
    /** Asli seat number per seated user (server seat_index / optimistic tap). */
    val seatIndexByUserId: Map<String, Int> = emptyMap(),
    /** Meri optimistic seat ka time — stale refresh meri seat nahi khayega. */
    val mySeatTakenAtMillis: Long = 0L,
    /** True from song select/play until stop/end — chhote panel ke liye. */
    val bgmActive: Boolean = false,
)

/** One member's equipped look from the server member row. */
data class MemberCosmetics(
    val vipLevel: Int = 0,
    val avatarKey: String? = null,
    val frameId: String? = null,
    val frameAssetKey: String? = null,
    val vehicleId: String? = null,
    val entryId: String? = null,
    val bubbleId: String? = null,
    /** Server entry/vehicle video keys (member row) — dusre user ka video. */
    val vehicleVideoKey: String? = null,
    val entryVideoKey: String? = null,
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
 * Pure state transition for one optimistic gift send: combo +1 per
 * copy, last gift name, charm counter, lifetime total. NO chat
 * line here — the jeevant chat card (upserted by
 * [withJeevantChatCard]) is the chat record, and it only ever
 * carries server-confirmed values. Pure so the rapid-send rule is
 * unit-testable: two back-to-back calls must already show combo 2.
 */
internal fun RoomUiState.withGiftSendApplied(
    gift: GiftItem,
    recipientNames: List<String>,
    copies: Int = 1,
): RoomUiState {
    val count = recipientNames.size
    val copiesEach = copies.coerceAtLeast(1)
    val totalCopies = copiesEach * count
    val counter = if (counterEnabled) counterValue + totalCopies else counterValue
    return copy(
        giftCombo = giftCombo + copiesEach,
        lastGiftName = gift.name,
        counterValue = counter,
        giftLifetimeTotal = giftLifetimeTotal + gift.coinCost * totalCopies,
    )
}

/**
 * Pure rollback of [withGiftSendApplied] when the server refuses
 * the send: combo/counter/lifetime go back exactly, never below
 * zero. The optimistic show/strip/card are removed by the caller.
 */
internal fun RoomUiState.withGiftSendRolledBack(
    gift: GiftItem,
    recipientCount: Int,
    copies: Int = 1,
): RoomUiState {
    val copiesEach = copies.coerceAtLeast(1)
    val totalCopies = copiesEach * recipientCount.coerceAtLeast(0)
    return copy(
        giftCombo = (giftCombo - copiesEach).coerceAtLeast(0),
        counterValue = if (counterEnabled) {
            (counterValue - totalCopies).coerceAtLeast(0)
        } else {
            counterValue
        },
        giftLifetimeTotal = (giftLifetimeTotal - gift.coinCost * totalCopies)
            .coerceAtLeast(0L),
    )
}

/**
 * Pure jeevant chat-card upsert: the same sender+receiver+gift run
 * updates its ONE card row in place (xN/coins grow, Highest/Pro
 * only turn on); a new run appends one card. The row keeps its id
 * and position, so the chat never spams a line per tap and the
 * list never re-lays out.
 */
internal fun RoomUiState.withJeevantChatCard(card: JeevantChatCard): RoomUiState {
    val existing = messages.indexOfFirst { it.giftCard?.key == card.key }
    if (existing < 0) {
        return copy(
            messages = messages + LocalChatMessage(
                senderName = card.senderName,
                text = "",
                isSystem = false,
                senderId = card.senderId.takeIf { it.isNotBlank() },
                giftCard = card,
            ),
        )
    }
    val old = messages[existing]
    val oldCard = old.giftCard ?: card
    val merged = card.copy(
        isHighest = oldCard.isHighest || card.isHighest,
        isPro = oldCard.isPro || card.isPro,
    )
    return copy(
        messages = messages.toMutableList().also {
            it[existing] = old.copy(giftCard = merged)
        },
    )
}

/** Pure chat-card removal (optimistic send rolled back). */
internal fun RoomUiState.withJeevantChatCardRemoved(key: String): RoomUiState =
    copy(messages = messages.filterNot { it.giftCard?.key == key })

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
        vipLevelByUserId = vipLevelByUserId.mapKeys { (id, _) ->
            if (id in oldUserIds) newUserId else id
        },
        memberCosmetics = memberCosmetics.mapKeys { (id, _) ->
            if (id in oldUserIds) newUserId else id
        },
    )
}

/**
 * Pure welcome-owner transition (Flutter `_applyWelcomeOwner`,
 * `room_screen.dart:647`): the welcome message goes by the ROOM
 * OWNER's name. Idempotent — a matching row is left alone. After a
 * chat clear (`welcomeSuppressed`) the row never comes back. The
 * existing owner greeting line becomes the canonical row (same
 * position, no duplicate); otherwise the row is inserted first.
 */
internal fun RoomUiState.withWelcomeOwnerApplied(ownerName: String, ownerId: String = ""): RoomUiState {
    if (welcomeSuppressed) return this
    if (messages.any { it.isWelcomeOwner }) return this
    val ownerRow = LocalChatMessage(
        senderName = ownerName,
        text = "Welcome to the room",
        senderId = ownerId.ifBlank { null },
        isWelcomeOwner = true,
    )
    val ownerIndex = messages.indexOfFirst { !it.isSystem && it.senderName == ownerName }
    val newMessages = if (ownerIndex >= 0) {
        messages.toMutableList().also { it[ownerIndex] = ownerRow }
    } else {
        listOf(ownerRow) + messages
    }
    return copy(messages = newMessages)
}

/** Pure gift-announcement chat line (Flutter `_isRoomGiftAnnouncement`). */
internal fun RoomUiState.withGiftAnnouncement(
    senderName: String,
    giftName: String,
    receiverName: String,
): RoomUiState = copy(
    messages = messages + LocalChatMessage(
        senderName = "",
        text = "$senderName sent $giftName to $receiverName",
        isSystem = true,
    ),
)

/** Pure chat-message delete (drops the message with [id]). */
internal fun RoomUiState.withChatMessageDeleted(id: Long): RoomUiState =
    copy(messages = messages.filter { it.id != id })

/**
 * Pure seat-reaction show: sets [reaction] on [userId]'s seat
 * (a panda replaces any text emoji there); a re-delivery of the
 * same message id is a no-op.
 */
internal fun Map<String, SeatReaction>.withReactionShown(
    userId: String,
    reaction: SeatReaction,
): Map<String, SeatReaction> {
    if (this[userId]?.messageId == reaction.messageId) return this
    return this + (userId to reaction)
}

/** Pure seat-reaction clear — only when [messageId] still matches. */
internal fun Map<String, SeatReaction>.withReactionCleared(
    userId: String,
    messageId: String,
): Map<String, SeatReaction> {
    if (this[userId]?.messageId != messageId) return this
    return this - userId
}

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
 * [userId] lets the room hide the effect when the entrant is on my
 * blocklist (Global Block gap d) — null for legacy local calls.
 */
data class EntryEffect(
    val userName: String,
    val vehicleEmoji: String,
    val id: Long,
    val userId: String? = null,
    /** Entrant VIP level 1-18 (0 = equipped entry/vehicle only). */
    val vipLevel: Int = 0,
    /** VIP16-18: full-screen entry; below that the lower part only. */
    val fullScreen: Boolean = false,
    /** Server entry video key (VIP5-18 vehicle MP4 / equipped video). */
    val videoKey: String = "",
    /** Server entry banner key (VIP1-18) — video na ho to banner. */
    val bannerKey: String = "",
)

/**
 * Pure entry-glyph rule: equipped entry item first, then equipped
 * vehicle, then the VIP level's own entry animal (VIP1-18 all show).
 * "" = no entry effect (VIP0 with nothing equipped).
 */
internal fun entryEmojiFor(
    entryId: String?,
    vehicleId: String?,
    vipLevel: Int,
): String =
    StoreCatalog.itemById(entryId.orEmpty())?.emoji?.takeIf { it.isNotBlank() }
        ?: StoreCatalog.itemById(vehicleId.orEmpty())?.emoji?.takeIf { it.isNotBlank() }
        ?: VipCatalog.entryEmojiForVipLevel(vipLevel)

/**
 * Pure entry-video rule: server equipped entry video first, then
 * equipped vehicle video, then the VIP level's own vehicle video
 * (VIP5-18). "" = no video (VIP1-4 banner only / VIP0).
 */
internal fun entryVideoKeyFor(
    entryVideoKey: String?,
    vehicleVideoKey: String?,
    vipLevel: Int,
): String =
    entryVideoKey?.trim()?.takeIf { it.isNotBlank() }
        ?: vehicleVideoKey?.trim()?.takeIf { it.isNotBlank() }
        ?: VipCatalog.entryVideoKeyForVipLevel(vipLevel)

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
    /**
     * Optional server client (Batch 1a wiring contract). Default
     * `null` = disconnected: every method below behaves EXACTLY as
     * before — local-only, no coroutine, no server call. A future
     * connect step passes a real [BackendApi]; the ViewModel then
     * ALSO fires the matching server call after the local apply.
     * NOTHING in the app constructs a client yet — no live token,
     * no live socket, no server call happens while this stays null.
     */
    private val backendApi: BackendApi? = null,
) : ViewModel() {

    /** True when a server client is attached (connect-time only). */
    val isServerConnected: Boolean get() = backendApi != null

    // ---- Room entry gate (Mr. Wrong, 2026-12-21) ----
    // Dusre room me entry SAFAL hone par hi pehla (minimized) room
    // exit hoga — seat/presence/voice/circle sab. Entry safal ka
    // matlab: lock check pass (ya room unlocked/owner) AUR backend
    // joinRoom ok — join hi password + blacklist/block + kick ka
    // asal server gate hai. Galat password / block / kick par entry
    // confirm nahi hoti, pehla room bilkul safe rehta hai.
    // Disconnected (backendApi null) me local entry turant confirm.
    private val _entryConfirmed = MutableStateFlow(backendApi == null)
    val entryConfirmed: StateFlow<Boolean> = _entryConfirmed.asStateFlow()

    /** Entry mana hone ka server error code, ya null. */
    private val _entryDenied = MutableStateFlow<String?>(null)
    val entryDenied: StateFlow<String?> = _entryDenied.asStateFlow()

    private var entryJoinInFlight = false
    private var entryBegunOnce = false

    /**
     * Room screen khulne par entry shuru karo. [resume] = wahi
     * minimized room wapas khula hai (entry pehle se confirm, seat/
     * voice jaisi thi waisi) — dobara join nahi. Fresh entry par
     * purani confirm state saaf karke lock + join check chalega;
     * dobara entry par meri purani local seat bhi saaf (server par
     * seat exit ke samay chhut chuki hoti hai) aur room refresh.
     */
    fun beginEntry(resume: Boolean) {
        if (resume && _entryConfirmed.value) {
            _entryDenied.value = null
            return
        }
        val first = !entryBegunOnce
        entryBegunOnce = true
        _entryConfirmed.value = backendApi == null
        _entryDenied.value = null
        entryJoinInFlight = false
        if (!resume && !first) {
            _uiState.update {
                it.copy(
                    seatedUserIds = it.seatedUserIds - myUserId,
                    seatIndexByUserId = it.seatIndexByUserId - myUserId,
                    mySeatTakenAtMillis = 0L,
                    needRoomPassword = false,
                    roomPasswordError = false,
                )
            }
            refreshRoom()
        }
        refreshRoomLock()
    }

    /**
     * Backend join — entry ka asal confirm point. Password codes
     * par entry dialog wapas; baaki har fail (block/kick/vip/
     * transport) par entry denied, pehla room safe. Transport
     * fail (null) par ek retry, taaki ek hiccup entry na roke.
     */
    private suspend fun confirmEntryJoin(api: BackendApi, password: String?) {
        if (_entryConfirmed.value || entryJoinInFlight) return
        entryJoinInFlight = true
        try {
            var result = api.joinRoom(room.id, myUserId, myDisplayName, password)
            if (result == null) {
                delay(800L)
                result = api.joinRoom(room.id, myUserId, myDisplayName, password)
            }
            when (entryJoinOutcome(result?.ok == true, result?.error)) {
                EntryJoinOutcome.CONFIRMED -> {
                    _entryDenied.value = null
                    _entryConfirmed.value = true
                }
                EntryJoinOutcome.PASSWORD -> _uiState.update {
                    it.copy(
                        needRoomPassword = true,
                        roomPasswordError = password != null,
                    )
                }
                EntryJoinOutcome.DENIED ->
                    _entryDenied.value = result?.error ?: "entry_failed"
            }
        } finally {
            entryJoinInFlight = false
        }
    }

    /** Cursor for the server gift-events poll (`after` = events seen). */
    private var giftEventsAfter = 0

    /** Guard so a Lucky draw deadline / Draw-now tap fires ONE server draw. */
    private var luckyDrawRequested = false

    /**
     * Clears the small server-error state (the UI shows it once as a
     * snackbar, then calls this).
     */
    fun dismissServerError() {
        _uiState.update { it.copy(serverError = null) }
    }

    /** Records a server failure as friendly text — never raw JSON/codes. */
    private fun setServerError(raw: String?) {
        _uiState.update { it.copy(serverError = mapServerError(raw)) }
    }

    /**
     * Runs [block] with the server client, if one is attached.
     * Disconnected it does nothing at all — the local apply that ran
     * before it is the whole behaviour. Transport throws are caught
     * and become the generic error (never a crash).
     */
    private fun launchServer(block: suspend (BackendApi) -> Unit) {
        val api = backendApi ?: return
        viewModelScope.launch {
            try {
                block(api)
            } catch (_: Exception) {
                setServerError(null)
            }
        }
    }

    /**
     * Runs one [BackendApi] action ([syncRoomCall]-style, returning a
     * [RoomCallResult]) and, on failure only, runs [onFailure] (e.g.
     * revert the optimistic local apply) and shows the mapped error.
     * Disconnected this launches nothing — local behaviour unchanged.
     */
    private fun launchServerCall(
        onFailure: (() -> Unit)? = null,
        call: suspend (BackendApi) -> RoomCallResult,
    ) {
        launchServer { api ->
            val result = try {
                call(api)
            } catch (_: Exception) {
                RoomCallResult.Failed(null)
            }
            if (result is RoomCallResult.Failed) {
                onFailure?.invoke()
                setServerError(result.error)
            }
        }
    }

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

    /** Meri apni DP key (turant seat DP ke liye, server poll ka wait nahi). */
    val myAvatarKey: String? get() = appState.avatarKey.value?.takeIf { it.isNotBlank() }

    /** Coin balance (local demo balance — see AppState). */
    val coins: StateFlow<Long> = appState.coins

    // ---- Jeevant gift shows (server truth, 2026-12-18) ----
    //
    // Big gift shows run in PARALLEL (never a queue, never one slot
    // cutting another off): my optimistic show on tap, the server
    // response confirming it in place, and every other user's
    // server gift event beside it. Counting strips accumulate per
    // sender+receiver+gift run. Exactly-once: every server event id
    // and every send idempotency key passes [giftGate] once — a
    // re-delivery (response + poll) can never show or count twice.

    private val _jeevantShows = MutableStateFlow<List<JeevantGiftShow>>(emptyList())
    /** Parallel big-gift shows on screen right now. */
    val jeevantShows: StateFlow<List<JeevantGiftShow>> = _jeevantShows.asStateFlow()

    private val _jeevantStrips = MutableStateFlow<List<JeevantGiftShow>>(emptyList())
    /** Counting-strip runs (xN accumulating), newest last. */
    val jeevantStrips: StateFlow<List<JeevantGiftShow>> = _jeevantStrips.asStateFlow()

    /** Exactly-once gate for gift shows (event ids + idempotency keys). */
    private val giftGate = JeevantExactlyOnceGate()

    /** Strip expiry generations: a fresh tap extends its run's life. */
    private val stripGenerations = mutableMapOf<String, Long>()

    /** Biggest server win seen this room session (Highest tag). */
    private var sessionHighestWinCoins = 0L

    /** First gift-events load is history: baseline only, no shows. */
    private var giftEventsBaselineDone = false

    /**
     * Server gift catalog (merged over the bundled list), null until
     * the disk cache or the server answers. The gift panel passes
     * this as `remoteGifts`; null = bundled list, honestly labelled.
     */
    private val _serverGifts = MutableStateFlow<List<GiftItem>?>(null)
    val serverGifts: StateFlow<List<GiftItem>?> = _serverGifts.asStateFlow()

    /** True when the server catalog fetch failed (panel shows the note). */
    private val _giftCatalogLoadFailed = MutableStateFlow(false)
    val giftCatalogLoadFailed: StateFlow<Boolean> =
        _giftCatalogLoadFailed.asStateFlow()

    private var giftCatalogRequested = false

    /**
     * Loads the server gift catalog once per room: disk cache first
     * (box opens instantly with real server gifts), then a fresh
     * `GET /api/gifts/catalog` replaces it and re-caches. A failed
     * fetch keeps the cache/bundled list and flags the note — the
     * box never goes empty. Disconnected: bundled list only.
     */
    fun loadServerGiftCatalog() {
        if (giftCatalogRequested) return
        giftCatalogRequested = true
        val prefs = appState.appContext
            .getSharedPreferences("vybed_local", android.content.Context.MODE_PRIVATE)
        val cached = decodeGiftCatalogCache(prefs.getString(GIFT_CATALOG_CACHE_KEY, null))
        if (cached.isNotEmpty()) {
            _serverGifts.value = mergeServerGifts(cached)
        }
        val api = backendApi ?: return
        viewModelScope.launch {
            val response = try {
                api.giftCatalog(myUserId)
            } catch (_: Exception) {
                null
            }
            val rows = response?.takeIf { it.ok }?.gifts.orEmpty()
            if (rows.isEmpty()) {
                if (_serverGifts.value == null) _giftCatalogLoadFailed.value = true
                return@launch
            }
            val merged = mergeServerGifts(rows.map { it.toGiftItem() })
            _serverGifts.value = merged
            _giftCatalogLoadFailed.value = false
            prefs.edit()
                .putString(GIFT_CATALOG_CACHE_KEY, encodeGiftCatalogCache(merged))
                .apply()
        }
    }

    /** Gift by id: server catalog first, bundled list second. */
    private fun resolveGift(giftId: String): GiftItem? =
        _serverGifts.value?.firstOrNull { it.id == giftId } ?: giftById(giftId)

    /**
     * Puts one show on screen (parallel) + its counting strip +
     * chat card, and arms its auto-clear. Blocked gift effects hide
     * the big show/rain only — strip and card still record the gift.
     * [accumulateStrip] false = replace the run (server confirm of
     * an optimistic show: the count was already stripped on tap).
     */
    private fun publishJeevantShow(
        show: JeevantGiftShow,
        accumulateStrip: Boolean = true,
    ) {
        if (!_uiState.value.blockGiftEffects) {
            _jeevantShows.value = addJeevantShowParallel(
                _jeevantShows.value, show, maxParallel = 24,
            )
            launchShowTimeout(show)
        }
        _jeevantStrips.value = if (accumulateStrip) {
            accumulateJeevantStrip(_jeevantStrips.value, show, maxStrips = 24)
        } else {
            val existing = _jeevantStrips.value
                .firstOrNull { it.runKey == show.runKey }
            if (existing == null) {
                accumulateJeevantStrip(_jeevantStrips.value, show, maxStrips = 24)
            } else {
                // Confirm in place: keep the accumulated count, take
                // the server's multiplier/win/received for this send.
                val confirmed = existing.copy(
                    multiplier = show.multiplier,
                    winCoins = existing.winCoins + show.winCoins,
                    receivedCoins = existing.receivedCoins,
                    isHighest = existing.isHighest || show.isHighest,
                    isPro = existing.isPro || show.isPro,
                    optimistic = false,
                )
                _jeevantStrips.value.filterNot { it.runKey == show.runKey } + confirmed
            }
        }
        launchStripTimeout(show.runKey)
        val strip = _jeevantStrips.value.firstOrNull { it.runKey == show.runKey }
        if (strip != null) {
            _uiState.update { it.withJeevantChatCard(jeevantChatCardFromShow(strip)) }
        }
    }

    /** Removes one show/strip/card (server refused the send). */
    private fun removeJeevantShow(show: JeevantGiftShow) {
        _jeevantShows.value = removeJeevantShow(_jeevantShows.value, show.id)
        val strip = _jeevantStrips.value.firstOrNull { it.runKey == show.runKey }
        if (strip != null && strip.count <= show.count) {
            _jeevantStrips.value = removeJeevantStrip(_jeevantStrips.value, show.runKey)
            _uiState.update { it.withJeevantChatCardRemoved(show.runKey) }
        } else if (strip != null) {
            val reduced = strip.copy(
                count = strip.count - show.count,
                receivedCoins = (strip.receivedCoins - show.receivedCoins)
                    .coerceAtLeast(0L),
            )
            _jeevantStrips.value =
                _jeevantStrips.value.filterNot { it.runKey == show.runKey } + reduced
            _uiState.update {
                it.withJeevantChatCard(jeevantChatCardFromShow(reduced))
            }
        }
    }

    /** Big show auto-clear (~3.4s); a confirmed show re-arms it. */
    private fun launchShowTimeout(show: JeevantGiftShow) {
        val showId = show.id
        viewModelScope.launch {
            delay(
                if (isGoldenTeaCupSingle(show.gift.id, show.count)) {
                    GOLDEN_TEA_CUP_VISIBLE_MS
                } else {
                    JEEVANT_SHOW_VISIBLE_MS
                },
            )
            // Only clear if this exact show is still the optimistic/
            // confirmed one on screen — a newer show has its own id.
            _jeevantShows.value = removeJeevantShow(_jeevantShows.value, showId)
        }
    }

    /** Strip auto-clear 6s after the run's last update. */
    private fun launchStripTimeout(runKey: String) {
        val generation = (stripGenerations[runKey] ?: 0L) + 1L
        stripGenerations[runKey] = generation
        viewModelScope.launch {
            delay(JEEVANT_STRIP_VISIBLE_MS)
            if (stripGenerations[runKey] == generation) {
                _jeevantStrips.value = removeJeevantStrip(_jeevantStrips.value, runKey)
            }
        }
    }

    /**
     * Highest tag: this win is the biggest SERVER win seen in this
     * room session. (Room-wide all-time highest needs the server
     * hisab — until that lands, only wins actually seen here can
     * earn the tag; nothing is guessed.)
     */
    private fun markHighestIfBiggest(show: JeevantGiftShow): JeevantGiftShow {
        if (show.winCoins <= 0L) return show
        val isHighest = show.winCoins > sessionHighestWinCoins
        if (isHighest) sessionHighestWinCoins = show.winCoins
        return if (isHighest) show.copy(isHighest = true) else show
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
    private val entryQueue = ArrayDeque<EntryEffect>()

    fun showEntryEffect(
        userName: String,
        vehicleEmoji: String,
        userId: String? = null,
        vipLevel: Int = 0,
        fullScreen: Boolean = VipCatalog.entryFullScreenForVipLevel(vipLevel),
        videoKey: String = entryVideoKeyFor(null, null, vipLevel),
        bannerKey: String = VipCatalog.entryBannerKeyForVipLevel(vipLevel),
    ) {
        if (vehicleEmoji.isBlank() && videoKey.isBlank() && bannerKey.isBlank()) return
        val state = _uiState.value
        if (state.blockEntryEffects || state.blockVehicleEffects) return
        val effect = EntryEffect(
            userName = userName,
            vehicleEmoji = vehicleEmoji,
            id = GiftEffectIds.next(),
            userId = userId,
            vipLevel = vipLevel,
            fullScreen = fullScreen,
            videoKey = videoKey,
            bannerKey = bannerKey,
        )
        // One at a time: a second arrival queues, never overwrites.
        if (_lastEntryEffect.value == null) _lastEntryEffect.value = effect
        else entryQueue.addLast(effect)
    }

    /** Clears the current entry effect; the next queued arrival shows. */
    fun clearEntryEffect() {
        _lastEntryEffect.value = entryQueue.removeFirstOrNull()
    }

    // ---- Lucky display state (server wins only) ----
    //
    // No local roll, no claim: the win arrives in the send response
    // / gift event and the server credits the wallet itself. The UI
    // renders the jeevant show/strip/orb + this top banner.

    private val _luckyBanner = MutableStateFlow<LuckyBanner?>(null)

    /** This month's top gifter in the room — set at connect-time from the room gift ranking endpoint (Batch 4); null until then, so nothing renders locally. Rendered via [monthTopGifterInRoom] (only while they are seated). */
    private val _monthTopGifter = MutableStateFlow<MonthTopGifter?>(null)
    val monthTopGifter: StateFlow<MonthTopGifter?> = _monthTopGifter.asStateFlow()

    /** Connect-time setter for [monthTopGifter] (Batch 4 wiring). */
    fun setMonthTopGifter(top: MonthTopGifter?) {
        _monthTopGifter.value = top
    }
    /** The big-win top banner, if one is showing. */
    val luckyBanner: StateFlow<LuckyBanner?> = _luckyBanner.asStateFlow()

    private val _luckyPrizePool = MutableStateFlow(0L)
    /**
     * Prize pool display: 10% of every SERVER-CONFIRMED Lucky spend
     * in this session joins it. (A server pool total endpoint does
     * not exist yet — this never credits anyone, it only displays.)
     */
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

    /** Hides the top Lucky banner (auto-dismissed by the UI after a few seconds). */
    fun dismissLuckyBanner() {
        _luckyBanner.value = null
    }

    /** Backstop for the gift ribbon: clears after the 2s-hold animation. */
    private fun launchRibbonTimeout() {
        viewModelScope.launch {
            delay(GIFT_RIBBON_VISIBLE_MS)
            GiftRibbonBroadcast.dismiss()
        }
    }

    /**
     * One server-confirmed Lucky win (mine or another user's):
     * prize pool, packages banner and — on a big win — the top
     * banner broadcast. [comboCount]/[comboTotalValue] are the
     * counting strip's accumulated run, per the banner rule.
     */
    private fun onServerLuckyWin(
        show: JeevantGiftShow,
        senderVipLevel: Int,
    ) {
        if (!show.isLucky || show.winCoins <= 0L) return
        _luckyPrizePool.value +=
            poolContributionFor(show.unitCoinCost * show.count.toLong())
        hasLuckyWinThisSession = true
        _luckyPackagesActive.value =
            isLuckyPackagesActive(_luckyPrizePool.value, hasLuckyWinThisSession)
        val strip = _jeevantStrips.value.firstOrNull { it.runKey == show.runKey }
        val comboCount = strip?.count ?: show.count
        val comboTotalValue = show.gift.coinCost * comboCount.toLong()
        if (shouldShowLuckyBanner(show.multiplier, comboTotalValue, comboCount)) {
            val banner = LuckyBanner(
                winnerName = show.senderName,
                winnerLevel = senderVipLevel,
                giftName = show.gift.name,
                winCoins = show.winCoins,
                multiplier = show.multiplier,
            )
            _luckyBanner.value = banner
            LuckyWinBroadcast.publish(banner)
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
        // Seat/room chhod chuka recipient har touch par drop,
        // baki sab par gift chalti rahe (2026-12-20 final bar).
        val ids = comboRecipientsStillSeated(
            lastSentRecipientIds, _uiState.value.seatedUserIds,
        )
        if (ids.isEmpty()) return false
        return sendGiftToRecipients(gift, ids, deferToComboQueue = true)
    }

    // ---- Combo-button server queue (count-batch) ----
    // Har touch ka gift/counting/coin-cut turant screen par hota
    // hai; server par touch count-batch me jate hain (max
    // COMBO_BATCH_MAX_TOUCHES touch = har ID ko ek send count xN),
    // batch serial chalte hain. Select All par har touch ke alag
    // send se gift gir jate the — batch se debit/diamonds exact.

    private class ComboPendingBatch(
        val gift: GiftItem,
        val recipientIds: List<String>,
        var touches: Int = 0,
        val shows: MutableList<JeevantGiftShow> = mutableListOf(),
    )

    private var comboPending: ComboPendingBatch? = null
    private var comboFlushJob: Job? = null
    private var comboFlushing = false

    private fun enqueueComboTouch(
        gift: GiftItem,
        recipientIds: List<String>,
        shows: List<JeevantGiftShow>,
    ) {
        var pending = comboPending
        if (pending == null || pending.gift.id != gift.id ||
            pending.recipientIds != recipientIds
        ) {
            // Gift/recipient badla: purana batch pehle bhejo.
            if (pending != null && pending.touches > 0) {
                val old = pending
                comboPending = null
                viewModelScope.launch { flushComboBatch(old) }
            }
            pending = ComboPendingBatch(gift, recipientIds)
            comboPending = pending
        }
        pending.touches += 1
        pending.shows.addAll(shows)
        if (comboBatchReady(pending.touches)) {
            flushComboPendingNow()
        } else if (!comboFlushing && comboFlushJob?.isActive != true) {
            comboFlushJob = viewModelScope.launch {
                delay(COMBO_BATCH_WINDOW_MS)
                flushComboPendingNow()
            }
        }
    }

    private fun flushComboPendingNow() {
        if (comboFlushing) return
        val pending = comboPending ?: return
        if (pending.touches <= 0) return
        comboPending = null
        comboFlushJob?.cancel()
        comboFlushJob = null
        viewModelScope.launch { flushComboBatch(pending) }
    }

    private suspend fun flushComboBatch(batch: ComboPendingBatch) {
        comboFlushing = true
        try {
            sendComboBatchToServer(batch)
        } finally {
            comboFlushing = false
            // Flush ke dauran jama touch turant agle batch me.
            val next = comboPending
            if (next != null && next.touches > 0 &&
                (comboBatchReady(next.touches) ||
                    comboFlushJob?.isActive != true)
            ) {
                flushComboPendingNow()
            }
        }
    }

    private suspend fun sendComboBatchToServer(batch: ComboPendingBatch) {
        val gift = batch.gift
        val touches = batch.touches
        // Batch bhejne se pehle bhi seat/room chhodne wala drop:
        // uska hissa refund + strip/card wapas, baki exact jayega.
        val ids = comboRecipientsStillSeated(
            batch.recipientIds, _uiState.value.seatedUserIds,
        )
        val dropped = batch.recipientIds.filter { it !in ids }
        if (dropped.isNotEmpty()) {
            batch.shows.filter { it.receiverId in dropped }
                .forEach { removeJeevantShow(it) }
            appState.adjustCoins(
                gift.coinCost * touches.toLong() * dropped.size,
            )
            _uiState.update {
                it.withGiftSendRolledBack(gift, dropped.size, touches)
            }
        }
        if (ids.isEmpty()) return
        val api = backendApi
        if (api == null) {
            batch.shows.filter { it.receiverId in ids }
                .forEach { removeJeevantShow(it) }
            appState.adjustCoins(
                gift.coinCost * touches.toLong() * ids.size,
            )
            _uiState.update {
                it.withGiftSendRolledBack(gift, ids.size, touches)
            }
            setServerError("gifts_disabled")
            return
        }
        val results = ids.map { receiverId ->
            coroutineScope {
                async {
                    val response = try {
                        api.sendGift(
                            roomId = room.id,
                            senderUserId = myUserId,
                            receiverUserId = receiverId,
                            giftId = gift.id,
                            coinCost = gift.coinCost,
                            count = touches,
                            idempotencyKey = ApiClient.newIdempotencyKey(),
                        )
                    } catch (_: Exception) {
                        null
                    }
                    receiverId to response
                }
            }
        }.awaitAll()
        var failedCount = 0
        var firstError: String? = null
        val sentIds = mutableListOf<String>()
        for ((receiverId, response) in results) {
            val confirmed = response?.let {
                jeevantShowFromServer(
                    response = it,
                    gift = gift,
                    senderName = myDisplayName,
                    receiverName = recipientDisplayName(receiverId),
                    fallbackId = "",
                    senderId = myUserId,
                    receiverId = receiverId,
                )
            }
            if (confirmed == null || response == null) {
                failedCount += 1
                if (firstError == null) firstError = response?.error
                batch.shows.filter { it.receiverId == receiverId }
                    .forEach { removeJeevantShow(it) }
                appState.adjustCoins(gift.coinCost * touches.toLong())
                continue
            }
            sentIds.add(receiverId)
            giftGate.tryAccept(confirmed.id)
            val marked = markHighestIfBiggest(confirmed)
            // Touch wale optimistic show pehle hi ud chuke; strip
            // par sirf server win/multiplier judta hai, count
            // dobara nahi (counting har touch par badh chuka).
            val strip = _jeevantStrips.value
                .firstOrNull { it.runKey == marked.runKey }
            if (strip != null) {
                val updated = strip.copy(
                    winCoins = strip.winCoins + marked.winCoins,
                    multiplier = marked.multiplier,
                    isHighest = strip.isHighest || marked.isHighest,
                    isPro = strip.isPro || marked.isPro,
                    optimistic = false,
                )
                _jeevantStrips.value =
                    _jeevantStrips.value.filterNot {
                        it.runKey == marked.runKey
                    } + updated
                _uiState.update {
                    it.withJeevantChatCard(jeevantChatCardFromShow(updated))
                }
            }
            val actualDebit = if (response.giftTotalCost > 0L) {
                response.giftTotalCost
            } else {
                gift.coinCost * touches.toLong()
            }
            val adjustment = gift.coinCost * touches.toLong() -
                actualDebit + response.luckyWinCoins
            if (adjustment != 0L) appState.adjustCoins(adjustment)
            onServerLuckyWin(marked, appState.vipLevel.value)
        }
        if (failedCount > 0) {
            _uiState.update {
                it.withGiftSendRolledBack(gift, failedCount, touches)
            }
            setServerError(firstError)
        }
        if (sentIds.isNotEmpty()) {
            appState.addTransaction(
                label = "Sent ${gift.name} x${touches * sentIds.size}",
                coinsDelta = -gift.coinCost * touches.toLong() *
                    sentIds.size,
                diamondsDelta = 0L,
            )
            recordGiftHistory(gift, sentIds, touches)
        }
    }

    /** Display name for a seated user id (owner / me / placeholder guest). */
    fun recipientDisplayName(userId: String): String = when (userId) {
        room.ownerUserId -> room.ownerName
        myUserId -> myDisplayName
        else -> placeholderGuestName(userId)
            ?: placeholderRequesterName(userId)
            ?: _uiState.value.memberNames[userId]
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
            seatedUserIds = setOf(room.ownerUserId),
            seatIndexByUserId = mapOf(room.ownerUserId to 0),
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
            seatRequests = emptyList(),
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
            dmMessages = emptyList(),
            reported = false,
            // Welcome-owner row (Flutter `_applyWelcomeOwner`): the
            // room opens with the owner's welcome row, exactly once.
            // Applied here in the initializer — _uiState exists now,
            // unlike in init {} above (NPE fix, 2026-12-08).
        ).withWelcomeOwnerApplied(room.ownerName, room.ownerUserId),
    )
    val uiState: StateFlow<RoomUiState> = _uiState.asStateFlow()

    init {
        // _uiState banne ke BAAD hi server refresh — pehle init me
        // refreshRoom() chalane se null flow par NPE aata tha aur
        // room khulte hi app crash ho jata tha (emu check 2026-12-14).
        refreshRoom()
        // Entry gate (lock + join) RoomScreen ke beginEntry se
        // chalega — resume par dobara join na ho, isliye init me nahi.
        // Server gift catalog (disk cache + fresh fetch) and the
        // live gift-events poll — other users' gifts land jeevant.
        loadServerGiftCatalog()
        startGiftEventsPoll()
    }

    /**
     * Mic toggle: local state turant badalta hai, meri seat ka muted
     * set bhi wahi dikhta hai, aur seated hoon to server ko bhi
     * `mic_muted` sync hota hai (wahi `setSeat` call jo seat lene
     * par jata hai) — warna poll ka purana `mic_muted=1` meri seat
     * ko baar-baar auto-mute dikhata rehta tha. Unmute par 10 second
     * ka grace stamp lagta hai taaki stale poll auto-mute na kare.
     * Engine publish RoomScreen ka effect karta hai (`muted` dekh
     * kar) — yahan sirf state + server sync hai.
     */
    fun toggleMute() {
        val nowMillis = System.currentTimeMillis()
        val newMuted = !_uiState.value.muted
        _uiState.update {
            it.copy(
                muted = newMuted,
                mutedUserIds = if (newMuted) {
                    it.mutedUserIds + myUserId
                } else {
                    it.mutedUserIds - myUserId
                },
                lastLocalUnmuteAtMillis = if (newMuted) {
                    it.lastLocalUnmuteAtMillis
                } else {
                    nowMillis
                },
            )
        }
        // Seated hoon tabhi server sync — native-api `seats/mute`
        // (seat_mute control, target = main khud). Dobara seat take
        // nahi: server par seat pehle se meri hai.
        if (myUserId in _uiState.value.seatedUserIds) {
            launchServerCall { api ->
                syncSetRoomControl(
                    api = api,
                    roomId = room.id,
                    userId = myUserId,
                    action = "seat_mute",
                    targetUserId = myUserId,
                    muted = newMuted,
                )
            }
        }
    }

    /**
     * Sit down locally: my id joins the seated set. No server call.
     * A banned user cannot sit back down — [canSitDown] refuses —
     * and neither can a user whose timed kick has not expired yet.
     * Returns false when banned / kicked (the caller shows a notice).
     */
    fun sitDown(): Boolean {
        val state = _uiState.value
        if (!canSitDown(state.bannedUserIds, myUserId, state.timedKickedUntilMillis, System.currentTimeMillis())) return false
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
            timedKickedUntilMillis = state.timedKickedUntilMillis,
            nowMillis = System.currentTimeMillis(),
        )
        if (result == SeatJoinResult.OK &&
            state.seatIndexByUserId.values.contains(seatIndex)
        ) {
            return SeatJoinResult.OCCUPIED
        }
        if (result == SeatJoinResult.OK) {
            // Turant optimistic: DP/naam isi frame me, server peeche.
            _uiState.update {
                it.copy(
                    seatedUserIds = it.seatedUserIds + myUserId,
                    seatIndexByUserId = it.seatIndexByUserId + (myUserId to seatIndex),
                    mySeatTakenAtMillis = System.currentTimeMillis(),
                )
            }
            // Server peeche: DP/naam turant seat par, sync background
            // me retry ke saath. Sirf pakka rejection (locked /
            // occupied) par seat wapas hogi — aam server fail par
            // seat gayab nahi hogi aur generic error bhi nahi dikhega.
            launchServer { api ->
                var attempt = 0
                while (true) {
                    val result = try {
                        syncTakeSeat(api, room.id, myUserId, seatIndex, _uiState.value.muted)
                    } catch (_: Exception) {
                        RoomCallResult.Failed(null)
                    }
                    if (result is RoomCallResult.Ok) break
                    val code = (result as RoomCallResult.Failed).error.orEmpty()
                    if (code.contains("lock", ignoreCase = true) ||
                        code.contains("occup", ignoreCase = true)
                    ) {
                        _uiState.update {
                            it.copy(
                                seatedUserIds = it.seatedUserIds - myUserId,
                                seatIndexByUserId = it.seatIndexByUserId - myUserId,
                                mySeatTakenAtMillis = 0L,
                            )
                        }
                        setServerError(code)
                        break
                    }
                    attempt++
                    if (attempt >= 3) break
                    delay(1_000L * attempt)
                    // Beech me seat chhod di ho to retry band.
                    if (_uiState.value.seatIndexByUserId[myUserId] != seatIndex) break
                }
            }
        }
        return result
    }

    /** Stand up locally: my id leaves the seated set. No server call. */
    fun standUp() {
        _uiState.update {
            it.copy(
                seatedUserIds = it.seatedUserIds - myUserId,
                seatIndexByUserId = it.seatIndexByUserId - myUserId,
                mySeatTakenAtMillis = 0L,
            )
        }
        // Server leave (`setSeat(null)` — Flutter `_leaveMySeat`).
        launchServerCall { api ->
            syncLeaveSeat(api, room.id, myUserId, _uiState.value.muted)
        }
    }

    /**
     * Adds my message to the LOCAL list only — nothing is sent anywhere
     * (LOCAL PLACEHOLDER — backend later). Blank messages are ignored.
     */
    fun sendMessageLocal(text: String, bubbleId: String? = null, vipLevel: Int = 0) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val message = LocalChatMessage(
            senderName = myDisplayName,
            text = trimmed,
            isMine = true,
            senderId = myUserId,
            bubbleId = bubbleId,
            vipLevel = vipLevel,
        )
        _uiState.update {
            it.copy(messages = it.messages + message)
        }
        // Seat reaction (Flutter `_syncSeatReactions`): my own
        // emoji-only line shows on my seat.
        syncSeatReactionForMessage(
            myUserId, trimmed, message.id.toString(), System.currentTimeMillis(),
        )
        // Server send (Flutter `_sendInlineMessage`): the local line
        // stays even when the server rejects it (e.g.
        // `content_blocked`) — only the small error is shown.
        launchServerCall { api ->
            syncSendRoomMessage(api, room.id, myUserId, trimmed) { masked ->
                // Pehli gali star wala gaya — apni line bhi star wali
                // dikhe, asal gali apne paas bhi nahi (2026-12-21).
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == message.id) it.copy(text = masked) else it
                        },
                    )
                }
            }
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

    /**
     * Gift-announcement chat line (Flutter `_isRoomGiftAnnouncement`,
     * audit §2 row 44): a gift event also lands in the chat, not
     * just the overlay. Live gift events land as jeevant chat
     * cards ([applyServerGiftEvents]); this plain line remains for
     * connect-time announcements without an event row.
     */
    fun announceGift(senderName: String, giftName: String, receiverName: String) {
        _uiState.update { it.withGiftAnnouncement(senderName, giftName, receiverName) }
    }

    /**
     * Welcome-owner row (Flutter `_applyWelcomeOwner`,
     * `room_screen.dart:647`): the welcome message goes by the ROOM
     * OWNER's name with the owner's DP — never the logo. Idempotent:
     * a matching row is left alone, so a re-apply never churns the
     * list. After a chat clear the row must not come back
     * (`welcomeSuppressed`). Locally the existing owner greeting
     * line becomes the canonical row (same position, no duplicate).
     */
    fun applyWelcomeOwnerRow() {
        _uiState.update { it.withWelcomeOwnerApplied(room.ownerName, room.ownerUserId) }
    }

    /** Room level from the lifetime gift total (Flutter: total ~/ 10M, 0–30). */
    fun roomLevel(): Int = roomLevelFromGiftTotal(_uiState.value.giftLifetimeTotal)

    /** Owner/admin/member tag for [userId] (owner red home, admin blue person). */
    fun roleFor(userId: String): SeatRole =
        seatRoleFor(userId, room.ownerUserId, _uiState.value.adminUserIds)

    // ---- Seat reactions (Flutter `_showSeatReaction` / `_showSeatPandaEmote` /
    // `_syncSeatReactions`, `room_screen.dart:1046,1074,1116`) ----
    // The ViewModel sets the reaction synchronously; the timed clear
    // (3s emoji / 5s panda) is driven by the UI's LaunchedEffect —
    // same pattern as the Lucky banner dismiss — so this stays
    // unit-testable without a Main dispatcher.

    private val _seatReactions = MutableStateFlow<Map<String, SeatReaction>>(emptyMap())
    val seatReactions: StateFlow<Map<String, SeatReaction>> = _seatReactions.asStateFlow()

    fun seatReactionFor(userId: String): SeatReaction? = _seatReactions.value[userId]

    /** Shows an emoji on [userId]'s seat for 3s (deduped by [messageId]). */
    fun showSeatReaction(userId: String, emoji: String, messageId: String) {
        if (userId.isEmpty() || emoji.isEmpty() || messageId.isEmpty()) return
        _seatReactions.update { it.withReactionShown(userId, SeatReaction(emoji, false, messageId)) }
    }

    /**
     * Shows a panda emote on [userId]'s seat for 5s. A panda replaces
     * any text emoji on the same seat (Flutter — the panda is the
     * bigger reaction). Unknown names are ignored.
     */
    fun showSeatPandaEmote(userId: String, emoteName: String, messageId: String) {
        if (userId.isEmpty() || messageId.isEmpty() || !isPandaEmoteName(emoteName)) return
        _seatReactions.update {
            it.withReactionShown(userId, SeatReaction("[panda:$emoteName]", true, messageId))
        }
    }

    /** Clears [userId]'s seat reaction — only when [messageId] still matches. */
    fun clearSeatReaction(userId: String, messageId: String) {
        _seatReactions.update { it.withReactionCleared(userId, messageId) }
    }

    /**
     * Syncs one chat line into a seat reaction: the panda marker is
     * checked first, then the emoji-only filter; lines older than 4s
     * are ignored (Flutter `_syncSeatReactions` freshness guard).
     * No-op for ordinary text.
     */
    fun syncSeatReactionForMessage(
        userId: String,
        text: String,
        messageId: String,
        createdAtMillis: Long,
    ) {
        if (userId.isEmpty() || messageId.isEmpty()) return
        if (System.currentTimeMillis() - createdAtMillis > 4_000L) return
        val panda = pandaEmoteNameFromMarker(text)
        if (panda != null) {
            showSeatPandaEmote(userId, panda, messageId)
            return
        }
        val emoji = seatReactionFromText(text) ?: return
        showSeatReaction(userId, emoji, messageId)
    }

    // ---- Generic top-banner queue (Flutter `_enqueueTopBanner` /
    // `_showNextTopBanner`, `room_screen.dart:8685,8706`) ----
    // One banner at a time, deduped by key, capped at 10. The Lucky
    // win keeps its own broadcast slot; this queue is for gift /
    // rocket / game / VIP / event kinds. Rotation (4s per banner) is
    // driven by the UI's LaunchedEffect, like the Lucky banner.

    private val _topBannerQueue = MutableStateFlow<List<TopBannerItem>>(emptyList())
    val topBannerQueue: StateFlow<List<TopBannerItem>> = _topBannerQueue.asStateFlow()
    private val _topBannerSeenKeys = mutableSetOf<String>()
    private val _currentTopBanner = MutableStateFlow<TopBannerItem?>(null)
    val currentTopBanner: StateFlow<TopBannerItem?> = _currentTopBanner.asStateFlow()

    /** Enqueues a banner; starts the rotation when the slot is free. */
    fun enqueueTopBanner(item: TopBannerItem) {
        val (queue, seen) = com.vybed.app.ui.room.enqueueTopBanner(
            _topBannerQueue.value, _topBannerSeenKeys, item,
        )
        _topBannerQueue.value = queue
        _topBannerSeenKeys.clear()
        _topBannerSeenKeys.addAll(seen)
        if (_currentTopBanner.value == null) showNextTopBanner()
    }

    /** Shows the next queued banner (or clears the slot when empty). */
    fun showNextTopBanner() {
        val queue = _topBannerQueue.value
        if (queue.isEmpty()) {
            _currentTopBanner.value = null
            return
        }
        _currentTopBanner.value = queue.first()
        _topBannerQueue.value = queue.drop(1)
    }

    /** Dismisses the current banner and rotates to the next one. */
    fun dismissTopBanner() {
        _currentTopBanner.value = null
        showNextTopBanner()
    }

    // ---- Image send + message delete (Flutter `_sendRoomImage`, `:11887`) ----

    /**
     * Sends a photo message: the local line carries the image key
     * (rendered as a photo tile); the server send rides the same
     * `sendRoomMessage` call with `imageKey` when connected.
     * Blank keys are ignored. Local-only until the picker supplies a
     * real uploaded key (connect-time upload, Batch 4).
     */
    fun sendImageMessageLocal(imageKey: String) {
        val key = imageKey.trim()
        if (key.isEmpty()) return
        _uiState.update {
            it.copy(
                messages = it.messages + LocalChatMessage(
                    senderName = myDisplayName,
                    text = "",
                    imageKey = key,
                    isMine = true,
                    senderId = myUserId,
                ),
            )
        }
        launchServer { api ->
            api.sendRoomMessage(room.id, myUserId, "", key)
        }
    }

    /**
     * Deletes one chat message: my own, or any when I am the room
     * owner / an admin. Returns false when the message is unknown
     * or I may not delete it. (Flutter offers Copy + Report on
     * long-press; delete is the local moderation companion.)
     */
    fun deleteChatMessage(id: Long): Boolean {
        val state = _uiState.value
        val message = state.messages.firstOrNull { it.id == id } ?: return false
        val canDelete = message.isMine || isRoomOwner || myUserId in state.adminUserIds
        if (!canDelete) return false
        _uiState.update { it.withChatMessageDeleted(id) }
        return true
    }

    // ---- Gifts (server truth) ----

    /**
     * Sends one gift to several recipients at once — every recipient
     * in PARALLEL, never one-by-one with delays.
     *
     * SPEED + SERVER TRUTH: the tap applies instantly on this
     * thread — coins cut optimistically, combo +1, jeevant big gift
     * + counting strip + chat card on screen the same frame — and
     * one `POST /api/gifts/send` per recipient fires behind it
     * (own idempotency key per recipient, exactly-once on the
     * server). The response reconciles: wallet from
     * `sender_coin_balance`, multiplier/win from
     * `lucky_multiplier`/`lucky_win_coins` (never rolled locally),
     * the optimistic show confirmed in place. A refused/failed send
     * rolls EVERYTHING back — coins, combo, show, strip, card — and
     * shows a clear error: a gift the server did not take is never
     * shown as sent, and the receiver really receives (normal 100%,
     * Lucky 20%, applied by the server).
     *
     * [fromBackpack] consumes owned copies instead of coins. The
     * server has no backpack-consume endpoint yet, so a backpack
     * send stays a local consume with the jeevant show — it is NOT
     * claimed server-wired (blocker, see report).
     *
     * Returns false (nothing changes) when there is no recipient or
     * the balance cannot cover the total.
     */
    fun sendGiftToRecipients(
        gift: GiftItem,
        recipientIds: List<String>,
        fromBackpack: Boolean = false,
        count: Int = 1,
        deferToComboQueue: Boolean = false,
    ): Boolean {
        // One id, one gift: the same id twice must never charge twice
        // or count twice. First occurrence wins, order kept.
        val ids = dedupeUserIds(recipientIds)
        if (ids.isEmpty()) return false
        val copies = count.coerceAtLeast(1)
        val totalCost = giftSendTotal(gift.coinCost, copies, ids.size)
        // Optimistic coin cut FIRST, synchronously — before any
        // animation. Server balance reconciles it on response.
        if (!fromBackpack && !appState.adjustCoins(-totalCost)) return false
        val names = ids.map { recipientDisplayName(it) }
        _uiState.update { it.withGiftSendApplied(gift, names, copies) }
        _lastSentGift.value = gift
        lastSentRecipientIds = ids
        // Gift ribbon: a VIP sender gets the full-width ribbon in
        // the shared top slot — one banner at a time.
        if (giftRibbonTierForVipLevel(appState.vipLevel.value) != null) {
            GiftRibbonBroadcast.publish(
                GiftRibbon(
                    vipLevel = appState.vipLevel.value,
                    senderName = myDisplayName,
                    receiverName = names.firstOrNull() ?: "",
                    giftName = gift.name,
                ),
            )
            launchRibbonTimeout()
        }
        val myAvatarUrl = com.vybed.app.data.api.ApiOrigin
            .fileUrlForKey(myAvatarKey).takeIf { it.isNotBlank() }
        // One optimistic show per recipient, all at once (parallel).
        val shows = ids.mapIndexed { index, receiverId ->
            jeevantOptimisticShow(
                idempotencyKey = ApiClient.newIdempotencyKey(),
                gift = gift,
                senderId = myUserId,
                senderName = myDisplayName,
                receiverId = receiverId,
                receiverName = names[index],
                count = copies,
                senderAvatarUrl = myAvatarUrl,
            )
        }
        shows.forEach { show ->
            giftGate.tryAccept(show.id)
            publishJeevantShow(show)
        }
        if (fromBackpack) {
            // Local consume only (no server endpoint yet): the show
            // stands, no coins move, no win is invented.
            appState.addTransaction(
                label = "Sent ${gift.name} x${copies * ids.size} (backpack)",
                coinsDelta = 0L,
                diamondsDelta = 0L,
            )
            recordGiftHistory(gift, ids, copies)
            return true
        }
        if (deferToComboQueue) {
            // Combo touch: gift/counting turant upar ho chuka,
            // server send count-batch queue se jayega.
            enqueueComboTouch(gift, ids, shows)
            return true
        }
        val api = backendApi
        if (api == null) {
            // Disconnected: nothing can reach the server, so nothing
            // may pretend to be sent — full rollback + clear error.
            rollbackGiftSend(gift, ids, copies, totalCost, shows)
            setServerError("gifts_disabled")
            return false
        }
        viewModelScope.launch {
            // All recipients in parallel; each settles on its own.
            val results = shows.map { show ->
                async {
                    val response = try {
                        api.sendGift(
                            roomId = room.id,
                            senderUserId = myUserId,
                            receiverUserId = show.receiverId,
                            giftId = gift.id,
                            coinCost = gift.coinCost,
                            count = copies,
                            idempotencyKey = show.id,
                        )
                    } catch (_: Exception) {
                        null
                    }
                    show to response
                }
            }.awaitAll()
            var anyFailed = false
            var firstError: String? = null
            for ((show, response) in results) {
                val confirmed = response?.let {
                    jeevantShowFromServer(
                        response = it,
                        gift = gift,
                        senderName = myDisplayName,
                        receiverName = show.receiverName,
                        fallbackId = show.id,
                        senderId = myUserId,
                        receiverId = show.receiverId,
                        senderAvatarUrl = myAvatarUrl,
                    )
                }
                if (confirmed == null || response == null) {
                    anyFailed = true
                    if (firstError == null) firstError = response?.error
                    // This recipient's gift never happened: show,
                    // strip and card come back; coins refund below.
                    removeJeevantShow(show)
                    appState.adjustCoins(gift.coinCost * copies.toLong())
                    continue
                }
                // Exactly-once: the poll will deliver this event too;
                // the gate drops the second sight.
                giftGate.tryAccept(confirmed.id)
                val marked = markHighestIfBiggest(confirmed)
                // Confirm the optimistic show in place (same run):
                // big gift updates, strip takes the server win.
                _jeevantShows.value = removeJeevantShow(_jeevantShows.value, show.id)
                publishJeevantShow(marked, accumulateStrip = false)
                // Wallet truth, order-independent across parallel
                // recipients: optimistic cut was list price; the
                // server debited gift_total_cost (VIP discount) and
                // credited the Lucky win. Adjust by the difference.
                val actualDebit = if (response.giftTotalCost > 0L) {
                    response.giftTotalCost
                } else {
                    gift.coinCost * copies.toLong()
                }
                val adjustment = gift.coinCost * copies.toLong() -
                    actualDebit + response.luckyWinCoins
                if (adjustment != 0L) appState.adjustCoins(adjustment)
                onServerLuckyWin(marked, appState.vipLevel.value)
            }
            if (anyFailed) {
                // Combo/counter/lifetime back for the failed share.
                val failedCount = results.count { (_, response) ->
                    response == null || (!response.ok && !response.duplicate)
                }
                if (failedCount > 0) {
                    _uiState.update {
                        it.withGiftSendRolledBack(gift, failedCount, copies)
                    }
                }
                setServerError(firstError)
            }
            val sentIds = results
                .filter { (_, response) ->
                    response != null && (response.ok || response.duplicate)
                }
                .map { (show, _) -> show.receiverId }
            if (sentIds.isNotEmpty()) {
                appState.addTransaction(
                    label = "Sent ${gift.name} x${copies * sentIds.size}",
                    coinsDelta = -gift.coinCost * copies.toLong() * sentIds.size,
                    diamondsDelta = 0L,
                )
                recordGiftHistory(gift, sentIds, copies)
            }
        }
        return true
    }

    /** Full rollback of an optimistic send that never left the phone. */
    private fun rollbackGiftSend(
        gift: GiftItem,
        recipientIds: List<String>,
        copies: Int,
        totalCost: Long,
        shows: List<JeevantGiftShow>,
    ) {
        shows.forEach { removeJeevantShow(it) }
        appState.adjustCoins(totalCost)
        _uiState.update { it.withGiftSendRolledBack(gift, recipientIds.size, copies) }
    }

    /** Gift history ledger for the Manage screen (best-effort). */
    private fun recordGiftHistory(gift: GiftItem, ids: List<String>, copies: Int) {
        try {
            val history = GiftHistoryStore.get(appState.appContext)
            ids.forEach { id ->
                history.recordGift(
                    fromUserId = myUserId,
                    toUserId = id,
                    giftName = gift.name,
                    coins = gift.coinCost * copies,
                    // Lucky received value is 20% (seat-heart
                    // calculator / ranking / rocket read that).
                    isLucky = isLuckyGift(gift),
                )
            }
        } catch (_: Exception) {
            // Ledger is best-effort; the gift already sent.
        }
    }

    /**
     * Applies server gift events (other users' gifts, and my own
     * confirmed by the poll): exactly-once through [giftGate], then
     * jeevant show + strip + chat card in parallel. The FIRST load
     * is room history — baseline only, no replayed shows. My own
     * events already confirmed by the send response are dropped by
     * the gate; an own event the response missed still shows.
     */
    fun applyServerGiftEvents(events: List<GiftEventRow>) {
        if (events.isEmpty()) {
            giftEventsBaselineDone = true
            return
        }
        if (!giftEventsBaselineDone) {
            events.forEach { giftGate.tryAccept(it.id) }
            giftEventsBaselineDone = true
            return
        }
        for (event in events) {
            if (!giftGate.tryAccept(event.id)) continue
            // Mera apna gift optimistic + confirm se pehle hi strip
            // par hai; poll wala wahi event dobara counting
            // badha dega (2026-12-20 x173 wala double). Skip.
            if (event.senderUserId == myUserId) continue
            val gift = resolveGift(event.giftId) ?: GiftItem(
                id = event.giftId,
                name = event.giftId,
                emoji = "",
                coinCost = event.coinCost,
                vipLevel = 0,
                category = "normal",
            )
            val senderVip = _uiState.value.vipLevelByUserId[event.senderUserId] ?: 0
            val avatarUrl = com.vybed.app.data.api.ApiOrigin.fileUrlForKey(
                _uiState.value.memberCosmetics[event.senderUserId]?.avatarKey,
            ).takeIf { it.isNotBlank() }
            val show = jeevantShowFromEvent(event, gift, avatarUrl, senderVip)
                ?: continue
            val marked = markHighestIfBiggest(show)
            publishJeevantShow(marked)
            onServerLuckyWin(marked, senderVip)
            // Seat-heart ledger: the receiver's heart grows by the
            // received value (Lucky 20% / normal 100%).
            try {
                GiftHistoryStore.get(appState.appContext).recordGift(
                    fromUserId = event.senderUserId,
                    toUserId = event.receiverUserId,
                    giftName = gift.name,
                    coins = gift.coinCost * marked.count.toLong(),
                    isLucky = marked.isLucky,
                )
            } catch (_: Exception) {
                // Best-effort; the show already stands.
            }
        }
    }

    /**
     * Gift-events poll while the room is open: other users' gifts
     * land live (jeevant show + strip + card), exactly-once. The
     * cursor only moves forward; a failed poll retries next tick.
     */
    private fun startGiftEventsPoll() {
        val api = backendApi ?: return
        viewModelScope.launch {
            while (true) {
                delay(GIFT_EVENTS_POLL_MS)
                val response = try {
                    api.roomGiftEvents(room.id, giftEventsAfter)
                } catch (_: Exception) {
                    null
                }
                if (response != null && response.ok && response.events.isNotEmpty()) {
                    giftEventsAfter += response.events.size
                    _uiState.update {
                        it.copy(giftEventsSeen = it.giftEventsSeen + response.events.size)
                    }
                    applyServerGiftEvents(response.events)
                }
            }
        }
    }

    /**
     * Old single-gift entry point, kept for any other callers: sends
     * to all seated users through the same server path.
     */
    fun sendGift(giftName: String, giftCost: Int) {
        val gift = resolveGift(giftName.lowercase().replace(" ", "-"))
            ?: GiftItem(
                id = giftName.lowercase().replace(" ", "-"),
                name = giftName,
                emoji = "",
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
            it.copy(bgmTrackIndex = index, bgmPlaying = it.bgmPlaying && songs.isNotEmpty(), bgmActive = it.bgmActive && songs.isNotEmpty())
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
        _uiState.update { it.copy(bgmPlaying = !it.bgmPlaying, bgmActive = true) }
    }

    fun bgmNext() {
        val size = _bgmSongs.value.size
        if (size == 0) return
        _uiState.update {
            it.copy(bgmTrackIndex = (it.bgmTrackIndex + 1) % size)
        }
        broadcastCurrentBgmTrack()
    }

    fun bgmPrevious() {
        val size = _bgmSongs.value.size
        if (size == 0) return
        _uiState.update {
            it.copy(
                bgmTrackIndex = (it.bgmTrackIndex - 1 + size) % size,
            )
        }
        broadcastCurrentBgmTrack()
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
        val enabled = !_uiState.value.bgmBroadcast
        _uiState.update { it.copy(bgmBroadcast = enabled) }
        if (enabled) {
            // Server broadcast (Flutter BGM broadcast — metadata
            // only). No song loaded = nothing to broadcast; the local
            // toggle still stands. A server rejection reverts it.
            val song = _bgmSongs.value.getOrNull(_uiState.value.bgmTrackIndex)
            if (song != null) {
                launchServerCall(
                    call = { api ->
                        syncBroadcastBgm(api, room.id, song.title, song.singer)
                    },
                    onFailure = {
                        _uiState.update { it.copy(bgmBroadcast = false) }
                    },
                )
            }
        } else {
            // Broadcast off = stop the room BGM on the server.
            launchServerCall(
                call = { api -> syncStopBgm(api, room.id) },
                onFailure = {
                    _uiState.update { it.copy(bgmBroadcast = true) }
                },
            )
        }
    }

    fun selectBgmTrack(index: Int) {
        if (index in _bgmSongs.value.indices) {
            _uiState.update { it.copy(bgmTrackIndex = index, bgmPlaying = true, bgmActive = true) }
            // A new track while broadcasting re-broadcasts its metadata.
            broadcastCurrentBgmTrack()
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
        _uiState.update { it.copy(bgmPlaying = false, bgmActive = false) }
    }

    /**
     * Song off from the small player panel: apna baj raha gaana hamesha
     * band kar sakte hain (panel wala STOP rule room broadcast ke liye
     * hai). Broadcast chal raha tha to server ko bhi stop bhejo.
     */
    fun stopOwnBgm() {
        val wasBroadcasting = _uiState.value.bgmBroadcast
        _uiState.update { it.copy(bgmPlaying = false, bgmActive = false, bgmBroadcast = false) }
        if (wasBroadcasting) launchServerCall { api -> syncStopBgm(api, room.id) }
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
        _uiState.update { it.copy(bgmPlaying = false, bgmActive = false, bgmBroadcast = false) }
        // Server stop (Flutter BGM stop — broadcaster/owner/admin
        // only, else 403 `bgm_stop_not_allowed`).
        launchServerCall { api -> syncStopBgm(api, room.id) }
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
        // Server join mode (Flutter `setRoomJoinMode`): a discrete
        // choice, so it syncs at once (unlike the free-text settings,
        // which save via [saveRoomSettings]).
        launchServerCall { api ->
            syncSetJoinMode(api, room.id, joinModeToServer(mode))
        }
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
        // Server VIP-only (Flutter `setRoomControl` `vip_only`).
        launchServerCall { api ->
            syncSetRoomControl(
                api = api,
                roomId = room.id,
                userId = myUserId,
                action = "vip_only",
                vipOnly = coerced,
            )
        }
        return true
    }

    fun setAnnouncement(text: String) {
        _uiState.update { it.copy(announcement = text) }
    }

    /**
     * Password Room toggle (Mr. Wrong, 2026-12-13): lock karte hi
     * server automatic 4-digit password banata hai, owner ko
     * dikhta hai; popup sirf owner ko 2 second (RoomScreen).
     * Sirf room owner lock/unlock kar sakta hai.
     */
    fun togglePrivate() {
        if (!isRoomOwner) return
        val locked = !_uiState.value.isPrivate
        if (backendApi == null) {
            _uiState.update {
                it.copy(isPrivate = locked, lockPopupLocked = locked)
            }
            return
        }
        launchServer { api ->
            val result = api.setRoomLock(room.id, locked)
            if (result?.ok == true) {
                _uiState.update {
                    it.copy(
                        isPrivate = result.locked,
                        roomPassword = result.password,
                        lockPopupLocked = result.locked,
                    )
                }
            } else {
                setServerError(result?.error)
            }
        }
    }

    fun dismissLockPopup() {
        _uiState.update { it.copy(lockPopupLocked = null) }
    }

    /**
     * Room khulte hi asal lock state; locked + dusra user = entry
     * dialog (join abhi nahi — pehla room safe). Unlocked/owner par
     * seedha backend join = entry confirm. Status call fail ho to
     * bhi join hi asal gate hai (password/block/kick server par
     * check hota hai), isliye join se hi confirm/deny hoga.
     */
    fun refreshRoomLock() {
        val api = backendApi
        if (api == null) {
            _entryConfirmed.value = true
            return
        }
        launchServer { server ->
            val result = server.roomLockStatus(room.id)
            if (result?.ok == true) {
                _uiState.update {
                    it.copy(
                        isPrivate = result.locked,
                        roomPassword = result.password,
                        needRoomPassword = result.locked && !isRoomOwner,
                    )
                }
                if (!result.locked || isRoomOwner) {
                    confirmEntryJoin(server, password = null)
                }
            } else {
                confirmEntryJoin(server, password = null)
            }
        }
    }

    /**
     * Entry dialog ka 4-digit password check — sahi password ke
     * baad backend join bhi safal ho tabhi entry confirm (block/
     * kick wali ID sahi password par bhi andar nahi, pehla room
     * safe). Galat password par dialog error, kuch exit nahi.
     */
    fun submitRoomPassword(password: String) {
        launchServer { api ->
            val result = api.checkRoomLock(room.id, password)
            if (result?.ok == true) {
                _uiState.update {
                    it.copy(needRoomPassword = false, roomPasswordError = false)
                }
                confirmEntryJoin(api, password)
            } else {
                _uiState.update { it.copy(roomPasswordError = true) }
            }
        }
    }

    fun togglePublicScreen() {
        val enabled = !_uiState.value.publicScreenEnabled
        _uiState.update { it.copy(publicScreenEnabled = enabled) }
        // Server public screen (Flutter `setRoomControl`
        // `public_screen`).
        launchServerCall { api ->
            syncSetRoomControl(
                api = api,
                roomId = room.id,
                userId = myUserId,
                action = "public_screen",
                enabled = enabled,
            )
        }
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
     * Kick a user off their seat (no duration = 2hrs, the shortest
     * kick). Prefer [kickUser] with an explicit [KickDuration] — the
     * room admin sheet asks the duration in a popup.
     */
    fun kickUser(userId: String): Boolean = kickUser(userId, KickDuration.HOURS_2)

    /**
     * Kick a user off their seat for a [duration] (VybeD kick popup:
     * 2hrs / 24hrs / 7days / Permanent). Owner-or-admin ONLY
     * ([canManageRoom]) — a guest may never kick anyone. Returns
     * false when the caller may not kick — no change.
     *
     * - Timed (2hrs / 24hrs / 7days): removed from the seat grid +
     *   the expiry is recorded in [RoomUiState.timedKickedUntilMillis]
     *   (local only, this room session — same posture as the ban
     *   list); until it expires the user cannot sit back down
     *   ([sitDown] / [tryTakeSeat] refuse, the members refresh never
     *   re-seats them). Server gets `removeRoomMember(ban = false)`
     *   (Flutter `_removeRoomMember`, ban = false).
     * - Permanent: a ROOM ban, not a plain kick — removed from the
     *   seat grid + added to [RoomUiState.bannedUserIds], server gets
     *   `removeRoomMember(ban = true)`. The user stays blocked from
     *   THIS room only until the owner removes them from the Room
     *   Blacklist ([unbanUser]). Unlike [banUser] (owner-panel-only,
     *   owner-only), a Permanent kick is a kick action, so it is open
     *   to admins too — un-banning stays owner-only.
     */
    fun kickUser(userId: String, duration: KickDuration): Boolean {
        if (!canManageRoom(isRoomOwner, myUserId in _uiState.value.adminUserIds)) return false
        if (duration == KickDuration.PERMANENT) {
            _uiState.update {
                it.copy(
                    seatedUserIds = it.seatedUserIds - userId,
                    bannedUserIds = banUserIds(it.bannedUserIds, userId),
                )
            }
            addSystemMessage("A guest was permanently kicked from this room.")
            // Server kick with ban (Flutter `_removeRoomMember`, ban = true).
            launchServerCall { api ->
                syncRemoveRoomMember(api, room.id, myUserId, userId, ban = true)
            }
            return true
        }
        val until = kickUntilMillis(duration, System.currentTimeMillis()) ?: return false
        _uiState.update {
            it.copy(
                seatedUserIds = it.seatedUserIds - userId,
                timedKickedUntilMillis = applyTimedKick(
                    it.timedKickedUntilMillis,
                    userId,
                    until,
                ),
            )
        }
        addSystemMessage("A guest was kicked for ${duration.label}.")
        // Server kick (Flutter `_removeRoomMember`, ban = false).
        launchServerCall { api ->
            syncRemoveRoomMember(api, room.id, myUserId, userId, ban = false)
        }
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
        // Server ban (Flutter `_removeRoomMember`, ban = true). The
        // room blacklist refresh also picks the ban up.
        launchServerCall { api ->
            syncRemoveRoomMember(api, room.id, myUserId, userId, ban = true)
        }
        return true
    }

    /** Unban a user — OWNER ONLY, from the Room Owner Panel. */
    fun unbanUser(userId: String): Boolean {
        if (!isRoomOwner) return false
        _uiState.update {
            it.copy(bannedUserIds = unbanUserIds(it.bannedUserIds, userId))
        }
        addSystemMessage("A guest was unbanned (local only).")
        // Server unblock (removes the ban row).
        launchServerCall { api ->
            syncUnblockRoomMember(api, room.id, userId)
        }
        return true
    }

    /**
     * Global Block — server sync half (gap c). The LOCAL half is the
     * [BlocklistStore] write, done by the caller (room admin sheet /
     * profile) before this call; this only fires `POST /api/social/block`
     * when a client is attached — disconnected it launches nothing
     * and the local block still stands. A failed server call shows
     * the mapped error; the local block is NOT reverted (offline
     * blocks sync on the next load via [refreshBlocklist]).
     */
    fun setUserBlocked(userId: String, blocked: Boolean) {
        if (userId.isBlank()) return
        launchServerCall { api ->
            syncSetUserBlocked(api, myUserId, userId, blocked)
        }
    }

    /**
     * Follow server sync, for the Block action (gap a): blocking
     * someone also unfollows them server-side — the profile keeps
     * its own local follow state, the room admin sheet has no follow
     * state at all, so both go through here.
     */
    fun setUserFollowed(userId: String, following: Boolean) {
        if (userId.isBlank()) return
        launchServerCall { api ->
            syncSetUserFollowed(api, myUserId, userId, following)
        }
    }

    /**
     * Global Block — server load half (gap b). Pulls the server
     * blocklist into [store] (union with the local list — an offline
     * block is never dropped by a load). Called when a room opens;
     * disconnected it does nothing.
     */
    fun refreshBlocklist(store: BlocklistStore) {
        launchServer { api ->
            runCatching { store.refreshFromServer(api, myUserId) }
        }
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
        // Flutter `seat_mute` addresses the seat, not the user: the
        // seat index is the user's position in the seated order
        // (owner first, then the rest sorted — same order as
        // [seatedRecipients]). Not seated = no server call to make.
        val seatedOrder = _uiState.value.seatedUserIds
            .sortedWith(compareBy<String>({ it != room.ownerUserId }, { it }))
        val seatIndex = seatedOrder.indexOf(userId)
        val makeMuted = userId !in _uiState.value.mutedUserIds
        _uiState.update {
            if (userId in it.mutedUserIds) {
                it.copy(mutedUserIds = it.mutedUserIds - userId)
            } else {
                it.copy(mutedUserIds = it.mutedUserIds + userId)
            }
        }
        if (seatIndex >= 0) {
            launchServerCall { api ->
                syncSetRoomControl(
                    api = api,
                    roomId = room.id,
                    userId = myUserId,
                    action = "seat_mute",
                    seatIndex = seatIndex,
                    targetUserId = userId,
                    muted = makeMuted,
                )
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
        val makeAdmin = userId !in _uiState.value.adminUserIds
        _uiState.update {
            if (userId in it.adminUserIds) {
                it.copy(adminUserIds = it.adminUserIds - userId)
            } else {
                it.copy(adminUserIds = it.adminUserIds + userId)
            }
        }
        // Server admin (Flutter `_setRoomAdmin`).
        launchServerCall { api ->
            syncSetRoomAdmin(api, room.id, myUserId, userId, makeAdmin)
        }
        return true
    }

    /** Lock / unlock a seat index locally. */
    fun toggleSeatLock(seatIndex: Int) {
        val makeLocked = seatIndex !in _uiState.value.lockedSeats
        _uiState.update {
            if (seatIndex in it.lockedSeats) {
                it.copy(lockedSeats = it.lockedSeats - seatIndex)
            } else {
                it.copy(lockedSeats = it.lockedSeats + seatIndex)
            }
        }
        // Server lock (Flutter `setRoomControl` `seat_lock`): a
        // server rejection reverts the optimistic local toggle.
        launchServerCall(
            call = { api ->
                syncSetRoomControl(
                    api = api,
                    roomId = room.id,
                    userId = myUserId,
                    action = "seat_lock",
                    seatIndex = seatIndex,
                    locked = makeLocked,
                )
            },
            onFailure = { toggleSeatLockLocalOnly(seatIndex) },
        )
    }

    /** Local-only lock flip (server-revert path for [toggleSeatLock]). */
    private fun toggleSeatLockLocalOnly(seatIndex: Int) {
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
        // Server resolve (Flutter seat-request approve).
        launchServerCall { api ->
            syncResolveSeatRequest(api, room.id, myUserId, userId, approved = true)
        }
    }

    /** Decline a seat request locally. */
    fun declineSeatRequest(userId: String) {
        _uiState.update { it.copy(seatRequests = it.seatRequests - userId) }
        // Server resolve (Flutter seat-request decline).
        launchServerCall { api ->
            syncResolveSeatRequest(api, room.id, myUserId, userId, approved = false)
        }
    }

    /** Invite a user to a seat locally (adds them to the invite list). */
    fun inviteToSeat(userId: String) {
        _uiState.update {
            if (userId in it.seatInvites) it else it.copy(
                seatInvites = it.seatInvites + userId,
            )
        }
        // Server invite (Flutter `setRoomControl` `seat_invite`):
        // the native invite carries no seat choice, so the first
        // free slot (seated count in seat order) is offered.
        val seatIndex = _uiState.value.seatedUserIds.size
        launchServerCall { api ->
            syncSetRoomControl(
                api = api,
                roomId = room.id,
                userId = myUserId,
                action = "seat_invite",
                targetUserId = userId,
                seatIndex = seatIndex,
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
                // The welcome-owner row must not come back after a
                // clear (Flutter `_applyWelcomeOwner` + `_welcomeSuppressed`).
                welcomeSuppressed = true,
            )
        }
        // Server clear (Flutter `_clearRoomChat`).
        launchServerCall { api ->
            syncClearRoomChat(api, room.id, myUserId)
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
        // Server game create (Flutter Lucky create): the local game
        // opens even when the server call fails — only the error shows.
        if (_uiState.value.luckyPhase == LuckyPhase.JOINING) {
            luckyDrawRequested = false
            val state = _uiState.value
            launchLuckyGameCall { api ->
                syncCreateLuckyGame(api, room.id, state.luckyPrice.toLong(), state.luckyRange)
            }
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
            // Draw deadline: connected + server game = ONE server draw
            // (guarded by [luckyDrawRequested]); local-only, no server
            // game, or an already-requested draw = the local draw (or
            // wait for the server answer — never draw twice).
            val gameId = state.luckyGameId
            if (backendApi != null && gameId != null && !luckyDrawRequested) {
                luckyDrawRequested = true
                launchLuckyGameCall { api -> syncDrawLuckyGame(api, room.id, gameId) }
            } else if (backendApi == null || gameId == null) {
                resolveLuckyDraw()
            }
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
        // Server join (Flutter Lucky join — tap a seat 0–9): my seat
        // is my position in the joined order. No server game yet =
        // local-only join, nothing to sync.
        val gameId = _uiState.value.luckyGameId
        if (gameId != null) {
            val seatIndex = _uiState.value.luckyJoinedIds.sorted().indexOf(myUserId)
            launchLuckyGameCall { api ->
                syncJoinLuckyGame(api, room.id, gameId, seatIndex)
            }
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
        // Server start (Flutter Lucky start — the server re-checks
        // wallets, drops anyone who spent the fee, then cuts coins).
        val gameId = _uiState.value.luckyGameId
        if (gameId != null) {
            launchLuckyGameCall { api -> syncStartLuckyGame(api, room.id, gameId) }
        }
        return true
    }

    /** Owner/admin may draw now instead of waiting out the 120s. */
    fun luckyDrawNow() {
        if (_uiState.value.luckyPhase != LuckyPhase.DRAWING) return
        if (!isLuckyStarter) {
            _uiState.update { it.copy(luckyError = "Only the room owner or an admin can draw.") }
            return
        }
        // Connected + server game = the server draw (once — the
        // deadline ticker shares the [luckyDrawRequested] guard).
        // Otherwise the local draw.
        val gameId = _uiState.value.luckyGameId
        if (backendApi != null && gameId != null) {
            if (luckyDrawRequested) return
            luckyDrawRequested = true
            launchLuckyGameCall { api -> syncDrawLuckyGame(api, room.id, gameId) }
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
        val gameId = _uiState.value.luckyGameId
        val wasJoining = _uiState.value.luckyPhase == LuckyPhase.JOINING
        luckyDrawRequested = false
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
                luckyGameId = null,
            )
        }
        // Server cancel (Flutter Lucky cancel — creator, joining only).
        if (wasJoining && gameId != null) {
            launchLuckyGameCall { api -> syncCancelLuckyGame(api, room.id, gameId) }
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
        // Server pouch create (coins cut at create, deduped by a
        // fresh request id per attempt — see BackendApi).
        launchServer { api ->
            val result = syncCreatePouch(api, room.id, myUserId, totalCoins.toLong(), slots)
            if (result == null) {
                setServerError(null)
            } else if (!result.ok) {
                setServerError(result.error)
            }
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
        // Server pouch claim (random split of the remaining coins).
        launchServer { api ->
            val result = syncClaimPouch(api, room.id, myUserId)
            if (result == null) {
                setServerError(null)
            } else if (!result.ok) {
                setServerError(result.error)
            }
        }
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
        // Server rocket reward claim (per-level tier reward).
        launchServer { api ->
            val result = syncClaimRocketReward(api, room.id, _uiState.value.rocketLevel)
            if (result == null) {
                setServerError(null)
            } else if (!result.ok) {
                setServerError(result.error)
            }
        }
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

    // ---- Batch 1a: server refresh + server-backed actions ----
    //
    // Flutter parity: `_loadRoomSeparate` (6s poll fan-out: members /
    // messages / controls / gift-events / settings / ranking /
    // banners) + `_loadRoomMembers` / `_loadRoomMessages` /
    // `_applyGlobalBanners` / join-mode + join-requests / BGM get /
    // Lucky game get / pouch get / rocket-reward status. One call
    // loads the whole room from the server into [RoomUiState] through
    // the pure `withXxxApplied` transitions below (see
    // [syncRoomFromServer] — the testable unit). Disconnected this is
    // a no-op; a null/error response keeps last-known state and sets
    // only the small [RoomUiState.serverError].

    /**
     * Loads the whole room from the server (members, controls,
     * settings, messages, gift ranking/events, banners, join mode +
     * requests, BGM, blacklist, Lucky game, pouch, rocket status).
     * Runs once from `init` when a client is attached. Disconnected
     * it returns immediately — local placeholders stay exactly as
     * they were. Snapshot semantics (like Flutter's fan-out
     * `setState`s): the fetched state replaces the snapshot taken at
     * call time; my own just-sent chat lines are merged back in by
     * [RoomUiState.withMessagesApplied] so a refresh can never eat
     * them. `isLoading` is true only while the fetch runs.
     */
    fun refreshRoom() {
        val api = backendApi ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val knownMemberIds = _uiState.value.memberCosmetics.keys
                val result = syncRoomFromServer(
                    api = api,
                    roomId = room.id,
                    userId = myUserId,
                    state = _uiState.value,
                    giftEventsAfter = giftEventsAfter,
                    // Speed (2026-12-15): seat/DP/naam/lock/chat aate
                    // hi screen par — banner/ranking jaise slow call
                    // ka wait nahi. Meri optimistic seat + unmute
                    // beech me aaya ho to wo jeetega, gayab nahi hoga.
                    onCritical = { critical ->
                        _uiState.update { live ->
                            mergeCriticalRoomState(live, critical, myUserId)
                        }
                    },
                )
                // Arrival entry effect: jo member pehli baar dikha
                // (pehla load nahi — tab sab purane hain) aur VIP1-18
                // hai ya entry/vehicle equipped hai, uska entry
                // effect chalega. Pehle dusre user ka entry kabhi
                // dikhta hi nahi tha.
                if (knownMemberIds.isNotEmpty()) {
                    result.state.memberCosmetics
                        .filterKeys { it !in knownMemberIds && it != myUserId }
                        .forEach { (userId, cosmetics) ->
                            val emoji = entryEmojiFor(
                                cosmetics.entryId, cosmetics.vehicleId, cosmetics.vipLevel,
                            )
                            if (emoji.isNotBlank()) {
                                showEntryEffect(
                                    userName = result.state.memberNames[userId] ?: "Guest",
                                    vehicleEmoji = emoji,
                                    userId = userId,
                                    vipLevel = cosmetics.vipLevel,
                                    videoKey = entryVideoKeyFor(
                                        cosmetics.entryVideoKey,
                                        cosmetics.vehicleVideoKey,
                                        cosmetics.vipLevel,
                                    ),
                                )
                            }
                        }
                }
                giftEventsAfter = maxOf(giftEventsAfter, result.giftEventsAfter)
                // Refresh chalte hue maine khud unmute kiya ho to
                // purana snapshot use wapas mute nahi karega: naya
                // local unmute (stamp snapshot se naya) jeetega.
                val live = _uiState.value
                val keepLocalUnmute =
                    live.lastLocalUnmuteAtMillis > result.state.lastLocalUnmuteAtMillis &&
                        !live.muted
                val keepLiveSeat = live.mySeatTakenAtMillis > result.state.mySeatTakenAtMillis &&
                    myUserId in live.seatedUserIds && myUserId !in result.state.seatedUserIds
                _uiState.value = result.state.copy(
                    seatedUserIds = if (keepLiveSeat) {
                        result.state.seatedUserIds + myUserId
                    } else {
                        result.state.seatedUserIds
                    },
                    seatIndexByUserId = if (keepLiveSeat) {
                        result.state.seatIndexByUserId +
                            (myUserId to (live.seatIndexByUserId[myUserId] ?: 0))
                    } else {
                        result.state.seatIndexByUserId
                    },
                    mySeatTakenAtMillis = maxOf(
                        live.mySeatTakenAtMillis,
                        result.state.mySeatTakenAtMillis,
                    ),
                    muted = if (keepLocalUnmute) false else result.state.muted,
                    lastLocalUnmuteAtMillis = maxOf(
                        live.lastLocalUnmuteAtMillis,
                        result.state.lastLocalUnmuteAtMillis,
                    ),
                    mutedUserIds = if (keepLocalUnmute) {
                        mutedIdsWithUnmuteGrace(
                            serverMutedUserIds = result.state.mutedUserIds,
                            myUserId = myUserId,
                            localMuted = false,
                            lastLocalUnmuteAtMillis = live.lastLocalUnmuteAtMillis,
                            nowMillis = System.currentTimeMillis(),
                        )
                    } else {
                        result.state.mutedUserIds
                    },
                    isLoading = true,
                    serverError = if (result.failed) {
                        mapServerError(result.error)
                    } else {
                        null
                    },
                )
                // Server gift events -> jeevant shows (first load is
                // history baseline; later loads are live gifts).
                applyServerGiftEvents(result.giftEvents)
            } catch (_: Exception) {
                // A refresh must never crash the room: keep last-known
                // state and show the generic error.
                setServerError(null)
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    /**
     * Saves the current room settings to the server (Flutter
     * `_saveRoomConfiguration`). The settings sheet has no save
     * button yet, so no UI calls this today — it is the wired call
     * site for the Batch 2 sheet save. The individual setters above
     * stay local-only (a stepper tap must not fire a server save).
     */
    fun saveRoomSettings() {
        val state = _uiState.value
        launchServerCall { api ->
            syncSaveRoomSettings(
                api = api,
                roomId = room.id,
                userId = myUserId,
                name = state.roomName,
                seatCount = state.seatCount,
                locked = state.isPrivate,
                announcement = state.announcement,
                themeId = state.themeId,
                partyMode = state.roomMode,
            )
        }
    }

    /**
     * Chat-ban a user (Flutter `_setChatBan` — `setRoomControl`
     * `chat_ban`). Owner-or-admin ONLY; returns false when the caller
     * may not ban — no change. There was no VM function for this
     * before (audit §2 row 22); the room blacklist page (Batch 2)
     * will call it.
     */
    fun setChatBan(userId: String, banned: Boolean): Boolean {
        if (!canManageRoom(isRoomOwner, myUserId in _uiState.value.adminUserIds)) return false
        _uiState.update {
            if (banned) {
                it.copy(chatBannedUserIds = it.chatBannedUserIds + userId)
            } else {
                it.copy(chatBannedUserIds = it.chatBannedUserIds - userId)
            }
        }
        launchServerCall { api ->
            syncSetRoomControl(
                api = api,
                roomId = room.id,
                userId = myUserId,
                action = "chat_ban",
                targetUserId = userId,
                banned = banned,
            )
        }
        return true
    }

    /**
     * Request a seat from the room (listener-side flow, Flutter
     * seat-request). Server-only call — nothing changes locally
     * until the owner approves ([approveSeatRequest]); a failure
     * shows only the small server error.
     */
    fun requestSeat(seatIndex: Int) {
        launchServerCall { api ->
            syncRequestSeat(api, room.id, myUserId, seatIndex)
        }
    }

    /**
     * Answer an incoming seat invite (Flutter `seat_invite_respond`).
     * Disconnected there is no invite to answer. On accept the
     * server seats me ([sitDown] runs only after the server says
     * ok); on decline the invite is just cleared.
     */
    fun respondToSeatInvite(accepted: Boolean) {
        val api = backendApi ?: return
        viewModelScope.launch {
            val result = try {
                syncSetRoomControl(
                    api = api,
                    roomId = room.id,
                    userId = myUserId,
                    action = "seat_invite_respond",
                    accepted = accepted,
                )
            } catch (_: Exception) {
                RoomCallResult.Failed(null)
            }
            if (result is RoomCallResult.Failed) {
                setServerError(result.error)
                return@launch
            }
            _uiState.update { it.copy(incomingSeatInviteSeat = null) }
            if (accepted) sitDown()
        }
    }

    /** Approve a pending join request (Flutter resolve `approve`). */
    fun approveJoinRequest(userId: String) {
        resolveJoinRequest(userId, "approve")
    }

    /** Decline a pending join request (Flutter resolve `reject`). */
    fun declineJoinRequest(userId: String) {
        resolveJoinRequest(userId, "reject")
    }

    private fun resolveJoinRequest(userId: String, action: String) {
        _uiState.update {
            it.copy(joinRequests = it.joinRequests.filter { row -> row.userId != userId })
        }
        launchServerCall { api ->
            syncResolveJoinRequest(api, room.id, userId, action)
        }
    }

    /**
     * Applies one Lucky-game server response (create / get / join /
     * start / draw / cancel). Null = transport failure, `!ok` =
     * server error — both keep local state and show only the mapped
     * error. An ok response syncs the game (players, pot, phase)
     * through [RoomUiState.withLuckyGameApplied]; a finished game
     * also applies the server winner (payout + record + chat line)
     * when the local game was still drawing — the local random draw
     * never runs alongside the server one.
     */
    private fun applyLuckyGameResult(result: LuckyGameResponse?) {
        if (result == null) {
            setServerError(null)
            return
        }
        if (!result.ok) {
            setServerError(result.error)
            return
        }
        val game = result.game
        val wasDrawing = _uiState.value.luckyPhase == LuckyPhase.DRAWING
        _uiState.update { it.withLuckyGameApplied(result) }
        if (wasDrawing && game != null && game.status == "finished") {
            applyLuckyGameFinished(game)
        }
    }

    /** Fires one Lucky-game server call and applies its result. */
    private fun launchLuckyGameCall(call: suspend (BackendApi) -> LuckyGameResponse?) {
        val api = backendApi ?: return
        viewModelScope.launch {
            val result = try {
                call(api)
            } catch (_: Exception) {
                null
            }
            applyLuckyGameResult(result)
        }
    }

    /**
     * Applies a finished server Lucky game: winner payout split
     * (90% winner / 5% owner / 5% company, same [luckySplit] as the
     * local draw), a records entry, and a chat line. My own win is
     * credited to the local wallet — the mirror of the server-side
     * credit, exactly like the local draw does.
     */
    private fun applyLuckyGameFinished(game: LuckyGameState) {
        val winnerId = game.winnerUserId ?: return
        val split = luckySplit(game.pot)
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
                            pot = game.pot,
                            winnerAmount = split.winner,
                            timeMillis = System.currentTimeMillis(),
                        ),
                    ) + it.luckyRecords
                    ).take(5),
            )
        }
        addSystemMessage(
            "Lucky Number winner: $winnerName — ${split.winner} coins " +
                "(owner ${split.roomOwner}, company ${split.company}).",
        )
    }

    /**
     * Broadcasts the currently selected BGM track to the room
     * (Flutter BGM broadcast — metadata only, songs stay local).
     * Skipped when not broadcasting or when there is no song.
     */
    private fun broadcastCurrentBgmTrack() {
        val state = _uiState.value
        if (!state.bgmBroadcast) return
        val song = _bgmSongs.value.getOrNull(state.bgmTrackIndex) ?: return
        launchServerCall { api ->
            syncBroadcastBgm(api, room.id, song.title, song.singer)
        }
    }

    companion object {
        fun factory(
            room: RoomItem,
            appState: AppState,
            backendApi: BackendApi? = null,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(RoomViewModel::class.java)) {
                        return RoomViewModel(room, appState, backendApi) as T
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

/** A banned user — or a user whose timed kick has not expired yet — cannot sit down. */
fun canSitDown(
    banned: Set<String>,
    userId: String,
    timedKicks: Map<String, Long>,
    nowMillis: Long,
): Boolean = userId !in banned && !isKickActive(timedKicks, userId, nowMillis)

/**
 * Kick durations (VybeD kick popup: 2hrs / 24hrs / 7days /
 * Permanent). [millis] is the kick length; null = Permanent (a room
 * ban, not a timed kick — no expiry).
 */
enum class KickDuration(val label: String, val millis: Long?) {
    HOURS_2("2hrs", 2L * 60L * 60L * 1000L),
    HOURS_24("24hrs", 24L * 60L * 60L * 1000L),
    DAYS_7("7days", 7L * 24L * 60L * 60L * 1000L),
    PERMANENT("Permanent", null),
}

/** Kick expiry for [duration] from [nowMillis]; null for Permanent. */
fun kickUntilMillis(duration: KickDuration, nowMillis: Long): Long? =
    duration.millis?.let { nowMillis + it }

/** Records a timed kick (re-kicking refreshes the expiry). */
fun applyTimedKick(
    kicks: Map<String, Long>,
    userId: String,
    untilMillis: Long,
): Map<String, Long> = kicks + (userId to untilMillis)

/** Drops expired timed kicks (expiry <= now). */
fun pruneExpiredKicks(kicks: Map<String, Long>, nowMillis: Long): Map<String, Long> =
    kicks.filterValues { it > nowMillis }

/** True when [userId] has a timed kick that has not expired yet. */
fun isKickActive(kicks: Map<String, Long>, userId: String, nowMillis: Long): Boolean =
    (kicks[userId] ?: 0L) > nowMillis

/**
 * Seats a members refresh may show: banned users and users with an
 * unexpired timed kick are dropped, so a refresh can never re-seat
 * someone who was kicked or banned.
 */
fun filterKickedSeats(
    seated: Set<String>,
    banned: Set<String>,
    timedKicks: Map<String, Long>,
    nowMillis: Long,
): Set<String> =
    seated.filter { it !in banned && !isKickActive(timedKicks, it, nowMillis) }.toSet()

// ---------------------------------------------------------------------------
// Batch 1a — server wiring: testable core (pure JVM, no Android runtime)
// ---------------------------------------------------------------------------
//
// The ViewModel methods above are thin shells over these helpers:
// the local apply runs first (same return values, same taps), then
// the matching [BackendApi] call fires when a client is attached.
// Everything here is `internal` so the unit tests can drive it with
// a fake [BackendApi] — the ViewModel itself needs an Android
// Context (AppState) and cannot be built in a plain JVM test (same
// reason the existing room tests only pin pure transitions).
//
// Failure contract (mirrors the BackendApi doc): a null response or
// `ok == false` keeps last-known state and surfaces only a small
// mapped error ([mapServerError]) — never raw JSON, never a crash.
// A null client means "disconnected": the call is never made and the
// local behaviour is exactly what it was before this batch.

/** Result of one server action call. */
internal sealed interface RoomCallResult {
    /** No client attached — local-only, nothing to sync. */
    object LocalOnly : RoomCallResult

    /** Server answered `ok == true`. */
    object Ok : RoomCallResult

    /** Server answered null / `ok == false` / transport threw. */
    data class Failed(val error: String?) : RoomCallResult
}

/**
 * Runs one [BackendApi] call and maps it to a [RoomCallResult].
 * [isOk]/[errorOf] read the response's `ok`/`error` fields, so any
 * response type works. A null client never runs [call] (returns
 * [RoomCallResult.LocalOnly]); a throw or a null response is
 * [RoomCallResult.Failed] with no code (generic error text).
 */
internal suspend fun <T> syncRoomResult(
    api: BackendApi?,
    call: suspend (BackendApi) -> T?,
    isOk: (T) -> Boolean,
    errorOf: (T) -> String?,
): RoomCallResult {
    val backend = api ?: return RoomCallResult.LocalOnly
    val response = try {
        call(backend)
    } catch (_: Exception) {
        return RoomCallResult.Failed(null)
    }
    if (response == null) return RoomCallResult.Failed(null)
    return if (isOk(response)) {
        RoomCallResult.Ok
    } else {
        RoomCallResult.Failed(errorOf(response))
    }
}

/** [syncRoomResult] for the common `{ok, error}` ([OkResponse]) calls. */
internal suspend fun syncRoomCall(
    api: BackendApi?,
    call: suspend (BackendApi) -> OkResponse?,
): RoomCallResult =
    syncRoomResult(api, call, { it.ok }, { it.error })

/**
 * Runs one [BackendApi] read and returns its response, or null when
 * there is no client, the transport failed, or the server answered
 * null. Callers treat null as "keep last-known state".
 */
internal suspend fun <T> fetchRoomCall(
    api: BackendApi?,
    call: suspend (BackendApi) -> T?,
): T? {
    val backend = api ?: return null
    return try {
        call(backend)
    } catch (_: Exception) {
        null
    }
}

// ---- One sync helper per wired call site (Flutter name in the doc) ----

/** Flutter `_takeSeatDirect` — native-api `POST /api/rooms/:id/seats/take`. */
internal suspend fun syncTakeSeat(
    api: BackendApi?,
    roomId: String,
    userId: String,
    seatIndex: Int,
    micMuted: Boolean,
): RoomCallResult =
    syncRoomCall(api) { it.setSeat(roomId, userId, seatIndex, micMuted) }

/** Flutter `_leaveMySeat` — `setSeat(null)`. */
internal suspend fun syncLeaveSeat(
    api: BackendApi?,
    roomId: String,
    userId: String,
    micMuted: Boolean,
): RoomCallResult =
    syncRoomCall(api) { it.setSeat(roomId, userId, null, micMuted) }

/** Flutter seat-request — native-api `POST /api/rooms/:id/seats/request`. */
internal suspend fun syncRequestSeat(
    api: BackendApi?,
    roomId: String,
    userId: String,
    seatIndex: Int,
): RoomCallResult =
    syncRoomCall(api) { it.requestRoomSeat(roomId, userId, seatIndex) }

/** Flutter seat-request approve/decline. */
internal suspend fun syncResolveSeatRequest(
    api: BackendApi?,
    roomId: String,
    userId: String,
    targetUserId: String,
    approved: Boolean,
): RoomCallResult =
    syncRoomCall(api) { it.resolveRoomSeatRequest(roomId, userId, targetUserId, approved) }

/** Flutter `_setRoomAdmin`. */
internal suspend fun syncSetRoomAdmin(
    api: BackendApi?,
    roomId: String,
    actorUserId: String,
    targetUserId: String,
    admin: Boolean,
): RoomCallResult =
    syncRoomCall(api) { it.setRoomAdmin(roomId, actorUserId, targetUserId, admin) }

/** Flutter `_removeRoomMember` (kick `ban = false`, ban `ban = true`). */
internal suspend fun syncRemoveRoomMember(
    api: BackendApi?,
    roomId: String,
    actorUserId: String,
    targetUserId: String,
    ban: Boolean,
): RoomCallResult =
    syncRoomCall(api) { it.removeRoomMember(roomId, actorUserId, targetUserId, ban) }

/**
 * Flutter `setRoomControl` — one helper for every control action:
 * `seat_lock` / `seat_invite` / `seat_invite_respond` / `seat_mute` /
 * `chat_ban` / `vip_only` / `public_screen`. Only the args the action
 * needs are passed; the rest stay null (the Worker ignores them).
 */
internal suspend fun syncSetRoomControl(
    api: BackendApi?,
    roomId: String,
    userId: String,
    action: String,
    seatIndex: Int? = null,
    targetUserId: String? = null,
    enabled: Boolean? = null,
    locked: Boolean? = null,
    muted: Boolean? = null,
    banned: Boolean? = null,
    accepted: Boolean? = null,
    micMode: String? = null,
    vipOnly: Int? = null,
): RoomCallResult =
    syncRoomResult(
        api = api,
        call = {
            it.setRoomControl(
                roomId = roomId,
                userId = userId,
                action = action,
                seatIndex = seatIndex,
                targetUserId = targetUserId,
                enabled = enabled,
                locked = locked,
                muted = muted,
                banned = banned,
                accepted = accepted,
                micMode = micMode,
                vipOnly = vipOnly,
            )
        },
        isOk = { it.ok },
        errorOf = { it.error },
    )

/** Flutter `_saveRoomConfiguration` — `POST /api/rooms/:id/settings`. */
internal suspend fun syncSaveRoomSettings(
    api: BackendApi?,
    roomId: String,
    userId: String,
    name: String,
    seatCount: Int,
    locked: Boolean,
    announcement: String,
    themeId: String,
    partyMode: String,
): RoomCallResult =
    syncRoomCall(api) {
        it.saveRoomSettings(
            roomId = roomId,
            userId = userId,
            name = name,
            seatCount = seatCount,
            locked = locked,
            announcement = announcement,
            themeId = themeId,
            partyMode = partyMode,
            roomMode = "voice",
        )
    }

/** Flutter join-mode save — `POST /api/rooms/:id/join-mode`. */
internal suspend fun syncSetJoinMode(
    api: BackendApi?,
    roomId: String,
    joinMode: String,
): RoomCallResult =
    syncRoomCall(api) { it.setRoomJoinMode(roomId, joinMode) }

/** Flutter `_sendInlineMessage` — `POST /api/rooms/:id/messages`. */
internal suspend fun syncSendRoomMessage(
    api: BackendApi?,
    roomId: String,
    userId: String,
    text: String,
    onMasked: (String) -> Unit = {},
): RoomCallResult {
    val backend = api ?: return RoomCallResult.LocalOnly
    val response = try {
        backend.sendRoomMessage(roomId, userId, text)
    } catch (_: Exception) {
        return RoomCallResult.Failed(null)
    } ?: return RoomCallResult.Failed(null)
    // First abusive message (2026-12-21): it went masked and the
    // 2-hour chat ban started now — surface the ban notice at
    // once through the same small-notice path as a failure.
    if (response.ok && response.chatBanned) {
        response.message?.text?.takeIf { it.isNotBlank() }?.let(onMasked)
        return RoomCallResult.Failed("chat_banned")
    }
    return if (response.ok) {
        RoomCallResult.Ok
    } else {
        RoomCallResult.Failed(response.error)
    }
}

/** Flutter `_clearRoomChat` — `POST /api/rooms/:id/messages/clear`. */
internal suspend fun syncClearRoomChat(
    api: BackendApi?,
    roomId: String,
    userId: String,
): RoomCallResult =
    syncRoomCall(api) { it.clearRoomChat(roomId, userId) }

/** Flutter join-request resolve (`approve` / `reject`). */
internal suspend fun syncResolveJoinRequest(
    api: BackendApi?,
    roomId: String,
    targetUserId: String,
    action: String,
): RoomCallResult =
    syncRoomCall(api) { it.resolveJoinRequest(roomId, targetUserId, action) }

/** Room blacklist unblock — `POST /api/rooms/:id/blacklist`. */
internal suspend fun syncUnblockRoomMember(
    api: BackendApi?,
    roomId: String,
    targetUserId: String,
): RoomCallResult =
    syncRoomCall(api) { it.unblockRoomMember(roomId, targetUserId) }

/** Global Block — `POST /api/social/block` (block / unblock). */
internal suspend fun syncSetUserBlocked(
    api: BackendApi?,
    userId: String,
    targetUserId: String,
    blocked: Boolean,
): RoomCallResult =
    syncRoomResult(
        api = api,
        call = { it.setUserBlocked(userId, targetUserId, blocked) },
        isOk = { it.ok },
        errorOf = { it.error },
    )

/** Global follow — `POST /api/social/follow` (follow / unfollow). */
internal suspend fun syncSetUserFollowed(
    api: BackendApi?,
    userId: String,
    targetUserId: String,
    following: Boolean,
): RoomCallResult =
    syncRoomResult(
        api = api,
        call = { it.setUserFollow(userId, targetUserId, following) },
        isOk = { it.ok },
        errorOf = { it.error },
    )

/** Flutter BGM broadcast — `POST /api/rooms/:id/bgm` (metadata only). */
internal suspend fun syncBroadcastBgm(
    api: BackendApi?,
    roomId: String,
    songTitle: String,
    singer: String,
): RoomCallResult =
    syncRoomCall(api) { it.broadcastRoomBgm(roomId, songTitle, singer) }

/** Flutter BGM stop — `POST /api/rooms/:id/bgm/stop`. */
internal suspend fun syncStopBgm(
    api: BackendApi?,
    roomId: String,
): RoomCallResult =
    syncRoomCall(api) { it.stopRoomBgm(roomId) }

/** Flutter Lucky create — `POST /api/rooms/:id/lucky-game`. */
internal suspend fun syncCreateLuckyGame(
    api: BackendApi?,
    roomId: String,
    price: Long,
    range: String,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.createLuckyGame(roomId, price, range) }

/** Flutter Lucky current game — `GET /api/rooms/:id/lucky-game`. */
internal suspend fun syncGetLuckyGame(
    api: BackendApi?,
    roomId: String,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.getLuckyGame(roomId) }

/** Flutter Lucky join — `POST .../lucky-game/:gameId/join` (seat 0–9). */
internal suspend fun syncJoinLuckyGame(
    api: BackendApi?,
    roomId: String,
    gameId: String,
    seatIndex: Int,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.joinLuckyGame(roomId, gameId, seatIndex) }

/** Flutter Lucky start — `POST .../lucky-game/:gameId/start`. */
internal suspend fun syncStartLuckyGame(
    api: BackendApi?,
    roomId: String,
    gameId: String,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.startLuckyGame(roomId, gameId) }

/** Flutter Lucky draw — `POST .../lucky-game/:gameId/draw`. */
internal suspend fun syncDrawLuckyGame(
    api: BackendApi?,
    roomId: String,
    gameId: String,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.drawLuckyGame(roomId, gameId) }

/** Flutter Lucky cancel — `POST .../lucky-game/:gameId/cancel`. */
internal suspend fun syncCancelLuckyGame(
    api: BackendApi?,
    roomId: String,
    gameId: String,
): LuckyGameResponse? =
    fetchRoomCall(api) { it.cancelLuckyGame(roomId, gameId) }

/** Lucky pouch create — `POST /api/rooms/:id/lucky-pouch`. */
internal suspend fun syncCreatePouch(
    api: BackendApi?,
    roomId: String,
    userId: String,
    totalCoins: Long,
    slots: Int,
): CreateLuckyPouchResponse? =
    fetchRoomCall(api) { it.createRoomLuckyPouch(roomId, userId, totalCoins, slots) }

/** Lucky pouch claim — `POST /api/rooms/:id/lucky-pouch/claim`. */
internal suspend fun syncClaimPouch(
    api: BackendApi?,
    roomId: String,
    userId: String,
): ClaimLuckyPouchResponse? =
    fetchRoomCall(api) { it.claimRoomLuckyPouch(roomId, userId) }

/** Rocket reward status — `GET /api/rooms/:id/rocket-reward?level=`. */
internal suspend fun syncRocketRewardStatus(
    api: BackendApi?,
    roomId: String,
    rocketLevel: Int,
): RocketRewardResponse? =
    fetchRoomCall(api) { it.roomRocketRewardStatus(roomId, rocketLevel) }

/** Rocket reward claim — `POST /api/rooms/:id/rocket-reward/claim`. */
internal suspend fun syncClaimRocketReward(
    api: BackendApi?,
    roomId: String,
    rocketLevel: Int,
): RocketRewardResponse? =
    fetchRoomCall(api) { it.claimRoomRocketReward(roomId, rocketLevel) }

/** Server join-mode string -> local [JoinMode] (unknown -> DIRECT). */
internal fun joinModeFromServer(mode: String): JoinMode = when (mode.lowercase()) {
    "approval" -> JoinMode.APPROVAL
    "prohibit" -> JoinMode.PROHIBIT
    else -> JoinMode.DIRECT
}

/** Local [JoinMode] -> server join-mode string. */
internal fun joinModeToServer(mode: JoinMode): String = when (mode) {
    JoinMode.DIRECT -> "direct"
    JoinMode.APPROVAL -> "approval"
    JoinMode.PROHIBIT -> "prohibit"
}

/** Server Lucky status -> local [LuckyPhase] (unknown -> null, keep). */
internal fun luckyPhaseFromServer(status: String): LuckyPhase? = when (status.lowercase()) {
    "joining" -> LuckyPhase.JOINING
    "drawing" -> LuckyPhase.DRAWING
    "finished" -> LuckyPhase.DONE
    "cancelled" -> LuckyPhase.IDLE
    else -> null
}

// ---- Pure server-response -> state transitions (one per refresh area) ----
// Every one returns `this` unchanged on a null response, `ok == false`,
// or an empty payload — that IS the "keep last-known state" rule.

/** Local unmute ke baad stale poll kitni der auto-mute nahi karega. */
internal const val LOCAL_UNMUTE_GRACE_MILLIS: Long = 10_000L

/**
 * Members poll ke muted set par local-unmute grace: maine abhi
 * (10 second ke andar) khud unmute kiya hai aur local state abhi
 * bhi unmuted hai, to poll ka purana `mic_muted=1` meri seat ko
 * auto-mute nahi karega — mera id set se hat jata hai. Grace khatam
 * hone par, ya maine khud dobara mute kiya ho to, server ki baat
 * hi chalegi (owner/admin mute bhi tabhi dikhega). Dusre users par
 * koi asar nahi.
 */
internal fun mutedIdsWithUnmuteGrace(
    serverMutedUserIds: Set<String>,
    myUserId: String,
    localMuted: Boolean,
    lastLocalUnmuteAtMillis: Long,
    nowMillis: Long,
): Set<String> {
    if (localMuted || myUserId.isBlank() || lastLocalUnmuteAtMillis <= 0L) {
        return serverMutedUserIds
    }
    val sinceUnmute = nowMillis - lastLocalUnmuteAtMillis
    return if (sinceUnmute in 0..LOCAL_UNMUTE_GRACE_MILLIS) {
        serverMutedUserIds - myUserId
    } else {
        serverMutedUserIds
    }
}

/** Flutter `_applyRoomMembers`: rows -> seats, admins, mutes, bans, names. */
internal fun RoomUiState.withMembersApplied(
    response: RoomMembersResponse?,
    myUserId: String = "",
    nowMillis: Long = System.currentTimeMillis(),
): RoomUiState {
    if (response == null || !response.ok) return this
    val serverSeatIndex = response.members
        .filter { it.seatIndex != null || it.isOwner }
        .associate { it.userId to (it.seatIndex ?: 0) }
    // Optimistic grace: maine abhi seat li hai aur server row me
    // seat abhi nahi aayi — meri DP/naam seat par turant rahega,
    // stale poll use 20 second gayab nahi karega.
    val keepMySeat = myUserId.isNotBlank() && myUserId in seatedUserIds &&
        myUserId !in serverSeatIndex &&
        nowMillis - mySeatTakenAtMillis in 0..15_000L
    return copy(
        seatIndexByUserId = if (keepMySeat) {
            serverSeatIndex + (myUserId to (seatIndexByUserId[myUserId] ?: 0))
        } else {
            serverSeatIndex
        },
        // Seated = a seat index, or the room owner (seat 0 by
        // convention — the owner row may carry no seat index).
        // Banned / timed-kicked users are dropped: a refresh can
        // never re-seat someone who was kicked or banned.
        seatedUserIds = filterKickedSeats(
            seated = response.members
                .filter { it.seatIndex != null || it.isOwner }
                .map { it.userId }
                .toSet() + if (keepMySeat) setOf(myUserId) else emptySet(),
            banned = bannedUserIds,
            timedKicks = timedKickedUntilMillis,
            nowMillis = System.currentTimeMillis(),
        ),
        adminUserIds = response.members.filter { it.isAdmin }.map { it.userId }.toSet(),
        mutedUserIds = mutedIdsWithUnmuteGrace(
            serverMutedUserIds = response.members
                .filter { it.micMuted }.map { it.userId }.toSet(),
            myUserId = myUserId,
            localMuted = muted,
            lastLocalUnmuteAtMillis = lastLocalUnmuteAtMillis,
            nowMillis = nowMillis,
        ),
        chatBannedUserIds = response.members.filter { it.chatBanned }.map { it.userId }.toSet(),
        // VIP per member (seated + audience) — speaking ring, frame,
        // chat tag aur entry effect sab isi se chalte hain.
        vipLevelByUserId = response.members
            .associate { it.userId to it.activeVipLevel },
        // Equipped frame / vehicle / entry / bubble + DP per member —
        // pehle ye fields drop ho jate the, isliye dusre user ka
        // frame/entry/bubble/DP kabhi dikhta hi nahi tha.
        memberCosmetics = response.members.associate { member ->
            member.userId to MemberCosmetics(
                vipLevel = member.activeVipLevel,
                avatarKey = member.avatarKey?.takeIf { it.isNotBlank() },
                frameId = member.activeFrameId?.takeIf { it.isNotBlank() },
                frameAssetKey = member.activeFrameAssetKey?.takeIf { it.isNotBlank() },
                vehicleId = member.activeVehicleId?.takeIf { it.isNotBlank() },
                entryId = member.activeEntryId?.takeIf { it.isNotBlank() },
                bubbleId = member.activeBubbleId?.takeIf { it.isNotBlank() },
                vehicleVideoKey = member.activeVehicleVideoKey?.takeIf { it.isNotBlank() },
                entryVideoKey = member.activeEntryVideoKey?.takeIf { it.isNotBlank() },
            )
        },
        memberNames = response.members.mapNotNull { member ->
            member.displayName?.takeIf { it.isNotBlank() }?.let { member.userId to it }
        }.toMap(),
    )
}

/** Flutter controls load: locks, seat requests, mic mode, public screen, invite. */
internal fun RoomUiState.withControlsApplied(
    response: RoomControlsResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(
        lockedSeats = response.seatControls.filter { it.locked }.map { it.seatIndex }.toSet(),
        seatRequests = response.seatRequests.map { it.userId },
        publicScreenEnabled = response.publicScreenEnabled,
        micMode = response.micMode,
        incomingSeatInviteSeat = response.seatInvite?.seatIndex,
    )
}

/** Flutter settings load: name, seats, announcement, theme, VIP-only. */
internal fun RoomUiState.withSettingsApplied(
    response: RoomSettingsResponse?,
): RoomUiState {
    val settings = response?.settings
    if (response == null || !response.ok || settings == null) return this
    return copy(
        roomName = settings.name.ifBlank { roomName },
        seatCount = settings.seatCount.coerceIn(8, 42),
        announcement = settings.announcement,
        // Unknown server ids (e.g. "dark") fall back to OFFICIAL —
        // the theme can never show and then vanish (same rule as
        // [RoomViewModel.setTheme]).
        themeId = normalizeThemeId(settings.themeId),
        roomMode = settings.partyMode.ifBlank { roomMode },
        vipOnlyLevel = settings.vipOnly,
        publicScreenEnabled = settings.publicScreenEnabled,
    )
}

/**
 * Flutter `_applyRoomMessages`: server rows replace the chat list,
 * but my own just-sent lines (not on the server yet) and the local
 * system lines (welcome / cleared notes) are kept, so a refresh can
 * never eat a message I just sent. Empty server list = keep
 * last-known (a cleared room is handled by [RoomViewModel.clearChat]).
 */
internal fun RoomUiState.withMessagesApplied(
    response: RoomMessagesResponse?,
    myUserId: String,
): RoomUiState {
    if (response == null || !response.ok || response.messages.isEmpty()) return this
    val serverTexts = response.messages.map { it.text }.toSet()
    val keptMine = messages.filter { it.isMine && it.text !in serverTexts }
    val keptSystem = messages.filter { it.isSystem }
    return copy(
        messages = keptSystem + keptMine + response.messages.map { row ->
            LocalChatMessage(
                senderName = row.displayName?.takeIf { it.isNotBlank() } ?: "Guest",
                text = row.text,
                isMine = row.userId == myUserId,
                // Sender id drives the blocked-user chat filter
                // (Global Block gap d) — without it a blocked user's
                // server lines could never be hidden.
                senderId = row.userId,
                bubbleId = row.activeBubbleId?.takeIf { it.isNotBlank() },
                bubbleAssetKey = row.activeBubbleAssetKey?.takeIf { it.isNotBlank() },
                avatarKey = row.avatarKey?.takeIf { it.isNotBlank() },
                vipLevel = row.activeVipLevel,
            )
        },
    )
}

/** Room gift ranking (server rows replace the local list). */
internal fun RoomUiState.withGiftRankingApplied(
    response: RoomGiftRankingResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(giftRanking = response.ranking)
}

/**
 * Room gift-events poll: other users' gifts become system chat lines
 * (my own sends already have a local line — never duplicated).
 * The count grows by every event applied.
 */
internal fun RoomUiState.withGiftEventsApplied(
    response: RoomGiftEventsResponse?,
    myUserId: String,
): RoomUiState {
    if (response == null || !response.ok || response.events.isEmpty()) return this
    // Jeevant: no chat line per event here — the ViewModel turns
    // each event into a parallel show + counting strip + ONE
    // upserted chat card (applyServerGiftEvents, exactly-once).
    // This transition only advances the seen counter.
    return copy(giftEventsSeen = giftEventsSeen + response.events.size)
}

/** Active + global banners, deduped by id (Batch 2 renders them). */
internal fun RoomUiState.withBannersApplied(
    active: BannersResponse?,
    global: GlobalBannersResponse?,
): RoomUiState {
    // No successful source at all (both null / both !ok) = keep
    // last-known banners — a failed fetch must never wipe the list.
    if ((active == null || !active.ok) && (global == null || !global.ok)) return this
    val rows = (active?.takeIf { it.ok }?.banners.orEmpty() +
        global?.takeIf { it.ok }?.items.orEmpty())
        .distinctBy { it.id }
    return copy(serverBanners = rows)
}

/** Flutter join-mode load. */
internal fun RoomUiState.withJoinModeApplied(
    response: RoomJoinModeResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(joinMode = joinModeFromServer(response.joinMode))
}

/** Flutter join-requests load. */
internal fun RoomUiState.withJoinRequestsApplied(
    response: RoomJoinRequestsResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(joinRequests = response.requests)
}

/** Room BGM get: `bgm` null = stopped (clears the now-playing slot). */
internal fun RoomUiState.withBgmApplied(
    response: RoomBgmResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(roomBgm = response.bgm)
}

/** Room blacklist load: the server ban list is the truth. */
internal fun RoomUiState.withBlacklistApplied(
    response: RoomBlacklistResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(bannedUserIds = response.blacklist.map { it.userId }.toSet())
}

/**
 * Server Lucky game sync: id, price, range, players (+ their drawn
 * numbers), phase, deadlines, pot. A null game (none active) or an
 * unknown status leaves the local game alone — a local-only game
 * may be running.
 */
internal fun RoomUiState.withLuckyGameApplied(
    response: LuckyGameResponse?,
): RoomUiState {
    val game = response?.game
    if (response == null || !response.ok || game == null) return this
    return copy(
        luckyGameId = game.id,
        luckyPrice = game.price.toInt(),
        luckyRange = game.range.ifBlank { luckyRange },
        luckyJoinedIds = game.players.map { it.userId }.toSet(),
        luckyNumbers = game.players.mapNotNull { player ->
            player.drawnNumber?.let { player.userId to it }
        }.toMap(),
        luckyPhase = luckyPhaseFromServer(game.status) ?: luckyPhase,
        luckyJoinOpen = game.status == "joining",
        luckyJoinEndsAt = game.joinDeadlineAt,
        luckyDrawEndsAt = game.drawDeadlineAt ?: luckyDrawEndsAt,
        luckyPot = game.pot,
    )
}

/**
 * Open pouch sync: `pouch` null = none open (a local-only pouch is
 * stale once the server answers). Totals/slots come from the server.
 */
internal fun RoomUiState.withPouchApplied(
    response: LuckyPouchResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    val pouch = response.pouch
    return copy(
        pouchActive = pouch != null,
        pouchTotalCoins = pouch?.totalCoins?.toInt() ?: 0,
        pouchSlots = pouch?.totalSlots ?: 1,
        pouchClaimed = pouch?.claimed ?: false,
    )
}

/** Rocket reward status sync (claimable / reached for this level). */
internal fun RoomUiState.withRocketRewardApplied(
    response: RocketRewardResponse?,
): RoomUiState {
    if (response == null || !response.ok) return this
    return copy(
        rocketCanClaim = response.canClaim,
        rocketRewardReached = response.reached,
    )
}

/** Result of the whole-room server refresh. */
internal data class RoomSyncResult(
    val state: RoomUiState,
    /** True when at least one call failed (null response or `!ok`). */
    val failed: Boolean,
    /** First server error code seen, or null (transport failure). */
    val error: String?,
    /** Gift-events cursor for the next poll. */
    val giftEventsAfter: Int,
    /** Gift events fetched this refresh (jeevant shows, VM-side). */
    val giftEvents: List<GiftEventRow> = emptyList(),
)

/**
 * Progressive room-open merge (speed, 2026-12-15): server ke
 * critical hisse (seat/DP/naam/lock/admin/mute/chat/settings)
 * live state par lagao, lekin meri optimistic seat aur mera
 * taaza unmute kabhi purane snapshot se gayab na ho. Baaki
 * local cheezein (gift combo, BGM, toggles) live wali hi rehti
 * hain — pura state replace nahi hota.
 */
internal fun mergeCriticalRoomState(
    live: RoomUiState,
    critical: RoomUiState,
    myUserId: String,
): RoomUiState {
    val keepMySeat = myUserId in live.seatedUserIds &&
        myUserId !in critical.seatedUserIds &&
        live.mySeatTakenAtMillis > critical.mySeatTakenAtMillis
    val keepUnmute = !live.muted &&
        live.lastLocalUnmuteAtMillis > critical.lastLocalUnmuteAtMillis
    return live.copy(
        seatedUserIds = if (keepMySeat) {
            critical.seatedUserIds + myUserId
        } else {
            critical.seatedUserIds
        },
        seatIndexByUserId = if (keepMySeat) {
            critical.seatIndexByUserId +
                (myUserId to (live.seatIndexByUserId[myUserId] ?: 0))
        } else {
            critical.seatIndexByUserId
        },
        mySeatTakenAtMillis = maxOf(
            live.mySeatTakenAtMillis,
            critical.mySeatTakenAtMillis,
        ),
        memberNames = critical.memberNames,
        memberCosmetics = critical.memberCosmetics,
        vipLevelByUserId = critical.vipLevelByUserId,
        lockedSeats = critical.lockedSeats,
        adminUserIds = critical.adminUserIds,
        chatBannedUserIds = critical.chatBannedUserIds,
        micMode = critical.micMode,
        muted = if (keepUnmute) false else critical.muted,
        lastLocalUnmuteAtMillis = maxOf(
            live.lastLocalUnmuteAtMillis,
            critical.lastLocalUnmuteAtMillis,
        ),
        mutedUserIds = if (keepUnmute) {
            critical.mutedUserIds - myUserId
        } else {
            critical.mutedUserIds
        },
        roomName = critical.roomName,
        seatCount = critical.seatCount,
        roomMode = critical.roomMode,
        themeId = critical.themeId,
        announcement = critical.announcement,
        messages = critical.messages,
        giftLifetimeTotal = critical.giftLifetimeTotal,
    )
}

/**
 * The whole-room refresh fan-out (Flutter `_loadRoomSeparate`):
 * members, controls, settings, messages, gift ranking, gift events,
 * banners, join mode, join requests, BGM, blacklist, Lucky game,
 * pouch, rocket status — each through its pure `withXxxApplied`
 * transition, in that order. A failed call is recorded (first error
 * wins) and its area keeps last-known state; the rest still apply.
 * A null client returns the state untouched with `failed = false`.
 */
internal suspend fun syncRoomFromServer(
    api: BackendApi?,
    roomId: String,
    userId: String,
    state: RoomUiState,
    giftEventsAfter: Int = 0,
    onCritical: ((RoomUiState) -> Unit)? = null,
): RoomSyncResult {
    if (api == null) return RoomSyncResult(state, failed = false, error = null, giftEventsAfter)
    // Perf (2026-12-13): all 15 calls run IN PARALLEL (room open used
    // to wait for 15 sequential round trips); results are applied
    // below in the exact same order as before, so state transitions
    // and first-error semantics are unchanged.
    return coroutineScope {
        val membersD = async { fetchRoomCall(api) { it.roomMembers(roomId) } }
        val controlsD = async { fetchRoomCall(api) { it.roomControls(roomId) } }
        val settingsD = async { fetchRoomCall(api) { it.roomSettings(roomId) } }
        val messagesD = async { fetchRoomCall(api) { it.roomMessagesState(roomId) } }
        val rankingD = async { fetchRoomCall(api) { it.roomGiftRanking(roomId) } }
        val giftEventsD = async { fetchRoomCall(api) { it.roomGiftEvents(roomId, giftEventsAfter) } }
        val activeBannersD = async { fetchRoomCall(api) { it.activeBanners() } }
        val globalBannersD = async { fetchRoomCall(api) { it.globalBanners() } }
        val joinModeD = async { fetchRoomCall(api) { it.roomJoinMode(roomId) } }
        val joinRequestsD = async { fetchRoomCall(api) { it.roomJoinRequests(roomId) } }
        val bgmD = async { fetchRoomCall(api) { it.getRoomBgm(roomId) } }
        val blacklistD = async { fetchRoomCall(api) { it.roomBlacklist(roomId) } }
        val luckyGameD = async { fetchRoomCall(api) { it.getLuckyGame(roomId) } }
        val pouchD = async { fetchRoomCall(api) { it.roomLuckyPouch(roomId) } }
        val rocketD = async {
            fetchRoomCall(api) { it.roomRocketRewardStatus(roomId, state.rocketLevel) }
        }

        var current = state
        var failed = false
        var firstError: String? = null
        fun note(code: String?) {
            if (!failed) {
                failed = true
                firstError = code
            }
        }

        val members = membersD.await()
        if (members == null) note(null)
        else if (!members.ok) note(members.error)
        else current = current.withMembersApplied(members, userId)

        val controls = controlsD.await()
        if (controls == null) note(null)
        else if (!controls.ok) note(controls.error)
        else current = current.withControlsApplied(controls)

        val settings = settingsD.await()
        if (settings == null) note(null)
        else if (!settings.ok) note(settings.error)
        else current = current.withSettingsApplied(settings)

        val messagesState = messagesD.await()
        if (messagesState == null) note(null)
        else if (!messagesState.ok) note(messagesState.error)
        else current = current.withMessagesApplied(messagesState, userId)

        // Seat/DP/naam/lock/chat tayyar — turant screen par bhejo,
        // baaki 11 call peeche bharte rahenge.
        onCritical?.invoke(current)

        val ranking = rankingD.await()
        if (ranking == null) note(null)
        else if (!ranking.ok) note(ranking.error)
        else current = current.withGiftRankingApplied(ranking)

        val giftEvents = giftEventsD.await()
        var nextAfter = giftEventsAfter
        var fetchedGiftEvents: List<GiftEventRow> = emptyList()
        if (giftEvents == null) note(null)
        else if (!giftEvents.ok) note(giftEvents.error)
        else {
            current = current.withGiftEventsApplied(giftEvents, userId)
            nextAfter = giftEventsAfter + giftEvents.events.size
            fetchedGiftEvents = giftEvents.events
        }

        val activeBanners = activeBannersD.await()
        val globalBanners = globalBannersD.await()
        if (activeBanners == null && globalBanners == null) note(null)
        if (activeBanners != null && !activeBanners.ok) note(activeBanners.error)
        if (globalBanners != null && !globalBanners.ok) note(globalBanners.error)
        current = current.withBannersApplied(activeBanners, globalBanners)

        val joinMode = joinModeD.await()
        if (joinMode == null) note(null)
        else if (!joinMode.ok) note(joinMode.error)
        else current = current.withJoinModeApplied(joinMode)

        val joinRequests = joinRequestsD.await()
        if (joinRequests == null) note(null)
        else if (!joinRequests.ok) note(joinRequests.error)
        else current = current.withJoinRequestsApplied(joinRequests)

        val bgm = bgmD.await()
        if (bgm == null) note(null)
        else if (!bgm.ok) note(bgm.error)
        else current = current.withBgmApplied(bgm)

        val blacklist = blacklistD.await()
        if (blacklist == null) note(null)
        else if (!blacklist.ok) note(blacklist.error)
        else current = current.withBlacklistApplied(blacklist)

        val luckyGame = luckyGameD.await()
        if (luckyGame == null) note(null)
        else if (!luckyGame.ok) note(luckyGame.error)
        else current = current.withLuckyGameApplied(luckyGame)

        val pouch = pouchD.await()
        if (pouch == null) note(null)
        else if (!pouch.ok) note(pouch.error)
        else current = current.withPouchApplied(pouch)

        val rocket = rocketD.await()
        if (rocket == null) note(null)
        else if (!rocket.ok) note(rocket.error)
        else current = current.withRocketRewardApplied(rocket)

        RoomSyncResult(current, failed, firstError, nextAfter, fetchedGiftEvents)
    }
}

/** Backend join ka entry faisla (2026-12-21) — pure, JVM testable. */
internal enum class EntryJoinOutcome { CONFIRMED, PASSWORD, DENIED }

/**
 * Join ok = entry confirm. Password codes = entry dialog (pehla
 * room safe). Baaki sab — blacklist/block, kick, vip, country,
 * join-prohibited, room-not-found, transport fail — entry denied,
 * pehla room bilkul safe rehta hai.
 */
internal fun entryJoinOutcome(ok: Boolean, error: String?): EntryJoinOutcome =
    when {
        ok -> EntryJoinOutcome.CONFIRMED
        error == "room_locked" ||
            error == "room_password_required" ||
            error == "room_password_invalid" -> EntryJoinOutcome.PASSWORD
        else -> EntryJoinOutcome.DENIED
    }
