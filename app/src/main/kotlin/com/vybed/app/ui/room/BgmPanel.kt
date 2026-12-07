package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/**
 * BGM panel — Phase 3 part B, LOCAL ONLY.
 *
 * Local song list (placeholder rows: title + singer + duration),
 * play/pause/next/previous, volume slider, repeat off/all/one cycle,
 * mute toggle, and a "Broadcast BGM" row showing the now-playing
 * metadata. All local state — no real audio playback yet; the state
 * is visible and consistent (the now-playing row always matches the
 * selected track and the play/pause button).
 */
@Composable
fun BgmPanel(
    viewModel: RoomViewModel,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    val nowPlaying = BgmSongs[uiState.bgmTrackIndex]
    val repeatLabel = when (uiState.bgmRepeat) {
        BgmRepeat.OFF -> "Repeat off"
        BgmRepeat.ALL -> "Repeat all"
        BgmRepeat.ONE -> "Repeat one"
    }
    val repeatIcon = when (uiState.bgmRepeat) {
        BgmRepeat.OFF -> Icons.Default.Repeat
        BgmRepeat.ALL -> Icons.Default.RepeatOn
        BgmRepeat.ONE -> Icons.Default.RepeatOne
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "BGM",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local songs on this phone — playback state is local only.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Now playing ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VybeDColors.PurpleCard)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (uiState.bgmPlaying) "Playing: ${nowPlaying.title}" else "Paused: ${nowPlaying.title}",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${nowPlaying.singer} — ${nowPlaying.duration}",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            IconButton(onClick = { viewModel.toggleBgmPlay() }) {
                Icon(
                    imageVector = if (uiState.bgmPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (uiState.bgmPlaying) "Pause" else "Play",
                    tint = VybeDColors.Gold,
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Transport: previous / next / repeat / mute ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { viewModel.bgmPrevious() }) {
                Icon(
                    imageVector = Icons.Default.SkipPrevious,
                    contentDescription = "Previous",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            IconButton(onClick = { viewModel.bgmNext() }) {
                Icon(
                    imageVector = Icons.Default.SkipNext,
                    contentDescription = "Next",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = { viewModel.cycleBgmRepeat() }) {
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = repeatLabel,
                    tint = if (uiState.bgmRepeat == BgmRepeat.OFF) Color.White else VybeDColors.Gold,
                    modifier = Modifier.size(26.dp),
                )
            }
            Text(text = repeatLabel, color = VybeDColors.Muted, fontSize = 12.sp)
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(onClick = { viewModel.toggleBgmMute() }) {
                Icon(
                    imageVector = if (uiState.bgmMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    contentDescription = if (uiState.bgmMuted) "Unmute" else "Mute",
                    tint = if (uiState.bgmMuted) VybeDColors.Danger else Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        // ---- Volume slider ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "Volume", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Slider(
                value = if (uiState.bgmMuted) 0f else uiState.bgmVolume,
                onValueChange = { viewModel.setBgmVolume(it) },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = VybeDColors.Gold,
                    activeTrackColor = VybeDColors.Gold,
                    inactiveTrackColor = VybeDColors.PurpleLight,
                ),
            )
            Text(
                text = "${((if (uiState.bgmMuted) 0f else uiState.bgmVolume) * 100).toInt()}%",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(42.dp),
            )
        }

        // ---- Broadcast BGM row (metadata only, local) ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = 1.dp,
                    color = VybeDColors.Gold.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Broadcast BGM",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = if (uiState.bgmBroadcast) {
                        "Broadcasting: ${nowPlaying.title} — ${nowPlaying.singer} (local only)"
                    } else {
                        "Off — turn on to share what is playing (local only)"
                    },
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Switch(
                checked = uiState.bgmBroadcast,
                onCheckedChange = { viewModel.toggleBgmBroadcast() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.Black,
                    checkedTrackColor = VybeDColors.Gold,
                ),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Song list ----
        Text(
            text = "Songs",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        ) {
            itemsIndexed(BgmSongs) { index, song ->
                val isCurrent = index == uiState.bgmTrackIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isCurrent) VybeDColors.Gold.copy(alpha = 0.18f)
                            else Color.Transparent,
                        )
                        .clickable { viewModel.selectBgmTrack(index) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (isCurrent) VybeDColors.Gold else VybeDColors.Muted,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = if (isCurrent) VybeDColors.Gold else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = song.singer,
                            color = VybeDColors.Muted,
                            fontSize = 11.sp,
                        )
                    }
                    Text(
                        text = song.duration,
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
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
