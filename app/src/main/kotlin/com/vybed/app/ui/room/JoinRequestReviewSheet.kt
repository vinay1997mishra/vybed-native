package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Join-request review UI — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `_ReviewApplicationTab`
 * (`screens/room_screen.dart:16217`, inside the Membership Center
 * sheet) — loads the room's join requests, shows each requester's DP
 * + name + user id, and an Approve / Reject pair per row. Loading
 * shows a spinner; an empty list shows "No user application yet".
 * The resolve call is `resolveJoinRequest` (`BackendApi.kt:358` —
 * the endpoint exists, this UI never calls it yet: the room is
 * local-only until connect-time).
 *
 * This sheet keeps the review state locally: tapping Approve/Reject
 * marks the row resolved (label shown, buttons gone) and calls
 * [onResolve] — the connect-time seam where the API call goes. A
 * resolved row stays visible with its outcome (never silently
 * dropped), so the owner can see what they decided.
 */

/** Approve / reject, with the API value Flutter sends. */
enum class JoinRequestAction(val apiValue: String) {
    APPROVE("approve"),
    REJECT("reject"),
}

/** One pending join request (server shape, local values). */
data class RoomJoinRequest(
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
)

/** Removes the resolved request from the pending list (unknown id → unchanged). */
fun applyJoinRequestResolution(
    pending: List<RoomJoinRequest>,
    userId: String,
    @Suppress("UNUSED_PARAMETER") action: JoinRequestAction,
): List<RoomJoinRequest> = pending.filter { it.userId != userId }

/** Records one resolution (re-resolving overwrites the earlier outcome). */
fun recordJoinRequestResolution(
    resolved: Map<String, JoinRequestAction>,
    userId: String,
    action: JoinRequestAction,
): Map<String, JoinRequestAction> = resolved + (userId to action)

@Composable
fun JoinRequestReviewSheet(
    requests: List<RoomJoinRequest>,
    loading: Boolean = false,
    onRefresh: () -> Unit = {},
    onResolve: (RoomJoinRequest, JoinRequestAction) -> Unit = { _, _ -> },
    onClose: () -> Unit,
) {
    // Resolved outcomes, by user id — local state until connect-time.
    var resolved by remember { mutableStateOf<Map<String, JoinRequestAction>>(emptyMap()) }
    val pending = remember(requests, resolved) {
        requests.filter { it.userId !in resolved }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Join requests",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${pending.size} pending",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Refresh",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onRefresh() }.padding(6.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local only — approvals apply on this device until the server connects.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (loading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = VybeDColors.Gold)
            }
            return@Column
        }

        if (requests.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Default.Home,
                    contentDescription = null,
                    tint = VybeDColors.Muted,
                    modifier = Modifier.size(48.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No user application yet",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                )
            }
            return@Column
        }

        LazyColumn(modifier = Modifier.fillMaxWidth().height(320.dp)) {
            items(requests) { request ->
                val outcome = resolved[request.userId]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    UserAvatar(
                        imageUrl = request.avatarUrl,
                        displayName = request.displayName,
                        modifier = Modifier.size(40.dp),
                        background = VybeDColors.PurpleDeep,
                        textColor = VybeDColors.Gold,
                        fontSize = 16.sp,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.displayName,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = request.userId,
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    when (outcome) {
                        JoinRequestAction.APPROVE -> Text(
                            text = "Approved",
                            color = VybeDColors.OnlineGreen,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        JoinRequestAction.REJECT -> Text(
                            text = "Rejected",
                            color = VybeDColors.Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        null -> Row {
                            TextButton(
                                onClick = {
                                    resolved = recordJoinRequestResolution(
                                        resolved, request.userId, JoinRequestAction.REJECT,
                                    )
                                    onResolve(request, JoinRequestAction.REJECT)
                                },
                            ) {
                                Text("Reject", color = VybeDColors.Muted)
                            }
                            Button(
                                onClick = {
                                    resolved = recordJoinRequestResolution(
                                        resolved, request.userId, JoinRequestAction.APPROVE,
                                    )
                                    onResolve(request, JoinRequestAction.APPROVE)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VybeDColors.Gold,
                                    contentColor = Color.Black,
                                ),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text("Approve", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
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
}
