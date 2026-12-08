package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.message.DmMessage
import com.vybed.app.ui.theme.VybeDColors

/**
 * Treasury Dashboard — Owner Panel entry point (Mr. Wrong,
 * 2026-12-08 — FINAL, "jaise VybeD me hai, waise hi").
 *
 * Flow: Dashboard -> ID search -> open the user -> Manage button.
 * - Treasury balance card on top.
 * - ID search box: type an internal ID (digits only, no padding;
 *   1-digit IDs work) and the user opens live as you type. The
 *   search runs over the local directory ([treasuryDirectory]):
 *   users with a local wallet balance, users in history,
 *   remembered names, plus [knownUsers] passed in by the caller
 *   (room members, once the coordinator wires them). The backend
 *   search arrives when the backend connects.
 * - The opened user card shows DP (placeholder initial), name,
 *   internal ID and wallet balance, with a **Manage** button.
 * - Manage opens the full Manage screen ([TreasuryManageScreen])
 *   for that user — profile, wallet, gifts, rooms, messages,
 *   bans/blocks, settings — with that user's history; back returns
 *   here. Until the coordinator wires the room data, the Manage
 *   screen opens with the local Treasury facts (name, wallet,
 *   history) and honest empty states for the rest.
 * - Below the search, the full Treasury history (all users,
 *   newest first).
 * - A user nobody local knows is "User not found" — a plain
 *   message, never a blank error.
 *
 * Standalone sheet content (same shape as [RoomOwnerPanel]): the
 * coordinator wraps it in the sheet/dialog, wires the Owner Panel
 * entry (owner-only), and passes room members as [knownUsers] plus
 * the room state (ban/mute/admin/seat status, DM messages, visited
 * rooms) into the Manage screen.
 * Local-only — the server syncs everything when the backend
 * connects.
 */
