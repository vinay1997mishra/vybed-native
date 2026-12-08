package com.vybed.app.ui.me

import android.content.Context
import com.vybed.app.data.api.AddCpMemoryResponse
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CpMemoriesResponse
import com.vybed.app.data.api.CpMemoryRow
import com.vybed.app.data.api.CpRankingResponse
import com.vybed.app.data.api.CpRequestResponse
import com.vybed.app.data.api.CpResponse
import com.vybed.app.data.api.CpState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * CP request / disconnect / heartbeat store — Phase 8 follow-up (Social gaps).
 *
 * Persists the pieces [deriveRelation] and the heartbeat machine need.
 * The partner itself still lives in [MeLocalStore] (cpPartner) — this store
 * only adds what was missing: the outgoing request, the incoming request,
 * the disconnect requests, and the heartbeat round. The partner's side of
 * a request / heartbeat (accept, decline, their choice) arrives from the
 * server after the backend connects; until then the incoming side shows
 * its empty state and the heartbeat waits for the partner.
 *
 * Server wiring (Batch 1d): [CpStore] takes an optional [BackendApi].
 * With none attached (the default) everything below behaves exactly
 * as before — local only. With one attached, the `*OnServer` /
 * `refreshFromServer` methods call the matching `BackendApi` method
 * first and update the local flows from its response; a null / not-ok
 * response keeps the last-known local state — never a crash, never
 * raw JSON on screen. The Context-free [CpRemote] holds the actual
 * calls so the wiring is unit testable without Android; the store is
 * a thin apply wrapper around it. No live connection is made here —
 * the client is only constructed (and passed in) at connect time.
 *
 * Same pattern as [BlocklistStore]: one singleton per process, plain
 * prefs keys in "vybed_local", one StateFlow per piece.
 */
class CpStore(context: Context, api: BackendApi? = null) {
    companion object {
        private const val KEY_OUTGOING_REQUEST = "cp_outgoing_request"
        private const val KEY_INCOMING_REQUEST = "cp_incoming_request"
        private const val KEY_DISCONNECT_OUTGOING = "cp_disconnect_outgoing"
        private const val KEY_DISCONNECT_INCOMING = "cp_disconnect_incoming"
        private const val KEY_DISCONNECT_REQUESTED_AT = "cp_disconnect_requested_at"
        private const val KEY_HB_PHASE = "cp_hb_phase"
        private const val KEY_HB_MY_CHOICE = "cp_hb_my_choice"
        private const val KEY_HB_PARTNER_CHOICE = "cp_hb_partner_choice"
        /** Mirrors AppState.KEY_USER_ID (private there) in the same prefs file. */
        private const val KEY_USER_ID = "user_id"

        private var instance: CpStore? = null

        /** Singleton per process — one source of truth for CP requests. */
        fun get(context: Context, api: BackendApi? = null): CpStore =
            instance?.also { if (api != null) it.attachApi(api) }
                ?: CpStore(context.applicationContext, api).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    /** Server wiring (null api = disconnected = local-only, the default). */
    private val remote = CpRemote(api)

    /** True once a [BackendApi] is attached (connect-time); false = local-only. */
    val hasApi: Boolean get() = remote.isConnected

    /**
     * Attaches a [BackendApi] to the singleton after the fact (the
     * first [get] usually runs before connect-time). A no-op once one
     * is attached — the client is never swapped.
     */
    fun attachApi(api: BackendApi?) {
        remote.attach(api)
    }

    /** The logged-in user id from the shared prefs, or null when logged out. */
    private fun currentUserId(): String? =
        prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }

    private fun name(key: String): String? =
        prefs.getString(key, null)?.trim()?.takeIf { it.isNotEmpty() }

    private val _outgoingRequest = MutableStateFlow(name(KEY_OUTGOING_REQUEST))
    /** Name the local user sent a CP request to (null = none outstanding). */
    val outgoingRequest: StateFlow<String?> = _outgoingRequest.asStateFlow()

