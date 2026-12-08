package com.vybed.app.ui.me

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the sharing screen + friends list. */
class SharingFriendsTest {

    @Test
    fun shareTextForRoom_flutterFormat() {
        assertEquals(
            "Join my VybeD room: Party Night\nRoom ID: 91000001",
            shareTextForRoom("Party Night", "91000001"),
        )
    }

    @Test
    fun platformShareUrls_flutterFormat() {
        assertEquals(
            "https://wa.me/?text=Join+my+VybeD+room%3A+A%0ARoom+ID%3A+1",
            whatsappShareUrl("Join my VybeD room: A\nRoom ID: 1"),
        )
        assertTrue(
            telegramShareUrl("hi there").startsWith("https://t.me/share/url?url=&text=hi+there"),
        )
        assertEquals(7, SharePlatform.entries.size)
        assertEquals("WhatsApp", sharePlatformLabel(SharePlatform.WHATSAPP))
    }

    @Test
    fun friendId_mustBeDigitsNoLeadingZero() {
        assertTrue(isValidFriendId("91000001"))
        assertTrue(isValidFriendId("5"))
        assertFalse(isValidFriendId("09100001"))
        assertFalse(isValidFriendId(""))
        assertFalse(isValidFriendId("abc"))
        assertFalse(isValidFriendId("12a"))
    }

    @Test
    fun addFriend_dedupsById_removeDrops() {
        val one = addFriendToList(emptyList(), LocalFriend("5", "Ara"))
        val two = addFriendToList(one, LocalFriend("5", "Ara Again"))
        assertEquals(1, two.size)
        assertEquals("Ara", two.first().displayName)
        val three = addFriendToList(two, LocalFriend("7", "Bo"))
        assertEquals(2, three.size)
        assertEquals(1, removeFriendFromList(three, "5").size)
        assertEquals("7", removeFriendFromList(three, "5").first().userId)
    }
}
