package com.vybed.app.ui.call

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Call settings screen (Batch 2, §3.3 rows 58-61 + §3.2 rows 28, 36,
 * LOCAL ONLY).
 *
 * Flutter parity (`screens/call_settings_screen.dart`): mute-all
 * switch ("No incoming call rings or notifies you."), muted-people
 * list with Unmute, ringtone picker (tap → save + preview). The
 * speaker default, mic default and call-notifications toggles are
 * native-local additions (task spec — Flutter has no such settings;
 * its `DirectCallScreen` hard-codes speaker on, mic unmuted).
 *
 * LOCAL ONLY: every change writes to [CallSettingsStore] (local
 * SharedPreferences, ringtone also mirrored to the Flutter prefs
 * file so `VybeDMessagingService` keeps ringing the selected tone).
 * No server call is made here — at connect time the coordinator
 * syncs with `BackendApi.callMuteSettings` / `setCallMuteSettings` /
 * `mutedCallUsers` / `unmuteCallUser`.
 *
 * Wiring is the coordinator's job: this screen takes its [store]
 * and pops via [onBack] — it never navigates itself.
 */
@Composable
fun CallSettingsScreen(
    store: CallSettingsStore,
    onBack: () -> Unit,
) {
    val settings by store.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { CallRingtonePlayer(context) }
    var previewingId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            player.stop()
            player.release()
        }
    }

    fun selectRingtone(id: String) {
        val tone = callRingtoneForId(id)
        previewingId = tone.id
        player.preview(tone.id)
        store.setRingtoneId(tone.id)
        // Spinner shows while the preview plays (tone length, 5-8 s).
        scope.launch {
            delay(tone.durationMillis)
            if (previewingId == tone.id) previewingId = null
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Call settings",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Mute all calls (Flutter `:51-64`) ----
            CallToggleRow(
                title = "Mute all calls",
                subtitle = "No incoming call rings or notifies you.",
                checked = settings.muteAll,
                onCheckedChange = { store.setMuteAll(it) },
            )
            Spacer(modifier = Modifier.height(14.dp))

            // ---- Muted people (Flutter `:78-116`) ----
            CallSectionTitle(
                title = "Muted people",
                subtitle = "Calls from these people never ring or notify you.",
            )
            if (settings.mutedUsers.isEmpty()) {
                Text(
                    text = "Nobody muted. Mute a person from their chat or profile.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
            } else {
                for (user in settings.mutedUsers) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.VolumeOff,
                            contentDescription = null,
                            tint = VybeDColors.Gold,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.displayName,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (user.publicId.isNotEmpty()) {
                                Text(
                                    text = user.publicId,
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                        TextButton(onClick = { store.unmuteUser(user.id) }) {
                            Text(text = "Unmute")
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            // ---- Ringtone (Flutter `:118-161`) ----
            CallSectionTitle(
                title = "Ringtone",
                subtitle = "This tune rings when a call comes in.",
            )
            for (tone in CALL_RINGTONES) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectRingtone(tone.id) }
                        .padding(vertical = 12.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (settings.ringtoneId == tone.id) {
                            Icons.Default.RadioButtonChecked
                        } else {
                            Icons.Default.RadioButtonUnchecked
                        },
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = tone.name,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (previewingId == tone.id) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                            color = VybeDColors.Gold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Preview ${tone.name}",
                            tint = VybeDColors.Muted,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))

            // ---- Speaker / mic defaults (native-local additions) ----
            CallToggleRow(
                title = "Use speaker",
                subtitle = "Calls start on speaker by default.",
                checked = settings.speakerphoneDefault,
                onCheckedChange = { store.setSpeakerphoneDefault(it) },
            )
            CallToggleRow(
                title = "Start muted",
                subtitle = "Your microphone starts muted on calls.",
                checked = settings.micMutedDefault,
                onCheckedChange = { store.setMicMutedDefault(it) },
            )
            CallToggleRow(
                title = "Call notifications",
                subtitle = "Show incoming and missed call notifications.",
                checked = settings.callNotificationsEnabled,
                onCheckedChange = { store.setCallNotificationsEnabled(it) },
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/** Section heading (title + subtitle), same style as `ToggleRow`. */
@Composable
private fun CallSectionTitle(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = VybeDColors.Muted, fontSize = 12.sp)
    }
}

/** Gold switch row, same style as `SettingsScreen.ToggleRow`. */
@Composable
private fun CallToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VybeDColors.Muted, fontSize = 12.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = VybeDColors.Gold,
                uncheckedThumbColor = VybeDColors.Muted,
                uncheckedTrackColor = VybeDColors.PurpleMid,
            ),
        )
    }
}
