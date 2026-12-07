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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/** Lucky Number price choices (chips, local only). */
val LuckyPrices: List<Int> = listOf(0, 10000, 20000, 30000, 50000)

/** Lucky Number range choices (local only). */
val LuckyRanges: List<String> = listOf("1-9", "10-99", "100-999")

/**
 * Lucky Number game sheet — Phase 3 part B, LOCAL ONLY.
 *
 * Price (Free / 10k / 20k / 30k / 50k chips), range (1-9 / 10-99 /
 * 100-999), Join button, 10 seats display, Start button grey until
 * 2 join and green at 2+, local timer text. Winner is drawn locally.
 * Dart FINAL design parity — local state only, no server.
 */
@Composable
fun LuckyNumberSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val joinedCount = uiState.luckyJoinedIds.size
    val canStart = joinedCount >= 2 && !uiState.luckyStarted
    val joinedNames = uiState.luckyJoinedIds.sorted().map { id ->
        when (id) {
            viewModel.myUserId -> viewModel.myDisplayName
            else -> placeholderGuestName(id) ?: placeholderRequesterName(id) ?: "Guest"
        }
    }
    val winnerName = uiState.luckyWinnerId?.let { id ->
        when (id) {
            viewModel.myUserId -> viewModel.myDisplayName
            else -> placeholderGuestName(id) ?: placeholderRequesterName(id) ?: "Guest"
        }
    }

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
            text = "Local game — coins are not really cut (local only).",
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
                Text(
                    text = if (price == 0) "Free" else "${price / 1000}k",
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard)
                        .clickable { viewModel.setLuckyPrice(price) }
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
                Text(
                    text = range,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard)
                        .clickable { viewModel.setLuckyRange(range) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Timer + joined count ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (uiState.luckyStarted) "Game started — good luck!" else "60s to join",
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
        Spacer(modifier = Modifier.height(8.dp))

        // ---- 10 seats ----
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items((0 until 10).toList()) { index ->
                val name = joinedNames.getOrNull(index)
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
                                color = VybeDColors.Gold.copy(alpha = 0.35f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = name?.firstOrNull()?.uppercase() ?: "+",
                            color = if (name != null) Color(0xFFB1A6FF) else VybeDColors.Gold,
                            fontSize = 18.sp,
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

        // ---- Join / guest join / Start ----
        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    viewModel.luckyJoin()
                    onNotice("You joined Lucky Number (local only).")
                },
                enabled = !uiState.luckyStarted && viewModel.myUserId !in uiState.luckyJoinedIds,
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
                onClick = { viewModel.luckyGuestJoin("local-guest-1") },
                enabled = !uiState.luckyStarted && joinedCount < 10,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.PurpleCard,
                    contentColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            ) {
                Text("Guest joins", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.luckyStart()
                onNotice("Lucky Number started (local only).")
            },
            enabled = canStart,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (canStart) Color(0xFF2ECC71) else VybeDColors.PurpleLight,
                contentColor = if (canStart) Color.Black else Color.White,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (uiState.luckyStarted) "Started" else "Start (${if (joinedCount >= 2) "ready" else "need ${2 - joinedCount} more"})",
                fontWeight = FontWeight.ExtraBold,
            )
        }
        if (uiState.luckyStarted) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    viewModel.luckyDraw()
                    onNotice("Winner drawn (local only).")
                },
                enabled = uiState.luckyWinnerId == null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Draw winner", fontWeight = FontWeight.ExtraBold)
            }
        }
        if (winnerName != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "\uD83C\uDF89 Winner: $winnerName!",
                color = VybeDColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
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
