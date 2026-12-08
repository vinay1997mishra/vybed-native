package com.vybed.app.ui.room

/**
 * BGM queue + song search / import / remove — Batch 2, part 3.
 * LOCAL ONLY.
 *
 * Flutter parity (`room/ktv_service.dart`):
 * - `search` (:235): title or singer contains the query (case-insensitive);
 *   empty query returns the whole library.
 * - `localSongCount` / `canAddLocalSong` (:232): max 300 local songs
 *   (`maxLocalSongs = 300`, :47).
 * - `addToQueue` (:394): append one song for a user (chorus flag).
 * - `giveUp` (:417): current = null, then the next queued entry starts.
 * - `removeLocalSong` (:377) / `removeLocalSongAndFile` (:355): remove
 *   from the library + queue + history; when the CURRENT song is
 *   removed, the next one starts.
 * - `stopForSeatDown` (:187): a user leaving their seat loses their
 *   queued entries AND their history; if their song is playing, it stops.
 * - `_playNextAfterCompletion` (:74): repeat one replays, repeat all
 *   re-queues history when the queue is empty, otherwise next starts.
 *
 * Native mapping: the phone's MediaStore songs are the library (they
 * belong to the phone — the panel never deletes them); only IMPORTED
 * songs (picked files, persisted by [BgmImportedSongsStore]) can be
 * removed, and removing one only drops it from the library + queue,
 * never from the user's files. The queue itself is persisted locally
 * ([BgmImportedSongsStore] queue key). Volume + mute already persist
 * (`AppState` keys `bgm_volume` / `bgm_muted` — verified, not re-built).
 */

/** Max local (imported) songs (Flutter `maxLocalSongs = 300`). */
const val BGM_MAX_LOCAL_SONGS: Int = 300

/** One queued song: which song, whose request, chorus or not. */
data class BgmQueueEntry(
    val song: BgmSong,
    val userId: String,
    val chorus: Boolean = false,
)

/** Result of giving up: the next entry to play (or null) + the rest. */
data class BgmGiveUpResult(
    val next: BgmQueueEntry?,
    val remainingQueue: List<BgmQueueEntry>,
)

/** True when another local song may be added (Flutter `canAddLocalSong`). */
fun canAddBgmLocalSong(localCount: Int): Boolean = localCount < BGM_MAX_LOCAL_SONGS

/**
 * Song search (Flutter `search`): title or singer contains the query,
 * case-insensitive; a blank query returns the whole library, in order.
 */
fun searchBgmSongs(songs: List<BgmSong>, query: String): List<BgmSong> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return songs
    return songs.filter {
        it.title.contains(trimmed, ignoreCase = true) ||
            it.singer.contains(trimmed, ignoreCase = true)
    }
}

/** Removes the song with this URI from the library (identity = URI). */
fun removeBgmSong(songs: List<BgmSong>, uri: String): List<BgmSong> =
    songs.filter { it.uri != uri }

/** Appends one entry to the queue (Flutter `addToQueue`). */
fun addToBgmQueue(queue: List<BgmQueueEntry>, entry: BgmQueueEntry): List<BgmQueueEntry> =
    queue + entry

/** Seat-down: drops every queued entry requested by [userId]. */
fun removeBgmQueueEntriesForUser(
    queue: List<BgmQueueEntry>,
    userId: String,
): List<BgmQueueEntry> = queue.filter { it.userId != userId }

/** Song removal also drops its queued entries. */
fun removeBgmQueueEntriesForSong(
    queue: List<BgmQueueEntry>,
    uri: String,
): List<BgmQueueEntry> = queue.filter { it.song.uri != uri }

/**
 * Seat-down stop rule (Flutter `stopForSeatDown`): playback stops
 * only when the CURRENT song belongs to the user who stood down.
 * A blank current user id never stops anything.
 */
fun shouldStopBgmOnSeatDown(currentUserId: String?, userId: String): Boolean =
    !currentUserId.isNullOrBlank() && currentUserId == userId

/**
 * Give up (Flutter `giveUp`): the current song is dropped and the
 * first queued entry becomes next; the rest of the queue stays.
 * An empty queue gives up to nothing.
 */
fun bgmGiveUp(queue: List<BgmQueueEntry>): BgmGiveUpResult =
    BgmGiveUpResult(next = queue.firstOrNull(), remainingQueue = queue.drop(1))
