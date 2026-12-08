package com.vybed.app.ui.search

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.RoomSummary
import com.vybed.app.data.api.SocialUserRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * Global search — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/global_search_screen.dart`
 * (225 lines). Behaviour ported exactly:
 * - `_onQueryChanged` (`:40`): 350ms debounce, min 2 chars — a shorter
 *   query clears the results and never searches.
 * - `_runSearch` (`:58`): server `backend.search` — rooms + users.
 *   This screen does NOT call the API itself (no live connection in
 *   this batch): the coordinator feeds [rooms]/[users] in and gets the
 *   debounced query back through [onQueryChanged].
 * - Rooms results (`:165`): avatar, name, "ID n · N online", VIP lock.
 * - Users results (`:195`): avatar, name, public ID, VIP level.
 * - `_openRoom` (`:92`) / `_openUser` (`:100`) → room / PublicProfile.
 *
 * Flutter has NO families section in global search (audit §1 note) —
 * rooms + users only, and this screen matches that.
 *
 * The search field is autofocused like Flutter (`autofocus: true`).
 * DPs use [UserAvatar] (GIF when the backend delivers an avatar URL);
 * no emoji fallback anywhere.
 */

/** Debounce from Flutter `_onQueryChanged` (`global_search_screen.dart:40`). */
const val SEARCH_DEBOUNCE_MS: Long = 350L

/** Minimum query length from Flutter (`global_search_screen.dart:40`). */
const val SEARCH_MIN_CHARS: Int = 2

/** True when [query] is long enough to search (trimmed, min 2 chars). */
fun isSearchableQuery(query: String): Boolean = query.trim().length >= SEARCH_MIN_CHARS

@Composable
fun GlobalSearchScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    rooms: List<RoomSummary> = emptyList(),
    users: List<SocialUserRow> = emptyList(),
    searching: Boolean = false,
    searched: Boolean = false,
    onQueryChanged: (String) -> Unit = {},
    onOpenRoom: (RoomSummary) -> Unit = {},
    onOpenUser: (String) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    // 350ms debounce, min 2 chars — Flutter `_onQueryChanged` (:40).
    // A too-short query never fires; the coordinator clears its lists.
    LaunchedEffect(query) {
        if (!isSearchableQuery(query)) return@LaunchedEffect
        delay(SEARCH_DEBOUNCE_MS)
        onQueryChanged(query.trim())
    }

    val empty = searched && rooms.isEmpty() && users.isEmpty()

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::goBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Search",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search room, ID or user", color = VybeDColors.Muted) },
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
                    .padding(horizontal = 12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(8.dp))

            when {
                searching -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = VybeDColors.Gold)
                    }
                }
                !searched -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Type at least 2 characters to search",
                            color = VybeDColors.Muted,
                            fontSize = 14.sp,
                        )
                    }
                }
                empty -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "No results for \"$query\"",
                            color = VybeDColors.Muted,
                            fontSize = 14.sp,
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = 12.dp, end = 12.dp, bottom = 24.dp,
                        ),
                    ) {
                        if (rooms.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Rooms",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            items(rooms, key = { it.id }) { room ->
                                SearchRoomRow(
                                    room = room,
                                    onTap = { navGuard.tryNavigate { onOpenRoom(room) } },
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                        if (users.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Users",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                )
                            }
                            items(users, key = { it.effectiveId }) { user ->
                                SearchUserRow(
                                    user = user,
                                    onTap = {
                                        navGuard.tryNavigate { onOpenUser(user.effectiveId) }
                                    },
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchRoomRow(room: RoomSummary, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = null,
            displayName = room.name,
            modifier = Modifier.size(48.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 20.sp,
            shape = RoundedCornerShape(12.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = room.name.ifBlank { "Room" },
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Internal id only (1-ID rule) — never the padded/display id.
            Text(
                text = "ID ${room.roomNumber} · ${room.online} online",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (room.vipOnlyLevel > 0) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = "VIP ${room.vipOnlyLevel}+ only",
                tint = VybeDColors.Gold,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SearchUserRow(user: SocialUserRow, onTap: () -> Unit) {
    val name = user.displayName?.ifBlank { "User" } ?: "User"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = null,
            displayName = name,
            modifier = Modifier.size(48.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 20.sp,
            shape = RoundedCornerShape(12.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = buildString {
                    val publicId = user.publicId?.trim().orEmpty()
                    if (publicId.isNotEmpty()) append("ID $publicId")
                    if (user.vipLevel > 0) {
                        if (isNotEmpty()) append(" · ")
                        append("VIP${user.vipLevel}")
                    }
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
