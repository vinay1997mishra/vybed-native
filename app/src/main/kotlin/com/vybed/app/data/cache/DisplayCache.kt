package com.vybed.app.data.cache

import android.content.Context
import com.vybed.app.data.AppContext
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Phone display cache (2026-12-12): DP, name, settings and gift
 * media stay on the phone PERMANENTLY — until the user deletes the
 * app. No TTL, no expiry, no auto-clear, no eviction, and logout
 * does not delete anything (it only unbinds access).
 *
 * Coins / diamonds / ID are authoritative on the server only and
 * are NEVER persisted here: the allowlist below strips them (and
 * tokens/secrets) at every level before anything is written. The
 * per-user scope is a one-way hash of the live session key, so no
 * raw ID is stored and another user on the same phone can never
 * see the previous user's cached display data.
 *
 * Storage is app-private internal storage only, so deleting the
 * app removes everything; a re-login then re-fetches from the
 * server and saves permanently again.
 */
object DisplayCacheLogic {
    val FORBIDDEN: Set<String> = setOf(
        "coins", "coin", "diamonds", "diamond", "balance", "wallet",
        "id", "uid", "userId", "user_id", "token", "accessToken",
        "refreshToken", "password", "seed", "secret", "session", "auth",
    )
    val PROFILE_FIELDS: List<String> =
        listOf("displayName", "dpUrl", "dpMediaKey", "frameRef", "bio")
    val ACCOUNT_SETTINGS_FIELDS: List<String> =
        listOf("theme", "language", "notifications", "display")
    val LOCAL_PREFS_FIELDS: List<String> =
        listOf("localVolume", "bannerSeen", "haptics", "reduceMotion")

    /** One-way per-user scope; the raw live key is never stored. */
    fun scopeFor(liveUserKey: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("${AppContext.APP_ID}:$liveUserKey".toByteArray())
            .joinToString("") { "%02x".format(it) }
            .take(32)

    fun keyFor(scope: String, kind: String): String =
        "dc:v1:${AppContext.APP_ID}:$scope:$kind"

    /** Content-addressed media path: same content, same file, once. */
    fun mediaRelativePath(kind: String, scope: String?, contentHash: String, ext: String): String =
        if (kind == "dp") {
            "display-cache/users/${scope ?: error("no live session bound")}/dp/$contentHash.$ext"
        } else {
            "display-cache/gift-media/${AppContext.APP_ID}/$contentHash.$ext"
        }

    fun isForbidden(field: String): Boolean = field in FORBIDDEN
}

class DisplayCache(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences("display-cache", Context.MODE_PRIVATE)
    private val filesDir: File = context.applicationContext.filesDir
    private var scope: String? = null

    /** Bind after session restore/login; the raw key is not kept. */
    fun bindSession(liveUserKey: String) {
        scope = DisplayCacheLogic.scopeFor(liveUserKey)
    }

    /** Logout: data stays on the phone, access is unbound. */
    fun unbindSession() {
        scope = null
    }

    /** Current scope hash for the H5 bridge — never a raw ID. */
    fun scope(): String? = scope

    private fun s(): String = scope ?: error("no live session bound")
    private fun key(kind: String): String = DisplayCacheLogic.keyFor(s(), kind)

    private fun strip(value: Any?): Any? = when (value) {
        is JSONObject -> JSONObject().also { out ->
            value.keys().forEach { k ->
                if (!DisplayCacheLogic.isForbidden(k)) out.put(k, strip(value.opt(k)))
            }
        }
        else -> value
    }

    private fun pick(src: JSONObject?, fields: List<String>): JSONObject =
        JSONObject().also { out ->
            fields.forEach { f ->
                if (src != null && src.has(f) && !DisplayCacheLogic.isForbidden(f)) {
                    out.put(f, strip(src.opt(f)))
                }
            }
        }

    fun read(kind: String): JSONObject? {
        val raw = prefs.getString(key(kind), null) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null // corrupt cache = miss; server fresh overwrites
        }
    }

    private fun write(kind: String, value: JSONObject) {
        prefs.edit().putString(key(kind), (strip(value) as JSONObject).toString()).apply()
    }

    /** Server fresh always wins. updatedAt is info only — never expiry. */
    fun saveFromServer(payload: JSONObject, etag: String? = null): JSONObject {
        val profile = pick(payload, DisplayCacheLogic.PROFILE_FIELDS).apply {
            put("settings", pick(payload.optJSONObject("settings"), DisplayCacheLogic.ACCOUNT_SETTINGS_FIELDS))
            put("etag", etag ?: JSONObject.NULL)
            put("updatedAt", System.currentTimeMillis())
        }
        write("profile", profile)
        return profile
    }

    fun saveLocalPrefs(prefsIn: JSONObject): JSONObject {
        val merged = read("localPrefs") ?: JSONObject()
        val picked = pick(prefsIn, DisplayCacheLogic.LOCAL_PREFS_FIELDS)
        picked.keys().forEach { merged.put(it, picked.opt(it)) }
        write("localPrefs", merged)
        return merged
    }

    /** Offline account-setting change, kept dirty until server ack. */
    fun savePendingSettings(settings: JSONObject) {
        val pending = pick(settings, DisplayCacheLogic.ACCOUNT_SETTINGS_FIELDS).apply {
            put("dirty", true)
        }
        write("pendingSettings", pending)
    }

    /**
     * App open: render cache instantly, then server fresh in the
     * background. Offline/304/failure keeps the cache as final —
     * nothing is ever cleared here.
     */
    suspend fun openAndRevalidate(
        render: (JSONObject, String) -> Unit,
        fetchFresh: suspend (String?) -> Pair<JSONObject?, String?>,
    ) {
        val cached = read("profile")
        if (cached != null) render(cached, "cache")
        try {
            val (payload, etag) = fetchFresh(cached?.optString("etag")?.ifEmpty { null })
            if (payload != null) render(saveFromServer(payload, etag), "server")
        } catch (_: Exception) {
            // Offline: the cached render is final, nothing deleted.
        }
    }

    /**
     * Media is permanent and content-addressed (dedupe): DP per
     * user, gift media per app. A hit never re-downloads; the file
     * is written via a `.part` file + atomic rename so a half file
     * never becomes final.
     */
    fun ensureMedia(kind: String, contentHash: String, ext: String, download: () -> ByteArray): File {
        val rel = DisplayCacheLogic.mediaRelativePath(kind, scope, contentHash, ext)
        val file = File(filesDir, rel)
        if (file.exists()) return file
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".part")
        tmp.writeBytes(download())
        tmp.renameTo(file)
        return file
    }
    // NOTE: expire/evict/clearAll deliberately do not exist.
}
