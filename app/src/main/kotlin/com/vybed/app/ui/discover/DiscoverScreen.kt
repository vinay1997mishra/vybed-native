package com.vybed.app.ui.discover

import android.content.Context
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.api.SocialUserRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.matchesSearch
import com.vybed.app.ui.party.toRoomItem
import com.vybed.app.ui.profile.PublicProfileHost
import com.vybed.app.ui.search.GlobalSearchScreen
import com.vybed.app.ui.theme.VybeDColors

/**
 * Discover tab — room list variant (Dart `_DiscoverHome` in
 * `home_shell.dart`: a "Discover" page with a room list).
 *
 * The room list is shared with the Party tab (same [PartyViewModel] data,
 * passed in from [HomeShell]); the search box filters it locally by room
 * name / owner name, and the category chips filter it locally by
 * [RoomItem.partyMode] / [RoomItem.roomMode] / online count. Tapping a
 * room opens it ([onOpenRoom], same as the Party tab).
 *
 * Search history: last 5 searches, newest first, persisted locally in
 * SharedPreferences "vybed_local" (key [SEARCH_HISTORY_KEY]) so it
 * survives restarts. Tapping a history row re-runs that search.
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
 * - Search submits to [PartyViewModel.search] (server `search` when
 *   connected, local filter when disconnected); the Dart Discover page
 *   also has search-result user rows and a global search screen — those
 *   ride a later batch, so search here shows rooms only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    rooms: List<RoomItem>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    navGuard: NavGuard,
    onOpenRoom: (RoomItem) -> Unit,
    /** Search results from PartyViewModel; null = no active search. */
    searchResults: List<RoomItem>? = null,
    /** Called on submit / clear; PartyViewModel.search when connected. */
    onSearch: ((String) -> Unit)? = null,
    /** Global search (Batch 2, rooms + users, server when connected). */
    globalRooms: List<RoomSummary> = emptyList(),
    globalUsers: List<SocialUserRow> = emptyList(),
    globalSearching: Boolean = false,
    globalSearched: Boolean = false,
    /** Global search query handler (PartyViewModel.searchGlobal). */
    onGlobalSearch: ((String) -> Unit)? = null,
    /** Local user id for the game lobbies (null = lobby without user). */
    userId: String? = null,
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("vybed_local", Context.MODE_PRIVATE)
    }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DiscoverCategory.All) }
    // Search history — persisted locally, last 5 searches, newest first.
    // Stored as one "\n"-joined string so the order survives (a StringSet
    // would not keep it). The search box is single-line, so "\n" can never
    // appear inside a query.
    val searchHistory = remember {
        mutableStateListOf<String>().apply {
            prefs.getString(SEARCH_HISTORY_KEY, null)
                ?.split("\n")
                ?.filter { it.isNotEmpty() }
                ?.let { addAll(it) }
        }
    }

    fun persistHistory() {
        prefs.edit().putString(SEARCH_HISTORY_KEY, searchHistory.joinToString("\n")).apply()
    }

    fun submitSearch() {
        val q = query.trim()
        if (q.isNotEmpty()) {
            searchHistory.remove(q)
            searchHistory.add(0, q)
            while (searchHistory.size > 5) searchHistory.removeAt(searchHistory.lastIndex)
            persistHistory()
        }
        // Server search when connected (PartyViewModel.search), local
        // filter otherwise; blank clears the search.
        onSearch?.invoke(q)
    }

    val visible = remember(rooms, query, category, searchResults) {
        filterDiscoverRooms(rooms, query, category, searchResults)
    }

    // Batch 2 — global search overlay (rooms + users) + public
    // profile overlay for a tapped user row.
    var showGlobalSearch by remember { mutableStateOf(false) }
    var openProfileRow by remember { mutableStateOf<SocialUserRow?>(null) }
    // GCloud games (2026-12-11): game lobby key open (null = Discover
    // itself). The lobby opens full-screen over Discover; back
    // returns here. The lobby needs NO room — it shows the lobby,
    // tasks + check-in; playing a bet needs a room, so the Play
    // button in the lobby asks to open the game from a room
    // (room ke andar board — Games hub).
    var openGameLobby by remember { mutableStateOf<String?>(null) }

    val gameLobby = openGameLobby
    if (gameLobby != null) {
        H5Screen(
            title = H5Pages.titleFor(gameLobby),
            url = H5Pages.urlFor(
                gameLobby,
                mapOf("user" to (userId ?: "")),
            ),
            navGuard = navGuard,
            onBack = { openGameLobby = null },
            // Ludo lobby banner Confirm (already confirmed in the
            // H5 popup — no second dialog): close the lobby and
            // enter that room. Unknown room = stay in the lobby.
            onOpenRoomById = if (gameLobby.startsWith("ludo")) {
                { id ->
                    rooms.firstOrNull { it.id == id || it.roomNumber == id }
                        ?.let { target ->
                            openGameLobby = null
                            onOpenRoom(target)
                        }
                }
            } else {
                null
            },
        )
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Discover",
                        color = Color.White,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { showGlobalSearch = true }) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Global search",
                            tint = VybeDColors.Gold,
                        )
                    }
                }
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
                            IconButton(onClick = {
                                query = ""
                                onSearch?.invoke("")
                            }) {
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
                // ---- Games (2026-12-11, GCloud): Ludo / Chess / Uno
                // lobbies on the shared H5 + live GCloud API. One tap
                // = one lobby (NavGuard); the lobby itself is the
                // browse/tasks entry — playing needs a room, so the
                // board opens from inside a room (Games hub).
                Text(
                    text = "Games",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    items(DISCOVER_GAMES, key = { it.key }) { game ->
                        Column(
                            modifier = Modifier
                                .padding(start = if (game == DISCOVER_GAMES.first()) 16.dp else 0.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VybeDColors.PurpleCard)
                                .clickable {
                                    navGuard.tryNavigate { openGameLobby = game.key }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(text = game.glyph, fontSize = 30.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = game.name,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = game.detail,
                                color = VybeDColors.Muted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = VybeDColors.Gold)
                        }
                    }
                    // Search history — persisted locally, shown only while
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
                                TextButton(onClick = {
                                    searchHistory.clear()
                                    persistHistory()
                                }) {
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
                                // NavGuard lives in HomeShell's onOpenRoom
                                // — do NOT wrap it again here. A nested
                                // tryNavigate is always dropped (the outer
                                // call holds the navigating flag, so the
                                // inner call returns false and the room
                                // never opens). Party cards call
                                // onOpenRoom directly; Discover must too.
                                onRoomTap = { room -> onOpenRoom(room) },
                            )
                        }
                    }
                    visible.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (query.isNotBlank()) {
                                Text(
                                    text = "0 results for '${query.trim()}'",
                                    color = VybeDColors.Muted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            }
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
                    }
                    else -> {
                        Column(modifier = Modifier.weight(1f)) {
                            if (query.isNotBlank()) {
                                Text(
                                    text = "${visible.size} result${if (visible.size == 1) "" else "s"} for '${query.trim()}'",
                                    color = VybeDColors.Muted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 4.dp,
                                        bottom = 4.dp,
                                    ),
                                )
                            }
                            DiscoverRoomList(
                                rooms = visible,
                                modifier = Modifier.weight(1f),
                                // NavGuard lives in HomeShell's onOpenRoom
                                // — do NOT wrap it again here (nested
                                // tryNavigate is dropped; the room never
                                // opens). See the search-history branch
                                // above for the same fix.
                                onRoomTap = { room -> onOpenRoom(room) },
                            )
                        }
                    }
                }
            }
        }
            // ---- Global search + public profile overlays (Batch 2) ----
            if (showGlobalSearch) {
                GlobalSearchScreen(
                    navGuard = navGuard,
                    onBack = { showGlobalSearch = false },
                    rooms = globalRooms,
                    users = globalUsers,
                    searching = globalSearching,
                    searched = globalSearched,
                    onQueryChanged = { onGlobalSearch?.invoke(it) },
                    onOpenRoom = { summary ->
                        showGlobalSearch = false
                        navGuard.tryNavigate { onOpenRoom(summary.toRoomItem()) }
                    },
                    onOpenUser = { userId ->
                        openProfileRow = globalUsers.firstOrNull { it.effectiveId == userId }
                    },
                )
            }
            openProfileRow?.let { row ->
                PublicProfileHost(
                    userId = row.effectiveId,
                    displayName = row.displayName,
                    publicId = row.publicId,
                    avatarKey = row.avatarKey,
                    navGuard = navGuard,
                    onBack = { openProfileRow = null },
                )
            }
        }
    }
}

