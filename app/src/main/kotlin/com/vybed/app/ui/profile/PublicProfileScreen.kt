package com.vybed.app.ui.profile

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CurrentRoom
import com.vybed.app.data.api.UserProfile
import kotlinx.coroutines.launch
import com.vybed.app.ui.components.AnimatedVipFrame
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.components.vipFrameIsAnimated
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.me.VipData
import com.vybed.app.ui.cp.cpProgress
import com.vybed.app.ui.cp.cpTargetForLevel
import com.vybed.app.ui.me.FriendsStore
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.theme.VybeDColors

/**
 * Public profile — Batch 2, part 1 (LOCAL UI, no backend call here).
 *
 * Dart reference (read-only): `screens/profile_screen.dart`
 * `PublicProfileScreen` (`:1071`). Behaviour ported:
 * - Cover photo header (`:1092,1161`) + avatar circle (`:1746`,
 *   GIF DP via [UserAvatar]; initial tile until the backend delivers
 *   a cover/avatar URL — never an emoji fallback).
 * - `_publicId` / `_copyPublicId` (`:1213,1221,3133`): internal ID,
 *   "Hidden" when the user hides it and the viewer is not the owner.
 * - `_toggleFollow` (`:1378`): Follow / Following button.
 * - `_openChat` (`:1423`): Chat button (not shown for self).
 * - `_profileMoreMenu` (`:1452,1535,1598`): Report user / Block this user.
 * - `_roomOnlineChip` / `_openCurrentRoom` (`:1690,1704`): "Room" chip
 *   when the user is in a room now.
 * - `_medalStrip` (`:1784`): horizontal medal circles.
 * - `_profileTab` (`:1817`): stats row + bio + country.
 * - `_intimacyTab` (`:2382–2877`): CP partner card, intimacy, love
 *   days, level progress (150M→250M→+100M targets, see CpLevelMath).
 *
 * This screen also unblocks the Blocklist row-tap (audit §6 row 65):
 * a blocked user opens here. The Blocklist screen itself is owned by
 * another worker.
 *
 * Data arrives through [PublicProfileData]; the coordinator fills it
 * from `BackendApi.userProfile` / `socialStats` / `medals` /
 * `cpState` at connect time. No live call is made here.
 */

/** Report reasons — Flutter `_reportUser` (`profile_screen.dart:1452`). */
val PROFILE_REPORT_REASONS: List<String> = listOf(
    "Harassment or abuse",
    "Inappropriate content",
    "Spam or scam",
    "Fake profile",
    "Safety concern",
    "Other",
)

/** Follow button label — Flutter follow button (`profile_screen.dart:1378`). */
fun followButtonLabel(isFollowing: Boolean): String =
    if (isFollowing) "Following" else "Follow"

/**
 * Public ID shown on the profile — Flutter `_publicId`
 * (`profile_screen.dart:1213`): hidden for other viewers when the
 * user hides it; the internal ID otherwise (never padded).
 */
fun publicIdDisplay(publicId: String?, isIdHidden: Boolean, isSelf: Boolean): String {
    if (isIdHidden && !isSelf) return "Hidden"
    return publicId?.trim().orEmpty()
}

/**
 * Presence TTL for the Room chip — same 30s window the backend uses
 * to decide who counts as online in a room (`ROOM_PRESENCE_TTL_MS`).
 * The member heartbeat (`updated_at`) refreshes every few seconds
 * while the user is actually in the room, so anything older means
 * they left or closed the app: the chip must NOT show.
 */
const val ROOM_CHIP_PRESENCE_TTL_MS: Long = 30_000L

/**
 * The current room only when its heartbeat is fresh; null for a
 * missing room, a blank id, a missing/zero heartbeat, or a stale
 * membership row. Fail closed: no proof of presence, no chip.
 */
fun freshCurrentRoom(room: CurrentRoom?, nowMs: Long): CurrentRoom? {
    if (room == null || room.roomId.isNullOrBlank()) return null
    if (room.updatedAt <= 0L) return null
    if (nowMs - room.updatedAt > ROOM_CHIP_PRESENCE_TTL_MS) return null
    return room
}

