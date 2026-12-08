package com.vybed.app.ui.rankings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.RankingRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.util.Locale

/**
 * Global ranking tabs — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/ranking_screen.dart` (315 lines).
 * The existing native `ui/party/RankingsScreen.kt` covers the Room tab
 * only (audit §4 row 172: "Send/Charm/Game tabs missing"). This screen
 * adds the three user tabs:
 * - Tabs (`:23`): Room / Send gifts / Charm / Game; kinds
 *   `room` / `send` / `charm` / `game`.
 * - Periods (`:25`): day / week / month — labels Daily / Weekly /
 *   "Monthly list".
 * - `_load` (`:39`): `globalRanking(kind, period)` — rows arrive
 *   through [rows] here; the coordinator calls
 *   `BackendApi.globalRanking` at connect time. No live call here.
 * - `_compact` (`:77`): B/M/K, one decimal.
 * - `_openRow` (`:77`): room rows open the room; user rows open the
 *   public profile — EXCEPT anonymous rows (VIP11+ "Anonymous on
 *   Ranking" / VIP18 "Anonymous Everywhere"), which must NOT open the
 *   real profile ([canOpenRankingRow]).
 * - Score label per kind: Room points / Sending / Charm points /
 *   Game points.
 */

/** Ranking kinds — Flutter `_kinds` (`ranking_screen.dart:23`). */
enum class GlobalRankingKind(val kind: String, val label: String) {
    ROOM("room", "Room"),
    SEND("send", "Send gifts"),
    CHARM("charm", "Charm"),
    GAME("game", "Game"),
}

/** Ranking periods — Flutter `_periods` (`ranking_screen.dart:25`). */
enum class GlobalRankingPeriod(val period: String, val label: String) {
    DAY("day", "Daily"),
    WEEK("week", "Weekly"),
    MONTH("month", "Monthly list"),
}

/** Flutter `_compact` (`ranking_screen.dart:77`): B/M/K, one decimal. */
fun compactRankingScore(value: Long): String {
    val v = value.toDouble()
    return when {
        value >= 1_000_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000_000.0)}B"
        value >= 1_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000.0)}M"
        value >= 1_000L -> "${String.format(Locale.US, "%.1f", v / 1_000.0)}K"
        else -> value.toString()
    }
}

/** Trailing score label under the compact score — Flutter row builder. */
fun rankingScoreLabel(kind: GlobalRankingKind): String = when (kind) {
    GlobalRankingKind.ROOM -> "Room points"
    GlobalRankingKind.SEND -> "Sending"
    GlobalRankingKind.CHARM -> "Charm points"
    GlobalRankingKind.GAME -> "Game points"
}

/**
 * Flutter `_openRow` (`ranking_screen.dart:77`): a room row opens
 * when it has a room id; a user row opens only when it has a user id
 * AND is not anonymous (VIP11+/VIP18).
 */
fun canOpenRankingRow(row: RankingRow, kind: GlobalRankingKind): Boolean =
    if (kind == GlobalRankingKind.ROOM) {
        !row.roomId.isNullOrBlank()
    } else {
        !row.userId.isNullOrBlank() && !row.isAnonymous
    }

private val RankGold = Color(0xFFFFD54A)
private val RankSilver = Color(0xFFC0C0C0)
private val RankBronze = Color(0xFFCD7F32)

private fun medalColor(rank: Int): Color = when (rank) {
    1 -> RankGold
    2 -> RankSilver
    3 -> RankBronze
    else -> VybeDColors.Muted
}

@Composable
fun GlobalRankingsScreen(
    rows: List<RankingRow>,
    navGuard: NavGuard,
    onBack: () -> Unit,
    initialKind: GlobalRankingKind = GlobalRankingKind.SEND,
    onKindChanged: (GlobalRankingKind) -> Unit = {},
    onPeriodChanged: (GlobalRankingPeriod) -> Unit = {},
    onOpenRoom: (String) -> Unit = {},
    onOpenUser: (String) -> Unit = {},
) {
    var kind by remember { mutableStateOf(initialKind) }
    var period by remember { mutableStateOf(GlobalRankingPeriod.DAY) }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::goBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Ranking",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            // Kind tabs: Room / Send gifts / Charm / Game.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                GlobalRankingKind.entries.forEach { item ->
                    val selected = item == kind
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                            )
                            .clickable {
                                if (kind != item) {
                                    kind = item
                                    onKindChanged(item)
                                }
                            }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // Period row: Daily / Weekly / Monthly list.
            Row(modifier = Modifier.fillMaxWidth()) {
                GlobalRankingPeriod.entries.forEach { item ->
                    val selected = item == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                if (period != item) {
                                    period = item
                                    onPeriodChanged(item)
                                }
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            color = if (selected) VybeDColors.Gold else VybeDColors.Muted,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Black else FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))

            if (rows.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "No ranking data yet",
                        color = VybeDColors.Muted,
                        fontSize = 14.sp,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(rows, key = { index, row ->
                        row.roomId ?: row.userId ?: "row-$index"
                    }) { index, row ->
                        GlobalRankingRow(
                            rank = index + 1,
                            row = row,
                            kind = kind,
                            onTap = {
                                if (!canOpenRankingRow(row, kind)) return@GlobalRankingRow
                                navGuard.tryNavigate {
                                    if (kind == GlobalRankingKind.ROOM) {
                                        onOpenRoom(row.roomId ?: "")
                                    } else {
                                        onOpenUser(row.userId ?: "")
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlobalRankingRow(
    rank: Int,
    row: RankingRow,
    kind: GlobalRankingKind,
    onTap: () -> Unit,
) {
    val isRoom = kind == GlobalRankingKind.ROOM
    val title = if (isRoom) {
        row.roomName?.ifBlank { "Room" } ?: "Room"
    } else {
        row.displayName?.ifBlank { "User" } ?: "User"
    }
    val subtitle = if (isRoom) {
        "ID ${row.displayId ?: row.roomId ?: ""} • ${row.online} online"
    } else {
        "ID ${row.publicId ?: ""}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(medalColor(rank).copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "#$rank",
                color = medalColor(rank),
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        UserAvatar(
            imageUrl = null,
            displayName = title,
            modifier = Modifier.size(44.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 18.sp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = compactRankingScore(row.score),
                color = VybeDColors.Gold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = rankingScoreLabel(kind),
                color = VybeDColors.Muted,
                fontSize = 9.sp,
            )
        }
    }
}
