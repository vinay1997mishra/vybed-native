package com.vybed.app.data.voice

import android.content.Context
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.DataStreamConfig
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig

// NOTE: `RtcStats` is NOT imported — in the 4.4.0 AAR it is a NESTED
// class, `IRtcEngineEventHandler.RtcStats` (verified from the AAR's
// `libs/agora-rtc-sdk.jar` class list, 2026-12-08; there is no
// `io.agora.rtc2.RtcStats` and no `io.agora.rtc` package at all). It
// resolves unqualified inside the handler object below, as a nested
// class of the supertype.

/**
 * Agora voice engine — READY-ONLY (Phase 8 follow-up / "sab kuch ready").
 *
 * Flutter parity: `lib/infra/agora_rtc.dart` (`AgoraRtcAdapter`) —
 * same engine (native SDK 4.4.0, `io.agora.rtc:full-sdk:4.4.0` —
 * NOTE: the 4.x classes live in the `io.agora.rtc2` package, NOT
 * `io.agora.rtc` (verified from Agora's own 4.x Android guide; the
 * old package does not exist in the 4.4.0 AAR at all), same channel
 * (`joinChannelWithUserAccount`, user account = user id), same
 * speakerphone-on default, same 200 ms volume indication, same gift
 * data stream (best-effort, failure falls back to gift polling),
 * same token renewal (90 s before expiry; `onTokenPrivilegeWillExpire`
 * / `onRequestToken` both ask for a fresh token).
 *
 * READY-ONLY means: the engine instantiates, the state machine runs,
 * mic/speaker/speaking-ring hooks exist — but NOTHING in the app calls
 * this yet. No UI/screen wires it, no token is fetched, no channel is
 * joined, no live request is sent. The connect step (backend token from
 * `GET /agora/token` + one wiring call) turns "ready" into "live" with
 * no rework: [join] takes server-minted [AgoraVoiceCredentials] and
 * [renewToken] takes a fresh server token.
 *
 * Safety: every public method is a no-op (or returns `NotReady`) when
 * the engine is not created yet — the app can hold an instance from
 * launch without ever touching Agora.
 */

/** Result of [AgoraVoiceEngine.join]. */
sealed interface VoiceJoinResult {
    /** No engine / incomplete credentials — nothing was attempted. */
    object NotReady : VoiceJoinResult

    /** The join call was accepted; success arrives via the callback. */
    object Joining : VoiceJoinResult
}

