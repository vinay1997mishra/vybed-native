package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for BGM persistence encoding: imported songs and
 * the queue survive a save/load round-trip, fields with pipes /
 * backslashes / newlines survive escaping, and bad lines are skipped
 * instead of breaking the load. No Android framework needed (the
 * encode/decode helpers are plain Kotlin — no org.json).
 */
class BgmImportedSongsStoreTest {

    private fun songs() = listOf(
        BgmSong("Aasmaan", "Arijit", "3:24", "content://media/1"),
        BgmSong("Blue | Night", "Lu\\na", "2:10", "content://media/2"),
    )

    @Test
    fun escapeRoundTrip_pipesBackslashesNewlines() {
        val tricky = "a|b\\c\nd\re"
        assertEquals(tricky, unescapeBgmField(escapeBgmField(tricky)))
        assertEquals("plain", unescapeBgmField(escapeBgmField("plain")))
        assertEquals("", unescapeBgmField(escapeBgmField("")))
    }

    @Test
    fun splitFields_ignoresEscapedPipes() {
        val line = "Blue \\| Night|Lu\\\\na|content://media/2"
        val fields = splitBgmFields(line)
        assertEquals(3, fields.size)
        assertEquals("Blue | Night", unescapeBgmField(fields[0]))
        assertEquals("Lu\\na", unescapeBgmField(fields[1]))
    }

    @Test
    fun importedSongs_roundTrip() {
        val decoded = decodeBgmImportedSongs(encodeBgmImportedSongs(songs()))
        assertEquals(2, decoded.size)
        assertEquals("Aasmaan", decoded[0].title)
        assertEquals("Arijit", decoded[0].singer)
        assertEquals("content://media/1", decoded[0].uri)
        assertEquals("Blue | Night", decoded[1].title)
        assertEquals("Lu\\na", decoded[1].singer)
    }

    @Test
    fun importedSongs_blankRawIsEmpty() {
        assertEquals(emptyList<BgmSong>(), decodeBgmImportedSongs(null))
        assertEquals(emptyList<BgmSong>(), decodeBgmImportedSongs(""))
        assertEquals(emptyList<BgmSong>(), decodeBgmImportedSongs("   "))
        assertEquals("", encodeBgmImportedSongs(emptyList()))
    }

    @Test
    fun importedSongs_badLinesSkipped() {
        val raw = "OnlyTwo|fields\n" +
            "Good Song|Singer|content://media/9\n" +
            "NoUri|Singer|\n" +
            "Too|many|fields|here\n"
        val decoded = decodeBgmImportedSongs(raw)
        assertEquals(listOf("Good Song"), decoded.map { it.title })
    }

    @Test
    fun queue_roundTrip() {
        val queue = listOf(
            BgmQueueEntry(songs()[0], "me"),
            BgmQueueEntry(songs()[1], "other", chorus = true),
        )
        val decoded = decodeBgmQueue(encodeBgmQueue(queue)) { uri ->
            songs().find { it.uri == uri }
        }
        assertEquals(queue, decoded)
    }

    @Test
    fun queue_unknownSongDropped() {
        val queue = listOf(
            BgmQueueEntry(songs()[0], "me"),
            BgmQueueEntry(BgmSong("Gone", "X", "1:00", "content://media/gone"), "me"),
        )
        val decoded = decodeBgmQueue(encodeBgmQueue(queue)) { uri ->
            songs().find { it.uri == uri }
        }
        assertEquals(listOf(queue[0]), decoded)
    }

    @Test
    fun queue_blankRawIsEmpty() {
        assertEquals(emptyList<BgmQueueEntry>(), decodeBgmQueue(null) { null })
        assertEquals("", encodeBgmQueue(emptyList()))
    }

    @Test
    fun queue_chorusFlagRoundTrips() {
        val queue = listOf(BgmQueueEntry(songs()[0], "me", chorus = true))
        val encoded = encodeBgmQueue(queue)
        assertTrue(encoded.endsWith("|1"))
        val decoded = decodeBgmQueue(encoded) { songs()[0] }
        assertEquals(true, decoded[0].chorus)
    }
}
