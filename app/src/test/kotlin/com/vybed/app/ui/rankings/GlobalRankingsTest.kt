package com.vybed.app.ui.rankings

import com.vybed.app.data.api.RankingRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for global rankings + month-top banner (Flutter `ranking_screen.dart`). */
class GlobalRankingsTest {

    @Test
    fun compactRankingScore_bmkOneDecimal() {
        assertEquals("999", compactRankingScore(999))
        assertEquals("1.0K", compactRankingScore(1_000))
        assertEquals("1.5K", compactRankingScore(1_500))
        assertEquals("2.5M", compactRankingScore(2_500_000))
        assertEquals("1.2B", compactRankingScore(1_200_000_000))
    }

    @Test
    fun rankingScoreLabel_perKind() {
        assertEquals("Room points", rankingScoreLabel(GlobalRankingKind.ROOM))
        assertEquals("Sending", rankingScoreLabel(GlobalRankingKind.SEND))
        assertEquals("Charm points", rankingScoreLabel(GlobalRankingKind.CHARM))
        assertEquals("Game points", rankingScoreLabel(GlobalRankingKind.GAME))
    }

    @Test
    fun canOpenRankingRow_anonymousGuard() {
        val room = RankingRow(roomId = "r1", roomName = "Room")
        assertTrue(canOpenRankingRow(room, GlobalRankingKind.ROOM))
        assertFalse(canOpenRankingRow(RankingRow(), GlobalRankingKind.ROOM))

        val user = RankingRow(userId = "u1", displayName = "User")
        assertTrue(canOpenRankingRow(user, GlobalRankingKind.SEND))
        assertTrue(canOpenRankingRow(user, GlobalRankingKind.CHARM))
        assertFalse(canOpenRankingRow(RankingRow(), GlobalRankingKind.SEND))
        // VIP11+/VIP18 anonymous rows must NOT open the real profile.
        assertFalse(
            canOpenRankingRow(user.copy(isAnonymous = true), GlobalRankingKind.SEND),
        )
        assertFalse(
            canOpenRankingRow(user.copy(isAnonymous = true), GlobalRankingKind.GAME),
        )
    }

    @Test
    fun monthTopRankingRow_onlyMonthWithRows() {
        val rows = listOf(
            RankingRow(userId = "u1", displayName = "Top", score = 9_000),
            RankingRow(userId = "u2", displayName = "Second", score = 8_000),
        )
        assertEquals("u1", monthTopRankingRow(rows, "month")?.userId)
        assertNull(monthTopRankingRow(rows, "day"))
        assertNull(monthTopRankingRow(rows, "week"))
        assertNull(monthTopRankingRow(emptyList(), "month"))
    }
}
