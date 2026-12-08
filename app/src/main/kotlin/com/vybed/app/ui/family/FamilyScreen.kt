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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.FamilyLuckyDrawRecordRow
import com.vybed.app.data.api.FamilyMonthlyRankingRow
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.FamilyRankRow
import com.vybed.app.ui.party.PodiumPlace
import com.vybed.app.ui.party.TopFamiliesScreen
import com.vybed.app.ui.party.placeholderFamilyRanks
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Family tab — bottom-nav tab 3 (Party -> Discover -> Family -> Message
 * -> Me). Phase 4, Page 2 of 4: Family A to Z, LOCAL ONLY (no backend,
 * no network). All state lives in SharedPreferences "vybed_local"
 * via [FamilyStore].
 *
 * Home: your-family card (real local state), Create / Join, Top
 * families (reused Phase 3 podium + ranks, tappable). Sub-screens
 * (create, join, detail HOME/TRENDS, members, join requests, monthly
 * ranking, wallet) are local routes inside this tab; back returns
 * home. Every tap does something real — no placeholder notices.
 */
private sealed class FamilyRoute {
    data object Home : FamilyRoute()
    data object Create : FamilyRoute()
    data object Join : FamilyRoute()
    data class Detail(val familyId: String) : FamilyRoute()
    data object Members : FamilyRoute()
    data object Requests : FamilyRoute()
    data object Monthly : FamilyRoute()
    data object Wallet : FamilyRoute()
    data object Vault : FamilyRoute()
    data object Weekly : FamilyRoute()
    data object TopFamilies : FamilyRoute()
    /** Batch 2: detail-screen shortcuts. */
    data object Rules : FamilyRoute()
    data object Rename : FamilyRoute()
    data object FamilyMonthly : FamilyRoute()
    data object Records : FamilyRoute()
}

