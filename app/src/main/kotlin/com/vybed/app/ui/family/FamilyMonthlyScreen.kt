package com.vybed.app.ui.family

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
import androidx.compose.runtime.LaunchedEffect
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
import com.vybed.app.data.api.FamilyMonthlyRankingRow
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Family monthly ranking — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/family_monthly_ranking_screen.dart`
 * (Charm Star / Wealth Star / Active star tabs, countdown UTC+3 to the
 * end of the month, top-3 winged shields, rank rows). The existing
 * native `FamilyManageScreens.kt:635` screen has a single points list
 * (audit §5 §4); this screen adds what it lacks:
 * - `_kind` Charm/Wealth (+ Active) + `_selectKind` (`:37,112`).
 * - `_updateCountdown` / `_countdownText` (`:66,77`): month-end UTC+3,
 *   1s timer, "07 Day 03:20:49" — [monthRemainingMillis] +
 *   [formatMonthCountdown] in `FamilyFormat.kt`.
 * - `_valueText` (`:120`): Active shows minutes as "22.17k" (2-decimal
 *   k); Charm/Wealth show "1.23M" / "4.56K" (2 decimals).
 * - `_load` (`:88`): `familyMonthlyRanking` — rows arrive through
 *   [members]; the coordinator calls the API at connect time. The
 *   Worker normalises any other kind to `charm`.
 *
 * No live call is made here.
 */

/** Monthly kinds — Flutter `_kinds` (`family_monthly_ranking_screen.dart:37`). */
enum class FamilyMonthlyKind(val kind: String, val label: String) {
    CHARM("charm", "Charm Star"),
    WEALTH("wealth", "Wealth Star"),
    ACTIVE("active", "Active star"),
}

/**
 * Flutter `_valueText` (`:120`): Active = minutes in "22.17k";
 * Charm/Wealth = 2-decimal M/K.
 */
fun monthlyValueText(kind: FamilyMonthlyKind, value: Long): String {
    val v = value.toDouble()
    return if (kind == FamilyMonthlyKind.ACTIVE) {
        if (value >= 1_000L) "${String.format(Locale.US, "%.2f", v / 1_000.0)}k" else "$value"
    } else {
        when {
            value >= 1_000_000L -> "${String.format(Locale.US, "%.2f", v / 1_000_000.0)}M"
            value >= 1_000L -> "${String.format(Locale.US, "%.2f", v / 1_000.0)}K"
            else -> "$value"
        }
    }
}

@Composable
fun FamilyMonthlyScreen(
    members: List<FamilyMonthlyRankingRow>,
    navGuard: NavGuard,
    onBack: () -> Unit,
    initialKind: FamilyMonthlyKind = FamilyMonthlyKind.CHARM,
    onKindChanged: (FamilyMonthlyKind) -> Unit = {},
    onOpenMember: (FamilyMonthlyRankingRow) -> Unit = {},
) {
    var kind by remember { mutableStateOf(initialKind) }
    var remaining by remember { mutableStateOf(monthRemainingMillis(System.currentTimeMillis())) }

    // 1s countdown tick — Flutter `_countdownTimer` (`:66`).
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            remaining = monthRemainingMillis(System.currentTimeMillis())
        }
    }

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
                    text = "Monthly Ranking",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            // Countdown to month end (UTC+3).
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatMonthCountdown(remaining),
                    color = VybeDColors.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            // Kind tabs: Charm Star / Wealth Star / Active star.
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FamilyMonthlyKind.entries.forEach { item ->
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
            Spacer(modifier = Modifier.height(12.dp))

            if (members.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No ranking yet this month.", color = VybeDColors.Muted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(members, key = { _, row -> row.userId }) { index, row ->
                        FamilyMonthlyRow(
                            rank = row.rank.takeIf { it > 0 } ?: (index + 1),
                            row = row,
                            kind = kind,
                            onTap = { navGuard.tryNavigate { onOpenMember(row) } },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyMonthlyRow(
    rank: Int,
    row: FamilyMonthlyRankingRow,
    kind: FamilyMonthlyKind,
    onTap: () -> Unit,
) {
    val name = row.displayName.ifBlank { "Member" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "#$rank",
            color = VybeDColors.Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.width(40.dp),
        )
        UserAvatar(
            imageUrl = null,
            displayName = name,
            modifier = Modifier.size(44.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 18.sp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (row.role.isNotBlank()) {
                Text(text = row.role, color = VybeDColors.Muted, fontSize = 12.sp)
            }
        }
        Text(
            text = monthlyValueText(kind, row.value),
            color = VybeDColors.Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
        )
    }
}
