package com.vybed.app.ui.me

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.ProfileTrendRow
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Profile trends — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * `TrendsScreen` (`:16`): loads `profileTrends`, posts with
 * `addProfileTrend` through a "New Trend" dialog (max 500 chars,
 * newest first), each row shows the text + `dd/MM/yyyy HH:mm` time.
 *
 * Data arrives through [trends]; [onPost] hands the new text back to
 * the coordinator, which calls `BackendApi.addProfileTrend` at
 * connect time. No live call is made here.
 */

/** Max trend length — Flutter `_post` dialog (`mine_social_screens.dart:56`). */
const val TREND_MAX_CHARS: Int = 500

/** True when [text] can be posted: non-blank and within 500 chars. */
fun isValidTrendText(text: String): Boolean {
    val trimmed = text.trim()
    return trimmed.isNotEmpty() && trimmed.length <= TREND_MAX_CHARS
}

/** Flutter `_time` (`mine_social_screens.dart:36`): `dd/MM/yyyy HH:mm`. */
fun formatTrendTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return ""
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(epochMillis))
}

@Composable
fun TrendsScreen(
    trends: List<ProfileTrendRow>,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onPost: (String) -> Unit = {},
) {
    var composerOpen by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }

    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Trends", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable { composerOpen = true }
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Share something on your profile…",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(text = "New", color = VybeDColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (trends.isEmpty()) {
                Text(
                    "No Trends yet.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                for (row in trends) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 12.dp, horizontal = 14.dp),
                    ) {
                        Text(text = row.text, color = Color.White, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        val createdAt = row.createdAt?.toLongOrNull() ?: 0L
                        Text(
                            text = formatTrendTime(createdAt),
                            color = VybeDColors.Muted,
                            fontSize = 10.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (composerOpen) {
            AlertDialog(
                onDismissRequest = { composerOpen = false },
                title = { Text("New Trend", color = Color.White) },
                text = {
                    MeTextField(
                        value = draft,
                        onValueChange = { if (it.length <= TREND_MAX_CHARS) draft = it },
                        placeholder = "Share something on your profile…",
                        singleLine = false,
                        minLines = 5,
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = isValidTrendText(draft),
                        onClick = {
                            val text = draft.trim()
                            composerOpen = false
                            draft = ""
                            navGuard.tryNavigate { onPost(text) }
                        },
                    ) {
                        Text("Post", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { composerOpen = false }) {
                        Text("Cancel", color = Color.White)
                    }
                },
                containerColor = VybeDColors.PurpleMid,
            )
        }
    }
}
