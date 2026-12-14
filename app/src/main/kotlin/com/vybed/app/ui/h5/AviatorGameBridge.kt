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
                aviatorErrorJson(request.action, request.requestId, "network", request.req)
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
            return aviatorBalanceJson(appState.coins.value, request.req)
        }
        val api = appState.backendApi()
            ?: return aviatorErrorJson(request.action, request.requestId, "unavailable", request.req)
        return when (request.action) {
            "round" -> aviatorResultJson("round", request.requestId, api.aviatorRound() ?: api.aviatorRound(), request.req)
            "my_bets" -> aviatorResultJson("my_bets", request.requestId, api.aviatorMyBets() ?: api.aviatorMyBets(), request.req)
            "history" -> aviatorResultJson("history", request.requestId, api.aviatorHistory() ?: api.aviatorHistory(), request.req)
            "bet" -> {
                if (request.amount <= 0L) {
                    aviatorErrorJson("bet", request.requestId, "bad_amount", request.req)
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
                    aviatorResultJson("bet", requestId, server, request.req)
                }
            }
            "cashout" -> {
                if (request.requestId.isBlank()) {
                    aviatorErrorJson("cashout", request.requestId, "bad_request", request.req)
                } else {
                    val server = api.aviatorCashout(request.requestId)
                    if (aviatorServerOk(server)) appState.refreshWallet()
                    aviatorResultJson("cashout", request.requestId, server, request.req)
                }
            }
            else -> aviatorErrorJson(request.action, request.requestId, "unknown_action", request.req)
        }
    }
}
