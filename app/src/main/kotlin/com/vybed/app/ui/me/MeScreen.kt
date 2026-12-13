package com.vybed.app.ui.me

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.ApiOrigin
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.MineTask
import com.vybed.app.data.api.ProfileTrendRow
import com.vybed.app.data.api.SocialStatsResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.components.RoleTagImage
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.components.vipFrameIsAnimated
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.settings.SettingsScreen
import com.vybed.app.ui.store.StoreScreen
import com.vybed.app.ui.theme.VybeDColors
import com.vybed.app.ui.wallet.WalletScreen
import kotlinx.coroutines.launch

/**
 * Me tab — profile page, bottom-nav tab 5 (Party -> Discover -> Family
 * -> Message -> Me). Spec per Mr. Wrong, 2026-12-07 18:37 IST:
 *
 * (a) Profile at the top: avatar (initial inside a gold-ringed circle),
 *     display name + flag, UID.
 * (b) Stats row: Follow, Fans, Charm — LOCAL placeholder counts (no
 *     stats API in the Phase 1 data contract yet).
 * (c) Wallet banner: treasure-chest icon, "Recharge Gift Pack" + "Wallet"
 *     text, coins/diamonds live from [AppState], refresh button.
 * (d) VIP card: "VIP Not obtained" while vipLevel is 0 (else "VIP N");
 *     opens the local VipScreen; User level card: "LV.2" (local
 *     placeholder level) opens the local IdLevelScreen.
 * (e) Menu list, in this exact order: "Invite new users to earn coins",
 *     "Medal of Honor", "Unique ID", "Customization Center", "Shop", "Family",
 *     "CP Nest", "Reward Records", "Weekly sign-in", "Welcome pack",
 *     "Feedback", "Settings" — every row opens a real local screen:
 *     InviteScreen, MedalScreen, UniqueIdScreen, ProfileEditScreen,
 *     the native StoreScreen (Shop), the native Family bottom tab
 *     (via [onSelectTab], tab index 2), CpScreen, RewardRecordsScreen,
 *     WeeklySignInScreen, WelcomePackScreen, FeedbackScreen,
 *     SettingsScreen. "Family" does NOT open the H5 family-home any
 *     more — the native Family tab is the destination.
 *     The wallet banner opens the local WalletScreen.
 * - Sign out stays at the bottom: calls `AppState.signOut()` (contract).
 *
 * TODO: flag is a local placeholder — [AppState] stores the country only
 * in prefs and exposes no country/flag flow yet; wire the real flag once
 * it does. Follow/Fans/Charm counts and the LV.2 level are local
 * placeholders until the profile/stats API lands.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected): the client is threaded to every sub-screen below,
 * and the stats row loads `socialStats` on open (Follow / Fans /
 * Charm from the server when it answers; the 0 placeholders stay
 * when it does not). A null/not-ok answer keeps the local state.
 */
