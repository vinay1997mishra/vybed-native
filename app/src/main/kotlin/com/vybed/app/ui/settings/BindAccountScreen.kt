package com.vybed.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Bind Account screen — Phase 8 follow-up (Settings gaps).
 *
 * Flutter parity (`screens/settings_function_screens.dart`, BindAccountScreen):
 * shows the VybeD ID, the current sign-in account ("Google account linked"
 * vs "Email account"), a binding note, and a "Bind Google" button that is
 * disabled once Google is linked. The Flutter bind calls
 * `state.bindGoogleAccount()` (server); here [AppState.bindGoogle] flips
 * the local provider label — the server link syncs after the backend
 * connects, and the screen says so.
 */
@Composable
fun BindAccountScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val userId by appState.userId.collectAsState()
    val provider by appState.authProvider.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val isGoogleLinked = provider == "google"

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Bind Account",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid.copy(alpha = 0.55f))
                    .padding(16.dp),
            ) {
                Text(text = "VybeD ID", color = VybeDColors.Muted, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = userId ?: "—",
                    color = VybeDColors.Gold,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (isGoogleLinked) "Google account linked" else "Email account",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Linking your Google account keeps your VybeD ID safe if you change phones. The link syncs to the server after the backend connects.",
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = {
                    if (busy || isGoogleLinked) return@Button
                    navGuard.tryNavigate {
                        busy = true
                        val linked = appState.bindGoogle()
                        busy = false
                        notice(
                            if (linked) "Google account linked to your VybeD ID (local only)."
                            else "Google account is already linked.",
                        )
                    }
                },
                enabled = !isGoogleLinked && !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                    disabledContainerColor = VybeDColors.PurpleMid,
                    disabledContentColor = VybeDColors.Muted,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGoogleLinked) "Google linked" else "Bind Google",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
        }
    }
}
