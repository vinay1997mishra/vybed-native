package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Room Score List: podium split, the rest
 * of the list (max 17), period labels and the verbatim help page.
 */
class ScoreListSheetTest {

    private fun rows(n: Int) = (1..n).map {
        ScoreListEntry(userId = "$it", displayName = "User $it", scoreCoins = (100 - it) * 1000L)
    }

    @Test
    fun top3_firstThreeOnly() {
        assertEquals(listOf("1", "2", "3"), scoreListTop3(rows(5)).map { it.userId })
        assertEquals(2, scoreListTop3(rows(2)).size)
        assertEquals(emptyList<ScoreListEntry>(), scoreListTop3(emptyList()))
    }

    @Test
    fun rest_skipThreeTakeSeventeen() {
        assertEquals(listOf("4", "5"), scoreListRest(rows(5)).map { it.userId })
        assertEquals(emptyList<ScoreListEntry>(), scoreListRest(rows(3)))
        assertEquals(17, scoreListRest(rows(25)).size)
        assertEquals("20", scoreListRest(rows(25)).last().userId)
    }

    @Test
    fun periods_dailyMonthlyTotal() {
        assertEquals(listOf("Daily", "Monthly", "Total"), ScorePeriod.entries.map { it.label })
        assertEquals(ScorePeriod.DAY, ScorePeriod.valueOf("DAY"))
    }

    @Test
    fun helpSections_fiveVerbatimSections() {
        assertEquals(5, SCORE_LIST_HELP_SECTIONS.size)
        assertEquals(
            listOf(
                "How to upgrade the room level",
                "Upgrade table (admins / members)",
                "Monthly rewards",
                "How points are earned",
                "Member Contribution List",
            ),
            SCORE_LIST_HELP_SECTIONS.map { it.title },
        )
        assertTrue(
            SCORE_LIST_HELP_SECTIONS[1].body.contains("L30: 45 admins / 600 members"),
        )
        assertTrue(
            SCORE_LIST_HELP_SECTIONS[2].body.contains("TOP1: Room cover frame 15 days"),
        )
    }

    @Test
    fun defaultRows_mapLocalRanking() {
        val defaults = defaultScoreListRows()
        assertEquals(LocalGiftRanking.size, defaults.size)
        assertEquals("Ara", defaults[0].displayName)
        assertEquals(128_000L, defaults[0].scoreCoins)
    }
}