@Composable
fun TreasuryDashboard(
    store: TreasuryStore,
    knownUsers: List<TreasuryUser> = emptyList(),
    userName: (String) -> String = { TREASURY_UNKNOWN_NAME },
    /** The owner's own internal ID — the Manage screen shows ID change only for self. */
    myUserId: String? = null,
    /** The room the owner is in now (Manage screen "Rooms" section). */
    currentRoom: ManagedRoomVisit? = null,
    /** Room status lookups for the Manage screen (coordinator wires them from RoomViewModel). */
    isBanned: (String) -> Boolean = { false },
    isBlocked: (String) -> Boolean = { false },
    isMuted: (String) -> Boolean = { false },
    isAdmin: (String) -> Boolean = { false },
    isSeated: (String) -> Boolean = { false },
    /** Manage actions — null = button disabled with a wiring note (never faked). */
    onBanToggle: ((String) -> Boolean)? = null,
    onBlockToggle: ((String) -> Boolean)? = null,
    onMuteToggle: ((String) -> Boolean)? = null,
    onAdminToggle: ((String) -> Boolean)? = null,
    /** Self only: RoomViewModel.changeOwnerId (true = changed). */
    onChangeId: ((String) -> Boolean)? = null,
    /** The owner's own wallet balance (for the fund row). */
    myWalletBalance: Long = 0L,
    /** Fund the Treasury from the owner's wallet — amount text in, error text out (null = ok). */
    onFundTreasury: ((String) -> String?)? = null,
    /**
     * DM history for a managed user, by (userId, displayName).
     * Coordinator wires it from MessageStore — local placeholder
     * conversations are keyed by NAME (seed ids are "dm_<name>"),
     * so the lookup is by display name for now; at backend connect
     * this becomes a userId lookup (server conversations carry the
     * user id). Empty when the user has no local DM thread.
     */
    dmMessagesFor: (userId: String, displayName: String) -> List<DmMessage> = { _, _ -> emptyList() },
    /** Seen line for a managed user ("Seen 18:32" / "Delivered …" / "Sent …"), or null. */
    dmSeenTextFor: (userId: String, displayName: String) -> String? = { _, _ -> null },
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val giftHistory = remember { GiftHistoryStore.get(context) }
    val state by store.state.collectAsState()
    var query by remember { mutableStateOf("") }
    var fundText by remember { mutableStateOf("") }
    // The user under management, if any — Manage swaps this
    // dashboard for the full Manage screen of that user.
    var managingUserId by remember { mutableStateOf<String?>(null) }

    val managingId = managingUserId
    if (managingId != null) {
        TreasuryManageScreen(
            store = store,
            giftHistory = giftHistory,
            user = ManagedUserInfo(
                userId = managingId,
                displayName = userName(managingId),
                roomName = currentRoom?.roomName,
                isSelf = myUserId != null && managingId == myUserId,
            ),
            currentRoom = currentRoom,
            dmMessages = dmMessagesFor(managingId, userName(managingId)),
            dmSeenText = dmSeenTextFor(managingId, userName(managingId)),
            isBanned = isBanned(managingId),
            isBlocked = isBlocked(managingId),
            isMuted = isMuted(managingId),
            isAdmin = isAdmin(managingId),
            isSeated = isSeated(managingId),
            onBanToggle = onBanToggle,
            onBlockToggle = onBlockToggle,
            onMuteToggle = onMuteToggle,
            onAdminToggle = onAdminToggle,
            onChangeId = onChangeId,
            onNotice = onNotice,
            onClose = { managingUserId = null },
        )
        return
    }

    // Live search: the result updates as the owner types.
    val directory = treasuryDirectory(state, knownUsers)
    val searchedId = validateTreasuryUserId(query)
    val foundUser = if (query.isBlank()) null else findTreasuryUser(query, directory)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Treasury",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Your central wallet — send coins to any user ID, or withdraw them back.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // ---- Treasury balance card ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VybeDColors.PurpleCard)
                .padding(16.dp),
        ) {
            Column {
                Text(
                    text = "Treasury balance",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                Text(
                    text = "🪙 ${"%,d".format(state.treasuryBalance)}",
                    color = VybeDColors.Gold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Local only — the server funds and syncs the Treasury when the backend connects.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Fund the Treasury from my own wallet ----
        // The Treasury starts at 0 — without this, SEND could never
        // work locally. Coins move from my wallet into the Treasury
        // (recorded in history as FUND); the caller cuts my wallet
        // first and refunds if the fund fails.
        Text(
            text = "My wallet: ${"%,d".format(myWalletBalance)} coins",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = fundText,
                onValueChange = { fundText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Add coins") },
                placeholder = { Text("e.g. 100000") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val fund = onFundTreasury
                    if (fund == null) {
                        onNotice("Treasury funding is not wired yet.")
                        return@Button
                    }
                    val error = fund(fundText)
                    if (error == null) {
                        fundText = ""
                        onNotice("Treasury funded (local only).")
                    } else {
                        onNotice(error)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Add", fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- ID search ----
        Text(
            text = "Find a user by ID",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it.filter { ch -> ch.isDigit() } },
            label = { Text("User ID (digits only)") },
            placeholder = { Text("e.g. 5") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Search,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        when {
            query.isBlank() -> {
                Text(
                    text = "Search by user ID to open a wallet and manage it.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            }
            searchedId == null -> {
                // Digits-only field, so this is the all-zeros case.
                Text(
                    text = "Enter a valid ID — digits only, 0 is not an ID.",
                    color = VybeDColors.Danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            foundUser != null -> {
                // ---- Opened user card + Manage ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(
                        imageUrl = null,
                        displayName = userName(foundUser.userId),
                        modifier = Modifier.size(44.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userName(foundUser.userId),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "ID ${foundUser.userId}",
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                        Text(
                            text = "Wallet: ${"%,d".format(treasuryUserBalance(state, foundUser.userId))} coins",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { managingUserId = foundUser.userId },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VybeDColors.Gold,
                            contentColor = Color.Black,
                        ),
                    ) {
                        Text("Manage", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            else -> {
                Text(
                    text = "User not found for ID \"$searchedId\".",
                    color = VybeDColors.Danger,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "A user appears here after a Treasury move, or when " +
                        "the backend search connects. Check the ID and try again.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Full Treasury history (all users, newest first) ----
        Text(
            text = "Treasury history",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (state.history.isEmpty()) {
            Text(
                text = "No Treasury activity yet.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
        } else {
            state.history.forEach { record ->
                TreasuryHistoryRow(record = record, userName = userName)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
