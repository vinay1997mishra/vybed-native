package com.vybed.app.ui.h5

import android.annotation.SuppressLint
import android.graphics.Bitmap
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
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * H5 pages — Phase 2 part D (LOCAL ONLY).
 *
 * Dart reference (read-only): the Flutter app shows its H5 pages (VIP,
 * Store, Ludo, Girls Party, Greedy Girl, wishing-well, family pages) in
 * a WebView; the real URLs come from the server (hidden_url) and point
 * at R2. The native app has NO backend yet, so every URL here is a
 * LOCAL PLACEHOLDER — `https://example.com/vybed-h5/<key>`. When
 * Mr. Wrong says so, the real R2 URLs replace these placeholders
 * (backend work — NOT in this phase).
 *
 * No network code lives here beyond the WebView itself: no networking
 * client, no API calls — the WebView just loads the placeholder URL.
 */
object H5Pages {
    /** Page key -> local placeholder URL. */
    val urls: Map<String, String> = mapOf(
        "vip" to "https://example.com/vybed-h5/vip",
        "store" to "https://example.com/vybed-h5/store",
        "ludo" to "https://example.com/vybed-h5/ludo",
        "girls-party" to "https://example.com/vybed-h5/girls-party",
        "greedy-girl" to "https://example.com/vybed-h5/greedy-girl",
        "wishing-well" to "https://example.com/vybed-h5/wishing-well",
        "family-home" to "https://example.com/vybed-h5/family-home",
        "family-top" to "https://example.com/vybed-h5/family-top",
        // Events-tab pages (Party -> Events): no backend page exists for
        // these yet either — same placeholder scheme until Phase 7.
        "weekly-cp" to "https://example.com/vybed-h5/weekly-cp",
        "royal-events" to "https://example.com/vybed-h5/royal-events",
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
    )

    /** Placeholder URL for [key]; unknown keys fall back to the H5 root. */
    fun urlFor(key: String): String =
        urls[key] ?: "https://example.com/vybed-h5"

    /** Header title for [key]; unknown keys show the key itself. */
    fun titleFor(key: String): String = titles[key] ?: key
}

/**
 * Generic H5 screen — a header (back + title) over an Android WebView.
 *
 * - JavaScript enabled (the Dart H5 pages need it).
 * - Loading indicator while the page loads.
 * - Error state ("Page failed to load" + Retry) when the page errors —
 *   local only, no server involved. The placeholder URLs are not real
 *   pages yet, so the error state is the expected local behaviour until
 *   the real R2 URLs land.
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
) {
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var webView by remember { mutableStateOf<WebView?>(null) }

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
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(
                                    view: WebView?,
                                    url: String?,
                                    favicon: Bitmap?,
                                ) {
                                    isLoading = true
                                    loadFailed = false
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    isLoading = false
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?,
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        isLoading = false
                                        loadFailed = true
                                    }
                                }

                                override fun onReceivedHttpError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    errorResponse: android.webkit.WebResourceResponse?,
                                ) {
                                    // Placeholder URLs are not real pages
                                    // yet (404) — show the local error state.
                                    if (request?.isForMainFrame == true &&
                                        (errorResponse?.statusCode ?: 200) >= 400
                                    ) {
                                        isLoading = false
                                        loadFailed = true
                                    }
                                }
                            }
                            loadUrl(url)
                            webView = this
                        }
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
                            "Page failed to load",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "This H5 page is a local placeholder for now — " +
                                "the real page comes with the backend.",
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = {
                                loadFailed = false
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
