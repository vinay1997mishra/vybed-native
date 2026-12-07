package com.vybed.app.ui.games

import androidx.compose.runtime.Composable
import com.vybed.app.data.state.AppState

/**
 * Fruit Party — Phase 6, LOCAL ONLY.
 *
 * Replaces the Phase 3 free-spin mini-game with the real betting
 * game, ported from Flutter `fruit_party_screen.dart`: 8 fruits with
 * the same multipliers (Lemon / Raspberry / Kiwi / Plum ×5, Banana
 * ×10, Strawberry ×15, Watermelon ×25, Cherry ×45) and the same
 * approved bet amounts (5,000 – 20,000,000). 30s rounds (20s bet +
 * 5s result + 5s popup), light spins and stops on the winning fruit
 * BEFORE the popup shows, popup auto-dismisses after 5s, last 7
 * results ALWAYS show, rounds restart at Round 1 at midnight,
 * results saved locally. Bets cut real local coins; wins credit at
 * settle.
 */
private val FRUIT_PARTY_CHOICES: List<BetChoice> = listOf(
    BetChoice("lemon", "\uD83C\uDF4B", "Lemon", 5),
    BetChoice("raspberry", "\uD83E\uDED0", "Raspberry", 5),
    BetChoice("kiwi", "\uD83E\uDD5D", "Kiwi", 5),
    BetChoice("plum", "\uD83C\uDF51", "Plum", 5),
    BetChoice("banana", "\uD83C\uDF4C", "Banana", 10),
    BetChoice("strawberry", "\uD83C\uDF53", "Strawberry", 15),
    BetChoice("watermelon", "\uD83C\uDF49", "Watermelon", 25),
    BetChoice("cherry", "\uD83C\uDF52", "Cherry", 45),
)

val FRUIT_PARTY_CONFIG: BettingGameConfig = BettingGameConfig(
    title = "Fruit Party",
    subtitle = "Bet on the fruit — the light spins, the winner pays.",
    choices = FRUIT_PARTY_CHOICES,
    betAmounts = listOf(5000L, 25000L, 100000L, 500000L, 2000000L, 10000000L, 20000000L),
    roundSeconds = ROUND_SECONDS_30,
    betSeconds = BET_SECONDS_30,
    resultsKey = "fruit-party",
)

@Composable
fun FruitPartyScreen(appState: AppState, onBack: () -> Unit) {
    BettingGameScreen(config = FRUIT_PARTY_CONFIG, appState = appState, onBack = onBack)
}
