package com.vybed.app.ui.call

import android.content.Context
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.splitTopLevelObjects
import com.vybed.app.data.state.AppState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 1-to-1 direct-call state (Batch 2, §3.3, LOCAL ONLY).
 *
 * Three StateFlow holders, all pure transitions — no backend, no
 * socket, no LiveKit yet, nothing leaves the phone:
 * - [CallStore] — the active/outgoing call behind `DirectCallScreen`
 *   (state machine IDLE → RINGING → CONNECTED → ENDED).
 * - [IncomingCallStore] — the incoming-call dialog holder behind
 *   `IncomingCallDialog` (5 s poll in Flutter, 45 s ring deadline).
 * - [CallSettingsStore] — call settings behind `CallSettingsScreen`
 *   (local SharedPreferences; server sync at connect time).
 *
 * Connect-time wiring (coordinator, NOT this file): register a
 * `LivePolls.CALL` (2 s) fetch that calls `BackendApi.directCallStatus`
 * and feeds the result into [CallStore.onServerState]; call
 * `BackendApi.startDirectCall` / `respondDirectCall` / `endDirectCall`
 * around [CallStore.startOutgoing] / [IncomingCallStore.accept] /
 * [IncomingCallStore.decline] / [CallStore.endCall]; join the LiveKit
 * `call-<id>` room (token `POST /api/livekit/token` se) and call
 * [CallStore.markVoiceJoined] / [CallStore.markVoiceFailed]. Until
 * then every transition here runs on local state only.
 */

// ---------------------------------------------------------------------------
// Active / outgoing call
// ---------------------------------------------------------------------------

/**
 * Backs `DirectCallScreen`. Mirrors the Flutter `_DirectCallScreenState`
 * fields (`direct_call_screen.dart:31-37`): `callState`, `statusText`
 * (see [callStatusText]), `micMuted`, `speakerphoneOn`, `ending`,
 * `joining`, plus the local call timer and the close request.
 */
class CallStore {

    private val _state = MutableStateFlow(DirectCallUiState())
    /** Current call UI state. */
    val state: StateFlow<DirectCallUiState> = _state.asStateFlow()

    /**
     * Start an outgoing call (or resume into an accepted one).
     * [initialState] is the server state string (`ringing` / `active`,
     * cf. `DirectCallScreen(initialState)`): `active` starts CONNECTED
     * + joining, like Flutter's `initState` (`:39-46`).
     */
    fun startOutgoing(
        callId: String,
        peerName: String,
        peerAvatarUrl: String? = null,
        initialState: String = "ringing",
        micMuted: Boolean = false,
        speakerphoneOn: Boolean = true,
    ) {
        val phase = serverStateToPhase(initialState)
        _state.value = DirectCallUiState(
            callId = callId,
            peerName = peerName,
            peerAvatarUrl = peerAvatarUrl,
            phase = phase,
            micMuted = micMuted,
            speakerphoneOn = speakerphoneOn,
            joining = phase == CallPhase.CONNECTED,
        )
    }

    /**
     * Apply one 2 s status-poll result — the local half of Flutter's
     * `_refreshStatus` (`direct_call_screen.dart:52-83`): ignored
     * while ending; terminal states end the call and request the
     * 700 ms delayed close (`_closeSoon`); `active` while ringing
     * moves to CONNECTED + joining (voice joins at connect time).
     */
    fun onServerState(serverState: String) {
        val current = _state.value
        if (current.ending || current.phase == CallPhase.ENDED) return
        val phase = serverStateToPhase(serverState)
        val reason = serverStateToEndReason(serverState)
        _state.value = when {
            reason != null -> current.copy(
                phase = CallPhase.ENDED,
                endReason = reason,
                closeAfterMillis = CLOSE_SOON_DELAY_MILLIS,
            )
            phase == CallPhase.CONNECTED && current.phase != CallPhase.CONNECTED ->
                current.copy(phase = CallPhase.CONNECTED, joining = true)
            else -> current.copy(phase = phase)
        }
    }

    /** Voice join succeeded — "Connecting…" becomes "Connected". */
    fun markVoiceJoined() {
        val current = _state.value
        if (current.phase == CallPhase.CONNECTED) {
            _state.value = current.copy(joining = false, voiceError = null)
        }
    }

    /** Voice join failed — Flutter `_joinVoice` catch texts (`:87-126`). */
    fun markVoiceFailed(unavailable: Boolean = false) {
        val current = _state.value
        if (current.phase == CallPhase.ENDED) return
        _state.value = current.copy(
            joining = false,
            voiceError = if (unavailable) {
                "Voice connection unavailable"
            } else {
                "Voice connection failed"
            },
        )
    }

    /** Mic toggle — gated exactly like the Flutter button (`:129,231`). */
    fun toggleMic() {
        val current = _state.value
        if (!canToggleMic(current)) return
        _state.value = current.copy(micMuted = !current.micMuted)
    }

