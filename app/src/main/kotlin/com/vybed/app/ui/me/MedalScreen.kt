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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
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
 * Dart parity (`medal_gallery_screen.dart`): the full 15-tab gallery
 * — VIP 1–18, Rocket 1–18, Wealth 1–18, Fan Club 1–18, six
 * achievement series (Active Star / Wealth Medal / Live Stream /
 * Live Star / Top Gifter / Fan Power, 10 each), Family 1–10,
 * Charm 1–18, Noble 1–10, Room Top 3, Event (1).
 * - VIP medal N is owned when AppState.vipLevel >= N; otherwise locked.
 * - Rocket medal N is owned when the local ID level >= N; otherwise locked.
 * - Every other series shows Locked locally: their ownership lives on
 *   the server (Batch 3 owns the medal numbers/tiers) — the tiles
 *   still show, with how to earn them, and never fake ownership.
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
    // Batch 2 part 4: the 15 gallery tabs (Flutter `_tabs` order).
    var tabIndex by remember { mutableStateOf(0) }
    val tab = MEDAL_GALLERY_TABS[tabIndex]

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
            Spacer(modifier = Modifier.height(12.dp))

            // Tab row — horizontally scrollable, Flutter order.
            LazyRow {
                items(MEDAL_GALLERY_TABS.size) { index ->
                    val galleryTab = MEDAL_GALLERY_TABS[index]
                    FilterChip(
                        selected = index == tabIndex,
                        onClick = { tabIndex = index },
                        label = { Text(galleryTab.label) },
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            MeLocalNote(
                when (tab.series) {
                    MedalSeries.VIP -> "Owned when your VIP level reaches the medal level."
                    MedalSeries.ROCKET -> "Owned when your ID level reaches the medal level (local ID level LV.2)."
                    else -> "Ownership for this series lives on the server — shown as Locked locally."
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            for (level in 1..tab.count) {
                val owned = medalOwned(tab, level, vipLevel, MeLocalStore.DEFAULT_ID_LEVEL)
                MedalRow(
                    title = medalTileTitle(tab, level),
                    subtitle = medalTileSubtitle(tab, level),
                    owned = owned,
                    onClick = {
                        navGuard.tryNavigate {
                            detail = MedalDetail(
                                title = medalTileTitle(tab, level),
                                tier = medalTileSubtitle(tab, level),
                                owned = owned,
                                howTo = medalHowTo(tab, level),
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

// ---------------------------------------------------------------------------
// Medal tiers — pure data + functions ONLY (Batch 3). Port of Flutter
// `vip/vip_visual_assets.dart` `kMedalTypeLevels` /
// `kAchievementMedalSlugs` / `medalTypeKeyForLevel` (Worker
// `medal_types_catalog.js`). The screen above stays local-only
// (VIP 1–18 + Rocket 1–18); these tables are the full medal series
// the gallery uses: Wealth / Fan Club / Achievement / Family /
// Charm / Noble / Room / Event. PK medals and Verified badges were
// REMOVED by Mr. Wrong — they are NOT here.
// ---------------------------------------------------------------------------

/** Level counts per medal series. */
val MEDAL_TYPE_LEVELS: Map<String, Int> = mapOf(
    "wealth" to 18,
    "fanclub" to 18,
    "achievement" to 10,
    "family" to 10,
    "charm" to 18,
    "noble" to 10,
    "room" to 3,
    "event" to 1,
)

/** The 6 achievement medals: (slug, display name), Lv.1–10 each. */
val ACHIEVEMENT_MEDALS: List<Pair<String, String>> = listOf(
    "active" to "Active Star",
    "wealth" to "Wealth",
    "live" to "Live Stream",
    "livestar" to "Live Star",
    "topgifter" to "Top Gifter",
    "fanpower" to "Fan Power",
)

/** Slugs of the 6 achievement medals. */
val ACHIEVEMENT_MEDAL_SLUGS: List<String> =
    ACHIEVEMENT_MEDALS.map { it.first }

/** Max level of a medal series (null for an unknown series). */
fun medalMaxLevelForType(type: String): Int? =
    MEDAL_TYPE_LEVELS[type.trim().lowercase()]

/**
 * R2 key of one medal image. [type] is wealth/fanclub/achievement/
 * family/charm/noble/room/event; [level] is clamped to the series
 * range. For achievement, [achievement] is the achievement slug
 * (unknown slug falls back to "active"). For room, [level] is the
 * rank 1–3 (Top 1/2/3). Null for an unknown series.
 */
fun medalTypeKeyForLevel(type: String, level: Int, achievement: String? = null): String? {
    val series = type.trim().lowercase()
    val max = MEDAL_TYPE_LEVELS[series] ?: return null
    val safeLevel = level.coerceIn(1, max)
    if (series == "room") return "medals/room-top$safeLevel.png"
    if (series == "event") return "medals/event-base.png"
    if (series == "achievement") {
        val slug = (achievement ?: "active").trim().lowercase()
        val safeSlug = if (ACHIEVEMENT_MEDAL_SLUGS.contains(slug)) slug else "active"
        return "medals/achievement-$safeSlug-lv${safeLevel.toString().padStart(2, '0')}.png"
    }
    return "medals/$series-lv${safeLevel.toString().padStart(2, '0')}.png"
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
