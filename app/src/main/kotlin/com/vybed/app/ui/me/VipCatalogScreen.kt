package com.vybed.app.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * VIP catalogue — Phase 7, Part 2 (LOCAL ONLY, no backend).
 *
 * Native previews (not just the H5 VIP page) for everything in
 * [VipCatalog]: frames 18, tags 18, medals (VIP 18 + rocket 18),
 * vehicles 14, entry effects 18, profile cards 18. Each item shows a
 * local still preview (emoji art in a gold frame) — the animated
 * videos play from the server in the full app; the still preview is
 * what this phone can show offline. Owned = your VIP level reaches
 * the item's level. Tap any item for its detail (preview, level,
 * superpower / layout notes).
 */
@Composable
fun VipCatalogScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val vipLevel by appState.vipLevel.collectAsState()
    var tab by remember { mutableStateOf(0) } // 0 frames, 1 tags, 2 medals, 3 vehicles, 4 entry, 5 cards
    var detail by remember { mutableStateOf<CatalogDetail?>(null) }

    val open = detail
    if (open != null) {
        CatalogDetailScreen(detail = open, navGuard = navGuard, onBack = { detail = null })
        return
    }

    val tabs = listOf("Frames", "Tags", "Medals", "Vehicles", "Entry", "Profile card")
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "VIP catalogue", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Your VIP level: " + if (vipLevel > 0) "VIP $vipLevel" else "Not obtained",
                color = VybeDColors.Gold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Tab chips (two rows of three).
            for (row in 0..1) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0..2) {
                        val index = row * 3 + col
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (tab == index) VybeDColors.Gold else VybeDColors.PurpleMid)
                                .clickable { navGuard.tryNavigate { tab = index } }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                tabs[index],
                                color = if (tab == index) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                        if (col < 2) Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                when (tab) {
                    0 -> {
                        MeLocalNote("Frames 18/18 — animated video for VIP5–18, still only for VIP1–4.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.frames().forEach { frame ->
                            CatalogRow(
                                emoji = VipCatalog.emojiForAnimal(frame.animal),
                                title = "VIP ${frame.level} — ${frame.name}",
                                subtitle = "${frame.animal.replaceFirstChar { it.uppercase() }} frame" +
                                    if (frame.animated) " • Animated" else " • Still only",
                                owned = vipLevel >= frame.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = VipCatalog.emojiForAnimal(frame.animal),
                                            title = "VIP ${frame.level} frame — ${frame.name}",
                                            lines = listOf(
                                                "Animal: ${frame.animal}",
                                                if (frame.animated) "Animated frame (native Canvas animation on this phone)." else "Still frame only — no animated video for VIP1–4.",
                                                "Unlocked at VIP ${frame.level}.",
                                                "Daily reward at this level (server rate): ${"%,d".format(VipCatalog.dailyRewardCoinsForLevel(frame.level))} coins/day.",
                                            ),
                                            vipLevel = frame.level,
                                            animated = frame.animated,
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    1 -> {
                        MeLocalNote("Tags 18/18 — golden VIP tags, one per level.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.tags().forEach { tag ->
                            CatalogRow(
                                emoji = VipCatalog.emojiForAnimal(tag.animal),
                                title = "VIP ${tag.level} — ${tag.name}",
                                subtitle = "Golden ${tag.animal} tag",
                                owned = vipLevel >= tag.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = VipCatalog.emojiForAnimal(tag.animal),
                                            title = "VIP ${tag.level} tag — ${tag.name}",
                                            lines = listOf(
                                                "Animal: ${tag.animal}",
                                                "Golden tag shown next to your name.",
                                                "Unlocked at VIP ${tag.level}.",
                                            ),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    2 -> {
                        MeLocalNote("Medals — VIP 18/18 + rocket 18/18.")
                        Spacer(modifier = Modifier.height(8.dp))
                        MeSectionLabel("VIP medals")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.vipMedals().forEach { medal ->
                            CatalogRow(
                                emoji = "🏅",
                                title = "VIP ${medal.level} — ${medal.name}",
                                subtitle = if (medal.level <= 4) "Shield medal • ${medal.animal}" else "VIP medal • ${medal.animal}",
                                owned = vipLevel >= medal.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = "🏅",
                                            title = "VIP ${medal.level} medal — ${medal.name}",
                                            lines = listOf(
                                                if (medal.level <= 4) "Shield medal (${medal.animal})." else "VIP medal (${medal.animal}).",
                                                "Owned when your VIP level reaches VIP ${medal.level}.",
                                            ),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        MeSpacer()
                        MeSectionLabel("Rocket medals")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.rocketMedals().forEach { medal ->
                            CatalogRow(
                                emoji = "🚀",
                                title = "Rocket ${medal.level} — ${medal.tier}",
                                subtitle = "Rocket medal",
                                owned = MeLocalStore.DEFAULT_ID_LEVEL >= medal.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = "🚀",
                                            title = "Rocket ${medal.level} medal — ${medal.tier}",
                                            lines = listOf(
                                                "Rocket medal, tier ${medal.tier}.",
                                                "Owned when your ID level reaches ${medal.level} (local ID level LV.${MeLocalStore.DEFAULT_ID_LEVEL}).",
                                            ),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    3 -> {
                        MeLocalNote("Vehicles 14/14 — one per VIP level 5–18. VIP5–15 play at the bottom (40% of screen); VIP16–18 are full-screen.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.vehicles().forEach { vehicle ->
                            CatalogRow(
                                emoji = vehicle.emoji,
                                title = "${vehicle.name} — VIP ${vehicle.minVipLevel}",
                                subtitle = "${vehicle.category} • ${vehicle.rarity} • Tier ${vehicle.tier} • 30 days",
                                owned = vipLevel >= vehicle.minVipLevel,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = vehicle.emoji,
                                            title = "${vehicle.name} — VIP ${vehicle.minVipLevel} vehicle",
                                            lines = listOf(
                                                "Category: ${vehicle.category} • Rarity: ${vehicle.rarity} • Tier ${vehicle.tier}",
                                                if (vehicle.fullScreen) "Layout: full-screen (VIP16–18)." else "Layout: bottom 40% of the screen (VIP5–15).",
                                                "Superpower: ${vehicle.description}",
                                                "Validity: 30 days. Unlocked at VIP ${vehicle.minVipLevel}.",
                                            ),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    4 -> {
                        MeLocalNote("Entry effects 18/18 — the banner shown when you enter a room.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.entryEffects().forEach { effect ->
                            CatalogRow(
                                emoji = VipCatalog.emojiForAnimal(effect.animal),
                                title = "VIP ${effect.level} — ${effect.name}",
                                subtitle = "Entrance banner • ${effect.animal}" + if (effect.level == 17) " • webp" else "",
                                owned = vipLevel >= effect.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = VipCatalog.emojiForAnimal(effect.animal),
                                            title = "VIP ${effect.level} entry — ${effect.name}",
                                            lines = listOf(
                                                "Animal: ${effect.animal}",
                                                "Entrance banner shown when you enter a room.",
                                                "Unlocked at VIP ${effect.level}.",
                                            ),
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    else -> {
                        MeLocalNote("Profile cards 18/18 — still for every level, animated video for VIP5–18.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.profileCards().forEach { card ->
                            CatalogRow(
                                emoji = VipCatalog.emojiForAnimal(card.animal),
                                title = "VIP ${card.level} — ${card.name}",
                                subtitle = "Profile card • ${card.animal}" +
                                    if (card.animated) " • Animated" else " • Still only",
                                owned = vipLevel >= card.level,
                                onClick = {
                                    navGuard.tryNavigate {
                                        detail = CatalogDetail(
                                            emoji = VipCatalog.emojiForAnimal(card.animal),
                                            title = "VIP ${card.level} profile card — ${card.name}",
                                            lines = listOf(
                                                "Animal: ${card.animal}",
                                                if (card.animated) "Animated profile card (native Canvas animation on this phone)." else "Still profile card only — no video for VIP1–4.",
                                                "Validity: ${VipCatalog.validityDaysForLevel(card.level)} days. Unlocked at VIP ${card.level}.",
                                            ),
                                            vipLevel = card.level,
                                            animated = card.animated,
                                        )
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

private data class CatalogDetail(
    val emoji: String,
    val title: String,
    val lines: List<String>,
    /** VIP level of the item (0 when none) — drives the animated frame. */
    val vipLevel: Int = 0,
    /** True when this item has a native Canvas animation (VIP5+ frames/cards). */
    val animated: Boolean = false,
)

@Composable
private fun CatalogRow(
    emoji: String,
    title: String,
    subtitle: String,
    owned: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleMid)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleLight.copy(alpha = 0.4f))
                .border(1.dp, VybeDColors.Gold, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(emoji, fontSize = 22.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VybeDColors.Muted, fontSize = 12.sp)
        }
        Text(
            if (owned) "Owned" else "Locked",
            color = if (owned) VybeDColors.Gold else VybeDColors.Muted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun CatalogDetailScreen(detail: CatalogDetail, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "VIP item", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            // Phase 8: animated items (VIP5+) get the native Canvas
            // frame animation; stills keep the plain gold circle.
            if (detail.animated) {
                AnimatedVipFrame(
                    vipLevel = detail.vipLevel,
                    size = 120.dp,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(detail.emoji, fontSize = 56.sp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(VybeDColors.PurpleMid)
                        .border(2.dp, VybeDColors.Gold, CircleShape)
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(detail.emoji, fontSize = 56.sp)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                detail.title,
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            MeSpacer()
            detail.lines.forEach { line ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                ) {
                    Text(line, color = Color.White, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            MeLocalNote(
                if (detail.animated) {
                    "Native Canvas animation on this phone — the server video plays in the full app."
                } else {
                    "Still preview shown on this phone — no animated video for this level."
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
