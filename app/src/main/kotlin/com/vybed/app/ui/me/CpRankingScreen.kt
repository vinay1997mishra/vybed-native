package com.vybed.app.ui.me

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * CP Ranking screen — Phase 8 follow-up (Social gaps).
 *
 * Flutter parity (`screens/mine_social_screens.dart`, CpRankingScreen):
 * two tabs — "CP Ranking" (rank #, "A ❤️ B", "Lv.N • Intimacy M") and
 * "CP Square" (cards with "A ❤️ B", "CP Lv.N • Love Days D",
 * "Total intimacy M"). The rows come from `GET /api/cp/ranking`, so
 * until the backend connects this shows its empty state — nothing is
 * seeded, nothing is faked. [sortCpRanking] + [loveDays] carry the
 * ordering and the love-days math, unit-tested in [CpStateTest].
 */
@Composable
fun CpRankingScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    var tab by remember { mutableStateOf(0) }
    val entries: List<CpRankingEntry> = remember { emptyList() }
    val nowMillis = System.currentTimeMillis()

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "CP",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                TabButton(
                    text = "CP Ranking",
                    selected = tab == 0,
                    onClick = { navGuard.tryNavigate { tab = 0 } },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                TabButton(
                    text = "CP Square",
                    selected = tab == 1,
                    onClick = { navGuard.tryNavigate { tab = 1 } },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No CP rankings yet — rankings come from the server after the backend connects.",
                        color = VybeDColors.Muted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
            } else if (tab == 0) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(sortCpRanking(entries, nowMillis), key = { _, e -> e.userA + "|" + e.userB }) { index, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(VybeDColors.Gold),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = Color.Black,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.userA} ❤️ ${entry.userB}",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Lv.${entry.level} • Intimacy ${entry.intimacy}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    itemsIndexed(sortCpRanking(entries, nowMillis), key = { _, e -> e.userA + "|" + e.userB }) { _, entry ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 14.dp, horizontal = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = VybeDColors.Gold,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.height(7.dp))
                            Text(
                                text = "${entry.userA}  ❤️  ${entry.userB}",
                                color = VybeDColors.Gold,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Black,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "CP Lv.${entry.level} • Love Days ${loveDays(entry.activatedAtMillis, nowMillis)}",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Total intimacy ${entry.intimacy}",
                                color = VybeDColors.Cream,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TabButton(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (selected) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = modifier,
        ) {
            Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            modifier = modifier,
        ) {
            Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
