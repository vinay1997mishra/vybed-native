package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Room blacklist page — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `_showRoomBlacklist`
 * (`screens/room_screen.dart:6510`, admin-only) — "Room Blacklist",
 * "{n} blocked", block-by-ID field + Block button (confirm dialog:
 * "ID … will not be able to rejoin this room"), list rows with DP +
 * name + "ID …" and an Unblock button per row.
 *
 * This is the ROOM blacklist — NOT the user-level blocklist
 * (`ui/settings/BlocklistStore.kt` + `BlocklistScreen`, which blocks
 * a user everywhere for me). A room-blacklisted user cannot rejoin
 * THIS room. The chat-ban toggle per row is the room chat ban
 * (Flutter `setRoomControl(banned: …)` / audit §2 row 22 — the API
 * parameter exists, no VM function and no UI existed in native).
 *
 * Local state until connect-time: block/unblock/chat-ban apply on
 * this device; the seams are [onBlock], [onUnblock] and
 * [onChatBanChanged] (the server calls are `removeRoomMember(ban:
 * true)`, `unblockRoomMember` and `setRoomControl(banned:)` —
 * `BackendApi.kt:259/343/346/265`, all present, unwired).
 */

/** One room-blacklisted user (server shape, local values). */
data class RoomBlacklistEntry(
    val userId: String,
    val displayName: String,
    val publicId: String,
    val avatarUrl: String? = null,
    val chatBanned: Boolean = false,
)

/** Digits only (Flutter `normalizePublicIdInput` — strips every non-digit). */
fun normalizeBlacklistIdInput(value: String): String =
    value.filter { it.isDigit() }

/** "{n} blocked" header count (Flutter: `'${rows.length} blocked'`). */
fun roomBlacklistCountText(count: Int): String = "$count blocked"

/**
 * Adds one entry (dedupe by user id — first entry wins, the list
 * never holds the same user twice). Blank ids are refused.
 */
fun addRoomBlacklistEntry(
    entries: List<RoomBlacklistEntry>,
    entry: RoomBlacklistEntry,
): List<RoomBlacklistEntry> {
    if (entry.userId.isBlank()) return entries
    if (entries.any { it.userId == entry.userId }) return entries
    return entries + entry
}

/** Removes the entry for [userId] (unknown id → unchanged). */
fun unblockRoomBlacklistEntry(
    entries: List<RoomBlacklistEntry>,
    userId: String,
): List<RoomBlacklistEntry> = entries.filter { it.userId != userId }

/** Flips one row's chat ban (unknown id → unchanged). */
fun toggleRoomChatBan(
    entries: List<RoomBlacklistEntry>,
    userId: String,
): List<RoomBlacklistEntry> = entries.map {
    if (it.userId == userId) it.copy(chatBanned = !it.chatBanned) else it
}

@Composable
fun RoomBlacklistScreen(
    initialEntries: List<RoomBlacklistEntry> = emptyList(),
    isAdmin: Boolean = true,
    onBlock: (String) -> Unit = {},
    onUnblock: (String) -> Unit = {},
    onChatBanChanged: (String, Boolean) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    // Local entries until connect-time (the server list replaces
    // this seed when `roomBlacklist` is wired in).
    var entries by remember { mutableStateOf(initialEntries) }
    var blockIdText by remember { mutableStateOf("") }
    var confirmBlockId by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Room Blacklist",
                    color = VybeDColors.Gold,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = roomBlacklistCountText(entries.size),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isAdmin) {
                    "Local only — blocks apply on this device until the server connects."
                } else {
                    "Only the room owner and admins can manage the blacklist."
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (isAdmin) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = blockIdText,
                        onValueChange = { blockIdText = normalizeBlacklistIdInput(it) },
                        label = { Text("Block user by ID") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = VybeDColors.Muted,
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val typed = normalizeBlacklistIdInput(blockIdText)
                            if (typed.isEmpty()) {
                                notice = "Enter a user ID"
                                return@Button
                            }
                            // No lookup yet (local only) — confirm on
                            // the typed ID, like Flutter's confirm
                            // dialog ("ID … will not be able to rejoin
                            // this room").
                            confirmBlockId = typed
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VybeDColors.Gold,
                            contentColor = Color.Black,
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Block", fontWeight = FontWeight.ExtraBold)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            notice?.let {
                Text(
                    text = it,
                    color = VybeDColors.GoldBright,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (entries.isEmpty()) {
                Text(
                    text = "No users are blocked from this room",
                    color = Color.White,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    items(entries) { entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VybeDColors.PurpleCard)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            UserAvatar(
                                imageUrl = entry.avatarUrl,
                                displayName = entry.displayName,
                                modifier = Modifier.size(40.dp),
                                background = VybeDColors.PurpleDeep,
                                textColor = VybeDColors.Gold,
                                fontSize = 16.sp,
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.displayName,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "ID ${entry.publicId}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Chat ban",
                                        color = VybeDColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Switch(
                                        checked = entry.chatBanned,
                                        onCheckedChange = {
                                            entries = toggleRoomChatBan(entries, entry.userId)
                                            onChatBanChanged(
                                                entry.userId,
                                                !entry.chatBanned,
                                            )
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.Black,
                                            checkedTrackColor = VybeDColors.Gold,
                                        ),
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    entries = unblockRoomBlacklistEntry(entries, entry.userId)
                                    onUnblock(entry.userId)
                                    notice = "Unblocked ${entry.displayName} (local only)"
                                },
                            ) {
                                Text("Unblock", color = VybeDColors.Gold)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    // ---- Block confirm (Flutter: "Block $name?" + "ID … will not be
    // able to rejoin this room.") ----
    confirmBlockId?.let { typedId ->
        AlertDialog(
            onDismissRequest = { confirmBlockId = null },
            title = { Text("Block user $typedId?") },
            text = { Text("ID $typedId will not be able to rejoin this room.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        entries = addRoomBlacklistEntry(
                            entries,
                            RoomBlacklistEntry(
                                userId = typedId,
                                displayName = "User",
                                publicId = typedId,
                            ),
                        )
                        onBlock(typedId)
                        blockIdText = ""
                        notice = "Blocked $typedId (local only)"
                        confirmBlockId = null
                    },
                ) {
                    Text("Block", color = VybeDColors.Gold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmBlockId = null }) {
                    Text("Cancel", color = Color.White)
                }
            },
        )
    }
}
