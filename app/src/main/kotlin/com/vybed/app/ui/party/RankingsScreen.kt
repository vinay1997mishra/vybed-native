package com.vybed.app.ui.party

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
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.room.dedupeByUserId
import com.vybed.app.ui.theme.VybeDColors

/**
 * Top Rooms ranking — Phase 3 part A (LOCAL ONLY, no backend).
 *
 * Dart reference (read-only): `ranking_screen.dart` — tabs Room / Send
 * gifts / Charm / Game with periods day / week / month, rows from the
 * server. The native app has NO backend yet, so this screen ranks the
 * SAME Party rooms ([placeholderRooms], via the list passed in) — never
 * invented rooms (Mr. Wrong, 2026-12-07). Only the Room ranking exists
 * here; the other ranking kinds come with the backend.
 *
 * Periods are local state only and reorder the SAME rooms with a fixed,
 * deterministic score per period (no server, no random):
 * - Daily: most online members first.
 * - Weekly: online x seats (a room that stays full all week ranks up).
 * - Monthly: seats first, then online (the biggest rooms rank up).
 *
 * Rank #1 / #2 / #3 get gold / silver / bronze medals. Tapping a room
 * row opens the room (same [onOpenRoom] pattern as the Party grid —
 * HomeShell guards that navigation; this screen deliberately does NOT
 * wrap it in a second NavGuard, or the nested guard would swallow it).
 * Back (header or system) returns to Party.
 */
private enum class RankingPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
}

/** Deterministic local ordering for [period] — same rooms, new order. */
private fun rankedRooms(rooms: List<RoomItem>, period: RankingPeriod): List<RoomItem> {
    // One room, one row: the same room id twice ranks once, every
    // other room stays (first occurrence wins, order kept pre-sort).
    val unique = dedupeByUserId(rooms) { it.id }
    return when (period) {
        RankingPeriod.DAILY -> unique.sortedByDescending { it.online }
        RankingPeriod.WEEKLY -> unique.sortedByDescending { it.online * it.seatCount }
        RankingPeriod.MONTHLY -> unique.sortedByDescending { it.seatCount * 100 + it.online }
    }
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
fun RankingsScreen(
    rooms: List<RoomItem>,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onOpenRoom: (RoomItem) -> Unit,
) {
    var period by remember { mutableStateOf(RankingPeriod.DAILY) }
    val ranked = remember(rooms, period) { rankedRooms(rooms, period) }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // ---- Header: back + title ----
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
                    text = "Top Rooms",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            // ---- Period tabs: Daily / Weekly / Monthly (local state) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RankingPeriod.entries.forEach { item ->
                    val selected = item == period
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                            )
                            .clickable { period = item }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (ranked.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "No rooms ranked yet.",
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
                    itemsIndexed(ranked, key = { _, room -> room.id }) { index, room ->
                        RankingRow(
                            rank = index + 1,
                            room = room,
                            onTap = { onOpenRoom(room) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RankingRow(rank: Int, room: RoomItem, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Rank medal: #1 gold, #2 silver, #3 bronze, rest muted.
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
        // GIF DP: room picture (animated .gif when the backend delivers
        // an avatar URL for the room); initial tile until then.
        UserAvatar(
            imageUrl = null,
            displayName = room.name,
            modifier = Modifier.size(48.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 20.sp,
            shape = RoundedCornerShape(12.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = room.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${room.ownerName} • ${room.seatCount} seats",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (room.vipOnlyLevel > 0) {
                Text(
                    text = "VIP ${room.vipOnlyLevel}+",
                    color = VybeDColors.Gold,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(VybeDColors.OnlineGreen, CircleShape),
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = room.online.toString(),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
