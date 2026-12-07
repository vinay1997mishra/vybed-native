package com.vybed.app.ui.room

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
}
