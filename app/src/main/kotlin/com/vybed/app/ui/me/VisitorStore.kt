package com.vybed.app.ui.me

import android.content.Context
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.splitTopLevelObjects
import com.vybed.app.ui.room.dedupeByUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Visitors — Phase 8 follow-up (Social gaps).
 *
 * Flutter parity (`infra/backend_api.dart`, `GET /api/users/{userId}/visitors`):
 * the last 50 visitors to my profile + a cumulative total count, newest
 * first. The list lives in this local store (SharedPreferences, same
 * "vybed_local" file); [recordVisit] is the hook the profile-view flows
 * and (later) the backend sync call into. Visits from OTHER people can
 * only arrive from the server, so until the backend connects the list
 * shows its empty state — nothing is seeded, nothing is faked.
 *
 * Pure list ops ([parseVisitors], [serializeVisitors], [recordVisitor])
 * are JVM-testable; the [VisitorStore] class only wraps them around prefs.
 * JSON goes through the shared [com.vybed.app.data] helpers (hand-written
 * pure Kotlin — `org.json` is a stub in unit tests).
 */

/** The Flutter cap: only the last 50 visitors are shown. */
const val MAX_VISITORS: Int = 50

/** One profile visit. [visitedAtMillis] is epoch millis, newest first. */
data class VisitorEntry(
    val userId: String,
    val displayName: String,
    val publicId: String,
    val visitedAtMillis: Long,
)

/** Parse the stored JSON array into entries (newest first). Bad rows are skipped. */
fun parseVisitors(raw: String?): List<VisitorEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val id = jsonStringField(obj, "user_id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            VisitorEntry(
                userId = id,
                displayName = jsonStringField(obj, "display_name")?.trim()
                    .orEmpty().ifEmpty { "VybeD User" },
                publicId = jsonStringField(obj, "public_id")?.trim().orEmpty().ifEmpty { id },
                visitedAtMillis = jsonLongField(obj, "visited_at"),
            )
        }.sortedByDescending { it.visitedAtMillis }
            // One visitor, one row: a stale stored list may hold the
            // same user twice — the newest visit wins, nobody is dropped.
            .let { dedupeByUserId(it) { entry -> entry.userId } }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Serialize entries to the stored JSON array. */
fun serializeVisitors(entries: List<VisitorEntry>): String {
    val sb = StringBuilder("[")
    entries.forEachIndexed { index, entry ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(entry.userId)).append("\",")
            .append("\"display_name\":\"").append(jsonEscape(entry.displayName)).append("\",")
            .append("\"public_id\":\"").append(jsonEscape(entry.publicId)).append("\",")
            .append("\"visited_at\":").append(entry.visitedAtMillis)
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/**
 * Record a visit: the visitor moves to the top (refreshing their time when
 * they visited before), the list is capped at [MAX_VISITORS], and the
 * distinct-visitor total grows only for a NEW user id. Returns the new
 * (entries, total) pair.
 */
fun recordVisitor(
    entries: List<VisitorEntry>,
    total: Long,
    entry: VisitorEntry,
): Pair<List<VisitorEntry>, Long> {
    val isNew = entries.none { it.userId == entry.userId }
    val next = (listOf(entry) + entries.filter { it.userId != entry.userId })
        .sortedByDescending { it.visitedAtMillis }
        .take(MAX_VISITORS)
    return next to if (isNew) total + 1 else total
}

/** "5m ago" / "2h ago" / "3d ago" for a visit time (pure, JVM-testable). */
fun timeAgo(visitedAtMillis: Long, nowMillis: Long): String {
    val diff = (nowMillis - visitedAtMillis).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 60 * 24 -> "${minutes / 60}h ago"
        else -> "${minutes / (60 * 24)}d ago"
    }
}

/**
 * Prefs-backed visitors list. Same pattern as [BlocklistStore]: one
 * singleton per process, one StateFlow source of truth.
 */
class VisitorStore(context: Context) {
    companion object {
        private const val KEY_VISITORS = "visitors_v1"
        private const val KEY_VISITORS_TOTAL = "visitors_total_v1"
        private var instance: VisitorStore? = null

        /** Singleton per process — one source of truth for visitors. */
        fun get(context: Context): VisitorStore =
            instance ?: VisitorStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(loadEntries())
    /** Last-50 visitors, newest first. */
    val entries: StateFlow<List<VisitorEntry>> = _entries.asStateFlow()

    private val _total = MutableStateFlow(prefs.getLong(KEY_VISITORS_TOTAL, 0L).coerceAtLeast(0L))
    /** Distinct visitors ever recorded on this phone. */
    val total: StateFlow<Long> = _total.asStateFlow()

    private fun loadEntries(): List<VisitorEntry> =
        parseVisitors(prefs.getString(KEY_VISITORS, null))

    /** Record a visit (see [recordVisitor]). No-op for a blank user id. */
    fun recordVisit(userId: String, displayName: String, publicId: String = userId) {
        if (userId.isBlank()) return
        val (next, nextTotal) = recordVisitor(
            _entries.value,
            _total.value,
            VisitorEntry(
                userId = userId.trim(),
                displayName = displayName.trim().ifEmpty { "VybeD User" },
                publicId = publicId.trim().ifEmpty { userId.trim() },
                visitedAtMillis = System.currentTimeMillis(),
            ),
        )
        _entries.value = next
        _total.value = nextTotal
        prefs.edit()
            .putString(KEY_VISITORS, serializeVisitors(next))
            .putLong(KEY_VISITORS_TOTAL, nextTotal)
            .apply()
    }
}
