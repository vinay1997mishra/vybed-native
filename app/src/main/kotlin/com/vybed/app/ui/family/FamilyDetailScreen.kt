package com.vybed.app.ui.family

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.placeholderRooms
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Family detail — Phase 4.
 *
 * HOME / TRENDS tabs (Flutter `family_detail_screen.dart` parity):
 * HOME — level + EXP bar, rank, top members, family room card,
 * lucky wheel (level-scaled prizes, 3 spins/day, result recorded),
 * daily check-in (once per day), tasks (progress moves only through
 * real local actions, claim pays into the family wallet).
 * TRENDS — local posts, like / comment (counts), create post.
 *
 * When [family] is a placeholder family the user has not joined,
 * member-only actions (wheel, check-in, tasks, posting, liking)
 * show a notice and the Join button is offered instead.
 *
 * Server wiring (Batch 1d): when the store has a [BackendApi]
 * attached, opening the screen refreshes HOME detail + tasks from
 * the server, opening the TRENDS tab refreshes the feed, and
 * check-in / wheel / post / like / room-visit minutes go through
 * the server first (local behaviour is kept when disconnected and
 * whenever the server does not answer). Commenting has no text
 * field here, so it stays local — the server comment call needs
 * text (see the audit §5.12).
 */
@Composable
fun FamilyDetailScreen(
    family: Family,
    isMember: Boolean,
    store: FamilyStore,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
    onJoin: (Family) -> Unit,
    onOpenRoom: (RoomItem) -> Unit,
    onOpenMembers: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenWeekly: () -> Unit,
    onOpenRequests: () -> Unit,
    /** Batch 2: rules / rename / monthly / records shortcuts. */
    onOpenRules: () -> Unit = {},
    onOpenRename: () -> Unit = {},
    onOpenMonthly: () -> Unit = {},
    onOpenRecords: () -> Unit = {},
) {
    var tab by remember { mutableStateOf(0) } // 0 = HOME, 1 = TRENDS
    var showRoomPicker by remember { mutableStateOf(false) }
    var postDraft by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    // When connected, refresh HOME detail + tasks from the server on
    // open (a no-op when disconnected or for a family that is not
    // mine — the store only ever merges into my family).
    LaunchedEffect(family.id) {
        if (store.hasApi) {
            store.refreshDetailFromServer(family.id)
            store.refreshTasksFromServer()
        }
    }
    // When connected, refresh the Trends feed when the tab opens.
    LaunchedEffect(tab) {
        if (tab == 1 && store.hasApi) {
            store.refreshTrendsFromServer(family.id)
        }
    }

    val rank = placeholderFamilies()
        .sortedByDescending { it.monthlyPoints() }
        .indexOfFirst { it.id == family.id }
        .let { if (it >= 0) it + 1 else null }
    val expNeeded = expForNextLevel(family.level)
    val expFraction = if (family.level >= 50) {
        1f
    } else {
        (family.exp.toFloat() / expNeeded.toFloat()).coerceIn(0f, 1f)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ---- Header: back + name + tag ----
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
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = family.name,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (family.tag.isNotBlank()) {
                    Text(
                        text = "[${family.tag}]  ${family.motto}",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (isMember) {
                Text(
                    text = family.myRole.label,
                    color = VybeDColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VybeDColors.Gold.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // ---- Join banner for non-members ----
        if (!isMember) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable { navGuard.tryNavigate { onJoin(family) } }
                    .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Join this family",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // ---- HOME / TRENDS tabs ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            FamilyTabButton(
                label = "HOME",
                selected = tab == 0,
                onClick = { navGuard.tryNavigate { tab = 0 } },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            FamilyTabButton(
                label = "TRENDS",
                selected = tab == 1,
                onClick = { navGuard.tryNavigate { tab = 1 } },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            if (tab == 0) {
                // ---- Level + EXP ----
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.Gold.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Lv.${family.level}",
                            color = VybeDColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row {
                            Text(
                                text = "Level ${family.level}",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = if (rank != null) "Rank #$rank" else "Not ranked",
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { expFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = VybeDColors.Gold,
                            trackColor = VybeDColors.PurpleMid,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (family.level >= 50) {
                                "Max level reached"
                            } else {
                                "${family.exp} / $expNeeded EXP to Lv.${family.level + 1}"
                            },
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                // ---- Family room card ----
                FamilyRoomCard(
                    family = family,
                    isMember = isMember,
                    onOpenRoom = { room ->
                        store.recordRoomVisit()
                        // The room reports stay-minutes to the server
                        // (1 minute per visit, from this screen; the
                        // room itself reports ongoing minutes). A
                        // no-op when disconnected.
                        scope.launch { store.reportTaskProgressOnServer("stay", 1) }
                        // onOpenRoom is already NavGuard-guarded by HomeShell.
                        onOpenRoom(room)
                    },
                    onLinkRoom = { showRoomPicker = true },
                    notice = notice,
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (showRoomPicker) {
                    Text(
                        "Link a room as the family room:",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    placeholderRooms().forEach { room ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleCard)
                                .clickable {
                                    navGuard.tryNavigate {
                                        store.linkRoom(room.id, room.name)
                                        showRoomPicker = false
                                        notice("Family room set to ${room.name}.")
                                    }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.MeetingRoom,
                                contentDescription = null,
                                tint = VybeDColors.Gold,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = room.name,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${room.online} online",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // ---- Check-in + lucky wheel ----
                Row(modifier = Modifier.fillMaxWidth()) {
                    // Check-in
                    val checkedIn = isMember && store.checkedInToday()
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (checkedIn) VybeDColors.PurpleMid
                                else VybeDColors.Gold,
                            )
                            .clickable {
                                navGuard.tryNavigate {
                                    if (!isMember) {
                                        notice("Join this family to check in.")
                                    } else {
                                        scope.launch {
                                            val award = store.checkInOnServer()
                                            if (award != null) {
                                                notice(
                                                    "Checked in! +$award coins" +
                                                        if (!store.hasApi) ", +50 EXP." else ".",
                                                )
                                            } else {
                                                notice("Already checked in today.")
                                            }
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (checkedIn) VybeDColors.Muted else Color.Black,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (checkedIn) "Checked in" else "Daily check-in",
                                color = if (checkedIn) VybeDColors.Muted else Color.Black,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    // Lucky wheel — non-members see the same 1-spin-a-day
                    // rule as the store (WHEEL_SPINS_PER_DAY = 1).
                    val spinsLeft = if (isMember) store.spinsLeftToday() else 1
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VybeDColors.PurpleMid)
                            .border(
                                1.dp,
                                VybeDColors.Gold.copy(alpha = 0.5f),
                                RoundedCornerShape(14.dp),
                            )
                            .clickable {
                                navGuard.tryNavigate {
                                    if (!isMember) {
                                        notice("Join this family to spin the wheel.")
                                        return@tryNavigate
                                    }
                                    scope.launch {
                                        val prize = store.spinWheelOnServer()
                                        if (prize != null) {
                                            notice("Lucky wheel: you won $prize coins!")
                                        } else {
                                            notice("No spins left today — come back tomorrow.")
                                        }
                                    }
                                }
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Casino,
                                contentDescription = null,
                                tint = VybeDColors.Gold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Lucky wheel ($spinsLeft left)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
                if (family.lastWheelPrize.isNotBlank() && isMember) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Last win: ${family.lastWheelPrize}",
                        color = VybeDColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))

                // ---- Top members ----
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Top members",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (isMember) {
                        Text(
                            "See all",
                            color = VybeDColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable {
                                navGuard.tryNavigate { onOpenMembers() }
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val topMembers = family.members.sortedByDescending { it.contribution }.take(3)
                if (topMembers.isEmpty()) {
                    Text(
                        "No members yet.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                } else {
                    topMembers.forEachIndexed { index, member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleCard)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#${index + 1}",
                                color = VybeDColors.Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.width(28.dp),
                            )
                            // GIF DP: member avatar (animated .gif when
                            // the backend delivers an avatar URL).
                            UserAvatar(
                                imageUrl = null,
                                displayName = member.name,
                                modifier = Modifier.size(36.dp),
                                background = VybeDColors.PurpleFallback,
                                textColor = Color(0xFFB1A6FF),
                                fontSize = 16.sp,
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
                                    text = member.role.label,
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                text = "${member.contribution} EXP",
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                // ---- Tasks ----
                Text(
                    "Family tasks",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (!isMember) {
                    Text(
                        "Join this family to do tasks and claim rewards.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                } else {
                    family.tasks.forEach { task ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleCard)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${task.progress}/${task.target}  •  Reward ${task.rewardCoins} coins",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            task.claimed -> VybeDColors.PurpleMid
                                            task.done -> VybeDColors.Gold
                                            else -> VybeDColors.PurpleMid
                                        },
                                    )
                                    .clickable {
                                        navGuard.tryNavigate {
                                            if (task.claimed) {
                                                notice("Reward already claimed.")
                                            } else if (task.done) {
                                                if (store.claimTask(task.id)) {
                                                    notice("Claimed ${task.rewardCoins} coins!")
                                                }
                                            } else {
                                                notice("Not finished yet (${task.progress}/${task.target}).")
                                            }
                                        }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = when {
                                        task.claimed -> "Claimed"
                                        task.done -> "Claim"
                                        else -> "${task.progress}/${task.target}"
                                    },
                                    color = if (task.done && !task.claimed) Color.Black else VybeDColors.Muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))

                // ---- Member shortcuts ----
                if (isMember) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FamilyShortcutButton(
                            label = "Members (${family.memberCount})",
                            onClick = { navGuard.tryNavigate { onOpenMembers() } },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FamilyShortcutButton(
                            label = "Wallet (${family.walletBalance})",
                            onClick = { navGuard.tryNavigate { onOpenWallet() } },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FamilyShortcutButton(
                            label = "Requests (${family.joinRequests.size})",
                            onClick = { navGuard.tryNavigate { onOpenRequests() } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FamilyShortcutButton(
                            label = "Vault (%,d)".format(family.vaultBalance),
                            onClick = { navGuard.tryNavigate { onOpenVault() } },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FamilyShortcutButton(
                            label = "Weekly rewards",
                            onClick = { navGuard.tryNavigate { onOpenWeekly() } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Batch 2: rules / rename / monthly / records.
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FamilyShortcutButton(
                            label = "Rules",
                            onClick = { navGuard.tryNavigate { onOpenRules() } },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FamilyShortcutButton(
                            label = "Rename",
                            onClick = { navGuard.tryNavigate { onOpenRename() } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FamilyShortcutButton(
                            label = "Monthly",
                            onClick = { navGuard.tryNavigate { onOpenMonthly() } },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FamilyShortcutButton(
                            label = "Records",
                            onClick = { navGuard.tryNavigate { onOpenRecords() } },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            } else {
                // ================= TRENDS =================
                if (isMember) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = postDraft,
                            onValueChange = { postDraft = it },
                            placeholder = { Text("Share something with the family…", color = VybeDColors.Muted) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedContainerColor = VybeDColors.PurpleMid,
                                unfocusedContainerColor = VybeDColors.PurpleMid,
                                focusedIndicatorColor = VybeDColors.Gold,
                                unfocusedIndicatorColor = VybeDColors.PurpleLight,
                                cursorColor = VybeDColors.Gold,
                            ),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                navGuard.tryNavigate {
                                    if (postDraft.isBlank()) {
                                        notice("Write something first.")
                                    } else {
                                        scope.launch {
                                            if (store.addPostOnServer(postDraft)) {
                                                postDraft = ""
                                                notice("Posted in Trends.")
                                            } else {
                                                notice("Could not post — try again.")
                                            }
                                        }
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Send,
                                contentDescription = "Post",
                                tint = VybeDColors.Gold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (family.posts.isEmpty()) {
                    Text(
                        "No posts yet — be the first to share something.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                } else {
                    family.posts.forEach { post ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleCard)
                                .padding(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // GIF DP: post-author avatar (animated .gif
                                // when the backend delivers an avatar URL).
                                UserAvatar(
                                    imageUrl = null,
                                    displayName = post.author,
                                    modifier = Modifier.size(32.dp),
                                    background = VybeDColors.PurpleFallback,
                                    textColor = Color(0xFFB1A6FF),
                                    fontSize = 14.sp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = post.author,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = post.time,
                                        color = VybeDColors.Muted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = post.text,
                                color = Color.White,
                                fontSize = 14.sp,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    modifier = Modifier.clickable {
                                        navGuard.tryNavigate {
                                            if (!isMember) {
                                                notice("Join this family to like posts.")
                                            } else {
                                                scope.launch { store.toggleLikeOnServer(post.id) }
                                            }
                                        }
                                    },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (post.likedByYou) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (post.likedByYou) Color(0xFFFF7AB8) else VybeDColors.Muted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${post.likes}",
                                        color = VybeDColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                                Spacer(modifier = Modifier.width(20.dp))
                                Row(
                                    modifier = Modifier.clickable {
                                        navGuard.tryNavigate {
                                            if (!isMember) {
                                                notice("Join this family to comment.")
                                            } else {
                                                store.addComment(post.id)
                                                notice("Comment added.")
                                            }
                                        }
                                    },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ChatBubbleOutline,
                                        contentDescription = "Comment",
                                        tint = VybeDColors.Muted,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${post.comments}",
                                        color = VybeDColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun FamilyTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) VybeDColors.Gold else VybeDColors.PurpleMid,
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun FamilyShortcutButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleMid)
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun FamilyRoomCard(
    family: Family,
    isMember: Boolean,
    onOpenRoom: (RoomItem) -> Unit,
    onLinkRoom: () -> Unit,
    notice: (String) -> Unit,
) {
    val linkedRoom = family.roomId?.let { id ->
        placeholderRooms().firstOrNull { it.id == id }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.MeetingRoom,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Family room",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                tint = VybeDColors.Muted,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (linkedRoom != null) {
            Text(
                text = linkedRoom.name,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${linkedRoom.online} online  •  ${linkedRoom.seatCount} seats",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        if (!isMember) {
                            notice("Join this family to enter its room.")
                        } else {
                            onOpenRoom(linkedRoom)
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Enter room",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        } else {
            Text(
                "No family room linked yet.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable {
                        if (!isMember) {
                            notice("Join this family to link a room.")
                        } else {
                            onLinkRoom()
                        }
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Link a room",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}
