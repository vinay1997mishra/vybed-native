package com.vybed.app.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler

/** One bettable choice on a betting-game board. */
data class BetChoice(
    val key: String,
    val emoji: String,
    /** Display label — Girls Party uses "#1".." #6" (NO girl names). */
    val label: String,
    /** Payout multiplier on a win (Flutter-verified for Greedy/Fruit). */
    val multiplier: Int,
)

/** Static config for one betting game (Girls Party / Greedy Girl / Fruit Party). */
data class BettingGameConfig(
    val title: String,
    val subtitle: String,
    val choices: List<BetChoice>,
    val betAmounts: List<Long>,
    val roundSeconds: Int,
    val betSeconds: Int,
    /** Key for the last-7 store ("girls-party" / "greedy-girl" / "fruit-party"). */
    val resultsKey: String,
    /** Optional centre piece — Greedy Girl shows the centre girl here. */
    val centreEmoji: String? = null,
    val centreLabel: String? = null,
)

/**
 * Winner for a round — deterministic from the round number, so the
 * winner is stable across recompositions and identical for every
 * viewer of the same round (local stand-in for the server draw).
 */
fun winnerIndexFor(round: Int, choiceCount: Int): Int {
    if (choiceCount <= 0) return 0
    return ((round.toLong() * 2654435761L) % choiceCount).toInt()
}

/**
 * Betting-game screen — Phase 6, LOCAL ONLY.
 *
 * One shared engine drives Girls Party, Greedy Girl and Fruit Party:
 * - 35s rounds for Girls Party / Greedy Girl (25s bet + 5s result +
 *   5s popup), 30s for Fruit Party (20s bet + 5s result + 5s popup).
 * - Round number restarts at Round 1 at midnight (wall clock).
 * - The light spins during RESULT and STOPS on the winner for the
 *   last 2s, BEFORE the popup phase shows.
 * - The winner popup shows only during the 5s POPUP phase, then
 *   auto-dismisses when the next round starts.
 * - The last 7 results ALWAYS show (top strip, persisted locally).
 * - Bets cut real local coins at tap time; wins credit at settle.
 *   No demo anywhere — every round is real local logic.
 */
@Composable
fun BettingGameScreen(
    config: BettingGameConfig,
    appState: AppState,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VybeDColors.PurpleDeep),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = config.title,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
        }
        BettingGameContent(
            config = config,
            appState = appState,
            modifier = Modifier.weight(1f),
        )
    }
}

