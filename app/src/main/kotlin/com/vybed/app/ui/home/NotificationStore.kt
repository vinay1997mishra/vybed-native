package com.vybed.app.ui.home

import android.content.Context
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.splitTopLevelObjects
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Home notifications — notification panel, Part A (LOCAL ONLY, no backend,
 * no network, no FCM changes).
 *
 * Flutter parity (`home_shell.dart` `_showHomeNotifications`, line 1503):
 * a modal bottom sheet listing `state.messages` — mail icon, name,
 * preview (max 2 lines), unread badge — tap a row closes the sheet and
 * opens the Message tab. The Flutter list comes from the server inbox;
 * here the rows are LOCAL: system/official notices + DM events seeded
 * from the same placeholder names the local [MessageStore] seeds
 * (Aarav / Meera / Kabir), so the panel never shows invented people.
 * The real server inbox replaces the seed with the backend, later.
 *
 * Same store pattern as [VisitorStore] / [BlocklistStore]: one JSON
 * document in SharedPreferences "vybed_local" (key [KEY_NOTIFICATIONS]),
 * pure list ops ([parseNotifications], [serializeNotifications],
 * [markNotificationRead], [markAllNotificationsRead],
 * [unreadNotificationCount], [addNotification]) that are JVM-testable —
 * the [NotificationStore] class only wraps them around prefs. JSON goes
 * through the shared [com.vybed.app.data] helpers (hand-written pure
 * Kotlin — `org.json` is a stub in unit tests).
 *
 * Mr. Wrong's rule (2026-12-06): notification rows stay small, few
 * words — previews are one short line each, rows are compact.
 */

/** The Flutter cap pattern (visitors show the last 50): keep the last 50. */
const val MAX_NOTIFICATIONS: Int = 50

/** A notification row: system/official notice or a DM event. */
enum class NotificationKind {
    SYSTEM,
    DM,
}

/** One notification. [receivedAtMillis] is epoch millis, newest first. */
data class NotificationItem(
    val id: String,
    val name: String,
    val preview: String,
    val unread: Int = 0,
    val time: String = "Now",
    val kind: NotificationKind = NotificationKind.DM,
    val receivedAtMillis: Long = 0L,
)

/** Parse the stored JSON array into items (newest first). Bad rows are skipped. */
fun parseNotifications(raw: String?): List<NotificationItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val id = jsonStringField(obj, "id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            NotificationItem(
                id = id,
                name = jsonStringField(obj, "name")?.trim().orEmpty().ifEmpty { "VybeD" },
                preview = jsonStringField(obj, "preview")?.trim().orEmpty(),
                unread = jsonLongField(obj, "unread").toInt().coerceAtLeast(0),
                time = jsonStringField(obj, "time")?.trim().orEmpty().ifEmpty { "Now" },
                kind = when (jsonStringField(obj, "kind")?.trim()) {
                    "SYSTEM" -> NotificationKind.SYSTEM
                    else -> NotificationKind.DM
                },
                receivedAtMillis = jsonLongField(obj, "received_at"),
            )
        }.sortedByDescending { it.receivedAtMillis }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Serialize items to the stored JSON array. */
