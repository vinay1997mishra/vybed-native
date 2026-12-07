package com.vybed.app.ui.discover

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Discover tab — room list variant (Dart `_DiscoverHome` in
 * `home_shell.dart`: a "Discover" page with a room list).
 *
 * The room list is shared with the Party tab (same [PartyViewModel] data,
 * passed in from [HomeShell]); the search box filters it locally by room
 * name / owner name. Tapping a room is Phase 3 (room screen not built
 * yet) — it says so instead of silently doing nothing.
 *
 * TODOs (visible, not hidden):
 * - Room avatar images: no avatar source in the local-only build — rows
 *   show an initial-letter tile for now; real images come with the
 *   backend (avatarKey -> file URL) when Mr. Wrong says so.
 * - The Dart Discover page also has search-result user rows and a global
 *   search; that rides the backend, so search here only filters the
 *   loaded rooms for now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    rooms: List<RoomItem>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    navGuard: NavGuard,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val visible = remember(rooms, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            rooms
        } else {
            rooms.filter {
                it.name.lowercase().contains(q) ||
                    it.ownerName.lowercase().contains(q)
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "Discover",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search rooms") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = VybeDColors.Muted,
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = VybeDColors.Gold)
                        }
                    }
                    visible.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (query.isBlank()) {
                                    "No rooms to discover yet"
                                } else {
                                    "No rooms match \"$query\""
                                },
                                color = VybeDColors.Muted,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(visible, key = { it.id }) { room ->
                                DiscoverRoomRow(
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
    }
}

@Composable
private fun DiscoverRoomRow(room: RoomItem, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // TODO: avatar image from avatarKey — no avatar source in the
        // local-only build. Initial-letter tile until the backend arrives.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleMid),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = room.name.firstOrNull()?.uppercase() ?: "?",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = room.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "by ${room.ownerName} • ${room.seatCount} seats",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(VybeDColors.OnlineGreen, CircleShape),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = room.online.toString(),
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
