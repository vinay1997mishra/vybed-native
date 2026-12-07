package com.vybed.app.ui.room

import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.opensource.svgaplayer.SVGADrawable
import com.opensource.svgaplayer.SVGAImageView
import com.opensource.svgaplayer.SVGAParser
import com.opensource.svgaplayer.SVGAVideoEntity
import java.net.URL

/**
 * Real SVGA gift playback — Phase 8 follow-up (SVGA).
 *
 * Wraps the verified SVGAPlayer-Android 2.5.12 `SVGAImageView` in an
 * `AndroidView`. Only the APIs present in 2.5.12 are used:
 * `SVGAParser(context)`, `decodeFromURL(URL, ParseCompletion)`,
 * `SVGADrawable(videoItem)`, `setImageDrawable`, `startAnimation`.
 * (The README's 3-arg decodeFromURL with a PlayCallback is newer
 * master — 2.5.12 has no third parameter; CI compile proved it.)
 * `SVGAParser.shareParser()` is initialised once in [VybeDApplication].
 *
 * The view plays the SVGA once while the gift overlay is on screen; the
 * overlay's own timer removes the view afterwards, so no loop control is
 * needed here. On parse/load failure [onLoadFailed] fires and the caller
 * falls back to the emoji circle — a gift NEVER shows a blank box.
 *
 * Pure rule (Flutter `room_screen.dart`): a gift gets the FULL animation
 * (SVGA in the centre) only when its UNIT price is >= 20,000 coins AND it
 * has an SVGA file. Below 20,000 coins — small pop + static image only,
 * never SVGA. See [shouldPlaySvga].
 */

/** Full-animation threshold, Flutter `room_screen.dart` (unit price). */
const val SVGA_MIN_UNIT_COST: Long = 20_000L

/**
 * Pure rule: does this gift play its real SVGA animation?
 * [svgaKey] is the Worker `svga_key` ("" = no SVGA file for this gift);
 * [unitCoinCost] is the gift's UNIT price (coin_cost / count).
 */
fun shouldPlaySvga(svgaKey: String, unitCoinCost: Long): Boolean =
    svgaKey.isNotBlank() && unitCoinCost >= SVGA_MIN_UNIT_COST

@Composable
fun SvgaGiftView(
    url: String,
    modifier: Modifier = Modifier,
    onLoadFailed: () -> Unit = {},
) {
    var imageView by remember { mutableStateOf<SVGAImageView?>(null) }

    AndroidView(
        factory = { ctx ->
            SVGAImageView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                )
                imageView = this
            }
        },
        modifier = modifier,
        onRelease = { view ->
            runCatching { view.stopAnimation() }
            runCatching { view.clearAnimation() }
            imageView = null
        },
    )

    // Parse once per URL (keyed by url): a new gift = a new URL = a fresh
    // parse, so the animation always restarts for the new effect.
    val view = imageView
    LaunchedEffect(url, view) {
        val target = view ?: return@LaunchedEffect
        if (url.isBlank()) {
            onLoadFailed()
            return@LaunchedEffect
        }
        runCatching {
            val parser = SVGAParser(target.context)
            // 2.5.12 signature (verified by CI compile): decodeFromURL takes
            // ONLY (URL, ParseCompletion?) — no PlayCallback parameter in
            // this version (the README's 3-arg form is newer master).
            parser.decodeFromURL(
                URL(url),
                object : SVGAParser.ParseCompletion {
                    override fun onComplete(videoItem: SVGAVideoEntity) {
                        runCatching {
                            target.setImageDrawable(SVGADrawable(videoItem))
                            target.startAnimation()
                        }
                    }

                    override fun onError() {
                        onLoadFailed()
                    }
                },
            )
        }.onFailure {
            onLoadFailed()
        }
    }
}
