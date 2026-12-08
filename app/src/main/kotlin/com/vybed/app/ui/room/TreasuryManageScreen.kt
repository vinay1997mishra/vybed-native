package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.normalizeOwnerId
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.message.DmKind
import com.vybed.app.ui.message.DmMessage
import com.vybed.app.ui.theme.VybeDColors

/**
 * Full Manage screen — EVERYTHING about one user ID, seen and
 * managed from one place (Mr. Wrong, 2026-12-08 — FINAL: "User id
 * se related sab kuch seen aur manage kar sake").
 *
 * Opened from the Treasury Dashboard's Manage button
 * ([TreasuryDashboard]) — Dashboard -> ID search -> open user ->
 * Manage. Owner-only (the dashboard entry is owner-only, and this
 * screen is only reachable from it).
 *
 * Sections ([MANAGE_SECTIONS] — always all 7, never hidden; a
 * section with no local data shows its empty state, never fake
 * data):
 * 1. PROFILE — GIF DP ([UserAvatar] — animated when [ManagedUserInfo.avatarUrl]
 *    is set, initial tile otherwise), name, internal ID (no
 *    padding), flag, level, VIP status, last login. Name/DP are
 *    view-only here; VIP + ID change are the actions below.
 * 2. WALLET — coins + diamonds balances, Coins add (Treasury send),
 *    Coins deduct (Treasury withdraw), Diamond deduct, Treasury
 *    history for this user. (The Treasury work.)
 * 3. GIFTS — sent / received gift history from [GiftHistoryStore]
 *    (starts empty — "No gifts yet" until the coordinator wires
 *    gift recording; the old placeholder ranking is NOT used).
 * 4. ROOMS — current room (name + room ID; room ID = owner ID)
 *    and visited-room history, or "No rooms visited yet."
 * 5. MESSAGES — DM history with this user (last 5) + Seen line.
 *    Seen comes from worker H's Messages Seen feature:
 *    [dmSeenText] (e.g. "Seen 10:32") is shown when the coordinator
 *    passes it; until then the section says plainly that the Seen
 *    indicator arrives with that update. [DmMessage] is READ-ONLY
 *    here — nothing in `MessageData` is edited.
 * 6. BANS / BLOCKS — ban/unban + block/unblock status and buttons.
 *    The logic is NOT re-written here: the buttons call the
 *    callbacks the coordinator wires to the existing
 *    [RoomViewModel.banUser] / `unbanUser` and the blocklist store.
 * 7. SETTINGS — mute status, admin, on-a-seat — shown + managed
 *    (mute/unmute, make/remove admin) via the coordinator-wired
 *    callbacks to the existing `toggleMuteUser` / `toggleAdmin`.
 *
 * WIRING (coordinator): everything this screen cannot know on its
 * own arrives as parameters — [ManagedUserInfo] (name, DP url,
 * flag, level, last login, room/family), visited rooms, DM
 * messages, ban/block/mute/admin/seat status, and the action
 * callbacks. A callback that is null renders its button disabled
 * with a "wiring connects via the coordinator" note — the action
 * is never faked. ID change is self-only: the section shows only
 * when [ManagedUserInfo.isSelf] is true, and calls [onChangeId]
 * (coordinator: `RoomViewModel.changeOwnerId`) — the logic is
 * reused, never re-written; validation uses [normalizeOwnerId].
 *
 * Local-only for now: balances and VIP/diamond moves change local
 * state; the server syncs them when the backend connects.
 */

/** The 7 Manage sections, in screen order. Never hidden — empty states show instead. */
enum class ManageSection {
    PROFILE,
    WALLET,
    GIFTS,
    ROOMS,
    MESSAGES,
    BANS_BLOCKS,
    SETTINGS,
}

/** All Manage sections, in order — the test asserts this list is complete. */
val MANAGE_SECTIONS: List<ManageSection> = ManageSection.entries

/** Display title for one Manage section. */
fun manageSectionTitle(section: ManageSection): String = when (section) {
    ManageSection.PROFILE -> "Profile"
    ManageSection.WALLET -> "Wallet"
    ManageSection.GIFTS -> "Gifts"
    ManageSection.ROOMS -> "Rooms"
    ManageSection.MESSAGES -> "Messages"
    ManageSection.BANS_BLOCKS -> "Bans & blocks"
    ManageSection.SETTINGS -> "Settings"
}

/**
 * Pure rule: "Today" / "1 day ago" / "N days ago" / "Never" for a
 * last-login timestamp. Null or 0 (server `last_seen_at` = 0 means
 * never seen) is "Never". A future timestamp reads as "Today".
 */
