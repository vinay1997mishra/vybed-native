package com.vybed.app.ui.h5

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.vybed.app.data.jsonStringField
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * JS bridge for the `DvxEventBanners` channel on an events page —
 * parsing only. The events page posts `{action:'close'}` from its X
 * button; the bridge reports it so the caller can pop the screen.
 * The bridge runs off the main thread, so the callback is posted
 * back to the WebView's handler first.
 */
private class EventCloseBridge(private val onClose: () -> Unit) {
    @JavascriptInterface
    fun postMessage(json: String) {
        val action = jsonStringField(json, "action")?.trim().orEmpty()
        if (action == "close") onClose()
    }
}

/**
 * H5 pages — REAL URLs (2026-12-08, Mr. Wrong: "Har h5 wala funtion
 * bhi real lagna chahiye").
 *
 * The Flutter app shows its H5 pages (VIP, Store, Ludo, Girls Party,
 * Greedy Girl, wishing-well, family pages) in a WebView; the real
 * pages live on `https://vybed.pages.dev/` (same H5 files the
 * Flutter app serves from R2). Every URL below was verified live
 * (HTTP 200) before this change — no `example.com` placeholder is
 * left in this file.
 *
 * No network code lives here beyond the WebView itself: no networking
 * client, no API calls — the WebView just loads the real URL.
 *
 * H5 GUARD (2026-12-08 — Weekly Rewards raw-JSON bug): the WebView
 * NEVER loads an API URL and NEVER renders a raw JSON error body.
 * [H5Guard.isApiUrl] blocks API addresses before load (and on every
 * in-page navigation); when a loaded page turns out to be a JSON
 * error body (`{"ok":false,"error":...}`) the screen shows the error
 * UI instead of the raw JSON. Auth headers ride along via
 * [authHeaders] once the backend connects (empty until then).
 */
object H5Pages {
    /** Page key -> real H5 URL on vybed.pages.dev (verified HTTP 200). */
    val urls: Map<String, String> = mapOf(
        "vip" to "https://vybed.pages.dev/vip.html",
        "store" to "https://vybed.pages.dev/store.html",
        "ludo" to "https://vybed.pages.dev/ludo.html",
        "girls-party" to "https://vybed.pages.dev/girls-party.html",
        "greedy-girl" to "https://vybed.pages.dev/greedy-girl.html",
        "wishing-well" to "https://vybed.pages.dev/wishing-well.html",
        "family-home" to "https://vybed.pages.dev/family-detail.html",
        "family-top" to "https://vybed.pages.dev/top-families.html",
        // Events-tab pages (Party -> Events).
        "weekly-cp" to "https://vybed.pages.dev/weekly-cp.html",
        "royal-events" to "https://vybed.pages.dev/royal-events.html",
        // Party banner carousel (2026-12-10): shared H5 page in the
        // public bucket. `?app=vybed` picks the VybeD brand; NO token
        // and NO `?api=` — this app is still app-only / no backend, so
        // the page shows its built-ins + promos only. When the backend
        // connects, append `?token=` (+ `?api=` if needed) here and
        // owner banners will appear — the page already accepts both.
        "party-banners" to
            "https://storage.googleapis.com/darkvibex-h5/party-banners.html?app=vybed",
        // Room events banner carousel (2026-12-10): same shared
        // bucket, same no-token rule as party-banners above — the
        // page shows its built-ins (Weekly CP / VIP Celebration /
        // Family Party) until the backend connects.
        "room-events-banners" to
            "https://storage.googleapis.com/darkvibex-h5/room-events-banners.html?app=vybed",
        // Room events page (2026-12-10): one template that renders
        // any `?event=<slug>` with its name + picture + "Coming
        // Soon". The full URL (with query params) is built by
        // [roomEventsUrl] — this base is only the page address.
        "room-events" to
            "https://storage.googleapis.com/darkvibex-h5/room-events.html",
    )

    /** Page key -> header title shown above the WebView. */
    val titles: Map<String, String> = mapOf(
        "vip" to "VIP",
        "store" to "Shop",
        "ludo" to "Ludo",
        "girls-party" to "Girls Party",
        "greedy-girl" to "Greedy Girl",
        "wishing-well" to "Wishing Well",
        "family-home" to "Family",
        "family-top" to "Top Families",
        "weekly-cp" to "Weekly CP",
        "royal-events" to "Royal Events",
        "party-banners" to "Party",
        "room-events-banners" to "Events",
        "room-events" to "Events",
    )

    /** Real H5 URL for [key]; unknown keys fall back to the H5 root. */
    fun urlFor(key: String): String =
        urls[key] ?: "https://vybed.pages.dev"

