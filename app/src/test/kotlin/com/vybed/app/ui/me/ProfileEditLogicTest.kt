package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for profile-edit limits, bio and media slots. */
class ProfileEditLogicTest {

    @Test
    fun changesRemaining_threeThenLocks() {
        assertEquals(3, changesRemaining(0))
        assertEquals(2, changesRemaining(1))
        assertEquals(0, changesRemaining(3))
        assertEquals(0, changesRemaining(9))
        assertFalse(canChangeField(3))
        assertTrue(canChangeField(2))
    }

    @Test
    fun nextChangeCount_onlyCountsRealChanges() {
        assertEquals(1, nextChangeCount("India", "USA", 0))
        assertEquals(0, nextChangeCount("India", "India", 0))
        assertEquals(2, nextChangeCount(null, "Male", 1))
        assertEquals(1, nextChangeCount(null, null, 1))
    }

    @Test
    fun sanitizedBio_trimsAndCapsAt160() {
        assertEquals("hi", sanitizedBio("  hi  "))
        assertEquals(160, sanitizedBio("x".repeat(200)).length)
    }

    @Test
    fun mediaSlots_coverPlusFourTiles() {
        assertEquals(
            listOf("cover", "life_1", "travel", "life_2", "life_3"),
            PROFILE_MEDIA_SLOTS.map { it.slot },
        )
        assertTrue(isKnownMediaSlot("travel"))
        assertFalse(isKnownMediaSlot("avatar"))
    }
}
