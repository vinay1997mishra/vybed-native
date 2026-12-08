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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.vybed.app.ui.login.SupportedLanguages
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * The Flutter app's supported languages — one source: the login
 * [SupportedLanguages] list (`lib/i18n/vybed_localization.dart`,
 * `darkVibeXSupportedLanguages`): 8 languages. Arabic is the only
 * RTL one (`darkVibeXRtlLanguages`).
 */
object AppLanguages {
    val all: List<String>
        get() = SupportedLanguages

    private val rtl: Set<String> = setOf("Arabic")

    /** True for the RTL languages in the list (Arabic only). */
    fun isRtl(language: String): Boolean = language in rtl
}

/**
 * Language settings — Phase 8 (was a dead "comes in Phase 2" notice).
 * Dart parity (`LanguageSettingsScreen`): a radio list of the 8
 * languages; tapping one saves it at once (locally — [AppState]
 * persists it; the account sync happens with the backend later).
 *
 * The UI strings stay English in this build — only the preference is
 * stored. Full translated strings ship with the server-backed app.
 */
@Composable
fun LanguageSettingsScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val currentLanguage by appState.language.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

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
                    text = "Language",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your language is saved on this phone. The app screens stay in English in this build.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            AppLanguages.all.forEach { language ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            navGuard.tryNavigate {
                                appState.setLanguage(language)
                                notice("Language saved: $language (local only).")
                            }
                        }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentLanguage == language,
                        onClick = {
                            navGuard.tryNavigate {
                                appState.setLanguage(language)
                                notice("Language saved: $language (local only).")
                            }
                        },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = VybeDColors.Gold,
                            unselectedColor = VybeDColors.Muted,
                        ),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = language,
                            color = if (currentLanguage == language) {
                                VybeDColors.Gold
                            } else {
                                Color.White
                            },
                            fontSize = 15.sp,
                            fontWeight = if (currentLanguage == language) {
                                FontWeight.Black
                            } else {
                                FontWeight.SemiBold
                            },
                        )
                        if (AppLanguages.isRtl(language)) {
                            Text(
                                text = "Right-to-left",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
