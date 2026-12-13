package com.vybed.app.ui.room

import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.voice.SingingGradeState
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * Stage mode (Mr. Wrong, 2026-12-13): stage type ka layout — stage par
 * sirf 1 se 2 singer, music select karne ka option, gaane ki line
 * singer ko dikhti hai taaki bhule nahi, gaana aage badhe to line upar
 * hoti jati hai aur jo word use ho gaya usme red colour aa jata hai.
 * Niche comments area waisa hi rehta hai jaisa app me seats ke niche
 * hai (RoomScreen ka chat area stage ke niche hi rehta hai).
 *
 * Lyrics kahan se: gaane ke andar embedded lyrics (ID3 USLT) hon to
 * wahi apne aap; warna "Lyrics" button se line paste kar sakte hain
 * (LRC timestamp wali ya plain line — plain line gaane ki lambai me
 * barabar baant kar chalti hai). Paste ki hui line us gaane ke liye
 * phone me save rehti hai.
 */

/** Ek lyrics line; [startMs] null = timing nahi (plain paste). */
data class LyricsLine(val text: String, val startMs: Long? = null)

private val LRC_TIME = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

/**
 * Lyrics text parse karta hai — pure, JVM testable. LRC format
 * (`[00:12.50]line`) ho to timestamp ke saath, warna plain line.
 */
fun parseLyrics(raw: String): List<LyricsLine> {
    val lines = mutableListOf<LyricsLine>()
    for (rawLine in raw.lines()) {
        val line = rawLine.trim()
        if (line.isEmpty()) continue
        val match = LRC_TIME.find(line)
        if (match != null && match.range.first == 0) {
            val minutes = match.groupValues[1].toLong()
            val seconds = match.groupValues[2].toLong()
            val fraction = match.groupValues[3]
            val fractionMs = when (fraction.length) {
                0 -> 0L
                1 -> fraction.toLong() * 100
                2 -> fraction.toLong() * 10
                else -> fraction.take(3).toLong()
            }
            val text = line.substring(match.range.last + 1).trim()
            if (text.isNotEmpty()) {
                lines += LyricsLine(text, (minutes * 60 + seconds) * 1000 + fractionMs)
            }
        } else if (!line.startsWith("[")) {
            lines += LyricsLine(line)
        }
        // [ti:...] jaise metadata tag chhod diye jate hain.
    }
    return lines.sortedBy { it.startMs ?: Long.MAX_VALUE }
        .let { sorted ->
            // Plain line (bina timestamp) apni asal jagah par rahen —
            // timestamp wali hi sort hoti hain.
            if (lines.all { it.startMs != null }) sorted else lines
        }
}

/**
 * Har line ka start time (ms) — pure. Timestamp wali line ka apna
 * time; plain line gaane ki lambai me barabar baanti jati hai.
 */
fun lyricsStartTimes(lines: List<LyricsLine>, durationMs: Long): List<Long> {
    if (lines.isEmpty()) return emptyList()
    if (lines.all { it.startMs != null }) return lines.map { it.startMs!! }
    val total = if (durationMs > 0) durationMs else lines.size * 4000L
    val step = total / lines.size
    return lines.indices.map { it * step }
}

/** [positionMs] par kaunsi line chal rahi hai (-1 = abhi shuru nahi). */
fun currentLyricsIndex(startTimes: List<Long>, positionMs: Long): Int {
    var index = -1
    for (i in startTimes.indices) {
        if (positionMs >= startTimes[i]) index = i else break
    }
    return index
}

/**
 * Current line me kitne word use ho gaye (red hone wale) — pure.
 * Line ke time hisse ke hisab se word-by-word aage badhta hai.
 */
fun sungWordCount(
    lineText: String,
    lineStartMs: Long,
    nextLineStartMs: Long,
    positionMs: Long,
): Int {
    val words = lineText.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return 0
    val span = (nextLineStartMs - lineStartMs).coerceAtLeast(1L)
    val fraction = ((positionMs - lineStartMs).toDouble() / span).coerceIn(0.0, 1.0)
    return (fraction * words.size).toInt().coerceIn(0, words.size)
}

/** Stage par kaun hoga — sirf 1 se 2, main pehle. Pure. */
fun stageSingers(seatedUserIds: List<String>, myUserId: String): List<String> {
    val ordered = buildList {
        if (myUserId in seatedUserIds) add(myUserId)
        addAll(seatedUserIds.filter { it != myUserId })
    }
    return ordered.take(2)
}