    /** Speaker toggle — gated exactly like the Flutter button (`:139,241`). */
    fun toggleSpeaker() {
        val current = _state.value
        if (!canToggleSpeaker(current)) return
        _state.value = current.copy(speakerphoneOn = !current.speakerphoneOn)
    }

    /** One call-timer second (UI ticks while CONNECTED and joined). */
    fun tickSecond() {
        val current = _state.value
        if (current.phase == CallPhase.CONNECTED && !current.joining) {
            _state.value = current.copy(elapsedSeconds = current.elapsedSeconds + 1)
        }
    }

    /**
     * End the call — Flutter `_endCall` (`:149-165`): idempotent,
     * ends locally no matter what the server says, requests an
     * immediate pop (`closeAfterMillis = 0`). The server
     * `endDirectCall` call itself is best-effort at connect time.
     */
    fun endCall() {
        val current = _state.value
        if (current.ending) return
        _state.value = current.copy(
            ending = true,
            phase = CallPhase.ENDED,
            endReason = current.endReason ?: CallEndReason.ENDED,
            closeAfterMillis = 0L,
        )
    }

    /** Back to IDLE (screen dismissed, store reused). */
    fun reset() {
        _state.value = DirectCallUiState()
    }
}

// ---------------------------------------------------------------------------
// Incoming call
// ---------------------------------------------------------------------------

/** Incoming-call dialog state: the ringing call, if one is open. */
data class IncomingCallUiState(
    val call: IncomingCall? = null,
    val open: Boolean = false,
)

/**
 * Backs `IncomingCallDialog`. Mirrors Flutter's `messages_screen.dart`
 * `_checkIncomingCall` (`:122-210`): one dialog at a time
 * (`incomingCallOpen` guard), ringtone while waiting, 45 s ring
 * deadline auto-refuse, accept pushes `DirectCallScreen`.
 *
 * The 5 s poll itself is NOT started here — the coordinator registers
 * a `LivePolls.INBOX` (5 s) fetch at connect time that calls
 * `BackendApi.incomingDirectCall` and feeds the row into
 * [showIncoming]; [expire] is the local deadline check the dialog's
 * timer drives.
 */
class IncomingCallStore {

    private val _state = MutableStateFlow(IncomingCallUiState())
    /** Current incoming-call dialog state. */
    val state: StateFlow<IncomingCallUiState> = _state.asStateFlow()

    /**
     * Show the dialog for [call]. Returns false (and ignores the call)
     * when a dialog is already open — Flutter's `incomingCallOpen`
     * guard (`:122-129`).
     */
    fun showIncoming(call: IncomingCall): Boolean {
        if (_state.value.open) return false
        _state.value = IncomingCallUiState(call = call, open = true)
        return true
    }

    /** Accept: closes the dialog, returns the call to answer. */
    fun accept(): IncomingCall? {
        val call = _state.value.call
        _state.value = IncomingCallUiState()
        return call
    }

    /** Refuse: closes the dialog, returns the call to refuse. */
    fun decline(): IncomingCall? {
        val call = _state.value.call
        _state.value = IncomingCallUiState()
        return call
    }

    /**
     * Ring-deadline check: when the 45 s window has elapsed, the dialog
     * auto-refuses (Flutter's `ringTimer`, `:165-173`) — closes and
     * returns the call so the coordinator can respond `accept = false`.
     * Returns null when nothing expired.
     */
    fun expire(nowMillis: Long): IncomingCall? {
        val current = _state.value
        val call = current.call ?: return null
        if (!current.open || !isRingExpired(call.createdAtMillis, nowMillis)) return null
        _state.value = IncomingCallUiState()
        return call
    }

    /** Close without an answer (dialog dismissed / screen disposed). */
    fun dismiss() {
        _state.value = IncomingCallUiState()
    }

    /** Remaining ring time for the open dialog (clamped 5 s..45 s). */
    fun remainingMillis(nowMillis: Long): Long {
        val call = _state.value.call ?: return 0L
        return remainingRingMillis(call.createdAtMillis, nowMillis)
    }
}

// ---------------------------------------------------------------------------
// Call settings (local prefs)
// ---------------------------------------------------------------------------

/** Muted-callers JSON key in the local prefs file. */
private const val KEY_MUTED_USERS = "dvx.call.muted_users"

