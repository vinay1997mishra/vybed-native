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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import com.vybed.app.data.jsonStringField
import com.vybed.app.ui.navigation.NavGuard

/**
 * Room events banners as H5 (2026-12-10, Mr. Wrong: "Room wale banner
 * ko touch karne se events page open hoga") — the floating events box
 * under the Game Center button in the room is the shared H5 page
 * ([H5Pages] `room-events-banners`), shown in a WebView. Banner
 * content (add / remove / change, up to 20 events) then needs no APK:
 * the owner edits banners on the H5 manage page and the carousel
 * picks them up; each event gets its own page (`room-events.html`).
 *
 * - URL: public bucket only, no token, no server connection — this
 *   app is still app-only / no backend. Without a token the H5 page
 *   shows its built-ins (Weekly CP / VIP Celebration / Family Party)
 *   + promos. When the backend connects, pass `?token=` (+ `?api=`)
 *   in the [H5Pages] URL — the page already accepts both — and owner
 *   banners will appear.
 * - Size: 76x60dp, the same box the native events banner used in
 *   the Flutter app (below the Game Center button).
 * - Taps come back through the `DvxEventBanners` JS channel (same
 *   pattern as `DvxBanners` in [H5BannerCarousel]) and route into
 *   the caller: an event slug opens the events page FULL SCREEN
 *   (Mr. Wrong: "Full screen page khulega", NOT a bottom sheet),
 *   a `room:` link opens that room, an `https:` link opens the
 *   browser. `close` never comes from the carousel — it comes from
 *   the events page itself and is parsed here so the same parser
 *   serves the events page close bridge in [H5Screen]; the carousel
 *   ignores it.
 * - Load failure (no network / HTTP error / API-URL guard) calls
 *   [onLoadError]; the caller hides the box (there is no native
 *   events banner in this app to fall back to).
 *
 * The JS bridge runs off the main thread, so every message is posted
 * back to the WebView's handler before routing. JSON is parsed with
 * the pure [com.vybed.app.data] helpers (`org.json` is a stub in JVM
 * unit tests) — see [parseEventBannerMessage].
 *
 * The load happens in `update`, NOT in the factory — see the NOTE
 * there (PR #64 F1 fix): a page loaded from the 0x0 factory
 * WebView lays out collapsed and the carousel never paints.
 */

/** One message from the H5 room events carousel (`DvxEventBanners.postMessage`). */
data class EventBannerMessage(
    val action: String,
    val target: String?,
    val roomId: String?,
    val url: String?,
    /**
     * Full events page URL the carousel built for this tap
     * (`room-events.html?event=<slug>&name=...&img=...&app=vybed`) —
     * the name/img live ONLY in this string, never as top-level
     * fields, so the caller parses it back out. Null for `room:`
     * and `https:` taps (no events page there).
     */
    val eventPage: String?,
)

/**
 * Parses a `DvxEventBanners` message. Null when it is not a
 * well-formed event banner message (unknown action, missing action,
 * malformed JSON) — the caller ignores those, exactly like an
 * unknown banner link.
 */
fun parseEventBannerMessage(raw: String): EventBannerMessage? {
    val action = jsonStringField(raw, "action")?.trim().orEmpty()
    if (action != "open" && action != "openUrl" && action != "close") return null
    return EventBannerMessage(
        action = action,
        target = jsonStringField(raw, "target"),
        roomId = jsonStringField(raw, "roomId"),
        url = jsonStringField(raw, "url"),
        eventPage = jsonStringField(raw, "eventPage"),
    )
}

/** JS bridge for the `DvxEventBanners` channel — parsing only; the caller routes. */
private class EventBannerBridge(private val onMessage: (EventBannerMessage) -> Unit) {
    @JavascriptInterface
    fun postMessage(json: String) {
        val msg = parseEventBannerMessage(json) ?: return
        onMessage(msg)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun H5EventBannersCarousel(
    navGuard: NavGuard,
    onOpenEventPage: (target: String, eventPage: String?) -> Unit,
    onOpenRoomById: (String) -> Unit,
    onNotice: (String) -> Unit,
    onLoadError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val url = H5Pages.urlFor("room-events-banners")

    // Load-once flag for the deferred load below.
    var loaded by remember { mutableStateOf(false) }

    fun route(msg: EventBannerMessage) {
        // NavGuard: one tap = one page (same as the native carousel taps).
        navGuard.tryNavigate {
            when (msg.action) {
                "open" -> when (msg.target?.trim()?.lowercase()) {
                    "room" -> {
                        val id = msg.roomId?.trim().orEmpty()
                        if (id.isNotEmpty()) onOpenRoomById(id)
                    }
                    // Any other target is an event slug — open its
                    // events page full screen (the caller builds the
                    // full URL from eventPage, falling back to the
                    // slug when the carousel sent none).
                    else -> {
                        val target = msg.target?.trim().orEmpty()
                        if (target.isNotEmpty()) {
                            onOpenEventPage(target, msg.eventPage)
                        }
                    }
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
                // 'close' never comes from the carousel (only from the
                // events page itself) — ignore it here.
                else -> Unit
            }
        }
    }

    Box(
        modifier = modifier
            .width(76.dp)
            .height(60.dp)
            .clip(RoundedCornerShape(10.dp)),
    ) {
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    // Honour the page's viewport meta (width=device-width)
                    // so the carousel lays out at the box width, like
                    // the Flutter WebView does — without this the page
                    // renders at the 980px default viewport, scaled down.
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val self = this
                    addJavascriptInterface(
                        EventBannerBridge { msg -> self.post { route(msg) } },
                        "DvxEventBanners",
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
                    // WebView has its real 76x60dp size.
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