    private val _incomingRequest = MutableStateFlow(name(KEY_INCOMING_REQUEST))
    /** Name of the user who sent the local user a CP request (null = none). */
    val incomingRequest: StateFlow<String?> = _incomingRequest.asStateFlow()

    private val _disconnectOutgoing = MutableStateFlow(
        prefs.getBoolean(KEY_DISCONNECT_OUTGOING, false),
    )
    /** True once the local user asked the partner to disconnect. */
    val disconnectOutgoing: StateFlow<Boolean> = _disconnectOutgoing.asStateFlow()

    private val _disconnectIncoming = MutableStateFlow(
        prefs.getBoolean(KEY_DISCONNECT_INCOMING, false),
    )
    /** True once the partner asked the local user to disconnect. */
    val disconnectIncoming: StateFlow<Boolean> = _disconnectIncoming.asStateFlow()

    private val _disconnectRequestedAt = MutableStateFlow(
        prefs.getLong(KEY_DISCONNECT_REQUESTED_AT, 0L),
    )
    /**
     * When the open disconnect ask was made (millis, 0 = none).
     * The ask expires 24 h later ([CP_DISCONNECT_TIMEOUT_MS], Worker
     * `RELATION_DISCONNECT_TIMEOUT_MS`) — see [clearExpiredDisconnectAsk].
     */
    val disconnectRequestedAt: StateFlow<Long> = _disconnectRequestedAt.asStateFlow()

    private val _heartbeat = MutableStateFlow(loadHeartbeat())
    /** The current heartbeat round (IDLE when none is running). */
    val heartbeat: StateFlow<CpHeartbeat> = _heartbeat.asStateFlow()

    private fun loadHeartbeat(): CpHeartbeat {
        val phase = try {
            CpHeartbeatPhase.valueOf(prefs.getString(KEY_HB_PHASE, "IDLE") ?: "IDLE")
        } catch (_: Exception) {
            CpHeartbeatPhase.IDLE
        }
        return CpHeartbeat(
            phase = phase,
            myChoice = prefs.getString(KEY_HB_MY_CHOICE, null).orEmpty(),
            partnerChoice = prefs.getString(KEY_HB_PARTNER_CHOICE, null).orEmpty(),
        )
    }

    private fun saveHeartbeat(heartbeat: CpHeartbeat) {
        prefs.edit()
            .putString(KEY_HB_PHASE, heartbeat.phase.name)
            .putString(KEY_HB_MY_CHOICE, heartbeat.myChoice)
            .putString(KEY_HB_PARTNER_CHOICE, heartbeat.partnerChoice)
            .apply()
        _heartbeat.value = heartbeat
    }