/** Parse the stored muted-callers JSON array (bad rows skipped). Pure. */
fun parseMutedCallUsers(raw: String?): List<MutedCallUser> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val id = jsonStringField(obj, "id")?.trim().orEmpty()
            if (id.isEmpty()) return@mapNotNull null
            MutedCallUser(
                id = id,
                displayName = jsonStringField(obj, "name")?.trim().orEmpty().ifEmpty { "User" },
                publicId = jsonStringField(obj, "public_id")?.trim().orEmpty(),
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Serialize the muted-callers list to a JSON array. Pure. */
fun serializeMutedCallUsers(users: List<MutedCallUser>): String = buildString {
    append('[')
    users.forEachIndexed { index, user ->
        if (index > 0) append(',')
        append("{\"id\":\"").append(jsonEscape(user.id)).append('"')
        append(",\"name\":\"").append(jsonEscape(user.displayName)).append('"')
        append(",\"public_id\":\"").append(jsonEscape(user.publicId)).append("\"}")
    }
    append(']')
}

/**
 * Backs `CallSettingsScreen` — local SharedPreferences mirror of the
 * Flutter `CallSettingsScreen` (`screens/call_settings_screen.dart`):
 * mute-all, muted users + unmute, ringtone picker with preview.
 *
 * Storage: the native local file (`vybed_local`, same as
 * [NotificationStore] / `MessageStore`). The ringtone id is ALSO
 * mirrored into the Flutter prefs file (`FlutterSharedPreferences`,
 * key `flutter.dvx.call.ringtone`) — exactly what Flutter's
 * `refreshCallSettings` / `setCallRingtone` write (`app_state.dart:234,853,873`)
 * — so the byte-identical `VybeDMessagingService` keeps ringing the
 * selected tone on the FCM call channel while the app is closed.
 *
 * At connect time the coordinator syncs these values with
 * `BackendApi.callMuteSettings` / `setCallMuteSettings` /
 * `mutedCallUsers` / `unmuteCallUser`; until then everything is local.
 */
class CallSettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
    private val flutterPrefs = context.applicationContext
        .getSharedPreferences("FlutterSharedPreferences", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    /** Current call settings. */
    val state: StateFlow<CallSettings> = _state.asStateFlow()

    private fun load(): CallSettings = CallSettings(
        muteAll = prefs.getBoolean("dvx.call.mute_all", false),
        ringtoneId = callRingtoneForId(
            prefs.getString("dvx.call.ringtone", DEFAULT_CALL_RINGTONE_ID)
                ?: DEFAULT_CALL_RINGTONE_ID,
        ).id,
        speakerphoneDefault = prefs.getBoolean("dvx.call.speaker_default", true),
        micMutedDefault = prefs.getBoolean("dvx.call.mic_muted_default", false),
        callNotificationsEnabled = prefs.getBoolean("dvx.call.notifications_enabled", true),
        mutedUsers = parseMutedCallUsers(prefs.getString(KEY_MUTED_USERS, null)),
    )

    /** Mute-all switch (`call_settings_screen.dart:51-64`). */
    fun setMuteAll(value: Boolean) {
        prefs.edit().putBoolean("dvx.call.mute_all", value).apply()
        _state.value = _state.value.copy(muteAll = value)
    }

    /** Ringtone pick (`:65-77`): resolves unknown ids to `classic`. */
    fun setRingtoneId(id: String) {
        val resolved = callRingtoneForId(id).id
        prefs.edit().putString("dvx.call.ringtone", resolved).apply()
        flutterPrefs.edit().putString("flutter.dvx.call.ringtone", resolved).apply()
        _state.value = _state.value.copy(ringtoneId = resolved)
    }

    /** Speaker default (native-local addition; Flutter hard-codes on). */
    fun setSpeakerphoneDefault(value: Boolean) {
        prefs.edit().putBoolean("dvx.call.speaker_default", value).apply()
        _state.value = _state.value.copy(speakerphoneDefault = value)
    }

    /** Mic default (native-local addition; Flutter hard-codes unmuted). */
    fun setMicMutedDefault(value: Boolean) {
        prefs.edit().putBoolean("dvx.call.mic_muted_default", value).apply()
        _state.value = _state.value.copy(micMutedDefault = value)
    }

    /** Call-notifications toggle (native-local addition). */
    fun setCallNotificationsEnabled(value: Boolean) {
        prefs.edit().putBoolean("dvx.call.notifications_enabled", value).apply()
        _state.value = _state.value.copy(callNotificationsEnabled = value)
    }

    /** Mute calls from [user] (per-peer mute, `conversation_screen.dart:654`). */
    fun muteUser(user: MutedCallUser) {
        val updated = muteCallUser(_state.value.mutedUsers, user)
        prefs.edit().putString(KEY_MUTED_USERS, serializeMutedCallUsers(updated)).apply()
        _state.value = _state.value.copy(mutedUsers = updated)
    }

    /** Unmute calls from [userId] (`call_settings_screen.dart:78-91`). */
    fun unmuteUser(userId: String) {
        val updated = unmuteCallUser(_state.value.mutedUsers, userId)
        prefs.edit().putString(KEY_MUTED_USERS, serializeMutedCallUsers(updated)).apply()
        _state.value = _state.value.copy(mutedUsers = updated)
    }
}
