package com.vybed.app.ui.room

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.gifts.GiftCategory
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.message.MessageStore
import com.vybed.app.ui.message.isSeen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.store.CosmeticsStore
import com.vybed.app.ui.store.StoreCatalog
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Which bottom sheet (if any) is open over the room. */
private enum class RoomSheet {
    NONE, GIFT, EMOJI, BGM, TOOLS, SETTINGS, ADMIN, ROCKET,
    LUCKY_NUMBER, LUCKY_POUCH, SEAT, BLOCK_EFFECTS, REPORT, MESSAGES,
    PUBLIC_SCREEN, OWNER_PANEL, TREASURY,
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
) {
    val viewModel: RoomViewModel = viewModel(
        factory = RoomViewModel.factory(room, appState),
    )
    val uiState by viewModel.uiState.collectAsState()
    // Gift effect on its own flow: the overlay used to collect the whole
    // uiState too (see GiftEffectOverlay) — one subscription less here.
    val giftEffect by viewModel.lastGiftEffect.collectAsState()
    val entryEffect by viewModel.lastEntryEffect.collectAsState()
    // Lucky gift display (local only): top banner, blue send strip,
    // prize pool (in the GiftPanel) and the Combo button.
    val luckyWin by viewModel.luckyWin.collectAsState()
    val winOrb by viewModel.winOrb.collectAsState()
    val coinRain by viewModel.coinRain.collectAsState()
    // The top banner is GLOBAL (video UPDATE §5 + 13:19 clarification):
    // the shared broadcast flow is the single rendered source — the
    // winning room sees its own win through it too, so the local
    // luckyBanner slot is never rendered (that would double the
    // banner in the winning room).
    val globalLuckyBanner by LuckyWinBroadcast.banner.collectAsState()
    val luckyPackagesActive by viewModel.luckyPackagesActive.collectAsState()
    val lastSentGift by viewModel.lastSentGift.collectAsState()
    val myVipLevel by appState.vipLevel.collectAsState()
    // Equipped cosmetics (vehicle for the entry effect).
    val context = LocalContext.current
    val cosmeticsStore = remember(context) { CosmeticsStore(context) }
    // Owner Panel Treasury + blocklist (singletons, one source of truth).
    val treasuryStore = remember(context) { TreasuryStore.get(context) }
    val blocklistStore = remember(context) { BlocklistStore.get(context) }
    val blockedUsers by blocklistStore.entries.collectAsState()
    val myCoins by appState.coins.collectAsState()
    // DM history for the Manage screen (same per-screen store pattern
    // as MessageScreen — one instance, same prefs file). Local
    // placeholder conversations are keyed by NAME (seed ids are
    // "dm_<name>"), so the lookup below is by display name; at
    // backend connect it becomes a userId lookup.
    val messageStore = remember(context) { MessageStore(context) }
    val messageState by messageStore.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf("") }
    var sheet by remember { mutableStateOf(RoomSheet.NONE) }
    // Which GiftPanel tab opens: POPULAR from the bottom-bar gift
    // button, LUCKY from the orange packages banner.
    var giftInitialTab by remember { mutableStateOf(GiftCategory.POPULAR) }
    var settingsSection by remember { mutableStateOf(RoomSettingsSection.GENERAL) }
    var adminUserId by remember { mutableStateOf<String?>(null) }
    var showRanking by remember { mutableStateOf(false) }
    var showGames by remember { mutableStateOf(false) }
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
    val mySeatIndex = seatedList.indexOf(viewModel.myUserId)
    val isSeated = mySeatIndex >= 0

    fun seatName(userId: String): String = when (userId) {
        room.ownerUserId -> room.ownerName
        viewModel.myUserId -> viewModel.myDisplayName
        else -> placeholderGuestName(userId)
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
    fun myVehicleEmoji(): String {
        val equippedId = cosmeticsStore.equippedFor(StoreCatalog.KIND_VEHICLE)
        val equippedEmoji = equippedId?.let { StoreCatalog.itemById(it)?.emoji }
        if (!equippedEmoji.isNullOrBlank()) return equippedEmoji
        return VipCatalog.vehicleEmojiForVipLevel(myVipLevel)
    }

    /**
     * Placeholder guests have no VIP data locally, so their entry
     * rides the first vehicle (VIP5 deer) — a placeholder, like the
     * guest seats themselves; the backend will send the real vehicle.
     */
    fun guestVehicleEmoji(): String = VipCatalog.vehicleEmojiForVipLevel(5)

    fun onSeatTap(index: Int) {
        when {
            index == mySeatIndex -> viewModel.standUp()
            index < seatedList.size -> adminUserId = seatedList[index].also {
                sheet = RoomSheet.ADMIN
            }
            index in uiState.lockedSeats -> notice("That seat is locked.")
            isSeated -> notice("You are already seated — tap your seat to stand up.")
            else -> {
                // Checked seat join (dedup work): tryTakeSeat says WHY
                // a seat refuses (banned / locked / full / occupied /
                // already seated) instead of a flat Boolean — a flat
                // false is what turns into a wrong "not available".
                when (val result = viewModel.tryTakeSeat(index)) {
                    SeatJoinResult.OK -> viewModel.showEntryEffect(viewModel.myDisplayName, myVehicleEmoji())
                    SeatJoinResult.BANNED -> notice("You are banned from this room.")
                    SeatJoinResult.LOCKED -> notice("That seat is locked.")
                    SeatJoinResult.FULL -> notice("That seat is not available.")
                    SeatJoinResult.ALREADY_SEATED -> notice("You are already seated — tap your seat to stand up.")
                    // Occupied seat: admin sheet, as `index < seatedList.size` does above.
                    SeatJoinResult.OCCUPIED -> Unit
                }
            }
        }
    }

    fun sendDraft() {
        if (draft.isBlank()) return
        viewModel.sendMessageLocal(draft)
        draft = ""
    }

    /** Basic Tools routing — every item does something (local only). */
    fun onTool(tool: RoomTool) {
        when (tool) {
            RoomTool.LUCKY_NUMBER_GAME, RoomTool.LUCKY_NUMBER ->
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
            RoomTool.PRIVATE_ROOM -> openSettings(RoomSettingsSection.PRIVATE)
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
            // Room Owner Panel — the tile itself is owner-only (filtered
            // in RoomToolsPanel); the panel re-checks ownership too.
            RoomTool.OWNER_PANEL -> sheet = RoomSheet.OWNER_PANEL
        }
    }

    BackHandler(enabled = showRanking) { showRanking = false }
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
                // ---- (a) Header: name + number + online + minimize + ranking + close ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.roomName,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ID: ${room.roomNumber}",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(VybeDColors.OnlineGreen, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${room.online} online",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (uiState.vipOnlyLevel > 0) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "VIP ${uiState.vipOnlyLevel}+",
                                    color = VybeDColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                            if (uiState.counterEnabled) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Charm ${uiState.counterValue}",
                                    color = VybeDColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        if (uiState.announcement.isNotBlank()) {
                            Text(
                                text = uiState.announcement,
                                color = VybeDColors.Gold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = { onMinimize?.invoke() }) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Minimize room",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    IconButton(onClick = { showRanking = true }) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = "Gift ranking",
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Leave room",
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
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
                AnimatedVisibility(
                    visible = globalLuckyBanner == null && luckyPackagesActive,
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

                // ---- (b) Seats grid ----
                // Extracted (SeatGrid): its params are plain data, so a
                // chat-line or mic change does not re-run the grid items —
                // Compose skips it when the seat data is unchanged.
                SeatGrid(
                    seatCount = uiState.seatCount,
                    seatedList = seatedList,
                    mySeatIndex = mySeatIndex,
                    muted = uiState.muted,
                    mutedUserIds = uiState.mutedUserIds,
                    lockedSeats = uiState.lockedSeats,
                    seatName = ::seatName,
                    onSeatTap = ::onSeatTap,
                )

                // ---- (c) Chat area: placeholder messages + typing box ----
                // Extracted (RoomChatList): keyed by message id, so a new
                // line appends without re-laying out the old ones, and a
                // chat clear never reuses the wrong item slots (blink fix).
                RoomChatList(
                    messages = uiState.messages,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = { Text("Type a message…", color = VybeDColors.Muted) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(onClick = ::sendDraft) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "Send message",
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                // ---- (d) Bottom bar: mic / gift / emoji / BGM / more ----
                // All five buttons open real panels (local only).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoomBottomButton(
                        label = if (uiState.muted) "Muted" else "Mic",
                        icon = if (uiState.muted) Icons.Default.MicOff else Icons.Default.Mic,
                        tint = if (uiState.muted) VybeDColors.Danger else VybeDColors.Gold,
                        onClick = { viewModel.toggleMute() },
                    )
                    RoomBottomButton(
                        label = "Gift",
                        icon = Icons.Default.CardGiftcard,
                        onClick = {
                            giftInitialTab = GiftCategory.POPULAR
                            sheet = RoomSheet.GIFT
                        },
                    )
                    RoomBottomButton(
                        label = "Emoji",
                        icon = Icons.Default.EmojiEmotions,
                        onClick = { sheet = RoomSheet.EMOJI },
                    )
                    RoomBottomButton(
                        label = "BGM",
                        icon = Icons.Default.MusicNote,
                        onClick = { sheet = RoomSheet.BGM },
                    )
                    RoomBottomButton(
                        label = "More",
                        icon = Icons.Default.MoreHoriz,
                        onClick = { sheet = RoomSheet.TOOLS },
                    )
                }
            }

            // ---- (e) Floating Games button (Dart parity: floating side) ----
            if (!showRanking && !showGames) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 8.dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(VybeDColors.Gold)
                        .clickable { showGames = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Casino,
                        contentDescription = "Games",
                        tint = Color.Black,
                        modifier = Modifier.size(28.dp),
                    )
                }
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
                    )
                }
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
                            onOpenTreasury = { sheet = RoomSheet.TREASURY },
                            onNotice = ::notice,
                            onClose = ::closeSheet,
                        )
                        // ---- Treasury Dashboard (Owner Panel entry) ----
                        // Dashboard -> ID search -> open user -> Manage.
                        // All Manage actions are wired to the real local
                        // functions here (ban/unban, block/unblock,
                        // mute, admin, ID change with Party sync) —
                        // nothing is left on a disabled stub.
                        RoomSheet.TREASURY -> TreasuryDashboard(
                            store = treasuryStore,
                            knownUsers = uiState.seatedUserIds.map {
                                TreasuryUser(it, seatName(it))
                            },
                            userName = ::seatName,
                            myUserId = viewModel.myUserId,
                            currentRoom = ManagedRoomVisit(
                                roomId = room.roomNumber,
                                roomName = uiState.roomName,
                            ),
                            isBanned = { it in uiState.bannedUserIds },
                            isBlocked = { id ->
                                blockedUsers.any { it.userId == id }
                            },
                            isMuted = { it in uiState.mutedUserIds },
                            isAdmin = { it in uiState.adminUserIds },
                            isSeated = { it in uiState.seatedUserIds },
                            onBanToggle = { id ->
                                if (id in uiState.bannedUserIds) {
                                    viewModel.unbanUser(id)
                                } else {
                                    viewModel.banUser(id)
                                }
                            },
                            onBlockToggle = { id ->
                                if (blocklistStore.isBlocked(id)) {
                                    blocklistStore.unblock(id)
                                } else {
                                    blocklistStore.block(id, seatName(id))
                                }
                                true
                            },
                            onMuteToggle = { viewModel.toggleMuteUser(it) },
                            onAdminToggle = { viewModel.toggleAdmin(it) },
                            onChangeId = { newId ->
                                val oldId = uiState.room.roomNumber
                                if (viewModel.changeOwnerId(newId)) {
                                    onOwnerIdChanged?.invoke(oldId, newId)
                                    true
                                } else {
                                    false
                                }
                            },
                            myWalletBalance = myCoins,
                            dmMessagesFor = { _, displayName ->
                                val convId = messageState.conversations
                                    .firstOrNull {
                                        it.name.equals(displayName, ignoreCase = true)
                                    }?.id
                                if (convId != null) messageStore.messagesFor(convId) else emptyList()
                            },
                            dmSeenTextFor = { _, displayName ->
                                val convId = messageState.conversations
                                    .firstOrNull {
                                        it.name.equals(displayName, ignoreCase = true)
                                    }?.id
                                    ?: return@TreasuryDashboard null
                                val lastOutgoing = messageStore.messagesFor(convId)
                                    .lastOrNull { it.fromMe }
                                    ?: return@TreasuryDashboard null
                                when {
                                    lastOutgoing.isSeen() -> "Seen ${lastOutgoing.time}"
                                    lastOutgoing.delivered -> "Delivered ${lastOutgoing.time}"
                                    else -> "Sent ${lastOutgoing.time}"
                                }
                            },
                            onFundTreasury = { amountText ->
                                val amount = parseTreasuryAmount(amountText)
                                    ?: return@TreasuryDashboard "Enter an amount above 0."
                                if (amount <= 0L) {
                                    return@TreasuryDashboard "Enter an amount above 0."
                                }
                                // Cut my wallet FIRST; refund it if the
                                // Treasury fund fails, so coins are
                                // never lost between the two stores.
                                if (!appState.adjustCoins(-amount)) {
                                    return@TreasuryDashboard "Not enough coins in your wallet."
                                }
                                val error = treasuryStore.fund(
                                    viewModel.myUserId,
                                    amountText,
                                )
                                if (error != null) {
                                    appState.adjustCoins(amount)
                                    error
                                } else {
                                    null
                                }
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
                                    guestVehicleEmoji(),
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
                        RoomSheet.PUBLIC_SCREEN -> PublicScreenSheet(
                            viewModel = viewModel,
                            onClose = ::closeSheet,
                        )
                        RoomSheet.NONE -> Unit
                    }
                }
            }

            // ---- Gift effect overlay (full-screen, taps pass through) ----
            // Fire-and-forget: the overlay restarts per effect id and
            // clears itself; the id is passed so a stale overlay
            // finishing late can never wipe a newer fast-combo gift.
            GiftEffectOverlay(
                effect = giftEffect,
                combo = uiState.giftCombo,
                onClear = { viewModel.clearGiftEffect(giftEffect?.id) },
            )

            // ---- Lucky send strip (blue, mid-screen, video §2) ----
            // Shows on every Lucky gift send until its win is claimed
            // (or rolled into the next send's strip — an unclaimed win
            // is never lost). "receive" claims the win into the local
            // wallet, exactly once.
            val pendingWin = luckyWin
            if (pendingWin != null && !pendingWin.claimed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    LuckySendStrip(
                        win = pendingWin,
                        onReceive = {
                            if (viewModel.claimLuckyWin()) {
                                notice("You received ${pendingWin.winCoins} coins (Lucky win).")
                            }
                        },
                    )
                }
            }

            // ---- Combo button (big pink/red circle, bottom right, video §5) ----
            // Appears after the first gift is sent in this room; tap =
            // re-send that gift to the same recipients, fast path.
            if (lastSentGift != null) {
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

            // ---- Gold coin rain (big win only, video UPDATE §3) ----
            if (coinRain) {
                GoldCoinRain(onDone = { viewModel.dismissCoinRain() })
            }

            // ---- Win orb popup (every win, video UPDATE §4) ----
            // Separate from the blue send strip: the orb shows this
            // send's own win ("Win 90000, 30 Times") and dismisses
            // itself after ~3s.
            val orbWin = winOrb
            if (orbWin != null) {
                WinOrbPopup(
                    win = orbWin,
                    onDismiss = { viewModel.dismissWinOrb() },
                )
            }

            // ---- Vehicle entry overlay (native animation, taps pass through) ----
            EntryEffectOverlay(
                effect = entryEffect,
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
@Composable
private fun SeatGrid(
    seatCount: Int,
    seatedList: List<String>,
    mySeatIndex: Int,
    muted: Boolean,
    mutedUserIds: Set<String>,
    lockedSeats: Set<Int>,
    seatName: (String) -> String,
    onSeatTap: (Int) -> Unit,
) {
    val seatSize = seatSizeDp(seatCount)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = seatSize + 28.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
    ) {
        items((0 until seatCount).toList(), key = { it }) { index ->
            val occupantId = seatedList.getOrNull(index)
            SeatTile(
                size = seatSize,
                occupantName = occupantId?.let { seatName(it) },
                isMine = index == mySeatIndex,
                isMuted = index == mySeatIndex && muted ||
                    (occupantId != null && occupantId in mutedUserIds),
                isLocked = index !in seatedList.indices && index in lockedSeats,
                onTap = { onSeatTap(index) },
            )
        }
    }
}

/**
 * Room chat list, extracted from [RoomScreen] for the same reason as
 * [SeatGrid]. Items are keyed by [LocalChatMessage.id] (stable, never
 * an index): appending a line does not re-lay out the old lines, and
 * clearing the chat cannot show the old sender/text in a reused slot.
 */
@Composable
private fun RoomChatList(
    messages: List<LocalChatMessage>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(messages, key = { it.id }) { message ->
            if (message.isSystem) {
                Text(
                    text = message.text,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                ChatBubble(
                    isMine = message.isMine,
                    senderName = message.senderName,
                    text = message.text,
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
 */
@Composable
private fun ChatBubble(isMine: Boolean, senderName: String, text: String) {
    val bubbleColor = if (isMine) {
        VybeDColors.Gold.copy(alpha = 0.22f)
    } else {
        VybeDColors.PurpleCard
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
    ) {
        Text(
            text = senderName,
            color = if (isMine) {
                VybeDColors.Gold
            } else {
                VybeDColors.MutedDark
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 2.dp),
        )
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
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
            )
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
 */
@Composable
private fun SeatTile(
    size: Dp,
    occupantName: String?,
    isMine: Boolean,
    isMuted: Boolean,
    isLocked: Boolean,
    onTap: () -> Unit,
) {
    Column(
        modifier = Modifier
            .padding(vertical = 6.dp)
            .clickable(onClick = onTap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (occupantName != null) {
                        VybeDColors.PurpleFallback
                    } else {
                        VybeDColors.PurpleCard
                    },
                )
                .border(
                    width = if (isMine) 2.dp else 1.dp,
                    color = if (isMine) {
                        VybeDColors.Gold
                    } else if (occupantName != null) {
                        VybeDColors.Gold.copy(alpha = 0.35f)
                    } else {
                        VybeDColors.Gold.copy(alpha = 0.25f)
                    },
                    shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (occupantName != null) {
                // GIF DP: seat avatar image (animated .gif) when the
                // backend delivers one; initial tile until then. The seat
                // circle (background + ring) stays on the outer Box, so
                // this one is transparent with no border of its own.
                UserAvatar(
                    imageUrl = null,
                    displayName = occupantName,
                    modifier = Modifier.size(size),
                    background = Color.Transparent,
                    textColor = Color(0xFFB1A6FF),
                    fontSize = if (size < 48.dp) 18.sp else 22.sp,
                )
                // Mic badge, bottom-right (local state: only my mic flips).
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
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
            } else if (isLocked) {
                Text(
                    text = "\uD83D\uDD12",
                    fontSize = 18.sp,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Empty seat — tap to sit",
                    tint = VybeDColors.Gold,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = occupantName ?: if (isLocked) "Locked" else "Empty",
            color = if (isMine) VybeDColors.Gold else VybeDColors.Muted,
            fontSize = 10.sp,
            fontWeight = if (isMine) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(size + 16.dp),
        )
    }
}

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