    /**
     * Full URL of one event's page (2026-12-10). The carousel sends
     * the page address in `eventPage`
     * (`room-events.html?event=<slug>&name=...&img=...&app=vybed`) —
     * the name/img live ONLY in that string, so it is resolved
     * against the shared bucket base and used as-is. When the
     * carousel sent no page (or a bare slug), the URL is built from
     * the target slug instead.
     */
    fun roomEventsUrl(target: String, eventPage: String?): String {
        val base = "https://storage.googleapis.com/darkvibex-h5/"
        val raw = eventPage?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
            return base + raw.removePrefix("/")
        }
        return base + "room-events.html?event=" +
            android.net.Uri.encode(target.trim()) + "&app=vybed"
    }

    /** Header title for [key]; unknown keys show the key itself. */
    fun titleFor(key: String): String = titles[key] ?: key
}

/**
 * Generic H5 screen — a header (back + title) over an Android WebView.
 *
 * - JavaScript enabled (the Dart H5 pages need it).
 * - Loading indicator while the page loads.
 * - Error state ("Page failed to load" + Retry) when the page errors —
 *   the URLs are the real vybed.pages.dev pages, so an error here
 *   means the page (or the network) really failed, not a placeholder.
 * - System back goes back inside the WebView when it can, else closes
 *   the screen (same [onBack] as the header back button, through the
 *   [NavGuard] like the other sub-screens — Wallet/Settings pattern).
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun H5Screen(
    title: String,
    url: String,
    navGuard: NavGuard,
    onBack: () -> Unit,
    /**
     * Auth headers for the WebView request — [H5Guard.h5AuthHeaders]
     * output. TODO-connect: empty until the backend is wired (the
     * coordinator passes the real session token + device id then);
     * with an empty map no header is sent and the load is unchanged.
     */
    authHeaders: Map<String, String> = emptyMap(),
    /**
     * Room events page close (2026-12-10): when non-null, a
     * `DvxEventBanners` JS bridge is registered and the events
     * page's X button (`{action:'close'}`) calls this — the caller
     * pops the screen. Null for every other page (no bridge).
     */
    onEventClose: (() -> Unit)? = null,
) {
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    // What failed: "generic" (load / HTTP error), "api" (the URL is
    // an API address, never a page), "json" (the page body is a raw
    // JSON error). The overlay text follows this — raw JSON is never
    // shown as content.
    var errorKind by remember { mutableStateOf("generic") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    // Load-once flag for the deferred load below.
    var loaded by remember { mutableStateOf(false) }

    /**
     * Loads the H5 page — ONLY when the WebView already has its real
     * laid-out size.
     *
     * Same defect as the banner carousels ([H5BannerCarousel]): the
     * PR #64 deferral (`update` + `wv.post { loadUrl }`) can still
     * load while the WebView is ~0 tall — retest-2 (2026-12-10)
     * proved from pixels that a page loaded that way lays out with
     * its `height:100%` chain resolved against a ~0-height viewport
     * and never re-expands. `View.post` runs after the current frame,
     * but that is not a layout guarantee. The only guarantee is a
     * layout callback that sees a non-zero size — see the
     * OnLayoutChangeListener in the factory below, which is the load
     * trigger (the `update` block only re-posts the same
     * size-checked attempt).
     *
     * Retest-3 correction (2026-12-10): loading AT the real size is
     * NOT enough — a banner page loaded at 1017x467 with
     * `innerHeight` correctly 178 still laid out with its
     * percentage chain resolved against a 0-height containing block
     * (`bodyH=0 wrapH=0 vpH=0`): the renderer had snapshotted the
     * WebView's 0x0 creation size and had not processed the resize
     * when the load reached it. So the load is POSTED from the
     * layout callback (one frame later) instead of loading
     * synchronously inside it.
     */
    fun tryLoad(wv: WebView) {
        if (loaded) return
        if (wv.width <= 0 || wv.height <= 0) return
        loaded = true
        Log.d("H5Screen", "load at ${wv.width}x${wv.height} url=$url")
        // GUARD: never load an API URL — show the error UI instead
        // of a raw JSON body.
        if (H5Guard.isApiUrl(url)) {
            isLoading = false
            errorKind = "api"
            loadFailed = true
        } else if (authHeaders.isEmpty()) {
            wv.loadUrl(url)
        } else {
            wv.loadUrl(url, authHeaders)
        }
    }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler {
        val wv = webView
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            goBack()
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            // ---- Header: back + title ----
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::goBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }

            // ---- WebView / loading / error ----
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White),
            ) {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            // Honour the page's viewport meta, like the
                            // Flutter WebView does — without this the page
                            // renders at the 980px default viewport.
                            // loadWithOverviewMode is deliberately NOT set
                            // (see [H5BannerCarousel]): with
                            // width=device-width there is nothing for
                            // overview mode to fit, and it can lock in a
                            // bad initial scale when the page loads before
                            // the view has its real size.
                            settings.useWideViewPort = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    isLoading = true
                                    loadFailed = false
                                    errorKind = "generic"
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                    // DIAGNOSTIC (retest-2): log the real
                                    // layout viewport so the emulator
                                    // retest can prove from logcat whether
                                    // the page laid out at the view's real
                                    // size (innerHeight should match the
                                    // view height in CSS px).
                                    view?.evaluateJavascript(
                                        "(function(){return window.innerWidth+'x'+window.innerHeight;})()",
                                    ) { result ->
                                        Log.d(
                                            "H5Screen",
                                            "page finished: $result " +
                                                "view=${view?.width}x${view?.height}",
                                        )
                                    }
                                    // GUARD: a raw JSON error body (HTTP 200
                                    // with `{"ok":false,...}`) must never
                                    // render as a page — check the body text
                                    // and swap in the error UI instead.
                                    view?.evaluateJavascript(
                                        "(function(){var t=(document.body?document.body.innerText:'').trim();" +
                                            "return (t.charAt(0)==='{'&&(t.indexOf('\"ok\":false')!==-1" +
                                            "||t.indexOf('\"ok\": false')!==-1||t.indexOf('\"error\"')!==-1))?1:0;})()",
                                    ) { result ->
                                        if (result?.trim() == "1") {
                                            isLoading = false
                                            errorKind = "json"
                                            loadFailed = true
                                        }
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    // GUARD: never navigate the WebView to
                                    // an API URL (in-page link / redirect).
                                    val target = request?.url?.toString().orEmpty()
                                    if (target.isNotEmpty() && H5Guard.isApiUrl(target)) {
                                        isLoading = false
                                        errorKind = "api"
                                        loadFailed = true
                                        return true
                                    }
                                    return false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        errorKind = "generic"
                                        loadFailed = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: android.webkit.WebResourceResponse?,
                                ) {
                                    // Real page returned an HTTP error —
                                    // show the error state.
                                    if (request?.isForMainFrame == true &&
                                        (errorResponse?.statusCode ?: 200) >= 400
                                    ) {
                                        isLoading = false
                                        errorKind = "generic"
                                        loadFailed = true
                                    }
                                }
                            }
                            // NOTE: no loadUrl() here, and no bare
                            // `wv.post` either. The factory runs during
                            // composition, before the WebView is laid out —
                            // at that point it is 0x0, and a page loaded
                            // then gets a 0-size viewport and can lay out
                            // collapsed (same defect as the banner
                            // carousel, emulator full check 2026-12-10 +
                            // retest-2). PR #64's `wv.post` deferral did
                            // NOT fix it — the load is gated on a real
                            // layout instead (see [tryLoad]).
                            //
                            // The OnLayoutChangeListener below is the load
                            // trigger: it fires only when the view actually
                            // has bounds. The load itself is POSTED (not
                            // run synchronously inside the layout
                            // callback): retest-3 proved that a load issued
                            // inside the layout pass reaches the renderer
                            // before it has processed the resize, so a
                            // percentage-height page can lay out collapsed
                            // even when loaded at the real size. (No
                            // reload-on-resize net here, unlike the
                            // carousels: this screen is full-screen, so a
                            // keyboard open/close legitimately resizes it
                            // and must not reload the page.)
                            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                                val wv = v as WebView
                                wv.post { tryLoad(wv) }
                            }
                            // The reference is kept here (back handling +
                            // Retry need it).
                            webView = this
                            // Room events page close bridge (2026-12-10):
                            // only when the caller asked for it — the
                            // events page posts {action:'close'} from its
                            // X button and the screen pops.
                            val closeCallback = onEventClose
                            if (closeCallback != null) {
                                val self = this
                                addJavascriptInterface(
                                    EventCloseBridge {
                                        self.post { closeCallback() }
                                    },
                                    "DvxEventBanners",
                                )
                            }
                        }
                    },
                    update = { wv ->
                        // Backup trigger only: re-post the same
                        // size-checked attempt (a no-op once the layout
                        // listener loaded). `post` alone is NOT the
                        // guarantee — retest-2 proved it fires before
                        // the view has its real size — so it never loads
                        // at 0 size (see tryLoad).
                        wv.post { tryLoad(wv) }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                if (isLoading && !loadFailed) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = VybeDColors.Gold)
                    }
                }

                if (loadFailed) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(VybeDColors.PurpleMid)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Text(
                            when (errorKind) {
                                "api" -> "This link is not a page"
                                "json" -> "This page returned an error"
                                else -> "Page failed to load"
                            },
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            when (errorKind) {
                                "api" -> "This link is not a page — " +
                                    "it cannot be opened here."
                                "json" -> "This page returned an error. " +
                                    "Please try again later."
                                else -> "This page is not available yet — " +
                                    "please try again later."
                            },
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                        // No Retry for an API URL — retrying the same
                        // address can never become a page.
                        if (errorKind != "api") {
                            Spacer(modifier = Modifier.height(16.dp))
                            OutlinedButton(
                                onClick = {
                                    loadFailed = false
                                    errorKind = "generic"
                                    isLoading = true
                                    webView?.reload()
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = VybeDColors.Gold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry", color = VybeDColors.Gold)
                            }
                        }
                    }
                }
            }
        }
    }
}