    /** Send a CP request (replaces any outstanding one). Blank = clear. */
    fun setOutgoingRequest(name: String?) {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) prefs.edit().remove(KEY_OUTGOING_REQUEST).apply()
        else prefs.edit().putString(KEY_OUTGOING_REQUEST, clean).apply()
        _outgoingRequest.value = clean
    }

    /** Record an incoming CP request (server sync fills this in later). */
    fun setIncomingRequest(name: String?) {
        val clean = name?.trim()?.takeIf { it.isNotEmpty() }
        if (clean == null) prefs.edit().remove(KEY_INCOMING_REQUEST).apply()
        else prefs.edit().putString(KEY_INCOMING_REQUEST, clean).apply()
        _incomingRequest.value = clean
    }

    /** Ask the partner to disconnect (or withdraw the ask with false). */
    fun setDisconnectOutgoing(requested: Boolean) {
        prefs.edit().putBoolean(KEY_DISCONNECT_OUTGOING, requested).apply()
        _disconnectOutgoing.value = requested
        stampDisconnectAsk()
    }

    /** Record the partner's disconnect ask (server sync fills this in later). */
    fun setDisconnectIncoming(requested: Boolean) {
        prefs.edit().putBoolean(KEY_DISCONNECT_INCOMING, requested).apply()
        _disconnectIncoming.value = requested
        stampDisconnectAsk()
    }

    /**
     * Stamps `disconnect_requested_at` when the first ask opens (a
     * re-ask never refreshes it — the server returns the same state);
     * clears it once no ask is open in either direction.
     */
    private fun stampDisconnectAsk() {
        if (_disconnectOutgoing.value || _disconnectIncoming.value) {
            if (_disconnectRequestedAt.value == 0L) {
                val now = System.currentTimeMillis()
                prefs.edit().putLong(KEY_DISCONNECT_REQUESTED_AT, now).apply()
                _disconnectRequestedAt.value = now
            }
        } else {
            prefs.edit().remove(KEY_DISCONNECT_REQUESTED_AT).apply()
            _disconnectRequestedAt.value = 0L
        }
    }

    /**
     * Clears an open disconnect ask that has timed out (24 h,
     * [disconnectAskExpired]). Returns true when an ask expired and
     * was cleared. Call when the CP screen opens / the ask state is
     * read — the server reports the same ask as `timedOut`.
     */
    fun clearExpiredDisconnectAsk(nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!disconnectAskExpired(_disconnectRequestedAt.value, nowMillis)) return false
        if (!_disconnectOutgoing.value && !_disconnectIncoming.value) return false
        prefs.edit()
            .putBoolean(KEY_DISCONNECT_OUTGOING, false)
            .putBoolean(KEY_DISCONNECT_INCOMING, false)
            .remove(KEY_DISCONNECT_REQUESTED_AT)
            .apply()
        _disconnectOutgoing.value = false
        _disconnectIncoming.value = false
        _disconnectRequestedAt.value = 0L
        return true
    }

    /** The `state` heartbeat read — the current phase, never a transition. */
    fun heartbeatState(): CpHeartbeatPhase = heartbeatState(_heartbeat.value)

    /** Start a heartbeat round (see [startHeartbeat]). */
    fun startHeartbeatRound() = saveHeartbeat(startHeartbeat())

    /** Pick my heartbeat choice (see [chooseHeartbeat]). */
    fun chooseHeartbeatChoice(choice: String) =
        saveHeartbeat(chooseHeartbeat(_heartbeat.value, choice))

    /** Record the partner's heartbeat choice (see [receivePartnerChoice]). */
    fun receiveHeartbeatChoice(choice: String) =
        saveHeartbeat(receivePartnerChoice(_heartbeat.value, choice))

    /** Close the heartbeat round (see [closeHeartbeat]). */
    fun closeHeartbeatRound() = saveHeartbeat(closeHeartbeat())

    // ---- Server wiring (Batch 1d) ----
    //
    // Every method below is a local no-op when no BackendApi is
    // attached (the caller keeps its existing local flow). When
    // connected, the matching BackendApi method runs first and the
    // local flows are updated from its response; a null / not-ok
    // response keeps the last-known local state.

    /**
     * Applies a server [CpState] to this store's flows (requests,
     * disconnect asks, heartbeat). The partner name / ring live in
     * [MeLocalStore] and are applied by the screen from the returned
     * state — see [refreshFromServer].
     */
    private fun applyCpState(cp: CpState, userId: String) {
        val sync = cpLocalSyncFromState(cp, userId) ?: return
        setOutgoingRequest(sync.outgoingRequest)
        setIncomingRequest(sync.incomingRequest)
        // setDisconnectOutgoing/Incoming stamp the ask time when an
        // ask opens; the server timestamp wins here, so write the
        // flags + stamp directly instead.
        prefs.edit()
            .putBoolean(KEY_DISCONNECT_OUTGOING, sync.disconnectOutgoing)
            .putBoolean(KEY_DISCONNECT_INCOMING, sync.disconnectIncoming)
            .apply()
        _disconnectOutgoing.value = sync.disconnectOutgoing
        _disconnectIncoming.value = sync.disconnectIncoming
        if (sync.disconnectRequestedAt > 0L) {
            prefs.edit().putLong(KEY_DISCONNECT_REQUESTED_AT, sync.disconnectRequestedAt).apply()
            _disconnectRequestedAt.value = sync.disconnectRequestedAt
        } else {
            prefs.edit().remove(KEY_DISCONNECT_REQUESTED_AT).apply()
            _disconnectRequestedAt.value = 0L
        }
        saveHeartbeat(sync.heartbeat)
    }

    /**
     * Pulls `GET /api/cp` and applies it to the local flows. Returns
     * the server state for the screen to apply (partner / ring), or
     * null when disconnected / no answer / not ok — local state kept.
     * A valid answer with `cp` null (no CP on the server) also
     * returns null and deliberately does NOT clear a local partner:
     * only an explicit disconnect clears it.
     */
    suspend fun refreshFromServer(): CpState? {
        val userId = currentUserId() ?: return null
        val response = remote.state(userId) ?: return null
        if (!response.ok) return null
        val cp = response.cp ?: return null
        applyCpState(cp, userId)
        return cp
    }

    /**
     * `POST /api/cp/request` — send a CP request. Money call
     * (20,000,000 coins, paid up front, no refund on reject). The
     * screen records the outgoing request by NAME on success; this
     * only makes the server call, so it needs the target's user id.
     * Returns false when disconnected / no answer / not ok.
     * NOTE: the CP picker only has display names today, so the
     * screen cannot call this yet — it stays local until the picker
     * carries real (mutual-follow) user ids.
     */
    suspend fun sendRequestOnServer(targetUserId: String): Boolean {
        val userId = currentUserId() ?: return false
        val response = remote.request(userId, targetUserId) ?: return false
        return response.ok
    }

    /**
     * `POST /api/cp/respond` — accept / decline a pending CP invite.
     * Returns the server response (null when disconnected / no
     * answer / not ok — local state kept). On success the incoming
     * request is cleared and, when a CP came back, the full state is
     * applied; the screen sets the partner from `response.cp`.
     */
    suspend fun respondOnServer(accept: Boolean): CpResponse? {
        val userId = currentUserId() ?: return null
        val response = remote.respond(userId, accept) ?: return null
        if (!response.ok) return null
        setIncomingRequest(null)
        if (response.cp != null) applyCpState(response.cp, userId)
        return response
    }

    /**
     * `POST /api/cp/disconnect/request` — ask the partner to
     * disconnect (they have 24 h). Money call (20,000,000 coins,
     * paid up front, no refund on refuse). Returns the server
     * response (null when disconnected / no answer / not ok).
     */
    suspend fun requestDisconnectOnServer(): CpResponse? {
        val userId = currentUserId() ?: return null
        val response = remote.disconnectRequest(userId) ?: return null
        if (!response.ok) return null
        if (response.cp != null) applyCpState(response.cp, userId)
        return response
    }

    /**
     * `POST /api/cp/disconnect/respond` — accept (the CP ends) or
     * refuse a disconnect ask. Returns the server response (null
     * when disconnected / no answer / not ok). On an accepted ask
     * the disconnect flags are cleared; the screen clears the
     * partner / ring.
     */
    suspend fun respondDisconnectOnServer(accept: Boolean): CpResponse? {
        val userId = currentUserId() ?: return null
        val response = remote.disconnectRespond(userId, accept) ?: return null
        if (!response.ok) return null
        if (response.cp != null) {
            applyCpState(response.cp, userId)
        } else {
            setDisconnectIncoming(false)
            setDisconnectOutgoing(false)
        }
        return response
    }

    /**
     * `POST /api/cp/heartbeat` — one heartbeat step (`start` /
     * `choose` / `close`; `choice` `A` / `B` for `choose`). Returns
     * false when disconnected / no answer / not ok (the local round
     * is kept); on success the local round follows the server state.
     */
    suspend fun heartbeatOnServer(action: String, choice: String? = null): Boolean {
        val userId = currentUserId() ?: return false
        val response = remote.heartbeat(userId, action, choice) ?: return false
        if (!response.ok || response.cp == null) return false
        applyCpState(response.cp, userId)
        return true
    }

    /**
     * `POST /api/cp/ring` — set the CP ring (`ringId` null clears
     * it). Needs an ACTIVE CP and an owned `ring` cosmetic. Returns
     * false when disconnected / no answer / not ok.
     */
    suspend fun setRingOnServer(ringId: String?): Boolean {
        val userId = currentUserId() ?: return false
        val response = remote.setRing(userId, ringId) ?: return false
        if (!response.ok) return false
        if (response.cp != null) applyCpState(response.cp, userId)
        return true
    }

    /**
     * `GET /api/cp/memories` — the server memories (newest first).
     * Returns null when disconnected / no answer / not ok — the
     * screen keeps its local memories then.
     */
    suspend fun memoriesFromServer(): List<CpMemoryRow>? {
        val userId = currentUserId() ?: return null
        val response = remote.memories(userId) ?: return null
        if (!response.ok) return null
        return response.memories
    }

    /**
     * `POST /api/cp/memories` — add a CP memory (max 500 chars; the
     * screen joins title + note into the one server `text` field).
     * Returns false when disconnected / no answer / not ok.
     */
    suspend fun addMemoryOnServer(text: String): Boolean {
        val userId = currentUserId() ?: return false
        val response = remote.addMemory(userId, text) ?: return false
        return response.ok
    }

    /** `GET /api/cp/ranking` — raw response for the ranking screen (no UI yet). */
    suspend fun rankingFromServer(limit: Int = 100): CpRankingResponse? = remote.ranking(limit)
}

