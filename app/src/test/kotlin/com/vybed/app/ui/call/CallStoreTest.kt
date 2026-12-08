package com.vybed.app.ui.call

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behaviour tests for the call stores (Batch 2, §3.3). StateFlow
 * `.value` reads are synchronous, so no coroutines-test setup is
 * needed. The prefs-backed [CallSettingsStore] wrapper is
 * compile-checked by CI only (SharedPreferences is Android); its
 * pure JSON helpers are tested here.
 */
class CallStoreTest {

    private val now = 1_769_000_000_000L

    // ---- CallStore: outgoing / active call ----

    @Test
    fun startOutgoing_ringingDefaults() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        val state = store.state.value
        assertEquals("c1", state.callId)
        assertEquals("Meera", state.peerName)
        assertEquals(CallPhase.RINGING, state.phase)
        assertFalse(state.micMuted)
        assertTrue(state.speakerphoneOn) // Flutter initial: speaker on.
        assertFalse(state.joining)
        assertFalse(state.ending)
        assertEquals("Ringing…", callStatusText(state))
        assertNull(state.closeAfterMillis)
    }

    @Test
    fun startOutgoing_activeStartsConnectedAndJoining() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera", initialState = "active")
        val state = store.state.value
        assertEquals(CallPhase.CONNECTED, state.phase)
        assertTrue(state.joining)
        assertEquals("Connecting…", callStatusText(state))
    }

    @Test
    fun markVoiceJoined_thenTimerTicks() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera", initialState = "active")
        store.tickSecond() // No tick while joining.
        assertEquals(0L, store.state.value.elapsedSeconds)
        store.markVoiceJoined()
        assertEquals("Connected", callStatusText(store.state.value))
        store.tickSecond()
        store.tickSecond()
        assertEquals(2L, store.state.value.elapsedSeconds)
    }

    @Test
    fun micAndSpeakerGatedUntilConnected() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        store.toggleMic()
        store.toggleSpeaker()
        assertFalse(store.state.value.micMuted)
        assertTrue(store.state.value.speakerphoneOn)

        store.onServerState("active")
        store.markVoiceJoined()
        store.toggleMic()
        assertTrue(store.state.value.micMuted)
        store.toggleMic()
        assertFalse(store.state.value.micMuted)
        store.toggleSpeaker()
        assertFalse(store.state.value.speakerphoneOn)
        store.toggleSpeaker()
        assertTrue(store.state.value.speakerphoneOn)
    }

    @Test
    fun onServerState_activeWhileRingingJoinsVoice() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        store.onServerState("active")
        assertEquals(CallPhase.CONNECTED, store.state.value.phase)
        assertTrue(store.state.value.joining)
    }

    @Test
    fun onServerState_terminalEndsAndRequestsDelayedClose() {
        for ((server, reason, text) in listOf(
            Triple("declined", CallEndReason.DECLINED, "Call declined"),
            Triple("missed", CallEndReason.MISSED, "No answer"),
            Triple("ended", CallEndReason.ENDED, "Call ended"),
        )) {
            val store = CallStore()
            store.startOutgoing(callId = "c1", peerName = "Meera")
            store.onServerState(server)
            val state = store.state.value
            assertEquals(CallPhase.ENDED, state.phase)
            assertEquals(reason, state.endReason)
            assertEquals(CLOSE_SOON_DELAY_MILLIS, state.closeAfterMillis)
            assertEquals(text, callStatusText(state))
        }
    }

    @Test
    fun onServerState_ignoredWhileEnding() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        store.endCall()
        store.onServerState("active")
        assertEquals(CallPhase.ENDED, store.state.value.phase)
        assertEquals(0L, store.state.value.closeAfterMillis)
    }

    @Test
    fun endCall_idempotentAndRequestsImmediateClose() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        store.endCall()
        val first = store.state.value
        assertTrue(first.ending)
        assertEquals(CallPhase.ENDED, first.phase)
        assertEquals(CallEndReason.ENDED, first.endReason)
        assertEquals(0L, first.closeAfterMillis)
        assertEquals("Call ended", callStatusText(first))
        store.endCall()
        assertEquals(first, store.state.value)
    }

    @Test
    fun markVoiceFailed_setsFlutterTexts() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera", initialState = "active")
        store.markVoiceFailed(unavailable = true)
        assertEquals("Voice connection unavailable", callStatusText(store.state.value))
        assertFalse(store.state.value.joining)

        val store2 = CallStore()
        store2.startOutgoing(callId = "c1", peerName = "Meera", initialState = "active")
        store2.markVoiceFailed()
        assertEquals("Voice connection failed", callStatusText(store2.state.value))
    }

    @Test
    fun reset_backToIdle() {
        val store = CallStore()
        store.startOutgoing(callId = "c1", peerName = "Meera")
        store.endCall()
        store.reset()
        assertEquals(DirectCallUiState(), store.state.value)
    }

    // ---- IncomingCallStore ----

    private fun incomingCall(createdAt: Long = now) =
        IncomingCall(callId = "c9", callerName = "Aarav", createdAtMillis = createdAt)

    @Test
    fun showIncoming_secondCallIgnoredWhileOpen() {
        val store = IncomingCallStore()
        assertTrue(store.showIncoming(incomingCall()))
        assertFalse(store.showIncoming(incomingCall().copy(callId = "c10")))
        assertEquals("c9", store.state.value.call?.callId)
        assertTrue(store.state.value.open)
    }

    @Test
    fun acceptAndDecline_returnCallAndClose() {
        val store = IncomingCallStore()
        store.showIncoming(incomingCall())
        assertEquals(incomingCall(), store.accept())
        assertFalse(store.state.value.open)
        assertNull(store.state.value.call)

        store.showIncoming(incomingCall())
        assertEquals(incomingCall(), store.decline())
        assertFalse(store.state.value.open)
    }

    @Test
    fun acceptAndDecline_emptyWhenNothingOpen() {
        val store = IncomingCallStore()
        assertNull(store.accept())
        assertNull(store.decline())
    }

    @Test
    fun expire_onlyAfterFortyFiveSeconds() {
        val store = IncomingCallStore()
        store.showIncoming(incomingCall())
        assertNull(store.expire(now + 44_000L))
        assertTrue(store.state.value.open)
        assertEquals(incomingCall(), store.expire(now + 45_000L))
        assertFalse(store.state.value.open)
    }

    @Test
    fun remainingMillis_clampedLikeFlutter() {
        val store = IncomingCallStore()
        assertEquals(0L, store.remainingMillis(now))
        store.showIncoming(incomingCall())
        assertEquals(45_000L, store.remainingMillis(now))
        assertEquals(25_000L, store.remainingMillis(now + 20_000L))
        assertEquals(5_000L, store.remainingMillis(now + 44_000L))
    }

    @Test
    fun dismiss_closesWithoutReturning() {
        val store = IncomingCallStore()
        store.showIncoming(incomingCall())
        store.dismiss()
        assertFalse(store.state.value.open)
        assertNull(store.state.value.call)
        assertNull(store.expire(now + 60_000L))
    }

    // ---- Muted-callers JSON (CallSettingsStore pure helpers) ----

    @Test
    fun mutedCallUsers_roundTripsAndSkipsBadRows() {
        val users = listOf(
            MutedCallUser(id = "u1", displayName = "Aarav", publicId = "91000001"),
            MutedCallUser(id = "u2", displayName = "Meera", publicId = ""),
        )
        val parsed = parseMutedCallUsers(serializeMutedCallUsers(users))
        assertEquals(users, parsed)

        assertEquals(emptyList<MutedCallUser>(), parseMutedCallUsers(null))
        assertEquals(emptyList<MutedCallUser>(), parseMutedCallUsers(""))
        assertEquals(emptyList<MutedCallUser>(), parseMutedCallUsers("[]"))
        assertEquals(emptyList<MutedCallUser>(), parseMutedCallUsers("not json"))

        val raw = "[" +
            "{\"id\":\"ok1\",\"name\":\"Aarav\",\"public_id\":\"91000001\"}," +
            "{\"name\":\"No id here\"}," +
            "{\"id\":\"ok2\",\"name\":\"Meera\",\"public_id\":\"\"}]"
        assertEquals(
            listOf(
                MutedCallUser(id = "ok1", displayName = "Aarav", publicId = "91000001"),
                MutedCallUser(id = "ok2", displayName = "Meera", publicId = ""),
            ),
            parseMutedCallUsers(raw),
        )
    }
}
