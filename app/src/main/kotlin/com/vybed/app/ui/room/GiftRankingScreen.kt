package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/** One row of the local gift ranking (placeholder — backend later). */
data class GiftRankingEntry(
    val rank: Int,
    val name: String,
    val coins: Long,
)

/** Local placeholder ranking (daily). */
val LocalGiftRanking: List<GiftRankingEntry> = listOf(
    GiftRankingEntry(1, "Ara", 128000),
    GiftRankingEntry(2, "Rio", 96000),
    GiftRankingEntry(3, "Mia", 54000),
    GiftRankingEntry(4, "Zed", 32000),
    GiftRankingEntry(5, "You", 12000),
    GiftRankingEntry(6, "Luna", 8000),
    GiftRankingEntry(7, "Kai", 5000),
    GiftRankingEntry(8, "Nova", 2500),
)

/**
 * Gift ranking screen — Phase 3 part B, LOCAL ONLY.
 *
 * Room gift ranking (daily): rank + name + coins. Shown as a
 * full-screen overlay from the room header trophy button.
 */
@Composable
fun GiftRankingScreen(
    onBack: () -> Unit,
) {
    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Gift Ranking",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Daily",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "Local ranking — real ranking comes with the backend.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(LocalGiftRanking) { index, entry ->
                    val medal = when (entry.rank) {
                        1 -> "\uD83E\uDD47"
                        2 -> "\uD83E\uDD48"
                        3 -> "\uD83E\uDD49"
                        else -> ""
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (entry.name == "You") VybeDColors.Gold.copy(alpha = 0.2f)
                                else VybeDColors.PurpleCard,
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$medal ${entry.rank}",
                            color = if (index < 3) VybeDColors.Gold else Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(56.dp),
                        )
                        Text(
                            text = entry.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${entry.coins} coins",
                            color = VybeDColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
