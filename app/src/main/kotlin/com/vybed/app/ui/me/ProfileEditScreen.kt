package com.vybed.app.ui.me

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldDefaults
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
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Profile edit screen — LOCAL ONLY (LOCAL PLACEHOLDER — backend later).
 *
 * Dart parity (`screens/personal_profile_screen.dart`): avatar, display
 * name, date of birth, country, gender, language. This native port:
 *
 * - Avatar circle: initial letter inside a gold frame ring (same as the
 *   Me header). No avatar upload yet — avatar stays local-only until
 *   the avatar work lands.
 * - Display name field: prefilled from [AppState.displayName].
 * - Date of birth field: free text, "YYYY-MM-DD" hint.
 * - Country / gender / language rows: LOCAL pickers (option dialogs);
 *   the choice is kept locally and saved with the profile via
 *   [AppState.applyLocalProfile] (local only, "vybed_local" prefs).
 * - Save: calls [AppState.applyLocalProfile] (local only, writes to the
 *   "vybed_local" prefs) + notice "Profile saved locally". Nothing is
 *   sent to any server.
 * - Cancel / back: discards edits and returns to Me.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was): Save
 * also pushes the profile to the server via
 * [AppState.syncProfileToServer] (`saveUserProfile` +
 * `setUserLanguage`). A failed push never undoes the local save —
 * the notice then says the profile was saved on this phone and the
 * server sync failed (generic text, never raw JSON).
 */