fun formatLastLogin(lastLoginMillis: Long?, nowMs: Long): String {
    if (lastLoginMillis == null || lastLoginMillis <= 0L) return "Never"
    val diffMs = nowMs - lastLoginMillis
    if (diffMs < 0L) return "Today"
    val days = diffMs / 86_400_000L
    return when (days) {
        0L -> "Today"
        1L -> "1 day ago"
        else -> "$days days ago"
    }
}

/** Everything the Manage screen shows about one user (coordinator fills it). */
data class ManagedUserInfo(
    /** Internal ID, no padding (e.g. "5"). */
    val userId: String,
    val displayName: String,
    /** DP image URL — a GIF animates via [UserAvatar]; null = initial tile. */
    val avatarUrl: String? = null,
    /** Country flag text, when known. */
    val flag: String? = null,
    /** User level, when known. */
    val level: Int? = null,
    /** Last login, epoch millis (server `last_seen_at`; 0 / null = never). */
    val lastLoginMillis: Long? = null,
    /** Current room name, when the user is in a room. */
    val roomName: String? = null,
    /** Family name, when the user is in a family. */
    val familyName: String? = null,
    /** True when the managed user is the owner themself (ID change shows only then). */
    val isSelf: Boolean = false,
)

/** One visited room (room ID = owner ID rule). */
data class ManagedRoomVisit(
    val roomId: String,
    val roomName: String,
    /** When visited, epoch millis (0 = unknown). */
    val visitedAtMillis: Long = 0L,
)

