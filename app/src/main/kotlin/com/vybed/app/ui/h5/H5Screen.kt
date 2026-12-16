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
import com.vybed.app.data.AppContext
import com.vybed.app.data.api.ApiOrigin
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
 * Offer bridge (`window.VybeD.buyOffer` / `offerComplete`).
 *
 * Fail-closed: money is OFF and no Play product exists for this
 * app yet, so [buyOffer] honestly answers `offer_error/unavailable`
 * (the page shows "Payments are not available yet.") — never a
 * fake success, and nothing is credited on the client. When money
 * is turned on with a real Play product, this is the one place
 * that launches Billing and hands the purchase token to the page;
 * the server verifies and credits (3,000,000 Ludo tokens + cow
 * dice skin + 3,000,000 coins for 0.20 USD, server-decided).
 * [offerComplete] acknowledges only after the server credited;
 * while unavailable there is nothing to acknowledge.
 */
private class OfferBridge(private val webView: () -> WebView?) {
    @JavascriptInterface
    fun buyOffer(productId: String) {
        val wv = webView() ?: return
        wv.post {
            wv.evaluateJavascript(
                "window.__vybeDOfferResult&&window.__vybeDOfferResult(" +
                    "{type:'offer_error',code:'unavailable'})",
                null,
            )
        }
    }

    @JavascriptInterface
    fun offerComplete(orderId: String) {
        // Nothing was purchased while payments are unavailable, so
        // there is nothing to acknowledge/complete.
    }
}

