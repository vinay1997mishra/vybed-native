package com.vybed.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.discover.DiscoverScreen
import com.vybed.app.ui.family.FamilyScreen
import com.vybed.app.ui.me.MeScreen
import com.vybed.app.ui.message.MessageScreen
import com.vybed.app.ui.navigation.rememberNavGuard
import com.vybed.app.ui.party.PartyScreen
import com.vybed.app.ui.party.PartyViewModel
import com.vybed.app.ui.party.RoomItem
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
 * - The Party tab's [PartyViewModel] is created here once and shared with
 *   Discover (room list variant), like the Dart shell sharing one AppState.
 * - Wallet refreshes once in the background after login (Dart
 *   `_loadRemoteData`); `AppState.refreshWallet()` is in the contract.
 *
 * NOT reproduced in Phase 1 (noted, not hidden): the Dart Party tab has
 * inner top-tabs Mine / Party / Events — only the Party sub-tab is built
 * here. Mine (owned rooms + recents) and Events ride room ownership in
 * Phase 3. The Dart PageView left-right swipe between tabs is also not
 * reproduced — tabs switch by tap (swipe comes with the room work).
 */
@Composable
fun HomeShell(appState: AppState) {
    val navGuard = rememberNavGuard()
    var selectedTab by remember { mutableStateOf(0) }
    // Phase 2 part A: the open room, if any. While a room is open the room
    // screen replaces the tab content AND the bottom bar; closing returns
    // to the shell. LOCAL ONLY — no backend, room state is in-memory.
    var openRoom by remember { mutableStateOf<RoomItem?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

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
                                navGuard.tryNavigate { selectedTab = index }
                            },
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
            val room = openRoom
            if (room != null) {
                RoomScreen(
                    room = room,
                    appState = appState,
                    onClose = { navGuard.tryNavigate { openRoom = null } },
                )
            } else when (selectedTab) {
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
                )
                2 -> FamilyScreen(navGuard = navGuard)
                3 -> MessageScreen(navGuard = navGuard)
                4 -> MeScreen(appState = appState, navGuard = navGuard)
            }

            // Minimized-room bubble placeholder (Dart: MinimizedRoomBubble,
            // shown when a room is minimized). Room is not built until
            // Phase 3, so there is never a minimized room in Phase 1 —
            // the stub is wired here and stays hidden behind this flag.
            // TODO Phase 3: drive visibility from the room state and wire
            // onResume (re-open room) / onClose (leave room).
            if (MINIMIZED_ROOM_PLACEHOLDER_VISIBLE) {
                MinimizedRoomBubblePlaceholder(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp),
                )
            }
        }
    }
}

/** TODO Phase 3 — see the comment at the use site in [HomeShell]. */
private const val MINIMIZED_ROOM_PLACEHOLDER_VISIBLE: Boolean = false

/**
 * Minimized-room bubble stub (Phase 3). Renders the bubble shape — a
 * round room tile with a close button — but both taps intentionally do
 * nothing yet: there is no room to resume or close in Phase 1.
 */
@Composable
private fun MinimizedRoomBubblePlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(VybeDColors.PurpleMid)
            .border(2.dp, VybeDColors.Gold, CircleShape)
            .clickable {
                // TODO Phase 3: resume the minimized room.
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = "Minimized room (TODO Phase 3)",
            tint = VybeDColors.Gold,
            modifier = Modifier.size(28.dp),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(20.dp)
                .clip(CircleShape)
                .background(VybeDColors.Danger)
                .clickable {
                    // TODO Phase 3: close (leave) the minimized room.
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close room (TODO Phase 3)",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
            )
        }
    }
}
