package com.vybed.app.ui.party

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vybed.app.data.api.BannerRow
import com.vybed.app.data.api.RankingRow
import com.vybed.app.ui.h5.H5BannerCarousel
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.rankings.GlobalRankingsScreen
import com.vybed.app.ui.room.BannerRoute
import com.vybed.app.ui.room.OWNER_BANNER_AUTO_SLIDE_MS
import com.vybed.app.ui.room.resolveBannerRoute
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Party page — the FIRST and most complete page of Phase 1. Mirrors the
 * Dart Party tab (`home_shell.dart` `_RoomsHomeState._buildPartyPage`):
 *
 * - Banner carousel, 15% of screen height, min 160dp (Dart rule), with
 *   dots: WELCOME / OFFICIAL built-ins + ROYAL PARTY / WEEKLY STAR /
 *   THE GREAT NAVIGATOR promos.
 * - Top Rooms (gold) + Top Family (purple) pills.
 * - Popular / New chips + room count; 2-column room grid.
 * - Room cards: avatar image, name, online badge (green dot + count),
 *   VIP-only badge, owner name below.
 * - Pull-to-refresh + loading / empty / error states. A failed load keeps
 *   the last-known list (see PartyViewModel).
 * - "Create room" button opens the create-room sheet (fields per Dart
 *   `_CreateRoomSheet`); confirming creates the room via
 *   `PartyViewModel.createRoom` — on the server when connected
 *   (`createRoom` + avatar `uploadImage`/`setRoomAvatar`), locally
 *   when disconnected. The room appears at the top of the list.
 * - Opening a room records it in Recents (Dart `_openRoom`: cap 4,
 *   online-only) via `PartyViewModel.recordRecent`.
 * - Banner carousel: the 5 built-in pages, plus server banners
 *   (`activeBanners`) appended once connected; a `room:` banner link
 *   opens that room.
 *
 * Room tap opens the room screen (Phase 2 part A — local UI only, no
 * voice/gifts/BGM yet; those come in Phase 3/4).
 *
 * Inner top-tabs (Dart `_topTabs`, labels Mine | Party | Events, same
 * order) sit above the content; switching them is a plain state switch,
 * NOT NavGuard — they are inner tabs, not pages.
 * - Mine: "My room" (the local user's own room, or a "Create my room"
 *   card + button that opens the same create-room sheet — Mine is the
 *   real place where a room is created), Recents and My followings.
 *   Recents / My followings show the SAME Party rooms (placeholder
 *   data), never invented rooms; follow/unfollow is a local toggle.
 * - Party: the existing room list (banner, pills, grid) — unchanged.
 * - Events: local placeholder event cards (Weekly CP, VIP Celebration,
 *   Family Party, Royal Events); tap opens the H5 placeholder page
 *   (Phase 2 part D — local only, real pages come with the backend).
 *
 * TODOs in this file (visible, not hidden):
 * - Room avatar images: no avatar source in the local-only build — cards
 *   show an initial-letter tile for now; real images come with the
 *   backend (avatarKey -> file URL) when Mr. Wrong says so.
 * - Banner taps (Welcome / Official / rankings) and the Top Rooms /
 *   Top Family pills open their real pages since Phase 3 part A
 *   ([PartySubPage] — WelcomeScreen / OfficialInfoScreen /
 *   RankingsScreen / TopFamiliesScreen, all local placeholder data).
 */

/**
 * Party sub-pages (Phase 3 part A) — pages opened from the banner
 * carousel and the Top Rooms / Top Family pills. Sub-pages of Party,
 * not bottom tabs: opening one replaces the Party content, back clears
 * it (same pattern as the H5 sub-screen above).
 */
