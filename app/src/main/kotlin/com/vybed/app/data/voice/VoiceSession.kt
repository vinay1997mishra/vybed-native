package com.vybed.app.data.voice

/**
 * Voice session — pure Agora state + rules (READY-ONLY, Phase 8
 * follow-up / "sab kuch ready"). No Android dependency, no engine,
 * no network — fully unit-tested. Flutter parity:
 * `lib/infra/agora_rtc.dart` (`AgoraRtcAdapter` / `RtcConnectionState`).
 *
 * The engine wrapper ([AgoraVoiceEngine]) drives this state machine
 * from the real Agora callbacks; the UI never sees raw Agora types.
 * Nothing here opens a channel — the connect step (backend token from
 * `GET /agora/token`) is what turns "ready" into "live".
 */

/** Voice connection states — Flutter `RtcConnectionState` parity. */
enum class VoiceConnectionState {
    IDLE, JOINING, JOINED, FAILED, LEFT,
}

/** Events that move the voice state machine. */
enum class VoiceEvent {
    JOIN_REQUESTED,
    JOIN_SUCCEEDED,
    JOIN_FAILED,
    LEFT,
    ERROR,
    TOKEN_WILL_EXPIRE,
    LEAVE_REQUESTED,
}

/** Pure voice state machine. */
fun nextVoiceState(current: VoiceConnectionState, event: VoiceEvent): VoiceConnectionState =
    when (event) {
        VoiceEvent.JOIN_REQUESTED ->
            if (current == VoiceConnectionState.JOINED) current else VoiceConnectionState.JOINING
        VoiceEvent.JOIN_SUCCEEDED -> VoiceConnectionState.JOINED
        VoiceEvent.JOIN_FAILED, VoiceEvent.ERROR -> VoiceConnectionState.FAILED
        VoiceEvent.LEFT, VoiceEvent.LEAVE_REQUESTED -> VoiceConnectionState.LEFT
        // Token renewal does not change the connection state.
        VoiceEvent.TOKEN_WILL_EXPIRE -> current
    }

/**
 * Agora voice credentials, minted by the server (`GET /agora/token` —
 * app id, channel name, token, expiry). The client never invents them.
 */
data class AgoraVoiceCredentials(
    val appId: String,
    val channelName: String,
    val token: String,
    val expiresAtEpochSeconds: Long? = null,
)

/** True when the credentials are complete enough to join (Flutter parity: empty app id / channel / token → failed). */
fun canJoinVoice(credentials: AgoraVoiceCredentials?): Boolean =
    credentials != null &&
        credentials.appId.isNotBlank() &&
        credentials.channelName.isNotBlank() &&
        credentials.token.isNotBlank()

/** Volume above this counts as "speaking" (Agora volume is 0..255). */
const val SPEAKING_VOLUME_THRESHOLD: Int = 5

/** Uids currently speaking, from (uid, volume) pairs. */
fun speakingUids(
    levels: List<Pair<Int, Int>>,
    threshold: Int = SPEAKING_VOLUME_THRESHOLD,
): Set<Int> = levels.filter { it.second > threshold }.map { it.first }.toSet()

/** Speaking levels as uid -> volume (silent speakers dropped). */
fun speakingLevels(
    levels: List<Pair<Int, Int>>,
    threshold: Int = SPEAKING_VOLUME_THRESHOLD,
): Map<Int, Int> = levels.filter { it.second > threshold }.toMap()

/**
 * Seconds until the token renewal should fire: 90 s before expiry,
 * clamped to [30, 3500] — Flutter `_scheduleRenewal` parity. When the
 * server sends no expiry, the token is treated as 1 hour.
 */
fun renewalDelaySeconds(expiresAtEpochSeconds: Long?, nowEpochSeconds: Long): Long {
    val expiry = expiresAtEpochSeconds ?: (nowEpochSeconds + 3600)
    return (expiry - nowEpochSeconds - 90).coerceIn(30, 3500)
}
