package com.vybed.app.ui.h5

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.util.Log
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
     * (`room-events.html?event=<slug>&name=...&img=...&app=native`) —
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

    // Load-once flag + the size the page was loaded at, for the
    // deferred load below.
    var loaded by remember { mutableStateOf(false) }
    var loadW by remember { mutableStateOf(0) }
    var loadH by remember { mutableStateOf(0) }

    /**
     * Loads the events banner page — ONLY when the WebView already
     * has its real laid-out size.
     *
     * Same defect as the Party carousel ([H5BannerCarousel]): the PR
     * #64 deferral (`update` + `wv.post { loadUrl }`) still loads
     * while the WebView is ~0 tall — retest-2 (2026-12-10) proved
     * from pixels that the Party page's `.viewport` was exactly 0 CSS
     * px tall and Chromium never re-expanded it. `View.post` runs
     * after the current frame, but that is not a layout guarantee.
     * The only guarantee is a layout callback that sees a non-zero
     * size — see the OnLayoutChangeListener in the factory below,
     * which is the single load trigger.
     *
     * Retest-3 correction (2026-12-10): loading AT the real size is
     * NOT enough — the Party page loaded at 1017x467 with
     * `innerHeight` correctly 178, yet its diagnostic showed
     * `bodyH=0 wrapH=0 vpH=0`. So the load is POSTED from the
     * layout callback (one frame later) instead of loading
     * synchronously inside it — and onPageFinished still self-heals
     * if the layout comes out collapsed (see below).
     *
     * Retest-4 correction (2026-12-10): the timing theory is WRONG.
     * A posted load AND a collapse reload at stable size AND
     * `useWideViewPort=false` (Tinni's setting) all gave the
     * IDENTICAL Party diag (`bodyH=0 wrapH=0 vpH=0`, innerHeight
     * 178). The percentage heights on html/body resolve to 0 in
     * this WebView no matter when or how the page loads. The actual
     * fix is in onPageFinished: explicit pixel heights injected
     * into the page (see below).
     */
    fun tryLoad(wv: WebView) {
        if (loaded) return
        if (wv.width <= 0 || wv.height <= 0) return
        loaded = true
        loadW = wv.width
        loadH = wv.height
        Log.d("H5EventBanners", "load at ${wv.width}x${wv.height}")
        // GUARD: never load an API URL ([H5Guard]) — the banner page
        // is a static public-bucket file, so this never fires; it
        // only guards a future URL typo.
        if (H5Guard.isApiUrl(url)) {
            onLoadError()
        } else {
            wv.loadUrl(url)
        }
    }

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
                    // loadWithOverviewMode is deliberately NOT set (see
                    // [H5BannerCarousel]): with width=device-width there
                    // is nothing for overview mode to fit, and it can lock
                    // in a bad initial scale when the page loads before
                    // the view has its real size.
                    settings.useWideViewPort = true
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val self = this
                    addJavascriptInterface(
                        EventBannerBridge { msg -> self.post { route(msg) } },
                        "DvxEventBanners",
                    )
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val wv = view ?: return
                            // DIAGNOSTIC + SELF-HEAL (same as
                            // [H5BannerCarousel]): log the real layout
                            // viewport; if the page laid out collapsed,
                            // inject explicit pixel heights (see
                            // [H5BannerCarousel] — a reload proved
                            // useless in retest-3/4).
                            //
                            // Retest-3/4 finding (2026-12-10): the Party
                            // carousel loads at its real size and
                            // innerHeight IS correct, yet `.viewport` is
                            // still 0px (`bodyH=0 wrapH=0 vpH=0`) — so
                            // `innerHeight` alone does NOT prove a good
                            // layout. The collapse check below ALSO looks
                            // at the `.viewport` height: if it is ~0 while
                            // the view is tall, the layout is collapsed
                            // and explicit heights are the cure.
                            wv.evaluateJavascript(
                                "(function(){var w=document.querySelector('.wrap')," +
                                    "v=document.querySelector('.viewport')," +
                                    "t=document.querySelector('.track')," +
                                    "d=document.documentElement,b=document.body;" +
                                    "function cs(e,p){return getComputedStyle(e)[p];}" +
                                    "return 'ih='+window.innerHeight+' docH='+d.clientHeight+" +
                                    "' bodyH='+b.offsetHeight+' wrapH='+w.offsetHeight+" +
                                    "' wrapD='+cs(w,'display')+' wrapHc='+cs(w,'height')" +
                                    "+' vpH='+v.offsetHeight+' vpFG='+cs(v,'flexGrow')" +
                                    "+' vpFB='+cs(v,'flexBasis')+' trackH='+t.offsetHeight" +
                                    "+' slides='+document.querySelectorAll('.slide').length" +
                                    "+' compat='+document.compatMode" +
                                    "+' htmlHc='+cs(d,'height')+' bodyHc='+cs(b,'height')" +
                                    "+' vvH='+(window.visualViewport?window.visualViewport.height:-1)" +
                                    "+' wrapInline='+(w.style.cssText||'-');})()",
                            ) { result ->
                                Log.d(
                                    "H5EventBanners",
                                    "diag: $result " +
                                        "view=${wv.width}x${wv.height}",
                                )
                                val innerH = result
                                    ?.substringAfter("ih=")
                                    ?.substringBefore(' ')
                                    ?.toDoubleOrNull()
                                // The `.viewport` height is the real
                                // collapse signal (retest-3): innerHeight
                                // can be correct while the flex viewport
                                // is 0.
                                val vpH = result
                                    ?.substringAfter("vpH=")
                                    ?.substringBefore(' ')
                                    ?.toDoubleOrNull()
                                val density = wv.context.resources
                                    .displayMetrics.density
                                val viewHCss = if (density > 0) {
                                    wv.height / density.toDouble()
                                } else {
                                    0.0
                                }
                                val viewportCollapsed = innerH != null &&
                                    viewHCss > 0 &&
                                    innerH < viewHCss * 0.5
                                val flexCollapsed = vpH != null &&
                                    viewHCss > 0 &&
                                    vpH < viewHCss * 0.5
                                if (viewportCollapsed || flexCollapsed) {
                                    val hPx = viewHCss.toInt()
                                    Log.d(
                                        "H5EventBanners",
                                        "collapsed layout ($result vs view " +
                                            "${wv.width}x${wv.height}), " +
                                            "injecting explicit height " +
                                            "${hPx}px",
                                    )
                                    wv.evaluateJavascript(
                                        "(function(){var h=$hPx;" +
                                            "document.documentElement.style.height=h+'px';" +
                                            "document.body.style.height=h+'px';" +
                                            "var w=document.querySelector('.wrap');" +
                                            "if(w)w.style.height=h+'px';" +
                                            "return 'injected h='+h;})()",
                                    ) { injectResult ->
                                        Log.d(
                                            "H5EventBanners",
                                            "inject: $injectResult",
                                        )
                                    }
                                    // Re-measure shortly after the
                                    // injection so the retest can prove
                                    // from logcat whether the viewport
                                    // expanded.
                                    wv.postDelayed({
                                        wv.evaluateJavascript(
                                            "(function(){var v=document.querySelector('.viewport');" +
                                                "return 'after-inject vpH='+v.offsetHeight+" +
                                                "' ih='+window.innerHeight;})()",
                                        ) { afterResult ->
                                            Log.d(
                                                "H5EventBanners",
                                                "diag: $afterResult " +
                                                    "view=${wv.width}x${wv.height}",
                                            )
                                        }
                                    }, 400)
                                }
                            }
                        }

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
                    // NOTE: no loadUrl() here, and no bare `wv.post`
                    // either. The factory runs during composition, before
                    // the WebView is laid out — at that point it is 0x0,
                    // and a page loaded then gets a 0-height viewport. The
                    // banner page lays out with percentage heights
                    // (html/body/wrap 100%, viewport flex:1), so a 0-height
                    // load collapses the carousel to ~0 and only the
                    // fixed-height dots row ever paints (emulator full
                    // check 2026-12-10 + retest-2 on the Party carousel:
                    // dots at the top, 0 white pixels, flat purple). PR
                    // #64's `wv.post` deferral did NOT fix it — the load
                    // is gated on a real layout instead (see [tryLoad]).
                    //
                    // The OnLayoutChangeListener below is the load
                    // trigger: it fires only when the view actually has
                    // bounds. The load itself is POSTED (not run
                    // synchronously inside the layout callback):
                    // retest-3 proved that a load issued inside the
                    // layout pass reaches the renderer before it has
                    // processed the resize, so the percentage chain
                    // resolves against a 0-height containing block.
                    // Posting defers the load by one frame, after the
                    // resize is processed. If the view is ever laid out
                    // at a transient size first and then grows to its
                    // real size, the listener reloads once at the real
                    // size — so a page loaded at the wrong size can
                    // never stay collapsed.
                    addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                        val wv = v as WebView
                        if (!loaded) {
                            wv.post { tryLoad(wv) }
                        } else if (wv.width > 0 && wv.height > 0 &&
                            (wv.width != loadW || wv.height != loadH)
                        ) {
                            loadW = wv.width
                            loadH = wv.height
                            Log.d(
                                "H5EventBanners",
                                "resized after load to " +
                                    "${wv.width}x${wv.height}, reloading",
                            )
                            wv.post { wv.reload() }
                        }
                    }
                }
            },
            update = { wv ->
                // Backup trigger only: re-post the same size-checked
                // attempt (a no-op once the layout listener loaded).
                // `post` alone is NOT the guarantee — retest-2 proved
                // it fires before the view has its real size — so it
                // never loads at 0 size (see tryLoad).
                wv.post { tryLoad(wv) }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