/** SharedPreferences key for the persisted search history. */
private const val SEARCH_HISTORY_KEY = "discover_search_history"

/** One game lobby on the Discover Games row (H5 page key + card). */
private data class DiscoverGame(
    val key: String,
    val name: String,
    val detail: String,
    val glyph: String,
)

/** GCloud game lobbies (2026-12-11) — shared H5 + live GCloud API. */
private val DISCOVER_GAMES: List<DiscoverGame> = listOf(
    DiscoverGame("ludo-lobby", "Ludo", "Classic + Power", "\uD83C\uDFB2"),
    DiscoverGame("chess-lobby", "Chess", "6 variants", "\u265E"),
    DiscoverGame("uno-lobby", "Uno", "2–4 players", "\uD83C\uDCCF"),
)

/**
 * Pure Discover list computation (unit-tested in DiscoverWiringTest):
 * category filter, then the query filter ([matchesSearch]: name /
 * owner / room-number). A submitted search replaces the browsed list
 * with its results (server rows when connected, local-search results
 * when disconnected); typing still filters live until submit. Search
 * matches sort online DESC (Dart Discover); the plain browse list
 * keeps the loaded order.
 */
internal fun filterDiscoverRooms(
    rooms: List<RoomItem>,
    query: String,
    category: DiscoverCategory,
    searchResults: List<RoomItem>? = null,
): List<RoomItem> {
    val q = query.trim()
    val base = if (q.isNotEmpty() && searchResults != null) searchResults else rooms
    val filtered = base
        .filter { category.matches(it) }
        .filter { matchesSearch(it, q) }
    return if (q.isEmpty()) filtered else filtered.sortedByDescending { it.online }
}

/** Local category filter. LOCAL PLACEHOLDER — backend later. */
internal enum class DiscoverCategory(val label: String) {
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
    onRoomTap: (RoomItem) -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
    ) {
        items(rooms, key = { it.id }) { room ->
            DiscoverRoomRow(
                room = room,
                onTap = { onRoomTap(room) },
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
        // GIF DP: room picture (animated .gif when the backend delivers
        // an avatar URL for the room); initial tile until then.
        UserAvatar(
            imageUrl = null,
            displayName = room.name,
            modifier = Modifier.size(48.dp),
            fontSize = 20.sp,
        )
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
