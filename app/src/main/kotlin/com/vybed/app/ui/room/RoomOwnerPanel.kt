package com.vybed.app.ui.room

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.normalizeOwnerId
import com.vybed.app.ui.theme.VybeDColors

/**
 * Room Owner Panel — Phase 8 follow-up (Mr. Wrong, 2026-12-08 — FINAL):
 *
 * - "User khud apne room delete hi kar sakta" — only the room owner
 *   deletes their OWN room.
 * - "Room owner panel se hi delete ho sakta hai" — delete lives ONLY
 *   in this panel: not on the room screen, not in any other panel,
 *   not in settings. A non-owner never even sees the option (the
 *   entry point in Basic Tools is owner-only, and this panel itself
 *   refuses non-owners as well).
 * - "Ban bhi ho sakta hai owner panel se" — ban lives ONLY here too:
 *   the owner bans a user from the room, a banned user cannot come
 *   back ([RoomViewModel.sitDown] refuses while banned), and unban is
 *   here as well. Ban is owner-only — never for admins (the Ban button
 *   was removed from [RoomAdminSheet] for exactly this reason).
 * - "Owner panel se ID change karne par room ID bhi wahi naya ID
 *   dikhni chahiye" (Mr. Wrong, 2026-12-08 — FINAL): room ID = owner
 *   ID, so "Change my ID" moves BOTH to the same new number at once
 *   ([RoomViewModel.changeOwnerId]) — room screen, Party "My room"
 *   and room info all show the new number, never the old one.
 *   1-digit IDs ("5", "7") are allowed — no minimum length, no
 *   maximum cap, digits only; empty, letters and all-zeros ("0") are
 *   rejected. A confirm step stops accidental changes.
 *
 * Delete has a confirm step (no accidental deletes). Everything here
 * is local-only for now: the server-side delete + ban sync when the
 * backend connects — the panel says so plainly instead of faking it.
 */
@Composable
fun RoomOwnerPanel(
    viewModel: RoomViewModel,
    userName: (String) -> String,
    onRoomDeleted: () -> Unit,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
    /**
     * Fired AFTER a successful ID change, so the caller can sync the
     * surfaces this ViewModel does not own — Party "My room"
     * (PartyViewModel.syncOwnerId) and the open-room entry in
     * HomeShell. Defaults to no-op: the existing RoomScreen call site
     * keeps compiling until the coordinator wires it.
     */
    onOwnerIdChanged: (oldId: String, newId: String) -> Unit = { _, _ -> },
    /** Opens the Treasury Dashboard (coordinator wires it to RoomSheet.TREASURY). */
    onOpenTreasury: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }
    // Declared BEFORE the non-owner early return below: remember
    // calls must run on every composition, whichever branch is taken.
    var newIdText by remember { mutableStateOf("") }
    var showIdConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Room Owner Panel",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Only the room owner can see this — delete and ban live ONLY here.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // Defense in depth: the Basic Tools entry is owner-only, but
        // the panel itself also refuses non-owners.
        if (!viewModel.isRoomOwner) {
            Text(
                text = "Only the room owner can open this panel.",
                color = VybeDColors.Danger,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
            }
            return@Column
        }

        // ---- Change my ID (owner-only) ----
        // Room ID = owner ID (Mr. Wrong, 2026-12-08 — FINAL): the new
        // number becomes BOTH my ID and the room ID at once, everywhere.
        // 1-digit IDs ("5", "7") are allowed — no minimum length, no
        // maximum cap, digits only; empty, letters and all-zeros ("0")
        // are rejected. Current ID is the internal id ([roomNumber]) —
        // never displayId / publicId / a padded form.
        Text(
            text = "Change my ID",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Current ID: ${uiState.room.roomNumber}",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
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
                    normalized == uiState.room.roomNumber ->
                        onNotice("This is already your ID.")
                    else -> showIdConfirm = true
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Save new ID", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Room ID is your ID — changing it changes the room ID too, " +
                "everywhere (room screen, Party \"My room\", room info). " +
                "Change my ID works locally for now — the server syncs it " +
                "when the backend connects.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Treasury wallet (owner-only) ----
        // Central wallet: send coins to any user ID, withdraw them
        // back, fund it from my own wallet, full history. Opens the
        // Treasury Dashboard (ID search -> open user -> Manage).
        Text(
            text = "Treasury wallet",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Send coins to any user ID, or withdraw them back. " +
                "Search a user by ID and manage everything about them.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = onOpenTreasury,
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Open Treasury", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Ban a user ----
        Text(
            text = "Ban a user",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        val bannable = uiState.seatedUserIds.filter {
            it != viewModel.myUserId && it != uiState.room.ownerUserId
        }
        if (bannable.isEmpty()) {
            Text(
                text = "No guests to ban right now.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
        } else {
            bannable.forEach { userId ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = userName(userId),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            if (viewModel.banUser(userId)) {
                                onNotice("${userName(userId)} was banned (local only).")
                            } else {
                                onNotice("Only the room owner can ban.")
                            }
                        },
                    ) {
                        Text("Ban", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // ---- Banned users (unban) ----
        Text(
            text = "Banned users",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (uiState.bannedUserIds.isEmpty()) {
            Text(
                text = "Nobody is banned from this room.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
        } else {
            uiState.bannedUserIds.forEach { userId ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = userName(userId),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(
                        onClick = {
                            if (viewModel.unbanUser(userId)) {
                                onNotice("${userName(userId)} was unbanned (local only).")
                            } else {
                                onNotice("Only the room owner can unban.")
                            }
                        },
                    ) {
                        Text("Unban", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Danger zone: delete this room ----
        Text(
            text = "Danger zone",
            color = VybeDColors.Danger,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Danger,
                contentColor = Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Delete this room", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Delete and ban work locally for now — the server syncs them when the backend connects.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
            Text("Close", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }

    // ---- Delete confirm (no accidental deletes) ----
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete this room?") },
            text = {
                Text("Your room will be deleted. This cannot be undone.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        if (viewModel.deleteRoom()) {
                            onRoomDeleted()
                        } else {
                            onNotice("Only the room owner can delete this room.")
                        }
                    },
                ) {
                    Text("Delete", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    // ---- Change-ID confirm (no accidental changes) ----
    if (showIdConfirm) {
        val pendingId = normalizeOwnerId(newIdText)
        AlertDialog(
            onDismissRequest = { showIdConfirm = false },
            title = { Text("Change your ID?") },
            text = {
                Text(
                    "Your ID — and your room ID — will change from " +
                        "${uiState.room.roomNumber} to ${pendingId ?: newIdText}. " +
                        "This cannot be undone.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showIdConfirm = false
                        val target = normalizeOwnerId(newIdText)
                        if (target == null) {
                            onNotice(
                                "Enter digits only — a 1-digit ID like 5 is fine, " +
                                    "but empty, letters and 0 are not allowed.",
                            )
                            return@TextButton
                        }
                        val oldId = uiState.room.roomNumber
                        if (viewModel.changeOwnerId(target)) {
                            newIdText = ""
                            onOwnerIdChanged(oldId, target)
                            onNotice(
                                "Your ID — and your room ID — is now $target (local only).",
                            )
                        } else {
                            onNotice("Only the room owner can change the ID.")
                        }
                    },
                ) {
                    Text("Change ID", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showIdConfirm = false }) {
                    Text("Cancel", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}
