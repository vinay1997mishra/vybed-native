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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.FamilyRankRow
import com.vybed.app.ui.party.PodiumPlace
import com.vybed.app.ui.party.placeholderFamilyRanks
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

// Server wiring (Batch 1d): the screens below call the store's
// `*OnServer` methods inside a coroutine scope. With no BackendApi
// attached those fall back to the existing local behaviour exactly;
// when connected the matching BackendApi method runs first and a
// failed / unanswered call keeps the local state and shows a notice
// (never raw JSON). See FamilyData.kt (FamilyRemote) for the calls.

@Composable
private fun familyFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = VybeDColors.PurpleMid,
    unfocusedContainerColor = VybeDColors.PurpleMid,
    focusedIndicatorColor = VybeDColors.Gold,
    unfocusedIndicatorColor = VybeDColors.PurpleLight,
    cursorColor = VybeDColors.Gold,
)

@Composable
private fun FamilySubHeader(title: String, navGuard: NavGuard, onBack: () -> Unit) {
    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }
    BackHandler { goBack() }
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
            text = title,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
            modifier = Modifier.weight(1f),
        )
    }
}

// ================= CREATE FAMILY =================

@Composable
fun CreateFamilyScreen(
    store: FamilyStore,
    yourName: String,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
    onCreated: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var motto by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Create a family", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                "Start your own family — you will be its Owner.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("Family name", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 30) name = it },
                placeholder = { Text("e.g. Royal Darbar", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = familyFieldColors(),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("Tag (short, up to 8 letters)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = tag,
                onValueChange = { if (it.length <= 8) tag = it.uppercase() },
                placeholder = { Text("e.g. ROYAL", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = familyFieldColors(),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("Motto", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = motto,
                onValueChange = { if (it.length <= 60) motto = it },
                placeholder = { Text("e.g. Where every voice is royal.", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = familyFieldColors(),
            )
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate {
                            if (name.isBlank()) {
                                notice("Give your family a name first.")
                                return@tryNavigate
                            }
                            scope.launch {
                                // Local-only when disconnected; when
                                // connected the server creates it
                                // first (and may refuse: logo_required
                                // — no logo picker exists yet — or
                                // insufficient_coins).
                                val created = store.createFamilyOnServer(name, tag, motto, yourName)
                                if (created != null) {
                                    notice("Family \"$name\" created — you are the Owner.")
                                    onCreated()
                                } else {
                                    notice("Could not create the family — check the name/tag and try again.")
                                }
                            }
                        }
                    }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Create family",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                "Your family starts at Lv.1. Check in daily, spin the wheel and finish tasks to earn EXP and coins — all saved on this phone.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
    }
}

// ================= JOIN FAMILY =================

@Composable
fun JoinFamilyScreen(
    store: FamilyStore,
    yourName: String,
    currentFamily: Family?,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
    onJoined: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    // When connected the join list comes from the server; otherwise
    // the local placeholders (exactly as before).
    val available by store.availableFamilies.collectAsState()
    val families = if (store.hasApi) available else placeholderFamilies()
    LaunchedEffect(store.hasApi) {
        if (store.hasApi) store.refreshAvailableFamilies()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Join a family", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (currentFamily != null) {
                Text(
                    "You are already in \"${currentFamily.name}\". Leave it first to join another family.",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))
            } else {
                Text(
                    "Pick a family to join — you join as a Member right away.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (families.isEmpty()) {
                Text(
                    "No families to join right now.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            }
            families.forEach { family ->
                val alreadyHere = currentFamily?.id == family.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // GIF DP: family icon (animated .gif when the backend
                    // delivers an image URL for the family).
                    UserAvatar(
                        imageUrl = null,
                        displayName = family.name,
                        modifier = Modifier.size(48.dp),
                        background = VybeDColors.PurpleFallback,
                        textColor = Color(0xFFB1A6FF),
                        fontSize = 20.sp,
                        shape = RoundedCornerShape(12.dp),
                    )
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
                            text = "Lv.${family.level}  •  ${family.memberCount} members",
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
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (alreadyHere || currentFamily != null) {
                                    VybeDColors.PurpleMid
                                } else {
                                    VybeDColors.Gold
                                },
                            )
                            .clickable {
                                navGuard.tryNavigate {
                                    when {
                                        alreadyHere -> notice("You are already in this family.")
                                        currentFamily != null -> notice("Leave your current family first.")
                                        else -> {
                                            scope.launch {
                                                // Local-only when
                                                // disconnected; when
                                                // connected the server
                                                // decides direct join
                                                // vs pending request.
                                                when (store.joinFamilyOnServer(family, yourName)) {
                                                    FamilyJoinOutcome.JOINED -> {
                                                        notice("Welcome to ${family.name}!")
                                                        onJoined()
                                                    }
                                                    FamilyJoinOutcome.APPLIED -> {
                                                        notice("Request sent — the family will approve it soon.")
                                                    }
                                                    FamilyJoinOutcome.FAILED -> {
                                                        notice("Could not join — try again.")
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (alreadyHere) "Joined" else "Join",
                            color = if (alreadyHere || currentFamily != null) VybeDColors.Muted else Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

// ================= MEMBERS =================

@Composable
fun FamilyMembersScreen(
    family: Family,
    store: FamilyStore,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
) {
    var confirmRemove by remember { mutableStateOf<FamilyMember?>(null) }
    val scope = rememberCoroutineScope()
    val myRole = family.myRole
    val (maxManager, maxAdmin) = roleCapsForLevel(family.level)

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Members (${family.memberCount})", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                "You are ${myRole.label}  •  Lv.${family.level} allows $maxManager Manager, $maxAdmin Admin.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            val sorted = family.members.sortedByDescending { it.role.rank }
            sorted.forEach { member ->
                val canManage = !member.isYou && myRole.rank > member.role.rank
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // GIF DP: member avatar (animated .gif when the
                        // backend delivers an avatar URL).
                        UserAvatar(
                            imageUrl = null,
                            displayName = member.name,
                            modifier = Modifier.size(40.dp),
                            background = VybeDColors.PurpleFallback,
                            textColor = Color(0xFFB1A6FF),
                            fontSize = 17.sp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = member.name + if (member.isYou) " (You)" else "",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "${member.contribution} contribution",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = member.role.label,
                            color = when (member.role) {
                                FamilyRole.OWNER -> VybeDColors.Gold
                                FamilyRole.MANAGER -> Color(0xFF73CFFF)
                                FamilyRole.ADMIN -> Color(0xFF55F0B5)
                                FamilyRole.MEMBER -> VybeDColors.Muted
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VybeDColors.Gold.copy(alpha = 0.12f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    if (canManage) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Promote: Member -> Admin -> Manager (Owner only for Manager).
                            if (member.role == FamilyRole.MEMBER) {
                                if (myRole.rank >= FamilyRole.ADMIN.rank) {
                                    MemberActionButton("Make Admin") {
                                        scope.launch {
                                            if (store.changeRoleOnServer(member.id, FamilyRole.ADMIN)) {
                                                notice("${member.name} is now Admin.")
                                            } else if (store.hasApi) {
                                                notice("Could not make ${member.name} Admin — try again.")
                                            } else {
                                                notice("Admin limit reached for Lv.${family.level} (max $maxAdmin).")
                                            }
                                        }
                                    }
                                }
                                if (myRole == FamilyRole.OWNER) {
                                    MemberActionButton("Make Manager") {
                                        scope.launch {
                                            if (store.changeRoleOnServer(member.id, FamilyRole.MANAGER)) {
                                                notice("${member.name} is now Manager.")
                                            } else if (store.hasApi) {
                                                notice("Could not make ${member.name} Manager — try again.")
                                            } else {
                                                notice("Manager limit reached for Lv.${family.level} (max $maxManager).")
                                            }
                                        }
                                    }
                                }
                            }
                            if (member.role == FamilyRole.ADMIN && myRole == FamilyRole.OWNER) {
                                MemberActionButton("Make Manager") {
                                    scope.launch {
                                        if (store.changeRoleOnServer(member.id, FamilyRole.MANAGER)) {
                                            notice("${member.name} is now Manager.")
                                        } else if (store.hasApi) {
                                            notice("Could not make ${member.name} Manager — try again.")
                                        } else {
                                            notice("Manager limit reached for Lv.${family.level} (max $maxManager).")
                                        }
                                    }
                                }
                            }
                            // Demote: Manager -> Admin, Admin -> Member.
                            if (member.role == FamilyRole.MANAGER && myRole == FamilyRole.OWNER) {
                                MemberActionButton("Remove Manager") {
                                    scope.launch {
                                        if (store.changeRoleOnServer(member.id, FamilyRole.ADMIN)) {
                                            notice("${member.name} is now Admin.")
                                        } else {
                                            notice("Could not change ${member.name}'s role — try again.")
                                        }
                                    }
                                }
                            }
                            if (member.role == FamilyRole.ADMIN) {
                                MemberActionButton("Remove Admin") {
                                    scope.launch {
                                        if (store.changeRoleOnServer(member.id, FamilyRole.MEMBER)) {
                                            notice("${member.name} is now Member.")
                                        } else {
                                            notice("Could not change ${member.name}'s role — try again.")
                                        }
                                    }
                                }
                            }
                            MemberActionButton("Remove", danger = true) {
                                confirmRemove = member
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    val toRemove = confirmRemove
    if (toRemove != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = null },
            title = { Text("Remove ${toRemove.name}?", color = Color.White) },
            text = {
                Text(
                    "${toRemove.name} will leave the family.",
                    color = VybeDColors.Muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            if (store.removeMemberOnServer(toRemove.id)) {
                                notice("${toRemove.name} removed.")
                            } else {
                                notice("Could not remove ${toRemove.name} — try again.")
                            }
                        }
                        confirmRemove = null
                    },
                ) { Text("Remove", color = VybeDColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemove = null }) {
                    Text("Cancel", color = VybeDColors.Muted)
                }
            },
            containerColor = VybeDColors.PurpleMid,
        )
    }
}

@Composable
private fun MemberActionButton(
    label: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (danger) VybeDColors.Danger.copy(alpha = 0.18f)
                else VybeDColors.Gold.copy(alpha = 0.15f),
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (danger) VybeDColors.Danger else VybeDColors.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

// ================= JOIN REQUESTS =================

@Composable
fun FamilyJoinRequestsScreen(
    family: Family,
    store: FamilyStore,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
) {
    val myRole = family.myRole
    val canAct = myRole.rank >= FamilyRole.ADMIN.rank
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Join requests (${family.joinRequests.size})", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (!canAct) {
                Text(
                    "Only the Owner, Manager or Admin can accept requests — you are ${myRole.label}.",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            if (family.joinRequests.isEmpty()) {
                Text(
                    "No pending join requests.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                family.joinRequests.forEach { request ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // GIF DP: join-request avatar (animated .gif when
                        // the backend delivers an avatar URL).
                        UserAvatar(
                            imageUrl = null,
                            displayName = request.name,
                            modifier = Modifier.size(40.dp),
                            background = VybeDColors.PurpleFallback,
                            textColor = Color(0xFFB1A6FF),
                            fontSize = 17.sp,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = request.name,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (request.note.isNotBlank()) {
                                Text(
                                    text = request.note,
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        if (canAct) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VybeDColors.Gold)
                                    .clickable {
                                        navGuard.tryNavigate {
                                            scope.launch {
                                                if (store.resolveJoinRequestOnServer(request.id, true)) {
                                                    notice("${request.name} joined the family.")
                                                } else {
                                                    notice("Could not accept — try again.")
                                                }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Accept",
                                    color = Color.Black,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VybeDColors.Danger.copy(alpha = 0.18f))
                                    .clickable {
                                        navGuard.tryNavigate {
                                            scope.launch {
                                                if (store.resolveJoinRequestOnServer(request.id, false)) {
                                                    notice("Request from ${request.name} deleted.")
                                                } else {
                                                    notice("Could not delete — try again.")
                                                }
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Delete",
                                    color = VybeDColors.Danger,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

// ================= MONTHLY RANKING =================

@Composable
fun FamilyMonthlyRankingScreen(
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
    onFamilyClick: (Family) -> Unit,
) {
    val ranked = placeholderFamilies().sortedByDescending { it.monthlyPoints() }
    val topThree = ranked.take(3)
    val rest = ranked.drop(3)
    val ranks = placeholderFamilyRanks()

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Monthly ranking", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                "This month's families, ranked by points (level, members and EXP). Tap a family to open it.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Podium — reuse the Top families podium.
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
                        onClick = { navGuard.tryNavigate { onFamilyClick(topThree[1]) } },
                    )
                }
                if (topThree.isNotEmpty()) {
                    PodiumPlace(
                        family = ranks.first { it.name == topThree[0].name },
                        rank = 1,
                        onClick = { navGuard.tryNavigate { onFamilyClick(topThree[0]) } },
                    )
                }
                if (topThree.size > 2) {
                    PodiumPlace(
                        family = ranks.first { it.name == topThree[2].name },
                        rank = 3,
                        onClick = { navGuard.tryNavigate { onFamilyClick(topThree[2]) } },
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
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
                    "Monthly points",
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
            Spacer(modifier = Modifier.height(8.dp))
            rest.forEachIndexed { index, family ->
                FamilyRankRow(
                    rank = index + 4,
                    family = ranks.first { it.name == family.name },
                    onClick = { navGuard.tryNavigate { onFamilyClick(family) } },
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${family.monthlyPoints()} points this month",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 4.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

// ================= FAMILY WALLET =================

@Composable
fun FamilyWalletScreen(
    family: Family,
    store: FamilyStore,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
) {
    var recipient by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    // When connected, the transfer history comes from the server.
    LaunchedEffect(family.id) {
        if (store.hasApi) store.refreshTransfersFromServer()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        FamilySubHeader("Family wallet", navGuard, onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // Balance card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Wallet,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Family balance",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${family.walletBalance} coins",
                    color = VybeDColors.Gold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    "Earned from check-ins, wheel wins and task rewards.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // Send coins
            Text(
                "Send coins to a member",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = recipient,
                onValueChange = { recipient = it },
                placeholder = { Text("Member name", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = familyFieldColors(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                placeholder = { Text("Amount in coins", color = VybeDColors.Muted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                colors = familyFieldColors(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate {
                            val amount = amountText.toLongOrNull()
                            when {
                                recipient.isBlank() -> notice("Enter the member's name.")
                                amount == null || amount <= 0L -> notice("Enter an amount above 0.")
                                amount > family.walletBalance -> notice("Not enough balance (${family.walletBalance} coins).")
                                else -> {
                                    scope.launch {
                                        if (store.sendCoinsOnServer(recipient.trim(), amount)) {
                                            amountText = ""
                                            notice("Sent $amount coins to ${recipient.trim()}.")
                                        } else {
                                            notice("Could not send — check the amount.")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Send coins",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // Transfers
            Text(
                "Transfers",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (family.transfers.isEmpty()) {
                Text(
                    "No transfers yet.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                family.transfers.forEach { transfer ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = VybeDColors.Gold,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = transfer.label,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = transfer.time,
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = (if (transfer.amount >= 0) "+" else "") + "${transfer.amount}",
                            color = if (transfer.amount >= 0) VybeDColors.OnlineGreen else VybeDColors.Danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
