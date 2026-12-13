package com.vybed.app.ui.room

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Real BGM audio — Phase 8 follow-up (BGM gaps).
 *
 * Thin Media3 ExoPlayer wrapper owned by the BGM panel (created with
 * `remember`, released with `DisposableEffect`). The ViewModel stays pure
 * state; this class is the only thing that touches audio.
 *
 * Playlist model: [ensurePlaylist] loads the whole song list as media
 * items (so REPEAT_MODE_ALL advances through the list by itself) and
 * only rebuilds when the list or the index actually changes — a
 * play/pause toggle never restarts the song. [onTrackChanged] fires
 * when the player moves to another item on its own (auto-advance), so
 * the ViewModel's track index stays in sync; [onEnded] fires only when
 * the playlist truly ends with repeat OFF.
 */
class BgmPlayer(context: Context) {

    private val player: ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build()

    /** Fires with the new playlist index when the player auto-advances. */
    var onTrackChanged: ((Int) -> Unit)? = null

    /** Fires when the playlist ends (repeat OFF). */
    var onEnded: (() -> Unit)? = null

    /**
     * Fires with embedded lyrics (ID3 USLT) when the song file carries
     * them — stage lyrics ke liye. Gaane me lyrics na hon to kabhi
     * fire nahi hota.
     */
    var onLyrics: ((String) -> Unit)? = null

    private var loadedSongs: List<BgmSong> = emptyList()
    private var loadedIndex: Int = -1

    init {
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val index = player.currentMediaItemIndex
                if (index >= 0 && index != loadedIndex) {
                    loadedIndex = index
                    onTrackChanged?.invoke(index)
                }
            }

            override fun onMetadata(metadata: androidx.media3.common.Metadata) {
                // USLT (embedded lyrics) reflection se padhte hain —
                // frame class par compile-time bandhan nahi.
                runCatching {
                    for (i in 0 until metadata.length()) {
                        val entry = metadata.get(i)
                        val id = runCatching {
                            entry.javaClass.getMethod("getId").invoke(entry) as? String
                        }.getOrNull()
                        if (id != "USLT") continue
                        val values = runCatching {
                            entry.javaClass.getMethod("getValues").invoke(entry)
                        }.getOrNull()
                        val text = when (values) {
                            is List<*> -> values.filterIsInstance<String>()
                                .maxByOrNull { it.length }
                            else -> runCatching {
                                entry.javaClass.getMethod("getText")
                                    .invoke(entry) as? String
                            }.getOrNull()
                        }
                        if (!text.isNullOrBlank()) onLyrics?.invoke(text)
                    }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onEnded?.invoke()
                }
            }
        })
    }

    /**
     * Load [songs] at [index] when they differ from what is loaded.
     * Does not start playback — call [resume] for that. No-op on an
     * empty list (and pauses anything playing).
     */
    fun ensurePlaylist(songs: List<BgmSong>, index: Int) {
        if (songs.isEmpty()) {
            if (loadedSongs.isNotEmpty()) {
                player.stop()
                loadedSongs = emptyList()
                loadedIndex = -1
            }
            return
        }
        val safeIndex = index.coerceIn(0, songs.size - 1)
        if (songs == loadedSongs && safeIndex == loadedIndex) return
        loadedSongs = songs
        loadedIndex = safeIndex
        player.setMediaItems(songs.map { MediaItem.fromUri(it.uri) })
        player.seekToDefaultPosition(safeIndex)
        player.prepare()
        player.playWhenReady = false
    }

    /** Start / resume playback. No-op when nothing is loaded. */
    fun resume() {
        if (loadedSongs.isNotEmpty()) player.play()
    }

    /** Pause (keeps the position). */
    fun pause() {
        player.pause()
    }

    fun setVolume(volume: Float) {
        player.volume = volume.coerceIn(0f, 1f)
    }

    fun setRepeatMode(repeat: BgmRepeat) {
        player.repeatMode = when (repeat) {
            BgmRepeat.OFF -> Player.REPEAT_MODE_OFF
            BgmRepeat.ALL -> Player.REPEAT_MODE_ALL
            BgmRepeat.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    /** Abhi ki position (ms) — stage lyrics timing ke liye. */
    fun currentPositionMs(): Long = player.currentPosition.coerceAtLeast(0L)

    /** Gaane ki lambai (ms), na pata ho to 0. */
    fun durationMs(): Long =
        player.duration.takeIf { it > 0 } ?: 0L

    fun release() {
        player.release()
    }
}
