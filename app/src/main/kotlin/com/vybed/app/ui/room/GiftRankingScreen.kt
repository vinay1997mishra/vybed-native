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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.WalletTx
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.flow.MutableStateFlow

/** One row of the local gift ranking (placeholder — backend later). */
data class GiftRankingEntry(
    val rank: Int,
    val name: String,
    val coins: Long,
)

/** Local placeholder ranking (daily). Sample data — NOT real totals. */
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
 * Gift ranking screen — LOCAL ONLY.
 *
 * A room ranking cannot be derived from [AppState.transactions]
 * alone: transactions only record MY sends, never other users'
 * totals. So the other rows stay labelled sample data, and only the
 * "You" row is real: the sum of my sent-gift coins from my local
 * transactions (negative-coins entries). Pass [appState] to light
 * the real "You" row up; with null it falls back to the placeholder
 * "You" row. Daily / Weekly / Monthly tabs are local state and show
 * the same rows (no backend splits them yet).
 *
 * NOTE: RoomScreen (owned by another agent) still calls this as
 * `GiftRankingScreen(onBack = …)` — pass `appState = appState` there
 * to enable the real "You" row.
 */
@Composable
fun GiftRankingScreen(
    onBack: () -> Unit,
    appState: AppState? = null,
) {
    var tab by remember { mutableStateOf("Daily") }

    // Real "You" total: every coin I spent (negative-coins
    // transactions are gift sends in this local build). The flow is
    // always collected (against an empty flow when appState is null)
    // so the collect call is unconditional across recompositions.
    val emptyTxs = remember { MutableStateFlow<List<WalletTx>>(emptyList()) }
    val txs by (appState?.transactions ?: emptyTxs).collectAsState()
    val mySentTotal: Long? = appState?.let {
        txs.filter { tx -> tx.coinsDelta < 0L }.sumOf { tx -> -tx.coinsDelta }
    }

    val rows: List<GiftRankingEntry> = remember(mySentTotal) {
        if (mySentTotal == null) {
            LocalGiftRanking
        } else {
            LocalGiftRanking
                .map { entry ->
                    if (entry.name == "You") entry.copy(coins = mySentTotal) else entry
                }
                .sortedByDescending { it.coins }
                // One user, one row: a duplicate name keeps its best
                // (highest-coins) row, every other user stays.
                .let { dedupeByUserId(it) { entry -> entry.name } }
                .mapIndexed { index, entry -> entry.copy(rank = index + 1) }
        }
    }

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
            }
            // ---- Daily / Weekly / Monthly tabs (local state) ----
            LazyRow(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(listOf("Daily", "Weekly", "Monthly")) { label ->
                    val selected = label == tab
                    Text(
                        text = label,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                            )
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            // ---- Month top-gifter banner (Batch 2 part 3, Flutter
            // `room_gift_ranking_screen.dart:132`) — Monthly tab only,
            // first row (gold trophy, name, sent coins).
            if (tab == "Monthly") {
                rows.firstOrNull()?.let { top ->
                    MonthTopBanner(
                        top = MonthTopGifter(
                            userId = top.name,
                            displayName = top.name,
                            publicId = "",
                            sentCoins = top.coins,
                        ),
                    )
                }
            }
            Text(
                text = "Local ranking — sample data (local only).",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            )
            if (mySentTotal != null) {
                Text(
                    text = "Your row is real: ${"%,d".format(mySentTotal)} coins sent " +
                        "(from your local transactions). Other rows are sample data.",
                    color = VybeDColors.Gold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(rows) { index, entry ->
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
                            text = "${"%,d".format(entry.coins)} coins",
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
