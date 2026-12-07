package com.vybed.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Minimized-room bubble — Phase 3, LOCAL ONLY. Mirrors the Dart
 * `MinimizedRoomBubble`: when a room is minimized (header "—" button),
 * the room keeps running (local state only, no backend yet) and this
 * floating bubble stays on screen over the shell:
 *
 * - Tap the bubble = resume the room (re-opens the full room screen).
 * - Tap the X = leave the room for good (bubble goes away).
 *
 * The bubble shows the room's initial-letter tile, name and online
 * count, with a gold ring — the room is alive behind it.
 */
@Composable
fun MinimizedRoomBubble(
    room: RoomItem,
    onResume: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(28.dp))
            .background(VybeDColors.PurpleMid)
            .border(2.dp, VybeDColors.Gold, RoundedCornerShape(28.dp))
            .clickable(onClick = onResume)
            .padding(start = 6.dp, top = 6.dp, end = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleFallback),
            contentAlignment = Alignment.Center,
        ) {
            // GIF DP: room picture inside the bubble (animated .gif when
            // the backend delivers an avatar URL for the room); the
            // online dot below stays on the outer Box.
            UserAvatar(
                imageUrl = null,
                displayName = room.name,
                modifier = Modifier.size(44.dp),
                background = Color.Transparent,
                textColor = Color(0xFFB1A6FF),
                fontSize = 20.sp,
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.OnlineGreen)
                    .border(1.5.dp, VybeDColors.PurpleMid, CircleShape),
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = room.name,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(110.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = VybeDColors.Gold,
                    modifier = Modifier.size(12.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${room.online} online • Tap to return",
                    color = VybeDColors.Muted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Box(
            modifier = Modifier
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
