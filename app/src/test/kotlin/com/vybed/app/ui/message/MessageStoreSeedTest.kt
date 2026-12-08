package com.vybed.app.ui.message

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the MessageStore first-run seed (Part C).
 * The seed functions are plain Kotlin, so they run in the unit suite
 * on CI. Constructing the prefs-backed [MessageStore] itself needs a
 * real Context, so the no-crash-on-first-run case lives in the
 * instrumented `MessageStoreFirstRunTest` (androidTest).
 */
class MessageStoreSeedTest {

    @Test
    fun seedConversations_hasSixRows() {
        val seeded = seedConversations()
        assertEquals(6, seeded.size)
        assertEquals(
            listOf("dm_aarav", "dm_meera", "dm_rohan", "dm_anita", "dm_kabir", "dm_sana"),
            seeded.map { it.id },
        )
        assertEquals(listOf("Aarav", "Meera", "Rohan", "Anita", "Kabir", "Sana"), seeded.map { it.name })
        assertEquals(2 + 1 + 3, seeded.sumOf { it.unread })
    }

    @Test
    fun seedMessages_everyConversationHasMessages() {
        for (conversation in seedConversations()) {
            val messages = seedMessages(conversation.id)
            assertTrue("seedMessages(${conversation.id}) is empty", messages.isNotEmpty())
            assertTrue(messages.all { it.text.isNotBlank() })
        }
        // Aarav's last seeded message matches the inbox preview.
        val aarav = seedMessages("dm_aarav")
        assertEquals("Room me aa jao, singing chal rahi hai!", aarav.last().text)
    }

    @Test
    fun seedOfficialMessages_hasThreeRows() {
        val seeded = seedOfficialMessages()
        assertEquals(3, seeded.size)
        assertEquals(listOf("off_welcome", "off_gifts", "off_safety"), seeded.map { it.id })
        assertEquals("Welcome to the VybeD Family", seeded.first().title)
        assertTrue(seeded.all { it.body.isNotBlank() })
    }
}
