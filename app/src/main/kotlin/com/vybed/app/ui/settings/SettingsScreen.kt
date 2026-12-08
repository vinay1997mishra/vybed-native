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
import android.content.Context
import android.net.http.HttpResponseCache
import androidx.compose.ui.platform.LocalContext
import coil.Coil
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.call.CallSettingsScreen
import com.vybed.app.ui.call.CallSettingsStore
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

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
 * - Clear cache row — local only, actually clears the Coil image
 *   cache (memory + disk) and the HTTP response cache, then a notice.
 * - About row — opens [AboutScreen]: app name "VybeD", version local
 *   "1.0.0", local-build note, links to Language + Terms & Privacy.
 * - Sign out button — real: calls [AppState.signOut()] (contract).
 */
@Composable
fun SettingsScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currentLanguage by appState.language.collectAsState()
    val myUserId by appState.userId.collectAsState()

    // Phase 8: local sub-screens (MeScreen pattern) — "language" /
    // "terms" / "bind" / "blocklist" / "about" / null (Settings itself).
    // Back sets it to null.
    var openScreen by remember { mutableStateOf<String?>(null) }
    // Batch 2: 1-to-1 call settings store — declared BEFORE the
    // early-return `when` below, which uses it in the "calls" branch
    // (Kotlin locals must be declared before use).
    val callSettingsStore = remember { CallSettingsStore(context) }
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
            BlocklistScreen(
                navGuard,
                onBack = { openScreen = null },
                backendApi = appState.backendApi(),
                myUserId = myUserId,
            )
            return
        }
        // Batch 2: 1-to-1 call settings (mute all / ringtone).
        "calls" -> {
            CallSettingsScreen(
                store = callSettingsStore,
                onBack = { openScreen = null },
            )
            return
        }
        "about" -> {
            AboutScreen(
                navGuard = navGuard,
                onBack = { openScreen = null },
                onOpenScreen = { openScreen = it },
            )
            return
        }
    }

    // Local-only toggle state — never leaves the phone.
    // Batch 2 part 4: the single "Notifications" switch is replaced
    // by the five granular Flutter toggles
    // (`settings_function_screens.dart` MessageNotificationScreen):
    // messages / rooms / sound / vibration / floating-only-in-room,
    // persisted in prefs under the same keys as Flutter.
    val notificationStore = remember { NotificationSettingsStore(context) }
    var notificationStates by remember {
        mutableStateOf(NOTIFICATION_TOGGLES.associate { it.key to notificationStore.isEnabled(it.key) })
    }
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

            // ---- Notifications (five granular toggles, Flutter
            // parity — persisted locally, same keys as Flutter) ----
            Text(
                text = "Notifications",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            for (toggle in NOTIFICATION_TOGGLES) {
                ToggleRow(
                    title = toggle.title,
                    subtitle = toggle.subtitle,
                    checked = notificationStates[toggle.key] ?: toggle.defaultValue,
                    onCheckedChange = { enabled ->
                        notificationStore.setEnabled(toggle.key, enabled)
                        notificationStates = notificationStates + (toggle.key to enabled)
                    },
                )
            }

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

            // ---- Call settings row (Batch 2: mute all / ringtone) ----
            SettingsRow(
                title = "Call settings",
                value = "Mute calls, ringtone",
                onClick = {
                    navGuard.tryNavigate { openScreen = "calls" }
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

            // ---- Clear cache row (local only, actually clears) ----
            SettingsRow(
                title = "Clear cache",
                value = "Image + web cache (local)",
                onClick = {
                    navGuard.tryNavigate {
                        if (clearLocalCaches(context)) {
                            notice("Cache cleared (local).")
                        } else {
                            notice("Cache could not be cleared.")
                        }
                    }
                },
            )

            // ---- About row ----
            SettingsRow(
                title = "About",
                value = "VybeD $APP_VERSION_LOCAL",
                onClick = {
                    navGuard.tryNavigate { openScreen = "about" }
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

/**
 * Actually clears the local caches: the Coil image cache (memory +
 * disk — avatars, gift and store images) and the HTTP response cache
 * the SVGA parser uses. Returns false only when both clears fail.
 */
private fun clearLocalCaches(context: Context): Boolean {
    var cleared = false
    runCatching {
        val loader = Coil.imageLoader(context)
        loader.memoryCache?.clear()
        loader.diskCache?.clear()
        cleared = true
    }
    runCatching {
        HttpResponseCache.getInstalled()?.delete()
        cleared = true
    }
    return cleared
}

/**
 * About page (Part C, G8) — a real small page instead of a snackbar:
 * app name, local version, local-build note, and rows to the
 * Language + Terms & Privacy screens that already live in Settings.
 */
@Composable
private fun AboutScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    onOpenScreen: (String) -> Unit,
) {
    BackHandler { onBack() }
    Scaffold(containerColor = Color.Transparent) { padding ->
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
                    text = "About",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "VybeD",
                color = VybeDColors.Gold,
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Version $APP_VERSION_LOCAL (local build)",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Local build — no backend connected yet. Your profile, " +
                    "coins, gifts and chats live only on this phone and are " +
                    "never sent anywhere.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))
            SettingsRow(
                title = "Language",
                value = "App language",
                onClick = { navGuard.tryNavigate { onOpenScreen("language") } },
            )
            SettingsRow(
                title = "Terms & Privacy",
                value = "Local summary",
                onClick = { navGuard.tryNavigate { onOpenScreen("terms") } },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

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
