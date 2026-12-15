package com.vybed.app.ui.room

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
 * BGM panel — Phase 3 part B + Batch 2 part 3, LOCAL ONLY; real audio
 * wired in the Phase 8 follow-up.
 *
 * - Songs: ALL local phone songs via MediaStore ([queryLocalSongs]) —
 *   the 6 placeholder rows are gone. Permission first (READ_MEDIA_AUDIO
 *   on Android 13+, READ_EXTERNAL_STORAGE before); denied → a hint +
 *   a file-picker fallback (pick one audio file).
 * - Search (Flutter `ktv_service.search`): title or singer.
 * - Import / persist / remove (Flutter `importLocalSong` /
 *   `_persistLocalSongs` / `removeLocalSong`): picked files are
 *   persisted by [BgmImportedSongsStore] (persistable URI permission,
 *   max 300 local songs); removing one drops it from the library +
 *   queue, never from the user's files. MediaStore songs belong to
 *   the phone and cannot be removed here.
 * - Queue (Flutter `addToQueue` / `giveUp`): "Up next" list, persisted
 *   locally; tap a queued entry to play it now; Give up stops the
 *   current song and plays the next queued one; a track ending with
 *   repeat OFF auto-plays the next queued entry.
 * - Seat-down pause (Flutter `stopForSeatDown`): leaving my seat
 *   drops my queued entries and pauses playback.
 * - Playback: real Media3 ExoPlayer ([BgmPlayer], owned here with
 *   `remember` + released on dispose). Transport (play/pause, next,
 *   previous, volume, mute memory, repeat off/all/one) drives the
 *   player; the player auto-advances through the list and reports its
 *   track back to the ViewModel. Volume + mute persist via AppState.
 * - STOP: small white STOP button (size 14) at the right end of the
 *   "Playing:" strip. Only the broadcaster, the room owner or a room
 *   admin may stop (Flutter rule) — anyone else gets a notice (the
 *   local equivalent of server 403 'bgm_stop_not_allowed').
 * - Broadcast BGM row shows the now-playing metadata (local only —
 *   other people in the room do NOT hear it; that needs the backend).
 * - [BgmMiniPlayerBar]: the persistent music bar (Flutter
 *   `_RoomMusicPlayerBar`) for the room screen — song, equalizer
 *   icon, play/pause, prev/next. RoomScreen wiring is one line
 *   (another batch owns RoomScreen.kt); a preview renders at the
 *   bottom of this panel.
 * - [EqualizerIcon]: animated bars on the playing song (Flutter
 *   `_BgmPlaylistPage` equalizer icon).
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
    // Song search (Flutter ktv_service search) + imported songs +
    // queue (both persisted locally — see BgmImportedSongsStore).
    var songSearch by remember { mutableStateOf("") }
    val importedStore = remember { BgmImportedSongsStore.get(context) }
    val importedSongs by importedStore.imported.collectAsState()
    val queue by importedStore.queue.collectAsState()
    val myUserId = viewModel.myUserId
    var queueLoaded by remember { mutableStateOf(false) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // The library the panel actually plays: MediaStore songs from the
    // ViewModel + imported (picked-file) songs from the store, deduped
    // by URI. Pushed back into the ViewModel whenever the merge
    // changes, so the ViewModel's track index / next / previous all
    // run on the same list the panel shows (the URI guard stops the
    // push from looping on its own result).
    val librarySongs = remember(songs, importedSongs) {
        songs + importedSongs.filter { imp -> songs.none { it.uri == imp.uri } }
    }
    LaunchedEffect(librarySongs) {
        if (librarySongs.map { it.uri } != songs.map { it.uri }) {
            viewModel.setBgmSongs(librarySongs)
        }
        if (!queueLoaded && librarySongs.isNotEmpty()) {
            importedStore.loadQueue { uri -> librarySongs.find { it.uri == uri } }
            queueLoaded = true
        }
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
            // Import = persist (Flutter importLocalSong +
            // _persistLocalSongs). Cap 300 local songs; the merge
            // effect above puts the import into the ViewModel list.
            // The URI permission is taken persistable so the song
            // still opens after a restart (OpenDocument URIs die
            // with the process otherwise).
            if (!canAddBgmLocalSong(importedStore.imported.value.size)) {
                notice("Maximum $BGM_MAX_LOCAL_SONGS phone songs can be added.")
                return@rememberLauncherForActivityResult
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val rawName = uri.lastPathSegment?.substringAfterLast('/') ?: "Local file"
            val title = rawName.substringBeforeLast('.')
                .takeIf { it.isNotBlank() } ?: "Phone Music"
            importedStore.addImported(
                BgmSong(title = title, singer = "From phone", duration = "—", uri = uri.toString()),
            )
            notice("\"$title\" added to your songs (local only).")
        }
    }
    LaunchedEffect(Unit) {
        if (hasAudioPermission(context)) {
            viewModel.setBgmSongs(queryLocalSongs(context))
        } else {
            permissionLauncher.launch(audioPermissionName())
        }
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

            // ---- Song list (Flutter _BgmLocalMusicPage + _BgmPlaylistPage) ----
            // Search (Flutter ktv_service search: title or singer),
            // equalizer icon on the playing song, add-to-queue per
            // song, remove on imported songs only (MediaStore songs
            // belong to the phone — the panel never deletes them).
            Text(
                text = "Songs (${songs.size})",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = songSearch,
                onValueChange = { songSearch = it },
                label = { Text("Search songs") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(6.dp))
            val visibleSongs = remember(songs, songSearch) {
                searchBgmSongs(songs, songSearch)
            }
            val importedUris = remember(importedSongs) {
                importedSongs.map { it.uri }.toSet()
            }
            if (visibleSongs.isEmpty()) {
                Text(
                    text = if (songSearch.isBlank()) "No songs yet." else "No songs match \"$songSearch\".",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    textAlign = TextAlign.Center,
                )
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
            ) {
                itemsIndexed(visibleSongs) { _, song ->
                    // Index in the full list (the player + ViewModel
                    // run on the unfiltered list, not the search).
                    val index = songs.indexOfFirst { it.uri == song.uri }
                    val isCurrent = index == uiState.bgmTrackIndex && index >= 0
                    val isImported = song.uri in importedUris
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isCurrent) VybeDColors.Gold.copy(alpha = 0.18f)
                                else Color.Transparent,
                            )
                            .clickable { if (index >= 0) viewModel.selectBgmTrack(index) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (isCurrent) {
                            EqualizerIcon(
                                playing = uiState.bgmPlaying,
                                modifier = Modifier.size(18.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = VybeDColors.Muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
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
                        IconButton(
                            onClick = {
                                importedStore.setQueue(
                                    addToBgmQueue(
                                        importedStore.queue.value,
                                        BgmQueueEntry(song = song, userId = myUserId),
                                    ),
                                )
                                notice("\"${song.title}\" added to the queue (local only).")
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add to queue",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (isImported) {
                            IconButton(
                                onClick = {
                                    // Remove from the library + queue
                                    // (Flutter removeLocalSong); the
                                    // file itself stays on the phone.
                                    viewModel.setBgmSongs(removeBgmSong(songs, song.uri))
                                    importedStore.removeImported(song.uri)
                                    notice("\"${song.title}\" removed (local only).")
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove song",
                                    tint = VybeDColors.Danger,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ---- Up next queue (Flutter addToQueue / giveUp) ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Up next (${queue.size})",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (queue.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            // Give up (Flutter giveUp): the current
                            // song stops and the first queued entry
                            // plays; an empty queue just stops.
                            val result = bgmGiveUp(importedStore.queue.value)
                            importedStore.setQueue(result.remainingQueue)
                            val next = result.next
                            if (next == null) {
                                if (viewModel.uiState.value.bgmPlaying) {
                                    viewModel.toggleBgmPlay()
                                }
                                notice("Gave up — queue is empty.")
                            } else {
                                val nextIndex = songs.indexOfFirst { it.uri == next.song.uri }
                                if (nextIndex >= 0) {
                                    viewModel.selectBgmTrack(nextIndex)
                                    notice("Playing next in queue: ${next.song.title}")
                                } else {
                                    notice("Next queued song is no longer in the library.")
                                }
                            }
                        },
                    ) {
                        Text("Give up", color = VybeDColors.Gold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (queue.isEmpty()) {
                Text(
                    text = "Queue is empty — tap + on a song to add it.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    itemsIndexed(queue) { queueIndex, entry ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(VybeDColors.PurpleCard)
                                .clickable {
                                    // Tap a queued entry = play it now.
                                    val playIndex = songs.indexOfFirst { it.uri == entry.song.uri }
                                    importedStore.setQueue(
                                        importedStore.queue.value.filterIndexed { i, _ -> i != queueIndex },
                                    )
                                    if (playIndex >= 0) viewModel.selectBgmTrack(playIndex)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "${queueIndex + 1}.",
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.song.title,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.song.singer,
                                    color = VybeDColors.Muted,
                                    fontSize = 11.sp,
                                )
                            }
                            IconButton(
                                onClick = {
                                    importedStore.setQueue(
                                        importedStore.queue.value.filterIndexed { i, _ -> i != queueIndex },
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remove from queue",
                                    tint = VybeDColors.Muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // Persistent music bar preview (the bar itself lives here
            // so RoomScreen can place it on the room screen — the
            // wiring is one line: BgmMiniPlayerBar(viewModel) { … }).
            Text(
                text = "Music panel:",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (uiState.bgmActive) BgmMiniPlayerBar(viewModel = viewModel, onOpenPanel = {})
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

/**
 * Equalizer icon (Flutter `_BgmPlaylistPage`: the playing song shows
 * an equalizer icon). Three gold bars; they animate up and down
 * while [playing] and sit still (low, even) while paused.
 */
@Composable
fun EqualizerIcon(
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "bgm-equalizer")
    val bar1 by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bgm-eq-bar-1",
    )
    val bar2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bgm-eq-bar-2",
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bgm-eq-bar-3",
    )
    val fractions = if (playing) listOf(bar1, bar2, bar3) else listOf(0.4f, 0.4f, 0.4f)
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier = modifier,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp),
    ) {
        fractions.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp * fraction)
                    .clip(RoundedCornerShape(2.dp))
                    .background(VybeDColors.Gold),
            )
        }
    }
}

/**
 * Persistent music bar (Flutter `_RoomMusicPlayerBar`,
 * `room_screen.dart:14967`): song + volume + speaker mute +
 * Repeat / Prev / Pause / Next / Playlist — as a compact bar that
 * stays on the room screen while music plays. This composable IS
 * the bar; placing it on the room screen is one line in
 * `RoomScreen.kt` (owned by another batch):
 * `BgmMiniPlayerBar(viewModel) { sheet = RoomSheet.BGM }`.
 * It no-ops (renders nothing) when no song is loaded. Volume + mute
 * already persist (`AppState` `bgm_volume` / `bgm_muted`); the bar
 * reads the same ViewModel state as the panel, so the two can never
 * disagree.
 */
@Composable
fun BgmMiniPlayerBar(
    viewModel: RoomViewModel,
    onOpenPanel: () -> Unit,
    onStopped: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()
    val songs by viewModel.bgmSongs.collectAsState()
    if (!uiState.bgmActive) return
    val nowPlaying = songs.getOrNull(uiState.bgmTrackIndex) ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleCard)
            .border(1.dp, VybeDColors.Gold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EqualizerIcon(
            playing = uiState.bgmPlaying,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = nowPlaying.title,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${nowPlaying.singer} · ${((if (uiState.bgmMuted) 0f else uiState.bgmVolume) * 100).toInt()}%",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = { viewModel.bgmPrevious() }) {
            Icon(
                imageVector = Icons.Default.SkipPrevious,
                contentDescription = "Previous",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
        IconButton(onClick = { viewModel.toggleBgmPlay() }) {
            Icon(
                imageVector = if (uiState.bgmPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (uiState.bgmPlaying) "Pause" else "Play",
                tint = VybeDColors.Gold,
                modifier = Modifier.size(26.dp),
            )
        }
        IconButton(onClick = { viewModel.bgmNext() }) {
            Icon(
                imageVector = Icons.Default.SkipNext,
                contentDescription = "Next",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
        // Song off: pura band + panel turant gayab.
        IconButton(onClick = {
            viewModel.stopOwnBgm()
            onStopped()
        }) {
            Icon(
                imageVector = Icons.Default.Stop,
                contentDescription = "Song off",
                tint = Color.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/**
 * Playback sync at room level (panel ke andar nahi): BGM panel/sheet
 * back karke band karne par bhi gaana bajta rahe, aur chhote panel se
 * pause/stop turant kaam kare. Player room screen ke saath jinda hai,
 * room band hone par release.
 */
@Composable
fun BgmPlaybackSync(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val songs by viewModel.bgmSongs.collectAsState()
    val importedStore = remember { BgmImportedSongsStore.get(context) }
    val queue by importedStore.queue.collectAsState()
    val queueState = rememberUpdatedState(queue)
    val songsState = rememberUpdatedState(songs)
    val player = remember { BgmPlayer(context) }
    DisposableEffect(player) {
        player.onTrackChanged = { index -> viewModel.onBgmTrackChanged(index) }
        player.onEnded = {
            val next = queueState.value.firstOrNull()
            if (next == null) {
                viewModel.bgmEnded()
            } else {
                val index = songsState.value.indexOfFirst { it.uri == next.song.uri }
                importedStore.setQueue(queueState.value.drop(1))
                if (index >= 0) viewModel.selectBgmTrack(index) else viewModel.bgmEnded()
            }
        }
        onDispose { player.release() }
    }
    // Seat-down pause: seat chhodte hi queue saaf + gaana pause.
    val myUserId = viewModel.myUserId
    val amSeated = myUserId in uiState.seatedUserIds
    var wasSeated by remember { mutableStateOf(amSeated) }
    LaunchedEffect(amSeated) {
        if (wasSeated && !amSeated) {
            importedStore.setQueue(
                removeBgmQueueEntriesForUser(importedStore.queue.value, myUserId),
            )
            if (viewModel.uiState.value.bgmPlaying) {
                viewModel.toggleBgmPlay()
                onNotice("BGM paused — you left your seat.")
            }
        }
        wasSeated = amSeated
    }
    LaunchedEffect(songs, uiState.bgmTrackIndex, uiState.bgmActive) {
        if (uiState.bgmActive) {
            player.ensurePlaylist(songs, uiState.bgmTrackIndex)
            if (uiState.bgmPlaying) player.resume() else player.pause()
        } else {
            player.pause()
        }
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
}
