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
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vybed.app.data.api.ApiClient
import com.vybed.app.data.prefs.AppPrefs
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.home.HomeShell
import com.vybed.app.ui.login.LoginScreen
import com.vybed.app.ui.login.LoginViewModel
import com.vybed.app.ui.theme.VybeDColors
import com.vybed.app.ui.theme.VybeDTheme

/**
 * App root — mirrors the Dart `VybeDApp` (`vybed_app.dart`):
 *
 * - On launch, restores the persisted session once (`AppState.restoreSession`,
 *   Dart `_restorePersistedSession`); while that runs, a purple splash with
 *   a loader shows (Dart shows a loader while `isInitializing`).
 * - Not authenticated -> [LoginScreen]; authenticated -> [HomeShell].
 * - A login whose server response says profile setup is due also stays on
 *   [LoginScreen] (Dart: `!isAuthenticated || needsProfileSetup`).
 *
 * The single [BackendApi] instance is built here once via
 * `ApiClient.create(AppPrefs(...))` (contract) and passed down to the login
 * and home screens. If MainActivity / the data layer ends up owning the
 * api instance instead, swap this one line.
 *
 * Called by MainActivity (built by a parallel worker) — this file does not
 * touch MainActivity.
 */
@Composable
fun VybeDApp(appState: AppState) {
    val context = LocalContext.current
    val api = remember { ApiClient.create(AppPrefs(context.applicationContext)) }
    val loginViewModel: LoginViewModel = viewModel(
        factory = LoginViewModel.factory(api, appState),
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
                    HomeShell(appState = appState, api = api)
                }
            }
        }
    }
}
