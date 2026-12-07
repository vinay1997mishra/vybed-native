package com.vybed.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure, Context-free parts of [AppPrefs].
 *
 * The SharedPreferences read/write itself cannot run in a plain JVM
 * unit test (no Robolectric / androidx.test in this module), so what
 * is pinned here is what would silently break existing installs if
 * it drifted: the exact stored key names (including the `flutter.`
 * prefix the Flutter plugin adds — see [AppPrefs] docs) and the
 * device-key format.
 */
class AppPrefsTest {

    @Test
    fun `prefs file name matches the flutter file`() {
        assertEquals("FlutterSharedPreferences", AppPrefs.PREFS_NAME)
    }

    @Test
    fun `stored session keys carry the flutter prefix`() {
        // Dart key -> stored key. If any of these change, existing
        // installs lose their session on upgrade.
        assertEquals("flutter.vybed.session_token", AppPrefs.SESSION_TOKEN_KEY)
        assertEquals("flutter.vybed.session_provider", AppPrefs.SESSION_PROVIDER_KEY)
        assertEquals("flutter.vybed.session_user_id", AppPrefs.SESSION_USER_ID_KEY)
        assertEquals("flutter.vybed.session_display_name", AppPrefs.SESSION_DISPLAY_NAME_KEY)
        assertEquals("flutter.vybed.session_date_of_birth", AppPrefs.SESSION_DATE_OF_BIRTH_KEY)
        assertEquals("flutter.vybed.device_key", AppPrefs.DEVICE_KEY)
    }

    @Test
    fun `stored settings keys match the dart keys with flutter prefix`() {
        assertEquals("flutter.dvx.language", AppPrefs.LANGUAGE_KEY)
        assertEquals("flutter.dvx.notifications.messages", AppPrefs.MESSAGES_NOTIFICATIONS_KEY)
        assertEquals("flutter.dvx.call.ringtone", AppPrefs.CALL_RINGTONE_KEY)
    }

    @Test
    fun `fcm token key has no flutter prefix (written natively)`() {
        assertEquals("vybed_fcm_token", AppPrefs.FCM_TOKEN_KEY)
    }

    @Test
    fun `referral file and key match the old MainActivity`() {
        assertEquals("vybed_referral", AppPrefs.REFERRAL_PREFS_NAME)
        assertEquals("pending_invite_code", AppPrefs.PENDING_INVITE_CODE_KEY)
    }

    @Test
    fun `default language is English`() {
        assertEquals("English", AppPrefs.DEFAULT_LANGUAGE)
    }

    @Test
    fun `generated device key is 48 lowercase hex chars`() {
        val key = AppPrefs.generateDeviceKey()
        assertEquals(48, key.length)
        assertTrue(key.matches(Regex("[0-9a-f]{48}")))
    }

    @Test
    fun `generated device keys are unique`() {
        val keys = (1..100).map { AppPrefs.generateDeviceKey() }.toSet()
        assertEquals(100, keys.size)
        assertNotEquals(
            AppPrefs.generateDeviceKey(),
            AppPrefs.generateDeviceKey(),
        )
    }
}
