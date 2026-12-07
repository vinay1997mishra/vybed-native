package com.vybed.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.home.HomeShell
import com.vybed.app.ui.login.LoginScreen
import com.vybed.app.ui.login.LoginViewModel
import com.vybed.app.ui.theme.VybeDColors
import com.vybed.app.ui.theme.VybeDTheme

/**
 * App root — mirrors the Dart `VybeDApp` (`vybed_app.dart`):
 *
 * - On launch, restores the persisted LOCAL session once
 *   (`AppState.restoreSession`, Dart `_restorePersistedSession`);
 *   while that runs, a purple splash with a loader shows (Dart shows
 *   a loader while `isInitializing`).
 * - Not authenticated -> [LoginScreen]; authenticated -> [HomeShell].
 * - A login whose local state says profile setup is due also stays on
 *   [LoginScreen] (Dart: `!isAuthenticated || needsProfileSetup`).
 *
 * APP-ONLY (2026-12-07 — Mr. Wrong: "Sirf app banega abhi bas, na
 * backend na server"): no backend client or prefs object is built here.
 * [AppState] is local-only (SharedPreferences "vybed_local") and is
 * built once by MainActivity and passed in. The backend code is
 * parked in `parked-backend/` (gitignored, local only).
 *
 * Called by MainActivity — this file does not touch MainActivity.
 */
@Composable
fun VybeDApp(appState: AppState) {
    val loginViewModel: LoginViewModel = viewModel(
        factory = LoginViewModel.factory(appState),
    )

    val isAuthenticated by appState.isAuthenticated.collectAsState()
    val loginState by loginViewModel.uiState.collectAsState()
    var restoring by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        runCatching { appState.restoreSession() }
        restoring = false
    }

    VybeDTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep),
        ) {
            when {
                restoring -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = VybeDColors.Gold)
                    }
                }
                !isAuthenticated || loginState.needsProfileSetup -> {
                    LoginScreen(viewModel = loginViewModel, appState = appState)
                }
                else -> {
                    HomeShell(appState = appState)
                }
            }
        }
    }
}
