package com.vybed.app.data.voice

/**
 * Voice session — pure LiveKit state + rules. No Android dependency,
 * no engine, no network — fully unit-tested.
 *
 * The engine wrapper ([LiveKitVoiceClient]) drives this state machine
 * from the real LiveKit room events; the UI never sees raw LiveKit
 * types. Nothing here opens a room — the connect step (backend token
 * from `POST /api/livekit/token`, Phase 4 session plumbing) is what
 * turns "ready" into "live". Agora 2026-12-08 ko poora hataya gaya.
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
 * True when a LiveKit token is present enough to attempt a join
 * (backend `POST /api/livekit/token` se milta hai; khaali token →
 * join ki koshish hi nahi hoti). Room name ki jaanch coordinator
 * karta hai ([liveKitRoomNameForRoom] / [liveKitRoomNameForCall]).
 */
fun canJoinVoice(liveKitToken: String?): Boolean =
    !liveKitToken.isNullOrBlank()

/** Volume above this counts as "speaking" (LiveKit volume is 0..255). */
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
