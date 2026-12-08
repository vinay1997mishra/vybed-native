package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * Rocket level page — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `RocketRoomPage`
 * (`screens/rocket_room_screen.dart:34`) — header (room name, ID,
 * online count), total row (trophy + lifetime total, tap → gift
 * ranking), seats row (first 8 mic seats), middle row (18-level
 * ladder, rocket centre with countdown, vertical progress bar),
 * top-3 row (gold/silver/bronze rings + rank badge), bottom panel
 * (per-rank reward cards + pool claim), help + records dialogs.
 *
 * Level + progress run on the DAILY total (Flutter: the rocket
 * returns to level 1 on the new day); the lifetime total is only
 * the display total. The countdown ticks to local midnight. The
 * per-rank rewards are DISPLAY ONLY (Flutter
 * `rocket_top_rewards.dart`: VIP days + launch coins are shown, never
 * granted — only the Rocket medal is granted). The pool claim wires
 * to the existing local chest ([RoomViewModel.claimRocketChest],
 * fixed 1,000 coins); the server pool amounts come from the
 * rocket-reward status endpoint at connect-time.
 *
 * The compact rocket sheet ([RocketSheet]) stays as-is — this page
 * is the full level page the audit found missing (§7 row:
 * "`RocketRoomPage` (full level page…) → `RocketSheet` only").
 */

/** One ranking row for the top-3 (server shape, local values). */
data class RocketRankingRow(
    val userId: String,
    val displayName: String,
    val sentCoins: Long,
    val avatarUrl: String? = null,
)

/** Default top-3: the local placeholder ranking. */
fun defaultRocketRanking(): List<RocketRankingRow> =
    LocalGiftRanking.take(3).map {
        RocketRankingRow(userId = it.name, displayName = it.name, sentCoins = it.coins)
    }

