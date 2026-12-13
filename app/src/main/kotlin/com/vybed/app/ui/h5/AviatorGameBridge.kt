package com.vybed.app.ui.h5

import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.vybed.app.data.api.ApiClient
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Aviator game bridge (2026-12-13) — registered as `window.a` on
 * the aviator H5 page only (see [H5Screen]).
 *
 * Every action rides the app's existing backend client
 * ([AppState.backendApi]): the Native GCloud base with the
 * `X-App-Id: native` + session auth interceptor — the same pattern
 * Greedy Girl / Girls Party use. The page itself never sees a token.
 *
 * Actions: `round`, `my_bets`, `history`, `bet`
 * (`{amount, request_id, auto_cashout}`, coins from 5,000, amounts
 * from server config), `cashout` (`{request_id}`) and `balance`
 * (wallet refreshed from the server, then answered). After a
 * successful bet / cashout the wallet is refreshed too, so the app
 * balance and the page balance never drift apart. Answers go back
 * through `window.__dvxGameResult(...)` — see [aviatorResultJson].
 */
class AviatorGameBridge(private val appState: AppState) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webViewProvider: () -> WebView? = { null }

    /** Called by [H5Screen] when the WebView is created. */
    fun attach(provider: () -> WebView?) {
        webViewProvider = provider
    }

    @JavascriptInterface
    fun postMessage(json: String) {
        val request = parseAviatorBridgeRequest(json) ?: return
        scope.launch {
            val result = runCatching { handle(request) }.getOrElse {
                aviatorErrorJson(request.action, request.requestId, "network")
            }
            val webView = webViewProvider() ?: return@launch
            webView.post {
                webView.evaluateJavascript(
                    "window.__dvxGameResult&&window.__dvxGameResult($result)",
                    null,
                )
            }
        }
    }

    private suspend fun handle(request: AviatorBridgeRequest): String {
        if (request.action == "balance") {
            // Server truth first; offline keeps the last-known coins.
            appState.refreshWallet()
            return aviatorBalanceJson(appState.coins.value)
        }
        val api = appState.backendApi()
            ?: return aviatorErrorJson(request.action, request.requestId, "unavailable")
        return when (request.action) {
            "round" -> aviatorResultJson("round", request.requestId, api.aviatorRound())
            "my_bets" -> aviatorResultJson("my_bets", request.requestId, api.aviatorMyBets())
            "history" -> aviatorResultJson("history", request.requestId, api.aviatorHistory())
            "bet" -> {
                if (request.amount <= 0L) {
                    aviatorErrorJson("bet", request.requestId, "bad_amount")
                } else {
                    // request_id is the dedup key: the page's id is
                    // used as-is (a retry reuses it); only a missing
                    // id gets a fresh one.
                    val requestId = request.requestId.ifBlank {
                        ApiClient.newIdempotencyKey()
                    }
                    val server = api.aviatorBet(
                        amount = request.amount,
                        requestId = requestId,
                        autoCashout = request.autoCashout,
                    )
                    if (aviatorServerOk(server)) appState.refreshWallet()
                    aviatorResultJson("bet", requestId, server)
                }
            }
            "cashout" -> {
                if (request.requestId.isBlank()) {
                    aviatorErrorJson("cashout", request.requestId, "bad_request")
                } else {
                    val server = api.aviatorCashout(request.requestId)
                    if (aviatorServerOk(server)) appState.refreshWallet()
                    aviatorResultJson("cashout", request.requestId, server)
                }
            }
            else -> aviatorErrorJson(request.action, request.requestId, "unknown_action")
        }
    }
}