@Composable
private fun ManageSectionHeader(title: String) {
    Text(
        text = title,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun ManageInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            modifier = Modifier.width(110.dp),
        )
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ManageEmptyState(text: String) {
    Text(
        text = text,
        color = VybeDColors.Muted,
        fontSize = 13.sp,
    )
}

@Composable
private fun ManageWiringNote(text: String = "Wiring connects via the coordinator.") {
    Text(
        text = text,
        color = VybeDColors.Muted,
        fontSize = 12.sp,
    )
}

@Composable
fun TreasuryManageScreen(
    store: TreasuryStore,
    giftHistory: GiftHistoryStore,
    user: ManagedUserInfo,
    visitedRooms: List<ManagedRoomVisit> = emptyList(),
    currentRoom: ManagedRoomVisit? = null,
    dmMessages: List<DmMessage> = emptyList(),
    dmSeenText: String? = null,
    isBanned: Boolean = false,
    isBlocked: Boolean = false,
    isMuted: Boolean = false,
    isAdmin: Boolean = false,
    isSeated: Boolean = false,
    /** Coordinator: `{ viewModel.banUser(it) }` / `{ viewModel.unbanUser(it) }` — true = changed. */
    onBanToggle: ((String) -> Boolean)? = null,
    /** Coordinator: blocklist store block/unblock — true = changed. */
    onBlockToggle: ((String) -> Boolean)? = null,
    /** Coordinator: `{ viewModel.toggleMuteUser(it) }` — true = changed. */
    onMuteToggle: ((String) -> Boolean)? = null,
    /** Coordinator: `{ viewModel.toggleAdmin(it) }` — true = changed. */
    onAdminToggle: ((String) -> Boolean)? = null,
    /** Coordinator, self only: `{ viewModel.changeOwnerId(it) }` — true = changed. */
    onChangeId: ((String) -> Boolean)? = null,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val state by store.state.collectAsState()
    val giftEntries by giftHistory.entries.collectAsState()
    val userId = user.userId
    val coins = treasuryUserBalance(state, userId)
    val diamonds = treasuryDiamondBalance(state, userId)
    val vipLevel = treasuryVipLevel(state, userId)
    val userHistory = historyForUser(state, userId)
    val userGifts = giftsForUser(giftEntries, userId)

    // ---- Confirm-dialog state (declared up front, before any branch) ----
    var vipLevelText by remember { mutableStateOf("") }
    var pendingVipLevel by remember { mutableStateOf<Int?>(null) }
    var newIdText by remember { mutableStateOf("") }
    var pendingNewId by remember { mutableStateOf<String?>(null) }
    var diamondText by remember { mutableStateOf("") }
    var pendingDiamondAmount by remember { mutableStateOf<Long?>(null) }
    var showBanConfirm by remember { mutableStateOf(false) }
    var showBlockConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Manage user",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Everything about this user ID — view it and manage it from here.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // ================= 1. PROFILE =================
        ManageSectionHeader(manageSectionTitle(ManageSection.PROFILE))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // GIF DP: UserAvatar animates when avatarUrl is a GIF,
            // initial tile otherwise (and on load failure).
            UserAvatar(
                imageUrl = user.avatarUrl,
                displayName = user.displayName,
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "ID $userId",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        ManageInfoRow("Flag", user.flag ?: "—")
        ManageInfoRow("Level", user.level?.let { "LV.$it" } ?: "—")
        ManageInfoRow(
            "VIP",
            if (vipLevel > 0) "VIP $vipLevel" else "No VIP",
        )
        ManageInfoRow(
            "Last login",
            formatLastLogin(user.lastLoginMillis, System.currentTimeMillis()),
        )
        ManageInfoRow("Room", user.roomName ?: "—")
        ManageInfoRow("Family", user.familyName ?: "—")
        Spacer(modifier = Modifier.height(12.dp))

        // ---- VIP grant / change (owner-only, with confirm) ----
        Text(
            text = "VIP level",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = vipLevelText,
            onValueChange = { vipLevelText = it.filter { ch -> ch.isDigit() } },
            label = { Text("VIP level (0 removes VIP, 1–18 grants)") },
            placeholder = { Text("e.g. 5") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                val level = vipLevelText.trim().toIntOrNull()
                when {
                    level == null -> onNotice("Enter a VIP level from 0 to $MAX_TREASURY_VIP_LEVEL.")
                    !isValidVipLevel(level) -> onNotice(
                        "Pick a VIP level from 0 (remove VIP) to $MAX_TREASURY_VIP_LEVEL.",
                    )
                    level == vipLevel -> onNotice("This user is already VIP $level.")
                    else -> pendingVipLevel = level
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Set VIP level", fontWeight = FontWeight.ExtraBold)
        }
        if (vipLevel > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = { pendingVipLevel = 0 },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Remove VIP", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- ID number change — SELF ONLY, reuses changeOwnerId ----
        // Another user's ID cannot be changed from here: changeOwnerId
        // moves MY id (and my room ID) — so this section shows only
        // when the managed user is the owner themself.
        if (user.isSelf) {
            Text(
                text = "Change ID number",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (onChangeId == null) {
                ManageWiringNote("ID change connects via the coordinator (changeOwnerId).")
            } else {
                OutlinedTextField(
                    value = newIdText,
                    onValueChange = { newIdText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("New ID (digits only)") },
                    placeholder = { Text("e.g. 5") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val normalized = normalizeOwnerId(newIdText)
                        when {
                            normalized == null -> onNotice(
                                "Enter digits only — a 1-digit ID like 5 is fine, " +
                                    "but empty, letters and 0 are not allowed.",
                            )
                            normalized == userId -> onNotice("This is already your ID.")
                            else -> pendingNewId = normalized
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Change ID number", fontWeight = FontWeight.ExtraBold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Room ID is your ID — changing it changes the room ID too, everywhere.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))

        // ================= 2. WALLET =================
        ManageSectionHeader(manageSectionTitle(ManageSection.WALLET))
        ManageInfoRow("Coins", "%,d".format(coins))
        ManageInfoRow("Diamonds", "%,d".format(diamonds))
        ManageInfoRow("Treasury", "%,d".format(state.treasuryBalance))
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Coins — add / deduct",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TreasuryCoinsForm(store = store, userId = userId, onNotice = onNotice)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Diamonds — deduct",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = diamondText,
            onValueChange = { diamondText = it.filter { ch -> ch.isDigit() } },
            label = { Text("Diamonds to deduct") },
            placeholder = { Text("e.g. 500") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val error = validateTreasuryDiamondDeduct(diamonds, userId, diamondText)
                if (error != null) {
                    onNotice(error)
                } else {
                    pendingDiamondAmount = parseTreasuryAmount(diamondText)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Deduct diamonds", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Diamond deduct cuts diamonds only — coins and the Treasury never move.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "History for ID $userId",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (userHistory.isEmpty()) {
            ManageEmptyState("No Treasury moves for this user yet.")
        } else {
            userHistory.forEach { record ->
                TreasuryHistoryRow(record = record, userName = { user.displayName })
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ================= 3. GIFTS =================
        ManageSectionHeader(manageSectionTitle(ManageSection.GIFTS))
        if (userGifts.isEmpty()) {
            ManageEmptyState("No gifts yet.")
        } else {
            userGifts.forEach { gift ->
                val sent = gift.fromUserId == userId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (sent) {
                                "Sent ${gift.giftName} to ID ${gift.toUserId}"
                            } else {
                                "Received ${gift.giftName} from ID ${gift.fromUserId}"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = formatTreasuryTime(gift.createdAtMillis),
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${"%,d".format(gift.coins)} coins",
                        color = VybeDColors.Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ================= 4. ROOMS =================
        ManageSectionHeader(manageSectionTitle(ManageSection.ROOMS))
        if (currentRoom != null) {
            Text(
                text = "Current room",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            ManageInfoRow("Room", currentRoom.roomName)
            // Room ID = owner ID rule: the room number is the owner's internal ID.
            ManageInfoRow("Room ID", currentRoom.roomId)
            Spacer(modifier = Modifier.height(8.dp))
        } else {
            ManageEmptyState("Not in a room right now.")
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = "Rooms visited",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (visitedRooms.isEmpty()) {
            ManageEmptyState("No rooms visited yet.")
        } else {
            visitedRooms.forEach { visit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = visit.roomName,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Room ID ${visit.roomId}" +
                                if (visit.visitedAtMillis > 0L) {
                                    " • ${formatTreasuryTime(visit.visitedAtMillis)}"
                                } else {
                                    ""
                                },
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ================= 5. MESSAGES =================
        ManageSectionHeader(manageSectionTitle(ManageSection.MESSAGES))
        if (dmMessages.isEmpty()) {
            ManageEmptyState("No messages yet.")
        } else {
            dmMessages.takeLast(5).forEach { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (message.kind == DmKind.GIFT) {
                                val giftLabel = message.giftName.ifEmpty { "a gift" }
                                if (message.fromMe) {
                                    "You sent $giftLabel"
                                } else {
                                    "${user.displayName} sent $giftLabel"
                                }
                            } else if (message.fromMe) {
                                "You: ${message.text}"
                            } else {
                                "${user.displayName}: ${message.text}"
                            },
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = message.time,
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (dmSeenText != null) {
            Text(
                text = dmSeenText,
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        } else {
            Text(
                text = "Seen status arrives with the Messages Seen update.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ================= 6. BANS & BLOCKS =================
        ManageSectionHeader(manageSectionTitle(ManageSection.BANS_BLOCKS))
        ManageInfoRow("Banned from this room", if (isBanned) "Yes" else "No")
        ManageInfoRow("Blocked", if (isBlocked) "Yes" else "No")
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                if (isBanned) {
                    val ok = onBanToggle?.invoke(userId) ?: false
                    if (ok) onNotice("${user.displayName} was unbanned (local only).")
                    else onNotice("Only the room owner can unban.")
                } else {
                    showBanConfirm = true
                }
            },
            enabled = onBanToggle != null,
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Danger,
                contentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isBanned) "Unban" else "Ban",
                fontWeight = FontWeight.ExtraBold,
            )
        }
        if (onBanToggle == null) {
            Spacer(modifier = Modifier.height(4.dp))
            ManageWiringNote("Ban wiring connects via the coordinator (banUser / unbanUser).")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                if (isBlocked) {
                    val ok = onBlockToggle?.invoke(userId) ?: false
                    if (ok) onNotice("${user.displayName} was unblocked (local only).")
                    else onNotice("Could not unblock this user.")
                } else {
                    showBlockConfirm = true
                }
            },
            enabled = onBlockToggle != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isBlocked) "Unblock" else "Block",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        if (onBlockToggle == null) {
            Spacer(modifier = Modifier.height(4.dp))
            ManageWiringNote("Block wiring connects via the coordinator (blocklist store).")
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ================= 7. SETTINGS =================
        ManageSectionHeader(manageSectionTitle(ManageSection.SETTINGS))
        ManageInfoRow("Muted in room", if (isMuted) "Yes" else "No")
        ManageInfoRow("Room admin", if (isAdmin) "Yes" else "No")
        ManageInfoRow("On a seat", if (isSeated) "Yes" else "No")
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val ok = onMuteToggle?.invoke(userId) ?: false
                if (ok) {
                    onNotice(
                        if (isMuted) "${user.displayName} was unmuted (local only)."
                        else "${user.displayName} was muted (local only).",
                    )
                } else {
                    onNotice("Only the room owner or an admin can mute.")
                }
            },
            enabled = onMuteToggle != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isMuted) "Unmute" else "Mute",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        if (onMuteToggle == null) {
            Spacer(modifier = Modifier.height(4.dp))
            ManageWiringNote("Mute wiring connects via the coordinator (toggleMuteUser).")
        }
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val ok = onAdminToggle?.invoke(userId) ?: false
                if (ok) {
                    onNotice(
                        if (isAdmin) "${user.displayName} is no longer an admin (local only)."
                        else "${user.displayName} is now an admin (local only).",
                    )
                } else {
                    onNotice("Only the room owner or an admin can change admins.")
                }
            },
            enabled = onAdminToggle != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (isAdmin) "Remove admin" else "Make admin",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        if (onAdminToggle == null) {
            Spacer(modifier = Modifier.height(4.dp))
            ManageWiringNote("Admin wiring connects via the coordinator (toggleAdmin).")
        }
        Spacer(modifier = Modifier.height(20.dp))

        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }

    // ---- VIP grant confirm (no accidental grants) ----
    val vipTarget = pendingVipLevel
    if (vipTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingVipLevel = null },
            title = { Text(if (vipTarget == 0) "Remove VIP?" else "Set VIP level?") },
            text = {
                Text(
                    if (vipTarget == 0) {
                        "${user.displayName} will lose VIP (was VIP $vipLevel)."
                    } else {
                        "${user.displayName} will become VIP $vipTarget (was " +
                            "${if (vipLevel > 0) "VIP $vipLevel" else "no VIP"})."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingVipLevel = null
                        val error = store.grantVip(userId, vipTarget)
                        if (error != null) {
                            onNotice(error)
                        } else {
                            vipLevelText = ""
                            onNotice(
                                if (vipTarget == 0) {
                                    "VIP removed from ${user.displayName} (local only)."
                                } else {
                                    "${user.displayName} is now VIP $vipTarget (local only)."
                                },
                            )
                        }
                    },
                ) {
                    Text(
                        if (vipTarget == 0) "Remove VIP" else "Set VIP $vipTarget",
                        color = VybeDColors.Gold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingVipLevel = null }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // ---- ID change confirm (no accidental changes) ----
    val idTarget = pendingNewId
    if (idTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingNewId = null },
            title = { Text("Change ID number?") },
            text = {
                Text(
                    "Your ID — and your room ID — will change from $userId to $idTarget. " +
                        "This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingNewId = null
                        val ok = onChangeId?.invoke(idTarget) ?: false
                        if (ok) {
                            newIdText = ""
                            onNotice("Your ID — and your room ID — is now $idTarget (local only).")
                        } else {
                            onNotice("Only the room owner can change the ID.")
                        }
                    },
                ) {
                    Text("Change ID", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingNewId = null }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // ---- Diamond deduct confirm (no accidental cuts) ----
    val diamondTarget = pendingDiamondAmount
    if (diamondTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDiamondAmount = null },
            title = { Text("Deduct diamonds?") },
            text = {
                Text(
                    "${"%,d".format(diamondTarget)} diamonds will be deducted from " +
                        "${user.displayName} (has ${"%,d".format(diamonds)}). " +
                        "Coins are not touched.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDiamondAmount = null
                        val error = store.deductDiamonds(userId, diamondTarget.toString())
                        if (error != null) {
                            onNotice(error)
                        } else {
                            diamondText = ""
                            onNotice(
                                "Deducted ${"%,d".format(diamondTarget)} diamonds from " +
                                    "${user.displayName} (local only).",
                            )
                        }
                    },
                ) {
                    Text("Deduct", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDiamondAmount = null }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // ---- Ban confirm (no accidental bans) ----
    if (showBanConfirm) {
        AlertDialog(
            onDismissRequest = { showBanConfirm = false },
            title = { Text("Ban this user?") },
            text = {
                Text("${user.displayName} will be banned from this room and removed from their seat.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBanConfirm = false
                        val ok = onBanToggle?.invoke(userId) ?: false
                        if (ok) onNotice("${user.displayName} was banned (local only).")
                        else onNotice("Only the room owner can ban.")
                    },
                ) {
                    Text("Ban", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBanConfirm = false }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // ---- Block confirm (no accidental blocks) ----
    if (showBlockConfirm) {
        AlertDialog(
            onDismissRequest = { showBlockConfirm = false },
            title = { Text("Block this user?") },
            text = {
                Text("${user.displayName} will be blocked.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockConfirm = false
                        val ok = onBlockToggle?.invoke(userId) ?: false
                        if (ok) onNotice("${user.displayName} was blocked (local only).")
                        else onNotice("Could not block this user.")
                    },
                ) {
                    Text("Block", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockConfirm = false }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
