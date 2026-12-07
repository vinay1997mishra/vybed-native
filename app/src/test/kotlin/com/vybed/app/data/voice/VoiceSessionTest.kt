package com.vybed.app.data.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Voice session tests (Agora ready-only — pure logic, no Android
 * runtime, no engine, no network):
 *
 * - [nextVoiceState]: the Flutter `RtcConnectionState` machine.
 * - [canJoinVoice]: incomplete credentials never join.
 * - [speakingUids] / [speakingLevels]: volume threshold.
 * - [renewalDelaySeconds]: 90 s before expiry, clamped [30, 3500].
 */
class VoiceSessionTest {

    @Test
    fun nextVoiceState_joinFlow() {
        assertEquals(
            VoiceConnectionState.JOINING,
            nextVoiceState(VoiceConnectionState.IDLE, VoiceEvent.JOIN_REQUESTED),
        )
        assertEquals(
            VoiceConnectionState.JOINED,
            nextVoiceState(VoiceConnectionState.JOINING, VoiceEvent.JOIN_SUCCEEDED),
        )
        // Join requested while already joined stays joined.
        assertEquals(
            VoiceConnectionState.JOINED,
            nextVoiceState(VoiceConnectionState.JOINED, VoiceEvent.JOIN_REQUESTED),
        )
    }

    @Test
    fun nextVoiceState_failuresAndLeave() {
        assertEquals(
            VoiceConnectionState.FAILED,
            nextVoiceState(VoiceConnectionState.JOINING, VoiceEvent.JOIN_FAILED),
        )
        assertEquals(
            VoiceConnectionState.FAILED,
            nextVoiceState(VoiceConnectionState.JOINED, VoiceEvent.ERROR),
        )
        assertEquals(
            VoiceConnectionState.LEFT,
            nextVoiceState(VoiceConnectionState.JOINED, VoiceEvent.LEFT),
        )
        assertEquals(
            VoiceConnectionState.LEFT,
            nextVoiceState(VoiceConnectionState.JOINED, VoiceEvent.LEAVE_REQUESTED),
        )
        // Token renewal does not change the connection state.
        assertEquals(
            VoiceConnectionState.JOINED,
            nextVoiceState(VoiceConnectionState.JOINED, VoiceEvent.TOKEN_WILL_EXPIRE),
        )
    }

    @Test
    fun canJoinVoice_needsCompleteCredentials() {
        assertTrue(
            canJoinVoice(AgoraVoiceCredentials("app", "room-1", "tok")),
        )
        assertFalse(canJoinVoice(null))
        assertFalse(canJoinVoice(AgoraVoiceCredentials("", "room-1", "tok")))
        assertFalse(canJoinVoice(AgoraVoiceCredentials("app", "", "tok")))
        assertFalse(canJoinVoice(AgoraVoiceCredentials("app", "room-1", "")))
        assertFalse(canJoinVoice(AgoraVoiceCredentials("  ", "room-1", "tok")))
    }

    @Test
    fun speakingUids_thresholdIsStrictlyAbove() {
        val levels = listOf(0 to 0, 7 to 5, 9 to 6, 11 to 255)
        assertEquals(setOf(9, 11), speakingUids(levels))
        assertEquals(setOf(7, 9, 11), speakingUids(levels, threshold = 4))
        assertEquals(emptySet<Int>(), speakingUids(levels, threshold = 255))
        assertEquals(emptySet<Int>(), speakingUids(emptyList()))
    }

    @Test
    fun speakingLevels_dropsSilentSpeakers() {
        val levels = listOf(7 to 0, 9 to 40)
        assertEquals(mapOf(9 to 40), speakingLevels(levels))
        assertEquals(emptyMap<Int, Int>(), speakingLevels(levels, threshold = 40))
    }

    @Test
    fun renewalDelaySeconds_ninetyBeforeExpiryClamped() {
        // 1 hour out -> 3510 s, clamped to 3500.
        assertEquals(3500L, renewalDelaySeconds(10_000L, 6_400L))
        // 200 s out -> 110 s.
        assertEquals(110L, renewalDelaySeconds(6_600L, 6_400L))
        // 100 s out -> 10 s, clamped to 30.
        assertEquals(30L, renewalDelaySeconds(6_500L, 6_400L))
        // No expiry from the server -> treated as 1 hour -> 3500.
        assertEquals(3500L, renewalDelaySeconds(null, 6_400L))
    }
}