/** Everything the public profile shows, filled in by the coordinator. */
data class PublicProfileData(
    val profile: UserProfile,
    val isSelf: Boolean = false,
    val isFollowing: Boolean = false,
    val isMutual: Boolean = false,
    val isBlocked: Boolean = false,
    val isIdHidden: Boolean = false,
    val followersCount: Long = 0,
    val followingCount: Long = 0,
    val wealthLevel: Int = 0,
    val charmLevel: Int = 0,
    val visitorsCount: Long = 0,
    val medals: List<String> = emptyList(),
    val coverImageUrl: String? = null,
    val avatarImageUrl: String? = null,
    val currentRoomId: String? = null,
    val currentRoomName: String? = null,
    val cpPartnerName: String? = null,
    val cpPartnerAvatarUrl: String? = null,
    val cpLevel: Int = 0,
    val cpIntimacy: Long = 0,
    val cpLoveDays: Int = 0,
)

private enum class ProfileTab(val label: String) {
    PROFILE("Profile"),
    INTIMACY("Intimacy"),
}

@Composable
fun PublicProfileScreen(
    data: PublicProfileData,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onFollowToggle: () -> Unit = {},
    onOpenChat: () -> Unit = {},
    onReport: (String) -> Unit = {},
    onBlockToggle: () -> Unit = {},
    onOpenRoom: (String) -> Unit = {},
    onOpenPartner: () -> Unit = {},
    onCopyPublicId: (String) -> Unit = {},
) {
    val profile = data.profile
    val name = profile.displayName?.ifBlank { "User" } ?: "User"
    var tab by remember { mutableStateOf(ProfileTab.PROFILE) }
    var menuOpen by remember { mutableStateOf(false) }
    var reportOpen by remember { mutableStateOf(false) }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            // ---- Cover + header ----
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(VybeDColors.PurpleMid),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 12.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = ::goBack) {
                            Icon(
                                imageVector = Icons.Default.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (!data.isSelf) {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "More",
                                        tint = Color.White,
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Report user") },
                                        onClick = {
                                            menuOpen = false
                                            reportOpen = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (data.isBlocked) "Unblock this user" else "Block this user")
                                        },
                                        onClick = {
                                            menuOpen = false
                                            navGuard.tryNavigate { onBlockToggle() }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ---- Avatar + name + ID ----
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Profile-card animation on the real ID: the VIP
                    // frame rides the avatar automatically with the
                    // level (animated VIP5-18, still gold ring VIP1-4).
                    val vipLevel = (profile.vipLevel ?: 0).coerceIn(0, VipData.MAX_LEVEL)
                    Box(modifier = Modifier.padding(top = 0.dp)) {
                        if (vipFrameIsAnimated(vipLevel)) {
                            AnimatedVipFrame(vipLevel = vipLevel, size = 112.dp) {
                                UserAvatar(
                                    imageUrl = data.avatarImageUrl,
                                    displayName = name,
                                    modifier = Modifier.size(88.dp),
                                    background = VybeDColors.PurpleFallback,
                                    textColor = Color(0xFFB1A6FF),
                                    fontSize = 34.sp,
                                    shape = CircleShape,
                                )
                            }
                        } else {
                            UserAvatar(
                                imageUrl = data.avatarImageUrl,
                                displayName = name,
                                modifier = Modifier
                                    .size(96.dp)
                                    .then(
                                        if (vipLevel > 0) {
                                            Modifier.border(2.dp, VybeDColors.Gold, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    ),
                                background = VybeDColors.PurpleFallback,
                                textColor = Color(0xFFB1A6FF),
                                fontSize = 36.sp,
                                shape = CircleShape,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Name colour comes with the level (VIP5-17 solid,
                    // VIP18 gold-to-red gradient); white below VIP5.
                    val nameGradient = VipData.nameGradientArgbForLevel(vipLevel)
                    val nameColour = VipData.nameColourArgbForLevel(vipLevel)
                    if (nameGradient != null) {
                        Text(
                            text = name,
                            style = TextStyle(
                                brush = Brush.horizontalGradient(
                                    nameGradient.map { Color(it) },
                                ),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        Text(
                            text = name,
                            color = nameColour?.let { Color(it) } ?: Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val publicId = publicIdDisplay(profile.publicId, data.isIdHidden, data.isSelf)
                    if (publicId.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "ID $publicId",
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable {
                                navGuard.tryNavigate { onCopyPublicId(publicId) }
                            },
                        )
                    }
                    if (vipLevel > 0) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "VIP $vipLevel · ${VipData.levelName(vipLevel)} · " +
                                VipCatalog.animalForLevel(vipLevel),
                            color = VybeDColors.Gold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (data.currentRoomId != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        // Room chip — Flutter `_roomOnlineChip` (:1690).
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White)
                                .clickable {
                                    navGuard.tryNavigate { onOpenRoom(data.currentRoomId) }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(VybeDColors.OnlineGreen, CircleShape),
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = "Room${data.currentRoomName?.let { " · $it" } ?: ""}",
                                color = Color(0xFF27C66B),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    if (!data.isSelf) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(VybeDColors.Gold)
                                    .clickable { navGuard.tryNavigate { onFollowToggle() } }
                                    .padding(horizontal = 22.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = followButtonLabel(data.isFollowing),
                                    color = Color.Black,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(VybeDColors.PurpleCard)
                                    .clickable { navGuard.tryNavigate { onOpenChat() } }
                                    .padding(horizontal = 22.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Chat",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // ---- Medal strip ----
            item {
                Spacer(modifier = Modifier.height(16.dp))
                if (data.medals.isNotEmpty()) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(data.medals) { medal ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF221B38)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = medal.firstOrNull()?.uppercase() ?: "?",
                                    color = Color(0xFF50D8FF),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // ---- Stats row ----
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ProfileStat("Followers", data.followersCount)
                    ProfileStat("Following", data.followingCount)
                    ProfileStat("Wealth", data.wealthLevel.toLong())
                    ProfileStat("Charm", data.charmLevel.toLong())
                    ProfileStat("Visitors", data.visitorsCount)
                }
            }

            // ---- Tabs: Profile / Intimacy ----
            item {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProfileTab.entries.forEach { item ->
                        val selected = item == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                                )
                                .clickable { tab = item }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = item.label,
                                color = if (selected) Color.Black else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (tab == ProfileTab.PROFILE) {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        val bio = profile.bio?.trim().orEmpty()
                        if (bio.isNotEmpty()) {
                            Text(text = bio, color = Color.White, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        val country = profile.countryName?.trim().orEmpty()
                        Text(
                            text = if (country.isEmpty()) "Country: -" else "Country: $country",
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            } else {
                item {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        val partner = data.cpPartnerName
                        if (partner.isNullOrBlank()) {
                            Text(
                                text = "No CP partner.",
                                color = VybeDColors.Muted,
                                fontSize = 14.sp,
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UserAvatar(
                                    imageUrl = data.cpPartnerAvatarUrl,
                                    displayName = partner,
                                    modifier = Modifier.size(48.dp),
                                    background = VybeDColors.PurpleFallback,
                                    textColor = Color(0xFFB1A6FF),
                                    fontSize = 20.sp,
                                    shape = CircleShape,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = partner,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "CP Lv.${data.cpLevel} · ${data.cpLoveDays} love days",
                                        color = VybeDColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                                if (!data.isSelf) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(VybeDColors.PurpleCard)
                                            .clickable {
                                                navGuard.tryNavigate { onOpenPartner() }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "View",
                                            color = VybeDColors.Gold,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            val target = cpTargetForLevel(data.cpLevel)
                            Text(
                                text = "Intimacy ${data.cpIntimacy} / $target",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { cpProgress(data.cpIntimacy, target) },
                                modifier = Modifier.fillMaxWidth().height(6.dp),
                                color = VybeDColors.Gold,
                                trackColor = VybeDColors.PurpleMid,
                            )
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }

        if (reportOpen) {
            ReportReasonDialog(
                onDismiss = { reportOpen = false },
                onPick = { reason ->
                    reportOpen = false
                    navGuard.tryNavigate { onReport(reason) }
                },
            )
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: Long) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value.toString(),
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
        )
        Text(text = label, color = VybeDColors.Muted, fontSize = 11.sp)
    }
}

@Composable
private fun ReportReasonDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .clip(RoundedCornerShape(16.dp))
                .background(VybeDColors.PurpleMid)
                .padding(16.dp),
        ) {
            Text(
                text = "Report user",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(10.dp))
            for (reason in PROFILE_REPORT_REASONS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onPick(reason) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                ) {
                    Text(text = reason, color = Color.White, fontSize = 14.sp)
                }
            }
        }
    }
}

/**
 * Entry-point host for [PublicProfileScreen] (Batch 2 integration):
 * given a user id (+ local fallback name/id/avatar), fetches the
 * server profile when connected (`userProfile`, Batch 1 wiring) and
 * otherwise shows a locally-built profile — the screen is never
 * blank. Follow/block toggle locally and call the server when
 * connected. Block state loads from the shared [BlocklistStore]
 * (local first, then the server list when connected), and blocking
 * also writes the store, unfollows the user and removes the friend
 * row — so the block shows up in Settings → Blocklist and the
 * follow/friend are gone everywhere, not just on this toggle.
 * Chat opens via [onOpenChat] with the user id.
 */
@Composable
fun PublicProfileHost(
    userId: String,
    displayName: String? = null,
    publicId: String? = null,
    avatarKey: String? = null,
    navGuard: NavGuard,
    backendApi: BackendApi? = null,
    myUserId: String? = null,
    onBack: () -> Unit,
    onOpenChat: (String) -> Unit = {},
    onOpenRoom: (String) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var data by remember(userId) { mutableStateOf<PublicProfileData?>(null) }
    var following by remember(userId) { mutableStateOf(false) }
    var blocked by remember(userId) { mutableStateOf(false) }

    LaunchedEffect(userId, backendApi) {
        // Block state load (gap b): the local store first (instant),
        // then the server list when connected — the toggle must show
        // the true state, not just what this device remembers.
        val store = BlocklistStore.get(context)
        blocked = store.isBlocked(userId)
        val uid = myUserId
        if (backendApi != null && !uid.isNullOrBlank()) {
            runCatching { store.refreshFromServer(backendApi, uid) }
            blocked = store.isBlocked(userId)
        }
        val response = backendApi?.let {
            runCatching { it.userProfile(userId) }.getOrNull()
                ?.takeIf { r -> r.ok }
        }
        val fetched = response?.user
        // Room chip only on fresh presence: a stale membership row
        // (left the room / app closed) must never show the chip.
        val room = freshCurrentRoom(response?.currentRoom, System.currentTimeMillis())
        data = PublicProfileData(
            profile = fetched ?: UserProfile(
                id = userId,
                publicId = publicId,
                displayName = displayName,
                avatarKey = avatarKey,
            ),
            isFollowing = following,
            isBlocked = blocked,
            currentRoomId = room?.roomId,
            currentRoomName = room?.roomName,
        )
    }

    val current = data
    if (current == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "Loading profile…", color = Color.White, fontSize = 14.sp)
        }
        return
    }
    PublicProfileScreen(
        data = current.copy(isFollowing = following, isBlocked = blocked),
        navGuard = navGuard,
        onBack = onBack,
        onFollowToggle = {
            following = !following
            val uid = myUserId
            if (backendApi != null && !uid.isNullOrBlank()) {
                scope.launch {
                    runCatching { backendApi.setUserFollow(uid, userId, following) }
                }
            }
        },
        onOpenChat = { onOpenChat(userId) },
        onBlockToggle = {
            blocked = !blocked
            val uid = myUserId
            val store = BlocklistStore.get(context)
            if (blocked) {
                // Gap a: blocking also unfollows the user and removes
                // the friend row — here and on the server.
                following = false
                FriendsStore(context).removeFriend(userId)
                store.block(
                    userId,
                    current.profile.displayName ?: "VybeD User",
                    current.profile.publicId ?: userId,
                )
            } else {
                store.unblock(userId)
            }
            if (backendApi != null && !uid.isNullOrBlank()) {
                scope.launch {
                    runCatching { backendApi.setUserBlocked(uid, userId, blocked) }
                    if (blocked) {
                        runCatching { backendApi.setUserFollow(uid, userId, false) }
                    }
                }
            }
        },
        onOpenRoom = onOpenRoom,
    )
}
