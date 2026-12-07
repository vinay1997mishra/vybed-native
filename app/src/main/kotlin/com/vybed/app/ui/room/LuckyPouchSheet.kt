package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.vybed.app.ui.theme.VybeDColors

/**
 * Lucky Pouch (red pocket) sheet — Phase 3 part B, LOCAL ONLY.
 *
 * Create a pouch (total coins + slots, local), then claim it locally.
 * Nothing is really sent or cut — local state only.
 */
@Composable
fun LuckyPouchSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    var totalCoins by remember { mutableIntStateOf(10000) }
    var slots by remember { mutableIntStateOf(5) }
    val perSlot = if (uiState.pouchActive && uiState.pouchSlots > 0) {
        uiState.pouchTotalCoins / uiState.pouchSlots
    } else {
        0
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "\uD83E\uDDE7 Red Pocket (LP)",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Send a lucky red pocket to the room (local only).",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (!uiState.pouchActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Total coins",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { totalCoins = (totalCoins - 1000).coerceAtLeast(1000) }) {
                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Less", tint = Color.White)
                }
                Text(
                    text = "$totalCoins",
                    color = VybeDColors.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.width(72.dp),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { totalCoins += 1000 }) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "More", tint = Color.White)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Slots",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { slots = (slots - 1).coerceAtLeast(1) }) {
                    Icon(imageVector = Icons.Default.Remove, contentDescription = "Less", tint = Color.White)
                }
                Text(
                    text = "$slots",
                    color = VybeDColors.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.width(72.dp),
                    textAlign = TextAlign.Center,
                )
                IconButton(onClick = { slots = (slots + 1).coerceAtMost(50) }) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "More", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Each slot gets about ${totalCoins / slots} coins.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    if (viewModel.createPouch(totalCoins, slots)) {
                        onNotice("Red pocket created (local only).")
                    } else {
                        onNotice("Not enough coins for a $totalCoins red pocket.")
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Create red pocket", fontWeight = FontWeight.ExtraBold)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF5B0710))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = "\uD83E\uDDE7", fontSize = 44.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${uiState.pouchTotalCoins} coins — ${uiState.pouchSlots} slots",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (uiState.pouchClaimed) {
                        "You claimed $perSlot coins (local only)."
                    } else {
                        "Your share: about $perSlot coins."
                    },
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        viewModel.claimPouch()
                        onNotice("Red pocket claimed — $perSlot coins (local only).")
                    },
                    enabled = !uiState.pouchClaimed,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold,
                        contentColor = Color.Black,
                    ),
                ) {
                    Text(
                        if (uiState.pouchClaimed) "Claimed" else "Claim",
                        fontWeight = FontWeight.ExtraBold,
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
