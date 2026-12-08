package com.vybed.app.ui.call

import android.content.Context
import androidx.annotation.RawRes
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import com.vybed.app.R

/**
 * Call ringtones + in-app player/preview (Batch 2, §3.3 rows 54-57, 60).
 *
 * Flutter parity, verified from `call/call_ringtone.dart`:
 * - 4 tones, ids `classic` / `chime` / `melody` / `gentle`, names
 *   "Classic Bell" / "Chime" / "Melody" / "Gentle Tone", default
 *   `classic` (`:13,25`); unknown id falls back to `classic`
 *   (`callRingtoneForId`, `:60`).
 * - `CallAudioBackend` (`playLoop` / `playOnce` / `stop` / `dispose`,
 *   `:60,67`) + `CallRingtonePlayer` (`start` / `preview` / `stop` /
 *   `dispose` / `isPlaying`, `:117-143`).
 *
 * Native side: the tone files are bundled in `app/src/main/res/raw/`
 * (`classic.wav`, `chime.wav`, `gentle.wav`, `melody.wav`) — the
 * same files the byte-identical `VybeDMessagingService` plays from
 * the FCM call channel while the app is closed. This player is the
 * in-app half: it rings the selected tone while the incoming-call
 * dialog waits and previews tones in Call Settings.
 *
 * The backend seam is the same as Flutter's (tests inject a fake,
 * the app uses the Media3 backend), and the player follows the
 * `BgmPlayer` pattern: the store stays pure state, this class is
 * the only thing that touches audio. A missing/corrupt tone must
 * never break the dialog — playback failures are swallowed, the
 * call still shows, just silently (Flutter `:67-79`).
 */

/** One caller tune: id, display name, bundled raw resource. */
data class CallRingtone(
    val id: String,
    val name: String,
    @RawRes val rawResId: Int,
    /** Measured length of the bundled file (ffprobe, 2026-12-08). */
    val durationMillis: Long,
)

/** The 4 tones, same order as Flutter `callRingtones`. */
val CALL_RINGTONES: List<CallRingtone> = listOf(
    CallRingtone(id = "classic", name = "Classic Bell", rawResId = R.raw.classic, durationMillis = 5_440L),
    CallRingtone(id = "chime", name = "Chime", rawResId = R.raw.chime, durationMillis = 6_840L),
    CallRingtone(id = "melody", name = "Melody", rawResId = R.raw.melody, durationMillis = 7_020L),
    CallRingtone(id = "gentle", name = "Gentle Tone", rawResId = R.raw.gentle, durationMillis = 8_040L),
)

/** Default caller tune (`call_ringtone.dart:25`, `ModelsMessages.kt:630`). */
const val DEFAULT_CALL_RINGTONE_ID: String = "classic"

/** Tone for [id]; unknown ids fall back to `classic` (Flutter `:60`). */
fun callRingtoneForId(id: String): CallRingtone =
    CALL_RINGTONES.firstOrNull { it.id == id } ?: CALL_RINGTONES.first()

/**
 * Thin seam over the audio engine so the player is unit-testable
 * without a platform audio channel (Flutter `CallAudioBackend`).
 */
interface CallAudioBackend {
    /** Play [rawResId] on loop (incoming-call ringing). */
    fun playLoop(@RawRes rawResId: Int)

    /** Play [rawResId] once (settings preview). */
    fun playOnce(@RawRes rawResId: Int)

    /** Stop any playback. */
    fun stop()

    /** Release the engine (Flutter `dispose`). */
    fun release()
}

/**
 * Media3 ExoPlayer backend — same engine as [com.vybed.app.ui.room.BgmPlayer].
 * Raw resources play via `RawResourceDataSource.buildRawResourceUri`.
 */
class Media3CallAudioBackend(context: Context) : CallAudioBackend {

    private val player: ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build()
    private var released = false

    private fun play(@RawRes rawResId: Int, loop: Boolean) {
        if (released) return
        try {
            player.stop()
            player.repeatMode =
                if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.setMediaItem(
                MediaItem.fromUri(RawResourceDataSource.buildRawResourceUri(rawResId)),
            )
            player.prepare()
            player.play()
        } catch (_: Exception) {
            // A missing/corrupt tone must never break the caller.
        }
    }

    override fun playLoop(@RawRes rawResId: Int) = play(rawResId, loop = true)

    override fun playOnce(@RawRes rawResId: Int) = play(rawResId, loop = false)

    override fun stop() {
        if (released) return
        try {
            player.stop()
        } catch (_: Exception) {
        }
    }

    override fun release() {
        released = true
        try {
            player.release()
        } catch (_: Exception) {
        }
    }
}

/**
 * Plays the selected caller tune while an incoming call is ringing,
 * and stops it the moment the call is answered, refused or expires
 * (Flutter `CallRingtonePlayer`, `call_ringtone.dart:117-143`).
 *
 * [release] is the Flutter `dispose` equivalent (codebase convention
 * is `release`, cf. `BgmPlayer`).
 */
class CallRingtonePlayer(
    private val backend: CallAudioBackend,
) {

    /** Convenience constructor for the UI: Media3 backend. */
    constructor(context: Context) : this(Media3CallAudioBackend(context))

    private var playing = false

    /** True while a tone is ringing or previewing. */
    val isPlaying: Boolean get() = playing

    /** Ring [ringtoneId] on loop (incoming call waiting). */
    fun start(ringtoneId: String) {
        playing = true
        backend.playLoop(callRingtoneForId(ringtoneId).rawResId)
    }

    /** Preview [ringtoneId] once (call-settings picker). */
    fun preview(ringtoneId: String) {
        playing = true
        backend.playOnce(callRingtoneForId(ringtoneId).rawResId)
    }

    /** Stop any ringing/preview. */
    fun stop() {
        playing = false
        backend.stop()
    }

    /** Release the backend. */
    fun release() {
        playing = false
        backend.release()
    }
}
