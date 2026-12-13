package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Stage lyrics tests (pure logic):
 * - LRC timestamp parse, plain line parse, metadata tag skip.
 * - Line timing + current line + red word count.
 * - Stage par sirf 1 se 2 singer.
 */
class StageLyricsTest {

    @Test
    fun parseLyrics_lrc() {
        val lines = parseLyrics(
            "[ti:Song]\n[00:05.00]pehli line\n[00:10.50]dusri line\n",
        )
        assertEquals(2, lines.size)
        assertEquals("pehli line", lines[0].text)
        assertEquals(5000L, lines[0].startMs)
        assertEquals(10500L, lines[1].startMs)
    }

    @Test
    fun parseLyrics_plain() {
        val lines = parseLyrics("pehli line\n\ndusri line\n")
        assertEquals(2, lines.size)
        assertEquals(null, lines[0].startMs)
        // Plain line gaane ki lambai me barabar baanti jati hai.
        assertEquals(listOf(0L, 30000L), lyricsStartTimes(lines, 60000L))
    }

    @Test
    fun currentLineAndRedWords() {
        val starts = listOf(0L, 10000L, 20000L)
        assertEquals(-1, currentLyricsIndex(starts, -1L))
        assertEquals(0, currentLyricsIndex(starts, 0L))
        assertEquals(1, currentLyricsIndex(starts, 15000L))
        assertEquals(2, currentLyricsIndex(starts, 99999L))
        // Line ke aadhe time par aadhe word red.
        assertEquals(2, sungWordCount("ek do teen chaar", 10000L, 20000L, 15000L))
        assertEquals(0, sungWordCount("ek do teen chaar", 10000L, 20000L, 10000L))
        assertEquals(4, sungWordCount("ek do teen chaar", 10000L, 20000L, 20000L))
    }

    @Test
    fun stageSingers_maxTwoMeFirst() {
        assertEquals(
            listOf("me", "a"),
            stageSingers(listOf("a", "me", "b", "c"), "me"),
        )
        assertEquals(listOf("a", "b"), stageSingers(listOf("a", "b", "c"), "me"))
        assertEquals(listOf("me"), stageSingers(listOf("me"), "me"))
        assertEquals(emptyList<String>(), stageSingers(emptyList(), "me"))
    }
}
