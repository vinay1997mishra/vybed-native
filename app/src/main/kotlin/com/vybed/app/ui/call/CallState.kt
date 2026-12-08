package com.vybed.app.ui.call

/**
 * 1-to-1 direct calls — pure state model (Batch 2, §3.3, local only).
 *
 * Flutter parity, verified from the Dart sources (read-only):
 * - `screens/direct_call_screen.dart` — `DirectCallScreen` widget,
 *   2 s `pollTimer`, `_refreshStatus` state→text map, `_joinVoice`
 *   (`call-<id>` channel), `_toggleMic` / `_toggleSpeaker`,
 *   `_endCall` (best-effort end + leave + pop), `_closeSoon`
 *   (leave + 700 ms delay + pop on declined/missed/ended),
 *   `PopScope(canPop: false)` + back→`_endCall`, glow avatar +
 *   peer name + status + mic/speaker/end buttons.
 * - `screens/messages_screen.dart:45,112,122-210` — 5 s incoming-call
 *   poll (foreground only), incoming-call dialog Accept/Refuse,
 *   45 s ring deadline (auto-refuse, remaining clamped 5 s..45 s),
 *   ringtone starts while the dialog waits.
 * - `screens/conversation_screen.dart:615,654` — `_startCall` guards
 *   + error map (`friends_required` / `call_muted` / `user_busy`),
 *   `_toggleMuteCalls` popup menu.
 * - `screens/call_settings_screen.dart` — mute-all switch, muted
 *   users list + unmute, ringtone picker with preview.
 * - `call/call_ringtone.dart` — 4 tones, default `classic`.
 *
 * LOCAL ONLY: no live calls, no live token/socket, no real LiveKit
 * voice yet (Phase 4 session plumbing ke baad judti hai). The state
 * machine below is the exact shape the connect
 * step drives: at connect time the coordinator registers a
 * [com.vybed.app.data.live.LivePolls.CALL] (2 s) fetch that calls
 * `BackendApi.directCallStatus` and feeds the result into
 * [CallStore.onServerState]; `_joinVoice` / `respondDirectCall` /
 * `endDirectCall` are called from the same place. Until then the
 * machine runs on local transitions only (start → ringing →
 * connected → ended), mic/speaker/end all work on local state, and
 * nothing leaves the phone.
 *
 * Every function in this file is pure Kotlin (no Android imports)
 * and is covered by `CallStateTest`.
 */

/** 2 s status poll — `direct_call_screen.dart:39`, `LivePolls.CALL(2)`. */
const val CALL_STATUS_POLL_SECONDS: Long = 2L

/** 5 s incoming-call poll — `messages_screen.dart:45-51`. */
const val INCOMING_CALL_POLL_SECONDS: Long = 5L

/** Ring deadline — `messages_screen.dart:165-173` (45 s from created_at). */
const val RING_DEADLINE_MILLIS: Long = 45_000L

/** Ring-deadline clamp floor — a late poll still gets at least 5 s. */
const val RING_DEADLINE_MIN_MILLIS: Long = 5_000L

/** Terminal-state auto-close delay — `direct_call_screen.dart:168`. */
const val CLOSE_SOON_DELAY_MILLIS: Long = 700L

/** Local-only call phases (task spec): IDLE → RINGING → CONNECTED → ENDED. */
enum class CallPhase {
    IDLE,
    RINGING,
    CONNECTED,
    ENDED,
}

/** Why a call ended (server terminal states, `direct_call_screen.dart:52`). */
enum class CallEndReason {
    DECLINED,
    MISSED,
    ENDED,
}

/**
 * One incoming ringing call (the `incomingDirectCall` row, local copy).
 * [createdAtMillis] is the server `created_at` epoch millis — the 45 s
 * ring deadline counts from here, so a late poll does not overrun it.
 */
data class IncomingCall(
    val callId: String,
    val callerName: String,
    val callerAvatarUrl: String? = null,
    val createdAtMillis: Long = 0L,
)

/** Full UI state of one active/outgoing 1-to-1 call. */
data class DirectCallUiState(
    val callId: String = "",
    val peerName: String = "",
    val peerAvatarUrl: String? = null,
    val phase: CallPhase = CallPhase.IDLE,
    val endReason: CallEndReason? = null,
    val micMuted: Boolean = false,
    /** Flutter initial value (`direct_call_screen.dart:36`): speaker on. */
    val speakerphoneOn: Boolean = true,
    val ending: Boolean = false,
    /** True while the voice join is in flight (`joining`, `:37,87`). */
    val joining: Boolean = false,
    /** Call timer, seconds since connect (ticks only while CONNECTED). */
    val elapsedSeconds: Long = 0L,
    /** Voice join failure text, or null (`Voice connection unavailable/failed`). */
    val voiceError: String? = null,
    /**
     * Close request for the screen: `0` = pop now (user pressed End),
     * [CLOSE_SOON_DELAY_MILLIS] = pop after the delay (server terminal
     * state), `null` = stay. Set by [CallStore]; the UI observes it.
     */
    val closeAfterMillis: Long? = null,
)

