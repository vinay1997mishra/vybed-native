package com.vybed.app.data.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Live polls tests (ready-only — pure schedule data + scheduler state,
 * no network, no fetch ever runs in these tests).
 */
class LivePollsTest {

    @Test
    fun pollIntervals_matchFlutter() {
        // Verified 2026-12-08 from the Dart sources (see LivePolls.kt).
        assertEquals(6L, LivePollKind.ROOM.intervalSeconds)
        assertEquals(3L, LivePollKind.GAMES.intervalSeconds)
        assertEquals(5L, LivePollKind.LUDO.intervalSeconds)
        assertEquals(2L, LivePollKind.CALL.intervalSeconds)
        assertEquals(5L, LivePollKind.INBOX.intervalSeconds)
        assertEquals(30L, LivePollKind.CP.intervalSeconds)
        // Diamonds are never live — poll-only, 6 s like the room poll.
        assertEquals(6L, LivePollKind.DIAMONDS.intervalSeconds)
    }

    @Test
    fun scheduler_startStopAndRestart() {
        val polls = LivePolls()
        assertFalse(polls.isRunning(LivePollKind.ROOM))
        polls.start(LivePollKind.ROOM) { /* no fetch in tests */ }
        assertTrue(polls.isRunning(LivePollKind.ROOM))
        // Starting the same kind twice replaces the timer, never two.
        polls.start(LivePollKind.ROOM) { /* no fetch in tests */ }
        assertTrue(polls.isRunning(LivePollKind.ROOM))
        polls.stop(LivePollKind.ROOM)
        assertFalse(polls.isRunning(LivePollKind.ROOM))
        // Stopping a non-running kind is a no-op.
        polls.stop(LivePollKind.ROOM)
        assertFalse(polls.isRunning(LivePollKind.ROOM))
    }

    @Test
    fun scheduler_stopAllStopsEveryKind() {
        val polls = LivePolls()
        polls.start(LivePollKind.ROOM) {}
        polls.start(LivePollKind.DIAMONDS) {}
        assertTrue(polls.isRunning(LivePollKind.ROOM))
        assertTrue(polls.isRunning(LivePollKind.DIAMONDS))
        polls.stopAll()
        assertFalse(polls.isRunning(LivePollKind.ROOM))
        assertFalse(polls.isRunning(LivePollKind.DIAMONDS))
    }
}
