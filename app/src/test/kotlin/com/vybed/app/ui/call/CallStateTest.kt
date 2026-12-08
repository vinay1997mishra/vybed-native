package com.vybed.app.ui.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the direct-call state model (Batch 2, §3.3).
 * No Android framework needed: every function here is plain Kotlin.
 * Flutter sources verified: `screens/direct_call_screen.dart`,
 * `screens/messages_screen.dart`, `screens/conversation_screen.dart`,
 * `screens/call_settings_screen.dart`.
 */
class CallStateTest {

    @Test
    fun pollConstants_matchFlutter() {
        assertEquals(2L, CALL_STATUS_POLL_SECONDS) // direct_call_screen.dart:39
        assertEquals(5L, INCOMING_CALL_POLL_SECONDS) // messages_screen.dart:45
        assertEquals(45_000L, RING_DEADLINE_MILLIS) // messages_screen.dart:165
        assertEquals(5_000L, RING_DEADLINE_MIN_MILLIS) // messages_screen.dart:173
        assertEquals(700L, CLOSE_SOON_DELAY_MILLIS) // direct_call_screen.dart:168
    }

    @Test
    fun serverStateToPhase_mapsAllStates() {
        assertEquals(CallPhase.RINGING, serverStateToPhase("ringing"))
        assertEquals(CallPhase.CONNECTED, serverStateToPhase("active"))
        assertEquals(CallPhase.ENDED, serverStateToPhase("declined"))
        assertEquals(CallPhase.ENDED, serverStateToPhase("missed"))
        assertEquals(CallPhase.ENDED, serverStateToPhase("ended"))
        // Flutter default arm (`_ => 'Ringing…'`) — unknown stays ringing.
        assertEquals(CallPhase.RINGING, serverStateToPhase("bogus"))
        assertEquals(CallPhase.RINGING, serverStateToPhase(""))
    }

    @Test
    fun serverStateToEndReason_andTerminal() {
        assertEquals(CallEndReason.DECLINED, serverStateToEndReason("declined"))
        assertEquals(CallEndReason.MISSED, serverStateToEndReason("missed"))
        assertEquals(CallEndReason.ENDED, serverStateToEndReason("ended"))
        assertNull(serverStateToEndReason("ringing"))
        assertNull(serverStateToEndReason("active"))
        assertNull(serverStateToEndReason("bogus"))

        assertTrue(isTerminalServerState("declined"))
        assertTrue(isTerminalServerState("missed"))
        assertTrue(isTerminalServerState("ended"))
        assertFalse(isTerminalServerState("ringing"))
        assertFalse(isTerminalServerState("active"))
    }

    @Test
    fun callStatusText_matchesFlutterMap() {
        val base = DirectCallUiState()
        assertEquals("Ringing…", callStatusText(base.copy(phase = CallPhase.IDLE)))
        assertEquals("Ringing…", callStatusText(base.copy(phase = CallPhase.RINGING)))
        assertEquals(
            "Connecting…",
            callStatusText(base.copy(phase = CallPhase.CONNECTED, joining = true)),
        )
        assertEquals(
            "Connected",
            callStatusText(base.copy(phase = CallPhase.CONNECTED, joining = false)),
        )
        assertEquals(
            "Call declined",
            callStatusText(base.copy(phase = CallPhase.ENDED, endReason = CallEndReason.DECLINED)),
        )
        assertEquals(
            "No answer",
            callStatusText(base.copy(phase = CallPhase.ENDED, endReason = CallEndReason.MISSED)),
        )
        assertEquals(
            "Call ended",
            callStatusText(base.copy(phase = CallPhase.ENDED, endReason = CallEndReason.ENDED)),
        )
        assertEquals(
            "Call ended",
            callStatusText(base.copy(phase = CallPhase.ENDED, endReason = null)),
        )
        // Voice errors win over the phase text (Flutter `_joinVoice`).
        assertEquals(
            "Voice connection unavailable",
            callStatusText(
                base.copy(phase = CallPhase.CONNECTED, voiceError = "Voice connection unavailable"),
            ),
        )
        assertEquals(
            "Voice connection failed",
            callStatusText(
                base.copy(phase = CallPhase.RINGING, voiceError = "Voice connection failed"),
            ),
        )
    }

