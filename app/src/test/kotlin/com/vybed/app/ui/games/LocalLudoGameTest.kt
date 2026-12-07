package com.vybed.app.ui.games

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up local Ludo engine.
 * No Android framework needed: the whole engine is plain Kotlin, and
 * the dice are injected so every roll is deterministic. The Compose
 * board is compile-checked by CI only.
 */
class LocalLudoGameTest {

    /** A game whose dice return [values] in order, then repeat 1s. */
    private fun fixedGame(playerCount: Int = 2, vararg values: Int): LocalLudoGame {
        var i = 0
        return LocalLudoGame(playerCount = playerCount) {
            if (i < values.size) values[i++] else 1
        }
    }

    private fun tokensOf(game: LocalLudoGame, player: LudoPlayer): List<LudoToken> =
        game.tokens[player].orEmpty()

    @Test
    fun initialState_twoPlayersRedYellowAllHome() {
        val game = fixedGame(2)
        assertEquals(listOf(LudoPlayer.RED, LudoPlayer.YELLOW), game.players)
        assertEquals(LudoPlayer.RED, game.currentPlayer)
        assertEquals(4, tokensOf(game, LudoPlayer.RED).size)
        assertTrue(tokensOf(game, LudoPlayer.RED).all { it.isHome })
        assertNull(game.rolled)
        assertNull(game.winner)
        assertEquals("Red starts. Roll the dice.", game.status)
    }

    @Test
    fun initialState_fourPlayersAllColors() {
        val game = fixedGame(4)
        assertEquals(
            listOf(LudoPlayer.RED, LudoPlayer.GREEN, LudoPlayer.YELLOW, LudoPlayer.BLUE),
            game.players,
        )
    }

    @Test
    fun roll_sixBringsTokenOutAndRollsAgain() {
        val game = fixedGame(2, 6)
        assertEquals(6, game.roll())
        assertEquals(listOf(0, 1, 2, 3), game.movableIndexes)
        assertTrue(game.move(0))
        assertEquals(0, tokensOf(game, LudoPlayer.RED)[0].progress)
        // A 6 grants another roll: same player, no dice pending.
        assertEquals(LudoPlayer.RED, game.currentPlayer)
        assertNull(game.rolled)
        assertEquals("Red gets another roll.", game.status)
    }

    @Test
    fun roll_nonSixWithoutMovablePassesTurn() {
        val game = fixedGame(2, 3)
        assertEquals(3, game.roll())
        assertTrue(game.movableIndexes.isEmpty())
        // No movable token: turn passes to Yellow, no dice pending.
        assertEquals(LudoPlayer.YELLOW, game.currentPlayer)
        assertNull(game.rolled)
        assertEquals("Yellow turn.", game.status)
    }

    @Test
    fun move_advancesAndPassesTurn() {
        val game = fixedGame(2, 6, 1)
        game.roll()
        game.move(0) // Red out to 0, rolls again (6)
        assertEquals(1, game.roll())
        assertTrue(game.move(0))
        assertEquals(1, tokensOf(game, LudoPlayer.RED)[0].progress)
        assertEquals(LudoPlayer.YELLOW, game.currentPlayer)
    }

    @Test
    fun move_rejectsIllegalMoves() {
        val game = fixedGame(2, 3)
        game.roll() // 3, nothing movable (all home)
        assertFalse(game.move(0))
        assertFalse(game.move(99))
        // Cannot move before rolling.
        val fresh = fixedGame(2)
        assertFalse(fresh.move(0))
    }

    @Test
    fun move_overshootIsNotMovable() {
        val game = fixedGame(2, 2)
        game.setBoard(
            tokens = mapOf(
                LudoPlayer.RED to listOf(
                    LudoToken(LudoPlayer.RED, 0, 56),
                    LudoToken(LudoPlayer.RED, 1),
                    LudoToken(LudoPlayer.RED, 2),
                    LudoToken(LudoPlayer.RED, 3),
                ),
                LudoPlayer.YELLOW to List(4) { LudoToken(LudoPlayer.YELLOW, it) },
            ),
            rolled = 2,
        )
        assertTrue(game.movableIndexes.isEmpty())
        assertFalse(game.move(0))
    }