@Composable
fun RocketLevelScreen(
    viewModel: RoomViewModel,
    roomName: String,
    roomNumber: String,
    onlineCount: Int = 0,
    dailyTotal: Long = 0L,
    lifetimeTotal: Long = 0L,
    ranking: List<RocketRankingRow> = defaultRocketRanking(),
    seatMembers: List<Recipient> = emptyList(),
    onBack: () -> Unit,
    onOpenGiftRanking: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val progress = calculateRocketProgress(dailyTotal)
    val currentLevel = rocketLevelForTotal(dailyTotal)
    val rewards = rocketTopRewardsForLevel(currentLevel) ?: emptyList()
    var showHelp by remember { mutableStateOf(false) }
    var showRecords by remember { mutableStateOf(false) }

    // Countdown to local midnight (rocket resets daily) — 1s ticker.
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }
    val countdownText = formatCountdown(millisUntilMidnight(nowMs))

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF05081F),
                            Color(0xFF0A1030),
                            Color(0xFF05081F),
                        ),
                    ),
                )
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // ---- Header ----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 8.dp, end = 12.dp, top = 6.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "VybeD • $roomName",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "ID $roomNumber",
                        color = Color(0xFFB9C8F3),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = compactCoinCount(onlineCount.toLong()),
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            // ---- Total row (tap → gift ranking) ----
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp)
                    .clickable { onOpenGiftRanking() },
            ) {
                Text(text = "\uD83C\uDFC6", fontSize = 22.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = compactCoinCount(lifetimeTotal),
                    color = Color(0xFFFFB11B),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "room gifts",
                    color = Color(0xFFB9C8F3),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Level $currentLevel of $ROCKET_LEVEL_COUNT",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            // ---- Seats row (first 8) ----
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            ) {
                for (index in 0 until 8) {
                    val member = seatMembers.getOrNull(index)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        UserAvatar(
                            imageUrl = null,
                            displayName = member?.displayName,
                            modifier = Modifier.size(52.dp),
                            background = Color(0xFF1B2340),
                            textColor = Color(0xFFB9C8F3),
                            fontSize = 16.sp,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = member?.displayName ?: "Empty",
                            color = if (member == null) Color(0xFF56627E) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // ---- Middle row: ladder + rocket centre + progress bar ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            ) {
                // Ladder (18 → 1, current highlighted, done = cyan).
                Column(modifier = Modifier.width(104.dp)) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = null,
                        tint = Color(0xFF50D8FF),
                        modifier = Modifier.size(26.dp),
                    )
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items((ROCKET_LEVEL_COUNT downTo 1).toList()) { level ->
                            val done = level <= progress.completed
                            val isCurrent = level == currentLevel
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (isCurrent) Color(0xFF173E8F)
                                        else Color(0xFF071B4D),
                                    )
                                    .border(
                                        width = if (isCurrent) 2.dp else 1.dp,
                                        color = when {
                                            isCurrent -> Color(0xFFFFB11B)
                                            done -> Color(0xFF50D8FF)
                                            else -> Color(0xFF56627E)
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                    )
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                            ) {
                                Text(text = "\uD83D\uDE80", fontSize = 26.sp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Lv.$level",
                                    color = when {
                                        isCurrent -> Color(0xFFFFB11B)
                                        done -> Color(0xFF50D8FF)
                                        else -> Color.White
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color(0xFF50D8FF),
                        modifier = Modifier.size(26.dp),
                    )
                }
                // Rocket centre: glow + rocket + countdown to midnight.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(210.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x665D3BFF),
                                        Color(0x225D3BFF),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    ) {
                        Text(text = "\uD83D\uDE80", fontSize = 110.sp)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = countdownText,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF0B2564))
                            .border(1.dp, Color(0xFF50D8FF), RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "resets at midnight",
                        color = Color(0xFFB9C8F3),
                        fontSize = 11.sp,
                    )
                }
                // Vertical progress bar + percent.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(34.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(14.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF1B2340))
                            .border(1.dp, Color(0xFF50D8FF), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(280.dp * progress.percent.toFloat())
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color(0xFF1768D2),
                                            Color(0xFF50D8FF),
                                        ),
                                    ),
                                ),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0B2564))
                            .border(1.dp, Color(0xFF50D8FF), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${(progress.percent * 100).toInt()}%",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
            Text(
                text = "${compactCoinCount(progress.currentProgress)} / " +
                    "${compactCoinCount(progress.currentTarget)} to Lv.${(currentLevel + 1).coerceAtMost(ROCKET_LEVEL_COUNT)}",
                color = Color(0xFFB9C8F3),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))

            // ---- Top-3 row + Records button ----
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.weight(1f),
                ) {
                    for (index in 0 until 3) {
                        val rank = index + 1
                        val row = ranking.getOrNull(index)
                        val ringColor = when (rank) {
                            1 -> Color(0xFFFFB11B)
                            2 -> Color(0xFFC0C8D8)
                            else -> Color(0xFFCD7F32)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(contentAlignment = Alignment.BottomCenter) {
                                UserAvatar(
                                    imageUrl = row?.avatarUrl,
                                    displayName = row?.displayName,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .border(3.dp, ringColor, CircleShape),
                                    background = VybeDColors.PurpleDeep,
                                    textColor = VybeDColors.Gold,
                                    fontSize = 18.sp,
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(ringColor),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "$rank",
                                        color = Color.Black,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = compactCoinCount(row?.sentCoins ?: 0L),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = row?.displayName ?: "—",
                                color = Color(0xFFB9C8F3),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(onClick = { showRecords = true }) {
                    Text("Records", color = Color.White)
                }
            }

            // ---- Bottom panel: per-rank reward cards + pool claim ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .border(1.dp, VybeDColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Level $currentLevel rewards",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { showHelp = true }) {
                        Text("How it works", color = VybeDColors.Gold)
                    }
                }
                Text(
                    text = "Top 1/2/3 also get a Rocket medal (permanent). VIP days + launch coins are display only — they are never granted.",
                    color = VybeDColors.Muted,
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                rewards.forEach { reward ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(
                                    when (reward.rank) {
                                        1 -> Color(0xFFFFB11B)
                                        2 -> Color(0xFFC0C8D8)
                                        else -> Color(0xFFCD7F32)
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${reward.rank}",
                                color = Color.Black,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Top ${reward.rank} — VIP ${reward.vipLevel} for ${reward.vipDays} days",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${formatLakh(reward.launchCoins)} launch coins + Rocket medal",
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        viewModel.claimRocketChest()
                    },
                    enabled = uiState.rocketLaunched && !uiState.rocketChestClaimed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold,
                        contentColor = Color.Black,
                        disabledContainerColor = VybeDColors.PurpleCard,
                        disabledContentColor = VybeDColors.Muted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = when {
                            uiState.rocketChestClaimed -> "Reward claimed"
                            !uiState.rocketLaunched -> "Launch a rocket first to claim"
                            else -> "Claim reward pool (1,000 coins, local only)"
                        },
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }

    // ---- Help dialog (Flutter `_showHelp`, exact text) ----
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("How Rocket rewards work", color = Color.White) },
            text = {
                Text(
                    text = "Room gifts add up to the Rocket target. When a level is reached, the rocket launches.\n\n" +
                        "Top 1, Top 2 and Top 3 gifters get a Rocket medal — it stays permanently.\n\n" +
                        "Everyone else in the room who entered early enough gets random coins only. No frames are given to anyone.\n\n" +
                        "Entry order counts: the earliest room entrants claim first.",
                    color = Color(0xFFB9C8F3),
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelp = false }) {
                    Text("Got it", color = Color.White)
                }
            },
        )
    }

    // ---- Records dialog (Flutter `_showRecords`: 18 levels, Reached/Pending) ----
    if (showRecords) {
        AlertDialog(
            onDismissRequest = { showRecords = false },
            title = { Text("Rocket records", color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    itemsIndexed(ROCKET_STAGE_TARGETS) { index, target ->
                        val level = index + 1
                        val reached = level <= progress.completed
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (reached) Color(0xFFFFB11B) else Color(0xFF24304F),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "$level",
                                    color = if (reached) Color.Black else Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Lv.$level — ${compactCoinCount(target)} coins",
                                color = Color.White,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (reached) "Reached" else "Pending",
                                color = if (reached) Color(0xFF62FFD1) else Color(0xFFB9C8F3),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRecords = false }) {
                    Text("Close", color = Color.White)
                }
            },
        )
    }
}
