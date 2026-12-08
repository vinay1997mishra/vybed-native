package com.vybed.app.ui.rankings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.vybed.app.data.api.RankingRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Room ranking month-top banner — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/room_gift_ranking_screen.dart`
 * `_monthTopBanner` (`:132`): shown only when the period is `month`
 * and there is at least one row — the first row is the month's top
 * gifter. Gold border, avatar, name, "ID …", "Top Gifter of the
 * Month", compact sent total + "Sending".
 *
 * The native `ui/room/GiftRankingScreen.kt` has no banner (audit §4
 * row 182); the coordinator shows this banner above it when
 * [monthTopRankingRow] returns a row. No live call is made here.
 */

/**
 * The month-top row: the first row, only when [period] is `month`
 * (Flutter build: `final monthTop = _period == 'month' && _rows.isNotEmpty ? _rows.first : null`).
 */
fun monthTopRankingRow(rows: List<RankingRow>, period: String): RankingRow? =
    if (period == "month" && rows.isNotEmpty()) rows.first() else null

@Composable
fun RoomMonthTopBanner(top: RankingRow) {
    val name = top.displayName?.ifBlank { "User" } ?: "User"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE60A0804))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = null,
            displayName = name,
            modifier = Modifier.size(56.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 22.sp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = VybeDColors.Gold,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "ID ${top.publicId ?: ""}",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Top Gifter of the Month",
                color = VybeDColors.Gold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = compactRankingScore(top.score),
                color = VybeDColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
            )
            Text(text = "Sending", color = VybeDColors.Muted, fontSize = 9.sp)
        }
    }
}
