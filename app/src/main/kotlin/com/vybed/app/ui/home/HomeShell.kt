package com.vybed.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.discover.DiscoverScreen
import com.vybed.app.ui.family.FamilyScreen
import com.vybed.app.ui.family.FamilyStore
import com.vybed.app.ui.family.WeeklyRewardsPopup
import com.vybed.app.ui.family.shouldShowWeeklyOnLaunch
import com.vybed.app.ui.me.MeLocalStore
import com.vybed.app.ui.me.MeScreen
import com.vybed.app.ui.me.WeeklySignInScreen
import com.vybed.app.ui.me.WelcomePackScreen
import com.vybed.app.ui.me.isValidInviteCode
import com.vybed.app.ui.me.weeklyClaimedToday
import com.vybed.app.ui.me.weeklyEpochDay
import com.vybed.app.data.voice.VoiceController
import com.vybed.app.ui.message.MessageScreen
import com.vybed.app.ui.navigation.rememberNavGuard
import com.vybed.app.ui.party.PartyScreen
import com.vybed.app.ui.party.PartyViewModel
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.withOwnerId
import com.vybed.app.ui.room.RoomScreen
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Home shell — mirrors the Dart `HomeShell` (`home_shell.dart`):
 *
 * - 5 bottom tabs in order: Party -> Discover -> Family -> Message -> Me.
 *   (Correction 2026-12-07: the bottom nav has 5 tabs, not 4 — Family sits
 *   between Discover and Message, and Me is the 5th tab. This "Me" bottom
 *   tab is NOT the Party page's top "Mine" tab — the two are different.)
 * - Bottom bar: small, dark purple, semi-transparent — the Dart bar is a
 *   50%-transparent gradient (0x8015152F / 0x800A0D24 / 0x80030518) with a
 *   gold top border, so the purple-gold background shows through.
 * - Every tab tap goes through [NavGuard] (single-tap rule: one tap = one
 *   page, even 10 rapid taps).
 * - Notification panel (Part A): a slim top bar above the tab content
 *   carries the gold bell (Flutter `_topTabs` parity — the Dart Party
 *   page top row carries leaderboard / bell / search icons; only the
 *   bell is in scope, so the bar is just the wordmark + bell, kept
 *   small). The bell opens the notifications sheet through
 *   [NavGuard.tryOpenOverlay]; the sheet's dismiss path always releases
 *   the overlay lock. Tapping a row marks it read and opens the
 *   Message tab (index 3 in the native 5-tab order).
 * - The Party tab's [PartyViewModel] is created here once and shared with
 *   Discover (room list variant), like the Dart shell sharing one AppState.
 * - Wallet refreshes once in the background after login (Dart
 *   `_loadRemoteData`); `AppState.refreshWallet()` is in the contract.
 *
 * NOT reproduced in Phase 1 (noted, not hidden): the Dart PageView
 * left-right swipe between tabs is not reproduced — tabs switch by tap
 * (swipe comes with the room work). The Party tab's inner top-tabs
 * Mine / Party / Events were built in Phase 1; the minimized-room
 * bubble was built in Phase 3 (see below).
 */
@Composable
fun HomeShell(appState: AppState, voiceController: VoiceController) {
    val navGuard = rememberNavGuard()
    var selectedTab by remember { mutableStateOf(0) }
    // Phase 2 part A: the open room, if any. While a room is open the room
    // screen replaces the tab content AND the bottom bar; closing returns
    // to the shell. LOCAL ONLY — no backend, room state is in-memory.
    var openRoom by remember { mutableStateOf<RoomItem?>(null) }
    // Phase 3: the minimized room, if any. Minimizing (RoomScreen header
    // "—") hides the full room and shows the floating bubble instead;
    // the room's local state stays alive behind it. Tapping the bubble
    // resumes the room; the bubble's X leaves it for good.
    var minimizedRoom by remember { mutableStateOf<RoomItem?>(null) }
    // Entry gate (Mr. Wrong, 2026-12-21): dusre room me entry SAFAL
    // hone par hi pehla room pura exit (seat/presence/voice/circle).
    // Sirf minimize/background par ID room me rehti hai. Galat
    // password / block / kick par pehla room bilkul safe.
    // confirmedRoomId = jis room ki entry confirm hai (open ya
    // minimized, ek hi). returnRoom = banner se dusra room khula
    // hai, entry fail/cancel par wapas isi room me jana hai.
    var confirmedRoomId by remember { mutableStateOf<String?>(null) }
    var returnRoom by remember { mutableStateOf<RoomItem?>(null) }
    var entryToken by remember { mutableIntStateOf(0) }
    var resumeEntry by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Notification panel (Part A, LOCAL ONLY — see NotificationStore):
    // the store seeds system + DM rows on first run and persists them.
    val context = LocalContext.current
    val notificationStore = remember { NotificationStore(context) }
    val notifications by notificationStore.notifications.collectAsState()
    val unreadTotal = unreadNotificationCount(notifications)
    var showNotifications by remember { mutableStateOf(false) }

    // Weekly Rewards launch popup (Mr. Wrong, 2026-12-08 —
    // "App khule hi aaye lekin isme kuch dikhe to"): the app opens
    // on Weekly Rewards with full content, dismissible; after
    // dismiss it opens only on tap (Family -> Weekly). Flags are
    // remember{} state, so they reset on the next app launch.
    var weeklyPopupShown by remember { mutableStateOf(false) }
    var weeklyPopupDismissed by remember { mutableStateOf(false) }
    // HomeShell has no family variable — FamilyScreen builds its own
    // store, so the popup reads the same store here.
    val weeklyFamilyStore = remember { FamilyStore(context) }
    val weeklyFamily by weeklyFamilyStore.family.collectAsState()

    /** Single dismiss path for the sheet — back, scrim, swipe and row
     * tap all come here, so the NavGuard overlay lock is always released. */
    fun dismissNotifications() {
        showNotifications = false
        navGuard.closeOverlay()
    }

    val partyViewModel: PartyViewModel = viewModel(
        factory = PartyViewModel.factory(appState, appState.backendApi()),
    )
    val partyState by partyViewModel.uiState.collectAsState()
    val vipLevel by appState.vipLevel.collectAsState()
    // Local user id for the Discover game lobbies (GCloud, 2026-12-11).
    val userId by appState.userId.collectAsState()
    val scope = rememberCoroutineScope()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    /** Backend par seat + presence exit — pehle seat, fir room leave. */
    fun exitRoomBackend(room: RoomItem) {
        val api = appState.backendApi() ?: return
        val userId = appState.userId.value ?: return
        scope.launch {
            runCatching { api.setSeat(room.id, userId, null, true) }
            runCatching { api.leaveRoom(room.id, userId) }
        }
    }

    /**
     * Common entry — Party/Discover/Family/banner sab yahi se.
     * Wahi minimized room dobara tap ho to resume (dusri copy nahi).
     * Naya room pending khulta hai; minimized pehla room tab tak
     * safe rehta hai jab tak entry confirm na ho.
     */
    fun enterRoom(target: RoomItem) {
        val minimized = minimizedRoom
        if (minimized != null && minimized.id == target.id) {
            minimizedRoom = null
            returnRoom = null
            resumeEntry = true
            entryToken++
            openRoom = minimized
            return
        }
        if (openRoom?.id == target.id) return
        returnRoom = null
        resumeEntry = false
        entryToken++
        openRoom = target
    }

    /** Entry safal: minimized pehla room pura exit, circle band. */
    fun onEntryConfirmed(roomId: String) {
        if (openRoom?.id != roomId) return
        if (confirmedRoomId == roomId) return
        val previous = minimizedRoom?.takeIf { it.id != roomId }
        confirmedRoomId = roomId
        returnRoom = null
        if (previous != null) {
            minimizedRoom = null
            exitRoomBackend(previous)
        }
    }

    /**
     * Pending entry band (cancel/back/denied): pehla room bilkul
     * safe — banner se aaye the to wapas usi room me (voice wahi
     * chal rahi hai), list se aaye the to shell par, circle wapas.
     */
    fun cancelPendingEntry() {
        // Pending room ki presence bhi saaf (join beech me gaya ho
        // to bhi) — confirm wala pehla room isse alag hai, safe hai.
        openRoom?.takeIf { it.id != confirmedRoomId }
            ?.let { exitRoomBackend(it) }
        val back = returnRoom
        returnRoom = null
        if (back != null) {
            minimizedRoom = null
            resumeEntry = true
            entryToken++
            openRoom = back
        } else {
            openRoom = null
        }
    }

    /** Entry mana (block/kick/fail): notice + pehle room par wapas. */
    fun onEntryDenied(roomId: String) {
        if (openRoom?.id != roomId) return
        if (confirmedRoomId == roomId) return
        notice("You cannot enter this room.")
        cancelPendingEntry()
    }

    /**
     * Open room band karo. Confirm entry wala room: voice + seat +
     * presence exit. Pending entry: sirf cancel — pehle room ki
     * voice/seat/circle ko haath bhi nahi.
     */
    fun closeOpenRoom() {
        val room = openRoom ?: return
        if (confirmedRoomId == room.id) {
            voiceController.leave()
            exitRoomBackend(room)
            confirmedRoomId = null
            returnRoom = null
            openRoom = null
        } else {
            cancelPendingEntry()
        }
    }

    // Background wallet refresh after login (Dart parity).
    LaunchedEffect(Unit) {
        runCatching { appState.refreshWallet() }
    }

    // ---- Batch 2 part 4: HomeShell launch behaviours (Flutter
    // `home_shell.dart` — weekly sign-in, VIP daily reward, welcome
    // pack, invite-code prompt, 30s CP poll) ----
    // One dialog at a time (Flutter `_anyDialogOpen`): the Family
    // weekly popup goes first; this sequence starts only once it is
    // gone, then runs weekly → VIP daily → welcome pack → invite
    // prompt, once per launch, each step dismissed before the next.
    // All local-only: the weekly screen, the daily claim, the
    // welcome-pack claim and the invite-code entry all run on the
    // local stores — no server calls.
    val meStore = remember { MeLocalStore(context) }
    val launchStore = remember { HomeLaunchStore(context) }
    var launchShown by remember { mutableStateOf(setOf<HomeLaunchStep>()) }
    var launchStep by remember { mutableStateOf<HomeLaunchStep?>(null) }
    var showCpInvite by remember { mutableStateOf(false) }
    var inviteCode by remember { mutableStateOf("") }

    fun launchState(shown: Set<HomeLaunchStep>): HomeLaunchState {
        val today = weeklyEpochDay(System.currentTimeMillis())
        return HomeLaunchState(
            weeklyReady = true,
            weeklyClaimedToday = weeklyClaimedToday(
                meStore.weeklyLastClaimEpochDay(), today,
            ),
            vipLevel = vipLevel,
            vipDailyClaimedToday = meStore.vipDailyClaimedToday(),
            welcomePackClaimed = meStore.welcomePackClaimed(),
            invitePromptShown = launchStore.invitePromptShown(),
            // Local-only: the 48h invite window comes from the server
            // invite summary (Flutter returns early when disconnected),
            // so the prompt stays dormant until the backend connects.
            inviteWindowOpen = false,
            inviteBound = false,
            shownSteps = shown,
        )
    }

    /** Dismisses [step] and advances to the next launch dialog (or none). */
    fun dismissLaunchStep(step: HomeLaunchStep) {
        val shown = launchShown + step
        launchShown = shown
        val next = nextHomeLaunchStep(launchState(shown))
        launchStep = if (next == HomeLaunchStep.DONE) null else next
    }

    // The sequence starts once the Family weekly popup is gone (and
    // no room is open). `launchStep == null` means "not started yet".
    val launchReady = openRoom == null &&
        !shouldShowWeeklyOnLaunch(weeklyPopupShown, weeklyPopupDismissed)
    LaunchedEffect(launchReady) {
        if (launchReady && launchStep == null && launchShown.isEmpty()) {
            val next = nextHomeLaunchStep(launchState(emptySet()))
            launchStep = if (next == HomeLaunchStep.DONE) null else next
        }
    }

    // CP invite poll (Flutter `Timer.periodic(30s, _checkCpInvite)`):
    // every 30s the local pending flag is checked. The flag is only
    // ever set by a live connection, so locally this stays dormant.
    LaunchedEffect(Unit) {
        while (true) {
            delay(CP_INVITE_POLL_SECONDS * 1_000L)
            if (launchStore.pendingCpInvite()) {
                showCpInvite = true
            }
        }
    }

    // ---- F6 (2026-12-09): system Back — the app has no NavController,
    // so with no BackHandler here the Activity default finishes the app
    // (room / Family page se Back dabane par app exit ho jata tha).
    // Priority, topmost first: launch overlay -> notification sheet ->
    // weekly popup -> open room (close + Party tab) -> any non-Party
    // tab (Party tab). Inner screens register their own BackHandlers
    // later (RoomScreen ranking/games, FamilyScreen sub-routes, Me
    // sub-screens, Message chats), so those win while they are open.
    // Direct state writes, NOT navGuard.tryNavigate: Back is not a tap,
    // and the guard's 700ms debounce could swallow a legit Back press.
    // AlertDialog steps (VIP daily, invite code, CP invite) handle Back
    // themselves via onDismissRequest, so they are not listed here.
    // On the Party tab with nothing open the handler stays disabled and
    // Back exits the app, as normal.
    val weeklyPopupVisible = openRoom == null &&
        shouldShowWeeklyOnLaunch(weeklyPopupShown, weeklyPopupDismissed)
    val backIntercept = launchStep == HomeLaunchStep.WEEKLY_SIGN_IN ||
        launchStep == HomeLaunchStep.WELCOME_PACK ||
        showNotifications ||
        weeklyPopupVisible ||
        openRoom != null ||
        selectedTab != 0
    BackHandler(enabled = backIntercept) {
        when {
            launchStep == HomeLaunchStep.WEEKLY_SIGN_IN ->
                dismissLaunchStep(HomeLaunchStep.WEEKLY_SIGN_IN)
            launchStep == HomeLaunchStep.WELCOME_PACK ->
                dismissLaunchStep(HomeLaunchStep.WELCOME_PACK)
            showNotifications -> dismissNotifications()
            weeklyPopupVisible -> {
                weeklyPopupShown = true
                weeklyPopupDismissed = true
            }
            openRoom != null -> {
                closeOpenRoom()
                if (openRoom == null) selectedTab = 0
            }
            selectedTab != 0 -> selectedTab = 0
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            // No bottom bar while a room is open (Dart: the room is a full
            // page pushed on top of the shell).
            if (openRoom == null) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0x8015152F),
                                Color(0x800A0D24),
                                Color(0x80030518),
                            ),
                        ),
                    ),
            ) {
                // Gold top border only (Dart parity).
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.8.dp)
                        .background(VybeDColors.Gold.copy(alpha = 0.42f)),
                )
                NavigationBar(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                ) {
                    val tabs = listOf(
                        Triple("Party", Icons.Default.Groups, Color(0xFF70E8FF)),
                        Triple("Discover", Icons.Default.Explore, Color(0xFF8B5CF6)),
                        Triple("Family", Icons.Default.People, Color(0xFFFFD54A)),
                        Triple("Message", Icons.Default.Mail, Color(0xFF73CFFF)),
                        Triple("Me", Icons.Default.Person, Color(0xFFFF7AB8)),
                    )
                    tabs.forEachIndexed { index, (label, icon, tint) ->
                        NavigationBarItem(
                            selected = selectedTab == index,
                            onClick = {
                                navGuard.tryNavigate {
                                    // Dart _refreshMainTab: switching to
                                    // Party / Discover reloads the rooms.
                                    // Re-tapping the current tab does not.
                                    val changed = selectedTab != index
                                    selectedTab = index
                                    if (changed && (index == 0 || index == 1)) {
                                        partyViewModel.refresh()
                                    }
                                }
                            },
                            // Test tag for the Compose UI tests (VybeDAppTest):
                            // the tab label text also appears as a screen
                            // title, so the tests select the tab by tag.
                            modifier = Modifier.testTag("tab_$label"),
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (selectedTab == index) {
                                        VybeDColors.Gold
                                    } else {
                                        tint
                                    },
                                )
                            },
                            label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = VybeDColors.Gold,
                                selectedTextColor = VybeDColors.Gold,
                                unselectedIconColor = Color.White,
                                unselectedTextColor = Color.White,
                                indicatorColor = VybeDColors.Gold.copy(alpha = 0.12f),
                            ),
                        )
                    }
                }
            }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding),
        ) {
            // Phase 2 part A: an open room replaces the tab content.
            // Phase 3: minimizing hides the room and shows the bubble.
            val room = openRoom
            if (room != null) {
                RoomScreen(
                    room = room,
                    appState = appState,
                    voiceController = voiceController,
                    // Room band: confirm entry par voice+seat+presence
                    // exit; pending entry par sirf cancel, pehla room
                    // safe. Minimize par NAHI — minimized room ki
                    // voice/seat chalti rehti hai, sirf circle dikhta hai.
                    onClose = {
                        navGuard.tryNavigate { closeOpenRoom() }
                    },
                    onMinimize = {
                        navGuard.tryNavigate {
                            if (confirmedRoomId == room.id) {
                                minimizedRoom = room
                                openRoom = null
                            } else {
                                // Entry abhi confirm nahi — minimize
                                // nahi hoga, pending entry cancel.
                                cancelPendingEntry()
                            }
                        }
                    },
                    entryToken = entryToken,
                    resumeEntry = resumeEntry,
                    onEntryConfirmed = { onEntryConfirmed(it) },
                    onEntryDenied = { roomId, _ -> onEntryDenied(roomId) },
                    onOwnerIdChanged = { oldId, newId ->
                        partyViewModel.syncOwnerId(oldId, newId)
                        openRoom = openRoom?.let {
                            if (it.ownerUserId == oldId || it.id == oldId) it.withOwnerId(newId) else it
                        }
                    },
                    onRoomDeleted = { partyViewModel.removeRoom(it) },
                    // Cross-room top banner (Flutter `_onTopBannerTap`):
                    // leave this room and open the target room.
                    onOpenRoom = { targetId ->
                        navGuard.tryNavigate {
                            val target = partyState.rooms.firstOrNull {
                                it.id == targetId || it.roomNumber == targetId
                            }
                            if (target != null && target.id != room.id) {
                                partyViewModel.recordRecent(target.id)
                                // Banner entry bhi pending: ye room
                                // minimized/return ban kar safe rahega,
                                // target entry confirm par hi exit hoga;
                                // fail/cancel par wapas isi room me.
                                minimizedRoom = room
                                returnRoom = room
                                resumeEntry = false
                                entryToken++
                                openRoom = target
                            } else if (target == null) {
                                notice("That room is not in the list right now.")
                            }
                        }
                    },
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Slim top bar — wordmark + gold bell at the right
                    // end (Flutter `_topTabs` parity, bell only; kept
                    // small per Mr. Wrong's rule, 2026-12-06). Hidden
                    // while a room is open, like the bottom bar.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "VybeD",
                            color = VybeDColors.Gold,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Box {
                            IconButton(
                                onClick = {
                                    navGuard.tryOpenOverlay { showNotifications = true }
                                },
                                modifier = Modifier.testTag("bell_notifications"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = VybeDColors.Gold,
                                )
                            }
                            if (unreadTotal > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(VybeDColors.Gold)
                                        .testTag("bell_unread_badge"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (unreadTotal > 9) "9+" else unreadTotal.toString(),
                                        color = VybeDColors.DarkText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.testTag("bell_unread_count"),
                                    )
                                }
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                0 -> PartyScreen(
                    viewModel = partyViewModel,
                    navGuard = navGuard,
                    vipLevel = vipLevel,
                    onSelectTab = { tab -> navGuard.tryNavigate { selectedTab = tab } },
                    onOpenRoom = { navGuard.tryNavigate { partyViewModel.recordRecent(it.id); enterRoom(it) } },
                )
                1 -> DiscoverScreen(
                    rooms = partyState.rooms,
                    isLoading = partyState.isLoading,
                    isRefreshing = partyState.isRefreshing,
                    onRefresh = { partyViewModel.refresh() },
                    navGuard = navGuard,
                    onOpenRoom = { navGuard.tryNavigate { partyViewModel.recordRecent(it.id); enterRoom(it) } },
                    searchResults = partyState.searchResults,
                    onSearch = { partyViewModel.search(it) },
                    globalRooms = partyState.globalSearchRooms,
                    globalUsers = partyState.globalSearchUsers,
                    globalSearching = partyState.globalSearching,
                    globalSearched = partyState.globalSearched,
                    onGlobalSearch = { partyViewModel.searchGlobal(it) },
                    userId = userId,
                )
                2 -> FamilyScreen(
                    appState = appState,
                    navGuard = navGuard,
                    onOpenRoom = { navGuard.tryNavigate { partyViewModel.recordRecent(it.id); enterRoom(it) } },
                )
                3 -> MessageScreen(navGuard = navGuard, voiceController = voiceController)
                4 -> MeScreen(
                    appState = appState,
                    navGuard = navGuard,
                    onSelectTab = { tab -> navGuard.tryNavigate { selectedTab = tab } },
                )
                        }
                    }
                }
            }

            // Notification sheet (Part A) — opened by the bell through
            // NavGuard; row tap marks the row read, closes the sheet
            // and opens the Message tab (index 3 in the native 5-tab
            // order: Party 0, Discover 1, Family 2, Message 3, Me 4 —
            // Flutter's onSelect(2) is its 4-tab index). The tab switch
            // is a direct assignment, not tryNavigate: the bell's
            // tryOpenOverlay stamped the guard's debounce window, so a
            // tryNavigate here would be swallowed; the switch is the
            // sheet's own dismiss action, already guard-gated by
            // tryOpenOverlay + closeOverlay above.
            if (showNotifications) {
                NotificationSheet(
                    notifications = notifications,
                    onDismiss = { dismissNotifications() },
                    onRowTap = { item ->
                        notificationStore.markRead(item.id)
                        dismissNotifications()
                        selectedTab = 3
                    },
                )
            }

            // Minimized-room bubble (Phase 3, Dart: MinimizedRoomBubble).
            // Shown while a room is minimized and no room is open; tap
            // resumes the room, X leaves it for good.
            val minimized = minimizedRoom
            if (minimized != null && openRoom == null) {
                MinimizedRoomBubble(
                    room = minimized,
                    onResume = {
                        navGuard.tryNavigate { enterRoom(minimized) }
                    },
                    // Bubble ka X — room hamesha ke liye chhoda:
                    // voice + seat + presence, sab exit.
                    onLeave = {
                        voiceController.leave()
                        exitRoomBackend(minimized)
                        if (confirmedRoomId == minimized.id) {
                            confirmedRoomId = null
                        }
                        minimizedRoom = null
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 96.dp),
                )
            }

            // Weekly Rewards launch popup — full content (tiers +
            // progress + top-15 + Claim), never an empty page or raw
            // JSON. Only when no room is open; dismissing hides it
            // for this launch, tapping Family -> Weekly reopens it.
            if (openRoom == null &&
                shouldShowWeeklyOnLaunch(weeklyPopupShown, weeklyPopupDismissed)
            ) {
                WeeklyRewardsPopup(
                    family = weeklyFamily,
                    appState = appState,
                    navGuard = navGuard,
                    onDismiss = {
                        weeklyPopupShown = true
                        weeklyPopupDismissed = true
                    },
                )
            }

            // ---- Batch 2 part 4: launch sequence dialogs ----
            // One at a time, after the Family weekly popup is gone.
            // Weekly sign-in opens its screen; VIP daily reward is a
            // claim dialog (VIP5+, once a day, local); the welcome
            // pack opens its screen (once ever); the invite-code
            // prompt is a 7-digit entry dialog (dormant locally —
            // the 48h window needs the server summary).
            when (launchStep) {
                HomeLaunchStep.WEEKLY_SIGN_IN -> {
                    // Opaque + touch-blocking: the sheet must not let
                    // the home screen show/take taps through it.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VybeDColors.PurpleDeep)
                            .clickable(enabled = true, onClick = {}),
                    ) {
                        WeeklySignInScreen(
                            appState = appState,
                            navGuard = navGuard,
                            onBack = { dismissLaunchStep(HomeLaunchStep.WEEKLY_SIGN_IN) },
                        )
                    }
                }
                HomeLaunchStep.VIP_DAILY_REWARD -> {
                    val rewardCoins = MeLocalStore.vipDailyCoins(vipLevel)
                    AlertDialog(
                        onDismissRequest = {
                            dismissLaunchStep(HomeLaunchStep.VIP_DAILY_REWARD)
                        },
                        title = { Text("Daily reward", color = Color.White) },
                        text = {
                            Text(
                                "Your VIP$vipLevel daily reward: %,d coins. Claim once a day.".format(
                                    rewardCoins,
                                ),
                                color = VybeDColors.Muted,
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (meStore.claimVipDaily()) {
                                        meStore.addRewardRecord(
                                            "VIP daily reward",
                                            "+%,d coins".format(rewardCoins),
                                        )
                                        notice("Daily reward claimed.")
                                    } else {
                                        notice("Already claimed today.")
                                    }
                                    dismissLaunchStep(HomeLaunchStep.VIP_DAILY_REWARD)
                                },
                            ) { Text("Claim", color = VybeDColors.Gold) }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    dismissLaunchStep(HomeLaunchStep.VIP_DAILY_REWARD)
                                },
                            ) { Text("Later", color = Color.White) }
                        },
                        containerColor = VybeDColors.PurpleMid,
                    )
                }
                HomeLaunchStep.WELCOME_PACK -> {
                    // Opaque + touch-blocking (same as Weekly above).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VybeDColors.PurpleDeep)
                            .clickable(enabled = true, onClick = {}),
                    ) {
                        WelcomePackScreen(
                            appState = appState,
                            navGuard = navGuard,
                            onBack = { dismissLaunchStep(HomeLaunchStep.WELCOME_PACK) },
                        )
                    }
                }
                HomeLaunchStep.INVITE_CODE_PROMPT -> {
                    AlertDialog(
                        onDismissRequest = {
                            launchStore.markInvitePromptShown()
                            dismissLaunchStep(HomeLaunchStep.INVITE_CODE_PROMPT)
                        },
                        title = { Text("Got an invitation code?", color = Color.White) },
                        text = {
                            Column {
                                Text(
                                    "If a friend invited you to VybeD, enter their 7-digit invitation code. They earn 800,000 coins when you join.",
                                    color = VybeDColors.Muted,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = inviteCode,
                                    onValueChange = { inviteCode = it.filter { ch -> ch.isDigit() }.take(7) },
                                    label = { Text("Invitation code", color = VybeDColors.Muted) },
                                    placeholder = { Text("7-digit user ID", color = VybeDColors.Muted) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    if (isValidInviteCode(inviteCode)) {
                                        launchStore.markInvitePromptShown()
                                        notice("Invite code saved locally — it will bind when the server connects.")
                                        dismissLaunchStep(HomeLaunchStep.INVITE_CODE_PROMPT)
                                    } else {
                                        notice("Enter a valid 7-digit code.")
                                    }
                                },
                            ) { Text("Bind", color = VybeDColors.Gold) }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    launchStore.markInvitePromptShown()
                                    dismissLaunchStep(HomeLaunchStep.INVITE_CODE_PROMPT)
                                },
                            ) { Text("Skip", color = Color.White) }
                        },
                        containerColor = VybeDColors.PurpleMid,
                    )
                }
                HomeLaunchStep.DONE, null -> Unit
            }

            // ---- CP invite (30s poll) ----
            // Only ever set by a live connection; locally dormant.
            if (showCpInvite) {
                AlertDialog(
                    onDismissRequest = {
                        launchStore.setPendingCpInvite(false)
                        showCpInvite = false
                    },
                    title = { Text("CP invite", color = Color.White) },
                    text = {
                        Text(
                            "Someone sent you a CP invite. Open Me → CP to respond.",
                            color = VybeDColors.Muted,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                launchStore.setPendingCpInvite(false)
                                showCpInvite = false
                            },
                        ) { Text("Got it", color = VybeDColors.Gold) }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }
        }
    }
}