private enum class PartySubPage {
    WELCOME,
    OFFICIAL,
    RANKINGS,
    TOP_FAMILIES,
    /** Batch 2: global rankings (Room / Send / Charm / Game tabs). */
    GLOBAL_RANKINGS,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyScreen(
    viewModel: PartyViewModel,
    navGuard: NavGuard,
    vipLevel: Int,
    onSelectTab: (Int) -> Unit,
    onOpenRoom: (RoomItem) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Inner top-tab: 0 = Mine, 1 = Party (Dart default), 2 = Events.
    // Plain state switch — NOT NavGuard (inner tabs, not pages).
    var topTab by remember { mutableStateOf(1) }
    var showCreateRoom by remember { mutableStateOf(false) }
    // Phase 2 part D: open H5 page key (null = Party itself). Set via
    // the Events tab; H5Screen replaces the content, back clears it.
    var openH5Key by remember { mutableStateOf<String?>(null) }
    // Phase 3 part A: open Party sub-page (null = Party itself). Set
    // via the banner carousel / Top Rooms / Top Family pills; the
    // sub-screen replaces the content, back clears it (same pattern
    // as the H5 sub-screen above).
    var openPartyPage by remember { mutableStateOf<PartySubPage?>(null) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // H5 sub-screen open — Party content is replaced, back returns here.
    val h5Key = openH5Key
    if (h5Key != null) {
        H5Screen(
            title = H5Pages.titleFor(h5Key),
            url = H5Pages.urlFor(h5Key),
            navGuard = navGuard,
            onBack = { openH5Key = null },
        )
        return
    }

    // Party sub-page open — Party content is replaced, back returns here.
    val partyPage = openPartyPage
    if (partyPage != null) {
        when (partyPage) {
            PartySubPage.WELCOME -> WelcomeScreen(
                navGuard = navGuard,
                onBack = { openPartyPage = null },
                onEnterParty = { openPartyPage = null },
            )
            PartySubPage.OFFICIAL -> OfficialInfoScreen(
                navGuard = navGuard,
                onBack = { openPartyPage = null },
            )
            PartySubPage.RANKINGS -> RankingsScreen(
                rooms = uiState.rooms,
                navGuard = navGuard,
                onBack = { openPartyPage = null },
                // Clear the sub-page first so back from the room lands
                // on Party, not back on the ranking list.
                onOpenRoom = { room ->
                    openPartyPage = null
                    onOpenRoom(room)
                },
            )
            PartySubPage.TOP_FAMILIES -> TopFamiliesScreen(
                navGuard = navGuard,
                onBack = { openPartyPage = null },
            )
            PartySubPage.GLOBAL_RANKINGS -> GlobalRankingsScreen(
                rows = globalRankingRows(uiState.rooms),
                navGuard = navGuard,
                onBack = { openPartyPage = null },
                onOpenRoom = { roomId ->
                    openPartyPage = null
                    uiState.rooms.firstOrNull { it.id == roomId }?.let(onOpenRoom)
                        ?: notice("That room is not available right now.")
                },
            )
        }
        return
    }

    fun openCreateRoom() {
        navGuard.tryOpenOverlay { showCreateRoom = true }
    }

    // Opening a room records it in Recents (Dart _openRoom: cap 4,
    // online-only) — every Party entry point goes through here.
    val openRoom: (RoomItem) -> Unit = { room ->
        viewModel.recordRecent(room.id)
        onOpenRoom(room)
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // Header: title + visible create-room entry (all inner tabs).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Party",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = ::openCreateRoom) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Create room", color = VybeDColors.Gold)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            // Inner top-tabs, Dart order: Mine | Party | Events.
            PartyInnerTabs(
                selected = topTab,
                onSelect = { topTab = it },
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                when (topTab) {
                    0 -> MineTab(
                        uiState = uiState,
                        viewModel = viewModel,
                        navGuard = navGuard,
                        onOpenCreateRoom = ::openCreateRoom,
                        onOpenPartyTab = { topTab = 1 },
                        onNotice = ::notice,
                        onOpenRoom = openRoom,
                    )
                    2 -> EventsTab(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = { viewModel.refresh() },
                        navGuard = navGuard,
                        onNotice = ::notice,
                    )
                    else -> PartyTabContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        navGuard = navGuard,
                        onSelectTab = onSelectTab,
                        onOpenWelcome = { openPartyPage = PartySubPage.WELCOME },
                        onOpenOfficial = { openPartyPage = PartySubPage.OFFICIAL },
                        onOpenRankings = { openPartyPage = PartySubPage.RANKINGS },
                        onOpenTopFamilies = { openPartyPage = PartySubPage.TOP_FAMILIES },
                        onOpenGlobalRankings = { openPartyPage = PartySubPage.GLOBAL_RANKINGS },
                        onOpenRoom = openRoom,
                        onNotice = ::notice,
                    )
                }
            }
        }
    }

