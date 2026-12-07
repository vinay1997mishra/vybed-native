package com.vybed.app.ui.games

import kotlin.random.Random

/**
 * Local Ludo engine — Phase 8 follow-up (Games gaps).
 *
 * Exact port of Flutter `games/local_ludo_game.dart` (LocalLudoGame):
 * pass-and-play on one device, 2 players (red vs yellow) or 4 players,
 * 4 tokens each. Progress: -1 = home, 0..51 = track, 52..57 = home lane,
 * >= 57 = finished. Roll a 6 to bring a token out of home; 6 grants
 * another roll; landing on an opponent (except on a safe square) sends
 * them home; first to finish all 4 tokens wins. No coins, no wallet,
 * no server — the screen says so.
 *
 * [dice] is injectable so unit tests can fix the roll (production uses a
 * random 1..6). [tokens] and [rolled] are public vars (like the Dart
 * fields) so tests can set up exact board states.
 */
enum class LudoPlayer { RED, GREEN, YELLOW, BLUE }

data class LudoToken(
    val player: LudoPlayer,
    val index: Int,
    val progress: Int = -1,
) {
    val isHome: Boolean get() = progress < 0
    val isFinished: Boolean get() = progress >= LUDO_FINISH_PROGRESS
}

const val LUDO_FINISH_PROGRESS: Int = 57

class LocalLudoGame(
    val playerCount: Int,
    private val dice: () -> Int = { Random.nextInt(6) + 1 },
) {
    init {
        require(playerCount == 2 || playerCount == 4) {
            "Ludo needs 2 or 4 players, got $playerCount"
        }
    }

    val players: List<LudoPlayer> = if (playerCount == 2) {
        listOf(LudoPlayer.RED, LudoPlayer.YELLOW)
    } else {
        LudoPlayer.entries
    }

    var tokens: Map<LudoPlayer, List<LudoToken>> = emptyMap()
        private set
    var turn: Int = 0
        private set
    var rolled: Int? = null
        private set
    var winner: LudoPlayer? = null
        private set
    var status: String = ""
        private set

    val currentPlayer: LudoPlayer get() = players[turn]

    init {
        reset()
    }

    companion object {
        /** Track start square per player (Flutter `offsets`). */
        val OFFSETS: Map<LudoPlayer, Int> = mapOf(
            LudoPlayer.RED to 0,
            LudoPlayer.GREEN to 13,
            LudoPlayer.YELLOW to 26,
            LudoPlayer.BLUE to 39,
        )

        /** Safe squares — no capture happens on these (Flutter `safe`). */
        val SAFE_SQUARES: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

        fun label(player: LudoPlayer): String =
            player.name.lowercase().replaceFirstChar { it.uppercase() }
    }

    /** Test seam: set the board directly (tokens, turn, rolled). */
    fun setBoard(
        tokens: Map<LudoPlayer, List<LudoToken>>,
        turn: Int = 0,
        rolled: Int? = null,
    ) {
        this.tokens = tokens
        this.turn = turn
        this.rolled = rolled
        this.winner = null
    }

    fun roll(): Int {
        if (winner != null || rolled != null) return rolled ?: 1
        val value = dice()
        rolled = value
        status = "${label(currentPlayer)} rolled $value."
        if (movableIndexes.isEmpty()) finishTurn(keepTurn = value == 6)
        return value
    }

    val movableIndexes: List<Int>
        get() {
            val diceValue = rolled ?: return emptyList()
            if (winner != null) return emptyList()
            val list = tokens[currentPlayer].orEmpty()
            return list.indices.filter { i ->
                val token = list[i]
                !token.isFinished && (if (token.isHome) diceValue == 6 else token.progress + diceValue <= 57)
            }
        }

    fun move(index: Int): Boolean {
        val diceValue = rolled ?: return false
        if (!movableIndexes.contains(index)) return false
        val old = tokens[currentPlayer]!![index]
        val progress = if (old.isHome) 0 else old.progress + diceValue
        val updated = tokens[currentPlayer]!!.toMutableList()
        updated[index] = LudoToken(currentPlayer, index, progress)
        tokens = tokens + (currentPlayer to updated)

        if (progress < 52) capture((OFFSETS[currentPlayer]!! + progress) % 52)
        if (tokens[currentPlayer]!!.all { it.isFinished }) {
            winner = currentPlayer
            rolled = null
            status = "${label(currentPlayer)} wins!"
            return true
        }
        status = "${label(currentPlayer)} moved token ${index + 1}."
        finishTurn(keepTurn = diceValue == 6)
        return true
    }

    private fun capture(square: Int) {
        if (square in SAFE_SQUARES) return
        for (opponent in players.filter { it != currentPlayer }) {
            val list = tokens[opponent]!!.toMutableList()
            var changed = false
            for (i in list.indices) {
                val token = list[i]
                if (token.progress in 0..<52 &&
                    (OFFSETS[opponent]!! + token.progress) % 52 == square
                ) {
                    list[i] = LudoToken(opponent, i)
                    changed = true
                }
            }
            if (changed) tokens = tokens + (opponent to list)
        }
    }

    private fun finishTurn(keepTurn: Boolean) {
        rolled = null
        if (winner != null) return
        if (keepTurn) {
            status = "${label(currentPlayer)} gets another roll."
        } else {
            turn = (turn + 1) % players.size
            status = "${label(currentPlayer)} turn."
        }
    }

    fun reset() {
        tokens = players.associateWith { player ->
            List(4) { i -> LudoToken(player, i) }
        }
        turn = 0
        rolled = null
        winner = null
        status = "${label(currentPlayer)} starts. Roll the dice."
    }
}
