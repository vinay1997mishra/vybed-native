package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/**
 * Seat management sheet — Phase 3 part B, LOCAL ONLY.
 *
 * Seat requests (approve / decline), seat invites, and seat locks
 * (tap a seat number to lock / unlock it). All local state via the
 * ViewModel — nothing is sent anywhere.
 */
@Composable
fun SeatManageSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
    /** Called with the requester id when a seat request is approved (room entry effect). */
    onUserSeated: ((String) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Seat",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "Requests, invites and locks — local only.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }

        // ---- Seat requests ----
        item {
            Text(text = "Seat requests", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            if (uiState.seatRequests.isEmpty()) {
                Text(text = "No pending requests.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                // One requester, one row: the same id twice (e.g. a
                // re-sent request) renders once, nobody is dropped.
                dedupeUserIds(uiState.seatRequests).forEach { requesterId ->
                    val name = placeholderRequesterName(requesterId) ?: requesterId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$name wants a seat",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                viewModel.approveSeatRequest(requesterId)
                                onUserSeated?.invoke(requesterId)
                                onNotice("$name got a seat (local only).")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VybeDColors.Gold,
                                contentColor = Color.Black,
                            ),
                        ) {
                            Text("Approve", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                viewModel.declineSeatRequest(requesterId)
                                onNotice("$name's request declined (local only).")
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VybeDColors.PurpleLight,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text("Decline", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }

        // ---- Seat invites ----
        item {
            Text(text = "Invite to a seat", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("local-guest-3" to "Mia", "local-guest-4" to "Zed").forEach { (id, name) ->
                    val invited = id in uiState.seatInvites
                    Button(
                        onClick = {
                            viewModel.inviteToSeat(id)
                            if (!invited) onNotice("$name invited to a seat (local only).")
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (invited) VybeDColors.Gold else VybeDColors.PurpleCard,
                            contentColor = if (invited) Color.Black else Color.White,
                        ),
                    ) {
                        Text(
                            text = if (invited) "Invited: $name" else "Invite $name",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        // ---- Seat locks ----
        item {
            Text(text = "Lock seats", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Tap a seat number to lock or unlock it. Locked seats cannot be taken.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Rows of 6 (not a nested lazy grid — this sheet already scrolls).
            (0 until uiState.seatCount).chunked(6).forEach { rowSeats ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    rowSeats.forEach { index ->
                        val locked = index in uiState.lockedSeats
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (locked) VybeDColors.Danger.copy(alpha = 0.25f)
                                    else VybeDColors.PurpleCard,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (locked) VybeDColors.Danger
                                    else VybeDColors.Gold.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .clickable { viewModel.toggleSeatLock(index) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = if (locked) "Locked" else "Open",
                                tint = if (locked) VybeDColors.Danger else VybeDColors.Muted,
                                modifier = Modifier.padding(bottom = 2.dp),
                            )
                            Text(
                                text = "${index + 1}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    // Pad a short last row so seats stay the same width.
                    repeat((6 - rowSeats.size).coerceAtLeast(0)) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        item {
            Text(
                text = "Done",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { onClose() }
                    .padding(6.dp),
            )
        }
    }
}
