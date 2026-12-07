package com.vybed.app.ui.me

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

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
 * - Date of birth field: free text, "YYYY-MM-DD" hint (no date picker
 *   wired yet — Phase 2).
 * - Country / gender / language rows: show the local placeholder value;
 *   tap = notice, the pickers come in Phase 2. AppState stores these in
 *   local prefs but exposes no flows for them yet, so the rows show
 *   local placeholders.
 * - Save: calls [AppState.applyLocalProfile] (local only, writes to the
 *   "vybed_local" prefs) + notice "Profile saved locally". Nothing is
 *   sent to any server.
 * - Cancel / back: discards edits and returns to Me.
 */
@Composable
fun ProfileEditScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val displayName by appState.displayName.collectAsState()

    var name by remember(displayName) { mutableStateOf(displayName ?: "") }
    var dateOfBirth by remember { mutableStateOf("") }
    // LOCAL PLACEHOLDER — backend later: AppState stores country /
    // gender / language in local prefs but exposes no flows for them
    // yet, so these start as local placeholders.
    val countryCode by remember { mutableStateOf(COUNTRY_CODE_PLACEHOLDER) }
    val countryName by remember { mutableStateOf(COUNTRY_NAME_PLACEHOLDER) }
    val gender by remember { mutableStateOf<String?>(null) }
    val language by remember { mutableStateOf(LANGUAGE_PLACEHOLDER) }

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
                    text = "Edit profile",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Avatar circle (initial letter, gold frame ring) ----
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.PurpleMid)
                    .border(2.dp, VybeDColors.Gold, CircleShape)
                    .clickable {
                        navGuard.tryNavigate {
                            notice("Avatar upload comes in Phase 2.")
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = name.firstOrNull()?.uppercase() ?: "?",
                    color = VybeDColors.Gold,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Tap avatar to change (coming soon)",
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

            // ---- Country / gender / language rows (pickers in Phase 2) ----
            EditRow(
                label = "Country",
                value = countryName,
                onClick = {
                    navGuard.tryNavigate {
                        notice("Country picker comes in Phase 2.")
                    }
                },
            )
            EditRow(
                label = "Gender",
                value = gender ?: "Not set",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Gender picker comes in Phase 2.")
                    }
                },
            )
            EditRow(
                label = "Language",
                value = language,
                onClick = {
                    navGuard.tryNavigate {
                        notice("Language settings come in Phase 2.")
                    }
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
                                appState.applyLocalProfile(
                                    displayName = name.trim(),
                                    dateOfBirth = dateOfBirth.trim(),
                                    countryCode = countryCode,
                                    countryName = countryName,
                                    gender = gender,
                                    language = language,
                                )
                                notice("Profile saved locally.")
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
