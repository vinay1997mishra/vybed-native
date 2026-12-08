package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up CP state machines.
 * No Android framework needed: relation derivation, the heartbeat round
 * and the ranking order / love-days math are all plain Kotlin.
 */
class CpStateTest {

    @Test
    fun deriveRelation_noneWhenNothingStored() {
        assertEquals(
            CpRelationState(CpRelation.NONE, null),
            deriveRelation(null, null, null, false, false),
        )
    }

    @Test
    fun deriveRelation_requestStates() {
        assertEquals(
            CpRelationState(CpRelation.REQUESTED_OUTGOING, "Priya"),
            deriveRelation(null, "Priya", null, false, false),
        )
        assertEquals(
            CpRelationState(CpRelation.REQUESTED_INCOMING, "Aarav"),
            deriveRelation(null, null, "Aarav", false, false),
        )
        // Incoming wins over outgoing when both are (wrongly) present.
        assertEquals(
            CpRelationState(CpRelation.REQUESTED_INCOMING, "Aarav"),
            deriveRelation(null, "Priya", "Aarav", false, false),
        )
    }

    @Test
    fun deriveRelation_pairedAndDisconnectStates() {
        assertEquals(
            CpRelationState(CpRelation.PAIRED, "Priya"),
            deriveRelation("Priya", null, null, false, false),
        )
        assertEquals(
            CpRelationState(CpRelation.DISCONNECT_REQUESTED_OUTGOING, "Priya"),
            deriveRelation("Priya", null, null, true, false),
        )
        assertEquals(
            CpRelationState(CpRelation.DISCONNECT_REQUESTED_INCOMING, "Priya"),
            deriveRelation("Priya", null, null, false, true),
        )
        // A partner always wins over stale request flags.
        assertEquals(
            CpRelationState(CpRelation.PAIRED, "Priya"),
            deriveRelation("Priya", "Rohan", "Aarav", false, false),
        )
    }

    @Test
    fun heartbeat_fullRoundMatches() {
        var hb = startHeartbeat()
        assertEquals(CpHeartbeatPhase.SELECTING, hb.phase)
        hb = chooseHeartbeat(hb, "A")
        assertEquals(CpHeartbeatPhase.WAITING_PARTNER, hb.phase)
        assertEquals("A", hb.myChoice)
        hb = receivePartnerChoice(hb, "A")
        assertEquals(CpHeartbeatPhase.MATCHED, hb.phase)
        assertEquals("A", hb.partnerChoice)
        hb = closeHeartbeat()
        assertEquals(CpHeartbeat(), hb)
    }

    @Test
    fun heartbeat_mismatchWhenChoicesDiffer() {
        var hb = startHeartbeat()
        hb = chooseHeartbeat(hb, "A")
        hb = receivePartnerChoice(hb, "B")
        assertEquals(CpHeartbeatPhase.MISMATCHED, hb.phase)
    }

    @Test
    fun heartbeat_ignoresInvalidTransitions() {
        // Cannot choose before starting.
        assertEquals(CpHeartbeat(), chooseHeartbeat(CpHeartbeat(), "A"))
        // Cannot choose an invalid choice.
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.SELECTING),
            chooseHeartbeat(startHeartbeat(), "C"),
        )
        // Partner choice before mine is ignored.
        assertEquals(
            CpHeartbeat(phase = CpHeartbeatPhase.SELECTING),
            receivePartnerChoice(startHeartbeat(), "A"),
        )
        // Choosing twice keeps the first choice.
        val hb = chooseHeartbeat(startHeartbeat(), "B")
        assertEquals(hb, chooseHeartbeat(hb, "A"))
    }

    @Test
    fun loveDays_countsFromActivationPlusOne() {
        val now = 1_769_000_000_000L
        assertEquals(0, loveDays(0L, now))
        assertEquals(1, loveDays(now, now))
        assertEquals(1, loveDays(now - 3_600_000L, now))
        assertEquals(2, loveDays(now - 86_400_000L, now))
        assertEquals(8, loveDays(now - 7 * 86_400_000L, now))
    }

    @Test
    fun heartbeat_stateReadsCurrentPhase() {
        // The `state` action is a read: it returns the current phase
        // and never changes the round.
        val selecting = startHeartbeat()
        assertEquals(CpHeartbeatPhase.SELECTING, heartbeatState(selecting))
        val waiting = chooseHeartbeat(selecting, "A")
        assertEquals(CpHeartbeatPhase.WAITING_PARTNER, heartbeatState(waiting))
        assertEquals(CpHeartbeatPhase.IDLE, heartbeatState(CpHeartbeat()))
        assertEquals(CpHeartbeatPhase.MISMATCHED, heartbeatState(receivePartnerChoice(waiting, "B")))
        // Reading does not move the round: choosing is still possible.
        assertEquals(waiting, chooseHeartbeat(waiting, "A"))
    }

    @Test
    fun disconnectAskExpiresAfter24h() {
        val opened = 1_769_000_000_000L
        assertEquals(false, disconnectAskExpired(0L, opened + CP_DISCONNECT_TIMEOUT_MS))
        assertEquals(false, disconnectAskExpired(opened, opened + CP_DISCONNECT_TIMEOUT_MS - 1L))
        assertEquals(true, disconnectAskExpired(opened, opened + CP_DISCONNECT_TIMEOUT_MS))
        assertEquals(true, disconnectAskExpired(opened, opened + 2 * CP_DISCONNECT_TIMEOUT_MS))
    }

    @Test
    fun sortCpRanking_ordersByLevelThenIntimacyThenUpdatedAt() {
        val now = 1_769_000_000_000L
        // E has the highest intimacy but only level 5: under the old
        // intimacy-first order E would come first; server order is
        // level first, so C (level 9) leads.
        val entries = listOf(
            CpRankingEntry("A", "B", 3, 100L, now - 10 * 86_400_000L),
            CpRankingEntry("C", "D", 9, 500L, now - 2 * 86_400_000L),
            CpRankingEntry("E", "F", 5, 900L, now - 20 * 86_400_000L),
            CpRankingEntry("G", "H", 1, 50L, now),
        )
        val sorted = sortCpRanking(entries, now)
        assertEquals(listOf("C", "E", "A", "G"), sorted.map { it.userA })
        assertTrue(sorted[0].intimacy == 500L && sorted[0].level == 9)
        // Same level + intimacy: the earlier updated_at comes first.
        val tied = listOf(
            CpRankingEntry("X", "Y", 4, 200L, now - 5 * 86_400_000L, updatedAtMillis = now - 1_000L),
            CpRankingEntry("P", "Q", 4, 200L, now - 5 * 86_400_000L, updatedAtMillis = now - 9_000L),
        )
        assertEquals(listOf("P", "X"), sortCpRanking(tied, now).map { it.userA })
    }
}
