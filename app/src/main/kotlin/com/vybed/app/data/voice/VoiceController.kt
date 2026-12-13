package com.vybed.app.data.voice

import android.content.Context
import com.vybed.app.data.session.SessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * LiveKit wiring (2026-12-08) — app ka EKLAUTA voice coordinator.
 * Ek [LiveKitVoiceClient] ko own karta hai aur UI (RoomScreen /
 * DirectCallScreen) ko engine se alag rakhta hai: UI sirf join /
 * leave / mute bolti hai, token fetch + LiveKit room ka kaam yahan
 * hota hai.
 *
 * Guard (dead join call mana hai): join sirf tab hota hai jab
 * [voiceJoinReady] true ho — backend URL configured ho, session
 * JWT ho, device id ho. Koi bhi ek cheez missing ho to join ki
 * koshish hi nahi hoti, network ko chhua bhi nahi jata, aur
 * [LiveKitJoinResult.NotReady] wapas aata hai. Isliye login se
 * pehle ya backend configure hone se pehle voice chup-chaap
 * unavailable rehti hai, crash / fake join nahi hota.
 *
 * - Room switch: doosre room me join karne se pehle purana room
 *   chhoda jata hai (ek waqt me ek hi LiveKit room).
 * - Logout: session token khali hote hi room apne aap chhut jata
 *   hai (token flow observe hota hai).
 * - Mic / speaker: RoomScreen aur DirectCallScreen ke toggle yahan
 *   forward hote hain, taaki engine aur UI ek hi state dekhein.
 */

/**
 * Mic publish fail ka user-facing message — chhota, generic.
 * Server/engine ka naam ya technical detail user ko kabhi nahi
 * dikhegi (bada technical error hi shikayat thi).
 */
const val MIC_PUBLISH_FAILED_MESSAGE: String = "Mic could not turn on, try again"

/** Join ki koshish karni chahiye ya nahi — pure, JVM testable. */
fun voiceJoinReady(
    backendBaseUrl: String?,
    sessionToken: String?,
    deviceId: String?,
): Boolean =
    !backendBaseUrl.isNullOrBlank() &&
        !sessionToken.isNullOrBlank() &&
        !deviceId.isNullOrBlank()

