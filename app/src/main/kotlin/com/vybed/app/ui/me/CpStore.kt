package com.vybed.app.ui.me

import android.content.Context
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
 * Same pattern as [BlocklistStore]: one singleton per process, plain
 * prefs keys in "vybed_local", one StateFlow per piece.
 */
class CpStore(context: Context) {
    companion object {
        private const val KEY_OUTGOING_REQUEST = "cp_outgoing_request"
        private const val KEY_INCOMING_REQUEST = "cp_incoming_request"
        private const val KEY_DISCONNECT_OUTGOING = "cp_disconnect_outgoing"
        private const val KEY_DISCONNECT_INCOMING = "cp_disconnect_incoming"
        private const val KEY_DISCONNECT_REQUESTED_AT = "cp_disconnect_requested_at"
        private const val KEY_HB_PHASE = "cp_hb_phase"
        private const val KEY_HB_MY_CHOICE = "cp_hb_my_choice"
        private const val KEY_HB_PARTNER_CHOICE = "cp_hb_partner_choice"

        private var instance: CpStore? = null

        /** Singleton per process — one source of truth for CP requests. */
        fun get(context: Context): CpStore =
            instance ?: CpStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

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
}
