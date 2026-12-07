package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Rocket launch sheet — Phase 3 part B, LOCAL ONLY.
 *
 * Level progress, a "Launch rocket" button (local), and a reward
 * chest with a claim button (local claimed state). Launching adds a
 * chat event line and raises the rocket level.
 */
@Composable
fun RocketSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    // Level progress: level 1..18, progress within the level is local
    // (launches this session count toward the next level).
    val progress = (uiState.rocketLevel - 1) / 17f
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "\uD83D\uDE80 Rocket Launch",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Launch a rocket for the whole room (local only).",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Rocket level ${uiState.rocketLevel}",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { progress },
            color = VybeDColors.Gold,
            trackColor = VybeDColors.PurpleCard,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Level ${uiState.rocketLevel} of 18",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                viewModel.launchRocket()
                onNotice("Rocket launched! (local only)")
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Launch rocket", fontWeight = FontWeight.ExtraBold)
        }
        Spacer(modifier = Modifier.height(16.dp))

        // ---- Reward chest ----
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VybeDColors.PurpleCard)
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = "\uD83C\uDF81", fontSize = 40.sp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Reward chest",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (uiState.rocketChestClaimed) {
                    "Claimed — 1,000 coins (local only)"
                } else if (uiState.rocketLaunched) {
                    "A chest appeared after the launch — claim it!"
                } else {
                    "Launch a rocket to unlock the chest."
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    viewModel.claimRocketChest()
                    onNotice("Chest claimed — 1,000 coins (local only).")
                },
                enabled = uiState.rocketLaunched && !uiState.rocketChestClaimed,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text(
                    if (uiState.rocketChestClaimed) "Claimed" else "Claim chest",
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        // ---- Launch records (last 5) ----
        if (uiState.rocketRecords.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Recent launches",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(4.dp))
            uiState.rocketRecords.forEach { record ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = timeFormat.format(Date(record.timeMillis)),
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "Rocket reached level ${record.level}",
                        color = Color.White,
                        fontSize = 12.sp,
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