@Composable
fun MeScreen(
    appState: AppState,
    navGuard: NavGuard,
    onSelectTab: (Int) -> Unit = {},
    backendApi: BackendApi? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val meStore = remember { MeLocalStore(context) }

    val displayName by appState.displayName.collectAsState()
    val userId by appState.userId.collectAsState()
    val coins by appState.coins.collectAsState()
    val diamonds by appState.diamonds.collectAsState()
    val vipLevel by appState.vipLevel.collectAsState()
    val avatarKey by appState.avatarKey.collectAsState()
    val roleTag by appState.roleTag.collectAsState()

    // Server stats (Batch 1e wiring): null = disconnected / no
    // answer — the stats row keeps its 0 placeholders.
    var serverStats by remember { mutableStateOf<SocialStatsResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverStats = fetchSocialStats(backendApi, userId)
    }

    // Batch 2: Mine tasks + profile trends (server when connected,
    // empty lists when disconnected — screens render their empty
    // states, never a blank page).
    var mineTasks by remember { mutableStateOf<List<MineTask>>(emptyList()) }
    var trends by remember { mutableStateOf<List<ProfileTrendRow>>(emptyList()) }
    LaunchedEffect(backendApi, userId) {
        // `userId` is a delegated property — it cannot be smart-cast
        // after the null check, so capture it in a local first.
        val uid = userId
        if (backendApi == null || uid.isNullOrBlank()) return@LaunchedEffect
        mineTasks = runCatching { backendApi.mineTasks(uid) }.getOrNull()
            ?.takeIf { it.ok }?.tasks.orEmpty()
        trends = runCatching { backendApi.profileTrends(uid) }.getOrNull()
            ?.takeIf { it.ok }?.trends.orEmpty()
    }
    // Header ID is ALWAYS the internal account id (Mr. Wrong,
    // 2026-12-08 ~13:40 IST: "Andar ki id jaisi hi dikhni chahiye").
    // A bought Unique ID stays buyable/activatable in its own
    // screen, but it NEVER replaces the account id in the header —
    // a second spelling of the same id is what made one user look
    // like two users.
    val shownId = userId

    // Phase 4: local sub-screen routing — "settings" / "profile" /
    // "wallet" / "store" (native Shop) / "h5-store" (web store, reached
    // from inside the native Shop) / "vip" / "id-level" / "invite" /
    // "medal" / "unique-id" / "weekly-signin" / "welcome-pack" / "cp" /
    // "rewards" / "feedback" / null (Me itself). Back sets it to null.
    // "Family" is NOT a sub-screen: it switches to the native Family
    // bottom tab via onSelectTab(2).
    var openScreen by remember { mutableStateOf<String?>(null) }

    // R4 F16: sign-out asks first — the dialog below owns this flag.
    var showSignOutConfirm by remember { mutableStateOf(false) }

    // Sub-screen open — Me content is replaced, back returns to Me.
    when (openScreen) {
        "settings" -> {
            SettingsScreen(appState, navGuard) { openScreen = null }
            return
        }
        "profile" -> {
            ProfileEditScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "wallet" -> {
            WalletScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "vip" -> {
            VipScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "id-level" -> {
            IdLevelScreen(navGuard, onBack = { openScreen = null }, userId = userId, backendApi = backendApi)
            return
        }
        "invite" -> {
            InviteScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "medal" -> {
            MedalScreen(appState, navGuard) { openScreen = null }
            return
        }
        "cp" -> {
            CpScreen(appState, navGuard) { openScreen = null }
            return
        }
        "visitors" -> {
            VisitorsScreen(navGuard, onBack = { openScreen = null }, userId = userId, backendApi = backendApi)
            return
        }
        // R4 F13: the Follow count opens the friends list.
        "friends" -> {
            FriendsListScreen(navGuard, onBack = { openScreen = null })
            return
        }
        "rewards" -> {
            RewardRecordsScreen(navGuard) { openScreen = null }
            return
        }
        // Batch 2 — Tasks / Trends / Wealth Level (Mine screens).
        "tasks" -> {
            TaskScreen(
                tasks = mineTasks,
                navGuard = navGuard,
                onBack = { openScreen = null },
                onClaim = { task ->
                    val uid = userId
                    if (backendApi != null && !uid.isNullOrBlank()) {
                        scope.launch {
                            val claimed = runCatching { backendApi.claimMineTask(uid, task.id) }.getOrNull()
                            if (claimed?.ok == true && claimed.tasks.isNotEmpty()) {
                                mineTasks = claimed.tasks
                            } else {
                                mineTasks = runCatching { backendApi.mineTasks(uid) }.getOrNull()
                                    ?.takeIf { it.ok }?.tasks.orEmpty()
                            }
                        }
                    }
                },
            )
            return
        }
        "trends" -> {
            TrendsScreen(
                trends = trends,
                navGuard = navGuard,
                onBack = { openScreen = null },
                onPost = { text ->
                    val uid = userId
                    if (backendApi != null && !uid.isNullOrBlank()) {
                        scope.launch {
                            runCatching { backendApi.addProfileTrend(uid, text) }
                            trends = runCatching { backendApi.profileTrends(uid) }.getOrNull()
                                ?.takeIf { it.ok }?.trends.orEmpty()
                        }
                    }
                },
            )
            return
        }
        "wealth" -> {
            WealthLevelScreen(
                stats = serverStats?.stats,
                navGuard = navGuard,
                onBack = { openScreen = null },
            )
            return
        }
        "feedback" -> {
            FeedbackScreen(navGuard, onBack = { openScreen = null }, api = backendApi)
            return
        }
        "unique-id" -> {
            UniqueIdScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "weekly-signin" -> {
            WeeklySignInScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "welcome-pack" -> {
            WelcomePackScreen(appState, navGuard, onBack = { openScreen = null }, backendApi = backendApi)
            return
        }
        "store" -> {
            StoreScreen(appState, navGuard) { openScreen = null }
            return
        }
        // H5 placeholder (local only) — Shop = store. Real R2 URLs come
        // with the backend.
        "h5-store" -> {
            H5Screen(
                title = H5Pages.titleFor("store"),
                url = H5Pages.urlFor("store"),
                navGuard = navGuard,
                onBack = { openScreen = null },
            )
            return
        }
    }

    LaunchedEffect(Unit) {
        runCatching { appState.refreshWallet() }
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
            Text(
                text = "Me",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- (a) Profile header: avatar in a gold frame, name + flag, UID ----
            // Phase 8: VIP5+ gets the native Canvas animated frame around
            // the avatar; below VIP5 the plain gold circle stays.
            // R4 F12: the header (DP + name) opens edit profile.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable {
                    navGuard.tryNavigate { openScreen = "profile" }
                },
            ) {
                // VIP1-18 sab ka frame (VIP1-4 still, VIP5+ shine);
                // asli DP (GIF bhi) avatar_key se.
                val myAvatarUrl = ApiOrigin.fileUrlForKey(avatarKey)
                    .takeIf { it.isNotBlank() }
                if (vipLevel >= 1) {
                    AnimatedVipFrame(
                        vipLevel = vipLevel,
                        size = 72.dp,
                    ) {
                        UserAvatar(
                            imageUrl = myAvatarUrl,
                            displayName = displayName,
                            modifier = Modifier.size(56.dp),
                            fontSize = 30.sp,
                        )
                    }
                } else {
                    UserAvatar(
                        imageUrl = myAvatarUrl,
                        displayName = displayName,
                        modifier = Modifier.size(72.dp),
                        fontSize = 30.sp,
                        border = BorderStroke(2.dp, VybeDColors.Gold),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayName ?: "",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        RoleTagImage(roleTag = roleTag, height = 27.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        // Local placeholder flag (TODO: real flag from AppState country).
                        Text(
                            text = "🇮🇳",
                            fontSize = 16.sp,
                        )
                    }
                    Text(
                        text = "ID ${shownId ?: ""}",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- (b) Stats row: Follow / Fans / Charm (local placeholders,
            // server values from `socialStats` when they answer) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(vertical = 12.dp),
            ) {
                val stats = serverStats?.stats
                // R4 F13: Follow opens the friends list. Fans has no
                // followers list screen in the app and Charm is a
                // level, not a list — both stay plain (not tappable)
                // rather than opening the wrong screen.
                StatCell(
                    label = "Follow",
                    count = stats?.followingCount ?: FOLLOW_PLACEHOLDER,
                    modifier = Modifier.weight(1f),
                    onClick = { navGuard.tryNavigate { openScreen = "friends" } },
                )
                StatCell(label = "Fans", count = stats?.followersCount ?: FANS_PLACEHOLDER, modifier = Modifier.weight(1f))
                StatCell(label = "Charm", count = stats?.charm?.level?.toLong() ?: CHARM_PLACEHOLDER, modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- (c) Wallet banner: treasure chest, Recharge Gift Pack + Wallet ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable {
                        navGuard.tryNavigate { openScreen = "wallet" }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = "Treasure chest",
                    tint = VybeDColors.Gold,
                    modifier = Modifier.size(36.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Recharge Gift Pack",
                        color = VybeDColors.Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        "Wallet",
                        color = Color.White,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "🪙 ${formatBalance(coins)} coins",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                    Text(
                        "💎 ${formatBalance(diamonds)} diamonds",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
                IconButton(onClick = {
                    scope.launch { runCatching { appState.refreshWallet() } }
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh wallet",
                        tint = VybeDColors.Gold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- (d) VIP card + User level card ----
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable {
                            navGuard.tryNavigate { openScreen = "vip" }
                        }
                        .padding(16.dp),
                ) {
                    Column {
                        Text(
                            "VIP",
                            color = VybeDColors.Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (vipLevel > 0) "VIP $vipLevel" else "VIP Not obtained",
                            color = if (vipLevel > 0) VybeDColors.Gold else Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable {
                            navGuard.tryNavigate { openScreen = "id-level" }
                        }
                        .padding(16.dp),
                ) {
                    Column {
                        Text(
                            "User level",
                            color = VybeDColors.Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = USER_LEVEL_PLACEHOLDER,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- (e) Menu list, in the spec order ----
            SectionRow(
                title = "Invite new users to earn coins",
                subtitle = "Invite friends and earn",
                onClick = {
                    navGuard.tryNavigate { openScreen = "invite" }
                },
            )
            SectionRow(
                title = "Medal of Honor",
                subtitle = "Your medals and honors",
                onClick = {
                    navGuard.tryNavigate { openScreen = "medal" }
                },
            )
            SectionRow(
                title = "Unique ID",
                subtitle = "Buy a special public ID",
                onClick = {
                    navGuard.tryNavigate { openScreen = "unique-id" }
                },
            )
            SectionRow(
                title = "Customization Center",
                subtitle = "Frames, bubbles and effects",
                onClick = {
                    navGuard.tryNavigate { openScreen = "profile" }
                },
            )
            SectionRow(
                title = "Shop",
                subtitle = "Frames, vehicles, bubbles and more",
                onClick = {
                    navGuard.tryNavigate { openScreen = "store" }
                },
            )
            SectionRow(
                title = "Family",
                subtitle = "Your family",
                onClick = {
                    navGuard.tryNavigate { onSelectTab(2) }
                },
            )
            SectionRow(
                title = "CP Nest",
                subtitle = "Your CP partner",
                onClick = {
                    navGuard.tryNavigate { openScreen = "cp" }
                },
            )
            SectionRow(
                title = "Visitors",
                subtitle = "Who visited your profile",
                onClick = {
                    navGuard.tryNavigate { openScreen = "visitors" }
                },
            )
            SectionRow(
                title = "Reward Records",
                subtitle = "Your rewards history",
                onClick = {
                    navGuard.tryNavigate { openScreen = "rewards" }
                },
            )
            SectionRow(
                title = "Tasks",
                subtitle = "Daily tasks — claim your rewards",
                onClick = {
                    navGuard.tryNavigate { openScreen = "tasks" }
                },
            )
            SectionRow(
                title = "Trends",
                subtitle = "Your profile trends",
                onClick = {
                    navGuard.tryNavigate { openScreen = "trends" }
                },
            )
            SectionRow(
                title = "Wealth Level",
                subtitle = "Coin level and dollar level",
                onClick = {
                    navGuard.tryNavigate { openScreen = "wealth" }
                },
            )
            SectionRow(
                title = "Weekly sign-in",
                subtitle = "Claim coins every day for 7 days",
                onClick = {
                    navGuard.tryNavigate { openScreen = "weekly-signin" }
                },
            )
            SectionRow(
                title = "Welcome pack",
                subtitle = "500,000 coins + VIP1 free for 15 days",
                onClick = {
                    navGuard.tryNavigate { openScreen = "welcome-pack" }
                },
            )
            SectionRow(
                title = "Feedback",
                subtitle = "Tell us what you think",
                onClick = {
                    navGuard.tryNavigate { openScreen = "feedback" }
                },
            )
            SectionRow(
                title = "Settings",
                subtitle = "Notifications, privacy, language, about",
                onClick = {
                    navGuard.tryNavigate { openScreen = "settings" }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            // ---- Sign out (real — AppState.signOut is in the contract) ----
            // R4 F16: asks "Are you sure?" first; only the dialog's
            // confirm signs out.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Danger.copy(alpha = 0.14f))
                    .clickable { showSignOutConfirm = true }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Sign out",
                    color = VybeDColors.Danger,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            if (showSignOutConfirm) {
                AlertDialog(
                    onDismissRequest = { showSignOutConfirm = false },
                    title = { Text("Sign out?", color = Color.White) },
                    text = {
                        Text(
                            "Are you sure you want to sign out?",
                            color = Color.White,
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showSignOutConfirm = false
                            appState.signOut()
                        }) {
                            Text(
                                "Sign out",
                                color = VybeDColors.Danger,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSignOutConfirm = false }) {
                            Text("Cancel", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                        }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Local placeholder stats — no stats API in the Phase 1 data contract. */
private const val FOLLOW_PLACEHOLDER: Long = 0L
private const val FANS_PLACEHOLDER: Long = 0L
private const val CHARM_PLACEHOLDER: Long = 0L

/** Local placeholder user level (spec: "LV.2"). */
private const val USER_LEVEL_PLACEHOLDER: String = "LV.2"

@Composable
private fun StatCell(
    label: String,
    count: Long,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = formatBalance(count),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = label,
            color = VybeDColors.Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SectionRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VybeDColors.Muted, fontSize = 12.sp)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = VybeDColors.Muted,
        )
    }
}

/** Dart parity: large balances print as plain integers (no K/M shortening). */
private fun formatBalance(value: Long): String = "%,d".format(value)

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/social/stats` — follow/fans/charm for the Me header. */
suspend fun fetchSocialStats(api: BackendApi?, userId: String?): SocialStatsResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.socialStats(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}
