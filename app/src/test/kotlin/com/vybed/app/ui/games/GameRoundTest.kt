package com.vybed.app.ui.games

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the Phase 6 round rules (no Android needed). */
class GameRoundTest {

    private fun millisAt(hour: Int, minute: Int, second: Int, dayOffset: Int = 0): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, hour)
        cal.set(Calendar.MINUTE, minute)
        cal.set(Calendar.SECOND, second)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, dayOffset)
        return cal.timeInMillis
    }

    @Test
    fun roundNumber_restartsAtMidnight() {
        assertEquals(1, roundNumberFor(millisAt(0, 0, 0), ROUND_SECONDS_35))
        assertEquals(1, roundNumberFor(millisAt(0, 0, 34), ROUND_SECONDS_35))
        assertEquals(2, roundNumberFor(millisAt(0, 0, 35), ROUND_SECONDS_35))
        // 00:01:00 = 60s in -> round 2 (60/35 = 1) + 1
        assertEquals(2, roundNumberFor(millisAt(0, 1, 0), ROUND_SECONDS_35))
        // Last round of the day: 86399s / 35 = 2468 -> round 2469
        assertEquals(2469, roundNumberFor(millisAt(23, 59, 59), ROUND_SECONDS_35))
    }

    @Test
    fun phaseFor_25_5_5_split() {
        // 00:00:00–00:00:24 betting (25s)
        assertEquals(GamePhase.BETTING to 25, phaseFor(millisAt(0, 0, 0), 35, 25))
        assertEquals(GamePhase.BETTING to 1, phaseFor(millisAt(0, 0, 24), 35, 25))
        // 00:00:25–00:00:29 result (5s)
        assertEquals(GamePhase.RESULT to 5, phaseFor(millisAt(0, 0, 25), 35, 25))
        assertEquals(GamePhase.RESULT to 1, phaseFor(millisAt(0, 0, 29), 35, 25))
        // 00:00:30–00:00:34 popup (5s)
        assertEquals(GamePhase.POPUP to 5, phaseFor(millisAt(0, 0, 30), 35, 25))
        assertEquals(GamePhase.POPUP to 1, phaseFor(millisAt(0, 0, 34), 35, 25))
        // Next round starts betting again.
        assertEquals(GamePhase.BETTING to 25, phaseFor(millisAt(0, 0, 35), 35, 25))
    }

    @Test
    fun phaseFor_fruitParty_30s() {
        assertEquals(GamePhase.BETTING to 20, phaseFor(millisAt(0, 0, 0), 30, 20))
        assertEquals(GamePhase.RESULT to 5, phaseFor(millisAt(0, 0, 20), 30, 20))
        assertEquals(GamePhase.POPUP to 5, phaseFor(millisAt(0, 0, 25), 30, 20))
        assertEquals(2880, roundNumberFor(millisAt(23, 59, 59), ROUND_SECONDS_30))
    }

    @Test
    fun spinningLight_stopsOnWinnerBeforePopup() {
        // First 3s of RESULT: spinning (cycles, not the winner).
        val spinning = spinningLightIndex(0, 5, 8)
        assertTrue(spinning in 0 until 8)
        // Last 2s of RESULT: stopped on the winner.
        assertEquals(5, spinningLightIndex(3, 5, 8))
        assertEquals(5, spinningLightIndex(4, 5, 8))
    }

    @Test
    fun luckySplit_90_5_5_addsUp() {
        val split = luckySplit(100_000L)
        assertEquals(90_000L, split.winner)
        assertEquals(5_000L, split.roomOwner)
        assertEquals(5_000L, split.company)
        assertEquals(100_000L, split.winner + split.roomOwner + split.company)
        // Odd pot: remainder goes to the winner.
        val odd = luckySplit(101L)
        assertEquals(101L, odd.winner + odd.roomOwner + odd.company)
        assertEquals(5L, odd.roomOwner)
        assertEquals(5L, odd.company)
        assertEquals(91L, odd.winner)
        // Free game: zero pot splits to zero.
        assertEquals(LuckySplit(0, 0, 0), luckySplit(0L))
    }

    @Test
    fun luckyRangeBounds() {
        assertEquals(1..9, luckyRangeBounds("1-9"))
        assertEquals(10..99, luckyRangeBounds("10-99"))
        assertEquals(100..999, luckyRangeBounds("100-999"))
        assertEquals(1..9, luckyRangeBounds("bogus"))
    }

    @Test
    fun highestWinner_tieIsNull() {
        assertEquals("a", highestWinner(mapOf("a" to 9, "b" to 3)))
        assertNull(highestWinner(mapOf("a" to 9, "b" to 9)))
        assertNull(highestWinner(emptyMap()))
    }

    @Test
    fun resolveDraw_redrawsTiesUntilOneWinner() {
        // Deterministic rolls: first re-draw breaks the tie.
        val rolls = mutableListOf(4, 9)
        val (winner, numbers) = resolveDraw(
            numbers = mapOf("a" to 7, "b" to 7, "c" to 2),
            range = 1..9,
            roll = { rolls.removeAt(0) },
        )
        assertEquals("b", winner)
        assertEquals(9, numbers["b"])
        assertEquals(2, numbers["c"]) // c untouched (was never tied)
        assertEquals(4, numbers["a"])
    }

    @Test
    fun gameResult_encodeDecodeRoundTrip() {
        val original = GameResult(round = 12, label = "🍅", won = true, amount = 5000L)
        val decoded = GameResult.decode(original.encode())
        assertEquals(original, decoded)
        assertNull(GameResult.decode("broken"))
        assertNull(GameResult.decode("1|2|3"))
    }

    @Test
    fun keepLastSeven_keepsNewestSeven() {
        val results = (1..10).map { GameResult(it, "x", true, it.toLong()) }
        val kept = keepLastSeven(results)
        assertEquals(7, kept.size)
        assertEquals(1, kept.first().round)
        assertEquals(7, kept.last().round)
    }

    @Test
    fun isNewDay_detectsMidnight() {
        assertFalse(isNewDay(millisAt(10, 0, 0), millisAt(10, 30, 0)))
        assertTrue(isNewDay(millisAt(23, 59, 0), millisAt(0, 1, 0, dayOffset = 1)))
    }
}
