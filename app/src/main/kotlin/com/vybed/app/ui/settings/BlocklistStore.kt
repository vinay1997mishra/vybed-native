package com.vybed.app.ui.settings

import android.content.Context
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
 * them around prefs. The JSON read/write below is hand-written pure
 * Kotlin on purpose: `org.json` lives in android.jar, whose classes are
 * stubs in JVM unit tests (they throw at runtime there) — a hand parser
 * keeps these pure functions honestly testable.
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

/** Escape one JSON string value (quotes, backslash, control chars). */
internal fun jsonEscape(value: String): String = buildString {
    for (c in value) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
    }
}

/** Unescape one JSON string value (the reverse of [jsonEscape]). */
internal fun jsonUnescape(value: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '\\' && i + 1 < value.length) {
            when (value[i + 1]) {
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> {
                    val hex = value.substring((i + 2).coerceAtMost(value.length), (i + 6).coerceAtMost(value.length))
                    out.append(hex.toIntOrNull(16)?.toChar() ?: '?')
                    i += 4
                }
                else -> out.append(value[i + 1])
            }
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

/** Split a JSON array's top-level `{...}` objects (string-aware, no nesting). */
internal fun splitTopLevelObjects(json: String): List<String> {
    val out = mutableListOf<String>()
    var depth = 0
    var start = -1
    var inString = false
    var escaped = false
    for (i in json.indices) {
        val c = json[i]
        if (inString) {
            if (escaped) escaped = false
            else if (c == '\\') escaped = true
            else if (c == '"') inString = false
            continue
        }
        when (c) {
            '"' -> inString = true
            '{' -> {
                if (depth == 0) start = i
                depth++
            }
            '}' -> {
                depth--
                if (depth == 0 && start >= 0) {
                    out += json.substring(start, i + 1)
                    start = -1
                }
            }
        }
    }
    return out
}

/** One `"key": "string value"` field from a flat JSON object, or null. */
internal fun jsonStringField(obj: String, key: String): String? {
    val match = Regex(
        "\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"",
    ).find(obj) ?: return null
    return jsonUnescape(match.groupValues[1])
}

/** One `"key": 123` field from a flat JSON object, or 0. */
internal fun jsonLongField(obj: String, key: String): Long =
    Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(-?\\d+)")
        .find(obj)?.groupValues?.get(1)?.toLongOrNull() ?: 0L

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
