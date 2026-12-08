package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.games.luckySplit
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Lucky Number price choices (chips, local only).
 *
 * Settled FINAL design (ModelsGames.kt `LuckyGameState` doc + Worker):
 * Free / 10,000 / 200,000 (2lc) / 300,000 (3lc) / 500,000 (5lc).
 */
val LuckyPrices: List<Int> = listOf(0, 10000, 200000, 300000, 500000)

/** Lucky Number range choices (local only). */
val LuckyRanges: List<String> = listOf("1-9", "10-99", "100-999")

/**
 * Lucky Number game sheet — Phase 6, FINAL design, LOCAL ONLY.
 *
 * - Only the room owner/admin starts (local rooms: the local user
 *   acts as owner — see [RoomViewModel.isLuckyStarter]).
 * - Price Free / 10k / 200k (2lc) / 300k (3lc) / 500k (5lc) + Range 1-9 / 10-99 /
 *   100-999 + Participate AUTO 10 (fills the seats to 10 at once).
 * - One floating semi-transparent panel, sent once, with 10 small
 *   seats; users join themselves and get their number at join time.
 * - Wallet checked BEFORE join and re-checked at start; 60s to
 *   join; Start GRAY until 2 join and GREEN at 2+.
 * - Coins cut immediately AFTER start — never on Agree/join.
 * - Draw 120s, highest number wins, tie re-draws; winner gets 90%
 *   of the pot, room owner 5%, company 5%.
 */
