package com.vybed.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlin.math.roundToInt

/**
 * Minimized-room bubble — Phase 3, LOCAL ONLY. Mirrors the Dart
 * `MinimizedRoomBubble`: when a room is minimized (header "—" button),
 * the room keeps running (local state only, no backend yet) and this
 * floating bubble stays on screen over the shell.
 *
 * Batch 2 part 4: the bubble is a DRAGGABLE CIRCLE (Dart parity —
 * the room floats as a circular bubble the user can drag anywhere):
 * the room's GIF DP in a gold-ringed circle, an online dot, and a
 * small X badge to leave. Drag with one finger; tap the circle to
 * resume the room; tap the X to leave it for good.
 */
@Composable
fun MinimizedRoomBubble(
    room: RoomItem,
    onResume: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Drag offset from the shell-placed position (BottomEnd).
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .offset { IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt()) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleMid)
                .border(2.dp, VybeDColors.Gold, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        dragOffset += dragAmount
                    }
                }
                .clickable(onClick = onResume),
            contentAlignment = Alignment.Center,
        ) {
            // GIF DP: room picture inside the bubble (animated .gif when
            // the backend delivers an avatar URL for the room); the
            // online dot below stays on the outer Box.
            UserAvatar(
                imageUrl = null,
                displayName = room.name,
                modifier = Modifier.size(64.dp),
                background = Color.Transparent,
                textColor = Color(0xFFB1A6FF),
                fontSize = 24.sp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.OnlineGreen)
                    .border(1.5.dp, VybeDColors.PurpleMid, CircleShape),
            )
        }
        // Leave X badge, top-right of the circle.
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .clip(CircleShape)
                .background(VybeDColors.Danger)
                .clickable(onClick = onLeave),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Leave room",
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
