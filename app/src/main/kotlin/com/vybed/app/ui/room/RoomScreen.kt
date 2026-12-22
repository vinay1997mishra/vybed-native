package com.vybed.app.ui.room

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import com.vybed.app.data.assetBaseUrl
import com.vybed.app.data.buildAssetUrl
import com.vybed.app.ui.gifts.giftImageKey
import com.vybed.app.ui.gifts.giftThumbKey
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import com.vybed.app.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.vybed.app.data.state.AppState
import com.vybed.app.data.voice.VoiceController
import com.vybed.app.data.voice.liveKitRoomNameForRoom
import com.vybed.app.ui.gifts.GiftCategory
import com.vybed.app.ui.h5.H5EventBannersCarousel
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.me.SharingScreen
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.components.vipFrameIsAnimated
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.me.VipData
import com.vybed.app.ui.message.isSeen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.store.CosmeticsStore
import com.vybed.app.ui.store.StoreCatalog
import com.vybed.app.data.api.ApiOrigin
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Which bottom sheet (if any) is open over the room. */
private enum class RoomSheet {
    NONE, GIFT, EMOJI, BGM, TOOLS, SETTINGS, ADMIN, ROCKET,
    LUCKY_NUMBER, LUCKY_POUCH, SEAT, BLOCK_EFFECTS, REPORT, MESSAGES,
    PUBLIC_SCREEN, OWNER_PANEL, SCORE_LIST, JOIN_REQUESTS,
    ROOM_BLACKLIST, ROCKET_LEVEL,
}

