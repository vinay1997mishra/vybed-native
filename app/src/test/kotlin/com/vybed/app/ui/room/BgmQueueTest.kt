package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the BGM queue + search / import / remove
 * rules (Flutter `room/ktv_service.dart`). No Android framework needed.
 */
class BgmQueueTest {

    private fun songs() = listOf(
        BgmSong("Aasmaan", "Arijit", "3:24", "uri-1"),
        BgmSong("Blue Night", "Luna", "2:10", "uri-2"),
        BgmSong("Chandni", "arijit", "4:00", "uri-3"),
    )

    @Test
    fun search_blankReturnsWholeLibrary() {
        assertEquals(songs(), searchBgmSongs(songs(), ""))
        assertEquals(songs(), searchBgmSongs(songs(), "   "))
    }

    @Test
    fun search_matchesTitleOrSingerCaseInsensitive() {
        assertEquals(listOf(songs()[0]), searchBgmSongs(songs(), "aasmaan"))
        assertEquals(
            listOf(songs()[0], songs()[2]),
            searchBgmSongs(songs(), "ARIJIT"),
        )
        assertEquals(listOf(songs()[1]), searchBgmSongs(songs(), "blue"))
        assertEquals(emptyList<BgmSong>(), searchBgmSongs(songs(), "zzz"))
    }

    @Test
    fun canAddLocalSong_capsAt300() {
        assertTrue(canAddBgmLocalSong(0))
        assertTrue(canAddBgmLocalSong(299))
        assertFalse(canAddBgmLocalSong(300))
        assertFalse(canAddBgmLocalSong(301))
    }

    @Test
    fun removeBgmSong_removesByUriOnly() {
        assertEquals(
            listOf(songs()[0], songs()[2]),
            removeBgmSong(songs(), "uri-2"),
        )
        assertEquals(songs(), removeBgmSong(songs(), "uri-zzz"))
    }

    @Test
    fun addToQueue_appendsInOrder() {
        val queue = addToBgmQueue(
            addToBgmQueue(emptyList(), BgmQueueEntry(songs()[0], "me")),
            BgmQueueEntry(songs()[1], "me", chorus = true),
        )
        assertEquals(2, queue.size)
        assertEquals("uri-1", queue[0].song.uri)
        assertTrue(queue[1].chorus)
    }

    @Test
    fun removeQueueEntriesForUser_onlyThatUser() {
        val queue = listOf(
            BgmQueueEntry(songs()[0], "me"),
            BgmQueueEntry(songs()[1], "other"),
            BgmQueueEntry(songs()[2], "me"),
        )
        assertEquals(
            listOf(queue[1]),
            removeBgmQueueEntriesForUser(queue, "me"),
        )
        assertEquals(queue, removeBgmQueueEntriesForUser(queue, "nobody"))
    }

    @Test
    fun removeQueueEntriesForSong_onlyThatSong() {
        val queue = listOf(
            BgmQueueEntry(songs()[0], "me"),
            BgmQueueEntry(songs()[1], "me"),
        )
        assertEquals(listOf(queue[1]), removeBgmQueueEntriesForSong(queue, "uri-1"))
    }

    @Test
    fun shouldStopOnSeatDown_onlyWhenCurrentIsTheirs() {
        assertTrue(shouldStopBgmOnSeatDown("me", "me"))
        assertFalse(shouldStopBgmOnSeatDown("other", "me"))
        assertFalse(shouldStopBgmOnSeatDown(null, "me"))
        assertFalse(shouldStopBgmOnSeatDown("", "me"))
    }

    @Test
    fun giveUp_firstBecomesNextRestStays() {
        val queue = listOf(
            BgmQueueEntry(songs()[0], "me"),
            BgmQueueEntry(songs()[1], "me"),
            BgmQueueEntry(songs()[2], "me"),
        )
        val result = bgmGiveUp(queue)
        assertEquals(queue[0], result.next)
        assertEquals(listOf(queue[1], queue[2]), result.remainingQueue)
    }

    @Test
    fun giveUp_emptyQueueGivesUpToNothing() {
        val result = bgmGiveUp(emptyList())
        assertNull(result.next)
        assertEquals(emptyList<BgmQueueEntry>(), result.remainingQueue)
    }

    @Test
    fun giveUp_singleEntryEmptiesQueue() {
        val queue = listOf(BgmQueueEntry(songs()[0], "me"))
        val result = bgmGiveUp(queue)
        assertEquals(queue[0], result.next)
        assertEquals(emptyList<BgmQueueEntry>(), result.remainingQueue)
    }
}
