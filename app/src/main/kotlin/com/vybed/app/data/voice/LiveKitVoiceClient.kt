package com.vybed.app.data.voice

import android.content.Context
import android.media.AudioManager
import com.vybed.app.data.ProblemReporter
import com.vybed.app.data.api.VybeDJson
import io.livekit.android.AudioOptions
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.audio.AudioProcessorOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.room.Room
import io.livekit.android.room.track.LocalAudioTrackOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import io.livekit.android.events.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * LiveKit voice — Native app ki EKLAUTI voice.
 * Agora 2026-12-08 ko poora hataya gaya (Mr. Wrong ka order) — is
 * app me ab koi Agora code, dependency ya token flow nahi hai.
 *
 * Token endpoint:
 * `POST {backendBaseUrl}/api/livekit/token`, headers
 * `Authorization: Bearer <sessionToken>` + `x-device-id`, body
 * `{room: string}` -> `{ok:true, token, url, room, identity}`.
 * `url` = voice server URL (token response se aata hai).
 *
 * [LiveKitVoiceConfig.backendBaseUrl] Phase 4 (session plumbing)
 * set karega — config se, app me koi IP hardcode NAHI hai. Jab tak
 * ye null hai, [joinRoom] kuch try kiye bina NotReady deta hai.
 * Session token + device id bhi Phase 4 se aayenge (Google login ->
 * session persist + device key); uske bina voice join nahi hoti —
 * ye jaan-bujh kar hai, dead join call likhna mana hai.
 *
 * Flutter parity (voice rules):
 * - Mic shuru me unpublished rehta hai — publish tabhi jab user seat
 *   leta hai ([setPublishingMic] / connect ka `publishMic`).
 * - Remote audio auto-subscribe hota hai (LiveKit default) — koi
 *   renderer nahi chahiye, audio apne aap bajta hai.
 * - Sirf audio: camera kabhi enable nahi hoti.
 * - State machine wahi [VoiceConnectionState] / [VoiceSession] wali
 *   hai, taaki UI ko engine ka farq na pade.
 *
 * Call sites (Phase 4 connect step — is file se edit NAHI kiye):
 * - Room voice: RoomScreen me seat milne par
 *   `joinRoom(backendBaseUrl, sessionToken, deviceId,
 *   liveKitRoomNameForRoom(roomId), publishMic = isSeated)`;
 *   seat chhodne par [leave].
 * - DM call: CallStore accept par
 *   `joinRoom(..., liveKitRoomNameForCall(callId), publishMic = true)`;
 *   end par [leave].
 * Permissions (RECORD_AUDIO + BLUETOOTH_CONNECT) pehle se hain —
 * MainActivity.hasVoiceRoomPermissions() wahi reuse karta hai.
 */

/** LiveKit backend address (Phase 4 connect step set karta hai). */
object LiveKitVoiceConfig {
    /**
     * GCP backend ka base URL. Phase 4 isko config se set karega;
     * null = abhi configured nahi — [LiveKitVoiceClient.joinRoom]
     * kuch try kiye bina NotReady dega.
     */
    var backendBaseUrl: String? = null
}

/** Party room id -> LiveKit room name. */
fun liveKitRoomNameForRoom(roomId: String): String = "room-$roomId"

/** Direct-call id -> LiveKit room name. */
fun liveKitRoomNameForCall(callId: String): String = "call-$callId"

/** Token endpoint ka request body. */
@Serializable
internal data class LiveKitTokenRequest(val room: String)

/** Token endpoint ka response: `{ok, token, url, room, identity}`. */
@Serializable
data class LiveKitTokenResponse(
    val ok: Boolean = false,
    val token: String = "",
    /** LiveKit server URL — null aata hai jab backend par LIVEKIT_URL set nahi (tab token phir bhi valid hota hai). */
    val url: String? = null,
    val room: String = "",
    val identity: String = "",
)

