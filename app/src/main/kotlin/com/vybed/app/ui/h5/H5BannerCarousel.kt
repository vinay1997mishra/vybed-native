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

    // Load-once flag + the size the page was loaded at, for the
    // deferred load below. `collapseReloaded` guards the one-time
    // self-heal reload in onPageFinished.
    var loaded by remember { mutableStateOf(false) }
    var loadW by remember { mutableStateOf(0) }
    var loadH by remember { mutableStateOf(0) }
    var collapseReloaded by remember { mutableStateOf(false) }

    /**
     * Loads the banner page — ONLY when the WebView already has its
     * real laid-out size.
     *
     * Root cause (retest-2, 2026-12-10 — pixel-proven, not guessed):
     * the PR #64 deferral (`update` + `wv.post { loadUrl }`) still
     * loaded the page while the WebView was ~0 tall. Proof: the dots
     * painted at y736–751, i.e. the `.viewport` was exactly 0 CSS px
     * tall and only the fixed 18px dots row showed — the
     * `height:100%` chain resolved against a ~0-height viewport and
     * Chromium never re-expanded it (10 s wait + tab switch changed
     * nothing). `View.post` runs after the current frame, but the
     * LazyVerticalGrid item hosting this carousel is not laid out
     * with its real 178dp size by then, so posting is not a layout
     * guarantee. The only guarantee is a layout callback that sees
     * a non-zero size — see the OnLayoutChangeListener in the
     * factory below, which is the single load trigger (the `update`
     * block only re-posts the same size-checked attempt).
     *
     * Retest-3 correction (2026-12-10): loading AT the real size is
     * NOT enough. The load happened at 1017x467 and `innerHeight`
     * was the correct 178 — yet the page's own diagnostic showed
     * `bodyH=0 wrapH=0 vpH=0` (html 178, body 0): the percentage
     * chain resolved against a 0-height containing block, i.e. the
     * renderer had snapshotted the WebView's 0x0 creation size and
     * had not processed the 0→467 resize when the load reached it.
     * So the load is POSTED from the layout callback (one frame
     * later, after the resize reaches the renderer) instead of
     * loading synchronously inside it — and onPageFinished still
     * reloads once if the layout comes out collapsed (see below).
     */
    fun tryLoad(wv: WebView) {
        if (loaded) return
        if (wv.width <= 0 || wv.height <= 0) return
        loaded = true
        loadW = wv.width
        loadH = wv.height
        Log.d("H5Banner", "load at ${wv.width}x${wv.height}")
        // GUARD: never load an API URL ([H5Guard]) — the banner page
        // is a static public-bucket file, so this never fires; it
        // only guards a future URL typo.
        if (H5Guard.isApiUrl(url)) {
            onLoadError()
        } else {
            wv.loadUrl(url)
        }
    }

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
                    // DIAGNOSTIC (retest-4, 2026-12-10): useWideViewPort
                    // is OFF on purpose for this test build. Retest-3
                    // proved the collapse is NOT load timing: the page
                    // loaded at its real 1017x467 size, the collapse
                    // reload fired, and the diag was identical after the
                    // reload (`bodyH=0 wrapH=0 vpH=0` while innerHeight
                    // was the correct 178) — the percentage-height chain
                    // stays resolved against a 0-height containing block
                    // no matter when the page loads. The one remaining
                    // difference from Tinni's WebView — which renders the
                    // SAME page fine on the same emulator — is that
                    // Tinni never sets useWideViewPort (WebSettings
                    // default false; its controller only sets JS +
                    // transparent background). So this build tests
                    // whether honouring width=device-width is what
                    // breaks the root percentage heights here. If the
                    // diag shows vpH > 0 now, that is the trigger.
                    // loadWithOverviewMode is deliberately NOT set (PR
                    // #64 added it on a guess): with width=device-width
                    // there is nothing for overview mode to fit, and it
                    // can lock in a bad initial scale when the page
                    // loads before the view has its real size — the
                    // meta's initial-scale=1 is the correct scale.
                    settings.useWideViewPort = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    val self = this
                    addJavascriptInterface(
                        BannerBridge { msg -> self.post { route(msg) } },
                        "DvxBanners",
                    )
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val wv = view ?: return
                            // DIAGNOSTIC + SELF-HEAL (retest-2): log the
                            // real layout viewport so the emulator retest
                            // can prove from logcat whether the page laid
                            // out at the view's real size. If it laid out
                            // collapsed, reload exactly once now that the
                            // view size is stable; a correct layout never
                            // triggers it.
                            //
                            // Retest-3 finding (2026-12-10): the load now
                            // happens at the real size (1017x467) and
                            // innerHeight IS 178 — yet the page's own
                            // diagnostic showed `bodyH=0 wrapH=0 vpH=0`
                            // (html 178, body 0): the percentage chain
                            // resolved against a 0-height containing
                            // block, i.e. the renderer had snapshotted the
                            // WebView's 0x0 creation size. `innerHeight`
                            // alone therefore does NOT prove a good layout
                            // — the collapse check below ALSO looks at the
                            // `.viewport` height: if it is ~0 while the
                            // view is 178 CSS px tall, the layout is
                            // collapsed and one reload is the cure.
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
                                    "+' slides='+document.querySelectorAll('.slide').length;})()",
                            ) { result ->
                                Log.d(
                                    "H5Banner",
                                    "diag: $result " +
                                        "view=${wv.width}x${wv.height}",
                                )
                                val innerH = result
                                    ?.substringAfter("ih=")
                                    ?.substringBefore(' ')
                                    ?.toDoubleOrNull()
                                // The `.viewport` height is the real
                                // collapse signal (retest-3): innerHeight
                                // can be correct (178) while the flex
                                // viewport is 0.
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
                                if ((viewportCollapsed || flexCollapsed) &&
                                    !collapseReloaded
                                ) {
                                    collapseReloaded = true
                                    Log.d(
                                        "H5Banner",
                                        "collapsed layout ($result vs view " +
                                            "${wv.width}x${wv.height}), " +
                                            "reloading once",
                                    )
                                    wv.reload()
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
                    // check 2026-12-10 + retest-2: dots at the top, 0
                    // white pixels, flat purple). PR #64's `wv.post`
                    // deferral did NOT fix it — the load is gated on a
                    // real layout instead (see [tryLoad]).
                    //
                    // The OnLayoutChangeListener below is the load
                    // trigger: it fires only when the view actually has
                    // bounds. The load itself is POSTED (not run
                    // synchronously inside the layout callback):
                    // retest-3 proved that a load issued inside the
                    // layout pass reaches the renderer before it has
                    // processed the 0→467 resize, so the percentage
                    // chain resolves against a 0-height containing
                    // block (`bodyH=0 wrapH=0 vpH=0` with innerHeight
                    // correctly 178). Posting defers the load by one
                    // frame, after the resize is processed. If the view
                    // is ever laid out at a transient size first and
                    // then grows to its real size, the listener reloads
                    // once at the real size — so a page loaded at the
                    // wrong size can never stay collapsed.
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
                                "H5Banner",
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
                // it fires before this LazyVerticalGrid item has its
                // real size — so it never loads at 0 size (see tryLoad).
                wv.post { tryLoad(wv) }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}