    if (showCreateRoom) {
        CreateRoomSheet(
            vipLevel = vipLevel,
            onDismiss = {
                showCreateRoom = false
                navGuard.closeOverlay()
            },
            onCreate = { name, seatCount, partyMode, roomMode, vipOnly, avatarBytes, avatarContentType ->
                scope.launch {
                    val created = viewModel.createRoom(
                        name, seatCount, partyMode, roomMode, vipOnly,
                        avatarBytes, avatarContentType,
                    )
                    if (created) {
                        showCreateRoom = false
                        navGuard.closeOverlay()
                        notice(
                            "Room \"$name\" created" +
                                if (viewModel.isConnected) "." else " (local only).",
                        )
                    } else {
                        notice("Could not create room. Please try again.")
                    }
                }
            },
            onNotice = ::notice,
        )
    }
}

// ----------------------------------------------------------------------
// Inner top-tabs (Dart `_topTabs`): Mine | Party | Events. Plain state
// switch — deliberately NOT NavGuard: these are inner tabs, not pages.
// ----------------------------------------------------------------------

@Composable
private fun PartyInnerTabs(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("Mine", "Party", "Events")
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
        labels.forEachIndexed { index, label ->
            Column(
                modifier = Modifier
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = label,
                    color = if (selected == index) Color.White else VybeDColors.Muted,
                    fontSize = 15.sp,
                    fontWeight = if (selected == index) {
                        FontWeight.Black
                    } else {
                        FontWeight.SemiBold
                    },
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(if (selected == index) 22.dp else 0.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (selected == index) VybeDColors.Gold else Color.Transparent,
                        ),
                )
            }
        }
    }
}