@Composable
fun ProfileEditScreen(
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val displayName by appState.displayName.collectAsState()

    var name by remember(displayName) { mutableStateOf(displayName ?: "") }
    var dateOfBirth by remember { mutableStateOf("") }
    // Local pickers (Phase 4): AppState stores country / gender /
    // language in local prefs but exposes no flows for them yet, so
    // these start as local placeholders and are picked here.
    var countryName by remember { mutableStateOf(COUNTRY_NAME_PLACEHOLDER) }
    var gender by remember { mutableStateOf<String?>(null) }
    var language by remember { mutableStateOf(LANGUAGE_PLACEHOLDER) }
    // Which picker dialog is open: "country" / "gender" / "language" / null.
    var picker by remember { mutableStateOf<String?>(null) }

    BackHandler { if (picker != null) picker = null else onBack() }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // Local option-picker dialog (country / gender / language).
    val openPicker = picker
    if (openPicker != null) {
        val (title, options, current, onPick) = when (openPicker) {
            "country" -> Quadruple(
                "Country",
                COUNTRY_OPTIONS.map { it.second },
                countryName,
            ) { picked: String ->
                countryName = picked
                picker = null
            }
            "gender" -> Quadruple(
                "Gender",
                GENDER_OPTIONS,
                gender,
            ) { picked: String ->
                gender = picked
                picker = null
            }
            else -> Quadruple(
                "Language",
                LANGUAGE_OPTIONS,
                language,
            ) { picked: String ->
                language = picked
                picker = null
            }
        }
        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(title, color = Color.White) },
            text = {
                Column {
                    for (option in options) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    navGuard.tryNavigate { onPick(option) }
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (current == option) "●  $option" else "○  $option",
                                color = if (current == option) VybeDColors.Gold else Color.White,
                                fontSize = 15.sp,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picker = null }) {
                    Text("Close", color = VybeDColors.Gold)
                }
            },
            containerColor = VybeDColors.PurpleMid,
        )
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
                    text = "Edit profile",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Avatar circle (GIF DP: image when the backend delivers
            // an avatar URL, initial tile until then — gold frame ring) ----
            UserAvatar(
                imageUrl = null,
                displayName = name,
                modifier = Modifier
                    .size(88.dp)
                    .clickable {
                        navGuard.tryNavigate {
                            notice("Avatar photos are not available yet.")
                        }
                    },
                fontSize = 36.sp,
                border = BorderStroke(2.dp, VybeDColors.Gold),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Avatar photos are not available yet",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Display name field ----
            Text(
                text = "Display name",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Your display name", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = editFieldColors(),
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Date of birth field ----
            Text(
                text = "Date of birth",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = { dateOfBirth = it },
                placeholder = { Text("YYYY-MM-DD", color = VybeDColors.Muted) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = editFieldColors(),
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Country / gender / language rows (local pickers) ----
            EditRow(
                label = "Country",
                value = countryName,
                onClick = {
                    navGuard.tryNavigate { picker = "country" }
                },
            )
            EditRow(
                label = "Gender",
                value = gender ?: "Not set",
                onClick = {
                    navGuard.tryNavigate { picker = "gender" }
                },
            )
            EditRow(
                label = "Language",
                value = language,
                onClick = {
                    navGuard.tryNavigate { picker = "language" }
                },
            )
            Spacer(modifier = Modifier.height(24.dp))

            // ---- Save (local only) + Cancel ----
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable {
                            navGuard.tryNavigate { onBack() }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Cancel",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.Gold)
                        .clickable {
                            navGuard.tryNavigate {
                                // LOCAL PLACEHOLDER — backend later: saves
                                // to local prefs only, nothing is sent.
                                val savedName = name.trim()
                                val savedDob = dateOfBirth.trim()
                                val savedCountryCode = COUNTRY_OPTIONS.firstOrNull { it.second == countryName }?.first
                                    ?: COUNTRY_CODE_PLACEHOLDER
                                appState.applyLocalProfile(
                                    displayName = savedName,
                                    dateOfBirth = savedDob,
                                    countryCode = savedCountryCode,
                                    countryName = countryName,
                                    gender = gender,
                                    language = language,
                                )
                                if (backendApi != null) {
                                    // Batch 1e wiring: push to the
                                    // server too; a failed push never
                                    // undoes the local save above.
                                    scope.launch {
                                        val synced = appState.syncProfileToServer(
                                            displayName = savedName,
                                            dateOfBirth = savedDob,
                                            countryCode = savedCountryCode,
                                            countryName = countryName,
                                            flagEmoji = null,
                                            gender = gender,
                                            language = language,
                                        )
                                        notice(
                                            if (synced) {
                                                "Profile saved."
                                            } else {
                                                "Profile saved on this phone — server sync failed."
                                            },
                                        )
                                    }
                                } else {
                                    notice("Profile saved locally.")
                                }
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Save",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Local placeholder country — AppState exposes no country flow yet. */
private const val COUNTRY_CODE_PLACEHOLDER: String = "IN"

/** Local placeholder country — AppState exposes no country flow yet. */
private const val COUNTRY_NAME_PLACEHOLDER: String = "India"

/** Local placeholder language — AppState exposes no language flow yet. */
private const val LANGUAGE_PLACEHOLDER: String = "English"

/** Local picker options (code to name) for the country picker. */
private val COUNTRY_OPTIONS: List<Pair<String, String>> = listOf(
    "IN" to "India",
    "PK" to "Pakistan",
    "BD" to "Bangladesh",
    "NP" to "Nepal",
    "US" to "United States",
    "GB" to "United Kingdom",
    "AE" to "UAE",
    "CA" to "Canada",
    "AU" to "Australia",
)

/** Local picker options for the gender picker. */
private val GENDER_OPTIONS: List<String> = listOf(
    "Male",
    "Female",
    "Other",
    "Prefer not to say",
)

/** Local picker options for the language picker. */
private val LANGUAGE_OPTIONS: List<String> = listOf(
    "English",
    "Hindi",
)

/** Four values for the picker dialog: title, options, current, onPick. */
private data class Quadruple(
    val title: String,
    val options: List<String>,
    val current: String?,
    val onPick: (String) -> Unit,
)

@Composable
private fun editFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    focusedContainerColor = VybeDColors.PurpleMid,
    unfocusedContainerColor = VybeDColors.PurpleMid,
    focusedIndicatorColor = VybeDColors.Gold,
    unfocusedIndicatorColor = VybeDColors.PurpleLight,
    cursorColor = VybeDColors.Gold,
)

@Composable
private fun EditRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = VybeDColors.Muted, fontSize = 14.sp)
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = VybeDColors.Muted,
        )
    }
}
