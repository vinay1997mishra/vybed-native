package com.vybed.app.ui.settings

import android.content.Context
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.splitTopLevelObjects
import com.vybed.app.ui.room.dedupeByUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Blocklist — Phase 8 follow-up (Settings gaps).
 *
 * Flutter parity (`screens/settings_function_screens.dart`, BlocklistScreen):
 * a list of blocked users (avatar, display name, public ID) with an
 * Unblock button per row; tapping a row opens that user's profile.
 * The Flutter list comes from `backend.blockedUsers` — here the store is
 * local (SharedPreferences, same "vybed_local" file as [GiftFavorites]):
 * blocking happens from the room admin sheet, unblocking happens here.
 * Server sync of the list is backend later.
 *
 * Pure list ops ([parseBlocklist], [serializeBlocklist], [blockEntry],
 * [unblockEntry]) are JVM-testable; the [BlocklistStore] class only wraps
 * them around prefs. JSON goes through the shared [com.vybed.app.data]
 * helpers (hand-written pure Kotlin — `org.json` is a stub in unit tests).
 */

/** One blocked user. [blockedAtMillis] is epoch millis, newest first. */
data class BlockedUser(
    val userId: String,
    val displayName: String,
    val publicId: String,
    val blockedAtMillis: Long,
)

/** Parse the stored JSON array into entries (newest first). Bad rows are skipped. */
fun parseBlocklist(raw: String?): List<BlockedUser> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val id = jsonStringField(obj, "user_id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            BlockedUser(
                userId = id,
                displayName = jsonStringField(obj, "display_name")?.trim()
                    .orEmpty().ifEmpty { "VybeD User" },
                publicId = jsonStringField(obj, "public_id")?.trim().orEmpty().ifEmpty { id },
                blockedAtMillis = jsonLongField(obj, "blocked_at"),
            )
        }.sortedByDescending { it.blockedAtMillis }
            // One user, one row: a stale stored list may hold the same
            // user twice — the newest block wins, nobody is dropped.
            .let { dedupeByUserId(it) { entry -> entry.userId } }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Serialize entries to the stored JSON array. */
fun serializeBlocklist(entries: List<BlockedUser>): String {
    val sb = StringBuilder("[")
    entries.forEachIndexed { index, entry ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"user_id\":\"").append(jsonEscape(entry.userId)).append("\",")
            .append("\"display_name\":\"").append(jsonEscape(entry.displayName)).append("\",")
            .append("\"public_id\":\"").append(jsonEscape(entry.publicId)).append("\",")
            .append("\"blocked_at\":").append(entry.blockedAtMillis)
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/**
 * Add [entry] to [entries] (newest first). Blocking an already-blocked
 * user refreshes its timestamp instead of duplicating it.
 */
fun blockEntry(entries: List<BlockedUser>, entry: BlockedUser): List<BlockedUser> {
    val without = entries.filter { it.userId != entry.userId }
    return (listOf(entry) + without).sortedByDescending { it.blockedAtMillis }
}

/** Remove [userId] from [entries]. */
fun unblockEntry(entries: List<BlockedUser>, userId: String): List<BlockedUser> =
    entries.filter { it.userId != userId }

/**
 * Prefs-backed blocklist. Same pattern as [GiftFavorites]: one singleton
 * per process, one StateFlow source of truth, JSON in "vybed_local".
 */
class BlocklistStore(context: Context) {
    companion object {
        private const val KEY_BLOCKLIST = "blocklist_v1"
        private var instance: BlocklistStore? = null

        /** Singleton per process — one source of truth for the blocklist. */
        fun get(context: Context): BlocklistStore =
            instance ?: BlocklistStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(loadEntries())
    /** Blocked users, newest first. */
    val entries: StateFlow<List<BlockedUser>> = _entries.asStateFlow()

    private fun loadEntries(): List<BlockedUser> =
        parseBlocklist(prefs.getString(KEY_BLOCKLIST, null))

    private fun save(entries: List<BlockedUser>) {
        prefs.edit().putString(KEY_BLOCKLIST, serializeBlocklist(entries)).apply()
    }

    /** Block a user (refreshes the timestamp when already blocked). */
    fun block(userId: String, displayName: String, publicId: String = userId) {
        if (userId.isBlank()) return
        val next = blockEntry(
            _entries.value,
            BlockedUser(
                userId = userId.trim(),
                displayName = displayName.trim().ifEmpty { "VybeD User" },
                publicId = publicId.trim().ifEmpty { userId.trim() },
                blockedAtMillis = System.currentTimeMillis(),
            ),
        )
        _entries.value = next
        save(next)
    }

    /** Unblock a user. No-op when not blocked. */
    fun unblock(userId: String) {
        val next = unblockEntry(_entries.value, userId)
        if (next.size == _entries.value.size) return
        _entries.value = next
        save(next)
    }

    fun isBlocked(userId: String): Boolean =
        _entries.value.any { it.userId == userId }
}
