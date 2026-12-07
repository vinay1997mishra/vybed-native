package com.vybed.app.ui.games

import androidx.compose.runtime.Composable
import com.vybed.app.data.state.AppState

/**
 * Girls Party — Phase 6, LOCAL ONLY.
 *
 * Native local version of the H5 game (the H5 key "girls-party" stays
 * in [com.vybed.app.ui.h5.H5Pages] for when the real R2 page lands
 * with the backend). The settled round rules apply exactly: 25s
 * betting + 5s result + 5s popup = 35s round, light spins and stops
 * on the winning girl BEFORE the popup shows, popup auto-dismisses
 * after 5s, last 7 results ALWAYS show, rounds restart at Round 1
 * at midnight, results saved locally. Girls Party shows NO girl
 * names — the six girls are "#1" to "#6" only.
 *
 * Local payout rule (no server config yet): the winning girl pays
 * 5x the bet placed on her.
 */
private val GIRLS_PARTY_CHOICES: List<BetChoice> = listOf(
    BetChoice("girl-1", "\uD83D\uDC69\uD83C\uDFFB", "#1", 5),
    BetChoice("girl-2", "\uD83D\uDC69\uD83C\uDFFC", "#2", 5),
    BetChoice("girl-3", "\uD83D\uDC69\uD83C\uDFFD", "#3", 5),
    BetChoice("girl-4", "\uD83D\uDC69\uD83C\uDFFE", "#4", 5),
    BetChoice("girl-5", "\uD83D\uDC69\uD83C\uDFFF", "#5", 5),
    BetChoice("girl-6", "\uD83D\uDC69\u200D\uD83E\uDDB0", "#6", 5),
)

val GIRLS_PARTY_CONFIG: BettingGameConfig = BettingGameConfig(
    title = "Girls Party",
    subtitle = "Pick the winning girl — no names, just pick your lucky one.",
    choices = GIRLS_PARTY_CHOICES,
    betAmounts = listOf(100L, 1000L, 10000L, 50000L, 100000L, 200000L, 500000L, 1000000L, 5000000L),
    roundSeconds = ROUND_SECONDS_35,
    betSeconds = BET_SECONDS_35,
    resultsKey = "girls-party",
)

@Composable
fun GirlsPartyScreen(appState: AppState, onBack: () -> Unit) {
    BettingGameScreen(config = GIRLS_PARTY_CONFIG, appState = appState, onBack = onBack)
}