// ----------------------------------------------------------------------
// Party tab content — the pre-existing room list (banner, pills, grid),
// unchanged apart from moving out of PartyScreen: the header row now
// lives at the top level so all three inner tabs share it.
// ----------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PartyTabContent(
    uiState: PartyUiState,
    viewModel: PartyViewModel,
    navGuard: NavGuard,
    onSelectTab: (Int) -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenOfficial: () -> Unit,
    onOpenRankings: () -> Unit,
    onOpenTopFamilies: () -> Unit,
    /** Batch 2: global rankings entry (Room / Send / Charm / Game). */
    onOpenGlobalRankings: () -> Unit = {},
    onOpenRoom: (RoomItem) -> Unit,
    onNotice: (String) -> Unit,
) {
    var popular by remember { mutableStateOf(true) }

    // H5 banner carousel (2026-12-10): the Party banner area is the
    // shared H5 page; when its WebView fails to load, the native
    // carousel below is the fallback, so the Party page never loses
    // its banners.
    var bannerH5Failed by remember { mutableStateOf(false) }

    val rooms = remember(uiState.rooms, popular) {
        if (popular) {
            uiState.rooms.sortedByDescending { it.online }
        } else {
            uiState.rooms.sortedByDescending { it.id }
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = VybeDColors.Gold)
                }
            }
            uiState.rooms.isEmpty() && uiState.error != null -> {
                ErrorState(
                    message = uiState.error ?: "Could not load rooms.",
                    onRetry = { viewModel.refresh() },
                )
            }
            uiState.rooms.isEmpty() -> {
                EmptyState(onRetry = { viewModel.refresh() })
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        if (bannerH5Failed) {
                            // Fallback: the native carousel (same args
                            // as before the H5 switch).
                            BannerCarousel(
                                navGuard = navGuard,
                                serverBanners = uiState.serverBanners,
                                onOpenDiscover = { onSelectTab(1) },
                                onOpenWelcome = onOpenWelcome,
                                onOpenOfficial = onOpenOfficial,
                                onOpenRankings = onOpenRankings,
                                onOpenRoomById = { id ->
                                    uiState.rooms.firstOrNull { it.id == id }?.let(onOpenRoom)
                                        ?: onNotice("That room is not available right now.")
                                },
                                onNotice = onNotice,
                            )
                        } else {
                            // H5 banner carousel (shared H5 page) —
                            // banner add/remove/change needs no APK.
                            H5BannerCarousel(
                                navGuard = navGuard,
                                onOpenDiscover = { onSelectTab(1) },
                                onOpenWelcome = onOpenWelcome,
                                onOpenOfficial = onOpenOfficial,
                                onOpenRankings = onOpenRankings,
                                onOpenRoomById = { id ->
                                    uiState.rooms.firstOrNull { it.id == id }?.let(onOpenRoom)
                                        ?: onNotice("That room is not available right now.")
                                },
                                onNotice = onNotice,
                                onLoadError = { bannerH5Failed = true },
                            )
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        TopFrontPills(
                            navGuard = navGuard,
                            onOpenRankings = onOpenRankings,
                            onOpenTopFamilies = onOpenTopFamilies,
                        )
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        // Batch 2: global rankings entry (Room / Send /
                        // Charm / Game tabs; local room rows until the
                        // backend connects).
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = {
                                    navGuard.tryNavigate { onOpenGlobalRankings() }
                                },
                            ) {
                                Text(
                                    text = "Global rankings ›",
                                    color = VybeDColors.Gold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            FilterChip(
                                selected = popular,
                                onClick = { popular = true },
                                label = { Text("🔥 Popular") },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            FilterChip(
                                selected = !popular,
                                onClick = { popular = false },
                                label = { Text("✨ New") },
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "${rooms.size} rooms",
                                color = VybeDColors.DarkText,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    items(rooms, key = { it.id }) { room ->
                        RoomCard(
                            room = room,
                            // Opens the room screen (Phase 2 part A, local
                            // UI). NavGuard lives in HomeShell's onOpenRoom
                            // — no nested guard here.
                            onTap = { onOpenRoom(room) },
                        )
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------
// Mine tab (Dart `_buildHomeMinePage`): "My room", Recents,
// "My followings".
//
// - My room: the local user's own room(s) — created via createRoom.
//   None yet -> a "Create your room" card + a real "Create my room"
//   button, opening the same create-room sheet. Mine is the real place
//   where a room is created (Mr. Wrong, 2026-12-07).
// - Recents / My followings: the SAME Party rooms (placeholderRooms),
//   never invented rooms. Follow/unfollow is a local toggle; Recents
//   can be cleared (Dart parity).
// ----------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MineTab(
    uiState: PartyUiState,
    viewModel: PartyViewModel,
    navGuard: NavGuard,
    onOpenCreateRoom: () -> Unit,
    onOpenPartyTab: () -> Unit,
    onNotice: (String) -> Unit,
    onOpenRoom: (RoomItem) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = { viewModel.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            // ---- My room ----
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "My room",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            if (uiState.myRooms.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CreateMyRoomCard(onCreateRoom = onOpenCreateRoom)
                }
            } else {
                // My room card: 190px wide (Mr. Wrong, 2026-12-07) — tap
                // opens the room screen (Phase 2 part A, local UI).
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        items(uiState.myRooms, key = { it.id }) { room ->
                            Column(
                                modifier = Modifier.width(190.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                RoomCard(room = room, onTap = { onOpenRoom(room) })
                            }
                        }
                    }
                }
            }

            // ---- Recents ----
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        "Recents",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    if (uiState.recentRooms.isNotEmpty()) {
                        OutlinedButton(onClick = { viewModel.clearRecents() }) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = null,
                                tint = VybeDColors.Gold,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear recents", color = VybeDColors.Gold)
                        }
                    }
                }
            }
            if (uiState.recentRooms.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(VybeDColors.PurpleCard)
                            .clickable { onOpenPartyTab() }
                            .padding(16.dp),
                    ) {
                        Text(
                            "No recent rooms yet. Tap to open Party.",
                            color = Color.White,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        // Recents cards: 120px wide, with rank (Mr. Wrong,
                        // 2026-12-07) — rank 1, 2, 3... in visit order.
                        itemsIndexed(uiState.recentRooms, key = { _, room -> room.id }) { index, room ->
                            val following = uiState.followedRooms.any { it.id == room.id }
                            Column(
                                modifier = Modifier.width(120.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = VybeDColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                RoomCard(room = room, onTap = { onOpenRoom(room) })
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { viewModel.toggleFollow(room.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        if (following) "Following" else "Follow",
                                        color = VybeDColors.Gold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- My followings ----
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "My followings",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            if (uiState.followedRooms.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = VybeDColors.Muted,
                            modifier = Modifier.size(36.dp),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            "No following rooms yet",
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                // Followed rooms: 190px cards, one below the other
                // (Mr. Wrong, 2026-12-07) — same Party rooms as Recents.
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        uiState.followedRooms.forEach { room ->
                            Column(
                                modifier = Modifier.width(190.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                RoomCard(room = room, onTap = { onOpenRoom(room) })
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { viewModel.toggleFollow(room.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        "Following",
                                        color = VybeDColors.Gold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * "Create your room" card shown in Mine when the local user has no room
 * yet. The whole card AND the gold "Create my room" button open the
 * create-room sheet; creating there puts the room into "My room".
 */
@Composable
private fun CreateMyRoomCard(onCreateRoom: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onCreateRoom)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(VybeDColors.Gold.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Create your room",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "Your own room will appear here.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onCreateRoom,
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Create my room", fontWeight = FontWeight.Bold)
        }
    }
}

// ----------------------------------------------------------------------
// Events tab (Dart `_buildEventsPage`): Royal Events header + event
// cards. LOCAL PLACEHOLDER data only — tap opens the H5 placeholder
// page (Phase 2 part D); the real event pages come with the backend.
// ----------------------------------------------------------------------

private data class EventItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val Events: List<EventItem> = listOf(
    EventItem(
        title = "Weekly CP",
        subtitle = "Couple ranking, intimacy and heartbeat activities",
        icon = Icons.Default.Favorite,
    ),
    EventItem(
        title = "VIP Celebration",
        subtitle = "VIP privileges, entry status and royal rewards",
        icon = Icons.Default.WorkspacePremium,
    ),
    EventItem(
        title = "Family Party",
        subtitle = "Family sign-in, contribution and group activities",
        icon = Icons.Default.Groups,
    ),
    EventItem(
        title = "Royal Events",
        subtitle = "Royal rankings, rewards and celebrations",
        icon = Icons.Default.EmojiEvents,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventsTab(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    navGuard: NavGuard,
    onNotice: (String) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 4.dp, bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Celebration,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                        modifier = Modifier.size(30.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            "Royal Events",
                            color = VybeDColors.Gold,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            "VybeD events and social activities.",
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
            items(Events) { event ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .clickable {
                            // The cards say "Coming soon" and the real
                            // event pages come with the backend — do NOT
                            // open the H5 URL: weekly-cp / vip /
                            // family-detail / royal-events do not exist
                            // on vybed.pages.dev, so the server answers
                            // every one of them with the marketing
                            // landing page (SPA fallback, HTTP 200).
                            // Tapping used to open that marketing site
                            // (emulator full check 2026-12-10, F6).
                            navGuard.tryNavigate {
                                onNotice("${event.title} — Coming soon.")
                            }
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.Gold.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = event.icon,
                            contentDescription = null,
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = event.subtitle,
                            color = VybeDColors.Muted,
                            fontSize = 11.sp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Coming soon",
                            color = VybeDColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------------------------
// Banners
// ----------------------------------------------------------------------

private data class BannerItem(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val Banners: List<BannerItem> = listOf(
    BannerItem(
        badge = "WELCOME",
        title = "WELCOME TO VYBED",
        subtitle = "Voice • Chat • Vibe — your community starts here",
        icon = Icons.Default.EmojiEvents,
    ),
    BannerItem(
        badge = "OFFICIAL",
        title = "VYBED OFFICIALS",
        subtitle = "Official contact number and ID information",
        icon = Icons.Default.Verified,
    ),
    BannerItem(
        badge = "ROYAL PARTY",
        title = "ROYAL PARTY",
        subtitle = "Live rooms, rankings and royal rewards",
        icon = Icons.Default.WorkspacePremium,
    ),
    BannerItem(
        badge = "WEEKLY STAR",
        title = "WEEKLY STAR",
        subtitle = "Weekly rankings and royal rewards",
        icon = Icons.Default.Star,
    ),
    BannerItem(
        badge = "DISCOVER",
        title = "THE GREAT NAVIGATOR",
        subtitle = "Featured rooms and discovery",
        icon = Icons.Default.Explore,
    ),
)

@Composable
private fun BannerCarousel(
    navGuard: NavGuard,
    onOpenDiscover: () -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenOfficial: () -> Unit,
    onOpenRankings: () -> Unit,
    serverBanners: List<BannerRow> = emptyList(),
    onOpenRoomById: (String) -> Unit = {},
    onNotice: (String) -> Unit = {},
) {
    // Built-ins first, then server banners (activeBanners) — while
    // disconnected the list is empty and the carousel is exactly the
    // 5 built-in pages it always was.
    val pageCount = Banners.size + serverBanners.size
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Batch 2 part 4: auto-slide every 5s (Dart banner rotation
    // parity). The loop restarts when the page count changes; a
    // manual swipe simply resets the timer on the next tick.
    LaunchedEffect(pageCount) {
        while (true) {
            delay(OWNER_BANNER_AUTO_SLIDE_MS)
            if (pageCount > 1) {
                val next = (pagerState.currentPage + 1) % pageCount
                runCatching { pagerState.animateScrollToPage(next) }
            }
        }
    }
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val serverBanner = if (page >= Banners.size) {
                    serverBanners[page - Banners.size]
                } else {
                    null
                }
                val banner = if (serverBanner != null) {
                    BannerItem(
                        badge = "BANNER",
                        title = serverBanner.name,
                        subtitle = serverBanner.link.ifBlank { "Official banner" },
                        icon = Icons.Default.Verified,
                    )
                } else {
                    Banners[page]
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(VybeDColors.PurpleMid, VybeDColors.PurpleLight),
                            ),
                        )
                        .clickable {
                            // Phase 3 part A + Batch 2 part 4: every
                            // banner opens a real page. NavGuard: one
                            // tap = one page. Server banners route via
                            // `resolveBannerRoute` (Dart
                            // `_openOwnerBanner` verbatim): room: →
                            // that room, https → external browser,
                            // welcome/official/rankings/discover →
                            // their pages.
                            navGuard.tryNavigate {
                                if (serverBanner != null) {
                                    when (val route = resolveBannerRoute(serverBanner.link)) {
                                        BannerRoute.Welcome -> onOpenWelcome()
                                        BannerRoute.Official -> onOpenOfficial()
                                        is BannerRoute.Room -> onOpenRoomById(route.roomId)
                                        BannerRoute.Rankings -> onOpenRankings()
                                        BannerRoute.Discover -> onOpenDiscover()
                                        is BannerRoute.External -> {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse(route.url),
                                                    ),
                                                )
                                            }.onFailure {
                                                onNotice("Banner link: ${route.url}")
                                            }
                                        }
                                        BannerRoute.None -> {
                                            if (serverBanner.link.isNotBlank()) {
                                                onNotice("Banner link: ${serverBanner.link}")
                                            }
                                        }
                                    }
                                } else {
                                    when (page) {
                                        0 -> onOpenWelcome()
                                        1 -> onOpenOfficial()
                                        2, 3 -> onOpenRankings()
                                        4 -> onOpenDiscover()
                                    }
                                }
                            }
                        }
                        .padding(16.dp),
                ) {
                    Column {
                        Text(
                            text = banner.badge,
                            color = VybeDColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = banner.title,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = banner.subtitle,
                            color = VybeDColors.Cream,
                            fontSize = 12.sp,
                        )
                    }
                    Icon(
                        imageVector = banner.icon,
                        contentDescription = null,
                        tint = VybeDColors.Gold.copy(alpha = 0.5f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(56.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(pageCount) { page ->
                val selected = page == pagerState.currentPage
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp, vertical = 6.dp)
                        .size(
                            width = if (selected) 16.dp else 6.dp,
                            height = 6.dp,
                        )
                        .clip(CircleShape)
                        .background(
                            if (selected) VybeDColors.GoldDeep else Color(0x66B8A6D9),
                        )
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(page) }
                        },
                )
            }
        }
    }
}

// ----------------------------------------------------------------------
// Top Rooms / Top Family pills (Dart: only these two pills).
// ----------------------------------------------------------------------

@Composable
private fun TopFrontPills(
    navGuard: NavGuard,
    onOpenRankings: () -> Unit,
    onOpenTopFamilies: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFFE9A8), VybeDColors.GoldDeep),
                    ),
                )
                .clickable {
                    // Phase 3 part A: opens the Top Rooms ranking page.
                    // NavGuard: one tap = one page.
                    navGuard.tryNavigate { onOpenRankings() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Color(0xFF3A2A00),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Top Rooms",
                    color = Color(0xFF3A2A00),
                    fontWeight = FontWeight.Black,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9)),
                    ),
                )
                .clickable {
                    // Phase 3 part A: opens the Top Families page.
                    // NavGuard: one tap = one page.
                    navGuard.tryNavigate { onOpenTopFamilies() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = Color.White,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    "Top Family",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}

// ----------------------------------------------------------------------
// Room card (Dart _RoomCard parity).
// ----------------------------------------------------------------------

@Composable
private fun RoomCard(room: RoomItem, onTap: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.82f)
                .clip(RoundedCornerShape(14.dp))
                .background(VybeDColors.PurpleCard)
                .clickable(onClick = onTap),
        ) {
            // GIF DP: room picture (animated .gif when the backend
            // delivers an avatar URL for the room); initial tile until
            // then (avatarKey -> file URL).
            UserAvatar(
                imageUrl = null,
                displayName = room.name,
                modifier = Modifier.fillMaxSize(),
                background = VybeDColors.PurpleFallback,
                textColor = Color(0xFFB1A6FF),
                fontSize = 38.sp,
                shape = RoundedCornerShape(14.dp),
            )
            // Bottom gradient + room name.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.42f to Color.Transparent,
                            0.68f to Color(0x22070B1B),
                            1f to Color(0xE6070B1B),
                        ),
                    ),
            )
            Text(
                text = room.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 9.dp, end = 9.dp, bottom = 9.dp),
            )
            // Online badge (green dot + count), top-right.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
                    .background(Color(0xD9162440), RoundedCornerShape(20.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(VybeDColors.OnlineGreen, CircleShape),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = room.online.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            // VIP-only badge, top-left.
            if (room.vipOnlyLevel > 0) {
                Text(
                    text = "VIP ${room.vipOnlyLevel}+",
                    color = VybeDColors.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(9.dp)
                        .background(Color(0xD9162440), RoundedCornerShape(20.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = room.ownerName,
            color = VybeDColors.MutedDark,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "${room.seatCount} seats • ${room.partyMode}",
            color = VybeDColors.Muted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

// ----------------------------------------------------------------------
// States
// ----------------------------------------------------------------------

@Composable
private fun EmptyState(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "No rooms yet",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Pull down to refresh and find live rooms.",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onRetry) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh")
        }
    }
}

@Composable
private fun ErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            message,
            color = VybeDColors.Danger,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onRetry) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Retry")
        }
    }
}

// ----------------------------------------------------------------------
// Create-room sheet (Dart _CreateRoomSheet fields).
//
// The sheet collects the draft and creates the room via [onCreate]
// (PartyViewModel.createRoom — server when connected, local when
// disconnected). Room photo upload rides room creation through the
// avatar step, but the sheet has no photo picker yet, so no avatar
// bytes are supplied from the UI today.
// ----------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
/**
 * Flutter `VipPolicy.maxRoomSeats` — always 42, every VIP level
 * (`vip/vip_policy.dart:156`). The seat stepper is clamped 8..42.
 */
fun maxRoomSeats(vipLevel: Int): Int = 42

/** Room-type options in the create sheet (Flutter `_CreateRoomSheet`). */
val ROOM_PARTY_MODES = listOf("Friends-making Party", "Event hosting mode")

/** Short label for a room-type chip (Flutter create-sheet chips). */
fun roomPartyModeLabel(mode: String): String = when (mode) {
    "Event hosting mode" -> "Event Mode"
    else -> "Friends Party"
}

/**
 * File extension for a picked photo's content type (Flutter
 * `_CreateRoomSheet._pickPhoto`: jpg/png/webp).
 */
fun photoExtensionFor(contentType: String): String = when (contentType.lowercase()) {
    "image/png" -> "png"
    "image/webp" -> "webp"
    else -> "jpg"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRoomSheet(
    vipLevel: Int,
    onDismiss: () -> Unit,
    onCreate: (name: String, seatCount: Int, partyMode: String, roomMode: String, vipOnly: Int, avatarBytes: ByteArray?, avatarContentType: String) -> Unit,
    onNotice: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var seatCount by remember { mutableStateOf(12) }
    var partyMode by remember { mutableStateOf("Friends-making Party") }
    var vipOnlyLevel by remember { mutableStateOf(0) }
    val canMakeVipOnly = vipLevel >= 10 // Dart: only VIP10+ can mark VIP-only.
    // VIP seat cap (Dart `VipPolicy.maxRoomSeats`): 42 for every level.
    val maxSeats = maxRoomSeats(vipLevel)

    // Batch 2 part 4: room photo picker (Flutter `_pickPhoto` —
    // Gallery via ImagePicker, jpg/png/webp). The bytes ride room
    // creation into `PartyViewModel.createRoom` (avatar upload +
    // `setRoomAvatar` on the server when connected).
    val context = LocalContext.current
    var photoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var photoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var photoContentType by remember { mutableStateOf("image/jpeg") }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val type = context.contentResolver.getType(uri) ?: "image/jpeg"
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()
        if (bytes != null && bytes.isNotEmpty()) {
            photoUri = uri
            photoBytes = bytes
            photoContentType = type
            onNotice("Room photo selected.")
        } else {
            onNotice("Could not read that photo.")
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VybeDColors.PurpleMid,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Create room",
                color = VybeDColors.Gold,
                fontSize = 23.sp,
                fontWeight = FontWeight.Black,
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Room name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            // Seat count stepper: 8..maxSeats (Dart: allowedSeats
            // 8..maxSeats; maxSeats is 42 for every VIP level).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Seats", color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    "Max $maxSeats seats",
                    color = VybeDColors.Muted,
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { if (seatCount > 8) seatCount-- },
                    enabled = seatCount > 8,
                ) { Text("−") }
                Text(
                    "$seatCount",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                )
                OutlinedButton(
                    onClick = { if (seatCount < maxSeats) seatCount++ },
                    enabled = seatCount < maxSeats,
                ) { Text("+") }
            }
            // Room-type chips (Flutter `_CreateRoomSheet`): Friends
            // Party / Event Mode.
            Text("Room type", color = Color.White, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ROOM_PARTY_MODES.forEach { mode ->
                    FilterChip(
                        selected = partyMode == mode,
                        onClick = { partyMode = mode },
                        label = { Text(roomPartyModeLabel(mode)) },
                    )
                }
            }
            Text(
                "Room mode: Voice room",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            // VIP-only: 0 = everyone, 1 = VIP1+, 5 = VIP5+ (Dart).
            Text("VIP only", color = Color.White, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Everyone", 1 to "VIP1+", 5 to "VIP5+").forEach { (level, label) ->
                    FilterChip(
                        selected = vipOnlyLevel == level,
                        onClick = { vipOnlyLevel = level },
                        label = { Text(label) },
                        enabled = canMakeVipOnly || level == 0,
                    )
                }
            }
            if (!canMakeVipOnly) {
                Text(
                    "VIP-only rooms need VIP10+ (you are VIP$vipLevel).",
                    color = VybeDColors.Muted,
                    fontSize = 11.sp,
                )
            }
            // Room photo — the picker from the sheet (Flutter
            // `_pickPhoto`); the selected photo shows as a thumbnail
            // and rides creation. Tap again to re-pick.
            OutlinedButton(
                onClick = { photoPicker.launch("image/*") },
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (photoUri != null) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "Room photo",
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Photo selected — tap to change", color = Color.White)
                } else {
                    Text("Add room photo", color = Color.White)
                }
            }
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        onNotice("Room name is required")
                        return@Button
                    }
                    // LOCAL ONLY: creates the room in the list, no server.
                    onCreate(
                        title.trim(), seatCount, partyMode, "voice", vipOnlyLevel,
                        photoBytes, photoContentType,
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth().height(54.dp),
            ) {
                Text("Create room", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Batch 2: local rows for [GlobalRankingsScreen] — rooms ranked by
 * online count (score = online). Server rows replace these at
 * connect time (`rankings` endpoint).
 */
internal fun globalRankingRows(rooms: List<RoomItem>): List<RankingRow> =
    rooms.sortedByDescending { it.online }.map { room ->
        RankingRow(
            roomId = room.id,
            roomName = room.name,
            userId = room.ownerUserId,
            publicId = room.displayId,
            displayName = room.ownerName,
            ownerName = room.ownerName,
            avatarKey = room.avatarKey,
            online = room.online,
            score = room.online.toLong(),
        )
    }
