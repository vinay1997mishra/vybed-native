package com.vybed.app.ui.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for family rename + edit-notice (Flutter `mine_social_screens.dart:1004,1028,1037`). */
class FamilyRenameTest {

    @Test
    fun nextChangeText_neverChangedOrExpired() {
        assertEquals("You can change it now", nextChangeText(0L, 1_000_000L))
        assertEquals("You can change it now", nextChangeText(-5L, 1_000_000L))
        val changedAt = 1_700_000_000_000L
        val after31Days = changedAt + 31L * 24L * 60L * 60L * 1000L
        assertEquals("You can change it now", nextChangeText(changedAt, after31Days))
    }

    @Test
    fun nextChangeText_withinCooldownShowsDate() {
        val changedAt = 1_700_000_000_000L // 2023-11-14
        val now = changedAt + 10L * 24L * 60L * 60L * 1000L
        assertEquals("You can change it again on 14/12/2023", nextChangeText(changedAt, now))
    }

    @Test
    fun isValidFamilyNameTag_minTwoChars() {
        assertFalse(isValidFamilyNameTag(""))
        assertFalse(isValidFamilyNameTag("a"))
        assertTrue(isValidFamilyNameTag("ab"))
        assertTrue(isValidFamilyNameTag("  ab  "))
    }

    @Test
    fun renameHasChanges_onlyChangedFields() {
        assertFalse(renameHasChanges("Fam", "TAG", "Fam", "TAG"))
        assertTrue(renameHasChanges("Fam2", "TAG", "Fam", "TAG"))
        // Flutter `_rename` upper-cases the new tag before comparing
        // (`newTag == currentTag ? null : newTag`) — typing "tag"
        // when the current tag is "TAG" is NO change.
        assertFalse(renameHasChanges("Fam", "tag", "Fam", "TAG"))
    }

    @Test
    fun renameErrorMessage_mapping() {
        assertEquals(
            "Family name can only be changed once a month",
            renameErrorMessage("family_name_change_too_soon"),
        )
        assertEquals(
            "Family tag can only be changed once a month",
            renameErrorMessage("family_tag_change_too_soon"),
        )
        assertEquals(
            "That family name or tag is already in use",
            renameErrorMessage("family_name_or_tag_in_use"),
        )
        assertEquals("Only the family leader can rename", renameErrorMessage("family_leader_required"))
        assertEquals("Nothing changed", renameErrorMessage("nothing_to_update"))
        assertEquals("Could not update family name or tag", renameErrorMessage("something_else"))
    }

    @Test
    fun isValidFamilyNotice_max300() {
        assertEquals(300, FAMILY_NOTICE_MAX_CHARS)
        assertTrue(isValidFamilyNotice(""))
        assertTrue(isValidFamilyNotice("x".repeat(300)))
        assertFalse(isValidFamilyNotice("x".repeat(301)))
    }

    @Test
    fun formatDrawRecordCoins() {
        assertEquals("+0", formatDrawRecordCoins(0))
        assertEquals("+1.5K", formatDrawRecordCoins(1_500))
        assertEquals("+2.5M", formatDrawRecordCoins(2_500_000))
    }
}
