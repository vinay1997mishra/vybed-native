package com.vybed.app.ui.home

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.vybed.app.ui.me.MeScreen
import com.vybed.app.ui.message.MessageScreen
import com.vybed.app.ui.navigation.rememberNavGuard
import com.vybed.app.ui.party.PartyScreen
import com.vybed.app.ui.party.PartyViewModel
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.withOwnerId
import com.vybed.app.ui.room.RoomScreen
import com.vybed.app.ui.theme.VybeDColors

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
fun HomeShell(appState: AppState) {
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
        factory = PartyViewModel.factory(appState),
    )
    val partyState by partyViewModel.uiState.collectAsState()
    val vipLevel by appState.vipLevel.collectAsState()

    // Background wallet refresh after login (Dart parity).
    LaunchedEffect(Unit) {
        runCatching { appState.refreshWallet() }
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
                    onClose = { navGuard.tryNavigate { openRoom = null } },
                    onMinimize = {
                        navGuard.tryNavigate {
                            minimizedRoom = room
                            openRoom = null
                        }
                    },
                    onOwnerIdChanged = { oldId, newId ->
                        partyViewModel.syncOwnerId(oldId, newId)
                        openRoom = openRoom?.let {
                            if (it.ownerUserId == oldId || it.id == oldId) it.withOwnerId(newId) else it
                        }
                    },
                    onRoomDeleted = { partyViewModel.removeRoom(it) },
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
                    onOpenRoom = { navGuard.tryNavigate { openRoom = it } },
                )
                1 -> DiscoverScreen(
                    rooms = partyState.rooms,
                    isLoading = partyState.isLoading,
                    isRefreshing = partyState.isRefreshing,
                    onRefresh = { partyViewModel.refresh() },
                    navGuard = navGuard,
                    onOpenRoom = { navGuard.tryNavigate { openRoom = it } },
                    searchResults = partyState.searchResults,
                    onSearch = { partyViewModel.search(it) },
                )
                2 -> FamilyScreen(
                    appState = appState,
                    navGuard = navGuard,
                    onOpenRoom = { navGuard.tryNavigate { openRoom = it } },
                )
                3 -> MessageScreen(navGuard = navGuard)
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
                        navGuard.tryNavigate {
                            openRoom = minimized
                            minimizedRoom = null
                        }
                    },
                    onLeave = { minimizedRoom = null },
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
        }
    }
}
