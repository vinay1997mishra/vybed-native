package com.vybed.app.ui.games

import androidx.compose.runtime.Composable
import com.vybed.app.data.state.AppState

/**
 * Greedy Girl — Phase 6, LOCAL ONLY.
 *
 * Native local version of the Flutter `greedy_girl_screen.dart`
 * (foods, multipliers and bet amounts ported 1:1 from that file):
 * Tomato / Broccoli / Cucumber / Carrot ×5, Hot dog ×10, Corn ×15,
 * Lettuce ×25, Skewer ×45; bet amounts 100 – 5,000,000. The centre
 * girl shows in the middle of the board. Round rules exactly as
 * settled: 25s betting + 5s result + 5s popup = 35s round, light
 * spins and stops on the winning food BEFORE the popup shows, popup
 * auto-dismisses after 5s, last 7 results ALWAYS show, rounds
 * restart at Round 1 at midnight, results saved locally.
 */
private val GREEDY_GIRL_CHOICES: List<BetChoice> = listOf(
    BetChoice("tomato", "\uD83C\uDF45", "Tomato", 5),
    BetChoice("broccoli", "\uD83E\uDD66", "Broccoli", 5),
    BetChoice("cucumber", "\uD83E\uDD52", "Cucumber", 5),
    BetChoice("carrot", "\uD83E\uDD55", "Carrot", 5),
    BetChoice("hotdog", "\uD83C\uDF2D", "Hot dog", 10),
    BetChoice("corn", "\uD83C\uDF3D", "Corn", 15),
    BetChoice("lettuce", "\uD83E\uDD6C", "Lettuce", 25),
    BetChoice("skewer", "\uD83C\uDF62", "Skewer", 45),
)

val GREEDY_GIRL_CONFIG: BettingGameConfig = BettingGameConfig(
    title = "Greedy Girl",
    subtitle = "Bet on the food the greedy girl picks — watch the light spin.",
    choices = GREEDY_GIRL_CHOICES,
    betAmounts = listOf(100L, 1000L, 10000L, 50000L, 100000L, 200000L, 500000L, 1000000L, 5000000L),
    roundSeconds = ROUND_SECONDS_35,
    betSeconds = BET_SECONDS_35,
    resultsKey = "greedy-girl",
    centreEmoji = "\uD83D\uDC67",
    centreLabel = "Greedy Girl",
)

@Composable
fun GreedyGirlScreen(appState: AppState, onBack: () -> Unit) {
    BettingGameScreen(config = GREEDY_GIRL_CONFIG, appState = appState, onBack = onBack)
}