private fun lyricsPrefs(context: Context) =
    context.getSharedPreferences("stage_lyrics", Context.MODE_PRIVATE)

@Composable
fun StageView(
    singers: List<String>,
    singerName: (String) -> String,
    myUserId: String,
    singingGrade: SingingGradeState?,
    onCloseStage: () -> Unit,
    /** Bass / treble / echo (0..1) — bheji jaane wali voice par. */
    onEffectsChanged: (bass: Float, treble: Float, echo: Float) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val importedStore = remember { BgmImportedSongsStore.get(context) }
    val importedSongs by importedStore.imported.collectAsState()
    var showMusicSelect by remember { mutableStateOf(false) }
    var showLyricsEdit by remember { mutableStateOf(false) }
    var selectedSong by remember { mutableStateOf<BgmSong?>(null) }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var lyricsRaw by remember { mutableStateOf("") }
    // Singing effects: bass / treble / echo + preset.
    var bass by remember { mutableStateOf(0f) }
    var treble by remember { mutableStateOf(0f) }
    var echo by remember { mutableStateOf(0f) }
    fun applyEffects(b: Float = bass, t: Float = treble, e: Float = echo) {
        bass = b; treble = t; echo = e
        onEffectsChanged(b, t, e)
    }

    val player = remember { BgmPlayer(context) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    // Embedded lyrics (gaane ke andar hon to) apne aap aa jayengi —
    // paste ki hui line ho to wahi rahegi (user ki line pehle).
    DisposableEffect(player, selectedSong?.uri) {
        player.onLyrics = { embedded ->
            if (lyricsRaw.isBlank() && embedded.isNotBlank()) {
                lyricsRaw = embedded
            }
        }
        onDispose { player.onLyrics = null }
    }
    LaunchedEffect(playing, selectedSong) {
        while (playing) {
            positionMs = player.currentPositionMs()
            durationMs = player.durationMs()
            delay(200L)
        }
    }

    val lyricsLines = remember(lyricsRaw) { parseLyrics(lyricsRaw) }
    val startTimes = remember(lyricsLines, durationMs) {
        lyricsStartTimes(lyricsLines, durationMs)
    }
    val currentIndex = currentLyricsIndex(startTimes, positionMs)

    fun selectSong(song: BgmSong) {
        selectedSong = song
        showMusicSelect = false
        lyricsRaw = lyricsPrefs(context).getString(song.uri, "").orEmpty()
        player.ensurePlaylist(listOf(song), 0)
        player.resume()
        playing = true
        positionMs = 0L
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF160A2E).copy(alpha = 0.95f))
            .border(1.dp, VybeDColors.Gold.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // StarMaker reference: upar score feedback ("Perfect")
            // jab sur ekdum saaf ho. Word red wala rule Mr. Wrong ka
            // hi rahega (reference me yellow hai, yahan red).
            if (singingGrade != null && singingGrade.score >= 85) {
                Text(
                    text = "Perfect",
                    color = Color(0xFF35D6FF),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF0B2A3A))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = "Stage",
                color = VybeDColors.GoldBright,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onCloseStage, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Close stage", tint = Color.White)
            }
        }

        // Stage par sirf 1 se 2 singer — bade DP, naam niche.
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (singers.isEmpty()) {
                Text(
                    text = "Seat lo, stage par aao",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            }
            singers.forEach { userId ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .border(2.dp, VybeDColors.Gold, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        UserAvatar(
                            imageUrl = null,
                            displayName = singerName(userId),
                            modifier = Modifier.size(80.dp),
                            fontSize = 30.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = singerName(userId),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    // Apna singing grade stage par bhi (sirf voice par).
                    if (userId == myUserId && singingGrade != null) {
                        Text(
                            text = "${singingGrade.grade}  ${singingGrade.score}",
                            color = VybeDColors.GoldBright,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Music select + play/pause + lyrics.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable { showMusicSelect = true }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = VybeDColors.GoldBright,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = selectedSong?.title ?: "Music select karo",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (selectedSong != null) {
                IconButton(
                    onClick = {
                        if (playing) player.pause() else player.resume()
                        playing = !playing
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = VybeDColors.GoldBright,
                    )
                }
                TextButton(onClick = { showLyricsEdit = true }) {
                    Text("Lyrics", color = VybeDColors.GoldBright, fontSize = 12.sp)
                }
            }
        }
        if (selectedSong != null && durationMs > 0) {
            Text(
                text = "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
            )
        }

        // Singing effects — bass, treble, echo + preset.
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                Triple("Normal", 0f, 0f) to 0f,
                Triple("Bass", 0.8f, 0f) to 0.1f,
                Triple("Echo", 0.2f, 0.2f) to 0.7f,
                Triple("Concert", 0.5f, 0.4f) to 0.45f,
            ).forEach { (preset, echoValue) ->
                Text(
                    text = preset.first,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable {
                            applyEffects(preset.second, preset.third, echoValue)
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
        listOf(
            Triple("Bass", bass) { v: Float -> applyEffects(b = v) },
            Triple("Treble", treble) { v: Float -> applyEffects(t = v) },
            Triple("Echo", echo) { v: Float -> applyEffects(e = v) },
        ).forEach { (label, value, onChange) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    color = VybeDColors.Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.width(52.dp),
                )
                Slider(
                    value = value,
                    onValueChange = onChange,
                    valueRange = 0f..1f,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Gaane ki line — aage badhne par upar hoti jayegi, use hua
        // word red ho jayega.
        if (lyricsLines.isNotEmpty()) {
            val listState = rememberLazyListState()
            LaunchedEffect(currentIndex) {
                if (currentIndex >= 0) {
                    listState.animateScrollToItem(currentIndex)
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                itemsIndexed(lyricsLines) { index, line ->
                    val isCurrent = index == currentIndex
                    val isPast = index < currentIndex
                    val words = line.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    val redCount = when {
                        isPast -> words.size
                        isCurrent -> sungWordCount(
                            lineText = line.text,
                            lineStartMs = startTimes.getOrElse(index) { 0L },
                            nextLineStartMs = startTimes.getOrElse(index + 1) {
                                if (durationMs > 0) durationMs else (startTimes.getOrElse(index) { 0L } + 4000L)
                            },
                            positionMs = positionMs,
                        )
                        else -> 0
                    }
                    Text(
                        text = buildAnnotatedString {
                            words.forEachIndexed { wordIndex, word ->
                                if (wordIndex > 0) append(" ")
                                withStyle(
                                    SpanStyle(
                                        color = when {
                                            wordIndex < redCount -> Color(0xFFFF3B30)
                                            isCurrent -> Color.White
                                            else -> VybeDColors.Muted
                                        },
                                    ),
                                ) { append(word) }
                            }
                        },
                        fontSize = if (isCurrent) 18.sp else 14.sp,
                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp, horizontal = 8.dp),
                    )
                }
            }
        } else if (selectedSong != null) {
            Text(
                text = "Is gaane ki line nahi mili — Lyrics dabakar line daal do",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    if (showMusicSelect) {
        val songs = remember(importedSongs) {
            (queryLocalSongs(context) + importedSongs)
                .distinctBy { it.uri }
        }
        AlertDialog(
            onDismissRequest = { showMusicSelect = false },
            title = { Text("Music select karo") },
            text = {
                if (songs.isEmpty()) {
                    Text("Phone me gaana nahi mila. Pehle BGM se gaana add karo.")
                } else {
                    LazyColumn(modifier = Modifier.height(320.dp)) {
                        itemsIndexed(songs) { _, song ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectSong(song) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                            ) {
                                Text(
                                    text = song.title,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${song.singer}  ${song.duration}",
                                    fontSize = 12.sp,
                                    color = VybeDColors.Muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMusicSelect = false }) { Text("Band karo") }
            },
        )
    }

    if (showLyricsEdit) {
        var draft by remember(lyricsRaw) { mutableStateOf(lyricsRaw) }
        AlertDialog(
            onDismissRequest = { showLyricsEdit = false },
            title = { Text("Gaane ki line") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Har line alag line me likho") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    lyricsRaw = draft
                    selectedSong?.let { song ->
                        lyricsPrefs(context).edit().putString(song.uri, draft).apply()
                    }
                    showLyricsEdit = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showLyricsEdit = false }) { Text("Cancel") }
            },
        )
    }
}
