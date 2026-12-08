package com.vybed.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/**
 * Notification sheet — Flutter parity (`home_shell.dart`
 * `_showHomeNotifications`, line 1503).
 *
 * - Modal bottom sheet, 62% of screen height, transparent sheet
 *   background with a drag handle, gold bell icon + 'Notifications'
 *   title (w900 gold).
 * - Rows: mail icon, name, preview (max 2 lines, ellipsis), unread
 *   badge. Rows stay compact — Mr. Wrong's rule (2026-12-06):
 *   notification bar chhota hi hoga, kam words.
 * - Empty state: 'No notifications yet'.
 * - Tap a row: [onRowTap] — the caller marks the row read, closes
 *   the sheet and opens the Message tab. Back press, scrim tap and
 *   swipe-down all funnel through [onDismiss] (ModalBottomSheet's
 *   single `onDismissRequest`), so the NavGuard overlay lock is
 *   always released on the same path.
 *
 * Pure UI: no store, no prefs, no backend — the caller passes the
 * rows in, which keeps this directly testable (empty list, list,
 * row tap) without a device.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSheet(
    notifications: List<NotificationItem>,
    onDismiss: () -> Unit,
    onRowTap: (NotificationItem) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(VybeDColors.PurpleMid)
                .padding(bottom = 16.dp),
        ) {
            // Header: gold bell + 'Notifications' (w900 gold), Dart parity.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    tint = VybeDColors.Gold,
                    modifier = Modifier.size(26.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Notifications",
                    color = VybeDColors.Gold,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            if (notifications.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No notifications yet",
                        color = VybeDColors.Muted,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp),
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(notifications, key = { it.id }) { item ->
                        NotificationRow(
                            item = item,
                            onTap = { onRowTap(item) },
                        )
                    }
                }
            }
        }
    }
}

/** One compact notification row: mail icon, name, preview, unread badge. */
@Composable
private fun NotificationRow(
    item: NotificationItem,
    onTap: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("notification_${item.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleCard),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (item.kind == NotificationKind.SYSTEM) {
                    Icons.Default.Verified
                } else {
                    Icons.Default.Mail
                },
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = item.time,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = item.preview,
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.unread > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.Gold),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (item.unread > 9) "9+" else item.unread.toString(),
                    color = VybeDColors.DarkText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