// ---------------------------------------------------------------------------
// Server wiring (Batch 1d) — pure mappings + the Context-free [CpRemote].
//
// Rule: a null / not-ok response returns null so the caller keeps its
// last-known local state. Nothing here throws or touches prefs.
// ---------------------------------------------------------------------------

/** The pieces of a server [CpState] this store owns (partner / ring live in MeLocalStore). */
data class CpLocalSync(
    val incomingRequest: String?,
    val outgoingRequest: String?,
    val disconnectOutgoing: Boolean,
    val disconnectIncoming: Boolean,
    val disconnectRequestedAt: Long,
    val heartbeat: CpHeartbeat,
)

/**
 * Maps a server heartbeat state to the local round. The server
 * reports `idle` / `selecting` / `matched` / `failed`; locally the
 * failure phase is [CpHeartbeatPhase.MISMATCHED]. While `selecting`,
 * a viewer choice already made means the round is waiting for the
 * partner (see [CpState.heartbeatChoice]).
 */
fun cpHeartbeatFromState(cp: CpState): CpHeartbeat = when (cp.heartbeatState) {
    "matched" -> CpHeartbeat(
        phase = CpHeartbeatPhase.MATCHED,
        myChoice = cp.heartbeatChoice.orEmpty(),
        partnerChoice = cp.partnerHeartbeatChoice.orEmpty(),
    )
    "failed" -> CpHeartbeat(
        phase = CpHeartbeatPhase.MISMATCHED,
        myChoice = cp.heartbeatChoice.orEmpty(),
        partnerChoice = cp.partnerHeartbeatChoice.orEmpty(),
    )
    "selecting" -> if (cp.heartbeatChoice.isNullOrBlank()) {
        CpHeartbeat(phase = CpHeartbeatPhase.SELECTING)
    } else {
        CpHeartbeat(
            phase = CpHeartbeatPhase.WAITING_PARTNER,
            myChoice = cp.heartbeatChoice,
            partnerChoice = cp.partnerHeartbeatChoice.orEmpty(),
        )
    }
    else -> CpHeartbeat()
}

