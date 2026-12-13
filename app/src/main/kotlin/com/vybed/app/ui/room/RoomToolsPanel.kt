package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/** Every Basic Tools item (Dart `_showRoomTools` parity). */
enum class RoomTool(val label: String) {
    LUCKY_NUMBER_GAME("Lucky Number Game"),
    RED_POCKET("Red Pocket (LP)"),
    SOUND("Sound"),
    // BGM upar, Sound ke baad (Mr. Wrong, 2026-12-14: BGM option
    // kaha gaya — pehle ye grid ke aakhir me daba tha, dikhta nahi tha).
    BGM("BGM"),
    ROOM_MODE("Room mode"),
    ROOM_THEME("Room theme"),
    BLOCK_EFFECTS("Block effects"),
    SEAT("Seat"),
    PRIVATE_ROOM("Password Room"),
    COUNTER("Counter"),
    PUBLIC_SCREEN("Public Screen"),
    SETTING("Setting"),
    REPORT("Report"),
    LAUNCH_EVENT("Launch event"),
    LUCKY_NUMBER("Lucky number"),
    VIP_ONLY_ROOM("VIP-only Room"),
    CHAT_CLEAR("Chat clear"),
    MESSAGES("Messages"),
    // Batch 2 part 3 — score list, join-request review, room
    // blacklist, rocket level page.
    SCORE_LIST("Score list"),
    JOIN_REQUESTS("Join requests"),
    ROOM_BLACKLIST("Blacklist"),
    ROCKET_LEVEL("Rocket level"),
    // Room Owner Panel (Mr. Wrong, 2026-12-08): delete + ban live ONLY
    // here, owner-only — a non-owner never sees this tile (filtered
    // out below when `viewModel.isRoomOwner` is false).
    OWNER_PANEL("Owner panel"),
    PHOTO("Photo"),
}

/**
 * Basic Tools panel — Phase 3 part B, LOCAL ONLY.
 *
 * 5-column grid, semi-transparent (Dart parity). EVERY item does
 * something — opens its sheet/page or toggles local state. Nothing
 * here shows a "comes later" notice.
 */
