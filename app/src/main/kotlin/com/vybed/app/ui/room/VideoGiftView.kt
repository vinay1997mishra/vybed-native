package com.vybed.app.ui.room

import android.view.SurfaceView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * Real MP4 video-gift playback — FINAL 100% check, Part B.
 *
 * Wraps the already-present Media3 ExoPlayer (same dependency as
 * [BgmPlayer], `media3-exoplayer:1.4.1` — no new dependency) in an
 * `AndroidView` + `SurfaceView`. Plays the gift's Worker `video_key`
 * MP4 once, full volume (Flutter `_playGiftVideo` parity:
 * `setLooping(false)`, `setVolume(1.0)`), from the same asset URL base
 * as SVGA ([videoUrlForKey] — plain asset fetch, no API call).
 *
 * The player is created once per composition and released on dispose;
 * the surface is attached in the `AndroidView` factory. On any load /
 * playback error [onLoadFailed] fires and the caller falls back to the
 * emoji circle — a gift NEVER shows a blank box.
 *
 * Precedence (Flutter `room_screen.dart`): big SVGA first, then video,
 * then GLB, else the fly effect. The overlay ([GiftEffectOverlay])
 * checks SVGA first and only reaches this view when SVGA does not
 * play. The overlay's own timer governs how long the effect stays on
 * screen, so no end-of-video handling is needed here.
 */

/** Pure rule: does this gift play its MP4 video? Worker `video_key` non-blank. */
fun shouldPlayVideo(videoKey: String): Boolean = videoKey.isNotBlank()

@Composable
fun VideoGiftView(
    url: String,
    modifier: Modifier = Modifier,
    onLoadFailed: () -> Unit = {},
    onReady: () -> Unit = {},
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context.applicationContext).build()
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }

    val currentOnLoadFailed by rememberUpdatedState(onLoadFailed)
    val currentOnReady by rememberUpdatedState(onReady)
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                currentOnLoadFailed()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // Visual actually on screen: overlay timer starts now.
                if (playbackState == Player.STATE_READY) currentOnReady()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    AndroidView(
        factory = { ctx ->
            SurfaceView(ctx).apply {
                player.setVideoSurfaceView(this)
            }
        },
        modifier = modifier,
    )

    // Load once per URL (keyed by url): a new gift = a new URL = a fresh
    // play, so the video always restarts for the new effect.
    LaunchedEffect(url, player) {
        if (url.isBlank()) {
            currentOnLoadFailed()
            return@LaunchedEffect
        }
        runCatching {
            player.setMediaItem(MediaItem.fromUri(url))
            player.volume = 1f
            player.prepare()
            player.play()
        }.onFailure {
            currentOnLoadFailed()
        }
    }
}