class VoiceController(
    context: Context,
    private val sessionStore: SessionStore,
    private val client: LiveKitVoiceClient = LiveKitVoiceClient(context.applicationContext),
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _connectionState = MutableStateFlow(client.state)
    /** LiveKit connection state (UI isko collect karti hai). */
    val connectionState: StateFlow<VoiceConnectionState> = _connectionState.asStateFlow()

    private val _remoteIdentities = MutableStateFlow(client.remoteIdentities)
    /** Room me dusre participants ki identities. */
    val remoteIdentities: StateFlow<Set<String>> = _remoteIdentities.asStateFlow()

    private val _speakingIdentities = MutableStateFlow(emptySet<String>())
    /** Abhi bolne walon ki identities. */
    val speakingIdentities: StateFlow<Set<String>> = _speakingIdentities.asStateFlow()

    private val _singingGrade = MutableStateFlow<SingingGradeState?>(null)
    /** Singing grade (sirf apni voice par), null = grade nahi dikhana. */
    val singingGrade: StateFlow<SingingGradeState?> = _singingGrade.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    /** Aakhri join fail ka message, ya null. */
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    /** Join tabhi possible jab backend + session + device id teenon hon. */
    val isVoiceReady: Boolean
        get() = voiceJoinReady(
            LiveKitVoiceConfig.backendBaseUrl,
            sessionStore.sessionToken.value,
            sessionStore.deviceKey,
        )

    /** Is waqt ka LiveKit room naam, ya null. */
    val currentRoomName: String? get() = client.roomName

    /** Ek hi join ek waqt me — dobara join call aaye to wahi result. */
    private var joiningRoom: String? = null

    init {
        client.onStateChanged = { _connectionState.value = it }
        client.onRemoteParticipantsChanged = { _remoteIdentities.value = it }
        client.onSpeakingIdentities = { _speakingIdentities.value = it }
        client.onSingingGrade = { _singingGrade.value = it }
        // Mic publish retry ke baad bhi fail: sirf generic chhota
        // message. Publish safal hote hi wahi error saaf ho jata hai.
        client.onMicPublishFailed = { _voiceError.value = MIC_PUBLISH_FAILED_MESSAGE }
        client.onMicPublishSucceeded = {
            if (_voiceError.value == MIC_PUBLISH_FAILED_MESSAGE) {
                _voiceError.value = null
            }
        }
        // Logout / token clear hote hi room chhodo — voice bina
        // session ke kabhi zinda nahi rehti.
        scope.launch {
            sessionStore.sessionToken.collect { token ->
                if (token.isNullOrBlank()) leave()
            }
        }
    }

    /**
     * LiveKit room join karo. Guard fail ho to [LiveKitJoinResult.NotReady]
     * — network ko chhua bhi nahi jata. Wahi room pehle se joined ho
     * to dobara connect nahi hota. Doosra room manga ho to pehle
     * purana room chhoda jata hai.
     */
    suspend fun joinRoom(roomName: String, publishMic: Boolean): LiveKitJoinResult {
        if (roomName.isBlank()) return LiveKitJoinResult.NotReady
        if (client.roomName == roomName &&
            (client.state == VoiceConnectionState.JOINED ||
                client.state == VoiceConnectionState.JOINING)
        ) {
            return LiveKitJoinResult.Joining
        }
        if (joiningRoom == roomName) return LiveKitJoinResult.Joining
        if (client.roomName != null && client.roomName != roomName) leave()
        val backendBaseUrl = LiveKitVoiceConfig.backendBaseUrl
        val sessionToken = sessionStore.sessionToken.value
        if (!voiceJoinReady(backendBaseUrl, sessionToken, sessionStore.deviceKey)) {
            return LiveKitJoinResult.NotReady
        }
        joiningRoom = roomName
        try {
            val result = client.joinRoom(
                backendBaseUrl = backendBaseUrl,
                sessionToken = sessionToken.orEmpty(),
                deviceId = sessionStore.deviceKey,
                liveKitRoomName = roomName,
                publishMic = publishMic,
            )
            if (result == LiveKitJoinResult.Joining) {
                _voiceError.value = null
            } else if (client.state == VoiceConnectionState.FAILED) {
                _voiceError.value = "Voice connection failed"
            }
            return result
        } finally {
            joiningRoom = null
        }
    }

    /** Room chhodo — IDLE ho to kuch nahi hota. */
    fun leave() {
        _singingGrade.value = null
        if (client.state == VoiceConnectionState.IDLE) return
        _voiceError.value = null
        client.leave()
    }

    /** Dikhaya gaya voice error saaf karo (UI notice ke baad). */
    fun dismissVoiceError() {
        _voiceError.value = null
    }

    /** Mic mute / unmute — engine ko forward. */
    fun setMicMuted(muted: Boolean) {
        client.setMicMuted(muted)
    }

    /** Speakerphone on / off — engine ko forward. */
    fun setSpeakerphoneOn(enabled: Boolean) {
        client.setSpeakerphoneOn(enabled)
    }

    /** Singing effects (bass / treble / echo) — engine ko forward. */
    fun setSingingEffects(bass: Float, treble: Float, echo: Float) {
        client.setSingingEffects(bass, treble, echo)
    }

    /** Seat lene / chhodne par mic publish / unpublish — engine ko forward. */
    fun setPublishingMic(publishing: Boolean) {
        client.setPublishingMic(publishing)
    }

    /** App band / sign-out par client release karo. */
    fun release() {
        scope.cancel()
        client.release()
    }
}
