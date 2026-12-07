package com.vybed.app.ui.party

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Explore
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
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
 *   `_CreateRoomSheet`); the actual create call is Phase 3 (no createRoom
 *   in the Phase 1 contract) — the button is visible and says so.
 *
 * Room tap opens the room in Phase 3 (room screen not built yet); until
 * then it says so instead of silently doing nothing.
 *
 * TODOs in this file (visible, not hidden):
 * - Room avatar images: `fileUrl(avatarKey)` is not in the Phase 1
 *   contract — cards show an initial-letter tile for now.
 * - Banner taps (Welcome / Official / rankings) and the Top Rooms /
 *   Top Family pills open their pages in later phases.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyScreen(
    viewModel: PartyViewModel,
    navGuard: NavGuard,
    vipLevel: Int,
    onSelectTab: (Int) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var popular by remember { mutableStateOf(true) }
    var showCreateRoom by remember { mutableStateOf(false) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val rooms = remember(uiState.rooms, popular) {
        if (popular) {
            uiState.rooms.sortedByDescending { it.online }
        } else {
            uiState.rooms.sortedByDescending { it.id }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.fillMaxSize().padding(padding),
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
                            Column {
                                // Header: title + visible create-room entry.
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Party",
                                        color = Color.White,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            navGuard.tryOpenOverlay { showCreateRoom = true }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = VybeDColors.Gold,
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Create room", color = VybeDColors.Gold)
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                BannerCarousel(
                                    navGuard = navGuard,
                                    onOpenDiscover = { onSelectTab(1) },
                                    onNotice = ::notice,
                                )
                            }
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            TopFrontPills(onNotice = ::notice)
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
                                onTap = {
                                    navGuard.tryNavigate {
                                        // TODO Phase 3: open the room screen.
                                        notice("Room opens in Phase 3.")
                                    }
                                },
                            )
                        }
                    }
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
            onNotice = ::notice,
        )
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
    onNotice: (String) -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { Banners.size })
    val scope = rememberCoroutineScope()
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
                val banner = Banners[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(VybeDColors.PurpleMid, VybeDColors.PurpleLight),
                            ),
                        )
                        .clickable {
                            navGuard.tryNavigate {
                                when (page) {
                                    // TODO Phase 7: Welcome page / Official info /
                                    // rankings pages.
                                    0 -> onNotice("Welcome page comes in a later phase.")
                                    1 -> onNotice("Official info comes in a later phase.")
                                    2, 3 -> onNotice("Rankings come in a later phase.")
                                    4 -> onOpenDiscover()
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
            repeat(Banners.size) { page ->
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
private fun TopFrontPills(onNotice: (String) -> Unit) {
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
                    // TODO Phase 7: rankings (Top Rooms).
                    onNotice("Top Rooms rankings come in a later phase.")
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
                    // TODO Phase 7: Top Families page.
                    onNotice("Top Families come in a later phase.")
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
private fun RoomCard(room: RoomSummary, onTap: () -> Unit) {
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
            // TODO: avatar image from fileUrl(avatarKey) — not in the
            // Phase 1 contract. Initial-letter tile until then.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VybeDColors.PurpleFallback),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = room.name.firstOrNull()?.uppercase() ?: "?",
                    color = Color(0xFFB1A6FF),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                )
            }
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
// The sheet UI opens and collects the draft; the actual create call is
// Phase 3 — `createRoom` is NOT in the Phase 1 data contract — so the
// Create button visibly says so instead of pretending to work.
// ----------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRoomSheet(
    vipLevel: Int,
    onDismiss: () -> Unit,
    onNotice: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var seatCount by remember { mutableStateOf(12) }
    var partyMode by remember { mutableStateOf("Friends-making Party") }
    var vipOnlyLevel by remember { mutableStateOf(0) }
    val canMakeVipOnly = vipLevel >= 10 // Dart: only VIP10+ can mark VIP-only.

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
            // Seat count stepper: 8–42 (Dart: allowedSeats 8..maxSeats).
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Seats", color = Color.White, fontWeight = FontWeight.Bold)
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
                    onClick = { if (seatCount < 42) seatCount++ },
                    enabled = seatCount < 42,
                ) { Text("+") }
            }
            OutlinedTextField(
                value = partyMode,
                onValueChange = { partyMode = it },
                label = { Text("Party mode") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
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
            OutlinedButton(
                onClick = {
                    // TODO Phase 3: room photo upload rides room creation.
                    onNotice("Room photo upload comes with room creation (Phase 3).")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Add room photo", color = Color.White)
            }
            Button(
                onClick = {
                    if (title.trim().isEmpty()) {
                        onNotice("Room name is required")
                        return@Button
                    }
                    // TODO Phase 3: POST /api/rooms (createRoom) — not in
                    // the Phase 1 contract. The draft is kept; nothing is
                    // sent yet.
                    onNotice("Room creation comes in Phase 3.")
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
