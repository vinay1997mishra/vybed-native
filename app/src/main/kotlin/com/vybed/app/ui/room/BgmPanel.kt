package com.vybed.app.ui.room

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * BGM panel — Phase 3 part B, LOCAL ONLY; real audio wired in the
 * Phase 8 follow-up.
 *
 * - Songs: ALL local phone songs via MediaStore ([queryLocalSongs]) —
 *   the 6 placeholder rows are gone. Permission first (READ_MEDIA_AUDIO
 *   on Android 13+, READ_EXTERNAL_STORAGE before); denied → a hint +
 *   a file-picker fallback (pick one audio file).
 * - Playback: real Media3 ExoPlayer ([BgmPlayer], owned here with
 *   `remember` + released on dispose). Transport (play/pause, next,
 *   previous, volume, mute memory, repeat off/all/one) drives the
 *   player; the player auto-advances through the list and reports its
 *   track back to the ViewModel.
 * - STOP: small white STOP button (size 14) at the right end of the
 *   "Playing:" strip. Only the broadcaster, the room owner or a room
 *   admin may stop (Flutter rule) — anyone else gets a notice (the
 *   local equivalent of server 403 'bgm_stop_not_allowed').
 * - Broadcast BGM row shows the now-playing metadata (local only —
 *   other people in the room do NOT hear it; that needs the backend).
 */
@Composable
fun BgmPanel(
    viewModel: RoomViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val songs by viewModel.bgmSongs.collectAsState()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var permissionDenied by remember { mutableStateOf(false) }

    // ---- Media3 player (owned here, released on dispose) ----
    val player = remember { BgmPlayer(context) }
    DisposableEffect(player) {
        player.onTrackChanged = { index -> viewModel.onBgmTrackChanged(index) }
        player.onEnded = { viewModel.bgmEnded() }
        onDispose { player.release() }
    }

    // ---- Song loading: permission first, then MediaStore ----
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDenied = false
            viewModel.setBgmSongs(queryLocalSongs(context))
        } else {
            permissionDenied = true
        }
    }
    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Local file"
            viewModel.addBgmSongFile(uri.toString(), name)
        }
    }
    LaunchedEffect(Unit) {
        if (hasAudioPermission(context)) {
            viewModel.setBgmSongs(queryLocalSongs(context))
        } else {
            permissionLauncher.launch(audioPermissionName())
        }
    }

    // ---- Player sync: playlist / play-pause / volume / repeat ----
    LaunchedEffect(songs, uiState.bgmTrackIndex) {
        player.ensurePlaylist(songs, uiState.bgmTrackIndex)
        if (uiState.bgmPlaying) player.resume()
    }
    LaunchedEffect(uiState.bgmPlaying) {
        if (uiState.bgmPlaying) player.resume() else player.pause()
    }
    LaunchedEffect(uiState.bgmVolume, uiState.bgmMuted) {
        player.setVolume(if (uiState.bgmMuted) 0f else uiState.bgmVolume)
    }
    LaunchedEffect(uiState.bgmRepeat) {
        player.setRepeatMode(uiState.bgmRepeat)
    }

    val nowPlaying = songs.getOrNull(uiState.bgmTrackIndex)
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

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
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
            text = "All local songs on this phone — real playback, local only.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        if (nowPlaying == null) {
            // ---- No songs: permission hint / empty state / file picker ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = if (permissionDenied) {
                        "Allow access to your songs to play them here."
                    } else {
                        "No songs on this phone yet."
                    },
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { permissionLauncher.launch(audioPermissionName()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold,
                        contentColor = Color.Black,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Allow access to songs", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { filePickerLauncher.launch(arrayOf("audio/*")) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.PurpleMid,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Pick a song file", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        } else {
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
                // STOP (Flutter rule): small white button at the strip's
                // right end; only broadcaster / owner / admin may stop.
                Text(
                    text = "STOP",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clickable {
                            if (!viewModel.stopBgm()) {
                                notice("Only the broadcaster, room owner or room admin can stop the BGM.")
                            }
                        }
                        .padding(6.dp),
                )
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
                text = "Songs (${songs.size})",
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
                itemsIndexed(songs) { index, song ->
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
        SnackbarHost(hostState = snackbarHostState)
    }
}
