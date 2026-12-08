package com.vybed.app.ui.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the DM "Seen" option (Messages Seen).
 *
 * Outgoing messages carry a delivery status — SENT (single tick)
 * -> DELIVERED (double tick) -> SEEN (blue double tick) — derived
 * from [DmMessage.delivered] and [DmMessage.readAt]. The status
 * never moves backwards, incoming messages never show one, and
 * Seen needs a real `readAt`. The transitions live in pure list
 * functions ([withOutgoingDelivered], [withOutgoingSeen]) so they
 * run here without a Context; the [MessageStore] wrappers
 * (`markOutgoingDelivered` / `markOutgoingSeen`) just persist the
 * same transforms.
 */
class MessageSeenTest {

    private fun outgoing(id: String) = DmMessage(id = id, text = "hi", fromMe = true)
    private fun incoming(id: String) = DmMessage(id = id, text = "hello", fromMe = false)

    // ---- Status derivation -------------------------------------------------

    @Test
    fun freshOutgoing_isSent() {
        assertEquals(DmStatus.SENT, outgoing("m1").deliveryStatus())
        assertFalse(outgoing("m1").isSeen())
    }

    @Test
    fun deliveredOutgoing_isDelivered() {
        val message = outgoing("m1").copy(delivered = true)
        assertEquals(DmStatus.DELIVERED, message.deliveryStatus())
        assertFalse(message.isSeen())
    }

    @Test
    fun readOutgoing_isSeen() {
        val message = outgoing("m1").copy(delivered = true, readAt = 1_700_000_000_000L)
        assertEquals(DmStatus.SEEN, message.deliveryStatus())
        assertTrue(message.isSeen())
    }

    @Test
    fun readAtWithoutDeliveredFlag_isStillSeen() {
        // `readAt` alone proves the read — the flag must not gate Seen.
        val message = outgoing("m1").copy(readAt = 1_700_000_000_000L)
        assertEquals(DmStatus.SEEN, message.deliveryStatus())
        assertTrue(message.isSeen())
    }

    @Test
    fun noReadAt_isNeverSeen() {
        // Bina readAt ke Seen nahi — delivered hone par bhi nahi.
        val message = outgoing("m1").copy(delivered = true, readAt = null)
        assertEquals(DmStatus.DELIVERED, message.deliveryStatus())
        assertFalse(message.isSeen())
    }

    @Test
    fun incoming_neverHasStatus() {
        assertNull(incoming("m1").deliveryStatus())
        assertFalse(incoming("m1").isSeen())
        // Even a readAt on an incoming message shows no tick.
        assertNull(incoming("m1").copy(readAt = 1_700_000_000_000L).deliveryStatus())
        assertFalse(incoming("m1").copy(readAt = 1_700_000_000_000L).isSeen())
    }

    // ---- Transitions: order never goes backwards ---------------------------

    @Test
    fun deliveredTransition_marksOnlyOutgoingSent() {
        val messages = listOf(
            outgoing("o1"),
            outgoing("o2").copy(delivered = true, readAt = 100L),
            incoming("i1"),
        )
        val updated = messages.withOutgoingDelivered()
        assertEquals(DmStatus.DELIVERED, updated[0].deliveryStatus())
        // Already Seen stays Seen.
        assertEquals(DmStatus.SEEN, updated[1].deliveryStatus())
        assertEquals(100L, updated[1].readAt)
        // Incoming untouched.
        assertNull(updated[2].deliveryStatus())
        assertFalse(updated[2].delivered)
    }

    @Test
    fun seenTransition_marksAllMyOutgoing() {
        val messages = listOf(
            outgoing("o1"),
            outgoing("o2").copy(delivered = true),
            incoming("i1"),
        )
        val updated = messages.withOutgoingSeen(readAtMillis = 5_000L)
        assertEquals(DmStatus.SEEN, updated[0].deliveryStatus())
        assertEquals(5_000L, updated[0].readAt)
        assertTrue(updated[0].delivered)
        assertEquals(DmStatus.SEEN, updated[1].deliveryStatus())
        assertEquals(5_000L, updated[1].readAt)
        // Incoming untouched — no readAt, no delivered flag.
        assertNull(updated[2].deliveryStatus())
        assertNull(updated[2].readAt)
        assertFalse(updated[2].delivered)
    }

    @Test
    fun seenTransition_neverMovesBackwards() {
        // Seen ke baad Delivered wapas nahi: a second Seen call with
        // an earlier timestamp keeps the first (earlier) read time.
        val first = listOf(outgoing("o1")).withOutgoingSeen(readAtMillis = 9_000L)
        assertEquals(9_000L, first[0].readAt)
        val second = first.withOutgoingSeen(readAtMillis = 1_000L)
        assertEquals(DmStatus.SEEN, second[0].deliveryStatus())
        assertEquals(9_000L, second[0].readAt)
        // Delivered after Seen also keeps Seen.
        val third = second.withOutgoingDelivered()
        assertEquals(DmStatus.SEEN, third[0].deliveryStatus())
        assertEquals(9_000L, third[0].readAt)
    }

    @Test
    fun transitions_preserveOrderAndCount() {
        val messages = listOf(outgoing("o1"), incoming("i1"), outgoing("o2"))
        val updated = messages.withOutgoingSeen(readAtMillis = 7L).withOutgoingDelivered()
        assertEquals(listOf("o1", "i1", "o2"), updated.map { it.id })
        assertEquals(DmStatus.SEEN, updated[0].deliveryStatus())
        assertNull(updated[1].deliveryStatus())
        assertEquals(DmStatus.SEEN, updated[2].deliveryStatus())
    }

    // ---- Seed: existing behaviour intact -----------------------------------

    @Test
    fun seed_aaravOutgoingShowsSeen_incomingShowsNothing() {
        val messages = seedMessages("dm_aarav")
        val mine = messages.filter { it.fromMe }
        assertEquals(1, mine.size)
        // Seeded as already read, so the blue ticks show on first run.
        assertEquals(DmStatus.SEEN, mine[0].deliveryStatus())
        assertTrue(mine[0].isSeen())
        assertTrue(messages.filter { !it.fromMe }.all { it.deliveryStatus() == null })
    }

    @Test
    fun seed_otherChats_incomingOnly_noStatus() {
        for (conversation in seedConversations()) {
            if (conversation.id == "dm_aarav") continue
            val messages = seedMessages(conversation.id)
            assertTrue(messages.all { it.deliveryStatus() == null })
        }
    }

    @Test
    fun seedConversations_unreadCountsUnchanged() {
        // The Seen work does not touch unread counts.
        assertEquals(2 + 1 + 3, seedConversations().sumOf { it.unread })
    }
}