/**
 * H5 pages — REAL URLs (2026-12-08, Mr. Wrong: "Har h5 wala funtion
 * bhi real lagna chahiye").
 *
 * GCloud connect (2026-12-11, Mr. Wrong: "Okk jaldi complete kar
 * isko connect kar ke"): the shared H5 lives in ONE public bucket
 * (`darkvibex-h5`) and the live game API on Cloud Run
 * ([GCLOUD_API_BASE], 15/15 PASS 2026-12-10) — the same pages +
 * API VybeD / Tinni use. Every page below was verified live
 * (HTTP 200) before this change.
 *
 * App-only rule (STILL in force — Native has no backend, no
 * server, no Worker connection): NO session token is passed
 * (`?token=` is never appended here) and the Google login is the
 * VybeD OAuth placeholder. The pages therefore run on their
 * built-ins + the public GCloud API: lobbies, boards, tasks and
 * check-in work; anything that needs a token / the Wallet /
 * gift-send degrades gracefully on the page itself (gift send is
 * 503-gated server-side, `gift_currency_unavailable`; wallet is
 * 503-gated, `wallet_unavailable` — the migration was NOT run).
 * When the backend connects, append `?token=` (+ `?room=` /
 * `?user=` where the page reads them) at the call site via
 * [urlFor] with params — the pages already accept all of them.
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
    /**
     * This app's OWN backend origin (2026-12-12 per-app isolation),
     * decoded at runtime from obfuscated fragments — never a
     * readable URL in source. H5 pages call only this backend
     * with `?app=native`.
     */
    val GCLOUD_API_BASE: String get() = ApiOrigin.origin

    /** One shared H5 bucket for VybeD / Tinni / Native. */
    const val H5_BUCKET_BASE: String =
        "https://storage.googleapis.com/darkvibex-h5/"

    /** URL-encoded [GCLOUD_API_BASE] for the pages' `?api=` param. */
    val GCLOUD_API_ENCODED: String
        get() = java.net.URLEncoder.encode(GCLOUD_API_BASE, Charsets.UTF_8)
            .replace("+", "%20")

    /**
     * Page key -> bucket path for every shared H5 page. The URL is
     * built by [gcloudUrl]: bucket + path +
     * `?app=native&api=<GCloud API base>`. `app=native` picks the
     * VybeD brand; `api=` is what the game pages call (Chess /
     * Ludo / Uno lobbies + boards, Girls Party, Greedy Girl).
     * Verified HTTP 200 for every path below (2026-12-11).
     */
    val gcloudPages: Map<String, String> = mapOf(
        "chess-lobby" to "chess-lobby.html",
        "chess" to "chess.html",
        "ludo-lobby" to "ludo-lobby.html",
        "ludo" to "ludo.html",
        "uno-lobby" to "uno-lobby.html",
        "uno" to "uno.html",
        "girls-party" to "girls-party.html",
        "greedy-girl" to "greedy-girl.html",
        "aviator" to "aviator.html",
        "lucky777" to "lucky777.html",
        "megawheel" to "megawheel.html",
        "dragontiger" to "dragontiger.html",
        "cp" to "cp.html",
        "family-home" to "family-detail.html",
        "family-members" to "family-members.html",
        "family-monthly-ranking" to "family-monthly-ranking.html",
        "family-rooms" to "family-rooms.html",
        "family-top" to "top-families.html",
        "gift-upload" to "gift-upload.html",
        "id-level" to "id-level.html",
        "legal" to "legal.html",
        "profile-card" to "profile-card.html",
        "ranking" to "ranking.html",
        "rocket-fly" to "rocket-fly.html",
        "room-gift-ranking" to "room-gift-ranking.html",
        "unique-id-store" to "unique-id-store.html",
        "weekly-signin" to "weekly-signin.html",
        "wishing-well" to "wishing-well.html",
        "vip" to "vip/vip.html",
        "store" to "store/store.html",
        // Legacy keys kept working: "ludo" IS the board (room ke
        // andar), "ludo-lobby" is the Discover lobby.
    )

    /** Page key -> real H5 URL (pages NOT in the shared bucket). */
    val urls: Map<String, String> = mapOf(
        // Events-tab pages (Party -> Events): the shared bucket
        // room-events page renders each event by slug (2026-12-13;
        // the old Pages URLs only served the site homepage).
        "weekly-cp" to
            "https://storage.googleapis.com/darkvibex-h5/room-events.html?event=weekly-cp",
        "royal-events" to
            "https://storage.googleapis.com/darkvibex-h5/room-events.html?event=royal-events",
        // Party banner carousel (2026-12-10): shared H5 page in the
        // public bucket. `?app=native` picks the VybeD brand; NO token
        // and NO `?api=` — this app is still app-only / no backend, so
        // the page shows its built-ins + promos only. When the backend
        // connects, append `?token=` (+ `?api=` if needed) here and
        // owner banners will appear — the page already accepts both.
        "party-banners" to
            "https://storage.googleapis.com/darkvibex-h5/party-banners.html?app=native",
        // Room events banner carousel (2026-12-10): same shared
        // bucket, same no-token rule as party-banners above — the
        // page shows its built-ins (Weekly CP / VIP Celebration /
        // Family Party) until the backend connects.
        "room-events-banners" to
            "https://storage.googleapis.com/darkvibex-h5/room-events-banners.html?app=native",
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
        "chess-lobby" to "Chess",
        "chess" to "Chess",
        "ludo" to "Ludo",
        "ludo-lobby" to "Ludo",
        "uno-lobby" to "Uno",
        "uno" to "Uno",
        "girls-party" to "Girls Party",
        "greedy-girl" to "Greedy Girl",
        "aviator" to "Aviator",
        "lucky777" to "Lucky 777",
        "megawheel" to "Mega Wheel",
        "dragontiger" to "Dragon Tiger",
        "cp" to "CP",
        "wishing-well" to "Wishing Well",
        "family-home" to "Family",
        "family-members" to "Family Members",
        "family-monthly-ranking" to "Family Ranking",
        "family-rooms" to "Family Rooms",
        "family-top" to "Top Families",
        "gift-upload" to "Upload Gift",
        "id-level" to "ID Level",
        "legal" to "Legal",
        "profile-card" to "Profile",
        "ranking" to "Ranking",
        "rocket-fly" to "Rocket",
        "room-gift-ranking" to "Gift Ranking",
        "unique-id-store" to "Unique ID",
        "weekly-signin" to "Weekly Sign-in",
        "weekly-cp" to "Weekly CP",
        "royal-events" to "Royal Events",
        "party-banners" to "Party",
        "room-events-banners" to "Events",
        "room-events" to "Events",
    )

    /**
     * Hourly cache bucket `yyyyMMddHH` (UTC). H5 pages used to open
     * on a FIXED URL with `LOAD_DEFAULT`, so a bucket object served
     * with a long `Expires` could keep the WebView on a stale copy
     * (Greedy purana design, 2026-12-14). Appending `&t=<bucket>`
     * keeps the HTTP cache fast inside the same hour (same URL) and
     * forces a fresh fetch at most one hour after an H5 update.
     */
    fun hourlyBucket(nowMs: Long = System.currentTimeMillis()): String =
        java.text.SimpleDateFormat("yyyyMMddHH", java.util.Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date(nowMs))

    /**
     * Live fix (2026-12-16): the H5 version comes from the server
     * file `live/native.json` (no-cache), not from the APK. Fixing
     * an H5 page on the server + bumping that one small file makes
     * the fix show in the already-installed app on the next page
     * open — no new APK. Until the first refresh lands, the hourly
     * bucket is the fallback; the H5 HTML is also served no-cache,
     * so the WebView revalidates and picks up a changed page even
     * on the same URL.
     */
    @Volatile
    var liveVersion: String? = null
        private set

    /** Bucket actually used in H5 URLs: live version, else hourly. */
    fun liveBucket(): String = liveVersion ?: hourlyBucket()

    @Volatile
    private var lastRefreshMs: Long = 0L

    /**
     * Best-effort background refresh; never blocks, never throws.
     * Throttled so repeated page opens cannot spawn thread storms;
     * called on warm-up and on every H5 page open, so a server fix
     * + version bump shows on the NEXT page open in the same
     * already-installed app, without an APK change.
     */
    fun refreshLiveVersion() {
        val now = System.currentTimeMillis()
        if (now - lastRefreshMs < 5000L) return
        lastRefreshMs = now
        Thread {
            runCatching {
                val conn = (java.net.URL(H5_BUCKET_BASE + "live/native.json")
                    .openConnection() as java.net.HttpURLConnection).apply {
                    connectTimeout = 3000
                    readTimeout = 3000
                    setRequestProperty("Cache-Control", "no-cache")
                }
                if (conn.responseCode == 200) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val v = jsonStringField(body, "h5Version")?.trim()
                    if (!v.isNullOrEmpty() &&
                        Regex("^[A-Za-z0-9._-]{1,64}$").matches(v)
                    ) {
                        liveVersion = v
                    }
                }
                conn.disconnect()
            }
        }.apply { isDaemon = true }.start()
    }

    /** [url] with `t=<hourly bucket>` appended (never duplicated). */
    fun withHourlyBucket(url: String, bucket: String = liveBucket()): String {
        if (Regex("[?&]t=").containsMatchIn(url)) return url
        val sep = if (url.contains("?")) "&" else "?"
        return "$url${sep}t=$bucket"
    }

    /**
     * Shared-bucket URL for a [gcloudPages] path:
     * bucket + path + `?app=native&api=<encoded GCloud API base>`,
     * plus [extraParams] (URL-encoded, e.g. `room` / `user`) and the
     * hourly cache bucket `&t=` (see [hourlyBucket]).
     * Pure string building — no Android class, unit-tested.
     */
    fun gcloudUrl(
        pagePath: String,
        extraParams: Map<String, String> = emptyMap(),
        bucket: String = liveBucket(),
    ): String {
        val base = H5_BUCKET_BASE + pagePath.removePrefix("/") +
            "?app=native&api=" + GCLOUD_API_ENCODED
        if (extraParams.isEmpty()) return withHourlyBucket(base, bucket)
        val extra = extraParams.entries.joinToString("&") { (key, value) ->
            java.net.URLEncoder.encode(key, Charsets.UTF_8).replace("+", "%20") + "=" +
                java.net.URLEncoder.encode(value, Charsets.UTF_8).replace("+", "%20")
        }
        return withHourlyBucket("$base&$extra", bucket)
    }

    /** Real H5 URL for [key]; unknown keys fall back to the H5 root. */
    fun urlFor(key: String, bucket: String = liveBucket()): String =
        gcloudPages[key]?.let { gcloudUrl(it, bucket = bucket) }
            ?: withHourlyBucket(
                urls[key]?.let { AppContext.withNativeAppParam(it) }
                    ?: AppContext.withNativeAppParam(H5_BUCKET_BASE + "room-events.html"),
                bucket,
            )

    /**
     * Real H5 URL for [key] with extra query params (the game
     * pages read `room` / `user` / `name` / `points` from the URL;
     * NO token is ever added here — app-only, see the header
     * comment). Blank values are skipped; unknown keys fall back
     * to the H5 root with the params still appended.
     */
    fun urlFor(
        key: String,
        params: Map<String, String>,
        bucket: String = liveBucket(),
    ): String {
        val clean = params.filter { it.key.isNotBlank() && it.value.isNotBlank() }
        val pagePath = gcloudPages[key]
        if (pagePath != null) return gcloudUrl(pagePath, clean, bucket)
        val base = urls[key]?.let { AppContext.withNativeAppParam(it) }
            ?: AppContext.withNativeAppParam(H5_BUCKET_BASE + "room-events.html")
        if (clean.isEmpty()) return withHourlyBucket(base, bucket)
        val sep = if (base.contains("?")) "&" else "?"
        val extra = clean.entries.joinToString("&") { (k, v) ->
            java.net.URLEncoder.encode(k, Charsets.UTF_8).replace("+", "%20") + "=" +
                java.net.URLEncoder.encode(v, Charsets.UTF_8).replace("+", "%20")
        }
        return withHourlyBucket("$base$sep$extra", bucket)
    }

    /**
     * Full URL of one event's page (2026-12-10). The carousel sends
     * the page address in `eventPage`
     * (`room-events.html?event=<slug>&name=...&img=...&app=native`) —
     * the name/img live ONLY in that string, so it is resolved
     * against the shared bucket base and used as-is. When the
     * carousel sent no page (or a bare slug), the URL is built from
     * the target slug instead.
     */
    fun roomEventsUrl(
        target: String,
        eventPage: String?,
        bucket: String = liveBucket(),
    ): String {
        val base = "https://storage.googleapis.com/darkvibex-h5/"
        val raw = eventPage?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            // Per-app isolation: an event page that arrives with a
            // missing/invalid/other-app `?app=` is forced to this
            // app before it can load or make any request.
            if (raw.startsWith("http://") || raw.startsWith("https://")) {
                return withHourlyBucket(AppContext.withNativeAppParam(raw), bucket)
            }
            return withHourlyBucket(
                AppContext.withNativeAppParam(base + raw.removePrefix("/")),
                bucket,
            )
        }
        return withHourlyBucket(
            base + "room-events.html?event=" +
                android.net.Uri.encode(target.trim()) + "&app=native",
            bucket,
        )
    }

    /** Header title for [key]; unknown keys show the key itself. */
    fun titleFor(key: String): String = titles[key] ?: key
}

