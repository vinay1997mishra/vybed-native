package com.vybed.app.ui.room

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.components.vipFrameIsAnimated
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.me.VipData
import com.vybed.app.ui.me.FriendsStore
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.theme.VybeDColors

/**
 * Room admin sheet — Phase 3 part B, LOCAL ONLY.
 *
 * Opens when another seated user's seat is tapped: a profile popover
 * with actions. Send gift, View profile (local info only — name, UID,
 * role, mic; no invented level/follower numbers), Kick, Mute,
 * Make admin, Block — all local state only. Kick / Mute / Make admin
 * are owner-or-admin ONLY ([canManageRoom], enforced in the
 * ViewModel); a guest tapping one gets a denial notice.
 * (Ban lives ONLY in the Room Owner Panel, never here.)
 *
 * Kick opens a duration popup — 2hrs / 24hrs / 7days / Permanent
 * (VybeD parity). Permanent is a room ban: the user stays blocked
 * from THIS room until the owner removes them from the Room
 * Blacklist. Block is the GLOBAL block: it also unfollows the user
 * and removes the friend row, and syncs to the server when connected
 * ([RoomViewModel.setUserBlocked]); blocked users are unblocked from
 * Settings → Blocklist.
 */
@Composable
fun RoomAdminSheet(
    userId: String,
    userName: String,
    isOwner: Boolean,
    vipLevel: Int = 0,
    viewModel: RoomViewModel,
    onSendGift: () -> Unit,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    var showProfile by remember { mutableStateOf(false) }
    var showKickPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val isMe = userId == viewModel.myUserId
    val isMuted = userId in uiState.mutedUserIds
    val isAdmin = userId in uiState.adminUserIds
    val isBanned = userId in uiState.bannedUserIds

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        // ---- Profile header ----
        Row(verticalAlignment = Alignment.CenterVertically) {
            // GIF DP: member avatar (animated .gif when the backend
            // delivers an avatar URL); initial tile until then.
            // Profile-card animation on this ID: animated VIP frame
            // VIP5-18, still gold ring VIP1-4, plain below VIP1.
            if (vipFrameIsAnimated(vipLevel)) {
                AnimatedVipFrame(vipLevel = vipLevel, size = 68.dp) {
                    UserAvatar(
                        imageUrl = null,
                        displayName = userName,
                        modifier = Modifier.size(54.dp),
                        background = VybeDColors.PurpleFallback,
                        textColor = Color(0xFFB1A6FF),
                        fontSize = 23.sp,
                    )
                }
            } else {
                UserAvatar(
                    imageUrl = null,
                    displayName = userName,
                    modifier = Modifier.size(56.dp),
                    background = VybeDColors.PurpleFallback,
                    textColor = Color(0xFFB1A6FF),
                    fontSize = 24.sp,
                    border = if (vipLevel > 0) {
                        BorderStroke(2.dp, VybeDColors.Gold)
                    } else {
                        null
                    },
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isOwner) {
                        Text(text = "\uD83C\uDFE0 ", fontSize = 14.sp)
                    }
                    Text(
                        text = userName,
                        color = VipData.nameColourArgbForLevel(vipLevel)?.let { Color(it) }
                            ?: VipData.nameGradientArgbForLevel(vipLevel)
                                ?.firstOrNull()?.let { Color(it) }
                            ?: Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Text(
                    text = "UID: $userId",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                if (vipLevel > 0) {
                    Text(
                        text = "VIP $vipLevel · ${VipData.levelName(vipLevel)} · " +
                            VipCatalog.animalForLevel(vipLevel),
                        color = VybeDColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = when {
                        isOwner -> "Room owner"
                        isAdmin -> "Room admin"
                        isBanned -> "Banned (local)"
                        else -> "Guest"
                    },
                    color = VybeDColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (showProfile) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(12.dp),
            ) {
                Text(text = "Profile (local)", color = VybeDColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "Name: $userName", color = Color.White, fontSize = 13.sp)
                Text(text = "UID: $userId", color = Color.White, fontSize = 13.sp)
                // Only real local data is shown here: name, UID, role
                // (header) and mic state. No level / follower / fan
                // numbers — none are known locally for another user.
                Text(text = "Mic: ${if (isMuted) "muted" else "on"} (local)", color = Color.White, fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // ---- Actions ----
        if (!isMe) {
            Button(
                onClick = onSendGift,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Send gift", fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = { showProfile = !showProfile },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (showProfile) "Hide profile" else "View profile",
                color = VybeDColors.Gold,
                fontWeight = FontWeight.Bold,
            )
        }
        // Self card: "Leave seat" (Mr. Wrong, 2026-12-09 — F5; the
        // label was "Leave the microphone", Flutter self-card parity,
        // same action: [RoomViewModel.standUp] + close, which also
        // leaves the LiveKit voice room via the seat effect). Kick /
        // Mute / Block stay hidden for self (the !isMe guards below).
        // Reachable only since the F1 fix: my own tile now passes my
        // own id, so this self card actually opens on my seat tap.
        if (isMe) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    viewModel.standUp()
                    onClose()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Leave seat", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        if (!isMe && !isOwner) {
            Spacer(modifier = Modifier.height(8.dp))
            // Kick opens the duration popup (2hrs / 24hrs / 7days /
            // Permanent) instead of kicking instantly — VybeD parity.
            OutlinedButton(
                onClick = { showKickPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Kick", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        if (viewModel.toggleMuteUser(userId)) {
                            onNotice(if (isMuted) "$userName unmuted (local only)." else "$userName muted (local only).")
                        } else {
                            onNotice("Only the room owner or an admin can mute guests.")
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (isMuted) "Unmute" else "Mute",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        if (viewModel.toggleAdmin(userId)) {
                            onNotice(if (isAdmin) "$userName is no longer an admin (local only)." else "$userName is now an admin (local only).")
                        } else {
                            onNotice("Only the room owner or an admin can change admins.")
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (isAdmin) "Remove admin" else "Make admin",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            // ---- Block (Phase 8 follow-up): global blocklist, same row
            // style as Kick. Blocking also unfollows the user and
            // removes the friend row (gap a), and syncs to the server
            // when connected (gap c). Blocked users can be unblocked
            // from Settings → Blocklist.
            if (!isMe && !isOwner) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            BlocklistStore.get(context).block(userId, userName, userId)
                            FriendsStore(context).removeFriend(userId)
                            viewModel.setUserBlocked(userId, true)
                            viewModel.setUserFollowed(userId, false)
                            onNotice("$userName was blocked.")
                            onClose()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Block", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }

    // ---- Kick duration popup (VybeD parity: 2hrs / 24hrs / 7days /
    // Permanent). Permanent is a room ban — the notice says where to
    // undo it (Room Blacklist), so nobody has to guess.
    if (showKickPicker) {
        AlertDialog(
            onDismissRequest = { showKickPicker = false },
            title = { Text("Kick $userName?") },
            text = {
                Column {
                    Text(
                        text = "How long should $userName stay out of this room?",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    KickDuration.entries.forEach { duration ->
                        TextButton(
                            onClick = {
                                if (viewModel.kickUser(userId, duration)) {
                                    onNotice(
                                        if (duration == KickDuration.PERMANENT) {
                                            "$userName was permanently kicked from this room. Unblock them from the Room Blacklist to let them back in."
                                        } else {
                                            "$userName was kicked for ${duration.label}."
                                        },
                                    )
                                    showKickPicker = false
                                    onClose()
                                } else {
                                    onNotice("Only the room owner or an admin can kick guests.")
                                    showKickPicker = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = duration.label,
                                color = if (duration == KickDuration.PERMANENT) {
                                    VybeDColors.Danger
                                } else {
                                    VybeDColors.Gold
                                },
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showKickPicker = false }) {
                    Text("Cancel", color = Color.White)
                }
            },
        )
    }
}
