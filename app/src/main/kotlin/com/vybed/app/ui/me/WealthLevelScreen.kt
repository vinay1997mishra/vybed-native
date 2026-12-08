package com.vybed.app.ui.me

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.SocialStats
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.util.Locale

/**
 * Wealth level — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * `WealthLevelScreen` (`:217`): loads `socialStats` and shows the
 * coin level (lifetime sending) + the dollar level (lifetime
 * recharge), each with its next-level requirement.
 * - `_compact` (`:246`): 1.0B / 1.0M / 1.0K, one decimal.
 * - `_dollars` (`:253`): cents → `$x.xx`.
 * - Next level: null threshold → "Highest configured level reached".
 *
 * Data arrives through [stats]; the coordinator fills it from
 * `BackendApi.socialStats` at connect time. No live call is made here.
 */

/** Flutter `_compact` (`mine_social_screens.dart:246`): B/M/K, 1 decimal. */
fun compactWealth(value: Long): String {
    val v = value.toDouble()
    return when {
        value >= 1_000_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000_000.0)}B"
        value >= 1_000_000L -> "${String.format(Locale.US, "%.1f", v / 1_000_000.0)}M"
        value >= 1_000L -> "${String.format(Locale.US, "%.1f", v / 1_000.0)}K"
        else -> value.toString()
    }
}

/** Flutter `_dollars` (`mine_social_screens.dart:253`): cents → `$x.xx`. */
fun dollarsFromCents(cents: Long): String =
    "$${String.format(Locale.US, "%.2f", cents / 100.0)}"

@Composable
fun WealthLevelScreen(
    stats: SocialStats?,
    navGuard: NavGuard,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val wealthLevel = stats?.wealth?.level ?: 0
    val sent = stats?.lifetimeSentCoins ?: 0L
    val nextWealth = stats?.wealth?.nextThreshold
    val dollarLevel = stats?.dollarLevel?.level ?: 0
    val rechargedCents = stats?.totalRechargedUsdCents ?: 0L
    val nextDollar = stats?.dollarLevel?.nextThreshold

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Wealth level", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            WealthLevelCard(
                levelLabel = "LV.$wealthLevel",
                detail = "Lifetime sending: ${compactWealth(sent)} coins",
            )
            Spacer(modifier = Modifier.height(10.dp))
            // R4 F18: with no stats loaded at all (disconnected) the
            // next threshold is unknown — NOT "highest reached".
            // That line is only correct when stats ARE loaded and the
            // server really reports no next threshold (max level).
            WealthLevelCard(
                levelLabel = "Next level",
                detail = when {
                    stats == null -> "No wealth data yet — connect to load your progress"
                    nextWealth == null -> "Highest configured level reached"
                    else -> "${compactWealth(nextWealth)} lifetime sending coins required"
                },
            )
            Spacer(modifier = Modifier.height(10.dp))
            WealthLevelCard(
                levelLabel = "LV.$dollarLevel",
                detail = "Lifetime recharge: ${dollarsFromCents(rechargedCents)}",
            )
            Spacer(modifier = Modifier.height(10.dp))
            WealthLevelCard(
                levelLabel = "Next dollar level",
                detail = when {
                    stats == null -> "No wealth data yet — connect to load your progress"
                    nextDollar == null -> "Highest configured level reached"
                    else -> "${dollarsFromCents(nextDollar)} total recharge required"
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WealthLevelCard(levelLabel: String, detail: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleMid)
            .padding(vertical = 14.dp, horizontal = 14.dp),
    ) {
        Text(
            text = levelLabel,
            color = VybeDColors.Gold,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = detail, color = VybeDColors.Muted, fontSize = 13.sp)
    }
}
