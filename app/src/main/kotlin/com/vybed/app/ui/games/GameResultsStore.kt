package com.vybed.app.ui.games

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Last-7 results store — Phase 6, LOCAL ONLY.
 *
 * The localStorage equivalent for the betting games: the last 7
 * results of each game are saved in the shared local prefs file
 * "vybed_local" (key `game_results_v1_<gameKey>`) so they survive
 * leaving the screen and still show on the next open — the "last 7
 * results ALWAYS show" rule. Newest first, at most 7 kept.
 */
class GameResultsStore(context: Context, private val gameKey: String) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "vybed_local",
        Context.MODE_PRIVATE,
    )
    private val key = "game_results_v1_$gameKey"

    private val _results = MutableStateFlow(load())
    /** Last 7 results, newest first. */
    val results: StateFlow<List<GameResult>> = _results.asStateFlow()

    private fun load(): List<GameResult> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return raw.split("\n")
            .mapNotNull { GameResult.decode(it) }
            .take(7)
    }

    private fun save(results: List<GameResult>) {
        prefs.edit()
            .putString(key, results.joinToString("\n") { it.encode() })
            .apply()
    }

    /** Records one finished round (newest first, keeps 7). A round is recorded once — re-opening the screen mid-result cannot double-record it. */
    fun record(result: GameResult) {
        if (_results.value.firstOrNull()?.round == result.round) return
        val next = keepLastSeven(listOf(result) + _results.value)
        _results.value = next
        save(next)
    }

    fun clear() {
        _results.value = emptyList()
        prefs.edit().remove(key).apply()
    }
}
