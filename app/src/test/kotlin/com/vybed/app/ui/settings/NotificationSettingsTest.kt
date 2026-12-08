package com.vybed.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for the five granular notification toggles. */
class NotificationSettingsTest {

    @Test
    fun fiveToggles_flutterKeysAndDefaults() {
        assertEquals(5, NOTIFICATION_TOGGLES.size)
        assertEquals(
            listOf(
                "dvx.notifications.messages",
                "dvx.notifications.rooms",
                "dvx.notifications.voice",
                "dvx.notifications.vibration",
                "dvx.notifications.floating_room_only",
            ),
            NOTIFICATION_TOGGLES.map { it.key },
        )
        assertTrue(notificationDefault("dvx.notifications.messages"))
        assertTrue(notificationDefault("dvx.notifications.rooms"))
        assertTrue(notificationDefault("dvx.notifications.voice"))
        assertTrue(notificationDefault("dvx.notifications.vibration"))
        assertFalse(notificationDefault("dvx.notifications.floating_room_only"))
        assertTrue(notificationDefault("unknown.key"))
    }
}
