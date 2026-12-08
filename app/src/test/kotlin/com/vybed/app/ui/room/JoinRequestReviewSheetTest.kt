package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for join-request review: resolving removes the
 * request from the pending list and records the outcome; unknown ids
 * are no-ops.
 */
class JoinRequestReviewSheetTest {

    private fun requests() = listOf(
        RoomJoinRequest("5", "Ara"),
        RoomJoinRequest("7", "Rio"),
        RoomJoinRequest("9", "Mia"),
    )

    @Test
    fun resolve_removesThatRequestOnly() {
        val remaining = applyJoinRequestResolution(requests(), "7", JoinRequestAction.APPROVE)
        assertEquals(listOf("5", "9"), remaining.map { it.userId })
    }

    @Test
    fun resolve_unknownIdLeavesListUnchanged() {
        assertEquals(requests(), applyJoinRequestResolution(requests(), "42", JoinRequestAction.REJECT))
        assertEquals(emptyList<RoomJoinRequest>(), applyJoinRequestResolution(emptyList(), "5", JoinRequestAction.APPROVE))
    }

    @Test
    fun recordResolution_addsAndOverwrites() {
        val empty = emptyMap<String, JoinRequestAction>()
        val one = recordJoinRequestResolution(empty, "5", JoinRequestAction.APPROVE)
        assertEquals(mapOf("5" to JoinRequestAction.APPROVE), one)
        val overwritten = recordJoinRequestResolution(one, "5", JoinRequestAction.REJECT)
        assertEquals(mapOf("5" to JoinRequestAction.REJECT), overwritten)
        val two = recordJoinRequestResolution(overwritten, "7", JoinRequestAction.APPROVE)
        assertEquals(2, two.size)
        assertTrue(two["7"] == JoinRequestAction.APPROVE)
    }

    @Test
    fun actionApiValues_matchFlutter() {
        assertEquals("approve", JoinRequestAction.APPROVE.apiValue)
        assertEquals("reject", JoinRequestAction.REJECT.apiValue)
    }
}
