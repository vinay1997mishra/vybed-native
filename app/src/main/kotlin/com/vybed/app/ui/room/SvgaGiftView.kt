package com.vybed.app.ui.room

import android.content.Context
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
import java.io.File
import java.net.URL
import java.security.MessageDigest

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
 * falls back to the blank box — a gift NEVER shows a blank box for long.
 *
 * Perf (2026-12-13): a gift file is downloaded ONCE into permanent
 * disk cache (filesDir, URL-hash name) and its parsed entity is kept
 * in a small memory LRU, so combo taps and repeat sends show
 * instantly — no fresh download + parse per tap. The gift panel
 * prefetches visible gifts into both caches ([prefetchSvgaGifts]).
 * [onReady] fires when the animation is actually on screen, so the
 * overlay timer starts from visual-ready, not from load start.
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

/** Permanent disk-cache file name for a gift URL (pure, unit-tested). */
internal fun svgaCacheFileName(url: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(url.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) } + ".svga"
}

/**
 * Parsed-entity memory cache (LRU, 24 gifts): a combo tap reuses the
 * already-parsed animation instead of downloading + unzipping +
 * decoding bitmaps again on every tap.
 */
internal object SvgaEntityCache {
    private const val MAX_ENTRIES = 24
    private val entries = object : LinkedHashMap<String, SVGAVideoEntity>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, SVGAVideoEntity>,
        ): Boolean = size > MAX_ENTRIES
    }

    @Synchronized
    fun get(url: String): SVGAVideoEntity? = entries[url]

    @Synchronized
    fun put(url: String, entity: SVGAVideoEntity) {
        entries[url] = entity
    }
}

private fun svgaDiskFile(context: Context, url: String): File =
    File(File(context.filesDir, "gift-svga-cache"), svgaCacheFileName(url))

/** Downloads [url] into permanent disk cache once; returns the file. */
private fun downloadToDiskCache(context: Context, url: String): File? =
    runCatching {
        val file = svgaDiskFile(context, url)
        if (file.isFile && file.length() > 0L) return file
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        URL(url).openStream().use { input ->
            tmp.outputStream().use { output -> input.copyTo(output) }
        }
        if (tmp.length() <= 0L) {
            tmp.delete()
            return null
        }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        file
    }.getOrNull()

/**
 * Parses [url] (disk cache first, network fallback) and hands the
 * entity to [onComplete]; [onError] only when both paths fail.
 * A disk hit that fails to parse falls back to the network URL, so a
 * bad cache file can never break a gift that used to work.
 */
private fun parseSvga(
    context: Context,
    url: String,
    onComplete: (SVGAVideoEntity) -> Unit,
    onError: () -> Unit,
) {
    SvgaEntityCache.get(url)?.let {
        onComplete(it)
        return
    }
    val parser = SVGAParser(context)
    fun parseNetwork() {
        runCatching {
            parser.decodeFromURL(
                URL(url),
                object : SVGAParser.ParseCompletion {
                    override fun onComplete(videoItem: SVGAVideoEntity) {
                        SvgaEntityCache.put(url, videoItem)
                        onComplete(videoItem)
                        // Save permanently for next time (background).
                        Thread { downloadToDiskCache(context, url) }.start()
                    }

                    override fun onError() {
                        onError()
                    }
                },
            )
        }.onFailure { onError() }
    }
    val disk = svgaDiskFile(context, url)
    if (disk.isFile && disk.length() > 0L) {
        runCatching {
            parser.decodeFromURL(
                disk.toURI().toURL(),
                object : SVGAParser.ParseCompletion {
                    override fun onComplete(videoItem: SVGAVideoEntity) {
                        SvgaEntityCache.put(url, videoItem)
                        onComplete(videoItem)
                    }

                    override fun onError() {
                        disk.delete()
                        parseNetwork()
                    }
                },
            )
        }.onFailure { parseNetwork() }
    } else {
        parseNetwork()
    }
}

/**
 * Gift-panel prefetch: downloads + parses the visible gifts in the
 * background (cache misses only), so the first send already shows
 * instantly. Fire-and-forget; failures are silent (send path retries).
 */
fun prefetchSvgaGifts(context: Context, urls: List<String>) {
    val appContext = context.applicationContext
    val wanted = urls.filter { it.isNotBlank() }.distinct()
        .filter { SvgaEntityCache.get(it) == null }
    if (wanted.isEmpty()) return
    Thread {
        for (url in wanted) {
            val file = downloadToDiskCache(appContext, url) ?: continue
            // Parse from disk into the memory cache (main-thread
            // callback is fine — it only stores the entity).
            runCatching {
                SVGAParser(appContext).decodeFromURL(
                    file.toURI().toURL(),
                    object : SVGAParser.ParseCompletion {
                        override fun onComplete(videoItem: SVGAVideoEntity) {
                            SvgaEntityCache.put(url, videoItem)
                        }

                        override fun onError() {
                            // Leave the disk file; send path falls
                            // back to network if the parse fails.
                        }
                    },
                )
            }
        }
    }.start()
}

@Composable
fun SvgaGiftView(
    url: String,
    modifier: Modifier = Modifier,
    onLoadFailed: () -> Unit = {},
    onReady: () -> Unit = {},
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

    // Cache-first per URL: memory hit shows in the same frame, disk
    // hit parses locally, only a true first time hits the network.
    val view = imageView
    LaunchedEffect(url, view) {
        val target = view ?: return@LaunchedEffect
        if (url.isBlank()) {
            onLoadFailed()
            return@LaunchedEffect
        }
        parseSvga(
            context = target.context,
            url = url,
            onComplete = { videoItem ->
                runCatching {
                    target.setImageDrawable(SVGADrawable(videoItem))
                    target.startAnimation()
                }
                onReady()
            },
            onError = { onLoadFailed() },
        )
    }
}
