package com.vybed.app.ui.call

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.voice.LiveKitJoinResult
import com.vybed.app.data.voice.VoiceController
import com.vybed.app.data.voice.liveKitRoomNameForCall
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * 1-to-1 direct-call screen (Batch 2, §3.3 rows 43-53, LOCAL ONLY).
 *
 * Flutter parity (`screens/direct_call_screen.dart:198`): glow avatar,
 * peer name, status text, mic / speaker / end buttons; `PopScope`
 * back→end-call guard. Differences, all deliberate:
 * - The call timer under the status line is a native addition (task
 *   spec — Flutter shows no timer).
 * - The avatar is [UserAvatar] (animated GIF DP, initial-letter tile
 *   fallback — never emoji), where Flutter shows a generic person
 *   glow icon (`TinniGlowIcon`).
 *
 * LiveKit wiring (2026-12-08): CONNECTED + joining hote hi voice
 * join hoti hai ([VoiceController.joinRoom], `call-<id>` room);
 * ENDED hote hi leave. Local-only app me phase CONNECTED kabhi nahi
 * banta (2 s `directCallStatus` poll Phase 4 ka hai), isliye join
 * ki koshish hi nahi hoti — dead call nahi hai. Mic / speaker /
 * End button engine ko bhi forward karte hain.
 *
 * Wiring is the coordinator's job (navigation entry point): this
 * screen takes its [store] (or creates one) and pops via [onClose]
 * — it never navigates itself.
 */
@Composable
fun DirectCallScreen(
    callId: String,
    peerName: String,
    peerAvatarUrl: String? = null,
    initialState: String = "ringing",
    onClose: () -> Unit,
    store: CallStore? = null,
    /** LiveKit wiring (2026-12-08): null = voice nahi. */
    voiceController: VoiceController? = null,
) {
    val callStore = store ?: remember { CallStore() }
    val uiState by callStore.state.collectAsState()

    LaunchedEffect(callId) {
        callStore.startOutgoing(
            callId = callId,
            peerName = peerName,
            peerAvatarUrl = peerAvatarUrl,
            initialState = initialState,
        )
    }

    // Call timer: one tick per second while connected and joined.
    LaunchedEffect(uiState.phase, uiState.joining) {
        while (uiState.phase == CallPhase.CONNECTED && !uiState.joining) {
            delay(1000L)
            callStore.tickSecond()
        }
    }

    // LiveKit voice join / leave (2026-12-08): CONNECTED + joining
    // hote hi join; ENDED hote hi leave. Join sirf tab hota hai jab
    // session + backend configured hon (VoiceController ka guard).
    LaunchedEffect(uiState.phase, uiState.joining) {
        val controller = voiceController ?: return@LaunchedEffect
        if (uiState.phase == CallPhase.CONNECTED && uiState.joining) {
            when (controller.joinRoom(liveKitRoomNameForCall(callId), publishMic = true)) {
                LiveKitJoinResult.Joining -> callStore.markVoiceJoined()
                LiveKitJoinResult.NotReady ->
                    callStore.markVoiceFailed(unavailable = !controller.isVoiceReady)
            }
        } else if (uiState.phase == CallPhase.ENDED) {
            controller.leave()
        }
    }

    // Screen band hote hi voice chhodo (safety net — leave idempotent hai).
    DisposableEffect(callId) {
        onDispose { voiceController?.leave() }
    }

    // Close request: 0 = pop now (End pressed), 700 ms = server
    // terminal state (`_closeSoon`).
    val closeAfter = uiState.closeAfterMillis
    LaunchedEffect(closeAfter) {
        if (closeAfter != null) {
            delay(closeAfter)
            onClose()
        }
    }

    // Back button ends the call — Flutter `PopScope(canPop: false)`.
    BackHandler(enabled = true) { callStore.endCall() }

    val micEnabled = canToggleMic(uiState)
    val speakerEnabled = canToggleSpeaker(uiState)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VybeDColors.PurpleDeep),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.weight(1f))
            // Peer glow avatar (Flutter `TinniGlowIcon`, 108 box).
            Box(
                modifier = Modifier
                    .size(108.dp)
                    .clip(CircleShape)
                    .border(2.dp, VybeDColors.Gold.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                UserAvatar(
                    imageUrl = uiState.peerAvatarUrl,
                    displayName = uiState.peerName,
                    modifier = Modifier.size(104.dp),
                    fontSize = 40.sp,
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = uiState.peerName,
                textAlign = TextAlign.Center,
                color = VybeDColors.Cream,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(7.dp))
            Text(
                text = callStatusText(uiState),
                color = VybeDColors.Muted,
                fontSize = 14.sp,
            )
            if (uiState.phase == CallPhase.CONNECTED) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = formatCallDuration(uiState.elapsedSeconds),
                    color = VybeDColors.Gold,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                CallCircleButton(
                    enabled = micEnabled,
                    contentDescription = if (uiState.micMuted) "Unmute" else "Mute",
                    onClick = {
                        callStore.toggleMic()
                        voiceController?.setMicMuted(callStore.state.value.micMuted)
                    },
                ) {
                    Icon(
                        imageVector = if (uiState.micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                CallCircleButton(
                    enabled = speakerEnabled,
                    contentDescription = if (uiState.speakerphoneOn) "Use earpiece" else "Use speaker",
                    onClick = {
                        callStore.toggleSpeaker()
                        voiceController?.setSpeakerphoneOn(callStore.state.value.speakerphoneOn)
                    },
                ) {
                    Icon(
                        imageVector = if (uiState.speakerphoneOn) Icons.Default.VolumeUp else Icons.Default.Hearing,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(28.dp))
                // End call — Flutter red 66 dp circle (`:261-278`).
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE53935))
                        .clickable(enabled = !uiState.ending) {
                        callStore.endCall()
                        voiceController?.leave()
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.CallEnd,
                        contentDescription = "End call",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(46.dp))
        }
    }
}

/** Round tonal button for mic / speaker (Flutter `IconButton.filledTonal`). */
@Composable
private fun CallCircleButton(
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(
                if (enabled) VybeDColors.PurpleLight else VybeDColors.PurpleMid.copy(alpha = 0.5f),
            )
            .clickable(
                enabled = enabled,
                onClickLabel = contentDescription,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