/**
 * Room screen — Phase 3 part B, COMPLETE, LOCAL ONLY. Mirrors the Dart
 * `room_screen.dart` structure (header, seats grid, chat area, bottom
 * bar) with local placeholder data only — and now every button does
 * something real (locally):
 *
 * - (a) Header: room name + room number + online count + minimize
 *   ("—", calls [onMinimize]) + gift-ranking trophy + close (X).
 * - (b) Seats grid: [RoomUiState.seatCount] seats (8–42), three fixed
 *   sizes like Dart — 57dp (8–12 seats), 48dp (13–24), 40dp (25–42).
 *   Every seat is a circle: occupied seats show an initial-letter
 *   tile + a mic-on/off icon (local state), empty seats show "+" —
 *   tap to sit (local "sit" state only). Tapping another seated user
 *   opens the admin sheet (send gift / view profile / kick / ban /
 *   mute / make admin — all local).
 * - (c) Chat area: local placeholder messages + the Dart note "Room
 *   chat is not saved". The typing box adds to the local list only;
 *   the keyboard opens on touching the typing box (Dart rule —
 *   default Compose focus behaviour, nothing forces it open).
 * - (d) Bottom bar: mic toggle, gift, emoji, BGM, more — ALL open
 *   real panels: Gift (10 categories + combo), Emoji (grid, inserts
 *   into the draft), BGM (local songs + transport + volume + repeat
 *   + broadcast), More (Basic Tools — every item does something).
 * - (e) Floating Games button on the side opens the games list
 *   (Ludo via H5; Girls Party / Greedy Girl / Fruit Party native
 *   with the exact round rules; Lucky Number / Lucky Pouch / Rocket
 *   as sheets; Game Rooms lobby).
 *
 * No network here: no sockets, no API calls.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    room: RoomItem,
    appState: AppState,
    onClose: () -> Unit,
    onMinimize: (() -> Unit)? = null,
    onOwnerIdChanged: ((oldId: String, newId: String) -> Unit)? = null,
    /** Fired with the deleted room's id AFTER a successful delete, so the caller can drop it from the Party list (ghost-room guard). */
    onRoomDeleted: ((String) -> Unit)? = null,
    /** Fired when a cross-room top banner is confirmed (Flutter `_onTopBannerTap`). */
    onOpenRoom: ((String) -> Unit)? = null,
    /** Har baar room khulne ka token — entry check ek baar per opening. */
    entryToken: Int = 0,
    /** Wahi minimized room resume ho raha hai (entry pehle se confirm). */
    resumeEntry: Boolean = false,
    /** Entry safal (lock + backend join ok) — tabhi pehla room exit. */
    onEntryConfirmed: ((String) -> Unit)? = null,
    /** Entry mana (block/kick/fail) — pehla room safe, wapas wahi. */
    onEntryDenied: ((String, String?) -> Unit)? = null,
    /** LiveKit wiring (2026-12-08): null = voice nahi (preview/tests). */
    voiceController: VoiceController? = null,
) {
    // key = room.id: har room ka apna ViewModel — dusra room khulne
    // par pehle room ka state (seat/chat) dusre me nahi ghusega, aur
    // minimized room resume par wahi ViewModel milega (seat jaisi thi).
    val viewModel: RoomViewModel = viewModel(
        key = room.id,
        factory = RoomViewModel.factory(room, appState, appState.backendApi()),
    )
    val entryConfirmed by viewModel.entryConfirmed.collectAsState()
    val entryDenied by viewModel.entryDenied.collectAsState()
    // Entry check per opening: fresh entry par lock + backend join,
    // resume par pehle se confirm entry waisi hi.
    LaunchedEffect(room.id, entryToken) {
        viewModel.beginEntry(resumeEntry)
    }
    // Live value padho: dobara entry par purani confirm/denied state
    // ek frame ke liye stale ho sakti hai — beginEntry use saaf kar
    // chuka hota hai, stale callback pehla room galti se exit na kare.
    LaunchedEffect(entryConfirmed) {
        if (viewModel.entryConfirmed.value) onEntryConfirmed?.invoke(room.id)
    }
    LaunchedEffect(entryDenied) {
        val denied = viewModel.entryDenied.value
        if (denied != null) onEntryDenied?.invoke(room.id, denied)
    }
    val uiState by viewModel.uiState.collectAsState()
    // Jeevant gift shows on their own flows: parallel big gifts +
    // counting strips, server truth (optimistic tap, server confirm,
    // other users' events). No blue strip, no claim button, no
    // every-win orb — win orb only above 5x, inside the show.
    val jeevantShows by viewModel.jeevantShows.collectAsState()
    val jeevantStrips by viewModel.jeevantStrips.collectAsState()
    val entryEffect by viewModel.lastEntryEffect.collectAsState()
    // The top banner is GLOBAL (video UPDATE §5 + 13:19 clarification):
    // the shared broadcast flow is the single rendered source — the
    // winning room sees its own win through it too, so the local
    // luckyBanner slot is never rendered (that would double the
    // banner in the winning room).
    val globalLuckyBanner by LuckyWinBroadcast.banner.collectAsState()
    val luckyPackagesActive by viewModel.luckyPackagesActive.collectAsState()
    // Batch 2 part 3: gift ribbon (shared broadcast) + month top
    // gifter chip — both render in the same one-at-a-time top slot.
    val ribbon by GiftRibbonBroadcast.ribbon.collectAsState()
    val monthTop by viewModel.monthTopGifter.collectAsState()
    val lastSentGift by viewModel.lastSentGift.collectAsState()
    val myVipLevel by appState.vipLevel.collectAsState()
    // Speaking ring (LiveKit): bolne walon ki identities — backend
    // token identity = user id (String(req.userId)), isliye ye set
    // seedha seated user ids se milta hai. VoiceController null ho
    // (preview/tests) to khaali set — ring kabhi nahi dikhta.
    val speakingFlow = voiceController?.speakingIdentities
        ?: remember { MutableStateFlow(emptySet<String>()) }
    val speakingUserIds by speakingFlow.collectAsState()
    // Mic/voice error (generic chhota message hi aata hai —
    // VoiceController technical detail kabhi nahi bhejta).
    val voiceErrorFlow = voiceController?.voiceError
        ?: remember { MutableStateFlow<String?>(null) }
    val voiceError by voiceErrorFlow.collectAsState()
    // Singing grade (sirf apni voice par — music par nahi lagta).
    val singingGradeFlow = voiceController?.singingGrade
        ?: remember { MutableStateFlow<com.vybed.app.data.voice.SingingGradeState?>(null) }
    val singingGrade by singingGradeFlow.collectAsState()
    // Batch 2 part 4: seat reactions + generic top-banner queue.
    val seatReactions by viewModel.seatReactions.collectAsState()
    val currentTopBanner by viewModel.currentTopBanner.collectAsState()

    // Generic banner rotation (Flutter `_showNextTopBanner` — 4s per
    // banner, one at a time through the queue).
    val rotatingBanner = currentTopBanner
    LaunchedEffect(rotatingBanner) {
        if (rotatingBanner != null) {
            delay(4_000L)
            viewModel.dismissTopBanner()
        }
    }

    // Seat-reaction timers (Flutter: emoji 3s, panda 5s). The
    // ViewModel sets the reaction; this clears it when its time is
    // up (clear is a no-op when a newer reaction replaced it).
    LaunchedEffect(seatReactions) {
        seatReactions.forEach { (userId, reaction) ->
            launch {
                delay(seatReactionDurationMillis(reaction.isPanda))
                viewModel.clearSeatReaction(userId, reaction.messageId)
            }
        }
    }

    // Batch 2 part 4 chat state: mention query, image picker, message
    // options, room info, sharing, cross-room banner confirm.
    var chatInputFocused by remember { mutableStateOf(false) }
    var optionsMessage by remember { mutableStateOf<LocalChatMessage?>(null) }
    var showRoomInfo by remember { mutableStateOf(false) }
    var showSharing by remember { mutableStateOf(false) }
    var pendingBannerRoom by remember { mutableStateOf<String?>(null) }
    // Room events H5 banner (2026-12-10): the floating events box in
    // the right-side column. No native events banner exists in this
    // app, so when the H5 load fails the box simply stays hidden —
    // there is nothing to fall back to.
    var eventBannersH5Failed by remember { mutableStateOf(false) }
    // Full-screen events page URL (null = closed). Set from the
    // banner carousel tap; cleared by back / the page's X button.
    var openEventPageUrl by remember { mutableStateOf<String?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { viewModel.sendImageMessageLocal(it.toString()) }
    }
    // Equipped cosmetics (vehicle for the entry effect).
    val context = LocalContext.current
    val cosmeticsStore = remember(context) { CosmeticsStore(context) }
    // Blocklist (singleton, one source of truth).
    val blocklistStore = remember(context) { BlocklistStore.get(context) }
    val blockedUsers by blocklistStore.entries.collectAsState()
    val blockedUserIds = remember(blockedUsers) { blockedUsers.map { it.userId }.toSet() }
    // Seat-heart calculator (F2): the gift ledger's entries, as
    // state — a gift landing re-renders the seat hearts below.
    // The totals read [totalReceivedCoinsByUser]: Lucky gifts count
    // only 20% (Mr. Wrong, 2026-12-09), normal gifts 100%.
    val giftHistoryStore = remember(context) { GiftHistoryStore.get(context) }
    val giftHistoryEntries by giftHistoryStore.entries.collectAsState()
    // Global Block gap d: a blocked user's chat lines, gift lines
    // and entry effect never render in this room.
    val visibleMessages = remember(uiState.messages, blockedUserIds) {
        filterRoomMessages(uiState.messages, blockedUserIds)
    }
    // Global Block gap b: pull the server blocklist when the room
    // opens (connected only — disconnected this does nothing).
    LaunchedEffect(viewModel.isServerConnected) {
        if (viewModel.isServerConnected) viewModel.refreshBlocklist(blocklistStore)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var sheet by remember { mutableStateOf(RoomSheet.NONE) }
    // Which GiftPanel tab opens: POPULAR from the bottom-bar gift
    // button, LUCKY from the orange packages banner.
    var giftInitialTab by remember { mutableStateOf(GiftCategory.POPULAR) }
    var settingsSection by remember { mutableStateOf(RoomSettingsSection.GENERAL) }
    var adminUserId by remember { mutableStateOf<String?>(null) }
    var seatOptionsIndex by remember { mutableStateOf<Int?>(null) }
    var showRanking by remember { mutableStateOf(false) }
    // Stage mode (singing stage — 1 se 2 singer, music + lyrics).
    var stageMode by remember { mutableStateOf(false) }
    var showGames by remember { mutableStateOf(false) }
    // Chhota music panel: sirf BGM touch par dikhe, back par hat jaye.
    var bgmBarVisible by remember { mutableStateOf(false) }
    // LP pouch touch ke baad sirf Open button dikhe.
    var lpOpenShown by remember { mutableStateOf(false) }
    // Local NavGuard for the H5 games (same guard as the other
    // sub-screens — one tap = one page).
    val navGuard = remember { NavGuard() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun closeSheet() {
        // The gift panel resets the combo whenever it closes — whether
        // via Done, swipe-down, or back (onDismissRequest lands here).
        if (sheet == RoomSheet.GIFT) viewModel.resetGiftCombo()
        // Back / sheet band = music panel screen se hat jaye (gaana bajta rahe).
        bgmBarVisible = false
        sheet = RoomSheet.NONE
        adminUserId = null
    }

    fun openSettings(section: RoomSettingsSection) {
        if (!canManageRoom(viewModel.isRoomOwner, viewModel.myUserId in uiState.adminUserIds)) {
            notice("Only the room owner or an admin can change room settings.")
            return
        }
        settingsSection = section
        sheet = RoomSheet.SETTINGS
    }

    // Seated ids in display order: owner first, then the rest sorted, so
    // seat 0 is always the owner. My seat is wherever my id lands.
    val seatedList = remember(uiState.seatedUserIds, room.ownerUserId) {
        uiState.seatedUserIds.sortedWith(
            compareBy<String>({ it != room.ownerUserId }, { it }),
        )
    }
    val mySeatIndex = uiState.seatIndexByUserId[viewModel.myUserId]
        ?: seatedList.indexOf(viewModel.myUserId)
    // Seat DP centres in root coordinates (userId -> centre), fed
    // by each SeatTile as it lays out. The Lucky gift flight reads
    // the receiver's centre from here and flies straight to it.
    val seatDpCenters = remember { mutableStateMapOf<String, Offset>() }
    val isSeated = mySeatIndex >= 0
    // Received gift value per seated user, for the seat hearts (F2).
    // Keyed on the ledger + the seat list, so a gift or a join
    // refreshes every heart. Placeholder ids read 0 — the ledger
    // only records real internal ids (see [GiftHistoryStore]).
    val receivedCoinsByUser = remember(giftHistoryEntries, seatedList) {
        seatedList.associateWith { userId ->
            totalReceivedCoinsByUser(giftHistoryEntries, userId)
        }
    }

    // LiveKit wiring (2026-12-08): seat lene par LiveKit room join,
    // seat chhodne par leave. Join sirf tab hota hai jab session +
    // backend configured hon (VoiceController ka guard) — bina login
    // ke ye effect kuch nahi karta, dead call nahi hai. Minimize par
    // screen dispose hoti hai lekin voice chalti rehti hai (HomeShell
    // ka onClose / bubble-X hi leave karta hai).
    // Voice room khulte hi peeche connect (mic band), taaki seat
    // baithte hi mic millisecond me on ho — token/connect ka wait
    // seat tap ke baad nahi. Seat chhodne par sirf mic band,
    // dobara baithne par turant on.
    // Voice join SIRF entry confirm ke baad — galat password / block
    // / kick par pehle (minimized) room ki voice bilkul safe rahegi.
    // Confirm hote hi join dusre room ki purani voice khud chhodta hai.
    LaunchedEffect(room.id, entryConfirmed) {
        if (!entryConfirmed) return@LaunchedEffect
        val controller = voiceController ?: return@LaunchedEffect
        controller.joinRoom(
            liveKitRoomNameForRoom(room.id),
            publishMic = isSeated && !uiState.muted,
        )
    }
    // Pending entry me mic publish bhi mat chhuo — wo pehle room ka hai.
    LaunchedEffect(isSeated, uiState.muted, entryConfirmed) {
        if (entryConfirmed) {
            voiceController?.setPublishingMic(isSeated && !uiState.muted)
        }
    }

    fun seatName(userId: String): String = when (userId) {
        room.ownerUserId -> room.ownerName
        viewModel.myUserId -> viewModel.myDisplayName
        else -> uiState.memberNames[userId]
            ?: placeholderGuestName(userId)
            ?: placeholderRequesterName(userId)
            ?: "Guest"
    }

    /**
     * My vehicle emoji for the entry effect: the equipped vehicle
     * first, else the highest vehicle my VIP level unlocks ("" below
     * VIP5 with nothing equipped — then no vehicle effect shows).
     * Declared before [onSeatTap] — local functions are only visible
     * after their declaration point.
     */
    fun myVehicleEmoji(): String = entryEmojiFor(
        entryId = cosmeticsStore.equippedFor(StoreCatalog.KIND_ENTRY),
        vehicleId = cosmeticsStore.equippedFor(StoreCatalog.KIND_VEHICLE),
        vipLevel = myVipLevel,
    )

    // Room entry effect: room khulte hi apna entry (VIP1-18 sab, ya
    // equipped entry/vehicle) ek baar chalega — pehle sirf seat lene
    // par chalta tha aur VIP1-4 ka kabhi nahi.
    LaunchedEffect(room.id) {
        val emoji = myVehicleEmoji()
        if (emoji.isNotBlank()) {
            viewModel.showEntryEffect(
                viewModel.myDisplayName, emoji, viewModel.myUserId,
                vipLevel = myVipLevel,
            )
        }
    }

    /**
     * A guest's entry vehicle comes from that guest's own VIP level
     * (server member data) — no vehicle below VIP5, never a free
     * placeholder vehicle for a user who has no VIP.
     */
    fun guestVehicleEmoji(guestId: String): String =
        VipCatalog.vehicleEmojiForVipLevel(uiState.vipLevelByUserId[guestId] ?: 0)

    // F1 fix (2026-12-09): the popup opens for the user ID rendered
    // in the tapped tile — NEVER a position in [seatedList]. The grid
    // used to re-index that list by slot number, so after joining the
    // popup opened for the NEXT user (Ara's seat -> Rio's popup, my
    // seat -> Ara's popup) — and gift / kick / block could land on
    // the wrong user. The ID comes from the same composition frame
    // that drew the tile, so it cannot go stale; [seatedList] is now
    // display-only (grid order, hearts, mentions) and the tap path
    // never reads it. Joining refreshes it for free: it is derived
    // state keyed on `uiState.seatedUserIds`, so a seat join updates
    // the grid (and the hearts) on the next recomposition.
    // F4 rides the same fix: my own tile passes my own id, so the
    // self profile card opens (isMe in the admin sheet) instead of
    // the next user's popup.
    fun onSeatTap(seatIndex: Int, occupantId: String?) {
        if (occupantId != null) {
            // Occupied seat: this exact user — self included (my own
            // tile passes my id, so my profile card opens with
            // "Leave seat" instead of Kick / Mute / Block).
            adminUserId = occupantId
            sheet = RoomSheet.ADMIN
            return
        }
        val canManage = canManageRoom(
            viewModel.isRoomOwner,
            viewModel.myUserId in uiState.adminUserIds,
        )
        if (canManage) {
            // Owner/admin: khali seat touch par options pehle jaise.
            seatOptionsIndex = seatIndex
            return
        }
        if (seatIndex in uiState.lockedSeats) {
            notice("That seat is locked.")
            return
        }
        if (isSeated) {
            notice("You are already seated — tap your seat to open your profile card.")
            return
        }
        // Empty seat: checked seat join (dedup work): tryTakeSeat
        // says WHY a seat refuses (banned / locked / full / occupied
        // / already seated) instead of a flat Boolean — a flat
        // false is what turns into a wrong "not available".
        when (val result = viewModel.tryTakeSeat(seatIndex)) {
            SeatJoinResult.OK -> viewModel.showEntryEffect(viewModel.myDisplayName, myVehicleEmoji(), viewModel.myUserId, vipLevel = myVipLevel)
            SeatJoinResult.BANNED -> notice("You are banned from this room.")
            SeatJoinResult.KICKED -> notice("You were kicked from this room. Try again later.")
            SeatJoinResult.LOCKED -> notice("That seat is locked.")
            SeatJoinResult.FULL -> notice("That seat is not available.")
            SeatJoinResult.ALREADY_SEATED -> notice("You are already seated — tap your seat to open your profile card.")
            // Occupied seat: the admin sheet, as the occupantId
            // branch above does (unreachable here in practice).
            SeatJoinResult.OCCUPIED -> Unit
        }
    }

    fun sendDraft() {
        if (draft.isBlank()) return
        viewModel.sendMessageLocal(
            draft,
            bubbleId = cosmeticsStore.equippedFor(StoreCatalog.KIND_BUBBLE),
            vipLevel = myVipLevel,
        )
        draft = ""
    }

    /** Basic Tools routing — every item does something (local only). */
    fun onTool(tool: RoomTool) {
        when (tool) {
            RoomTool.LUCKY_NUMBER_GAME ->
                sheet = RoomSheet.LUCKY_NUMBER
            RoomTool.RED_POCKET -> sheet = RoomSheet.LUCKY_POUCH
            RoomTool.SOUND -> {
                viewModel.toggleSound()
                notice(if (uiState.soundMuted) "Room sound on." else "Room sound muted (local only).")
            }
            RoomTool.ROOM_MODE -> openSettings(RoomSettingsSection.MODE)
            RoomTool.ROOM_THEME -> openSettings(RoomSettingsSection.THEME)
            RoomTool.BLOCK_EFFECTS -> sheet = RoomSheet.BLOCK_EFFECTS
            RoomTool.SEAT -> {
                if (canManageRoom(viewModel.isRoomOwner, viewModel.myUserId in uiState.adminUserIds)) {
                    sheet = RoomSheet.SEAT
                } else {
                    notice("Only the room owner or an admin can manage seats.")
                }
            }
            RoomTool.PRIVATE_ROOM -> {
                if (viewModel.isRoomOwner) {
                    viewModel.togglePrivate()
                    closeSheet()
                } else {
                    notice("Only the room owner can lock the room.")
                }
            }
            RoomTool.COUNTER -> {
                viewModel.toggleCounter()
                notice(
                    if (uiState.counterEnabled) "Charm counter on — ${uiState.counterValue}."
                    else "Charm counter off.",
                )
            }
            RoomTool.PUBLIC_SCREEN -> sheet = RoomSheet.PUBLIC_SCREEN
            RoomTool.SETTING -> openSettings(RoomSettingsSection.GENERAL)
            RoomTool.REPORT -> sheet = RoomSheet.REPORT
            RoomTool.LAUNCH_EVENT -> sheet = RoomSheet.ROCKET
            RoomTool.VIP_ONLY_ROOM -> openSettings(RoomSettingsSection.VIP)
            RoomTool.CHAT_CLEAR -> {
                if (viewModel.clearChat()) {
                    notice("Room chat cleared (local only).")
                    closeSheet()
                } else {
                    notice("Only the room owner or an admin can clear the chat.")
                }
            }
            RoomTool.MESSAGES -> sheet = RoomSheet.MESSAGES
            // Batch 2 part 3 — score list, join requests, room
            // blacklist, rocket level page. Join requests +
            // blacklist are owner/admin-only (checked below).
            RoomTool.SCORE_LIST -> sheet = RoomSheet.SCORE_LIST
            RoomTool.JOIN_REQUESTS -> {
                if (canManageRoom(viewModel.isRoomOwner, viewModel.myUserId in uiState.adminUserIds)) {
                    sheet = RoomSheet.JOIN_REQUESTS
                } else {
                    notice("Only the room owner or an admin can review join requests.")
                }
            }
            RoomTool.ROOM_BLACKLIST -> {
                if (canManageRoom(viewModel.isRoomOwner, viewModel.myUserId in uiState.adminUserIds)) {
                    sheet = RoomSheet.ROOM_BLACKLIST
                } else {
                    notice("Only the room owner or an admin can manage the blacklist.")
                }
            }
            RoomTool.ROCKET_LEVEL -> sheet = RoomSheet.ROCKET_LEVEL
            // Room Owner Panel — the tile itself is owner-only (filtered
            // in RoomToolsPanel); the panel re-checks ownership too.
            RoomTool.OWNER_PANEL -> sheet = RoomSheet.OWNER_PANEL
            RoomTool.BGM -> {
                if (uiState.bgmActive) {
                    // Gaana chal raha hai: BGM touch = chhota panel show.
                    closeSheet()
                    bgmBarVisible = true
                } else {
                    sheet = RoomSheet.BGM
                }
            }
            RoomTool.PHOTO -> imagePicker.launch("image/*")
        }
    }

    BackHandler(enabled = showRanking) { showRanking = false }
    // Chhota panel dikh raha ho to back = panel hat jaye, room nahi.
    BackHandler(enabled = bgmBarVisible && sheet == RoomSheet.NONE) { bgmBarVisible = false }
    BackHandler(enabled = lpOpenShown) { lpOpenShown = false }
    LaunchedEffect(uiState.pouchActive, uiState.pouchClaimed) {
        if (!uiState.pouchActive || uiState.pouchClaimed) lpOpenShown = false
    }
    // Gaana panel band hone ke baad bhi bajta rahe.
    BgmPlaybackSync(viewModel = viewModel, onNotice = ::notice)
    BackHandler(enabled = showGames) { showGames = false }

    // The global top Lucky banner slides in from the right, holds
    // 2s (LUCKY_TOP_BANNER_HOLD_MS), then slides out to the left —
    // it NEVER stays on screen permanently. A new big win anywhere
    // restarts the timer (the key is the banner itself); banners
    // never stack. `lastTopBanner` keeps the banner for the exit
    // animation (the shared flow is already null by then).
    var lastTopBanner by remember { mutableStateOf<LuckyBanner?>(null) }
    LaunchedEffect(globalLuckyBanner) {
        if (globalLuckyBanner != null) {
            lastTopBanner = globalLuckyBanner
            delay(LUCKY_TOP_BANNER_SLIDE_MS + LUCKY_TOP_BANNER_HOLD_MS)
            LuckyWinBroadcast.dismiss()
            viewModel.dismissLuckyBanner()
        }
    }

    // Batch 1a: a failed server call shows once as a small snackbar
    // (friendly text from ServerErrorMap — never raw JSON). The
    // local state is untouched (last-known kept); disconnected
    // (no client) this never fires.
    val serverError = uiState.serverError
    LaunchedEffect(serverError) {
        if (serverError != null) {
            notice(serverError)
            viewModel.dismissServerError()
        }
    }

    // Mic publish fail (retry ke baad bhi) ek baar chhote generic
    // notice me dikhta hai — bada technical error kabhi nahi.
    val micError = voiceError
    LaunchedEffect(micError) {
        if (micError != null) {
            notice(micError)
            voiceController?.dismissVoiceError()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(roomThemeBackground(uiState.themeId))
                .padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ---- (a) Header (reference screenshot, 2026-12-13) ----
                // Upar-left: room DP (rounded square) + room naam +
                // heart-wings tag, neeche house icon + UID (internal
                // id, leading 0 kabhi nahi). Right: flag / share /
                // power gol button. Uske neeche right: owner avatar +
                // online count pill (person icon + number). Minimize
                // aur gift-ranking dusri line ke left me chhote gol
                // button me rakhe hain taaki purana koi kaam na toote;
                // room-info left pill tap se khulta hai (alag Info
                // button duplicate tha, hata diya).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color.Black.copy(alpha = 0.38f))
                                .clickable { showRoomInfo = true }
                                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            UserAvatar(
                                imageUrl = ApiOrigin.fileUrlForKey(room.avatarKey)
                                    .takeIf { it.isNotBlank() },
                                displayName = uiState.roomName,
                                modifier = Modifier.size(44.dp),
                                fontSize = 17.sp,
                                shape = CircleShape,
                                contentDescription = "Room picture",
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = uiState.roomName,
                                        color = Color.White,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "ID " + room.roomNumber
                                            .trimStart('0').ifEmpty { "0" } +
                                            " \u2022 " + when {
                                                uiState.roomMode.contains("game", true) -> "Game Room"
                                                uiState.roomMode.contains("live", true) -> "Live Room"
                                                else -> "Voice Room"
                                            },
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                    )
                                    if (uiState.vipOnlyLevel > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "VIP ${uiState.vipOnlyLevel}+",
                                            color = VybeDColors.Gold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                        )
                                    }
                                    if (uiState.counterEnabled) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Charm ${uiState.counterValue}",
                                            color = VybeDColors.Gold,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        HeaderCircleButton(
                            icon = if (uiState.soundMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            description = "Room sound",
                            tint = Color(0xFF9B7BFF),
                            onClick = { viewModel.toggleSound() },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        HeaderCircleButton(
                            icon = Icons.Default.IosShare,
                            description = "Share room",
                            tint = Color(0xFF9B7BFF),
                            onClick = { showSharing = true },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        HeaderCircleButton(
                            icon = Icons.Default.PowerSettingsNew,
                            description = "Leave room",
                            tint = Color(0xFF9B7BFF),
                            onClick = onClose,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HeaderCircleButton(
                            icon = Icons.Default.Remove,
                            description = "Minimize room",
                            size = 34.dp,
                            iconSize = 20.dp,
                            onClick = { onMinimize?.invoke() },
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // Ranking pills (Tinni jaisa): trophy total,
                        // fire, daily ranking — tap = gift ranking.
                        val roomGiftTotal = receivedCoinsByUser.values.sum()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1B1038).copy(alpha = 0.9f))
                                .border(1.dp, Color(0xFF5B439E), RoundedCornerShape(50))
                                .clickable { showRanking = true }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = VybeDColors.Gold, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(formatReceivedCoins(roomGiftTotal), color = Color(0xFFB79CFF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1B1038).copy(alpha = 0.9f))
                                .border(1.dp, Color(0xFF5B439E), RoundedCornerShape(50))
                                .clickable { showRanking = true }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("\uD83D\uDD25", fontSize = 12.sp, maxLines = 1)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(formatReceivedCoins(roomGiftTotal), color = Color(0xFFB79CFF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1B1038).copy(alpha = 0.9f))
                                .border(1.dp, Color(0xFF5B439E), RoundedCornerShape(50))
                                .clickable { showRanking = true }
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color(0xFF9B7BFF), modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (roomGiftTotal > 0L) "Daily ranking" else "No ranking yet",
                                color = Color(0xFFB79CFF), fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold, maxLines = 1,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        // Online count pill (dark, Tinni jaisa).
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFF1B1038).copy(alpha = 0.9f))
                                .border(1.dp, Color(0xFF5B439E), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Person, contentDescription = "Online", tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(room.online.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                }

                // ---- "Large lucky packages!" banner (orange, video UPDATE §5) ----
                // SHARED top slot (Mr. Wrong, 2026-12-08 ~13:36 IST):
                // the room-top holds ONE banner at a time — Lucky,
                // rocket, game — one after another, never stacked.
                // The transient top banner wins while it shows; the
                // packages banner only fills the slot when it is free.
                // (Rocket/game have no banner yet — when one is added
                // it MUST render in this same slot, never a second one.)
                // Same slide animation as every top banner: right se
                // aao → ruko → left me jao (13:37 IST).
                // Month top-gifter chip: only while the top gifter is
                // seated in this room (Batch 2 part 3).
                val monthTopInRoom = monthTopGifterInRoom(monthTop, seatedList)
                AnimatedVisibility(
                    visible = globalLuckyBanner == null && ribbon == null && monthTopInRoom == null && currentTopBanner == null && luckyPackagesActive,
                    enter = slideInHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        initialOffsetX = { it },
                    ) + fadeIn(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        targetOffsetX = { -it },
                    ) + fadeOut(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                ) {
                    LuckyPackagesBanner(
                        packagesActive = true,
                        onClick = {
                            giftInitialTab = GiftCategory.LUCKY
                            sheet = RoomSheet.GIFT
                        },
                    )
                }

                // ---- Lucky top banner (big win, video §1) — GLOBAL ----
                // Single source: LuckyWinBroadcast.banner. The local
                // luckyBanner slot is kept in the ViewModel but is
                // NOT rendered — rendering it too would double the
                // banner in the winning room. Slide-in from right,
                // hold 2s, slide-out to left (13:37 IST).
                AnimatedVisibility(
                    visible = globalLuckyBanner != null,
                    enter = slideInHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        initialOffsetX = { it },
                    ) + fadeIn(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        targetOffsetX = { -it },
                    ) + fadeOut(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                ) {
                    lastTopBanner?.let { LuckyTopBanner(banner = it) }
                }

                // ---- Gift ribbon (Batch 2 part 3, Flutter
                // `_showGiftRibbon`) — VIP senders get the full-width
                // ribbon in this same slot, one banner at a time.
                // Same slide: right → hold 2s → left.
                AnimatedVisibility(
                    visible = globalLuckyBanner == null && ribbon != null,
                    enter = slideInHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        initialOffsetX = { it },
                    ) + fadeIn(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        targetOffsetX = { -it },
                    ) + fadeOut(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                ) {
                    ribbon?.let { GiftRibbonBanner(ribbon = it) }
                }

                // ---- Month top-gifter chip (Batch 2 part 3) — shows
                // only while the top gifter is seated in this room
                // (`monthTopGifterInRoom`); tap opens the gift ranking.
                AnimatedVisibility(
                    visible = globalLuckyBanner == null && ribbon == null && monthTopInRoom != null,
                    enter = slideInHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        initialOffsetX = { it },
                    ) + fadeIn(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        targetOffsetX = { -it },
                    ) + fadeOut(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                ) {
                    monthTopInRoom?.let { top ->
                        MonthTopGifterChip(
                            top = top,
                            onClick = { showRanking = true },
                        )
                    }
                }

                // ---- Generic top banner (gift / rocket / game / VIP /
                // event — Batch 2 part 4, Flutter `_enqueueTopBanner` +
                // `TopRoomBanner`) ---- One banner at a time in the same
                // shared slot: the Lucky banner wins while it shows,
                // the packages banner only fills the slot when this one
                // is free. Same slide: right → hold → left. Tap a
                // banner for another room asks "Enter this room?" first.
                val genericBanner = currentTopBanner
                AnimatedVisibility(
                    visible = globalLuckyBanner == null && ribbon == null && monthTopInRoom == null && genericBanner != null,
                    enter = slideInHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        initialOffsetX = { it },
                    ) + fadeIn(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                    exit = slideOutHorizontally(
                        animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS),
                        targetOffsetX = { -it },
                    ) + fadeOut(animationSpec = tween(LUCKY_TOP_BANNER_SLIDE_MS)),
                ) {
                    genericBanner?.let { item ->
                        TopBannerView(
                            item = item,
                            onTap = {
                                val targetRoom = item.roomId
                                if (!targetRoom.isNullOrBlank() && targetRoom != room.id) {
                                    pendingBannerRoom = targetRoom
                                }
                            },
                        )
                    }
                }

                // Stage button — stage mode on/off. Stage par sirf
                // 1 se 2 singer; niche comments area waisa hi rehta hai.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (stageMode) VybeDColors.Gold else VybeDColors.PurpleMid,
                            )
                            .clickable { stageMode = !stageMode }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = if (stageMode) Color.Black else VybeDColors.GoldBright,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Stage",
                            color = if (stageMode) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
                if (stageMode) {
                    StageView(
                        singers = stageSingers(seatedList, viewModel.myUserId),
                        singerName = ::seatName,
                        myUserId = viewModel.myUserId,
                        singingGrade = if (isSeated && !uiState.muted) singingGrade else null,
                        onCloseStage = { stageMode = false },
                        onEffectsChanged = { bass, treble, echo ->
                            voiceController?.setSingingEffects(bass, treble, echo)
                        },
                    )
                } else {
                // ---- (b) Seats grid ----
                // Extracted (SeatGrid): its params are plain data, so a
                // chat-line or mic change does not re-run the grid items —
                // Compose skips it when the seat data is unchanged.
                SeatGrid(
                    seatCount = uiState.seatCount,
                    seatedList = seatedList,
                    seatIndexByUserId = uiState.seatIndexByUserId,
                    mySeatIndex = mySeatIndex,
                    muted = uiState.muted,
                    mutedUserIds = uiState.mutedUserIds,
                    lockedSeats = uiState.lockedSeats,
                    seatReactions = seatReactions,
                    // Song baj raha ho to apni DP ke bahar sound
                    // rings (Flutter parity).
                    speakingUserIds = if (uiState.bgmPlaying) {
                        speakingUserIds + viewModel.myUserId
                    } else {
                        speakingUserIds
                    },
                    vipLevelFor = { userId ->
                        uiState.vipLevelByUserId[userId]
                            ?: if (userId == viewModel.myUserId) myVipLevel else 0
                    },
                    cosmeticsFor = { userId ->
                        val server = uiState.memberCosmetics[userId]
                        if (userId == viewModel.myUserId &&
                            server?.avatarKey.isNullOrBlank()
                        ) {
                            (server ?: MemberCosmetics())
                                .copy(avatarKey = viewModel.myAvatarKey)
                        } else {
                            server
                        }
                    },
                    blockFrameEffects = uiState.blockFrameEffects,
                    roleFor = { userId -> viewModel.roleFor(userId) },
                    seatName = ::seatName,
                    receivedCoinsFor = { userId -> receivedCoinsByUser[userId] ?: 0L },
                    onSeatTap = ::onSeatTap,
                    onSeatDpCenter = { userId, center ->
                        if (seatDpCenters[userId] != center) {
                            seatDpCenters[userId] = center
                        }
                    },
                )
                }

                // Singing grade pill (StarMaker jaisa S/A/B/C) — sirf
                // apni voice par banta hai, music par nahi. Seat par
                // unmuted hote hue lagatar gaane par dikhta hai; BGM
                // chal raha ho to jaldi, warna sustained singing par.
                val gradeState = singingGrade
                AnimatedVisibility(
                    visible = !stageMode && gradeState != null && isSeated && !uiState.muted &&
                        (uiState.bgmPlaying || (gradeState?.voicedMs ?: 0L) >= 1600L),
                    enter = fadeIn(animationSpec = tween(200)),
                    exit = fadeOut(animationSpec = tween(200)),
                ) {
                    if (gradeState != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF1A1206).copy(alpha = 0.88f))
                                    .border(
                                        1.dp,
                                        Color(0xFFFFC94D).copy(alpha = 0.85f),
                                        RoundedCornerShape(999.dp),
                                    )
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = gradeState.grade,
                                    color = Color(0xFFFFC94D),
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Singing ${gradeState.score}",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (gradeState.note.isNotBlank()) {
                                        Text(
                                            text = gradeState.note,
                                            color = Color(0xFFFFE3A3),
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Announcement bar (Tinni jaisa): dark bar, tap =
                // room settings jahan announcement set hota hai.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF2A1F12).copy(alpha = 0.92f))
                        .clickable { openSettings(RoomSettingsSection.GENERAL) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = uiState.announcement.ifBlank {
                            "Set room announcements of \u2265 20 words"
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (uiState.announcement.isBlank()) {
                        Text("+16200", color = Color(0xFF35D6FF), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }

                // ---- (c) Chat area: placeholder messages + typing box ----
                // Extracted (RoomChatList): keyed by message id, so a new
                // line appends without re-laying out the old ones, and a
                // chat clear never reuses the wrong item slots (blink fix).
                RoomChatList(
                    messages = visibleMessages,
                    ownerName = room.ownerName,
                    ownerId = room.ownerUserId,
                    adminUserIds = uiState.adminUserIds,
                    vipLevelFor = { userId ->
                        uiState.vipLevelByUserId[userId]
                            ?: if (userId == viewModel.myUserId) myVipLevel else 0
                    },
                    onMessageOptions = { optionsMessage = it },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                )
                // ---- @mention suggestions (Flutter `MentionSuggestionList`) ----
                // Typing "@" shows the seated users above the input box;
                // tap one to insert "@Name ". Losing focus closes the list.
                val mentionQuery = if (chatInputFocused) parseMentionQuery(draft, draft.length) else null
                val mentionList = mentionQuery?.let { query ->
                    mentionCandidates(
                        query.query,
                        seatedList.map { id ->
                            MentionCandidate(id, seatName(id))
                        },
                    )
                } ?: emptyList()
                if (mentionList.isNotEmpty() && mentionQuery != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 4.dp),
                    ) {
                        mentionList.forEach { candidate ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val (newText, _) = insertMention(
                                            draft, mentionQuery, candidate, draft.length,
                                        )
                                        draft = newText
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    imageUrl = null,
                                    displayName = candidate.displayName,
                                    modifier = Modifier.size(28.dp),
                                    fontSize = 12.sp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = candidate.displayName,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                // ---- Bottom bar (Tinni jaisa): Type a message pill
                // + emoji / mic / gift / mail / grid, ek hi row me.
                // Photo, BGM aur baaki sab grid (tools) me milte hain;
                // draft likha ho to mail ki jagah send dikhta hai.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VybeDColors.PurpleMid.copy(alpha = 0.92f))
                        .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Type a message", color = VybeDColors.Muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { chatInputFocused = it.isFocused },
                    )
                    IconButton(onClick = { sheet = RoomSheet.EMOJI }) {
                        Icon(Icons.Default.EmojiEmotions, contentDescription = "Emoji", tint = Color.White, modifier = Modifier.size(26.dp))
                    }
                    IconButton(onClick = { viewModel.toggleMute() }) {
                        Icon(
                            if (uiState.muted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (uiState.muted) "Unmute" else "Mute",
                            tint = if (uiState.muted) VybeDColors.Danger else Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    IconButton(onClick = {
                        giftInitialTab = GiftCategory.POPULAR
                        sheet = RoomSheet.GIFT
                    }) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = "Gift", tint = VybeDColors.GoldBright, modifier = Modifier.size(28.dp))
                    }
                    if (draft.isNotBlank()) {
                        IconButton(onClick = ::sendDraft) {
                            Icon(Icons.Default.Send, contentDescription = "Send message", tint = Color.White, modifier = Modifier.size(25.dp))
                        }
                    } else {
                        IconButton(onClick = { sheet = RoomSheet.MESSAGES }) {
                            Icon(Icons.Default.Email, contentDescription = "Messages", tint = Color.White, modifier = Modifier.size(25.dp))
                        }
                    }
                    IconButton(onClick = { sheet = RoomSheet.TOOLS }) {
                        Icon(Icons.Default.GridView, contentDescription = "More tools", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                }
                // Chhota music panel: continue nahi dikhta — sirf BGM
                // touch par show, back/stop par gayab.
                if (bgmBarVisible && uiState.bgmActive) {
                    BgmMiniPlayerBar(
                        viewModel = viewModel,
                        onOpenPanel = { sheet = RoomSheet.BGM },
                        onStopped = { bgmBarVisible = false },
                    )
                }
            }

            // Chhota music panel khula ho to panel ke upar kahin bhi
            // touch = panel gayab (gaana/pause state waisa hi rahe).
            if (bgmBarVisible && uiState.bgmActive && sheet == RoomSheet.NONE) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 170.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { bgmBarVisible = false },
                )
            }

            // ---- (e) Floating Games button (F7): NOT mid-screen any
            // more — CenterEnd floated over the seats grid (row 2/3's
            // 5th seat, Royal Darbar + Game Zone Live). It now sits at
            // the side just above the bottom bar, over the chat area,
            // stacked above the Combo button (same side, same zone).
            if (!showRanking && !showGames && openEventPageUrl == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 76.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    // Rocket (Tinni jaisa, right side): tap = rocket.
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { sheet = RoomSheet.ROCKET },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.RocketLaunch,
                            contentDescription = "Rocket",
                            tint = Color(0xFF35D6FF),
                            modifier = Modifier.size(34.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    // Gamepad (Tinni jaisa): safed gamepad, gold dice nahi.
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .clickable { showGames = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SportsEsports,
                            contentDescription = "Games",
                            tint = Color(0xFF2A2140),
                            modifier = Modifier.size(36.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Events: Game button ke bilkul niche (preview v6).
                    // H5 fail = hidden (no native banner).
                    if (!eventBannersH5Failed) {
                        H5EventBannersCarousel(
                            navGuard = navGuard,
                            onOpenEventPage = { target, eventPage ->
                                openEventPageUrl =
                                    H5Pages.roomEventsUrl(target, eventPage)
                            },
                            onOpenRoomById = { id ->
                                // Same as a cross-room top banner tap:
                                // ask "Enter this room?" first (the
                                // confirm dialog below switches rooms).
                                if (id.isNotBlank() && id != room.id) {
                                    pendingBannerRoom = id
                                }
                            },
                            onNotice = ::notice,
                            onLoadError = { eventBannersH5Failed = true },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    // LP pouch: Events ke bilkul niche, bottom bar ke
                    // upar (preview v6). Pehla touch = OPEN popup.
                    if (uiState.pouchActive && !uiState.pouchClaimed) {
                        LpPouchArt(
                            modifier = Modifier.clickable { lpOpenShown = true },
                            size = 88.dp,
                        )
                    }
                }
            }

            // LP OPEN popup: screen ke beech me, sirf OPEN button.
            // Bahar touch/back = popup gayab bina claim; OPEN touch =
            // coins wallet me auto add (exactly-once claimPouch).
            if (lpOpenShown && uiState.pouchActive && !uiState.pouchClaimed) {
                LpOpenPopup(
                    onDismiss = { lpOpenShown = false },
                    onOpen = {
                        val share = if (uiState.pouchSlots > 0) {
                            uiState.pouchTotalCoins / uiState.pouchSlots
                        } else {
                            0
                        }
                        lpOpenShown = false
                        viewModel.claimPouch()
                        notice("Red pocket claimed \u2014 $share coins.")
                    },
                )
            }

            // ---- Full-screen overlays: ranking + games ----
            if (showRanking) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GiftRankingScreen(
                        onBack = { showRanking = false },
                        appState = appState,
                    )
                }
            }
            if (showGames) {
                Box(modifier = Modifier.fillMaxSize()) {
                    GamesScreen(
                        navGuard = navGuard,
                        appState = appState,
                        viewModel = viewModel,
                        onBack = { showGames = false },
                        onNotice = ::notice,
                        roomId = room.roomNumber,
                        onOpenRoomById = { id ->
                            // Ludo banner Confirm (already confirmed
                            // in the H5 popup — no second dialog):
                            // close the games overlay and switch
                            // rooms through the same shell path as a
                            // cross-room top banner. Same room = stay.
                            if (id.isNotBlank() && id != room.id &&
                                id != room.roomNumber
                            ) {
                                showGames = false
                                onOpenRoom?.invoke(id)
                            }
                        },
                    )
                }
            }

            // ---- Room events page (2026-12-10): FULL SCREEN H5Screen,
            // not a bottom sheet (Mr. Wrong: "Full screen page khulega").
            // Back or the page's X button clears the URL and returns
            // to the room.
            val eventPageUrl = openEventPageUrl
            if (eventPageUrl != null) {
                Box(modifier = Modifier.fillMaxSize()) {
                    H5Screen(
                        title = H5Pages.titleFor("room-events"),
                        url = eventPageUrl,
                        navGuard = navGuard,
                        onBack = { openEventPageUrl = null },
                        onEventClose = { openEventPageUrl = null },
                    )
                }
            }
            if (showSharing) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SharingScreen(
                        title = uiState.roomName,
                        roomId = room.roomNumber,
                        navGuard = navGuard,
                        onBack = { showSharing = false },
                    )
                }
            }

            // ---- Room information dialog (Flutter `_showRoomInformation`) ----
            if (showRoomInfo) {
                RoomInfoDialog(
                    roomName = uiState.roomName,
                    roomNumber = room.roomNumber,
                    themeLabel = RoomTheme.entries.firstOrNull { it.id == uiState.themeId }?.label
                        ?: uiState.themeId,
                    roomLevel = viewModel.roomLevel(),
                    announcement = uiState.announcement,
                    roomMode = uiState.roomMode,
                    onClose = { showRoomInfo = false },
                )
            }

            // ---- Cross-room banner confirm (Flutter `_onTopBannerTap`) ----
            // "Enter this room?" — Cancel stays, Confirm leaves this
            // room and opens the target (the shell switches rooms).
            val bannerTarget = pendingBannerRoom
            if (bannerTarget != null) {
                AlertDialog(
                    onDismissRequest = { pendingBannerRoom = null },
                    title = { Text("Enter this room?", color = Color.White) },
                    text = {
                        Text(
                            "Tip: Swipe left on the floating panel to close it quickly",
                            color = VybeDColors.Muted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                pendingBannerRoom = null
                                onOpenRoom?.invoke(bannerTarget)
                            },
                        ) { Text("Confirm", color = VybeDColors.Gold) }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingBannerRoom = null }) {
                            Text("Cancel", color = Color.White)
                        }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }

            // ---- Chat message options (Flutter `_showChatMessageOptions`:
            // Copy + Report; Delete is the local moderation companion) ----
            val messageOptions = optionsMessage
            if (messageOptions != null) {
                val canDelete = messageOptions.isMine || viewModel.isRoomOwner ||
                    viewModel.myUserId in uiState.adminUserIds
                AlertDialog(
                    onDismissRequest = { optionsMessage = null },
                    title = { Text("Message options", color = Color.White) },
                    text = {
                        Text(
                            messageOptions.text.ifBlank { "[Photo]" },
                            color = VybeDColors.Muted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                    as ClipboardManager
                                clipboard.setPrimaryClip(
                                    ClipData.newPlainText(
                                        "VybeD message",
                                        messageOptions.text.ifBlank { "[Photo]" },
                                    ),
                                )
                                optionsMessage = null
                                notice("Copied")
                            },
                        ) { Text("Copy", color = VybeDColors.Gold) }
                    },
                    dismissButton = {
                        Row {
                            if (canDelete) {
                                TextButton(
                                    onClick = {
                                        viewModel.deleteChatMessage(messageOptions.id)
                                        optionsMessage = null
                                        notice("Message deleted (local only).")
                                    },
                                ) { Text("Delete", color = VybeDColors.Danger) }
                            }
                            TextButton(
                                onClick = {
                                    optionsMessage = null
                                    sheet = RoomSheet.REPORT
                                },
                            ) { Text("Report", color = Color.White) }
                        }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }


            // ---- Password Room popup (Mr. Wrong, 2026-12-13) ----
            // Lock/unlock popup sirf room owner ko 2 second dikhta
            // hai, fir apne aap gayab — screenshot wali lines.
            // Style (18:46 IST): BLACK, 50% transparent, 20% chota
            // (0.8x — padding/icon/text sab 0.8x).
            val lockPopup = uiState.lockPopupLocked
            LaunchedEffect(lockPopup) {
                if (lockPopup != null) {
                    delay(2_000L)
                    viewModel.dismissLockPopup()
                }
            }
            if (lockPopup != null && viewModel.isRoomOwner) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(horizontal = 19.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = if (lockPopup) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(45.dp),
                        )
                        Spacer(modifier = Modifier.height(13.dp))
                        Text(
                            text = if (lockPopup) {
                                "Has been set as a password room\n" +
                                    "Entering the room requires a password: " +
                                    (uiState.roomPassword ?: "")
                            } else {
                                "No password required to enter the room\n" +
                                    "All unbanned users have access to the room"
                            },
                            color = Color(0xFFB9B3CC),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            // ---- Seat options (owner/admin, khali seat touch) ----
            // Floating card, 40% semi-transparent, text saaf safed.
            val optionsSeat = seatOptionsIndex
            if (optionsSeat != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { seatOptionsIndex = null },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .width(260.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF1A0B2E).copy(alpha = 0.4f))
                            .border(1.dp, VybeDColors.Gold, RoundedCornerShape(18.dp))
                            .clickable { }
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (optionsSeat == 0) "Host seat" else "Seat No.${optionsSeat + 1}",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        if (!isSeated && optionsSeat !in uiState.lockedSeats) {
                            TextButton(onClick = {
                                seatOptionsIndex = null
                                when (viewModel.tryTakeSeat(optionsSeat)) {
                                    SeatJoinResult.OK -> viewModel.showEntryEffect(
                                        viewModel.myDisplayName, myVehicleEmoji(),
                                        viewModel.myUserId, vipLevel = myVipLevel,
                                    )
                                    else -> notice("That seat is not available.")
                                }
                            }) {
                                Text("Sit on this seat", color = Color.White, fontSize = 15.sp)
                            }
                        }
                        TextButton(onClick = {
                            viewModel.toggleSeatLock(optionsSeat)
                            seatOptionsIndex = null
                        }) {
                            Text(
                                if (optionsSeat in uiState.lockedSeats) {
                                    "Unlock seat"
                                } else {
                                    "Lock seat"
                                },
                                color = Color.White,
                                fontSize = 15.sp,
                            )
                        }
                        TextButton(onClick = {
                            seatOptionsIndex = null
                            sheet = RoomSheet.SEAT
                        }) {
                            Text("Invite to seat", color = Color.White, fontSize = 15.sp)
                        }
                        TextButton(onClick = { seatOptionsIndex = null }) {
                            Text("Close", color = VybeDColors.Gold, fontSize = 15.sp)
                        }
                    }
                }
            }

            // ---- Password entry dialog (dusra user) ----
            if (uiState.needRoomPassword) {
                var enteredPassword by remember { mutableStateOf("") }
                AlertDialog(
                    onDismissRequest = onClose,
                    title = { Text("Password Room", color = Color.White) },
                    text = {
                        Column {
                            Text(
                                "Entering the room requires a password",
                                color = VybeDColors.Muted,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = enteredPassword,
                                onValueChange = {
                                    enteredPassword = it.filter { c -> c.isDigit() }.take(4)
                                },
                                singleLine = true,
                                isError = uiState.roomPasswordError,
                                supportingText = if (uiState.roomPasswordError) {
                                    { Text("Wrong password", color = VybeDColors.Danger) }
                                } else {
                                    null
                                },
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { viewModel.submitRoomPassword(enteredPassword) },
                        ) { Text("Enter", color = VybeDColors.Gold) }
                    },
                    dismissButton = {
                        TextButton(onClick = onClose) {
                            Text("Cancel", color = Color.White)
                        }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }

            // ---- Bottom sheets ----
            if (sheet != RoomSheet.NONE) {
                ModalBottomSheet(
                    onDismissRequest = ::closeSheet,
                    sheetState = sheetState,
                    containerColor = VybeDColors.PurpleMid,
                ) {
                    when (sheet) {
                        RoomSheet.GIFT -> GiftPanel(
                            viewModel = viewModel,
                            initialCategory = giftInitialTab,
                            onNotice = ::notice,
                            onClose = {
                                viewModel.resetGiftCombo()
                                closeSheet()
                            },
                        )
                        RoomSheet.EMOJI -> EmojiPanel(
                            onEmojiTap = { emoji -> draft += emoji },
                            onSendDraft = {
                                sendDraft()
                                closeSheet()
                            },
                            onClose = ::closeSheet,
                        )
                        RoomSheet.BGM -> BgmPanel(
                            viewModel = viewModel,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.TOOLS -> RoomToolsPanel(
                            viewModel = viewModel,
                            onTool = ::onTool,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.SETTINGS -> RoomSettingsSheet(
                            viewModel = viewModel,
                            initialSection = settingsSection,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.OWNER_PANEL -> RoomOwnerPanel(
                            viewModel = viewModel,
                            userName = ::seatName,
                            onRoomDeleted = {
                                closeSheet()
                                notice("Room deleted (local only).")
                                onRoomDeleted?.invoke(room.id)
                                onClose()
                            },
                            onOwnerIdChanged = { oldId, newId ->
                                onOwnerIdChanged?.invoke(oldId, newId)
                            },
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.ADMIN -> {
                            val targetId = adminUserId
                            if (targetId != null) {
                                RoomAdminSheet(
                                    userId = targetId,
                                    userName = seatName(targetId),
                                    isOwner = targetId == room.ownerUserId,
                                    vipLevel = uiState.vipLevelByUserId[targetId]
                                        ?: if (targetId == viewModel.myUserId) myVipLevel else 0,
                                    viewModel = viewModel,
                                    onSendGift = {
                                        giftInitialTab = GiftCategory.POPULAR
                                        sheet = RoomSheet.GIFT
                                    },
                                    onNotice = ::notice,
                                    onClose = ::closeSheet,
                                )
                            }
                        }
                        RoomSheet.ROCKET -> RocketSheet(
                            viewModel = viewModel,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.LUCKY_NUMBER -> LuckyNumberSheet(
                            viewModel = viewModel,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.LUCKY_POUCH -> LuckyPouchSheet(
                            viewModel = viewModel,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.SEAT -> SeatManageSheet(
                            viewModel = viewModel,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                            onUserSeated = { guestId ->
                                viewModel.showEntryEffect(
                                    seatName(guestId),
                                    guestVehicleEmoji(guestId),
                                    guestId,
                                    vipLevel = uiState.vipLevelByUserId[guestId] ?: 0,
                                    videoKey = entryVideoKeyFor(
                                        uiState.memberCosmetics[guestId]?.entryVideoKey,
                                        uiState.memberCosmetics[guestId]?.vehicleVideoKey,
                                        uiState.vipLevelByUserId[guestId] ?: 0,
                                    ),
                                )
                            },
                        )
                        RoomSheet.BLOCK_EFFECTS -> BlockEffectsSheet(
                            viewModel = viewModel,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.REPORT -> ReportSheet(
                            viewModel = viewModel,
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.MESSAGES -> RoomMessagesSheet(
                            viewModel = viewModel,
                            onClose = ::closeSheet,
                        )
                        // Batch 2 part 3 — score list, join-request
                        // review, room blacklist, rocket level page.
                        RoomSheet.SCORE_LIST -> ScoreListSheet(
                            roomName = room.name,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.JOIN_REQUESTS -> JoinRequestReviewSheet(
                            requests = uiState.joinRequests.map {
                                RoomJoinRequest(
                                    userId = it.userId,
                                    displayName = it.displayName?.ifBlank { null } ?: it.userId,
                                    avatarUrl = it.avatarKey,
                                )
                            },
                            onRefresh = { viewModel.refreshRoom() },
                            onResolve = { request, action ->
                                when (action) {
                                    JoinRequestAction.APPROVE -> viewModel.approveJoinRequest(request.userId)
                                    JoinRequestAction.REJECT -> viewModel.declineJoinRequest(request.userId)
                                }
                            },
                            onClose = ::closeSheet,
                        )
                        RoomSheet.ROOM_BLACKLIST -> RoomBlacklistScreen(
                            // Permanent kicks land in the banned set,
                            // so they show here until the owner
                            // unblocks them (kick popup -> Block List).
                            initialEntries = uiState.bannedUserIds.map { id ->
                                RoomBlacklistEntry(
                                    userId = id,
                                    displayName = uiState.memberNames[id] ?: seatName(id),
                                    publicId = id,
                                )
                            },
                            isAdmin = canManageRoom(
                                viewModel.isRoomOwner,
                                viewModel.myUserId in uiState.adminUserIds,
                            ),
                            onBlock = { viewModel.banUser(it) },
                            onUnblock = { viewModel.unbanUser(it) },
                            onBack = ::closeSheet,
                        )
                        RoomSheet.ROCKET_LEVEL -> RocketLevelScreen(
                            viewModel = viewModel,
                            roomName = room.name,
                            roomNumber = room.roomNumber,
                            onlineCount = room.online,
                            onBack = ::closeSheet,
                        )
                        RoomSheet.PUBLIC_SCREEN -> PublicScreenSheet(
                            viewModel = viewModel,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.NONE -> Unit
                    }
                }
            }

            // ---- Jeevant gift shows (parallel, taps pass through) ----
            // Every show at once. NORMAL big gift: 55-70% pop-in/
            // flight, flower/coin rain on big wins, win orb ONLY
            // above 5x. LUCKY (2026-12-19 final): normal ~1/4
            // size, at once from the bottom straight to the
            // receiver's seat DP, no stop in the middle, and NO
            // background/yellow curtain behind it. No overlay
            // takes pointer input — room taps and game bets are
            // never blocked.
            jeevantShows.filter { it.senderId !in blockedUserIds }
                .forEachIndexed { index, show ->
                key(show.id) {
                    JeevantShowOverlay(
                        show = show,
                        stackIndex = index,
                        seatDpCenter = seatDpCenters[show.receiverId],
                    )
                }
            }

            // ---- Counting strips (chat ke thik upar) ----
            // One strip per sender run, xN ticking in place, red
            // +coins pill, milestone gold. Fixed place above the
            // bottom bar so chat/welcome never collide with it.
            val visibleStrips = jeevantStrips.filter { it.senderId !in blockedUserIds }.takeLast(3)
            if (visibleStrips.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, end = 96.dp, bottom = 132.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    visibleStrips.forEach { strip ->
                        key(strip.runKey) {
                            JeevantCountingStrip(show = strip)
                        }
                    }
                }
            }

            // ---- Combo button (big pink/red circle, bottom right) ----
            // Appears after the first gift is sent in this room; tap =
            // re-send that gift to the same recipients, fast path.
            // Hidden while a full-screen overlay (ranking / games /
            // sharing) is open.
            if (lastSentGift != null && !showRanking && !showGames && !showSharing) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 132.dp),
                ) {
                    LuckyComboButton(onClick = {
                        if (!viewModel.comboSendLastGift()) {
                            notice("Not enough coins for the combo send.")
                        }
                    })
                }
            }

            // ---- Vehicle entry overlay (native animation, taps pass through) ----
            // A blocked user's entry effect never shows (gap d).
            EntryEffectOverlay(
                effect = entryEffect?.takeIf {
                    it.userId.isNullOrBlank() || it.userId !in blockedUserIds
                },
                onClear = { viewModel.clearEntryEffect() },
            )
        }
    }
}

/**
 * Seats grid, extracted from [RoomScreen] so it is its own composition
 * scope: it only re-runs when the seat data changes, not on every chat
 * line or mic toggle. Items are keyed by seat index (seat indices are
 * stable identities — seat N is always seat N), so a seat-count change
 * never reuses the wrong tile.
 */
/** Gol (circular) dark header button — reference screenshot style. */
@Composable
private fun HeaderCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color(0xFF241447).copy(alpha = 0.85f))
            .border(1.5.dp, Color(0xFF7B5CFF), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun SeatGrid(
    seatCount: Int,
    seatedList: List<String>,
    seatIndexByUserId: Map<String, Int> = emptyMap(),
    mySeatIndex: Int,
    muted: Boolean,
    mutedUserIds: Set<String>,
    lockedSeats: Set<Int>,
    seatReactions: Map<String, SeatReaction>,
    speakingUserIds: Set<String> = emptySet(),
    vipLevelFor: (String) -> Int = { 0 },
    cosmeticsFor: (String) -> MemberCosmetics? = { null },
    blockFrameEffects: Boolean = false,
    roleFor: (String) -> SeatRole,
    seatName: (String) -> String,
    receivedCoinsFor: (String) -> Long = { 0L },
    onSeatTap: (seatIndex: Int, occupantId: String?) -> Unit,
    onSeatDpCenter: (userId: String, center: Offset) -> Unit = { _, _ -> },
) {
    val seatSize = seatSizeDp(seatCount)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = seatSize + 28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        items((0 until seatCount).toList(), key = { it }) { index ->
            // Jis seat par jo baitha hai wahi dikhega: asli seat
            // number se occupant, list order se nahi.
            val occupantId = seatIndexByUserId.entries
                .firstOrNull { it.value == index }?.key
                ?: if (seatIndexByUserId.isEmpty()) {
                    seatedList.getOrNull(index)
                } else {
                    null
                }
            SeatTile(
                seatNumber = index + 1,
                size = seatSize,
                occupantName = occupantId?.let { seatName(it) },
                isMine = index == mySeatIndex,
                isMuted = index == mySeatIndex && muted ||
                    (occupantId != null && occupantId in mutedUserIds),
                isLocked = occupantId == null && index in lockedSeats,
                reaction = occupantId?.let { seatReactions[it] },
                isSpeaking = occupantId != null && occupantId in speakingUserIds,
                vipLevel = occupantId?.let { vipLevelFor(it) } ?: 0,
                cosmetics = occupantId?.let { cosmeticsFor(it) },
                blockFrameEffects = blockFrameEffects,
                role = occupantId?.let { roleFor(it) } ?: SeatRole.MEMBER,
                // F2: received gift value for this seat's heart.
                receivedCoins = occupantId?.let { receivedCoinsFor(it) } ?: 0L,
                // F1: the tile hands its OWN occupant id to the tap
                // handler — the handler never re-indexes seatedList.
                onTap = { onSeatTap(index, occupantId) },
                occupantId = occupantId,
                onDpCenter = onSeatDpCenter,
            )
        }
    }
}

/**
 * One jeevant show. LUCKY: normal ~1/4 size, straight from the
 * bottom to the receiver's seat DP with no stop and nothing
 * behind it ([LuckyGiftFlight]). NORMAL big gift: rain behind,
 * pop-in + flight toward the seats, win orb (only above 5x) in
 * front. Parallel shows offset slightly so two gifts never hide
 * each other. No pointer input anywhere — taps pass through.
 */
@Composable
private fun JeevantShowOverlay(
    show: JeevantGiftShow,
    stackIndex: Int,
    seatDpCenter: Offset? = null,
) {
    val progress = remember(show.id) { Animatable(0f) }
    LaunchedEffect(show.id, show.isLucky) {
        progress.animateTo(
            1f,
            tween(
                durationMillis = if (show.isLucky) {
                    if (show.count > 1) LUCKY_STREAM_TOTAL_MS
                    else LUCKY_GIFT_FLIGHT_MS
                } else if (isGoldenTeaCupSingle(show.gift.id, show.count)) {
                    GOLDEN_TEA_CUP_SHOW_MS
                } else {
                    3_200
                },
            ),
        )
    }
    if (show.isLucky) {
        LuckyGiftFlight(
            show = show,
            stackIndex = stackIndex,
            seatDpCenter = seatDpCenter,
            progress = progress.value,
        )
        return
    }
    val p = progress.value
    val goldenTeaCup = isGoldenTeaCupSingle(show.gift.id, show.count)
    // Pop-in (0-18%), hold, then flight up + fade (78-100%).
    val popScale = when {
        p < 0.18f -> 0.35f + (p / 0.18f) * 0.75f
        p < 0.30f -> 1.10f - ((p - 0.18f) / 0.12f) * 0.10f
        else -> 1.0f
    }
    val flightStart = if (goldenTeaCup) 0.86f else 0.78f
    val flight = ((p - flightStart) / (1f - flightStart)).coerceIn(0f, 1f)
    val alpha = (1f - flight).coerceIn(0f, 1f)
    val rainTier = jeevantRainTier(show.unitCoinCost, show.multiplier)
    Box(modifier = Modifier.fillMaxSize()) {
        if (rainTier > 0) {
            JeevantRain(
                progress = p,
                tier = rainTier,
                seed = show.id.hashCode(),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(
                    x = (stackIndex * 18 - 18).dp,
                    y = (-40 - (flight * 220f).toInt() + stackIndex * 14).dp,
                )
                .scale(popScale * (1f - flight * 0.55f))
                .alpha(alpha),
            contentAlignment = Alignment.Center,
        ) {
            JeevantBigGift(show = show)
            if (shouldShowJeevantWinOrb(show.multiplier)) {
                JeevantWinOrb(
                    multiplier = show.multiplier,
                    winCoins = show.winCoins,
                    progress = (p / 0.30f).coerceIn(0f, 1f),
                )
            }
        }
    }
}

/**
 * The Lucky flight (2026-12-19 final): the gift appears at once
 * at the bottom at normal ~1/4 width and moves in ONE continuous
 * straight line to the receiver's seat DP — no pop-in, no hold,
 * no stop in the middle — shrinking as it lands on the DP and
 * fading only in the last stretch. NOTHING is drawn behind it:
 * no background, no yellow curtain, no shadow, no rain, no orb.
 * If the receiver's seat DP is not on screen (not seated / stage
 * mode), it flies to the seats area at the top instead, so the
 * gift is still always seen travelling up. No pointer input.
 */
@Composable
private fun LuckyGiftFlight(
    show: JeevantGiftShow,
    stackIndex: Int,
    seatDpCenter: Offset?,
    progress: Float,
) {
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var overlaySize by remember { mutableStateOf(Size.Zero) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                overlayOrigin = coords.positionInRoot()
                overlaySize = Size(
                    coords.size.width.toFloat(),
                    coords.size.height.toFloat(),
                )
            },
    ) {
        if (overlaySize.width > 0f && overlaySize.height > 0f) {
            val giftPx = overlaySize.width * LUCKY_GIFT_WIDTH_FRACTION
            // Start: bottom centre (parallel sends fan out a
            // little so they never hide each other).
            val startX = overlaySize.width / 2f + (stackIndex - 1) * 28f
            val startY = overlaySize.height - giftPx / 2f
            // End: the receiver's seat DP centre, in this
            // overlay's own coordinates.
            val end = seatDpCenter?.minus(overlayOrigin)
                ?: Offset(overlaySize.width / 2f, overlaySize.height * 0.22f)
            // Ek-baari combo: saari copies ek hi paint layer me
            // stream hoti hain (launch 600ms ke andar, flight
            // 600ms, aakhri copy ~1.2s me DP par). Ek touch = ek
            // copy, wahi rasta. Peeche koi background/yellow nahi.
            val copies = luckyStreamCopies(show.count)
            val totalMs = if (show.count > 1) {
                LUCKY_STREAM_TOTAL_MS
            } else {
                LUCKY_GIFT_FLIGHT_MS
            }
            val elapsedMs = (progress.coerceIn(0f, 1f) * totalMs).toInt()
            val thumbUrl = remember(show.gift.id, show.gift.assetKey) {
                buildAssetUrl(assetBaseUrl, giftThumbKey(show.gift))
                    .ifBlank {
                        buildAssetUrl(assetBaseUrl, giftImageKey(show.gift))
                    }
            }
            val painter = rememberAsyncImagePainter(model = thumbUrl)
            if (thumbUrl.isBlank() ||
                painter.state is AsyncImagePainter.State.Error
            ) {
                // Photo nahi to designed fallback, ek copy DP ki
                // taraf — gift kabhi blank nahi.
                val p = luckyStreamCopyProgress(elapsedMs, 0, 1)
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (luckyFlightLerp(startX, end.x, p) -
                                    giftPx / 2f).toInt(),
                                (luckyFlightLerp(startY, end.y, p) -
                                    giftPx / 2f).toInt(),
                            )
                        }
                        .scale(1f - p * 0.65f),
                    contentAlignment = Alignment.Center,
                ) {
                    JeevantBigGift(show = show)
                }
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    for (i in 0 until copies) {
                        val p = luckyStreamCopyProgress(
                            elapsedMs, i, copies,
                        )
                        if (p <= 0f) continue
                        val cx = luckyFlightLerp(startX, end.x, p)
                        val cy = luckyFlightLerp(startY, end.y, p)
                        val copyPx = giftPx * (1f - p * 0.65f)
                        val alpha = if (p < 0.85f) {
                            1f
                        } else {
                            (1f - (p - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        }
                        translate(cx - copyPx / 2f, cy - copyPx / 2f) {
                            with(painter) {
                                draw(
                                    size = Size(copyPx, copyPx),
                                    alpha = alpha,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Room chat list, extracted from [RoomScreen] for the same reason as
 * [SeatGrid]. Items are keyed by [LocalChatMessage.id] (stable, never
 * an index): appending a line does not re-lay out the old lines, and
 * clearing the chat cannot show the old sender/text in a reused slot.
 *
 * Batch 2 part 4: auto-scroll to the latest message on every new
 * line (Flutter `_scrollChatToLatest`, `room_screen.dart:1030`) and
 * long-press message options (Flutter `_showChatMessageOptions`).
 */
@Composable
private fun RoomChatList(
    messages: List<LocalChatMessage>,
    ownerName: String,
    ownerId: String,
    adminUserIds: Set<String>,
    vipLevelFor: (String) -> Int = { 0 },
    onMessageOptions: (LocalChatMessage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // Auto-scroll: every new line jumps to the latest (Flutter
    // `_scrollChatToLatest` — jumpTo max offset).
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(chatScrollTarget(messages.size))
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(messages, key = { it.id }) { message ->
            val giftCard = message.giftCard
            if (giftCard != null) {
                // Jeevant win/gift card: one row per run, updated
                // in place — never a line per tap.
                JeevantChatCardView(card = giftCard)
            } else if (message.isSystem) {
                Text(
                    text = message.text,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                val role = seatRoleFor(
                    message.senderId ?: "",
                    ownerId,
                    adminUserIds,
                ).let { computed ->
                    // Placeholder lines carry no sender id — fall back
                    // to the owner's name (the welcome row is the owner).
                    if (message.senderId.isNullOrBlank() && message.senderName == ownerName) {
                        SeatRole.OWNER
                    } else {
                        computed
                    }
                }
                ChatBubble(
                    message = message,
                    role = role,
                    vipLevel = message.senderId?.let { vipLevelFor(it) } ?: 0,
                    onLongPress = { onMessageOptions(message) },
                )
            }
        }
    }
}

/**
 * Room chat bubble — Phase 8 polish, custom Canvas tail.
 *
 * Mine: gold-tinted bubble, right side, tail on the right. Others:
 * purple bubble, left side, tail on the left. The tail is drawn with
 * `drawBehind` so it juts out past the bubble's rounded edge (no clip
 * — the LazyColumn's 12dp side padding leaves room for it).
 *
 * Batch 2 part 4: the sender line carries the owner red-home /
 * admin blue-person tag (Flutter `room_screen.dart:3595,5134`); a
 * photo message renders its image (Flutter `_sendRoomImage`); the
 * owner welcome row shows the owner's GIF DP; long-press opens the
 * message options (Flutter `_showChatMessageOptions`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubble(
    message: LocalChatMessage,
    role: SeatRole,
    vipLevel: Int = 0,
    onLongPress: () -> Unit,
) {
    val isMine = message.isMine
    // Chat bubble privilege (VIP2+): gold-tinted bubble for the VIP
    // sender, richer at higher levels; plain bubble below VIP2.
    // Equipped chat bubble ka rang sabse pehle; warna VIP bubble.
    val effectiveVip = maxOf(vipLevel, message.vipLevel)
    val bubbleColor = bubbleColorFor(message.bubbleId) ?: when {
        effectiveVip >= 5 -> VybeDColors.Gold.copy(alpha = 0.38f)
        effectiveVip >= 2 -> VybeDColors.Gold.copy(alpha = 0.26f)
        isMine -> VybeDColors.Gold.copy(alpha = 0.22f)
        else -> VybeDColors.PurpleCard
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {}, onLongClick = onLongPress),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 2.dp),
        ) {
            // Sender DP (GIF bhi) naam ke saath — welcome row par bhi.
            val senderAvatarUrl = ApiOrigin.fileUrlForKey(message.avatarKey)
                .takeIf { it.isNotBlank() }
            if (message.isWelcomeOwner || senderAvatarUrl != null) {
                UserAvatar(
                    imageUrl = senderAvatarUrl,
                    displayName = message.senderName,
                    modifier = Modifier.size(22.dp),
                    fontSize = 10.sp,
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (effectiveVip >= 1) {
                Text(
                    text = "VIP $effectiveVip",
                    color = Color.Black,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(VybeDColors.GoldBright)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = message.senderName,
                color = VipData.nameColourArgbForLevel(vipLevel)?.let { Color(it) }
                    ?: VipData.nameGradientArgbForLevel(vipLevel)?.firstOrNull()?.let { Color(it) }
                    ?: if (isMine) {
                        VybeDColors.Gold
                    } else {
                        VybeDColors.MutedDark
                    },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            // Owner red home / admin blue person tag.
            when (role) {
                SeatRole.OWNER -> {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Home,
                        contentDescription = "Room owner",
                        tint = Color(0xFFE53935),
                        modifier = Modifier.size(13.dp),
                    )
                }
                SeatRole.ADMIN -> {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Room admin",
                        tint = Color(0xFF2196F3),
                        modifier = Modifier.size(13.dp),
                    )
                }
                SeatRole.MEMBER -> Unit
            }
        }
        Box(
            modifier = Modifier
                .drawBehind {
                    // Small tail triangle jutting out of the bubble's top
                    // edge, left for others / right for mine.
                    val tail = Path().apply {
                        if (isMine) {
                            moveTo(size.width, 6.dp.toPx())
                            lineTo(size.width + 8.dp.toPx(), 10.dp.toPx())
                            lineTo(size.width, 18.dp.toPx())
                        } else {
                            moveTo(0f, 6.dp.toPx())
                            lineTo(-8.dp.toPx(), 10.dp.toPx())
                            lineTo(0f, 18.dp.toPx())
                        }
                        close()
                    }
                    drawPath(tail, bubbleColor)
                }
                .clip(RoundedCornerShape(12.dp))
                .background(bubbleColor)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column {
                // Equipped bubble asset image (server key) bubble ke andar upar.
                val bubbleAssetUrl = ApiOrigin.fileUrlForKey(message.bubbleAssetKey)
                if (bubbleAssetUrl.isNotBlank()) {
                    AsyncImage(
                        model = bubbleAssetUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
                // Photo message: the image (local content URI until an
                // uploaded key lands) + any caption text.
                val imageKey = message.imageKey
                if (!imageKey.isNullOrBlank()) {
                    AsyncImage(
                        model = imageKey,
                        contentDescription = "Photo message",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

/**
 * Three fixed seat sizes, Dart parity (`room_screen.dart`):
 * 57dp for 8–12 seats, 48dp for 13–24, 40dp for 25–42.
 */
fun seatSizeDp(seatCount: Int): Dp = when {
    seatCount <= 12 -> 57.dp
    seatCount <= 24 -> 48.dp
    else -> 40.dp
}

/**
 * One seat: a circle with an initial-letter tile + mic badge when
 * occupied, "+" when empty (a lock icon when locked). Tap an empty
 * seat to sit (local only), tap my own seat to stand up, tap another
 * seated user for the admin sheet.
 *
 * Batch 2 part 4: a seat reaction (emoji 3s / panda 5s) floats above
 * the seat (Flutter `_showSeatReaction` / `_showSeatPandaEmote`),
 * and the owner red-home / admin blue-person tag rides the tile
 * (Flutter `room_screen.dart:3595,5134`).
 */
/** Throne seat luxury: Host laal, baaki hari, sunehra frame. */
@Composable
private fun ThroneSeat(host: Boolean, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(
            if (host) R.drawable.throne_host_luxury else R.drawable.throne_guest_luxury,
        ),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

@Composable
private fun SeatTile(
    seatNumber: Int = 1,
    size: Dp,
    occupantName: String?,
    isMine: Boolean,
    isMuted: Boolean,
    isLocked: Boolean,
    reaction: SeatReaction?,
    isSpeaking: Boolean = false,
    vipLevel: Int = 0,
    cosmetics: MemberCosmetics? = null,
    blockFrameEffects: Boolean = false,
    role: SeatRole,
    receivedCoins: Long = 0L,
    onTap: () -> Unit,
    occupantId: String? = null,
    onDpCenter: (userId: String, center: Offset) -> Unit = { _, _ -> },
) {
    Column(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .clickable(onClick = onTap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Seat reaction: emoji, or the panda emote name (the VAP
        // video plays at connect time — locally a labelled chip).
        val reactionText = reaction?.let {
            if (it.isPanda) {
                "Panda ${it.emoji.removePrefix("[panda:").removeSuffix("]")}"
            } else {
                it.emoji
            }
        }
        if (reactionText != null) {
            Text(
                text = reactionText,
                color = VybeDColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.height(16.dp),
            )
        } else {
            Spacer(modifier = Modifier.height(16.dp))
        }
        // Speaking ring (LiveKit): bolne wale ki seat ke around
        // pulsing waves — Flutter _LiveMicWaves parity. Outer Box
        // avatar ke size ka hi hai, isliye layout nahi badalta;
        // ring 12dp bahar nikalta hai (Canvas overflow, clip nahi
        // hota). Ring sirf occupied + speaking seat par dikhta hai.
        Box(
            modifier = Modifier
                .size(size)
                .onGloballyPositioned { coords ->
                    // DP centre in root coordinates — the Lucky
                    // gift flight lands exactly here.
                    occupantId?.let { userId ->
                        onDpCenter(
                            userId,
                            coords.positionInRoot() + Offset(
                                coords.size.width / 2f,
                                coords.size.height / 2f,
                            ),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            if (isSpeaking) {
                SpeakingRing(
                    avatarSize = size,
                    vipLevel = vipLevel,
                    modifier = Modifier.size(size + 24.dp),
                )
            }
        // VIP frame animation behind the seat DP (VIP5-18 animated,
        // VIP1-4 still gold ring on the circle): petals peek out
        // around the DP, seat size and layout never change.
        if (occupantName != null && vipFrameIsAnimated(vipLevel)) {
            AnimatedVipFrame(
                vipLevel = vipLevel,
                size = size + 12.dp,
                modifier = Modifier.align(Alignment.Center),
            ) {}
        }
        Box(
            modifier = Modifier
                .size(size)
                .alpha(1f)
                .clip(CircleShape)
                .background(
                    if (occupantName != null) {
                        VybeDColors.PurpleFallback
                    } else if (seatNumber == 1) {
                        Color(0xFF3A0D12)
                    } else {
                        Color(0xFF06301F)
                    },
                )
                .border(
                    // Sunehra frame har seat par (throne seat).
                    width = 2.dp,
                    color = VybeDColors.Gold,
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (occupantName != null) {
                // Throne frame peeche, usi user ki DP uske andar.
                ThroneSeat(host = seatNumber == 1, modifier = Modifier.size(size))
                // GIF DP: seat avatar image (animated .gif) when the
                // backend delivers one; initial tile until then. The seat
                // circle (background + ring) stays on the outer Box, so
                // this one is transparent with no border of its own.
                // Asli DP (GIF bhi chalega) server avatar_key se;
                // frame: equipped frame asset, warna VIP1-18 frame
                // (fixed frame, sirf shine — block ho to nahi).
                val avatarUrl = ApiOrigin.fileUrlForKey(cosmetics?.avatarKey)
                    .takeIf { it.isNotBlank() }
                val showFrame = !blockFrameEffects &&
                    (vipLevel >= 1 || !cosmetics?.frameId.isNullOrBlank())
                if (showFrame) {
                    AnimatedVipFrame(vipLevel = vipLevel.coerceAtLeast(1), size = size) {
                        UserAvatar(
                            imageUrl = avatarUrl,
                            displayName = occupantName,
                            modifier = Modifier.size(size * 0.72f),
                            background = Color.Transparent,
                            textColor = Color(0xFFB1A6FF),
                            fontSize = if (size < 48.dp) 18.sp else 22.sp,
                        )
                    }
                    val frameUrl = ApiOrigin.fileUrlForKey(cosmetics?.frameAssetKey)
                    if (frameUrl.isNotBlank()) {
                        AsyncImage(
                            model = frameUrl,
                            contentDescription = null,
                            modifier = Modifier.size(size),
                        )
                    }
                } else {
                    UserAvatar(
                        imageUrl = avatarUrl,
                        displayName = occupantName,
                        modifier = Modifier.size(size * 0.72f),
                        background = VybeDColors.PurpleFallback,
                        textColor = Color(0xFFB1A6FF),
                        fontSize = if (size < 48.dp) 18.sp else 22.sp,
                    )
                }
                // Owner red home / admin blue person tag, top-left.
                if (role != SeatRole.MEMBER) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(
                                if (role == SeatRole.OWNER) Color(0xFFE53935)
                                else Color(0xFF2196F3),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (role == SeatRole.OWNER) {
                                Icons.Default.Home
                            } else {
                                Icons.Default.Person
                            },
                            contentDescription = if (role == SeatRole.OWNER) {
                                "Room owner"
                            } else {
                                "Room admin"
                            },
                            tint = Color.White,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
            } else {
                ThroneSeat(host = seatNumber == 1, modifier = Modifier.size(size))
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .size(size * 0.62f)
                            .clip(CircleShape)
                            .background(Color(0xCC1A0B2E))
                            .border(2.dp, VybeDColors.Gold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "Locked seat",
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(size * 0.42f),
                        )
                    }
                }
            }
        }
        // Mic badge, bottom-right (F9): a direct child of the OUTER
        // box, NOT of the clipped avatar circle above — inside the
        // circle the badge's outer half was cut off by the
        // `.clip(CircleShape)`. Nudged 2dp in so it sits fully inside
        // the tile (local state: only my mic flips).
        if (occupantName != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-2).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(
                        if (isMuted) VybeDColors.Danger else VybeDColors.OnlineGreen,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.Default.MicOff
                    } else {
                        Icons.Default.Mic
                    },
                    contentDescription = if (isMuted) "Mic off" else "Mic on",
                    tint = Color.Black,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = occupantName ?: if (seatNumber == 1) "Host" else "No.$seatNumber",
            color = VipData.nameColourArgbForLevel(vipLevel)?.let { Color(it) }
                ?: VipData.nameGradientArgbForLevel(vipLevel)?.firstOrNull()?.let { Color(it) }
                ?: if (isMine) VybeDColors.Gold else Color.White,
            fontSize = 11.sp,
            fontWeight = if (isMine) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(size + 16.dp),
        )
        // Seat-heart calculator (F2): received gift value under the
        // seat — heart + count, only once this user has received
        // gifts (Lucky gifts count 20%, normal 100%). The row is
        // always laid out at a fixed height so a gift landing never
        // shifts the other seats in its row.
        Row(
            modifier = Modifier
                .width(size + 16.dp)
                .height(14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (receivedCoins > 0L) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Gifts received",
                    tint = Color(0xFFFF4D6D),
                    modifier = Modifier.size(10.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = formatReceivedCoins(receivedCoins),
                    color = Color(0xFFFF8FA3),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Seat-heart count: grouped digits (1,234), no decimals. */
private fun formatReceivedCoins(coins: Long): String = "%,d".format(coins)

/** One bottom-bar button: icon + label, always visible, never dead. */
@Composable
private fun RoomBottomButton(
    label: String,
    icon: ImageVector,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(26.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Generic top banner (Flutter `TopRoomBanner`, `top_room_banner.dart`):
 * per-kind gradient (rocket levels get their own gradient), kind
 * label above the text, entering-user avatar when present. Tapping a
 * banner for another room asks "Enter this room?" first (handled by
 * the caller).
 */
@Composable
private fun TopBannerView(item: TopBannerItem, onTap: () -> Unit) {
    val gradient = topBannerGradient(item.kind, item.rocketLevel)
    val label = topBannerKindLabel(item.kind)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    gradient.map { Color(it) },
                ),
            )
            .border(1.dp, VybeDColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .clickable(onClick = onTap)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = item.avatarUrl,
            displayName = item.text,
            modifier = Modifier.size(32.dp),
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    color = VybeDColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Text(
                text = item.text,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One row of the room information dialog. */
@Composable
private fun RoomInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Room information dialog (Flutter `_showRoomInformation`,
 * `room_screen.dart:1999`): cover/theme, ID, name, level, country,
 * announcement, mode. Read-only rows — editing lives in Room
 * settings.
 */
@Composable
private fun RoomInfoDialog(
    roomName: String,
    roomNumber: String,
    themeLabel: String,
    roomLevel: Int,
    announcement: String,
    roomMode: String,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Room information", color = Color.White) },
        text = {
            Column {
                RoomInfoRow("Room cover", themeLabel)
                RoomInfoRow("Room ID", roomNumber)
                RoomInfoRow("Room name", roomName)
                RoomInfoRow("Room level", "Lv$roomLevel")
                RoomInfoRow("Room country", "-")
                RoomInfoRow(
                    "Room announcement",
                    announcement.ifBlank { "No announcement" },
                )
                RoomInfoRow("Room mode", roomMode)
            }
        },
        confirmButton = {
            TextButton(onClick = onClose) {
                Text("Close", color = VybeDColors.Gold)
            }
        },
        containerColor = VybeDColors.PurpleMid,
    )
}

/** Equipped chat-bubble id -> bubble rang. Null = koi bubble equipped nahi. */
internal fun bubbleColorFor(bubbleId: String?): Color? = when (bubbleId) {
    "bubble-gold" -> Color(0xFF8A6D1F)
    "bubble-heart" -> Color(0xFF7A2440)
    "bubble-king" -> Color(0xFF6B4E00)
    "bubble-dream" -> Color(0xFF3D348B)
    "bubble-nature" -> Color(0xFF1E5B3A)
    "bubble-dragon" -> Color(0xFF5B1F1F)
    "bubble-ice" -> Color(0xFF1F4E5B)
    "bubble-sakura" -> Color(0xFF7A3B57)
    else -> null
}
