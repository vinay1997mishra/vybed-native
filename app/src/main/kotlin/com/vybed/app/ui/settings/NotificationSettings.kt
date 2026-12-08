package com.vybed.app.ui.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Granular notification toggles (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity (`screens/settings_function_screens.dart:14`,
 * `MessageNotificationScreen`, verified read-only) — five switches,
 * same prefs keys, same defaults:
 * - `dvx.notifications.messages` (default true) — DM notifications.
 * - `dvx.notifications.rooms` (default true) — room notifications.
 * - `dvx.notifications.voice` (default true) — notification sound.
 * - `dvx.notifications.vibration` (default true) — vibration.
 * - `dvx.notifications.floating_room_only` (default false) — show
 *   the floating notification only while in a room.
 *
 * Local only: the switches persist on this phone and gate nothing
 * server-side yet (no FCM registration in the native app).
 */

/** One granular notification toggle. */
data class NotificationToggle(
    val key: String,
    val title: String,
    val subtitle: String,
    val defaultValue: Boolean,
)

/** The five Flutter notification toggles, in Flutter order. */
val NOTIFICATION_TOGGLES: List<NotificationToggle> = listOf(
    NotificationToggle(
        key = "dvx.notifications.messages",
        title = "Message notifications",
        subtitle = "New direct messages",
        defaultValue = true,
    ),
    NotificationToggle(
        key = "dvx.notifications.rooms",
        title = "Room notifications",
        subtitle = "Room invites, mentions and activity",
        defaultValue = true,
    ),
    NotificationToggle(
        key = "dvx.notifications.voice",
        title = "Notification sound",
        subtitle = "Play a sound with notifications",
        defaultValue = true,
    ),
    NotificationToggle(
        key = "dvx.notifications.vibration",
        title = "Vibration",
        subtitle = "Vibrate with notifications",
        defaultValue = true,
    ),
    NotificationToggle(
        key = "dvx.notifications.floating_room_only",
        title = "Floating only in room",
        subtitle = "Show the floating notification only while in a room",
        defaultValue = false,
    ),
)

/** Default value for a toggle key (unknown keys default to true). */
fun notificationDefault(key: String): Boolean =
    NOTIFICATION_TOGGLES.firstOrNull { it.key == key }?.defaultValue ?: true

/** Local store for the five toggles (same keys as Flutter). */
class NotificationSettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isEnabled(key: String): Boolean =
        prefs.getBoolean(key, notificationDefault(key))

    fun setEnabled(key: String, enabled: Boolean) {
        prefs.edit().putBoolean(key, enabled).apply()
    }

    /** All five toggles with their current values. */
    fun all(): List<Pair<NotificationToggle, Boolean>> =
        NOTIFICATION_TOGGLES.map { it to isEnabled(it.key) }

    companion object {
        const val PREFS_NAME: String = "vybed_local"
    }
}
