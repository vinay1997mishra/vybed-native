package com.vybed.app.ui.cp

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * CP level / intimacy / love-days display — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * CP build (`:2017-2047`): level + intimacy + love days + sending /
 * receiving progress bars against `next_level_target`. The audit (§5
 * §15) found this whole display MISSING in native `CpScreen` — this
 * screen is the new home for it. The existing `CpScreen` (request /
 * respond / disconnect / memories / heartbeat) is untouched; the
 * coordinator wires this screen from it.
 *
 * Targets come from [cpTargetForLevel]: 150M → 250M → +100M per level,
 * both directions, counters reset on level-up.
 */

@Composable
fun CpLevelScreen(
    partnerName: String,
    partnerAvatarUrl: String?,
    level: Int,
    intimacy: Long,
    levelSending: Long,
    levelReceiving: Long,
    loveDays: Int,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onOpenRules: () -> Unit = {},
    onOpenPartner: () -> Unit = {},
) {
    val target = cpTargetForLevel(level)
    val ready = cpLevelUpReady(levelSending, levelReceiving, target)

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp,
            ),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::goBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = "CP Level",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(VybeDColors.PurpleCard)
                            .clickable { navGuard.tryNavigate { onOpenRules() } }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Rules",
                            color = VybeDColors.Gold,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            item {
                // Partner card.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .clickable { navGuard.tryNavigate { onOpenPartner() } }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UserAvatar(
                        imageUrl = partnerAvatarUrl,
                        displayName = partnerName,
                        modifier = Modifier.size(56.dp),
                        background = VybeDColors.PurpleFallback,
                        textColor = Color(0xFFB1A6FF),
                        fontSize = 22.sp,
                        shape = CircleShape,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = partnerName,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "CP Lv.$level",
                            color = VybeDColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$loveDays",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(text = "love days", color = VybeDColors.Muted, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            item {
                // Intimacy.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(14.dp),
                ) {
                    Text(
                        text = "Intimacy",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$intimacy intimacy",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    CpProgressRow(
                        label = "Sent",
                        amount = levelSending,
                        target = target,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CpProgressRow(
                        label = "Received",
                        amount = levelReceiving,
                        target = target,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (ready) {
                            "Level target reached — level up!"
                        } else {
                            "Next level needs $target sent and $target received"
                        },
                        color = if (ready) VybeDColors.Gold else VybeDColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = if (ready) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
private fun CpProgressRow(label: String, amount: Long, target: Long) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$amount / $target",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { cpProgress(amount, target) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = VybeDColors.Gold,
            trackColor = VybeDColors.PurpleMid,
        )
    }
}

/**
 * CP rules — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): Flutter `_showRules`
 * (`mine_social_screens.dart:1930`): bottom sheet with the five CP
 * rules. Same text, as a full screen so the coordinator can open it
 * from [CpLevelScreen] or `CpScreen` without a sheet host.
 */
@Composable
fun CpRulesScreen(navGuard: NavGuard, onBack: () -> Unit) {
    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp,
            ),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::goBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = "CP Rules",
                        color = VybeDColors.Gold,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            items(cpRulesSections) { rule ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(14.dp),
                ) {
                    Text(
                        text = rule.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = rule.body, color = VybeDColors.Muted, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