    @Test
    fun move_exactFinishWinsTheGame() {
        val game = fixedGame(2, 1)
        game.setBoard(
            tokens = mapOf(
                LudoPlayer.RED to listOf(
                    LudoToken(LudoPlayer.RED, 0, 57),
                    LudoToken(LudoPlayer.RED, 1, 57),
                    LudoToken(LudoPlayer.RED, 2, 57),
                    LudoToken(LudoPlayer.RED, 3, 56),
                ),
                LudoPlayer.YELLOW to List(4) { LudoToken(LudoPlayer.YELLOW, it) },
            ),
            rolled = 1,
        )
        assertTrue(game.move(3))
        assertEquals(LudoPlayer.RED, game.winner)
        assertEquals("Red wins!", game.status)
        assertNull(game.rolled)
    }

    @Test
    fun move_capturesOpponentOnUnsafeSquare() {
        val game = fixedGame(2, 1)
        // Red token at progress 4 (square 4); rolling 1 lands it on
        // square 5. Yellow sits on square 5: (26 + p) % 52 = 5 -> p = 31.
        game.setBoard(
            tokens = mapOf(
                LudoPlayer.RED to listOf(
                    LudoToken(LudoPlayer.RED, 0, 4),
                    LudoToken(LudoPlayer.RED, 1),
                    LudoToken(LudoPlayer.RED, 2),
                    LudoToken(LudoPlayer.RED, 3),
                ),
                LudoPlayer.YELLOW to listOf(
                    LudoToken(LudoPlayer.YELLOW, 0, 31),
                    LudoToken(LudoPlayer.YELLOW, 1),
                    LudoToken(LudoPlayer.YELLOW, 2),
                    LudoToken(LudoPlayer.YELLOW, 3),
                ),
            ),
            rolled = 1,
        )
        assertTrue(game.move(0))
        assertEquals(5, tokensOf(game, LudoPlayer.RED)[0].progress)
        assertTrue(tokensOf(game, LudoPlayer.YELLOW)[0].isHome)
    }

    @Test
    fun move_safeSquareDoesNotCapture() {
        val game = fixedGame(2, 1)
        // Square 8 is safe. Red at 7 -> 8. Yellow sits on 8: (26+p)%52=8 -> p=34.
        game.setBoard(
            tokens = mapOf(
                LudoPlayer.RED to listOf(
                    LudoToken(LudoPlayer.RED, 0, 7),
                    LudoToken(LudoPlayer.RED, 1),
                    LudoToken(LudoPlayer.RED, 2),
                    LudoToken(LudoPlayer.RED, 3),
                ),
                LudoPlayer.YELLOW to listOf(
                    LudoToken(LudoPlayer.YELLOW, 0, 34),
                    LudoToken(LudoPlayer.YELLOW, 1),
                    LudoToken(LudoPlayer.YELLOW, 2),
                    LudoToken(LudoPlayer.YELLOW, 3),
                ),
            ),
            rolled = 1,
        )
        assertTrue(game.move(0))
        assertEquals(8, tokensOf(game, LudoPlayer.RED)[0].progress)
        assertEquals(34, tokensOf(game, LudoPlayer.YELLOW)[0].progress)
    }

    @Test
    fun reset_restoresFreshGame() {
        val game = fixedGame(2, 6)
        game.roll()
        game.move(0)
        game.reset()
        assertTrue(tokensOf(game, LudoPlayer.RED).all { it.isHome })
        assertEquals(LudoPlayer.RED, game.currentPlayer)
        assertNull(game.winner)
        assertNull(game.rolled)
    }
}