/**
 * Maps a server [CpState] to the store-owned pieces. Returns null
 * when [cp] is null. A pending invite is incoming when someone else
 * requested it, outgoing when the viewer did. An active CP clears
 * both requests. A disconnect ask is outgoing when the viewer asked,
 * incoming when the partner did; `refused` / `timedOut` / `none`
 * clears both.
 */
fun cpLocalSyncFromState(cp: CpState?, userId: String): CpLocalSync? {
    if (cp == null) return null
    val incoming: String?
    val outgoing: String?
    when (cp.state) {
        "pending" -> if (cp.requestedBy == userId) {
            outgoing = cp.partnerName(userId)
            incoming = null
        } else {
            incoming = cp.partnerName(userId)
            outgoing = null
        }
        else -> {
            incoming = null
            outgoing = null
        }
    }
    val disconnectOutgoing: Boolean
    val disconnectIncoming: Boolean
    val disconnectRequestedAt: Long
    if (cp.disconnectState == "requested") {
        if (cp.disconnectRequestedBy == userId) {
            disconnectOutgoing = true
            disconnectIncoming = false
        } else {
            disconnectOutgoing = false
            disconnectIncoming = true
        }
        disconnectRequestedAt = cp.disconnectRequestedAt
    } else {
        disconnectOutgoing = false
        disconnectIncoming = false
        disconnectRequestedAt = 0L
    }
    return CpLocalSync(
        incomingRequest = incoming,
        outgoingRequest = outgoing,
        disconnectOutgoing = disconnectOutgoing,
        disconnectIncoming = disconnectIncoming,
        disconnectRequestedAt = disconnectRequestedAt,
        heartbeat = cpHeartbeatFromState(cp),
    )
}

