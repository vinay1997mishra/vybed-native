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
 * Greedy Girl / Girls Party game bridge — registered as `window.a`
 * on those H5 pages only (see [H5Screen]). Server game hai, local
 * demo nahi: round/my_bets/history/bet sab backend se aate hain,
 * page ko token kabhi nahi milta.
 *
 * [greedy] true = greedy-girl endpoints, false = fruit-party
 * (Girls Party) endpoints. Bet: `{key, amount, request_id}`.
 * Answers go back through `window.__dvxGameResult(...)`.
 */
class GreedyGameBridge(
    private val appState: AppState,
    private val greedy: Boolean = true,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webViewProvider: () -> WebView? = { null }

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
            appState.refreshWallet()
            return aviatorBalanceJson(appState.coins.value, request.req)
        }
        val api = appState.backendApi()
            ?: return aviatorErrorJson(request.action, request.requestId, "unavailable", request.req)
        return when (request.action) {
            "round" -> aviatorResultJson(
                "round", request.requestId,
                if (greedy) api.greedyGirlRoundRaw() else api.fruitPartyRoundRaw(),
                request.req,
            )
            "my_bets" -> aviatorResultJson(
                "my_bets", request.requestId,
                if (greedy) api.greedyGirlMyBetsRaw() else api.fruitPartyMyBetsRaw(),
                request.req,
            )
            "history" -> aviatorResultJson(
                "history", request.requestId,
                if (greedy) api.greedyGirlHistoryRaw() else api.fruitPartyHistoryRaw(),
                request.req,
            )
            "bet" -> {
                val userId = appState.userId.value.orEmpty()
                if (request.amount <= 0L || request.key.isBlank() || userId.isBlank()) {
                    aviatorErrorJson("bet", request.requestId, "bad_amount", request.req)
                } else {
                    val requestId = request.requestId.ifBlank {
                        ApiClient.newIdempotencyKey()
                    }
                    val server = if (greedy) {
                        api.greedyGirlBetRaw(userId, request.key, request.amount, requestId)
                    } else {
                        api.fruitPartyBetRaw(userId, request.key, request.amount, requestId)
                    }
                    if (aviatorServerOk(server)) appState.refreshWallet()
                    aviatorResultJson("bet", requestId, server, request.req)
                }
            }
            else -> aviatorErrorJson(request.action, request.requestId, "unknown_action", request.req)
        }
    }
}
