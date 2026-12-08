package com.vybed.app.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Medal of Honor — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * Dart parity (`medal_gallery_screen.dart`): VIP medals 1-18 + rocket
 * medals 1-18, with the Flutter tier names.
 * - VIP medal N is owned when AppState.vipLevel >= N; otherwise locked.
 * - Rocket medal N is owned when the local ID level >= N; otherwise locked.
 * - Tap any medal for its detail (name, tier, owned/locked, how to earn).
 * No backend.
 *
 * Phase 7 fix: rocket medals were 1-12 — Flutter has rocket medals
 * 1-18 (`rocket-medal-lvNN.png`, lv01-lv18), so this now lists 1-18.
 */
@Composable
fun MedalScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val vipLevel by appState.vipLevel.collectAsState()
    var detail by remember { mutableStateOf<MedalDetail?>(null) }

    val open = detail
    if (open != null) {
        MedalDetailScreen(detail = open, navGuard = navGuard, onBack = { detail = null })
        return
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Medal of Honor", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            MeSectionLabel("VIP medals")
            Spacer(modifier = Modifier.height(8.dp))
            MeLocalNote("Owned when your VIP level reaches the medal level.")
            Spacer(modifier = Modifier.height(8.dp))
            for (level in 1..VipData.MAX_LEVEL) {
                val owned = vipLevel >= level
                MedalRow(
                    title = "VIP $level — ${VipData.levelName(level)}",
                    subtitle = "VIP medal",
                    owned = owned,
                    onClick = {
                        navGuard.tryNavigate {
                            detail = MedalDetail(
                                title = "VIP $level medal",
                                tier = VipData.levelName(level),
                                owned = owned,
                                howTo = "Reach VIP $level.",
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()

            MeSectionLabel("Rocket medals")
            Spacer(modifier = Modifier.height(8.dp))
            MeLocalNote("Owned when your ID level reaches the medal level (local ID level LV.2).")
            Spacer(modifier = Modifier.height(8.dp))
            for (level in 1..VipData.MAX_LEVEL) {
                val owned = MeLocalStore.DEFAULT_ID_LEVEL >= level
                MedalRow(
                    title = "Rocket $level — ${VipData.rocketTier(level)}",
                    subtitle = "Rocket medal",
                    owned = owned,
                    onClick = {
                        navGuard.tryNavigate {
                            detail = MedalDetail(
                                title = "Rocket $level medal",
                                tier = VipData.rocketTier(level),
                                owned = owned,
                                howTo = "Reach ID level $level.",
                            )
                        }
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private data class MedalDetail(
    val title: String,
    val tier: String,
    val owned: Boolean,
    val howTo: String,
)

@Composable
private fun MedalRow(title: String, subtitle: String, owned: Boolean, onClick: () -> Unit) {
    MeRow(
        title = title,
        subtitle = subtitle,
        trailing = if (owned) "Owned" else "Locked",
        onClick = onClick,
    )
}

@Composable
private fun MedalDetailScreen(detail: MedalDetail, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Medal", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(if (detail.owned) VybeDColors.Gold else VybeDColors.PurpleMid)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "🏅",
                    fontSize = 44.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                detail.title,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                detail.tier,
                color = VybeDColors.Gold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            MeSpacer()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Column {
                    Text(
                        if (detail.owned) "Owned" else "Locked",
                        color = if (detail.owned) VybeDColors.Gold else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        if (detail.owned) "This medal is yours." else detail.howTo,
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