/**
 * Context-free CP wiring: every method returns the raw server
 * response (or null when disconnected / no answer), so the wiring
 * is unit-testable without Android. A null [BackendApi]
 * (disconnected) makes no call and returns null. [CpStore] wraps
 * this with the local-flow application.
 */
class CpRemote(private var api: BackendApi?) {

    /** True once a [BackendApi] is attached (connect-time). */
    val isConnected: Boolean get() = api != null

    /** Attaches a [BackendApi] once; a no-op once one is attached. */
    fun attach(api: BackendApi?) {
        if (this.api == null) this.api = api
    }

    /** `GET /api/cp?user_id=` — CP state; `cp` is null when in no CP. */
    suspend fun state(userId: String): CpResponse? = api?.cpState(userId)

    /** `POST /api/cp/request` — send a CP request (money call, 20,000,000 coins). */
    suspend fun request(userId: String, targetUserId: String): CpRequestResponse? =
        api?.cpRequest(userId, targetUserId)

    /** `POST /api/cp/respond` — accept / decline a pending CP invite. */
    suspend fun respond(userId: String, accept: Boolean): CpResponse? =
        api?.cpRespond(userId, accept)

    /** `POST /api/cp/disconnect/request` — ask the partner to disconnect (money call). */
    suspend fun disconnectRequest(userId: String): CpResponse? =
        api?.cpDisconnectRequest(userId)

    /** `POST /api/cp/disconnect/respond` — accept / refuse a disconnect ask. */
    suspend fun disconnectRespond(userId: String, accept: Boolean): CpResponse? =
        api?.cpDisconnectRespond(userId, accept)

    /** `POST /api/cp/heartbeat` — heartbeat game (`start` / `choose` / `close` / `state`). */
    suspend fun heartbeat(userId: String, action: String, choice: String? = null): CpResponse? =
        api?.cpHeartbeat(userId, action, choice)

    /** `POST /api/cp/ring` — set the CP ring (`ringId` null clears it). */
    suspend fun setRing(userId: String, ringId: String?): CpResponse? =
        api?.cpSetRing(userId, ringId)

    /** `GET /api/cp/memories?user_id=` — CP memories (newest first, max 100). */
    suspend fun memories(userId: String): CpMemoriesResponse? = api?.cpMemories(userId)

    /** `POST /api/cp/memories` — add a CP memory (max 500 chars). */
    suspend fun addMemory(userId: String, text: String): AddCpMemoryResponse? =
        api?.addCpMemory(userId, text)

    /** `GET /api/cp/ranking?limit=100` — CP ranking (active CPs, level then intimacy). */
    suspend fun ranking(limit: Int = 100): CpRankingResponse? = api?.cpRanking(limit)
}
