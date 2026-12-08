package com.vybed.app.ui.room

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * BGM imported-song + queue persistence — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity (`room/ktv_service.dart`): `importLocalSong` (:297)
 * copies the picked file into app-private storage and
 * `_persistLocalSongs` (:277) saves the local library (id / title /
 * singer / source path) in SharedPreferences; `loadLocalSongs` (:247)
 * re-reads it and drops entries whose file is gone.
 *
 * Native mapping: Android files are picked through the system picker
 * (`OpenDocument`), so there is no file to copy — the song is its
 * content URI, and the panel takes a persistable read permission on
 * it (see `BgmPanel`) so the URI still opens after a restart. This
 * store persists the imported songs (title / singer / URI) and the
 * "up next" queue (URI / user id / chorus) in the shared local prefs
 * file "vybed_local" — same file as the backpack / favourites stores.
 *
 * The encode/decode helpers are pure Kotlin (line-based, backslash
 * escaping — no `org.json`, which is an Android stub in JVM unit
 * tests), so the round-trip is unit-tested on the plain JVM. Volume
 * + mute already persist via `AppState` (`bgm_volume` / `bgm_muted`).
 */

private const val KEY_BGM_IMPORTED_SONGS = "bgm_imported_songs_v1"
private const val KEY_BGM_QUEUE = "bgm_queue_v1"

/** Escapes one field: backslash, pipe (separator) and newline. */
fun escapeBgmField(value: String): String {
    val out = StringBuilder(value.length)
    for (ch in value) {
        when (ch) {
            '\\' -> out.append("\\\\")
            '|' -> out.append("\\|")
            '\n' -> out.append("\\n")
            '\r' -> out.append("\\r")
            else -> out.append(ch)
        }
    }
    return out.toString()
}

/** Inverse of [escapeBgmField]. A trailing lone backslash is dropped. */
fun unescapeBgmField(value: String): String {
    val out = StringBuilder(value.length)
    var i = 0
    while (i < value.length) {
        val ch = value[i]
        if (ch == '\\' && i + 1 < value.length) {
            when (value[i + 1]) {
                '\\' -> out.append('\\')
                '|' -> out.append('|')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                else -> {
                    out.append('\\')
                    out.append(value[i + 1])
                }
            }
            i += 2
        } else {
            out.append(ch)
            i += 1
        }
    }
    return out.toString()
}

/** Splits one encoded line on unescaped pipes. */
fun splitBgmFields(line: String): List<String> {
    val fields = mutableListOf<String>()
    val current = StringBuilder()
    var i = 0
    while (i < line.length) {
        val ch = line[i]
        if (ch == '\\' && i + 1 < line.length) {
            current.append(ch)
            current.append(line[i + 1])
            i += 2
        } else if (ch == '|') {
            fields += current.toString()
            current.clear()
            i += 1
        } else {
            current.append(ch)
            i += 1
        }
    }
    fields += current.toString()
    return fields
}

/** Encodes imported songs, one per line: title | singer | uri. */
fun encodeBgmImportedSongs(songs: List<BgmSong>): String =
    songs.joinToString("\n") {
        "${escapeBgmField(it.title)}|${escapeBgmField(it.singer)}|${escapeBgmField(it.uri)}"
    }

/** Decodes [encodeBgmImportedSongs]. Bad lines (missing/blank URI) are skipped. */
fun decodeBgmImportedSongs(raw: String?): List<BgmSong> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence()
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val fields = splitBgmFields(line)
            if (fields.size != 3) return@mapNotNull null
            val title = unescapeBgmField(fields[0])
            val singer = unescapeBgmField(fields[1])
            val uri = unescapeBgmField(fields[2])
            if (uri.isBlank()) return@mapNotNull null
            BgmSong(title = title, singer = singer, duration = "—", uri = uri)
        }
        .toList()
}

/** Encodes the queue, one entry per line: song uri | user id | chorus. */
fun encodeBgmQueue(queue: List<BgmQueueEntry>): String =
    queue.joinToString("\n") {
        "${escapeBgmField(it.song.uri)}|${escapeBgmField(it.userId)}|${if (it.chorus) "1" else "0"}"
    }

/**
 * Decodes [encodeBgmQueue], resolving each URI through [songByUri].
 * Entries whose song is gone (revoked permission, removed import)
 * are dropped — a stale queue entry never plays.
 */
fun decodeBgmQueue(
    raw: String?,
    songByUri: (String) -> BgmSong?,
): List<BgmQueueEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence()
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            val fields = splitBgmFields(line)
            if (fields.size != 3) return@mapNotNull null
            val uri = unescapeBgmField(fields[0])
            val song = songByUri(uri) ?: return@mapNotNull null
            val userId = unescapeBgmField(fields[1])
            if (userId.isBlank()) return@mapNotNull null
            BgmQueueEntry(song = song, userId = userId, chorus = fields[2] == "1")
        }
        .toList()
}

/**
 * Persisted imported songs + queue. Singleton per process, like
 * [com.vybed.app.ui.gifts.BackpackStore]. Imported songs are the
 * only removable ones — MediaStore songs belong to the phone.
 */
class BgmImportedSongsStore(context: Context) {
    companion object {
        private var instance: BgmImportedSongsStore? = null

        /** Singleton per process — one source of truth for BGM persistence. */
        fun get(context: Context): BgmImportedSongsStore =
            instance ?: BgmImportedSongsStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _imported = MutableStateFlow(loadImported())
    /** Imported (picked-file) songs, in add order (newest first). */
    val imported: StateFlow<List<BgmSong>> = _imported.asStateFlow()

    private val _queue = MutableStateFlow<List<BgmQueueEntry>>(emptyList())
    /** "Up next" queue, persisted. Resolved against the library on load. */
    val queue: StateFlow<List<BgmQueueEntry>> = _queue.asStateFlow()

    private fun loadImported(): List<BgmSong> =
        decodeBgmImportedSongs(prefs.getString(KEY_BGM_IMPORTED_SONGS, null))

    /** Loads the persisted queue once the library is known (call after songs load). */
    fun loadQueue(songByUri: (String) -> BgmSong?) {
        _queue.value = decodeBgmQueue(prefs.getString(KEY_BGM_QUEUE, null), songByUri)
    }

    /** Adds one imported song (newest first, deduped by URI). */
    fun addImported(song: BgmSong) {
        if (song.uri.isBlank()) return
        val next = (listOf(song) + _imported.value.filter { it.uri != song.uri })
        _imported.value = next
        prefs.edit().putString(KEY_BGM_IMPORTED_SONGS, encodeBgmImportedSongs(next)).apply()
    }

    /** Removes an imported song by URI (also drops its queue entries). */
    fun removeImported(uri: String) {
        _imported.value = _imported.value.filter { it.uri != uri }
        prefs.edit().putString(KEY_BGM_IMPORTED_SONGS, encodeBgmImportedSongs(_imported.value)).apply()
        setQueue(_queue.value.filter { it.song.uri != uri })
    }

    /** Replaces the whole queue (add / give-up / seat-down all go through here). */
    fun setQueue(queue: List<BgmQueueEntry>) {
        _queue.value = queue
        prefs.edit().putString(KEY_BGM_QUEUE, encodeBgmQueue(queue)).apply()
    }
}