/**
 * WebView warm-up (perf 2026-12-13): the FIRST WebView creation in a
 * process pays Chromium init (the game-open lag). Creating one
 * throwaway WebView early — on the games list, before the user taps
 * a game — pays that cost up front, so the real game WebView opens
 * fast. Once per process; never attached, never loads a page.
 */
object H5WebViewWarmUp {
    @Volatile
    private var warmed = false
    private var holder: WebView? = null

    fun warm(context: android.content.Context) {
        H5Pages.refreshLiveVersion()
        if (warmed) return
        warmed = true
        runCatching {
            holder = WebView(context.applicationContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                loadUrl("about:blank")
            }
        }
    }
}

/**
 * Generic H5 screen — a header (back + title) over an Android WebView.
 *
 * - JavaScript enabled (the Dart H5 pages need it).
 * - Loading indicator while the page loads.
 * - Error state ("Page failed to load" + Retry) when the page errors —
 *   the URLs are the real GCloud bucket pages, so an error here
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
    authHeaders: Map<String, String> = H5Guard.h5AuthHeaders(null, null),
    /**
     * Room events page close (2026-12-10): when non-null, a
     * `DvxEventBanners` JS bridge is registered and the events
     * page's X button (`{action:'close'}`) calls this — the caller
     * pops the screen. Null for every other page (no bridge).
     */
    onEventClose: (() -> Unit)? = null,
    /**
     * Banner room-open (Ludo pages): when non-null, a `DvxBanners`
     * JS bridge is registered and the H5 banner popup's Confirm
     * (`{action:'open',target:'room',roomId}`) calls this with the
     * room id — the caller enters that room directly. The popup
     * already confirmed in H5, so no second dialog here. Null for
     * every other page (no bridge).
     */
    onOpenRoomById: ((String) -> Unit)? = null,
    /**
     * Aviator game bridge (2026-12-13): when non-null, registered
     * as the `window.a` JavascriptInterface the aviator H5 page
     * posts `{action: ...}` messages to; answers come back through
     * `window.__dvxGameResult(...)`. Null for every other page.
     */
    aviatorBridge: AviatorGameBridge? = null,
    /**
     * Lucky 777 game bridge (2026-12-14): same `window.a` channel
     * as Aviator, only on the lucky777 page. Null elsewhere.
     */
    lucky777Bridge: Lucky777GameBridge? = null,
    /**
     * Mega Wheel game bridge (2026-12-14): same `window.a` channel
     * as Lucky 777, only on the megawheel page. Null elsewhere.
     */
    megawheelBridge: MegaWheelGameBridge? = null,
    /**
     * Dragon Tiger game bridge (2026-12-14): same `window.a` channel
     * as Mega Wheel, only on the dragontiger page. Null elsewhere.
     */
    dragontigerBridge: DragonTigerGameBridge? = null,
    greedyBridge: GreedyGameBridge? = null,
) {
    // Live fix: refresh the server H5 version on every page open
    // (background, throttled) so the next open uses the newest.
    remember { H5Pages.refreshLiveVersion(); true }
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
        Log.d("H5Screen", "load at ${wv.width}x${wv.height}")
        // GUARD: never load an API URL — show the error UI instead
        // of a raw JSON body.
        if (H5Guard.isApiUrl(url) || AppContext.shouldBlockH5Navigation(url)) {
            // API address, or a shared H5 page with a missing /
            // invalid / other-app `?app=`: never load it, so it can
            // never make a request in the wrong app's context.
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
                            // Perf: reuse cached page assets on
                            // repeat opens (HTTP cache), load images
                            // eagerly, and let game audio start
                            // without an extra tap. LOAD_DEFAULT
                            // alone can hold a stale page when the
                            // bucket sends a long Expires — the
                            // hourly `&t=` bucket in the URL (see
                            // H5Pages.hourlyBucket) is what bounds
                            // staleness to at most one hour while
                            // same-hour opens stay cached/fast.
                            settings.cacheMode =
                                android.webkit.WebSettings.LOAD_DEFAULT
                            settings.loadsImagesAutomatically = true
                            settings.mediaPlaybackRequiresUserGesture = false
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
                                    if (target.isNotEmpty() &&
                                        (H5Guard.isApiUrl(target) ||
                                            AppContext.shouldBlockH5Navigation(target))
                                    ) {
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
                            // Offer bridge: always registered so the
                            // lobby button gets the honest unavailable
                            // answer instead of doing nothing.
                            addJavascriptInterface(OfferBridge { this }, "VybeD")
                            // Aviator bridge: only when the caller
                            // opened the aviator page (window.a).
                            val gameBridge = aviatorBridge
                            if (gameBridge != null) {
                                val self = this
                                gameBridge.attach { self }
                                addJavascriptInterface(gameBridge, "a")
                            }
                            // Lucky 777 bridge: same window.a
                            // channel, only on the lucky777 page
                            // (never both bridges at once).
                            val luckyBridge = lucky777Bridge
                            if (luckyBridge != null) {
                                val self = this
                                luckyBridge.attach { self }
                                addJavascriptInterface(luckyBridge, "a")
                            }
                            // Mega Wheel bridge: same window.a
                            // channel, only on the megawheel page
                            // (never two game bridges at once).
                            val megaBridge = megawheelBridge
                            if (megaBridge != null) {
                                val self = this
                                megaBridge.attach { self }
                                addJavascriptInterface(megaBridge, "a")
                            }
                            // Dragon Tiger bridge: same window.a
                            // channel, only on the dragontiger page
                            // (never two game bridges at once).
                            val dragonBridge = dragontigerBridge
                            if (dragonBridge != null) {
                                val self = this
                                dragonBridge.attach { self }
                                addJavascriptInterface(dragonBridge, "a")
                            }
                            val greedyGameBridge = greedyBridge
                            if (greedyGameBridge != null) {
                                val self = this
                                greedyGameBridge.attach { self }
                                addJavascriptInterface(greedyGameBridge, "a")
                            }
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
                            // Banner room-open bridge (Ludo pages):
                            // same DvxBanners channel + parser as the
                            // Party carousel. Only a room-open message
                            // routes; everything else is ignored. The
                            // bridge runs off the main thread, so post
                            // back first. No NavGuard wrap here: the
                            // caller's room-open already goes through
                            // the shell's tryNavigate, and a nested
                            // tryNavigate would be rejected while the
                            // outer one is in flight.
                            val roomCallback = onOpenRoomById
                            if (roomCallback != null) {
                                val self = this
                                addJavascriptInterface(
                                    BannerBridge { msg ->
                                        val roomId = bannerRoomTarget(msg)
                                            ?: return@BannerBridge
                                        self.post { roomCallback(roomId) }
                                    },
                                    "DvxBanners",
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
                    // Small spinner only — the page shows as soon as
                    // it paints instead of hiding behind a white box
                    // until onPageFinished.
                    Box(
                        modifier = Modifier.fillMaxSize(),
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