@Composable
fun LuckyNumberSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val joinedCount = uiState.luckyJoinedIds.size
    val canStart = joinedCount >= 2 && uiState.luckyPhase == LuckyPhase.JOINING
    val isStarter = viewModel.isLuckyStarter
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Panel sent: the 60s join window starts once per game — when the
    // sheet opens on a fresh game (phase IDLE, no window run yet) and
    // after "Play again" / "New game" resets it. A fizzled game (60s
    // up with <2 joined) stays IDLE with its error until the user
    // starts a new game — it must NOT auto-reopen.
    LaunchedEffect(uiState.luckyPhase, uiState.luckyJoinEndsAt) {
        if (uiState.luckyPhase == LuckyPhase.IDLE && uiState.luckyJoinEndsAt == 0L) {
            viewModel.luckyPanelOpened()
        }
    }
    // 1s ticker: join-window close + 120s draw.
    LaunchedEffect(uiState.luckyPhase) {
        while (uiState.luckyPhase == LuckyPhase.JOINING || uiState.luckyPhase == LuckyPhase.DRAWING) {
            delay(1000)
            nowMillis = System.currentTimeMillis()
            viewModel.luckyTick(nowMillis)
        }
    }

    val joinSecondsLeft = if (uiState.luckyPhase == LuckyPhase.JOINING && uiState.luckyJoinOpen) {
        ((uiState.luckyJoinEndsAt - nowMillis) / 1000).coerceAtLeast(0).toInt()
    } else {
        0
    }
    val drawSecondsLeft = if (uiState.luckyPhase == LuckyPhase.DRAWING) {
        ((uiState.luckyDrawEndsAt - nowMillis) / 1000).coerceAtLeast(0).toInt()
    } else {
        0
    }
    val payout = uiState.luckyPayout
    val winnerName = payout?.winnerId?.let { viewModel.luckyPlayerName(it) }
    val split = luckySplit(uiState.luckyPot)
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "777 Lucky Number",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local game — coins cut only after Start, never on join.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Price ----
        Text(text = "Price", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LuckyPrices.forEach { price ->
                val isSelected = price == uiState.luckyPrice
                val enabled = uiState.luckyPhase == LuckyPhase.IDLE
                Text(
                    text = if (price == 0) "Free" else "${price / 1000}k",
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold
                            else if (enabled) VybeDColors.PurpleCard
                            else VybeDColors.PurpleMid,
                        )
                        .clickable(enabled = enabled) { viewModel.setLuckyPrice(price) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Range ----
        Text(text = "Number range", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LuckyRanges.forEach { range ->
                val isSelected = range == uiState.luckyRange
                val enabled = uiState.luckyPhase == LuckyPhase.IDLE
                Text(
                    text = range,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold
                            else if (enabled) VybeDColors.PurpleCard
                            else VybeDColors.PurpleMid,
                        )
                        .clickable(enabled = enabled) { viewModel.setLuckyRange(range) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Timer + joined count + pot ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when (uiState.luckyPhase) {
                    LuckyPhase.IDLE -> "Panel sent — tap Join to open the game."
                    LuckyPhase.JOINING -> if (uiState.luckyJoinOpen) {
                        "$joinSecondsLeft s left to join"
                    } else {
                        "Joining closed — owner can start."
                    }
                    LuckyPhase.DRAWING -> "Drawing… ${drawSecondsLeft}s left"
                    LuckyPhase.DONE -> "Game finished."
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$joinedCount / 10 joined",
                color = VybeDColors.Gold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.luckyPhase == LuckyPhase.DRAWING || uiState.luckyPhase == LuckyPhase.DONE) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pot ${uiState.luckyPot} — winner ${split.winner} • owner ${split.roomOwner} • company ${split.company}",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        if (uiState.luckyError != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = uiState.luckyError!!,
                color = Color(0xFFFF8A80),
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        // ---- 10 seats (small, with each player's number) ----
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items((0 until 10).toList()) { index ->
                val id = uiState.luckyJoinedIds.sorted().getOrNull(index)
                val name = id?.let { viewModel.luckyPlayerName(it) }
                val number = id?.let { uiState.luckyNumbers[it] }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (name != null) VybeDColors.PurpleFallback else VybeDColors.PurpleCard,
                            )
                            .border(
                                width = 1.dp,
                                color = if (id == payout?.winnerId) {
                                    VybeDColors.Gold
                                } else {
                                    VybeDColors.Gold.copy(alpha = 0.35f)
                                },
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = number?.toString() ?: name?.firstOrNull()?.uppercase() ?: "+",
                            color = if (name != null) Color(0xFFB1A6FF) else VybeDColors.Gold,
                            fontSize = if (number != null) 15.sp else 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = name ?: "Empty",
                        color = VybeDColors.Muted,
                        fontSize = 9.sp,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Join / Participate AUTO 10 ----
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    if (viewModel.luckyJoin()) {
                        onNotice("You joined Lucky Number (local only).")
                    }
                },
                enabled = uiState.luckyPhase == LuckyPhase.JOINING && uiState.luckyJoinOpen &&
                    viewModel.myUserId !in uiState.luckyJoinedIds,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text("Join", fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.size(8.dp))
            Button(
                onClick = { viewModel.luckyAutoFill() },
                enabled = uiState.luckyPhase == LuckyPhase.JOINING && uiState.luckyJoinOpen &&
                    joinedCount < 10,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.PurpleCard,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text("Participate AUTO 10", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))

        // ---- Start: GRAY until 2 join, GREEN at 2+; owner/admin only ----
        Button(
            onClick = {
                if (viewModel.luckyStart()) {
                    onNotice("Lucky Number started — coins cut now (local only).")
                }
            },
            enabled = canStart && isStarter,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (canStart && isStarter) Color(0xFF2ECC71) else VybeDColors.PurpleLight,
                contentColor = if (canStart && isStarter) Color.Black else Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = when {
                    uiState.luckyPhase == LuckyPhase.DRAWING -> "Drawing… ${drawSecondsLeft}s"
                    uiState.luckyPhase == LuckyPhase.DONE -> "Finished"
                    !isStarter -> "Start (owner/admin only)"
                    joinedCount < 2 -> "Start (need ${2 - joinedCount} more)"
                    else -> "Start"
                },
                fontWeight = FontWeight.ExtraBold,
            )
        }
        if (uiState.luckyPhase == LuckyPhase.IDLE) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.luckyReset() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("New game", fontWeight = FontWeight.ExtraBold)
            }
        }
        if (uiState.luckyPhase == LuckyPhase.DRAWING) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.luckyDrawNow() },
                enabled = isStarter,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Draw now", fontWeight = FontWeight.ExtraBold)
            }
        }
        if (payout != null && winnerName != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "\uD83C\uDF89 Winner: $winnerName — ${payout.winnerAmount} coins!",
                color = VybeDColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = "Pot ${uiState.luckyPot} — winner 90% (${payout.winnerAmount}), " +
                    "room owner 5% (${payout.ownerAmount}), company 5% (${payout.companyAmount})",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { viewModel.luckyReset() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.PurpleCard,
                    contentColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Play again", fontWeight = FontWeight.Bold)
            }
        }
        if (uiState.luckyRecords.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = "Recent games", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            uiState.luckyRecords.forEach { record ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = timeFormat.format(Date(record.timeMillis)),
                        color = VybeDColors.Muted, fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${record.winnerName} won ${record.winnerAmount} (pot ${record.pot})",
                        color = Color.White, fontSize = 12.sp,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}