/** Token response JSON parse karta hai; galat/adhura JSON -> null. */
fun parseLiveKitTokenResponse(body: String): LiveKitTokenResponse? =
    runCatching { VybeDJson.decodeFromString<LiveKitTokenResponse>(body) }.getOrNull()

/**
 * LiveKit token endpoint ka chhota client. Ye Worker origin
 * ([com.vybed.app.data.api.ApiClient]) par NAHI hai — token naya GCP
 * backend deta hai, isliye alag OkHttp client hai, wahi header
 * contract (`Authorization: Bearer` + `x-device-id`) ke saath.
 * Token kabhi log nahi hota.
 */
class LiveKitTokenClient(
    private val backendBaseUrl: String,
    private val httpClient: OkHttpClient = defaultLiveKitHttpClient(),
) {

    /** Token mangta hai; koi bhi failure (network / HTTP / JSON) -> null. */
    suspend fun fetchToken(
        sessionToken: String,
        deviceId: String,
        room: String,
    ): LiveKitTokenResponse? {
        if (backendBaseUrl.isBlank() || sessionToken.isBlank() || room.isBlank()) return null
        val url = backendBaseUrl.trimEnd('/') + "/api/livekit/token"
        val bodyJson = VybeDJson.encodeToString(LiveKitTokenRequest(room))
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $sessionToken")
            .addHeader("x-device-id", deviceId)
            .post(bodyJson.toRequestBody("application/json".toMediaType()))
            .build()
        return withContext(Dispatchers.IO) {
            runCatching {
                httpClient.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful || text.isBlank()) return@runCatching null
                    parseLiveKitTokenResponse(text)?.takeIf { it.ok && it.token.isNotBlank() }
                }
            }.getOrNull()
        }
    }

    companion object {
        fun defaultLiveKitHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }
}

/**
 * Background noise pakka on (Mr. Wrong, 2026-12-19): shor hatana,
 * goonj band, awaaz barabar, typing ka shor — sab pakka on, SDK ke
 * bharose chhoda nahi. Android SDK me voiceIsolation wala option
 * nahi hai, baki sab yahan hain.
 */
internal val NOISE_CAPTURE_OPTIONS = LocalAudioTrackOptions(
    noiseSuppression = true,
    echoCancellation = true,
    autoGainControl = true,
    highPassFilter = true,
    typingNoiseDetection = true,
)

/** Mic publish fail hone par ek retry se pehle ki der. */
internal const val MIC_PUBLISH_RETRY_DELAY_MILLIS: Long = 600L

/** [LiveKitVoiceClient.join] ka result. */
sealed interface LiveKitJoinResult {
    /** Token nahi mila / backend configured nahi / connect fail. */
    object NotReady : LiveKitJoinResult

    /** Connect call accept hui; success event se aata hai. */
    object Joining : LiveKitJoinResult
}

