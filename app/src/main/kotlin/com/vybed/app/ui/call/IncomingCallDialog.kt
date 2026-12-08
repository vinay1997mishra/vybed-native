package com.vybed.app.ui.call

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * Incoming-call dialog (Batch 2, §3.1 rows 6-9 + §3.3 rows 56-57,
 * LOCAL ONLY).
 *
 * Flutter parity (`screens/messages_screen.dart:122-210`): title row
 * (call icon + "Incoming call"), "$callerName is calling you.",
 * Refuse (outlined, end icon) / Accept (filled, call icon),
 * `barrierDismissible: false`, the selected ringtone rings while the
 * dialog waits, and the 45 s ring deadline auto-refuses (remaining
 * time from the call's `created_at`, clamped 5 s..45 s).
 *
 * LOCAL ONLY: the dialog takes the already-fetched [IncomingCall] and
 * the selected [ringtoneId]; the 5 s poll that finds the call
 * (`_checkIncomingCall`, `LivePolls.INBOX`) and the
 * `respondDirectCall` send are the coordinator's connect-time job —
 * this dialog only reports the user's choice via [onAccept] /
 * [onDecline] and stops its own ringtone when it goes away.
 * The caller drives the deadline with [IncomingCallStore.expire] or
 * relies on this dialog's own timer (both use [remainingRingMillis]).
 *
 * @param call the ringing call (caller name + `created_at` deadline).
 * @param ringtoneId selected caller tune id (default `classic`).
 * @param onAccept user tapped Accept — answer the call.
 * @param onDecline user tapped Refuse, or the 45 s deadline expired.
 */
@Composable
fun IncomingCallDialog(
    call: IncomingCall,
    ringtoneId: String = DEFAULT_CALL_RINGTONE_ID,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
) {
    val context = LocalContext.current
    val player = remember(call.callId) { CallRingtonePlayer(context) }

    // Ring the caller tune while the dialog waits; stop the moment
    // the call is answered, refused or expires (Flutter `:142,190`).
    DisposableEffect(call.callId) {
        player.start(ringtoneId)
        onDispose {
            player.stop()
            player.release()
        }
    }

    // 45 s ring deadline — auto-refuse when the window ends
    // (Flutter `ringTimer`, `:165-173`).
    LaunchedEffect(call.callId) {
        delay(remainingRingMillis(call.createdAtMillis, System.currentTimeMillis()))
        onDecline()
    }

    AlertDialog(
        onDismissRequest = { /* barrierDismissible: false */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
        icon = {
            Icon(
                imageVector = Icons.Default.Call,
                contentDescription = null,
                tint = VybeDColors.Gold,
            )
        },
        title = { Text(text = "Incoming call") },
        text = { Text(text = "${call.callerName} is calling you.") },
        confirmButton = {
            Button(onClick = onAccept) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Accept")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDecline) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Refuse")
            }
        },
    )
}

/**
 * Host helper: shows [IncomingCallDialog] for the open call in
 * [store] and routes the choice back through the store. The
 * coordinator observes the returned call from [IncomingCallStore.accept]
 * / [IncomingCallStore.decline] and sends `respondDirectCall` at
 * connect time (or pushes `DirectCallScreen` locally on accept).
 */
@Composable
fun IncomingCallHost(
    store: IncomingCallStore,
    ringtoneId: String = DEFAULT_CALL_RINGTONE_ID,
    onAccepted: (IncomingCall) -> Unit,
) {
    val uiState = store.state.collectAsState()
    val call = uiState.value.call
    if (uiState.value.open && call != null) {
        IncomingCallDialog(
            call = call,
            ringtoneId = ringtoneId,
            onAccept = {
                store.accept()?.let(onAccepted)
            },
            onDecline = { store.decline() },
        )
    }
}