/** Server state string → local phase (`direct_call_screen.dart:52`). */
fun serverStateToPhase(serverState: String): CallPhase = when (serverState) {
    "ringing" -> CallPhase.RINGING
    "active" -> CallPhase.CONNECTED
    "declined", "missed", "ended" -> CallPhase.ENDED
    else -> CallPhase.RINGING
}

/** Server terminal state → end reason, or null when not terminal. */
fun serverStateToEndReason(serverState: String): CallEndReason? = when (serverState) {
    "declined" -> CallEndReason.DECLINED
    "missed" -> CallEndReason.MISSED
    "ended" -> CallEndReason.ENDED
    else -> null
}

/** True for the server states that auto-close the screen (`:168`). */
fun isTerminalServerState(serverState: String): Boolean =
    serverStateToEndReason(serverState) != null

/**
 * Status line for the call screen — the `_refreshStatus` state→text
 * map (`direct_call_screen.dart:52-63`) plus the `initState` /
 * `_joinVoice` texts (`:39,87`).
 */
fun callStatusText(state: DirectCallUiState): String {
    state.voiceError?.let { return it }
    return when (state.phase) {
        CallPhase.IDLE -> "Ringing…"
        CallPhase.RINGING -> "Ringing…"
        CallPhase.CONNECTED -> if (state.joining) "Connecting…" else "Connected"
        CallPhase.ENDED -> when (state.endReason) {
            CallEndReason.DECLINED -> "Call declined"
            CallEndReason.MISSED -> "No answer"
            else -> "Call ended"
        }
    }
}

/**
 * Remaining ring time for an incoming call, clamped 5 s..45 s
 * (`messages_screen.dart:165-173`).
 */
fun remainingRingMillis(createdAtMillis: Long, nowMillis: Long): Long =
    (RING_DEADLINE_MILLIS - (nowMillis - createdAtMillis))
        .coerceIn(RING_DEADLINE_MIN_MILLIS, RING_DEADLINE_MILLIS)

/** True once the 45 s ring window has fully elapsed. */
fun isRingExpired(createdAtMillis: Long, nowMillis: Long): Boolean =
    nowMillis - createdAtMillis >= RING_DEADLINE_MILLIS

/**
 * `_startCall` error map (`conversation_screen.dart:615-643`).
 * Unknown / null errors fall through to the generic line, like Dart.
 */
fun startCallErrorText(error: String?): String = when (error) {
    "friends_required" -> "Both users must be friends before calling."
    "call_muted" -> "This user has muted calls."
    "user_busy" -> "This user is busy on another call."
    else -> "Call could not be started."
}

/** Call timer text, mm:ss (`00:00`, `01:05`, `61:05`). */
fun formatCallDuration(elapsedSeconds: Long): String {
    val safe = elapsedSeconds.coerceAtLeast(0L)
    val minutes = safe / 60
    val seconds = safe % 60
    return "%02d:%02d".format(minutes, seconds)
}

/**
 * Mic toggle is wired only once voice is joined — Flutter disables
 * the button while `rtc == null` (`direct_call_screen.dart:231`).
 */
fun canToggleMic(state: DirectCallUiState): Boolean =
    state.phase == CallPhase.CONNECTED && !state.ending && !state.joining

/** Same gate as the mic button (`direct_call_screen.dart:241`). */
fun canToggleSpeaker(state: DirectCallUiState): Boolean =
    state.phase == CallPhase.CONNECTED && !state.ending && !state.joining

// ---------------------------------------------------------------------------
// Call settings (local prefs mirror of the server settings)
// ---------------------------------------------------------------------------

/**
 * Call settings, local-only mirror of `CallMuteSettingsResponse`
 * (`ModelsMessages.kt:630`): mute-all + ringtone come from the server
 * at connect time; speaker/mic defaults and the call-notifications
 * toggle are native-local additions (Flutter has no such settings —
 * its `DirectCallScreen` hard-codes speaker on, mic unmuted).
 */
data class CallSettings(
    val muteAll: Boolean = false,
    val ringtoneId: String = DEFAULT_CALL_RINGTONE_ID,
    val speakerphoneDefault: Boolean = true,
    val micMutedDefault: Boolean = false,
    val callNotificationsEnabled: Boolean = true,
    val mutedUsers: List<MutedCallUser> = emptyList(),
)

/** One user whose calls never ring (`call_settings_screen.dart:93`). */
data class MutedCallUser(
    val id: String,
    val displayName: String = "User",
    val publicId: String = "",
)

/** Add [user] to the muted list (no-op when already muted). Pure. */
fun muteCallUser(users: List<MutedCallUser>, user: MutedCallUser): List<MutedCallUser> =
    if (users.any { it.id == user.id }) users else users + user

/** Remove [userId] from the muted list (no-op when absent). Pure. */
fun unmuteCallUser(users: List<MutedCallUser>, userId: String): List<MutedCallUser> =
    users.filterNot { it.id == userId }