class LiveKitVoiceClient(
    private val appContext: Context,
) {

    /** Current connection state ([VoiceSession] machine). */
    var state: VoiceConnectionState = VoiceConnectionState.IDLE
        private set

    /** Mic muted (engine banne se pehle bhi yaad rehta hai). */
    var micMuted: Boolean = false
        private set

    /** Speakerphone on (engine banne se pehle bhi yaad rehta hai). */
    var speakerphoneOn: Boolean = true
        private set

    /** Joined LiveKit room ka naam, ya null. */
    var roomName: String? = null
        private set

    /** Remote participants ki identities (bolne wale + sunne wale). */
    var remoteIdentities: Set<String> = emptySet()
        private set

    /** Fires on every state change. */
    var onStateChanged: ((VoiceConnectionState) -> Unit)? = null

    /** Fires jab bolne walon ka set badle: identity set. */
    var onSpeakingIdentities: ((Set<String>) -> Unit)? = null

    /** Fires jab remote participants aayein/jaayein: identity set. */
    var onRemoteParticipantsChanged: ((Set<String>) -> Unit)? = null

    /**
     * Fires jab mic publish retry ke baad bhi fail ho jaye. Koi
     * technical detail nahi jati — UI sirf chhota generic message
     * dikhayegi, server/engine ka naam kabhi nahi.
     */
    var onMicPublishFailed: (() -> Unit)? = null

    /** Fires jab mic publish safal ho jaye (purana error saaf karne ke liye). */
    var onMicPublishSucceeded: (() -> Unit)? = null

    /**
     * Singing grade (sirf apni voice par — mic capture stream se,
     * music/BGM stream analysis me nahi aati). Null = grade nahi.
     */
    var onSingingGrade: ((SingingGradeState?) -> Unit)? = null

    private val singingProcessor = SingingCaptureProcessor { grade ->
        // Grade sirf tab jab mic asal me publish ho raha ho.
        if (grade == null || (publishMic && !micMuted)) onSingingGrade?.invoke(grade)
    }

    private var room: Room? = null
    private var publishMic: Boolean = false

    /** Khud leave kiya hai to disconnect awaaz tootna nahi ginna. */
    private var leaving: Boolean = false

    // Speed (2026-12-15): token client ek hi reuse — har join par
    // naya OkHttp matlab naya TLS handshake, voice der se.
    private var cachedTokenClient: Pair<String, LiveKitTokenClient>? = null

    private fun tokenClientFor(backendBaseUrl: String): LiveKitTokenClient {
        cachedTokenClient?.let { (url, client) ->
            if (url == backendBaseUrl) return client
        }
        return LiveKitTokenClient(backendBaseUrl).also {
            cachedTokenClient = backendBaseUrl to it
        }
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private fun move(event: VoiceEvent) {
        val next = nextVoiceState(state, event)
        if (next != state) {
            state = next
            onStateChanged?.invoke(next)
        }
    }

    private fun setRemotes(next: Set<String>) {
        if (next != remoteIdentities) {
            remoteIdentities = next
            onRemoteParticipantsChanged?.invoke(next)
        }
    }

    private fun observeEvents(liveRoom: Room) {
        // NOTE: `Room.events` Flow NAHI hai — LiveKit 2.31.0 me ye
        // `EventListenable<RoomEvent>` hai. Isliye SDK ka apna
        // extension `io.livekit.android.events.collect` use hota hai
        // (`kotlinx.coroutines.flow.collect` galat overload deta hai
        // — CI compile error, PR #50).
        scope.launch {
            liveRoom.events.collect { event ->
                when (event) {
                    is RoomEvent.ParticipantConnected -> {
                        setRemotes(remoteIdentities + event.participant.identity.toString())
                    }
                    is RoomEvent.ParticipantDisconnected -> {
                        setRemotes(remoteIdentities - event.participant.identity.toString())
                    }
                    is RoomEvent.TrackSubscribed -> {
                        // Remote audio auto-subscribe + auto-play hota
                        // hai; yahan sirf presence note karte hain.
                        setRemotes(remoteIdentities + event.participant.identity.toString())
                    }
                    is RoomEvent.TrackUnsubscribed -> {
                        // Dusre remote abhi bhi ho sakte hain — sirf
                        // track gaya hai, participant nahi; set waisa
                        // hi rehta hai.
                    }
                    is RoomEvent.ActiveSpeakersChanged -> {
                        onSpeakingIdentities?.invoke(
                            event.speakers.map { it.identity.toString() }.toSet(),
                        )
                    }
                    is RoomEvent.Disconnected -> {
                        if (!leaving && state == VoiceConnectionState.JOINED) {
                            ProblemReporter.report(
                                type = "voice_break",
                                route = "/room",
                                roomId = roomName.orEmpty(),
                            )
                        }
                        setRemotes(emptySet())
                        roomName = null
                        move(VoiceEvent.LEFT)
                    }
                    else -> Unit
                }
            }
        }
    }

    /**
     * Token endpoint se token lekar LiveKit room join karta hai.
     * Backend configured nahi ([LiveKitVoiceConfig.backendBaseUrl]
     * null) ya token na mile to kuch try kiye bina
     * [LiveKitJoinResult.NotReady] deta hai.
     */
    suspend fun joinRoom(
        backendBaseUrl: String?,
        sessionToken: String,
        deviceId: String,
        liveKitRoomName: String,
        publishMic: Boolean = false,
    ): LiveKitJoinResult {
        if (backendBaseUrl.isNullOrBlank()) {
            move(VoiceEvent.JOIN_FAILED)
            return LiveKitJoinResult.NotReady
        }
        val tokenResponse = tokenClientFor(backendBaseUrl)
            .fetchToken(sessionToken, deviceId, liveKitRoomName)
            ?: run {
                ProblemReporter.report(
                    type = "voice_join_fail",
                    route = "/room",
                    roomId = liveKitRoomName,
                )
                move(VoiceEvent.JOIN_FAILED)
                return LiveKitJoinResult.NotReady
            }
        val liveKitUrl = tokenResponse.url
        if (liveKitUrl.isNullOrBlank()) {
            ProblemReporter.report(
                type = "voice_join_fail",
                route = "/room",
                roomId = liveKitRoomName,
            )
            move(VoiceEvent.JOIN_FAILED)
            return LiveKitJoinResult.NotReady
        }
        return connect(liveKitUrl, tokenResponse.token, publishMic)
            .also { if (it == LiveKitJoinResult.Joining) roomName = liveKitRoomName }
    }

    /**
     * Seedha token + URL se connect karta hai (token pehle se mila ho
     * to). Mic shuru me unpublished rehta hai jab tak `publishMic`
     * true na ho (Flutter parity: seat lene par publish).
     */
    suspend fun connect(
        url: String,
        token: String,
        publishMic: Boolean = false,
    ): LiveKitJoinResult {
        if (url.isBlank() || token.isBlank()) {
            move(VoiceEvent.JOIN_FAILED)
            return LiveKitJoinResult.NotReady
        }
        if (state == VoiceConnectionState.JOINED || state == VoiceConnectionState.JOINING) {
            return LiveKitJoinResult.Joining
        }
        this.publishMic = publishMic
        leaving = false
        move(VoiceEvent.JOIN_REQUESTED)
        val liveRoom = runCatching {
            LiveKit.create(
                appContext.applicationContext,
                overrides = LiveKitOverrides(
                    audioOptions = AudioOptions(
                        audioProcessorOptions = AudioProcessorOptions(
                            capturePostProcessor = singingProcessor,
                        ),
                    ),
                ),
            )
        }.getOrNull()
            ?: run {
                ProblemReporter.report(
                    type = "voice_join_fail",
                    route = "/room",
                    roomId = roomName.orEmpty(),
                )
                move(VoiceEvent.JOIN_FAILED)
                return LiveKitJoinResult.NotReady
            }
        room = liveRoom
        applyNoiseOptions(liveRoom)
        observeEvents(liveRoom)
        val connected = runCatching {
            liveRoom.connect(url, token)
            true
        }.getOrDefault(false)
        if (!connected) {
            ProblemReporter.report(
                type = "voice_join_fail",
                route = "/room",
                roomId = roomName.orEmpty(),
            )
            room = null
            roomName = null
            move(VoiceEvent.JOIN_FAILED)
            return LiveKitJoinResult.NotReady
        }
        move(VoiceEvent.JOIN_SUCCEEDED)
        applySpeakerphone()
        // Mic: publish sirf jab publishMic true AUR mute nahi.
        applyMicEnabled(liveRoom, publishMic && !micMuted)
        updateSingingGate()
        return LiveKitJoinResult.Joining
    }

    /** Room chhodta hai (client dobara join ke liye ready rehta hai). */
    fun leave() {
        leaving = true
        singingProcessor.enabled = false
        singingProcessor.resetGrade()
        move(VoiceEvent.LEAVE_REQUESTED)
        val liveRoom = room
        room = null
        roomName = null
        setRemotes(emptySet())
        scope.launch {
            runCatching { liveRoom?.disconnect() }
            move(VoiceEvent.LEFT)
        }
    }

    /** Mute / unmute — mute = mic track disable (LiveKit me mute hi publish-off hai). */
    fun setMicMuted(muted: Boolean) {
        micMuted = muted
        updateSingingGate()
        val liveRoom = room ?: return
        scope.launch {
            applyMicEnabled(liveRoom, publishMic && !muted)
        }
    }

    /** Speakerphone on / off (best-effort, Android AudioManager se). */
    fun setSpeakerphoneOn(enabled: Boolean) {
        speakerphoneOn = enabled
        applySpeakerphone()
    }

    /**
     * Mic publish / unpublish karta hai (seat lene/chhodne par —
     * Flutter parity). Mute ho to publish nahi hota.
     */
    fun setPublishingMic(publishing: Boolean) {
        publishMic = publishing
        updateSingingGate()
        val liveRoom = room ?: return
        scope.launch {
            applyMicEnabled(liveRoom, publishing && !micMuted)
        }
    }

    /**
     * Mic on/off engine ko lagata hai. ON (publish) fail ho jaye to
     * thodi der ruk kar EK baar aur try hota hai — publish fail par
     * mic chup-chaap muted reh jana hi "automatic mute" lagta tha.
     * Retry bhi fail ho to [onMicPublishFailed] (UI generic chhota
     * message dikhayegi, technical naam kabhi nahi). OFF fail hone
     * par koi error nahi — user ne khud band kiya hai.
     */
    /** Mic track bane usse pehle noise wale option pakke lagao. */
    private fun applyNoiseOptions(liveRoom: Room) {
        runCatching {
            liveRoom.localParticipant?.audioTrackCaptureDefaults =
                NOISE_CAPTURE_OPTIONS
        }
    }

    private suspend fun applyMicEnabled(liveRoom: Room, enabled: Boolean) {
        if (enabled) applyNoiseOptions(liveRoom)
        val first = runCatching {
            liveRoom.localParticipant?.setMicrophoneEnabled(enabled)
        }
        if (first.isSuccess) {
            if (enabled) onMicPublishSucceeded?.invoke()
            return
        }
        if (!enabled) return
        delay(MIC_PUBLISH_RETRY_DELAY_MILLIS)
        // Retry sirf tab jab user abhi bhi mic ON chahta hai — beech
        // me mute / seat chhoda ho to purana retry mic nahi kholega.
        if (!publishMic || micMuted || room !== liveRoom) return
        val second = runCatching {
            liveRoom.localParticipant?.setMicrophoneEnabled(true)
        }
        if (second.isSuccess) {
            onMicPublishSucceeded?.invoke()
        } else {
            ProblemReporter.report(
                type = "mic_fail",
                route = "/room",
                roomId = roomName.orEmpty(),
            )
            onMicPublishFailed?.invoke()
        }
    }

    /** Singing effects: bass / treble / echo (0..1, 0 = band). */
    fun setSingingEffects(bass: Float, treble: Float, echo: Float) {
        singingProcessor.bassBoost = bass.coerceIn(0f, 1f)
        singingProcessor.trebleBoost = treble.coerceIn(0f, 1f)
        singingProcessor.echoMix = echo.coerceIn(0f, 1f)
    }

    /** Singing analysis sirf publish + unmuted mic par chalega. */
    private fun updateSingingGate() {
        val active = publishMic && !micMuted
        singingProcessor.enabled = active
        if (!active) singingProcessor.resetGrade()
    }

    private fun applySpeakerphone() {
        runCatching {
            val audioManager =
                appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            audioManager.isSpeakerphoneOn = speakerphoneOn
        }
    }

    /** Disconnect + scope cancel (sign-out / app shutdown). */
    fun release() {
        leaving = true
        singingProcessor.enabled = false
        singingProcessor.resetGrade()
        scope.launch { runCatching { room?.disconnect() } }
        room = null
        roomName = null
        setRemotes(emptySet())
        state = VoiceConnectionState.IDLE
        scope.cancel()
    }
}
