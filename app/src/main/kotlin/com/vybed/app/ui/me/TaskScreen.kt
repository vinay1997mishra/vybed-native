package com.vybed.app.ui.me

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.vybed.app.data.api.MineTask
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Tasks — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * `TaskScreen` (`:467`): loads `mineTasks`, shows each task with its
 * coin reward, and claims with `claimMineTask` (completed + not
 * claimed → Claim button; claimed → "Claimed"; otherwise disabled).
 * The five server tasks (`ModelsWallet.kt:696` doc): `profile_complete`
 * (100), `follow_one` (100), `enter_room` (100), `send_gift` (200),
 * `join_family` (300).
 *
 * Data arrives through [tasks]; [onClaim] hands the task id back to
 * the coordinator, which calls `BackendApi.claimMineTask` at connect
 * time. No live call is made here.
 */

/** True when the Claim button is enabled for [task]. */
fun isTaskClaimable(task: MineTask, claimingId: String?): Boolean =
    task.completed && !task.claimed && claimingId == null && task.id.isNotEmpty()

@Composable
fun TaskScreen(
    tasks: List<MineTask>,
    navGuard: NavGuard,
    onBack: () -> Unit,
    claimingId: String? = null,
    onClaim: (MineTask) -> Unit = {},
) {
    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Task", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            if (tasks.isEmpty()) {
                Text("No tasks yet.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                for (task in tasks) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title.ifBlank { "Task" },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Reward: ${task.rewardCoins} coins",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            if (task.claimed) {
                                Text(
                                    text = "Claimed",
                                    color = VybeDColors.Gold,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            } else {
                                // Local compact button: MeGoldButton is
                                // fillMaxWidth, which breaks a Row layout.
                                val claimable = isTaskClaimable(task, claimingId)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (claimable) VybeDColors.Gold else VybeDColors.PurpleMid,
                                        )
                                        .clickable(enabled = claimable) {
                                            navGuard.tryNavigate { onClaim(task) }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (claimingId == task.id) "…" else "Claim",
                                        color = if (claimable) Color.Black else VybeDColors.Muted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