@Composable
fun FamilyScreen(
    appState: AppState,
    navGuard: NavGuard,
    onOpenRoom: (RoomItem) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { FamilyStore(context) }
    val family by store.family.collectAsState()
    val displayName by appState.displayName.collectAsState()
    val yourName = displayName?.takeIf { it.isNotBlank() } ?: "You"

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    var route by remember { mutableStateOf<FamilyRoute>(FamilyRoute.Home) }
    var confirmLeave by remember { mutableStateOf(false) }

    fun goHome() {
        navGuard.tryNavigate { route = FamilyRoute.Home }
    }

    BackHandler(enabled = route != FamilyRoute.Home) { goHome() }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (val current = route) {
                is FamilyRoute.Detail -> {
                    val detailFamily = if (current.familyId == "mine") {
                        family
                    } else {
                        placeholderFamilies().firstOrNull { it.id == current.familyId }
                    }
                    if (detailFamily == null) {
                        // Family vanished (e.g. left) — fall back home.
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        val isMember = current.familyId == "mine" &&
                            family?.id == detailFamily.id
                        FamilyDetailScreen(
                            family = detailFamily,
                            isMember = isMember,
                            store = store,
                            navGuard = navGuard,
                            notice = ::notice,
                            onBack = { route = FamilyRoute.Home },
                            onJoin = { joined ->
                                store.joinFamily(joined, yourName)
                                notice("Welcome to ${joined.name}!")
                                route = FamilyRoute.Detail("mine")
                            },
                            onOpenRoom = onOpenRoom,
                            onOpenMembers = { route = FamilyRoute.Members },
                            onOpenWallet = { route = FamilyRoute.Wallet },
                            onOpenVault = { route = FamilyRoute.Vault },
                            onOpenWeekly = { route = FamilyRoute.Weekly },
                            onOpenRequests = { route = FamilyRoute.Requests },
                            onOpenRules = { route = FamilyRoute.Rules },
                            onOpenRename = { route = FamilyRoute.Rename },
                            onOpenMonthly = { route = FamilyRoute.FamilyMonthly },
                            onOpenRecords = { route = FamilyRoute.Records },
                        )
                    }
                }
                FamilyRoute.Create -> CreateFamilyScreen(
                    store = store,
                    yourName = yourName,
                    navGuard = navGuard,
                    notice = ::notice,
                    onBack = { route = FamilyRoute.Home },
                    onCreated = { route = FamilyRoute.Detail("mine") },
                )
                FamilyRoute.Join -> JoinFamilyScreen(
                    store = store,
                    yourName = yourName,
                    currentFamily = family,
                    navGuard = navGuard,
                    notice = ::notice,
                    onBack = { route = FamilyRoute.Home },
                    onJoined = { route = FamilyRoute.Detail("mine") },
                )
                FamilyRoute.Members -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyMembersScreen(
                            family = currentFamily,
                            store = store,
                            navGuard = navGuard,
                            notice = ::notice,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Requests -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyJoinRequestsScreen(
                            family = currentFamily,
                            store = store,
                            navGuard = navGuard,
                            notice = ::notice,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Monthly -> FamilyMonthlyRankingScreen(
                    navGuard = navGuard,
                    notice = ::notice,
                    onBack = { route = FamilyRoute.Home },
                    onFamilyClick = { clicked ->
                        route = FamilyRoute.Detail(clicked.id)
                    },
                )
                FamilyRoute.Wallet -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyWalletScreen(
                            family = currentFamily,
                            store = store,
                            navGuard = navGuard,
                            notice = ::notice,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Vault -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyVaultScreen(
                            family = currentFamily,
                            store = store,
                            appState = appState,
                            navGuard = navGuard,
                            notice = ::notice,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Weekly -> FamilyWeeklyScreen(
                    family = family,
                    appState = appState,
                    navGuard = navGuard,
                    onBack = {
                        route = if (family != null) FamilyRoute.Detail("mine") else FamilyRoute.Home
                    },
                )
                FamilyRoute.TopFamilies -> TopFamiliesScreen(
                    navGuard = navGuard,
                    onBack = { route = FamilyRoute.Home },
                    onFamilyClick = { rank ->
                        val clicked = placeholderFamilies()
                            .firstOrNull { it.name == rank.name }
                        if (clicked != null) {
                            route = FamilyRoute.Detail(clicked.id)
                        }
                    },
                )
                // Batch 2: detail-screen shortcuts.
                FamilyRoute.Rules -> FamilyRulesScreen(
                    navGuard = navGuard,
                    onBack = { route = FamilyRoute.Detail("mine") },
                )
                FamilyRoute.Rename -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyRenameScreen(
                            currentName = currentFamily.name,
                            currentTag = currentFamily.tag,
                            nameChangedAtMillis = 0L,
                            tagChangedAtMillis = 0L,
                            navGuard = navGuard,
                            onBack = { route = FamilyRoute.Detail("mine") },
                            onSave = { newName, newTag ->
                                scope.launch {
                                    if (store.renameFamily(newName, newTag)) {
                                        notice("Family renamed.")
                                        route = FamilyRoute.Detail("mine")
                                    } else {
                                        notice("Could not rename — try again.")
                                    }
                                }
                            },
                        )
                    }
                }
                FamilyRoute.FamilyMonthly -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyMonthlyScreen(
                            members = monthlyRowsFor(currentFamily),
                            navGuard = navGuard,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Records -> {
                    val currentFamily = family
                    if (currentFamily == null) {
                        LaunchedEffect(Unit) { route = FamilyRoute.Home }
                        Box(modifier = Modifier.fillMaxSize())
                    } else {
                        FamilyRecordsScreen(
                            store = store,
                            familyId = currentFamily.id,
                            navGuard = navGuard,
                            onBack = { route = FamilyRoute.Detail("mine") },
                        )
                    }
                }
                FamilyRoute.Home -> FamilyHomeContent(
                    family = family,
                    navGuard = navGuard,
                    onCreate = { navGuard.tryNavigate { route = FamilyRoute.Create } },
                    onJoin = { navGuard.tryNavigate { route = FamilyRoute.Join } },
                    onOpenMyFamily = { navGuard.tryNavigate { route = FamilyRoute.Detail("mine") } },
                    onOpenFamily = { id -> navGuard.tryNavigate { route = FamilyRoute.Detail(id) } },
                    onMonthly = { navGuard.tryNavigate { route = FamilyRoute.Monthly } },
                    onWeekly = { navGuard.tryNavigate { route = FamilyRoute.Weekly } },
                    onTopFamilies = { navGuard.tryNavigate { route = FamilyRoute.TopFamilies } },
                    onLeave = { confirmLeave = true },
                )
            }
        }
    }

    if (confirmLeave) {
        val currentFamily = family
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = {
                Text(
                    if (currentFamily?.myRole == FamilyRole.OWNER) "Disband family?" else "Leave family?",
                    color = Color.White,
                )
            },
            text = {
                Text(
                    if (currentFamily?.myRole == FamilyRole.OWNER) {
                        "\"${currentFamily?.name}\" will be deleted for everyone (local only)."
                    } else {
                        "You will leave \"${currentFamily?.name}\"."
                    },
                    color = VybeDColors.Muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val name = currentFamily?.name
                        store.leaveFamily()
                        confirmLeave = false
                        route = FamilyRoute.Home
                        notice(
                            if (currentFamily?.myRole == FamilyRole.OWNER) {
                                "Family \"$name\" disbanded."
                            } else {
                                "You left \"$name\"."
                            },
                        )
                    },
                ) {
                    Text(
                        if (currentFamily?.myRole == FamilyRole.OWNER) "Disband" else "Leave",
                        color = VybeDColors.Danger,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) {
                    Text("Cancel", color = VybeDColors.Muted)
                }
            },
            containerColor = VybeDColors.PurpleMid,
        )
    }
}

