package com.vybed.app.data.prefs

import android.content.Context
import android.content.SharedPreferences
import java.security.SecureRandom

/**
 * App preferences (Phase 1, Part B) — v1 decision (PLAN §2):
 * keep using the FLUTTER SharedPreferences file and the SAME keys, so
 * existing installs keep their session, language, notification and
 * ringtone settings. No migration in v1; a DataStore migration is a
 * later-phase job.
 *
 * ## The `flutter.` prefix — read this before touching the keys
 * The Flutter `shared_preferences` plugin stores every Dart key under
 * `"flutter." + <dartKey>` in the Android file. Proof in this repo:
 * Dart reads `prefs.getBool('dvx.notifications.messages')`, while the
 * already-native `VybeDMessagingService` reads the same value as
 * `"flutter.dvx.notifications.messages"` from the same file. So the
 * STORED key for Dart key `vybed.session_token` is
 * `flutter.vybed.session_token`. The constants below are the STORED
 * keys; the Dart originals are in the comments next to them.
 *
 * Two exceptions are written NATIVELY (no `flutter.` prefix):
 *  - `vybed_fcm_token` — written by `VybeDMessagingService.onNewToken`
 *    into this same file;
 *  - the referral file `vybed_referral` / `pending_invite_code` —
 *    written by the old `MainActivity` into its OWN file.
 */
class AppPrefs(context: Context) {

    companion object {
        /** The Flutter SharedPreferences file name. */
        const val PREFS_NAME = "FlutterSharedPreferences"

        /** Dart `vybed.session_token`. */
        const val SESSION_TOKEN_KEY = "flutter.vybed.session_token"

        /** Dart `vybed.session_provider` ("google" | "email"). */
        const val SESSION_PROVIDER_KEY = "flutter.vybed.session_provider"

        /** Dart `vybed.session_user_id`. */
        const val SESSION_USER_ID_KEY = "flutter.vybed.session_user_id"

        /** Dart `vybed.session_display_name`. */
        const val SESSION_DISPLAY_NAME_KEY = "flutter.vybed.session_display_name"

        /** Dart `vybed.session_date_of_birth`. */
        const val SESSION_DATE_OF_BIRTH_KEY = "flutter.vybed.session_date_of_birth"

        /** Dart `vybed.device_key`. */
        const val DEVICE_KEY = "flutter.vybed.device_key"

        /** Dart `dvx.language`. */
        const val LANGUAGE_KEY = "flutter.dvx.language"

        /** Dart `dvx.notifications.messages` (default true). */
        const val MESSAGES_NOTIFICATIONS_KEY = "flutter.dvx.notifications.messages"

        /** Dart `dvx.call.ringtone` (mirrored for the FCM service). */
        const val CALL_RINGTONE_KEY = "flutter.dvx.call.ringtone"

        /** Written natively by VybeDMessagingService — NO `flutter.` prefix. */
        const val FCM_TOKEN_KEY = "vybed_fcm_token"

        /** Referral prefs live in their OWN file (old MainActivity). */
        const val REFERRAL_PREFS_NAME = "vybed_referral"

        /** Referral file key for the pending 7-digit invite code. */
        const val PENDING_INVITE_CODE_KEY = "pending_invite_code"

        const val DEFAULT_LANGUAGE = "English"
        const val DEFAULT_CALL_RINGTONE = "classic"

        /**
         * Device-key generation, mirroring Dart `_ensureDeviceKey()`:
         * 24 secure random bytes rendered as 48 lowercase hex chars.
         * Pure function (injectable [SecureRandom]) so it is unit
         * testable without a [Context].
         */
        fun generateDeviceKey(random: SecureRandom = SecureRandom()): String {
            val bytes = ByteArray(24)
            random.nextBytes(bytes)
            // Byte is signed in Kotlin: mask to 0..255 first, or a
            // 0xFF byte would format as "ffffffff" instead of "ff".
            return bytes.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        }
    }

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val referralPrefs: SharedPreferences =
        context.getSharedPreferences(REFERRAL_PREFS_NAME, Context.MODE_PRIVATE)

    private fun getTrimmedString(key: String): String? =
        prefs.getString(key, null)?.trim()?.takeIf { it.isNotEmpty() }

