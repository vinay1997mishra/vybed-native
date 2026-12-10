package com.vybed.app.ui.h5

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Party page banners as H5 (2026-12-10, Mr. Wrong: "Or h5 page add kar
 * pura app me") — the banner carousel area of the Party tab is the
 * shared H5 page ([H5Pages] `party-banners`), shown in a WebView
 * instead of the native `BannerCarousel`. Banner content (add / remove /
 * change) then needs no APK: the owner edits banners on the H5 manage
 * page and the carousel picks them up.
 *
 * - URL: public bucket only, no token, no server connection — this
 *   app is still app-only / no backend. Without a token the H5 page
 *   shows its built-ins + promos (exactly what the native carousel
 *   shows while disconnected). When the backend connects, pass
 *   `?token=` (+ `?api=`) in the [H5Pages] URL — the page already
 *   accepts both — and owner banners will appear.
 * - Height: 160dp carousel + 18dp dots = 178dp (the H5 page lays
 *   out its dots below the carousel inside the viewport; the native
 *   carousel was 160dp + 8dp spacer + 18dp dots = 186dp, so this is
 *   8dp shorter — same carousel size, tighter dots gap).
 * - Taps come back through the `DvxBanners` JS channel (same pattern
 *   as the Flutter `DvxStore` / `DvxRanking` channels) and route into
 *   the exact handlers the native carousel used. `initialTab` on a
 *   rankings tap has no native equivalent (Native rankings has no
 *   tabs) and is ignored — the rankings page opens as before.
 * - Load failure (no network / HTTP error / API URL guard) calls
 *   [onLoadError]; the caller swaps in the native `BannerCarousel`
 *   as fallback, so the Party page never loses its banners.
 *
 * The JS bridge runs off the main thread, so every message is posted
 * back to the WebView's handler before routing. JSON is parsed with
 * the pure [com.vybed.app.data] helpers (`org.json` is a stub in JVM
 * unit tests) — see [parseBannerMessage].
 */

/** One message from the H5 banner carousel (`DvxBanners.postMessage`). */
data class BannerMessage(
    val action: String,
    val target: String?,
    val roomId: String?,
    val url: String?,
    /** Rankings tab the H5 promo asked for (0/1); absent = null. */
    val initialTab: Int?,
)

/**
 * Parses a `DvxBanners` message. Null when it is not a well-formed
 * banner message (unknown action, missing action, malformed JSON) —
 * the caller ignores those, exactly like an unknown banner link.
 */
fun parseBannerMessage(raw: String): BannerMessage? {
    val action = jsonStringField(raw, "action")?.trim().orEmpty()
    if (action != "open" && action != "openUrl") return null
    return BannerMessage(
        action = action,
        target = jsonStringField(raw, "target"),
        roomId = jsonStringField(raw, "roomId"),
        url = jsonStringField(raw, "url"),
        initialTab = if (raw.contains("\"initialTab\"")) {
            jsonLongField(raw, "initialTab").toInt()
        } else {
            null
        },
    )
}

/** JS bridge for the `DvxBanners` channel — parsing only; the caller routes. */
private class BannerBridge(private val onMessage: (BannerMessage) -> Unit) {
    @JavascriptInterface
    fun postMessage(json: String) {
        val msg = parseBannerMessage(json) ?: return
        onMessage(msg)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun H5BannerCarousel(
    navGuard: NavGuard,
    onOpenDiscover: () -> Unit,
    onOpenWelcome: () -> Unit,
    onOpenOfficial: () -> Unit,
    onOpenRankings: () -> Unit,
    onOpenRoomById: (String) -> Unit,
    onNotice: (String) -> Unit,
    onLoadError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val url = H5Pages.urlFor("party-banners")

    // Load-once flag for the deferred load below.
    var loaded by remember { mutableStateOf(false) }

    fun route(msg: BannerMessage) {
        // NavGuard: one tap = one page (same as the native carousel taps).
        navGuard.tryNavigate {
            when (msg.action) {
                "open" -> when (msg.target?.trim()?.lowercase()) {
                    "welcome" -> onOpenWelcome()
                    "official" -> onOpenOfficial()
                    // initialTab ignored: Native rankings has no tabs.
                    "rankings" -> onOpenRankings()
                    "discover" -> onOpenDiscover()
                    "room" -> {
                        val id = msg.roomId?.trim().orEmpty()
                        if (id.isNotEmpty()) onOpenRoomById(id)
                    }
                    else -> Unit
                }
                "openUrl" -> {
                    val link = msg.url?.trim().orEmpty()
                    if (link.isNotEmpty()) {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(link)),
                            )
                        }.onFailure { onNotice("Banner link: $link") }
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(178.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(VybeDColors.PurpleMid),
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Honour the page's viewport meta (width=device-width)
                    // so the carousel lays out at the device width, like
                    // the Flutter WebView does — without this the page
                    // renders at the 980px default viewport, scaled down.
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val self = this
                    addJavascriptInterface(
                        BannerBridge { msg -> self.post { route(msg) } },
                        "DvxBanners",
                    )
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true) onLoadError()
                        }

                        override fun onReceivedHttpError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            errorResponse: WebResourceResponse?,
                        ) {
                            if (request?.isForMainFrame == true &&
                                (errorResponse?.statusCode ?: 200) >= 400
                            ) {
                                onLoadError()
                            }
                        }
                    }
                    // NOTE: no loadUrl() here. The factory runs during
                    // composition, before the WebView is laid out — at
                    // that point it is 0x0, and a page loaded then gets
                    // a 0-height viewport. The banner page lays out with
                    // percentage heights (html/body/wrap 100%, viewport
                    // flex:1), so a 0-height load collapses the carousel
                    // to ~0 and only the fixed-height dots row ever
                    // paints (emulator full check 2026-12-10: dots at
                    // the top, 0 white pixels, flat purple). The load
                    // happens in update() below, after layout, when the
                    // WebView has its real 178dp size.
                }
            },
            update = { wv ->
                if (!loaded) {
                    loaded = true
                    // Post: runs after this frame's layout, so the
                    // WebView has its real size when the page loads.
                    wv.post {
                        // GUARD: never load an API URL ([H5Guard]) — the
                        // banner page is a static public-bucket file, so
                        // this never fires; it only guards a future URL
                        // typo.
                        if (H5Guard.isApiUrl(url)) {
                            onLoadError()
                        } else {
                            wv.loadUrl(url)
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