@Composable
private fun FamilyHomeContent(
    family: Family?,
    navGuard: NavGuard,
    onCreate: () -> Unit,
    onJoin: () -> Unit,
    onOpenMyFamily: () -> Unit,
    onOpenFamily: (String) -> Unit,
    onMonthly: () -> Unit,
    onWeekly: () -> Unit,
    onTopFamilies: () -> Unit,
    onLeave: () -> Unit,
) {
    val topFamilies = placeholderFamilies()
    val ranks = placeholderFamilyRanks()
    val topThree = topFamilies.take(3)
    val rest = topFamilies.drop(3)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = "Family",
            color = Color.White,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Families bring people together — create one or join one.",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))

        // ---- Your family card (real local state) ----
        if (family == null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleLight.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Your family",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "You are not in a family yet.",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable { onCreate() }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Create a family",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable { onJoin() }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Join a family",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable { onOpenMyFamily() }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // GIF DP: family icon (animated .gif when the backend
                // delivers an image URL for the family).
                UserAvatar(
                    imageUrl = null,
                    displayName = family.name,
                    modifier = Modifier.size(52.dp),
                    background = VybeDColors.Gold.copy(alpha = 0.18f),
                    fontSize = 22.sp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = family.name,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Lv.${family.level}  •  ${family.memberCount} members  •  ${family.myRole.label}",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    if (family.motto.isNotBlank()) {
                        Text(
                            text = family.motto,
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Open",
                    tint = VybeDColors.Muted,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { onOpenMyFamily() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Wallet: ${family.walletBalance} coins",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.Danger.copy(alpha = 0.18f))
                        .clickable { onLeave() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (family.myRole == FamilyRole.OWNER) "Disband family" else "Leave family",
                        color = VybeDColors.Danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Monthly ranking shortcut ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(VybeDColors.PurpleCard)
                .clickable { onMonthly() }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "Monthly ranking",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = VybeDColors.Muted,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        // ---- Weekly rewards shortcut ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(VybeDColors.PurpleCard)
                .clickable { onWeekly() }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                "Weekly rewards",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Open",
                tint = VybeDColors.Muted,
            )
        }
        Spacer(modifier = Modifier.height(20.dp))

        // ---- Top families (reused Phase 3 podium + ranks) ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Top families",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "See all",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onTopFamilies() },
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(VybeDColors.PurpleCard)
                .padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            if (topThree.size > 1) {
                PodiumPlace(
                    family = ranks.first { it.name == topThree[1].name },
                    rank = 2,
                    onClick = { onOpenFamily(topThree[1].id) },
                )
            }
            if (topThree.isNotEmpty()) {
                PodiumPlace(
                    family = ranks.first { it.name == topThree[0].name },
                    rank = 1,
                    onClick = { onOpenFamily(topThree[0].id) },
                )
            }
            if (topThree.size > 2) {
                PodiumPlace(
                    family = ranks.first { it.name == topThree[2].name },
                    rank = 3,
                    onClick = { onOpenFamily(topThree[2].id) },
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        rest.forEachIndexed { index, item ->
            FamilyRankRow(
                rank = index + 4,
                family = ranks.first { it.name == item.name },
                onClick = { onOpenFamily(item.id) },
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Local placeholder data — real rankings come with the backend.",
            color = VybeDColors.Muted,
            fontSize = 11.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Batch 2: local monthly rows for [FamilyMonthlyScreen] — members
 * ranked by contribution; server rows replace these at connect time
 * (`monthlyRankingFromServer`).
 */
internal fun monthlyRowsFor(family: Family): List<FamilyMonthlyRankingRow> =
    family.members
        .sortedByDescending { it.contribution }
        .mapIndexed { index, member ->
            FamilyMonthlyRankingRow(
                rank = index + 1,
                userId = member.id,
                displayName = member.name,
                publicId = "",
                role = member.role.name.lowercase(),
                givenExp = member.contribution,
                receivedExp = 0L,
                activeMinutes = 0L,
                value = member.contribution,
            )
        }

/**
 * Batch 2: lucky-draw records screen — server rows when connected
 * (`drawRecordsFromServer`), empty state until then. The card
 * ([LuckyDrawRecordsCard]) existed with no screen until now.
 */
@Composable
private fun FamilyRecordsScreen(
    store: FamilyStore,
    familyId: String,
    navGuard: NavGuard,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    var records by remember { mutableStateOf<List<FamilyLuckyDrawRecordRow>>(emptyList()) }
    LaunchedEffect(familyId) {
        val response = store.drawRecordsFromServer(familyId)
        if (response?.ok == true) records = response.records
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(
                onClick = { navGuard.tryNavigate { onBack() } },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "Lucky Draw Records",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (records.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No lucky draw records yet.",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                )
            }
        } else {
            LuckyDrawRecordsCard(records = records)
        }
    }
}