fun serializeNotifications(entries: List<NotificationItem>): String {
    val sb = StringBuilder("[")
    entries.forEachIndexed { index, entry ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"id\":\"").append(jsonEscape(entry.id)).append("\",")
            .append("\"name\":\"").append(jsonEscape(entry.name)).append("\",")
            .append("\"preview\":\"").append(jsonEscape(entry.preview)).append("\",")
            .append("\"unread\":").append(entry.unread.coerceAtLeast(0)).append(",")
            .append("\"time\":\"").append(jsonEscape(entry.time)).append("\",")
            .append("\"kind\":\"").append(entry.kind.name).append("\",")
            .append("\"received_at\":").append(entry.receivedAtMillis)
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Total unread across all rows (the bell badge number). */
fun unreadNotificationCount(items: List<NotificationItem>): Int =
    items.sumOf { it.unread.coerceAtLeast(0) }

/** Mark one row read (unread -> 0). Unknown id: list unchanged. */
fun markNotificationRead(items: List<NotificationItem>, id: String): List<NotificationItem> =
    items.map { if (it.id == id && it.unread > 0) it.copy(unread = 0) else it }

/** Mark every row read. */
fun markAllNotificationsRead(items: List<NotificationItem>): List<NotificationItem> =
    items.map { if (it.unread > 0) it.copy(unread = 0) else it }

/**
 * Add a notification: it goes to the top (newest), an existing row with
 * the same id is replaced (not duplicated), and the list is capped at
 * [MAX_NOTIFICATIONS].
 */
fun addNotification(
    items: List<NotificationItem>,
    item: NotificationItem,
): List<NotificationItem> =
    (listOf(item) + items.filter { it.id != item.id })
        .sortedByDescending { it.receivedAtMillis }
        .take(MAX_NOTIFICATIONS)

/**
 * LOCAL PLACEHOLDER — backend later: first-run seed. One official
 * notice + three DM events, same names/previews/unread counts as the
 * local message inbox seed, newest first.
 */
fun seedNotifications(nowMillis: Long = System.currentTimeMillis()): List<NotificationItem> =
    listOf(
        NotificationItem(
            id = "notif_dm_aarav",
            name = "Aarav",
            preview = "Room me aa jao, singing chal rahi hai!",
            unread = 2,
            time = "18:42",
            kind = NotificationKind.DM,
            receivedAtMillis = nowMillis,
        ),
        NotificationItem(
            id = "notif_dm_kabir",
            name = "Kabir",
            preview = "Late night baatein, 11 baje",
            unread = 3,
            time = "Yesterday",
            kind = NotificationKind.DM,
            receivedAtMillis = nowMillis - 5 * 60_000L,
        ),
        NotificationItem(
            id = "notif_dm_meera",
            name = "Meera",
            preview = "Kal wali shayari bahut acchi thi",
            unread = 1,
            time = "17:15",
            kind = NotificationKind.DM,
            receivedAtMillis = nowMillis - 30 * 60_000L,
        ),
        NotificationItem(
            id = "notif_official_welcome",
            name = "VybeD Official",
            preview = "Welcome to the VybeD Family",
            unread = 1,
            time = "Today",
            kind = NotificationKind.SYSTEM,
            receivedAtMillis = nowMillis - 60 * 60_000L,
        ),
    )

/**
 * Prefs-backed notification list. Same pattern as [MessageStore]:
 * plain constructor, one instance per composition (`remember` in
 * [HomeShell]) — NOT a process singleton, so a fresh prefs file
 * (fresh install, cleared data, UI tests) always seeds fresh.
 * Every mutation saves immediately and updates the flow.
 */
class NotificationStore(context: Context) {
    companion object {
        private const val KEY_NOTIFICATIONS = "notifications_v1"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)

    private val _notifications = MutableStateFlow(load())
    /** Notification rows, newest first. */
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    init {
        // First run: persist the seed. This lives in `init`, NOT in
        // `load()` — `load()` runs as the argument of the `_notifications`
        // initializer above, so `_notifications` is still null there and
        // a `save()` call from inside `load()` would NPE on first run.
        if (prefs.getString(KEY_NOTIFICATIONS, null) == null) {
            prefs.edit()
                .putString(KEY_NOTIFICATIONS, serializeNotifications(_notifications.value))
                .apply()
        }
    }

    private fun load(): List<NotificationItem> {
        val raw = prefs.getString(KEY_NOTIFICATIONS, null)
        val saved = parseNotifications(raw)
        if (raw != null) return saved // Stored (even if empty): stay as stored, do NOT reseed.
        return seedNotifications()
    }

    private fun save(items: List<NotificationItem>) {
        prefs.edit().putString(KEY_NOTIFICATIONS, serializeNotifications(items)).apply()
        _notifications.value = items
    }

    /** Total unread across all rows (the bell badge number). */
    fun unreadCount(): Int = unreadNotificationCount(_notifications.value)

    /** Tapping a row marks it read — the badge clears for that row. */
    fun markRead(id: String) {
        save(markNotificationRead(_notifications.value, id))
    }

    /** Marks every row read. */
    fun markAllRead() {
        save(markAllNotificationsRead(_notifications.value))
    }

    /** Adds a notification (see [addNotification]). No-op for a blank id. */
    fun add(item: NotificationItem) {
        if (item.id.isBlank()) return
        save(addNotification(_notifications.value, item))
    }
}
