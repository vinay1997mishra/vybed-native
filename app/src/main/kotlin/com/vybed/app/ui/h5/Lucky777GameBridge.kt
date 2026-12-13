package com.vybed.app.ui.h5

import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.vybed.app.data.api.ApiClient
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Lucky 777 game bridge (2026-12-14) — registered as `window.a` on
 * the lucky777 H5 page only (see [H5Screen]). Exact Aviator pattern:
 * every action rides the app's existing backend client
 * ([AppState.backendApi]) with the `X-App-Id: native` + session auth
 * interceptor; the page itself never sees a token, and the backend
 * reply goes back to the page as-is through
 * `window.__dvxGameResult(...)` (see [aviatorResultJson]).
 *
 * Actions: `state` (GET /api/games/lucky777/state), `spin`
 * (`{amount, request_id}` -> POST /api/games/lucky777/spin),
 * `my_spins` (GET /api/games/lucky777/my-spins), `balance` (wallet
 * refreshed from the server, then answered) and `open_recharge` —
 * the recharge bottom sheet slides up DIRECTLY over the game via
 * [onOpenRecharge]: no full page, no popup/confirm in between
 * (Mr. Wrong, 2026-12-14). After a successful spin the wallet is
 * refreshed too, so app and page balances never drift apart.
 */
class Lucky777GameBridge(
    private val appState: AppState,
    private val onOpenRecharge: () -> Unit,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webViewProvider: () -> WebView? = { null }

    /** Called by [H5Screen] when the WebView is created. */
    fun attach(provider: () -> WebView?) {
        webViewProvider = provider
    }

    @JavascriptInterface
    fun postMessage(json: String) {
        val request = parseLucky777BridgeRequest(json) ?: return
        if (request.action == "open_recharge") {
            // Direct: sheet up now, on the main thread. The reply
            // still goes back so the page knows it opened.
            mainHandler.post { onOpenRecharge() }
            reply(lucky777OpenRechargeJson(request.req))
            return
        }
        scope.launch {
            val result = runCatching { handle(request) }.getOrElse {
                aviatorErrorJson(request.action, request.requestId, "network", request.req)
            }
            reply(result)
        }
    }

    private fun reply(result: String) {
        val webView = webViewProvider() ?: return
        webView.post {
            webView.evaluateJavascript(
                "window.__dvxGameResult&&window.__dvxGameResult($result)",
                null,
            )
        }
    }

    private suspend fun handle(request: Lucky777BridgeRequest): String {
        if (request.action == "balance") {
            // Server truth first; offline keeps the last-known coins.
            appState.refreshWallet()
            return aviatorBalanceJson(appState.coins.value, request.req)
        }
        val api = appState.backendApi()
            ?: return aviatorErrorJson(request.action, request.requestId, "unavailable", request.req)
        return when (request.action) {
            "state" -> aviatorResultJson("state", request.requestId, api.lucky777State(), request.req)
            "my_spins" -> aviatorResultJson("my_spins", request.requestId, api.lucky777MySpins(), request.req)
            "spin" -> {
                if (request.amount <= 0L) {
                    aviatorErrorJson("spin", request.requestId, "bad_amount", request.req)
                } else {
                    // request_id is the dedup key: the page's id is
                    // used as-is (a retry reuses it); only a missing
                    // id gets a fresh one.
                    val requestId = request.requestId.ifBlank {
                        ApiClient.newIdempotencyKey()
                    }
                    val server = api.lucky777Spin(
                        amount = request.amount,
                        requestId = requestId,
                    )
                    if (aviatorServerOk(server)) appState.refreshWallet()
                    aviatorResultJson("spin", requestId, server, request.req)
                }
            }
            else -> aviatorErrorJson(request.action, request.requestId, "unknown_action", request.req)
        }
    }
}
