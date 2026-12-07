package com.vybed.app.ui.party

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.family.placeholderFamilies
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Top Families — Phase 3 part A (LOCAL ONLY, no backend).
 *
 * Dart reference (read-only): `home_shell.dart` loads the top families
 * by EXP from the server (`familyList`, already ordered) for the Top
 * Family pill. The native app has NO backend yet, so this screen shows
 * LOCAL PLACEHOLDER families (name, level, members) — clearly marked
 * as such; the real list comes with the backend (Phase 7).
 *
 * Top 1/2/3 stand on a podium at the top (gold / silver / bronze),
 * the rest of the list follows below. Tapping a family opens its detail
 * (Phase 4 Family) via [onFamilyClick]; pass null to keep rows
 * display-only.
 */
data class FamilyRankItem(
    val name: String,
    val level: Int,
    val members: Int,
)

/** Local placeholder families, ordered by level (highest first). */
fun placeholderFamilyRanks(): List<FamilyRankItem> =
    placeholderFamilies().map { FamilyRankItem(it.name, it.level, it.memberCount) }

private val PodiumGold = Color(0xFFFFD54A)
private val PodiumSilver = Color(0xFFC0C0C0)
private val PodiumBronze = Color(0xFFCD7F32)

private fun podiumColor(rank: Int): Color = when (rank) {
    1 -> PodiumGold
    2 -> PodiumSilver
    3 -> PodiumBronze
    else -> VybeDColors.Muted
}

@Composable
fun TopFamiliesScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    onFamilyClick: ((FamilyRankItem) -> Unit)? = null,
) {
    val families = placeholderFamilyRanks()
    val topThree = families.take(3)
    val rest = families.drop(3)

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
                    text = "Top Families",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 12.dp, end = 12.dp, bottom = 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // ---- Podium: Top 1 / 2 / 3 ----
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(vertical = 18.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        // Podium order: #2 left, #1 centre (tallest), #3 right.
                        if (topThree.size > 1) {
                            PodiumPlace(
                                family = topThree[1],
                                rank = 2,
                                onClick = onFamilyClick?.let { click ->
                                    { click(topThree[1]) }
                                },
                            )
                        }
                        if (topThree.isNotEmpty()) {
                            PodiumPlace(
                                family = topThree[0],
                                rank = 1,
                                onClick = onFamilyClick?.let { click ->
                                    { click(topThree[0]) }
                                },
                            )
                        }
                        if (topThree.size > 2) {
                            PodiumPlace(
                                family = topThree[2],
                                rank = 3,
                                onClick = onFamilyClick?.let { click ->
                                    { click(topThree[2]) }
                                },
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "Family rankings",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            "Local placeholder data",
                            color = VybeDColors.Muted,
                            fontSize = 11.sp,
                        )
                    }
                }

                // ---- The rest of the list: ranks 4+ ----
                itemsIndexed(rest, key = { _, family -> family.name }) { index, family ->
                    FamilyRankRow(
                        rank = index + 4,
                        family = family,
                        onClick = onFamilyClick?.let { click -> { click(family) } },
                    )
                }
            }
        }
    }
}

@Composable
fun PodiumPlace(family: FamilyRankItem, rank: Int, onClick: (() -> Unit)? = null) {
    val color = podiumColor(rank)
    val tileSize = if (rank == 1) 64.dp else 52.dp
    Column(
        modifier = Modifier
            .width(96.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "#$rank",
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .size(tileSize)
                .clip(CircleShape)
                .background(VybeDColors.PurpleFallback),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = family.name.firstOrNull()?.uppercase() ?: "?",
                color = Color(0xFFB1A6FF),
                fontSize = if (rank == 1) 26.sp else 22.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = family.name,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Lv. ${family.level}",
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${family.members} members",
            color = VybeDColors.Muted,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun FamilyRankRow(rank: Int, family: FamilyRankItem, onClick: (() -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                },
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(VybeDColors.Gold.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "#$rank",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(VybeDColors.PurpleFallback),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = family.name.firstOrNull()?.uppercase() ?: "?",
                color = Color(0xFFB1A6FF),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = family.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${family.members} members",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Lv. ${family.level}",
            color = VybeDColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
