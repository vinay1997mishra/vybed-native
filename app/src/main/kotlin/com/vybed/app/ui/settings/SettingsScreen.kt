package com.vybed.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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

/**
 * Settings screen — LOCAL ONLY (LOCAL PLACEHOLDER — backend later).
 *
 * Dart parity (`screens/app_settings_screen.dart`): notifications,
 * language, about, feedback, sign out. This native port keeps only
 * what works locally right now:
 *
 * - Notifications toggle — local state only, nothing is registered
 *   anywhere (no FCM / no server yet).
 * - Privacy / FLAG_SECURE toggle — local state only; it does NOT set
 *   FLAG_SECURE on any window yet (Phase 2).
 * - Language row — opens [LanguageSettingsScreen] (Phase 8): the
 *   Flutter 8-language list, saved locally via [AppState.language].
 * - Terms & Privacy row — opens [TermsPrivacyScreen] (Phase 8, local
 *   summary; the full text ships with the server-backed app).
 * - Clear cache row — local only, tap = notice "Cache cleared (local)".
 * - About row — app name "VybeD", version local "1.0.0".
 * - Sign out button — real: calls [AppState.signOut()] (contract).
 */
@Composable
fun SettingsScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentLanguage by appState.language.collectAsState()

    // Phase 8: local sub-screens (MeScreen pattern) — "language" /
    // "terms" / "bind" / "blocklist" / null (Settings itself). Back sets it to null.
    var openScreen by remember { mutableStateOf<String?>(null) }
    when (openScreen) {
        "language" -> {
            LanguageSettingsScreen(appState, navGuard) { openScreen = null }
            return
        }
        "terms" -> {
            TermsPrivacyScreen(navGuard) { openScreen = null }
            return
        }
        "bind" -> {
            BindAccountScreen(appState, navGuard) { openScreen = null }
            return
        }
        "blocklist" -> {
            BlocklistScreen(navGuard) { openScreen = null }
            return
        }
    }

    // Local-only toggle state — never leaves the phone.
    var notificationsEnabled by remember { mutableStateOf(true) }
    var privacySecureEnabled by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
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
                    text = "Settings",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Notifications toggle (local state only) ----
            ToggleRow(
                title = "Notifications",
                subtitle = "Message and room notifications",
                checked = notificationsEnabled,
                onCheckedChange = { notificationsEnabled = it },
            )

            // ---- Privacy / FLAG_SECURE toggle (local state only) ----
            ToggleRow(
                title = "Privacy screen",
                subtitle = "Hide app content in recent apps (FLAG_SECURE)",
                checked = privacySecureEnabled,
                onCheckedChange = { privacySecureEnabled = it },
            )

            // ---- Language row (Phase 8: real picker, real value) ----
            SettingsRow(
                title = "Language",
                value = currentLanguage,
                onClick = {
                    navGuard.tryNavigate { openScreen = "language" }
                },
            )

            // ---- Bind Account row (Phase 8 follow-up: Google link, local) ----
            SettingsRow(
                title = "Bind account",
                value = "Link Google to your VybeD ID",
                onClick = {
                    navGuard.tryNavigate { openScreen = "bind" }
                },
            )

            // ---- Blocklist row (Phase 8 follow-up: local list + unblock) ----
            SettingsRow(
                title = "Blocklist",
                value = "Blocked users",
                onClick = {
                    navGuard.tryNavigate { openScreen = "blocklist" }
                },
            )

            // ---- Terms & Privacy row (Phase 8: local summary screen) ----
            SettingsRow(
                title = "Terms & Privacy",
                value = "Local summary",
                onClick = {
                    navGuard.tryNavigate { openScreen = "terms" }
                },
            )

            // ---- Clear cache row (local only) ----
            SettingsRow(
                title = "Clear cache",
                value = "Local only",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Cache cleared (local).")
                    }
                },
            )

            // ---- About row ----
            SettingsRow(
                title = "About",
                value = "VybeD $APP_VERSION_LOCAL",
                onClick = {
                    navGuard.tryNavigate {
                        notice("VybeD $APP_VERSION_LOCAL (local build).")
                    }
                },
            )

            Spacer(modifier = Modifier.height(24.dp))

            // ---- Sign out (real — AppState.signOut is in the contract) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Danger.copy(alpha = 0.14f))
                    .clickable {
                        navGuard.tryNavigate { appState.signOut() }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sign out",
                    color = VybeDColors.Danger,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Local app version — no build-version API wired yet. */
private const val APP_VERSION_LOCAL: String = "1.0.0"

@Composable
private fun ToggleRow(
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

@Composable
private fun SettingsRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(value, color = VybeDColors.Muted, fontSize = 12.sp)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = VybeDColors.Muted,
        )
    }
}
