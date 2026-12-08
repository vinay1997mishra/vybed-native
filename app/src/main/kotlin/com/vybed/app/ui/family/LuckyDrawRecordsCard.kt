package com.vybed.app.ui.family

import androidx.compose.foundation.background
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
import com.vybed.app.data.api.FamilyLuckyDrawRecordRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/**
 * Lucky Draw Records card — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/family_detail_screen.dart`
 * `_buildRecordsCard` (`:1344`): "Lucky Draw Records" section on the
 * family detail page — today's records from
 * `familyLuckyDrawRecords` (`BackendApi.kt:989`), each row an avatar,
 * a display name and `+<coins>` in gold; empty state "No lucky draw
 * records today yet."
 *
 * The audit (§5 §1) found this card MISSING in native detail; the
 * coordinator shows this card inside `FamilyDetailScreen` once it
 * loads the records. No live call is made here.
 */

/** "+<coins>" with the shared compact formatter. */
fun formatDrawRecordCoins(coins: Long): String = "+${formatCompactNumber(coins)}"

@Composable
fun LuckyDrawRecordsCard(records: List<FamilyLuckyDrawRecordRow>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Lucky Draw Records",
            color = VybeDColors.Gold,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(VybeDColors.PurpleCard)
                .padding(14.dp),
        ) {
            if (records.isEmpty()) {
                Text(
                    text = "No lucky draw records today yet.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                for (record in records) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            imageUrl = null,
                            displayName = record.displayName,
                            modifier = Modifier.size(32.dp),
                            background = Color(0xFF7E57C2),
                            textColor = Color.White,
                            fontSize = 14.sp,
                            shape = CircleShape,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = record.displayName,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = formatDrawRecordCoins(record.coins),
                            color = Color(0xFFE8A91C),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
