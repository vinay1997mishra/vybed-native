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

/**
 * Room id a banner message asks to enter, or null when the message
 * is not a room-open (`{action:'open',target:'room',roomId}` — the
 * shape the H5 banner popup posts after its own Confirm). Pure, so
 * the Ludo WebView wiring ([H5Screen]) and its tests share one rule.
 */
fun bannerRoomTarget(msg: BannerMessage): String? {
    if (msg.action != "open") return null
    if (msg.target?.trim()?.lowercase() != "room") return null
    return msg.roomId?.trim()?.takeIf { it.isNotEmpty() }
}

/** JS bridge for the `DvxBanners` channel — parsing only; the caller routes. */
internal class BannerBridge(private val onMessage: (BannerMessage) -> Unit) {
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
    // deferred load below.
    var loaded by remember { mutableStateOf(false) }
    var loadW by remember { mutableStateOf(0) }
    var loadH by remember { mutableStateOf(0) }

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
     * chain resolved against a 0-height containing block. So the
     * load is POSTED from the layout callback (one frame later)
     * instead of loading synchronously inside it — and onPageFinished
     * still self-heals if the layout comes out collapsed (see below).
     *
     * Retest-4 correction (2026-12-10): the timing theory is WRONG.
     * A posted load AND a collapse reload at stable size AND
     * `useWideViewPort=false` (Tinni's setting) all gave the
     * IDENTICAL diag (`bodyH=0 wrapH=0 vpH=0`, innerHeight 178).
     * The percentage heights on html/body resolve to 0 in this
     * WebView no matter when or how the page loads — while the same
     * page in Chrome and in Tinni's Flutter WebView resolves them
     * correctly. So the load stays gated on a real layout (harmless
     * and still correct), but the actual fix is in onPageFinished:
     * explicit pixel heights injected into the page (see below).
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
                    // Honour the page's viewport meta (width=device-width)
                    // so the carousel lays out at the device width — the
                    // page is designed for it. (Retest-4 proved this
                    // setting is NEUTRAL for the collapse: false gave
                    // the identical diag. Kept true for the intended
                    // layout; the collapse is fixed by the explicit
                    // heights in onPageFinished, not by this setting.)
                    // loadWithOverviewMode is deliberately NOT set (PR #64
                    // added it on a guess): with width=device-width there
                    // is nothing for overview mode to fit, and it can lock
                    // in a bad initial scale when the page loads before
                    // the view has its real size — the meta's
                    // initial-scale=1 is the correct scale.
                    settings.useWideViewPort = true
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
                            // DIAGNOSTIC + SELF-HEAL: log the real layout
                            // viewport so the emulator retest can prove
                            // from logcat whether the page laid out at
                            // the view's real size.
                            //
                            // Retest-3/4 finding (2026-12-10): the load
                            // happens at the real size (1017x467) and
                            // innerHeight IS 178 — yet the page's
                            // diagnostic shows `bodyH=0 wrapH=0 vpH=0`
                            // (html 178, body 0). Posted loads, a reload
                            // at stable size, and useWideViewPort=false
                            // all gave the IDENTICAL diag: the percentage
                            // heights on html/body resolve to 0 in this
                            // WebView no matter when or how the page
                            // loads. `innerHeight` alone therefore does
                            // NOT prove a good layout — the collapse check
                            // below ALSO looks at the `.viewport` height.
                            //
                            // FIX (retest-5): when the layout is
                            // collapsed, inject EXPLICIT pixel heights
                            // into the page (html/body/.wrap = the view's
                            // real height in CSS px). Percentage heights
                            // are what fail here; an explicit px height
                            // bypasses the broken resolution entirely,
                            // and everything below it (`.viewport`
                            // flex:1, `.track` height:100%) then lays out
                            // from a definite parent. Kotlin-side only —
                            // the shared H5 file is untouched. The
                            // injection is idempotent (same heights each
                            // time) and a reload re-injects at the new
                            // size, so no guard flag is needed.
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
                                if (viewportCollapsed || flexCollapsed) {
                                    val hPx = viewHCss.toInt()
                                    Log.d(
                                        "H5Banner",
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
                                            "H5Banner",
                                            "inject: $injectResult",
                                        )
                                    }
                                    // Re-measure shortly after the
                                    // injection so the retest can prove
                                    // from logcat whether the viewport
                                    // expanded (expect vpH ~ viewH - 26).
                                    wv.postDelayed({
                                        wv.evaluateJavascript(
                                            "(function(){var v=document.querySelector('.viewport');" +
                                                "return 'after-inject vpH='+v.offsetHeight+" +
                                                "' ih='+window.innerHeight;})()",
                                        ) { afterResult ->
                                            Log.d(
                                                "H5Banner",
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