/** The same game content, usable as a 75% overlay (see [GameRoomScreen]). */
@Composable
fun BettingGameContent(
    config: BettingGameConfig,
    appState: AppState,
    modifier: Modifier = Modifier,
    onClose: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resultsStore = remember(config.resultsKey) { GameResultsStore(context, config.resultsKey) }
    val lastSeven by resultsStore.results.collectAsState()
    val coins by appState.coins.collectAsState()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedBet by remember { mutableLongStateOf(config.betAmounts.first()) }
    var myBets by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    var settledRound by remember { mutableIntStateOf(-1) }
    var notice by remember { mutableStateOf<String?>(null) }
    var lastWin by remember { mutableStateOf<Pair<Int, Long>?>(null) }

    // 250ms clock — same tick as the Flutter games (keeps the
    // countdown smooth between rounds).
    LaunchedEffect(Unit) {
        while (true) {
            delay(250)
            nowMillis = System.currentTimeMillis()
        }
    }

    // Perf: the 250ms clock tick only recomposes when a DISPLAYED
    // value actually changes (round / phase / seconds / lit light,
    // ~1x per second) — the whole game board used to recompose 4x
    // per second, which made bet taps feel slow. Bet placement,
    // settle timing and phase rules are unchanged.
    val clock by remember(config) {
        derivedStateOf {
            val round = roundNumberFor(nowMillis, config.roundSeconds)
            val (ph, secs) = phaseFor(nowMillis, config.roundSeconds, config.betSeconds)
            val winIdx = winnerIndexFor(round, config.choices.size)
            val elapsed = if (ph == GamePhase.RESULT) RESULT_SECONDS - secs else 0
            val lit = if (ph == GamePhase.RESULT) {
                spinningLightIndex(elapsed, winIdx, config.choices.size)
            } else if (ph == GamePhase.POPUP) {
                winIdx
            } else {
                -1
            }
            listOf(round, secs, winIdx, lit) to ph
        }
    }
    val (clockValues, phase) = clock
    val roundNumber = clockValues[0]
    val secondsLeft = clockValues[1]
    val winnerIndex = clockValues[2]
    val litIndex = clockValues[3]
    val winner = config.choices[winnerIndex]

    // Settle the round the moment betting closes (RESULT phase starts):
    // the winner is fixed for this round, wins credit now, the result
    // is recorded (last-7), and the POPUP phase that follows already
    // knows whether I won. Bets clear when the NEXT round's betting
    // opens — never before, so RESULT/POPUP still show my bets.
    LaunchedEffect(phase, roundNumber) {
        if (phase == GamePhase.RESULT && settledRound != roundNumber) {
            val totalBet = myBets.values.sum()
            val winBet = myBets[winner.key] ?: 0L
            val winAmount = winBet * winner.multiplier
            if (winAmount > 0) {
                appState.adjustCoins(winAmount)
            }
            if (totalBet > 0 || winAmount > 0) {
                appState.addTransaction(
                    label = "${config.title} Round $roundNumber: " +
                        if (winAmount > 0) "won $winAmount coins" else "lost $totalBet coins",
                    coinsDelta = winAmount - totalBet,
                    diamondsDelta = 0L,
                )
            }
            resultsStore.record(
                GameResult(
                    round = roundNumber,
                    label = winner.emoji,
                    won = winAmount > 0,
                    amount = if (winAmount > 0) winAmount else totalBet,
                ),
            )
            lastWin = if (winAmount > 0) roundNumber to winAmount else null
            settledRound = roundNumber
        }
        if (phase == GamePhase.BETTING && settledRound != -1 && settledRound != roundNumber) {
            myBets = emptyMap()
        }
    }

    fun placeBet(choice: BetChoice) {
        if (phase != GamePhase.BETTING) {
            notice = "Betting is closed — wait for the next round."
            return
        }
        if (coins < selectedBet) {
            notice = "Not enough coins for a $selectedBet bet."
            return
        }
        if (!appState.adjustCoins(-selectedBet)) {
            notice = "Not enough coins for a $selectedBet bet."
            return
        }
        myBets = myBets + (choice.key to ((myBets[choice.key] ?: 0L) + selectedBet))
        notice = null
    }

    val totalBet = myBets.values.sum()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(VybeDColors.PurpleDeep)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (onClose != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close game",
                        tint = Color.White,
                    )
                }
            }
        }
        Text(
            text = config.subtitle,
            color = VybeDColors.Muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))

        // ---- Round + timer ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Round $roundNumber",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = when (phase) {
                    GamePhase.BETTING -> "Betting ${secondsLeft}s"
                    GamePhase.RESULT -> "Result ${secondsLeft}s"
                    GamePhase.POPUP -> "Winner ${secondsLeft}s"
                },
                color = VybeDColors.Gold,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        // ---- Last 7 — ALWAYS shown ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Last 7",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                (0 until 7).forEach { index ->
                    val result = lastSeven.getOrNull(index)
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when {
                                    result == null -> VybeDColors.PurpleCard
                                    result.won && result.amount > 0 -> Color(0xFF1E5B2E)
                                    else -> VybeDColors.PurpleCard
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = if (result?.won == true && result.amount > 0) {
                                    Color(0xFF2ECC71)
                                } else {
                                    VybeDColors.Gold.copy(alpha = 0.25f)
                                },
                                shape = RoundedCornerShape(8.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = result?.label ?: "–",
                            fontSize = 18.sp,
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // ---- Winner popup (POPUP phase only — auto-dismisses after 5s) ----
        if (phase == GamePhase.POPUP) {
            val win = lastWin
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF3A2A00))
                    .border(1.dp, VybeDColors.Gold, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (win != null && win.first == roundNumber) {
                        "\uD83C\uDF89 Winner: ${winner.emoji} ${winner.label} — you won ${win.second} coins!"
                    } else {
                        "\uD83C\uDF89 Winner: ${winner.emoji} ${winner.label}"
                    },
                    color = VybeDColors.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // ---- Centre piece (Greedy Girl: the centre girl shows) ----
        if (config.centreEmoji != null) {
            Text(text = config.centreEmoji, fontSize = 52.sp)
            if (config.centreLabel != null) {
                Text(
                    text = config.centreLabel,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // ---- Choices grid ----
        val rows = config.choices.chunked(4)
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEachIndexed { indexInRow, choice ->
                    val globalIndex = rows.indexOf(row) * 4 + indexInRow
                    val betOnIt = myBets[choice.key] ?: 0L
                    val isLit = globalIndex == litIndex
                    val isWinner = phase == GamePhase.POPUP && globalIndex == winnerIndex
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isWinner -> Color(0xFF3A2A00)
                                    isLit -> VybeDColors.PurpleLight
                                    else -> VybeDColors.PurpleCard
                                },
                            )
                            .border(
                                width = if (isLit || isWinner) 2.dp else 1.dp,
                                color = when {
                                    isWinner -> VybeDColors.Gold
                                    isLit -> Color(0xFFFFD700)
                                    betOnIt > 0 -> VybeDColors.Gold.copy(alpha = 0.6f)
                                    else -> VybeDColors.Gold.copy(alpha = 0.2f)
                                },
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { placeBet(choice) }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(text = choice.emoji, fontSize = 32.sp)
                        Text(
                            text = choice.label,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = "×${choice.multiplier}",
                            color = VybeDColors.Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        if (betOnIt > 0) {
                            Text(
                                text = "$betOnIt",
                                color = Color(0xFF2ECC71),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                }
                // Pad a short last row so cells keep their width.
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // ---- Bet amounts ----
        Text(
            text = "Bet amount",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.Start),
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(config.betAmounts, key = { it }) { amount ->
                val selected = amount == selectedBet
                Text(
                    text = if (amount >= 1_000_000) "${amount / 1_000_000}M" else "${amount / 1000}k",
                    color = if (selected) Color.Black else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) VybeDColors.Gold else VybeDColors.PurpleCard)
                        .clickable { selectedBet = amount }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        // ---- My bets + balance ----
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (totalBet > 0) "My bets: $totalBet coins" else "Tap a choice to bet",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$coins coins",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (phase == GamePhase.RESULT) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Spinning… the light stops on the winner.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        if (notice != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = notice!!,
                color = Color(0xFFFF8A80),
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Local game — real local coins, no server yet.",
            color = VybeDColors.Muted,
            fontSize = 11.sp,
        )
    }
}
