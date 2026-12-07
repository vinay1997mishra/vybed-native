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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
 * name / owner name, and the category chips filter it locally by
 * [RoomItem.partyMode] / [RoomItem.roomMode] / online count. Tapping a
 * room is Phase 3 (room screen not built yet) — it says so instead of
 * silently doing nothing.
 *
 * LOCAL PLACEHOLDER — backend later: the category mapping below
 * (Music = "Singing"/"Music" party, Games = "Gaming" party, Live =
 * online > 0) is a local guess on placeholder fields. The real
 * categories come from the server room list when the backend arrives.
 *
 * TODOs (visible, not hidden):
 * - Room avatar images: no avatar source in the local-only build — rows
 *   show an initial-letter tile for now; real images come with the
 *   backend (avatarKey -> file URL) when Mr. Wrong says so.
 * - The Dart Discover page also has search-result user rows and a global
 *   search; that rides the backend, so search here only filters the
 *   loaded rooms for now.
 * - Search history is in-memory only (last 5 searches, lost on restart);
 *   it rides the backend / local storage later.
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
    var category by remember { mutableStateOf(DiscoverCategory.All) }
    // LOCAL PLACEHOLDER — backend later: in-memory search history,
    // last 5 searches, newest first. No persistence yet.
    val searchHistory = remember { mutableStateListOf<String>() }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun submitSearch() {
        val q = query.trim()
        if (q.isNotEmpty()) {
            searchHistory.remove(q)
            searchHistory.add(0, q)
            while (searchHistory.size > 5) searchHistory.removeAt(searchHistory.lastIndex)
        }
    }

    val visible = remember(rooms, query, category) {
        val q = query.trim().lowercase()
        rooms
            .filter { category.matches(it) }
            .filter {
                if (q.isEmpty()) true else {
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
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear search",
                                    tint = VybeDColors.Muted,
                                )
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Category chips — local filter on the rooms list.
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    items(DiscoverCategory.entries, key = { it.name }) { cat ->
                        val selected = cat == category
                        Box(
                            modifier = Modifier
                                .padding(start = if (cat == DiscoverCategory.All) 16.dp else 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) VybeDColors.Gold else VybeDColors.PurpleMid,
                                )
                                .clickable { category = cat }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = cat.label,
                                color = if (selected) VybeDColors.DarkText else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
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
                    // Search history — LOCAL PLACEHOLDER, shown only while
                    // no search text is typed and there is history to show.
                    query.isBlank() && searchHistory.isNotEmpty() -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Recent searches",
                                    color = VybeDColors.Muted,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { searchHistory.clear() }) {
                                    Text(
                                        text = "Clear",
                                        color = VybeDColors.Gold,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            searchHistory.forEach { past ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { query = past }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = null,
                                        tint = VybeDColors.Muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = past,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Rooms",
                                color = VybeDColors.Muted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            DiscoverRoomList(
                                rooms = visible,
                                modifier = Modifier.weight(1f),
                                onRoomTap = {
                                    navGuard.tryNavigate {
                                        // TODO Phase 3: open the room screen.
                                        notice("Room opens in Phase 3.")
                                    }
                                },
                            )
                        }
                    }
                    visible.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "No rooms found",
                                color = VybeDColors.Muted,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    else -> {
                        DiscoverRoomList(
                            rooms = visible,
                            modifier = Modifier.weight(1f),
                            onRoomTap = {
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

/** Local category filter. LOCAL PLACEHOLDER — backend later. */
private enum class DiscoverCategory(val label: String) {
    All("All"),
    Live("Live"),
    Voice("Voice"),
    Music("Music"),
    Games("Games");

    fun matches(room: RoomItem): Boolean = when (this) {
        All -> true
        Live -> room.online > 0
        Voice -> room.roomMode.equals("voice", ignoreCase = true)
        Music -> room.partyMode.contains("Music", ignoreCase = true) ||
            room.partyMode.contains("Singing", ignoreCase = true)
        Games -> room.partyMode.contains("Gam", ignoreCase = true)
    }
}

@Composable
private fun DiscoverRoomList(
    rooms: List<RoomItem>,
    modifier: Modifier = Modifier,
    onRoomTap: () -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
    ) {
        items(rooms, key = { it.id }) { room ->
            DiscoverRoomRow(
                room = room,
                onTap = onRoomTap,
            )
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = room.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                // VIP-only badge — from RoomItem.vipOnlyLevel (local data).
                if (room.vipOnlyLevel > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(VybeDColors.Gold)
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "VIP ${room.vipOnlyLevel}+",
                            color = VybeDColors.DarkText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
            Text(
                text = "by ${room.ownerName} • ${room.seatCount} seats • ${room.partyMode}",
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
