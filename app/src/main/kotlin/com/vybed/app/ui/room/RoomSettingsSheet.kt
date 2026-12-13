package com.vybed.app.ui.room

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors

/** Which settings section to show first (from Basic Tools routing). */
enum class RoomSettingsSection {
    GENERAL, MODE, THEME, PRIVATE, VIP, PUBLIC,
}

/** Room mode choices (Dart parity). */
val RoomModes: List<String> = listOf(
    "Friends-making Party",
    "Music Party",
    "Game Party",
    "KTV Party",
)

/**
 * Room settings sheet — Phase 3 part B, LOCAL ONLY.
 *
 * All sections, all local state via the ViewModel:
 * - Room name (editable), room DP placeholder, announcement text.
 * - Seat count stepper 8–42 (drives the seats grid).
 * - Room mode, join mode (direct / approval / prohibit).
 * - Theme picker (Official black-dragon default + 3 local themes).
 * - VIP-only level (0–18), private-room toggle, public-screen toggle.
 *
 * [initialSection] puts the requested section first (Basic Tools
 * routes Room mode / Room theme / Private room / VIP-only Room here).
 */
@Composable
fun RoomSettingsSheet(
    viewModel: RoomViewModel,
    initialSection: RoomSettingsSection = RoomSettingsSection.GENERAL,
    onNotice: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()

    @Composable
    fun sectionTitle(text: String) {
        Text(
            text = text,
            color = VybeDColors.Gold,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }

    @Composable
    fun stepperRow(
        label: String,
        valueText: String,
        onDecrease: () -> Unit,
        onIncrease: () -> Unit,
        decreaseEnabled: Boolean = true,
        increaseEnabled: Boolean = true,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDecrease, enabled = decreaseEnabled) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease",
                    tint = if (decreaseEnabled) Color.White else VybeDColors.Muted,
                )
            }
            Text(
                text = valueText,
                color = VybeDColors.Gold,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.width(52.dp),
            )
            IconButton(onClick = onIncrease, enabled = increaseEnabled) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase",
                    tint = if (increaseEnabled) Color.White else VybeDColors.Muted,
                )
            }
        }
    }

    @Composable
    fun generalSection() {
        sectionTitle("Room")
        Spacer(modifier = Modifier.height(8.dp))
        // Room DP placeholder: GIF DP — room picture (animated .gif
        // when the backend delivers an avatar URL); initial tile until then.
        Row(verticalAlignment = Alignment.CenterVertically) {
            UserAvatar(
                imageUrl = null,
                displayName = uiState.roomName,
                modifier = Modifier.size(56.dp),
                background = VybeDColors.PurpleFallback,
                textColor = Color(0xFFB1A6FF),
                fontSize = 24.sp,
                border = BorderStroke(2.dp, VybeDColors.Gold),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = "Room picture", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(text = "Local placeholder — upload comes later.", color = VybeDColors.Muted, fontSize = 12.sp)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = uiState.roomName,
            onValueChange = { viewModel.setRoomName(it) },
            label = { Text("Room name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = uiState.announcement,
            onValueChange = { viewModel.setAnnouncement(it) },
            label = { Text("Announcement") },
            singleLine = false,
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))
        stepperRow(
            label = "Seats",
            valueText = "${uiState.seatCount}",
            onDecrease = { viewModel.setSeatCount(uiState.seatCount - 1) },
            onIncrease = { viewModel.setSeatCount(uiState.seatCount + 1) },
            decreaseEnabled = uiState.seatCount > 8,
            increaseEnabled = uiState.seatCount < 42,
        )
        Text(
            text = "8–42 seats. Seat size follows the count (57 / 48 / 40 dp).",
            color = VybeDColors.Muted,
            fontSize = 11.sp,
        )
    }

    @Composable
    fun modeSection() {
        sectionTitle("Room mode")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RoomModes.forEach { mode ->
                val isSelected = mode == uiState.roomMode
                Text(
                    text = mode,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard)
                        .clickable { viewModel.setRoomMode(mode) }
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        sectionTitle("Join mode")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            JoinMode.entries.forEach { mode ->
                val isSelected = mode == uiState.joinMode
                Text(
                    text = when (mode) {
                        JoinMode.DIRECT -> "Direct"
                        JoinMode.APPROVAL -> "Approval"
                        JoinMode.PROHIBIT -> "Prohibit"
                    },
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard)
                        .clickable { viewModel.setJoinMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }

    @Composable
    fun themeSection() {
        sectionTitle("Room theme")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Official is the default (black dragon, free).",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        RoomTheme.entries.forEach { theme ->
            val isSelected = theme.id == uiState.themeId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isSelected) VybeDColors.Gold.copy(alpha = 0.2f)
                        else VybeDColors.PurpleCard,
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) VybeDColors.Gold
                        else VybeDColors.Gold.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { viewModel.setTheme(theme.id) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(roomThemeBackground(theme.id)),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = theme.label,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (theme == RoomTheme.OFFICIAL) {
                    Text(text = "Free", color = VybeDColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    @Composable
    fun privateSection() {
        sectionTitle("Password Room")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Password Room", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (uiState.isPrivate) {
                        "Password" + (uiState.roomPassword ?: "")
                    } else {
                        "Anyone can join"
                    },
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = uiState.isPrivate,
                onCheckedChange = { viewModel.togglePrivate() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = VybeDColors.Gold,
                ),
            )
        }
    }

    @Composable
    fun vipSection() {
        sectionTitle("VIP-only room")
        Spacer(modifier = Modifier.height(8.dp))
        stepperRow(
            label = "Minimum VIP level",
            valueText = if (uiState.vipOnlyLevel == 0) "Off" else "VIP ${uiState.vipOnlyLevel}+",
            onDecrease = {
                if (!viewModel.setVipOnlyLevel(uiState.vipOnlyLevel - 1)) {
                    onNotice("VIP-only rooms need VIP10+.")
                }
            },
            onIncrease = {
                if (!viewModel.setVipOnlyLevel(uiState.vipOnlyLevel + 1)) {
                    onNotice("VIP-only rooms need VIP10+.")
                }
            },
            decreaseEnabled = uiState.vipOnlyLevel > 0,
            increaseEnabled = uiState.vipOnlyLevel < 18,
        )
        Text(
            text = "0 = everyone can join. Only VIP 10+ can mark a room VIP-only (Dart rule).",
            color = VybeDColors.Muted,
            fontSize = 11.sp,
        )
    }

    @Composable
    fun publicSection() {
        sectionTitle("Public screen")
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "Show on public screen", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
    }

    // The requested section goes first; the rest follow in fixed order.
    val orderedSections: List<RoomSettingsSection> = remember(initialSection) {
        listOf(initialSection) + RoomSettingsSection.entries.filter { it != initialSection }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Room settings",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
            Text(
                text = "All changes are local only.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        orderedSections.forEach { section ->
            item {
                when (section) {
                    RoomSettingsSection.GENERAL -> generalSection()
                    RoomSettingsSection.MODE -> modeSection()
                    RoomSettingsSection.THEME -> themeSection()
                    RoomSettingsSection.PRIVATE -> privateSection()
                    RoomSettingsSection.VIP -> vipSection()
                    RoomSettingsSection.PUBLIC -> publicSection()
                }
            }
        }
        item {
            Text(
                text = "Done",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clickable { onClose() }
                    .padding(6.dp),
            )
        }
    }
}

/** Background colour for a local theme id (applied to the room screen). */
fun roomThemeBackground(themeId: String): Color = when (themeId) {
    // OFFICIAL is the default (black dragon, free): its background is
    // the deep purple, stated explicitly — never an implicit fallthrough.
    RoomTheme.OFFICIAL.id -> VybeDColors.PurpleDeep
    RoomTheme.MIDNIGHT.id -> Color(0xFF0D0620)
    RoomTheme.GOLDEN.id -> Color(0xFF2A1A05)
    RoomTheme.OCEAN.id -> Color(0xFF061A2A)
    // Unknown id (e.g. a server-side "dark") renders as the OFFICIAL
    // default, never as another theme — the default cannot be lost.
    else -> VybeDColors.PurpleDeep
}