    @Test
    fun remainingRingMillis_clampedFiveToFortyFiveSeconds() {
        val createdAt = 1_769_000_000_000L
        assertEquals(45_000L, remainingRingMillis(createdAt, createdAt))
        assertEquals(25_000L, remainingRingMillis(createdAt, createdAt + 20_000L))
        // 40 s elapsed: 5 s left, the clamp floor.
        assertEquals(5_000L, remainingRingMillis(createdAt, createdAt + 40_000L))
        // Past the deadline: still the 5 s floor (Flutter clamp).
        assertEquals(5_000L, remainingRingMillis(createdAt, createdAt + 60_000L))
    }

    @Test
    fun isRingExpired_atFortyFiveSeconds() {
        val createdAt = 1_769_000_000_000L
        assertFalse(isRingExpired(createdAt, createdAt + 44_999L))
        assertTrue(isRingExpired(createdAt, createdAt + 45_000L))
        assertTrue(isRingExpired(createdAt, createdAt + 90_000L))
    }

    @Test
    fun startCallErrorText_mapsKnownErrors() {
        assertEquals(
            "Both users must be friends before calling.",
            startCallErrorText("friends_required"),
        )
        assertEquals("This user has muted calls.", startCallErrorText("call_muted"))
        assertEquals("This user is busy on another call.", startCallErrorText("user_busy"))
        assertEquals("Call could not be started.", startCallErrorText("something_else"))
        assertEquals("Call could not be started.", startCallErrorText(null))
    }

    @Test
    fun formatCallDuration_mmSs() {
        assertEquals("00:00", formatCallDuration(0L))
        assertEquals("00:05", formatCallDuration(5L))
        assertEquals("01:05", formatCallDuration(65L))
        assertEquals("61:01", formatCallDuration(3661L))
        assertEquals("00:00", formatCallDuration(-10L))
    }

    @Test
    fun toggleGates_onlyWhenConnectedAndJoined() {
        val ringing = DirectCallUiState(phase = CallPhase.RINGING)
        assertFalse(canToggleMic(ringing))
        assertFalse(canToggleSpeaker(ringing))

        val joining = DirectCallUiState(phase = CallPhase.CONNECTED, joining = true)
        assertFalse(canToggleMic(joining))
        assertFalse(canToggleSpeaker(joining))

        val connected = DirectCallUiState(phase = CallPhase.CONNECTED, joining = false)
        assertTrue(canToggleMic(connected))
        assertTrue(canToggleSpeaker(connected))

        val ending = connected.copy(ending = true)
        assertFalse(canToggleMic(ending))
        assertFalse(canToggleSpeaker(ending))
    }

    @Test
    fun muteUnmuteCallUser_pureListOps() {
        val alice = MutedCallUser(id = "u1", displayName = "Aarav", publicId = "91000001")
        val bob = MutedCallUser(id = "u2", displayName = "Meera", publicId = "91000002")

        val added = muteCallUser(emptyList(), alice)
        assertEquals(listOf(alice), added)
        // Duplicate mute is a no-op.
        assertEquals(listOf(alice), muteCallUser(added, alice))
        assertEquals(listOf(alice, bob), muteCallUser(added, bob))

        assertEquals(listOf(bob), unmuteCallUser(listOf(alice, bob), "u1"))
        // Unmuting an absent id is a no-op.
        assertEquals(listOf(alice), unmuteCallUser(listOf(alice), "u9"))
        assertEquals(emptyList<MutedCallUser>(), unmuteCallUser(emptyList(), "u1"))
    }
}
