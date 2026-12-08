package com.vybed.app.ui.message

import android.content.SharedPreferences
import com.vybed.app.data.api.BackendApi

/**
 * Push-sync orchestrator — Batch 1c wiring for audit §3.4 rows 63–67.
 *
 * Flutter parity: `background/message_push_service.dart`
 * `MessagePushService.sync` — build gate, auth/connect guards, a
 * `_syncing` dedup flag and a `_registered*` cache, then `getToken`
 * → `registerPushDevice` (android, enabled), plus the
 * `setMessagePushEnabled` server flag.
 *
 * This class is the native equivalent of that orchestrator, with the
 * same two rules:
 * - **Register once, never twice.** A token already registered for
 *   this user is never sent again — the in-memory [registeredToken]
 *   plus the persisted `userId|token` row (when [prefs] is supplied)
 *   are the dedup cache. A new token (FCM rotation) registers once
 *   and replaces the cache.
 * - **Null / error keeps last-known state.** A null response, an
 *   `ok=false` response, or a thrown exception never marks the token
 *   registered, so the next sync retries it. Nothing here ever
 *   throws.
 *
 * No live connection is built here: [api] is supplied by the caller
 * (null = disconnected, every call is a no-op returning false).
 * The FCM token itself arrives via [noteToken] — [MainActivity]
 * hands the token off with `getPushToken`, nothing else.
 */
class MessagePushSync(
    private val api: BackendApi?,
    private val userId: String?,
    private val prefs: SharedPreferences? = null,
) {
    companion object {
        /** Persisted `userId|token` of the last successful registration. */
        const val KEY_PUSH_REGISTERED = "push_registered_token_v1"

        /**
         * Latest FCM token handed off by MainActivity (`getPushToken`).
         * Volatile: written on the FCM callback thread, read on the
         * Message tab's coroutine. Cleared never — the newest token
         * always wins; [sync] dedups against the registered cache.
         */
        @Volatile
        var pendingToken: String? = null
            private set

        /** MainActivity hand-off only: record the current FCM token. */
        fun noteToken(token: String?) {
            if (!token.isNullOrBlank()) pendingToken = token
        }

        /** Test hook: forget the handed-off token. */
        fun clearPendingToken() {
            pendingToken = null
        }
    }

    private val lock = Any()

    /** Token already registered for this user (in-memory dedup cache). */
    private var registeredToken: String? = run {
        val saved = prefs?.getString(KEY_PUSH_REGISTERED, null) ?: return@run null
        val me = userId?.trim().orEmpty()
        if (me.isEmpty()) return@run null
        // Stored as "userId|token"; a row for another user is not mine.
        saved.substringAfter("|", "").takeIf { saved.startsWith("$me|") && it.isNotBlank() }
    }

    /** True while a registration request is in flight (Flutter `_syncing`). */
    private var syncing: Boolean = false

    /**
     * Registers [token] with the server (once per token per user).
     * Returns true when the token is registered — either just now or
     * already (dedup hit). Returns false when disconnected, when the
     * token/user is blank, when another sync is in flight, or when
     * the server did not confirm (`ok=false` / null / throw): the
     * token stays unregistered and the next sync retries it.
     */
    suspend fun sync(token: String?, enabled: Boolean = true): Boolean {
        val cleanToken = token?.trim().orEmpty()
        val me = userId?.trim().orEmpty()
        val client = api
        if (client == null || me.isEmpty() || cleanToken.isEmpty()) return false
        synchronized(lock) {
            if (cleanToken == registeredToken) return true
            if (syncing) return false
            syncing = true
        }
        try {
            val response = runCatching {
                client.registerPushDevice(me, cleanToken, enabled)
            }.getOrNull()
            if (response?.ok == true) {
                synchronized(lock) { registeredToken = cleanToken }
                prefs?.edit()?.putString(KEY_PUSH_REGISTERED, "$me|$cleanToken")?.apply()
                return true
            }
            return false
        } finally {
            synchronized(lock) { syncing = false }
        }
    }

    /**
     * Server-side message-push on/off (`POST /api/push/preferences`).
     * Returns true only when the server confirms (`ok=true`).
     * Disconnected, null, `ok=false` or thrown → false, no state kept.
     */
    suspend fun setMessagePushEnabled(enabled: Boolean): Boolean {
        val me = userId?.trim().orEmpty()
        val client = api
        if (client == null || me.isEmpty()) return false
        val response = runCatching {
            client.setMessagePushEnabled(me, enabled)
        }.getOrNull()
        return response?.ok == true
    }
}