@Composable
fun RoomToolsPanel(
    viewModel: RoomViewModel,
    onTool: (RoomTool) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    fun iconFor(tool: RoomTool): ImageVector = when (tool) {
        RoomTool.LUCKY_NUMBER_GAME -> Icons.Default.Casino
        RoomTool.RED_POCKET -> Icons.Default.MarkChatUnread
        RoomTool.SOUND -> if (uiState.soundMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp
        RoomTool.ROOM_MODE -> Icons.Default.Tune
        RoomTool.ROOM_THEME -> Icons.Default.Image
        RoomTool.BLOCK_EFFECTS -> Icons.Default.Shield
        RoomTool.SEAT -> Icons.Default.EventSeat
        RoomTool.PRIVATE_ROOM -> if (uiState.isPrivate) Icons.Default.Lock else Icons.Default.LockOpen
        RoomTool.COUNTER -> Icons.Default.Calculate
        RoomTool.PUBLIC_SCREEN -> Icons.Default.Settings
        RoomTool.SETTING -> Icons.Default.Settings
        RoomTool.REPORT -> Icons.Default.Warning
        RoomTool.LAUNCH_EVENT -> Icons.Default.Flag
        RoomTool.LUCKY_NUMBER -> Icons.Default.Casino
        RoomTool.VIP_ONLY_ROOM -> Icons.Default.Shield
        RoomTool.CHAT_CLEAR -> Icons.Default.DeleteSweep
        RoomTool.MESSAGES -> Icons.Default.MarkChatUnread
        RoomTool.SCORE_LIST -> Icons.Default.Leaderboard
        RoomTool.JOIN_REQUESTS -> Icons.Default.PersonAdd
        RoomTool.ROOM_BLACKLIST -> Icons.Default.Block
        RoomTool.ROCKET_LEVEL -> Icons.Default.RocketLaunch
        // Never rendered (the tile shows a crown, like Red Pocket's
        // envelope) — the branch only keeps the `when` exhaustive.
        RoomTool.OWNER_PANEL -> Icons.Default.Shield
        RoomTool.BGM -> Icons.Default.MusicNote
        RoomTool.PHOTO -> Icons.Default.Image
    }

    fun subtextFor(tool: RoomTool): String? = when (tool) {
        RoomTool.SOUND -> if (uiState.soundMuted) "Muted" else "On"
        RoomTool.PRIVATE_ROOM -> if (uiState.isPrivate && uiState.roomPassword != null) "Password${uiState.roomPassword}" else null
        RoomTool.COUNTER -> if (uiState.counterEnabled) "On: ${uiState.counterValue}" else "Off"
        RoomTool.PUBLIC_SCREEN -> if (uiState.publicScreenEnabled) "On" else "Admins only"
        RoomTool.LUCKY_NUMBER -> if (uiState.luckyPrice == 0) "Free" else "${uiState.luckyPrice} coins"
        else -> null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Basic tools",
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(14.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp),
        ) {
            // Owner panel tile is owner-only: a non-owner never sees it.
            items(RoomTool.entries.filter { it != RoomTool.OWNER_PANEL || viewModel.isRoomOwner }) { tool ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onTool(tool) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.PurpleCard)
                            .border(
                                width = 1.dp,
                                color = VybeDColors.Gold.copy(alpha = 0.4f),
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (tool == RoomTool.LUCKY_NUMBER) {
                            Text(
                                text = "777",
                                color = VybeDColors.Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                            )
                        } else if (tool == RoomTool.RED_POCKET) {
                            Text(text = "\uD83E\uDDE7", fontSize = 22.sp)
                        } else if (tool == RoomTool.OWNER_PANEL) {
                            Text(text = "\uD83D\uDC51", fontSize = 22.sp)
                        } else {
                            Icon(
                                imageVector = iconFor(tool),
                                contentDescription = tool.label,
                                tint = VybeDColors.Gold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = tool.label,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                    subtextFor(tool)?.let { sub ->
                        Text(
                            text = sub,
                            color = VybeDColors.Muted,
                            fontSize = 8.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}

/**
 * Block effects sheet — 4 local toggles (gift / frame / entry /
 * vehicle effects). Tapping a row flips the toggle in the ViewModel.
 */
@Composable
fun BlockEffectsSheet(
    viewModel: RoomViewModel,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    @Composable
    fun toggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (checked) "Blocked" else "Shown",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = VybeDColors.Gold,
                ),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Block effects",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Hide effects you do not want to see (local only).",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        toggleRow("Gift effects", uiState.blockGiftEffects) {
            viewModel.toggleBlockEffect(BlockEffectKind.GIFT)
        }
        toggleRow("Frame effects", uiState.blockFrameEffects) {
            viewModel.toggleBlockEffect(BlockEffectKind.FRAME)
        }
        toggleRow("Entry effects", uiState.blockEntryEffects) {
            viewModel.toggleBlockEffect(BlockEffectKind.ENTRY)
        }
        toggleRow("Vehicle effects", uiState.blockVehicleEffects) {
            viewModel.toggleBlockEffect(BlockEffectKind.VEHICLE)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}

/** Report reasons (local only — submitting records the report locally). */
val ReportReasons: List<String> = listOf(
    "Spam",
    "Harassment",
    "Inappropriate content",
    "Scam or fraud",
    "Other",
)

/**
 * Report sheet — reason list + submit. Submitting marks the room
 * reported locally and adds a chat line; nothing is sent anywhere.
 */
@Composable
fun ReportSheet(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    var selected by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Report room",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Pick a reason. Reports are local only for now.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        ReportReasons.forEach { reason ->
            val isSelected = reason == selected
            Text(
                text = reason,
                color = if (isSelected) Color.Black else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard,
                    )
                    .clickable { selected = reason }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = {
                val reason = selected
                if (reason == null) {
                    onNotice("Pick a reason first.")
                    return@Button
                }
                viewModel.reportRoom(reason)
                onNotice("Reported (local only).")
                onClose()
            },
            enabled = !uiState.reported,
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                if (uiState.reported) "Already reported" else "Submit report",
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

/**
 * Room messages sheet — a simple local messages list (room inbox /
 * DM entry). Placeholder conversations + a reply box that appends
 * locally. Nothing is sent anywhere.
 */
@Composable
fun RoomMessagesSheet(
    viewModel: RoomViewModel,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    var draft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Messages",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Room inbox — local only.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(uiState.dmMessages, key = { it.id }) { message ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(10.dp),
                ) {
                    Text(
                        text = message.senderName,
                        color = if (message.isMine) VybeDColors.Gold else VybeDColors.MutedDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(text = message.text, color = Color.White, fontSize = 14.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Reply…", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    viewModel.sendDmMessageLocal(draft)
                    draft = ""
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Send", fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}

/**
 * Public Screen sheet — local info + toggle. When on, the room's
 * public screen is shown to everyone (local state only).
 */
@Composable
fun PublicScreenSheet(
    viewModel: RoomViewModel,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Public Screen",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Show this room on the public screen so anyone can find " +
                "it. Local only for now.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Public screen",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (uiState.publicScreenEnabled) "On — visible to everyone" else "Off — administrators only",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = uiState.publicScreenEnabled,
                onCheckedChange = { viewModel.togglePublicScreen() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = VybeDColors.Gold,
                ),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}