    private fun putStringOrRemove(key: String, value: String?) {
        prefs.edit().apply {
            if (value.isNullOrBlank()) remove(key) else putString(key, value.trim())
        }.apply()
    }

    /** Session JWT (server-issued). Null when signed out. */
    var sessionToken: String?
        get() = getTrimmedString(SESSION_TOKEN_KEY)
        set(value) = putStringOrRemove(SESSION_TOKEN_KEY, value)

    /** Signed-in user id (internal id, e.g. `g_...` / `e_...`). */
    var userId: String?
        get() = getTrimmedString(SESSION_USER_ID_KEY)
        set(value) = putStringOrRemove(SESSION_USER_ID_KEY, value)

    /** Display name, as saved at login / profile setup. */
    var displayName: String?
        get() = getTrimmedString(SESSION_DISPLAY_NAME_KEY)
        set(value) = putStringOrRemove(SESSION_DISPLAY_NAME_KEY, value)

    /** "google" or "email" — which provider minted the session. */
    var authProvider: String?
        get() = getTrimmedString(SESSION_PROVIDER_KEY)
        set(value) = putStringOrRemove(SESSION_PROVIDER_KEY, value)

    /** Date of birth, as saved at login / profile setup (may be null). */
    var dateOfBirth: String?
        get() = getTrimmedString(SESSION_DATE_OF_BIRTH_KEY)
        set(value) = putStringOrRemove(SESSION_DATE_OF_BIRTH_KEY, value)

    /**
     * Stable per-install device key, sent as `x-device-id` on every
     * API call. Generated once on first read and persisted — never
     * regenerated, so the server keeps recognising this install.
     */
    var deviceKey: String
        get() {
            val existing = getTrimmedString(DEVICE_KEY)
            if (!existing.isNullOrBlank()) return existing
            val generated = generateDeviceKey()
            prefs.edit().putString(DEVICE_KEY, generated).apply()
            return generated
        }
        set(value) = putStringOrRemove(DEVICE_KEY, value)

    /** FCM token, written natively by VybeDMessagingService. */
    var fcmToken: String?
        get() = getTrimmedString(FCM_TOKEN_KEY)
        set(value) = putStringOrRemove(FCM_TOKEN_KEY, value)

    /** UI language; "English" when nothing was ever saved. */
    var language: String
        get() = getTrimmedString(LANGUAGE_KEY) ?: DEFAULT_LANGUAGE
        set(value) = putStringOrRemove(LANGUAGE_KEY, value.ifBlank { DEFAULT_LANGUAGE })

    /** DM push notifications enabled (Dart default true). */
    var messagesNotificationsEnabled: Boolean
        get() = prefs.getBoolean(MESSAGES_NOTIFICATIONS_KEY, true)
        set(value) {
            prefs.edit().putBoolean(MESSAGES_NOTIFICATIONS_KEY, value).apply()
        }

    /** Selected call ringtone id (mirrored for the FCM service). */
    var callRingtone: String?
        get() = getTrimmedString(CALL_RINGTONE_KEY)
        set(value) = putStringOrRemove(CALL_RINGTONE_KEY, value)

    /** Pending 7-digit invite code from the install referrer / deep link. */
    var pendingInviteCode: String?
        get() = referralPrefs.getString(PENDING_INVITE_CODE_KEY, null)?.trim()
            ?.takeIf { it.isNotEmpty() }
        set(value) {
            referralPrefs.edit().apply {
                if (value.isNullOrBlank()) remove(PENDING_INVITE_CODE_KEY)
                else putString(PENDING_INVITE_CODE_KEY, value.trim())
            }.apply()
        }

    /**
     * Clears ONLY the session keys (token / provider / user id /
     * display name / date of birth) — mirrors Dart
     * `_clearPersistedSession()`. The device key, language,
     * notification/ringtone settings, FCM token and invite code are
     * deliberately kept: signing out must not forget the device or
     * the user's notification choices.
     */
    fun clearSession() {
        prefs.edit()
            .remove(SESSION_TOKEN_KEY)
            .remove(SESSION_PROVIDER_KEY)
            .remove(SESSION_USER_ID_KEY)
            .remove(SESSION_DISPLAY_NAME_KEY)
            .remove(SESSION_DATE_OF_BIRTH_KEY)
            .apply()
    }
}
