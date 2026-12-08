package com.vybed.app.ui.me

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.VipDailyRewardResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.room.vipExpBoostText
import com.vybed.app.ui.room.vipNameColorArgb
import com.vybed.app.ui.room.vipNameGradientArgb
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * VIP home — LOCAL ONLY by default, server-wired when a client is
 * attached (Batch 1e wiring).
 *
 * - Current level from [AppState.vipLevel]; "VIP Not obtained" while 0.
 * - Daily reward: claimable once per day, persisted in "vybed_local"
 *   (MeLocalStore). The claimed reward is also written to Reward Records.
 * - Levels 1-18 list with names + privileges; tap a level for its detail
 *   (privileges + rewards for that level).
 * - VIP support: local ticket list + new ticket form, stored locally only.
 * No backend, no money movement.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was): the
 * daily-reward row loads `vipDailyRewardStatus` (VIP5+, once per UTC
 * day, server amount + claimed-today) and Claim calls
 * `claimVipDailyReward`; the credited coins arrive via
 * `AppState.refreshWallet()`. A null/not-ok answer claims nothing
 * and shows a generic error — the local once-a-day record is the
 * last-known state.
 */
@Composable
fun VipScreen(
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val vipLevel by appState.vipLevel.collectAsState()
    val userId by appState.userId.collectAsState()
    var openLevel by remember { mutableStateOf<Int?>(null) }
    var supportOpen by remember { mutableStateOf(false) }
    var catalogOpen by remember { mutableStateOf(false) }
    var sayHiOpen by remember { mutableStateOf(false) }
    var uniqueIdOpen by remember { mutableStateOf(false) }
    var claimedToday by remember { mutableStateOf(store.vipDailyClaimedToday()) }
    var tickets by remember { mutableStateOf(store.vipTickets()) }

    // Server daily-reward status (Batch 1e wiring): null =
    // disconnected / no answer — the local once-a-day record stays.
    var serverReward by remember { mutableStateOf<VipDailyRewardResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverReward = fetchVipDailyRewardStatus(backendApi, userId)
    }

    // Server values win when present.
    val rewardClaimedToday = serverReward?.claimedToday ?: claimedToday
    val rewardEligible = serverReward?.eligible ?: (vipLevel >= 5)
    val rewardAmount = serverReward?.amountCoins?.takeIf { it > 0L }
        ?: MeLocalStore.vipDailyCoins(vipLevel)

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val level = openLevel
    if (level != null) {
        VipLevelDetailScreen(
            level = level,
            navGuard = navGuard,
            onBack = { openLevel = null },
            onLevelChange = { openLevel = it },
        )
        return
    }
    if (supportOpen) {
        VipSupportScreen(
            tickets = tickets,
            navGuard = navGuard,
            onSubmit = { subject, message ->
                store.addVipTicket(subject, message)
                tickets = store.vipTickets()
                notice("Ticket saved locally.")
            },
            onBack = { supportOpen = false },
        )
        return
    }
    if (catalogOpen) {
        VipCatalogScreen(appState = appState, navGuard = navGuard, onBack = { catalogOpen = false })
        return
    }
    if (sayHiOpen) {
        SayHiScreen(navGuard = navGuard, onBack = { sayHiOpen = false })
        return
    }
    if (uniqueIdOpen) {
        UniqueIdScreen(appState = appState, navGuard = navGuard, onBack = { uniqueIdOpen = false }, backendApi = backendApi)
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "VIP", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Current status ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Column {
                    Text(
                        text = if (vipLevel > 0) "VIP $vipLevel — ${VipData.levelName(vipLevel)}" else "VIP Not obtained",
                        color = VybeDColors.Gold,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (vipLevel > 0) {
                            "You have ${VipData.privilegesFor(vipLevel).size} privileges active."
                        } else {
                            "Become VIP to unlock frames, medals, vehicles and privileges."
                        },
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
            MeSpacer()

            // ---- Daily reward (once per day, local) ----
            MeSectionLabel("Daily reward")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (rewardEligible) {
                            "%,d coins".format(rewardAmount)
                        } else {
                            "Reach VIP5 to unlock"
                        },
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Claim once a day — saved on this phone",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (!rewardEligible) VybeDColors.Muted
                            else if (rewardClaimedToday) VybeDColors.PurpleLight
                            else VybeDColors.Gold,
                        )
                        .clickable {
                            // R4 F3: claiming is an ACTION, not navigation —
                            // it must NOT go through NavGuard.tryNavigate
                            // (700 ms debounce + overlay lock silently
                            // swallow the tap, so the button looked dead).
                            // The tap always runs now: locked -> notice,
                            // eligible -> claim (local/server idempotent,
                            // so a double-tap can never credit twice).
                            if (!rewardEligible) {
                                notice("Daily reward is a VIP5 privilege — reach VIP5 to claim.")
                            } else if (backendApi != null && !userId.isNullOrBlank()) {
                                scope.launch {
                                    val claimed = claimVipDailyRewardOnServer(backendApi, userId)
                                    when {
                                        claimed == null -> {
                                            notice("Connection failed — nothing claimed.")
                                        }
                                        claimed.duplicate -> {
                                            // Server already counted
                                            // today: mirror it locally.
                                            store.claimVipDaily()
                                            claimedToday = true
                                            serverReward = claimed
                                            notice("Already claimed today.")
                                        }
                                        else -> {
                                            val serverCoins = claimed.reward
                                                .takeIf { it > 0L }
                                                ?: claimed.claimedCoins
                                                    .takeIf { it > 0L }
                                                ?: rewardAmount
                                            store.claimVipDaily()
                                            claimedToday = true
                                            store.addRewardRecord(
                                                "VIP daily reward",
                                                "+%,d coins".format(serverCoins),
                                            )
                                            // The credited coins
                                            // arrive via the wallet.
                                            appState.refreshWallet()
                                            serverReward = claimed
                                            notice("Daily reward claimed.")
                                        }
                                    }
                                }
                            } else if (store.claimVipDaily()) {
                                claimedToday = true
                                store.addRewardRecord(
                                    "VIP daily reward",
                                    "+%,d coins".format(MeLocalStore.vipDailyCoins(vipLevel)),
                                )
                                notice("Daily reward claimed.")
                            } else {
                                notice("Already claimed today.")
                            }
                        }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (!rewardEligible) "🔒 VIP5"
                        else if (rewardClaimedToday) "Claimed"
                        else "Claim",
                        color = if (!rewardEligible) VybeDColors.DarkText
                        else if (rewardClaimedToday) Color.White
                        else Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
            }
            MeSpacer()

            // ---- VIP support entry ----
            MeRow(
                title = "VIP support",
                subtitle = if (tickets.isEmpty()) "Ask VIP customer service" else "${tickets.size} ticket(s) saved locally",
                onClick = { navGuard.tryNavigate { supportOpen = true } },
            )
            MeSpacer()

            // ---- Catalogue: frames / tags / medals / vehicles / entry / cards ----
            MeRow(
                title = "Frames, medals, tags & vehicles",
                subtitle = "18 frames • 18 tags • 36 medals • 14 vehicles • 18 entry effects • 18 profile cards",
                onClick = { navGuard.tryNavigate { catalogOpen = true } },
            )
            MeSpacer()
            MeRow(
                title = "Say Hi",
                subtitle = "4 free Say Hi a day, 30 words each (VIP5 privilege)",
                onClick = {
                    navGuard.tryNavigate {
                        if (vipLevel >= 5) sayHiOpen = true
                        else notice("Say Hi is a VIP5 privilege — reach VIP5 to send free Say Hi.")
                    }
                },
            )
            MeSpacer()
            MeRow(
                title = "Unique ID",
                subtitle = "Buy a special public ID — free, 30 days (131313 permanent)",
                onClick = { navGuard.tryNavigate { uniqueIdOpen = true } },
            )
            MeSpacer()

            // ---- Levels 1-18 ----
            MeSectionLabel("VIP levels 1–18")
            Spacer(modifier = Modifier.height(8.dp))
            MeLocalNote("Tap a level to see its privileges and rewards.")
            Spacer(modifier = Modifier.height(8.dp))
            for (lvl in 1..VipData.MAX_LEVEL) {
                val owned = vipLevel >= lvl
                MeRow(
                    title = "VIP $lvl — ${VipData.levelName(lvl)}",
                    subtitle = "${VipData.privilegesFor(lvl).size} privileges",
                    trailing = if (owned) "Owned" else if (lvl == vipLevel + 1) "Next" else null,
                    onClick = { navGuard.tryNavigate { openLevel = lvl } },
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Per-level detail: privileges + rewards for one VIP level. */
@Composable
private fun VipLevelDetailScreen(
    level: Int,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onLevelChange: (Int) -> Unit = {},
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
            MeSubHeader(title = "VIP $level", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(12.dp))
            // Batch 2 part 4: level tabs — step to the previous / next
            // level without going back to the list.
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (level > 1) {
                    Text(
                        text = "‹ VIP ${level - 1}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(VybeDColors.PurpleMid)
                            .clickable { navGuard.tryNavigate { onLevelChange(level - 1) } }
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                    )
                }
                if (level < VipData.MAX_LEVEL) {
                    Text(
                        text = "VIP ${level + 1} ›",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(VybeDColors.PurpleMid)
                            .clickable { navGuard.tryNavigate { onLevelChange(level + 1) } }
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = VipData.levelName(level),
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Batch 2 part 4: EXP bar — thresholds from
            // `VipCatalog.totalExpForLevel` (no fake current-EXP fill:
            // the bar marks this level's position in the 1–18 ladder,
            // and the text states the EXP to the next level).
            MeSectionLabel("VIP EXP")
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { vipLevelPositionFraction(level) },
                color = VybeDColors.Gold,
                trackColor = VybeDColors.PurpleMid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (level >= VipData.MAX_LEVEL) {
                    "Max level — %,d EXP total".format(VipCatalog.totalExpForLevel(level))
                } else {
                    "Level $level of ${VipData.MAX_LEVEL} — %,d EXP to VIP ${level + 1} (EXP boost ${vipExpBoostText(level)})".format(
                        vipExpToNextLevel(level),
                    )
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            MeSpacer()
            // Batch 2 part 4: name colour / gradient (Flutter
            // `vip_screen.dart` — gold from VIP8, purple from VIP5,
            // gradient from VIP5). The sample shows how your name
            // looks at this level.
            MeSectionLabel("Your name at VIP $level")
            Spacer(modifier = Modifier.height(8.dp))
            val gradient = vipNameGradientArgb(level)
            if (gradient != null) {
                Text(
                    text = "Your name",
                    style = TextStyle(
                        brush = Brush.linearGradient(
                            gradient.map { Color(it) },
                        ),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                    ),
                )
            } else {
                Text(
                    text = "Your name",
                    color = Color(vipNameColorArgb(level)),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            MeSpacer()
            MeSectionLabel("Rewards")
            Spacer(modifier = Modifier.height(8.dp))
            for (reward in VipData.rewardsFor(level)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                ) {
                    Text("🎁  $reward", color = Color.White, fontSize = 14.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()
            MeSectionLabel("Privileges")
            Spacer(modifier = Modifier.height(8.dp))
            val privileges = VipData.privilegesFor(level)
            if (privileges.isEmpty()) {
                Text("No extra privileges at this level.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                for (privilege in privileges) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                    ) {
                        Text(privilege.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(privilege.description, color = VybeDColors.Muted, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            // Batch 2 part 4: "Also unlocked" — the 6 section
            // privileges from the Flutter VIP policy that
            // `VipData.privileges` does not carry (UI-only
            // presentation; `VipData.kt` constants are untouched —
            // Batch 3 owns the numbers).
            val alsoUnlocked = missingVipSectionPrivilegesFor(level)
            if (alsoUnlocked.isNotEmpty()) {
                MeSpacer()
                MeSectionLabel("Also unlocked")
                Spacer(modifier = Modifier.height(8.dp))
                for (privilege in alsoUnlocked) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                    ) {
                        Text(privilege.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(privilege.description, color = VybeDColors.Muted, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            // Batch 2 part 4: identity grid (Flutter
            // `vip_section_screen.dart` `_identityItems`) — what this
            // level's VIP identity includes.
            MeSpacer()
            MeSectionLabel("VIP identity")
            Spacer(modifier = Modifier.height(8.dp))
            for (item in vipIdentityItemsFor(level, VipCatalog.animalForLevel(level))) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(item.label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (item.note != null) {
                        Text(item.note, color = VybeDColors.Gold, fontSize = 12.sp)
                    }
                    if (item.isNew) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("NEW", color = VybeDColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** VIP support — local ticket list + new ticket form, local only. */
@Composable
private fun VipSupportScreen(
    tickets: List<MeLocalStore.VipTicket>,
    navGuard: NavGuard,
    onSubmit: (String, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "VIP support", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            MeSectionLabel("New ticket")
            Spacer(modifier = Modifier.height(8.dp))
            MeTextField(
                value = subject,
                onValueChange = { subject = it },
                placeholder = "Subject",
            )
            Spacer(modifier = Modifier.height(10.dp))
            MeTextField(
                value = message,
                onValueChange = { message = it },
                placeholder = "Describe your issue",
                singleLine = false,
                minLines = 4,
            )
            Spacer(modifier = Modifier.height(12.dp))
            MeGoldButton(
                text = "Submit ticket",
                enabled = subject.isNotBlank() && message.isNotBlank(),
                onClick = {
                    navGuard.tryNavigate {
                        onSubmit(subject.trim(), message.trim())
                        subject = ""
                        message = ""
                    }
                },
            )
            MeSpacer()
            MeSectionLabel("Your tickets (local)")
            Spacer(modifier = Modifier.height(8.dp))
            if (tickets.isEmpty()) {
                Text("No tickets yet.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                for (ticket in tickets) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                ticket.subject,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(ticket.status, color = VybeDColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(ticket.message, color = VybeDColors.Muted, fontSize = 12.sp)
                        Text(ticket.date, color = VybeDColors.Muted, fontSize = 11.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/vip/:userId/daily-reward` — daily-reward status (VIP5+). */
suspend fun fetchVipDailyRewardStatus(api: BackendApi?, userId: String?): VipDailyRewardResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.vipDailyRewardStatus(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * `POST /api/vip/:userId/daily-reward` — claim the daily reward
 * (VIP5+, once per UTC day, server-idempotent). A claim made twice
 * in one day returns `ok: true, duplicate: true` — callers must
 * check [VipDailyRewardResponse.duplicate] before crediting.
 */
suspend fun claimVipDailyRewardOnServer(
    api: BackendApi?,
    userId: String?,
): VipDailyRewardResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.claimVipDailyReward(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}