class AgoraVoiceEngine(
    private val appContext: Context,
) {

    /** Current connection state ([VoiceSession] machine). */
    var state: VoiceConnectionState = VoiceConnectionState.IDLE
        private set

    /** Mic muted (remembered even before the engine exists). */
    var micMuted: Boolean = false
        private set

    /** Speakerphone on (remembered even before the engine exists). */
    var speakerphoneOn: Boolean = true
        private set

    /** My Agora uid in the joined channel (0 until joined). */
    var localUid: Int = 0
        private set

    /** Joined channel name, or null when not in a channel. */
    var channelName: String? = null
        private set

    /** Gift data-stream id, or null when the stream is unavailable. */
    var giftStreamId: Int? = null
        private set

    /** Fires on every state change. */
    var onStateChanged: ((VoiceConnectionState) -> Unit)? = null

    /** Fires on volume indication: uid -> volume, speakers only. */
    var onSpeakingLevels: ((Map<Int, Int>) -> Unit)? = null

    /** Fires when the token is about to expire — the connect step wires
     * this to a fresh `GET /agora/token` + [renewToken]. */
    var onTokenWillExpire: (() -> Unit)? = null

    private var engine: RtcEngine? = null
    private var appId: String = ""

    private fun move(event: VoiceEvent) {
        val next = nextVoiceState(state, event)
        if (next != state) {
            state = next
            onStateChanged?.invoke(next)
        }
    }

    private val eventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String, uid: Int, elapsed: Int) {
            localUid = uid
            move(VoiceEvent.JOIN_SUCCEEDED)
            // Gift data stream (Flutter parity): best-effort — failure
            // leaves gift polling as the recovery path.
            giftStreamId = runCatching {
                engine?.createDataStream(
                    DataStreamConfig().apply {
                        ordered = true
                        syncWithAudio = false
                    },
                )?.takeIf { it >= 0 }
            }.getOrNull()
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            // Remote join is visible through volume indication + seat state;
            // no state change here.
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            // Remote leave is visible through volume indication + seat state.
        }

        override fun onAudioVolumeIndication(
            speakers: Array<AudioVolumeInfo>,
            totalVolume: Int,
        ) {
            val levels = speakers.map { it.uid to it.volume }
            onSpeakingLevels?.invoke(speakingLevels(levels))
        }

        override fun onLeaveChannel(stats: RtcStats) {
            localUid = 0
            channelName = null
            giftStreamId = null
            move(VoiceEvent.LEFT)
        }

        override fun onError(err: Int) {
            move(VoiceEvent.ERROR)
        }

        override fun onTokenPrivilegeWillExpire(token: String) {
            move(VoiceEvent.TOKEN_WILL_EXPIRE)
            onTokenWillExpire?.invoke()
        }

        override fun onRequestToken() {
            move(VoiceEvent.TOKEN_WILL_EXPIRE)
            onTokenWillExpire?.invoke()
        }
    }

    /**
     * Creates the engine once for [newAppId] (server `AGORA_APP_ID`,
     * via `GET /agora/token`). Returns false when the app id is blank
     * or creation throws — the engine simply stays absent.
     */
    fun ensureEngine(newAppId: String): Boolean {
        if (newAppId.isBlank()) return false
        if (engine != null) return true
        val config = RtcEngineConfig().apply {
            mContext = appContext.applicationContext
            mAppId = newAppId
            mEventHandler = eventHandler
            mChannelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
        }
        val created = runCatching { RtcEngine.create(config) }.getOrNull() ?: return false
        engine = created
        appId = newAppId
        return true
    }

    /**
     * Joins a voice channel with server-minted [credentials]
     * (`GET /agora/token`) as [userAccount] (the user id, Flutter
     * parity). Returns [VoiceJoinResult.NotReady] when the credentials
     * are incomplete or the engine cannot be created — nothing is
     * attempted in that case.
     */
    fun join(credentials: AgoraVoiceCredentials, userAccount: String): VoiceJoinResult {
        if (!canJoinVoice(credentials)) {
            move(VoiceEvent.JOIN_FAILED)
            return VoiceJoinResult.NotReady
        }
        if (!ensureEngine(credentials.appId)) {
            move(VoiceEvent.JOIN_FAILED)
            return VoiceJoinResult.NotReady
        }
        val eng = engine ?: run {
            move(VoiceEvent.JOIN_FAILED)
            return VoiceJoinResult.NotReady
        }
        move(VoiceEvent.JOIN_REQUESTED)
        channelName = credentials.channelName
        runCatching { eng.enableAudio() }
        runCatching { eng.setEnableSpeakerphone(speakerphoneOn) }
        runCatching { eng.enableAudioVolumeIndication(200, 3, true) }
        val options = ChannelMediaOptions().apply {
            channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
            clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
            // Mic starts unpublished (Flutter parity): it is published
            // when the user takes a seat ([setPublishingMic]).
            publishMicrophoneTrack = false
            publishCameraTrack = false
            autoSubscribeAudio = true
            autoSubscribeVideo = true
        }
        val code = runCatching {
            eng.joinChannelWithUserAccount(
                credentials.token,
                credentials.channelName,
                userAccount,
                options,
            )
        }.getOrDefault(-1)
        if (code != 0) {
            channelName = null
            move(VoiceEvent.JOIN_FAILED)
            return VoiceJoinResult.NotReady
        }
        return VoiceJoinResult.Joining
    }

    /** Leaves the channel (engine stays for the next join). */
    fun leave() {
        move(VoiceEvent.LEAVE_REQUESTED)
        runCatching { engine?.leaveChannel() }
    }

    /** Mutes / unmutes my mic (remembered; applied when the engine exists). */
    fun setMicMuted(muted: Boolean) {
        micMuted = muted
        runCatching { engine?.muteLocalAudioStream(muted) }
    }

    /** Speakerphone on / off (remembered; applied when the engine exists). */
    fun setSpeakerphoneOn(enabled: Boolean) {
        speakerphoneOn = enabled
        runCatching { engine?.setEnableSpeakerphone(enabled) }
    }

    /**
     * Publishes / unpublishes my mic track (Flutter parity: the server
     * mints listener-tier tokens for seatless members and full tokens
     * for seated members and the owner, so publishing follows the seat).
     */
    fun setPublishingMic(publishing: Boolean) {
        val options = ChannelMediaOptions().apply {
            publishMicrophoneTrack = publishing
        }
        runCatching { engine?.updateChannelMediaOptions(options) }
    }

    /** Applies a freshly minted server token (renewal path). */
    fun renewToken(token: String): Boolean {
        if (token.isBlank()) return false
        val code = runCatching { engine?.renewToken(token) }.getOrNull() ?: return false
        return code == 0
    }

    /** Destroys the engine (sign-out / app shutdown). */
    fun destroy() {
        runCatching { engine?.leaveChannel() }
        runCatching { RtcEngine.destroy() }
        engine = null
        appId = ""
        localUid = 0
        channelName = null
        giftStreamId = null
        state = VoiceConnectionState.IDLE
    }
}
