package com.vybed.app.ui.games

import java.util.Calendar

/**
 * Shared round rules for the betting games — Phase 6, LOCAL ONLY.
 *
 * Mr. Wrong's settled rules (PLAN.md §5, Girls Party + Greedy Girl):
 * 25s betting + 5s result + 5s popup = 35s round. The light spins and
 * stops on the winning choice BEFORE the popup shows; the popup
 * auto-dismisses after 5s; the last 7 results ALWAYS show; the game
 * always runs 00:00–00:00 with numbering restarting at Round 1 at
 * midnight; the last 7 results are saved locally (see
 * [GameResultsStore] — the localStorage equivalent). NO demo anywhere:
 * every round here is real local logic with real local coins.
 *
 * Fruit Party uses the same shape on a 30s round (20s bet + 5s result
 * + 5s popup) — the 30s round length is from the Flutter audit
 * (AUDIT-partA: "Fruit Party (30s)").
 *
 * Everything in this file is pure (no Android, no clock reads except
 * the caller-supplied millis) so it is unit-testable — see
 * [GameRoundTest].
 */

/** One phase of a betting round. */
enum class GamePhase { BETTING, RESULT, POPUP }

/** Seconds of each phase inside a 35s Girls Party / Greedy Girl round. */
const val BET_SECONDS_35: Int = 25
const val RESULT_SECONDS: Int = 5
const val POPUP_SECONDS: Int = 5
const val ROUND_SECONDS_35: Int = BET_SECONDS_35 + RESULT_SECONDS + POPUP_SECONDS // 35

/** Fruit Party round: 20s bet + 5s result + 5s popup = 30s. */
const val BET_SECONDS_30: Int = 20
const val ROUND_SECONDS_30: Int = BET_SECONDS_30 + RESULT_SECONDS + POPUP_SECONDS // 30

/** Seconds since local midnight for [nowMillis]. */
fun secondsSinceMidnight(nowMillis: Long): Long {
    val cal = Calendar.getInstance()
    cal.timeInMillis = nowMillis
    return (
        cal.get(Calendar.HOUR_OF_DAY) * 3600L +
            cal.get(Calendar.MINUTE) * 60L +
            cal.get(Calendar.SECOND)
        )
}

/**
 * Round number for [nowMillis]: Round 1 starts at 00:00:00 and the
 * number restarts at midnight. [roundSeconds] is 35 (Girls Party /
 * Greedy Girl) or 30 (Fruit Party).
 */
fun roundNumberFor(nowMillis: Long, roundSeconds: Int): Int =
    (secondsSinceMidnight(nowMillis) / roundSeconds).toInt() + 1

/**
 * Phase + seconds left in the phase for [nowMillis].
 * [roundSeconds] is 35 or 30; [betSeconds] is 25 or 20.
 */
fun phaseFor(nowMillis: Long, roundSeconds: Int, betSeconds: Int): Pair<GamePhase, Int> {
    val elapsed = (secondsSinceMidnight(nowMillis) % roundSeconds).toInt()
    return when {
        elapsed < betSeconds -> GamePhase.BETTING to (betSeconds - elapsed)
        elapsed < betSeconds + RESULT_SECONDS ->
            GamePhase.RESULT to (betSeconds + RESULT_SECONDS - elapsed)
        else -> GamePhase.POPUP to (roundSeconds - elapsed)
    }
}

/**
 * Which light index the spinning light is on during the RESULT phase.
 * The light cycles fast for the first 3s, then STOPS on [winnerIndex]
 * for the last 2s — so it has stopped on the winner BEFORE the popup
 * phase shows. [elapsedInResult] is 0..4.
 */
fun spinningLightIndex(
    elapsedInResult: Int,
    winnerIndex: Int,
    choiceCount: Int,
): Int {
    if (choiceCount <= 0) return 0
    return if (elapsedInResult < 3) {
        // Fast spin: ~4 steps per second, deterministic from the second.
        (elapsedInResult * 4 + elapsedInResult) % choiceCount
    } else {
        winnerIndex
    }
}

/** Number range bounds for a Lucky Number range label ("1-9" etc.). */
fun luckyRangeBounds(range: String): IntRange = when (range) {
    "1-9" -> 1..9
    "10-99" -> 10..99
    "100-999" -> 100..999
    else -> 1..9
}

/**
 * Lucky Number pot split (FINAL design): winner 90%, room owner 5%,
 * company 5%. Integer coins — any remainder from the 5% cuts goes to
 * the winner so the three parts always add up to [pot].
 */
data class LuckySplit(val winner: Long, val roomOwner: Long, val company: Long)

fun luckySplit(pot: Long): LuckySplit {
    val owner = pot * 5L / 100L
    val company = pot * 5L / 100L
    return LuckySplit(winner = pot - owner - company, roomOwner = owner, company = company)
}

/**
 * Highest-number draw: returns the single winner index, or null on a
 * tie. On a tie the tied players re-draw (new numbers) until one
 * player is strictly highest — see [resolveDraw].
 */
fun highestWinner(numbers: Map<String, Int>): String? {
    if (numbers.isEmpty()) return null
    val max = numbers.values.max()
    val leaders = numbers.filterValues { it == max }.keys
    return if (leaders.size == 1) leaders.first() else null
}

/**
 * Resolves a draw: re-rolls the tied players' numbers until exactly
 * one player holds the highest number. Returns the winner id and the
 * final numbers map. [roll] supplies a fresh number in [range] for a
 * re-draw; bounded at 50 re-draws so it can never loop forever.
 */
fun resolveDraw(
    numbers: Map<String, Int>,
    range: IntRange,
    roll: () -> Int = { range.random() },
): Pair<String, Map<String, Int>> {
    var current = numbers.toMap()
    repeat(50) {
        val winner = highestWinner(current)
        if (winner != null) return winner to current
        val max = current.values.max()
        val tied = current.filterValues { it == max }.keys
        val next = current.toMutableMap()
        tied.forEach { next[it] = roll() }
        current = next
    }
    // Extremely unlikely fallback: first tied player wins as-is.
    val max = current.values.max()
    val winner = current.filterValues { it == max }.keys.first()
    return winner to current
}

/** One saved round result (last-7 strip + records). */
data class GameResult(
    val round: Int,
    val label: String,
    val won: Boolean,
    val amount: Long,
) {
    /** "12|🍅|1|5000" — round|label|won|amount. Label must not contain '|'. */
    fun encode(): String = "$round|$label|${if (won) 1 else 0}|$amount"

    companion object {
        fun decode(raw: String): GameResult? {
            val parts = raw.split("|")
            if (parts.size != 4) return null
            val round = parts[0].toIntOrNull() ?: return null
            val won = parts[2] == "1"
            val amount = parts[3].toLongOrNull() ?: return null
            return GameResult(round, parts[1], won, amount)
        }
    }
}

/** Keeps only the last 7 results, newest first. */
fun keepLastSeven(results: List<GameResult>): List<GameResult> =
    results.take(7)

/** Midnight rollover check: true when the two instants fall on different local days. */
fun isNewDay(previousMillis: Long, nowMillis: Long): Boolean {
    // Day-of-year comparison is the reliable check (DST-safe enough
    // for a local-only day boundary).
    fun dayKey(millis: Long): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }
    return dayKey(previousMillis) != dayKey(nowMillis)
}
