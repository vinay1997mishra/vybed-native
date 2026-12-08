package com.vybed.app.ui.me

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.components.UserAvatar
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
    val context = LocalContext.current

    val displayName by appState.displayName.collectAsState()

    // Batch 2 part 4: cover photo + bio + media tiles + 3-change
    // limits (Flutter `personal_profile_screen.dart` + `app_state.dart`
    // :141–143). Bio, media URIs, change counts and last-saved values
    // live in `ProfileEditStore` (local prefs only — the picked photos
    // are never uploaded).
    val editStore = remember { ProfileEditStore(context) }

    var name by remember(displayName) { mutableStateOf(displayName ?: "") }
    // R4 F17: prefilled from the last saved DOB, falling back to the
    // signup DOB (see ProfileEditStore.savedDob) — never an empty
    // "YYYY-MM-DD" placeholder when signup already saved one.
    var dateOfBirth by remember { mutableStateOf(editStore.savedDob() ?: "") }
    // Local pickers (Phase 4): AppState stores country / gender /
    // language in local prefs but exposes no flows for them yet, so
    // these start from the last saved values and are picked here.
    var countryName by remember {
        mutableStateOf(editStore.savedCountry() ?: COUNTRY_NAME_PLACEHOLDER)
    }
    var gender by remember { mutableStateOf(editStore.savedGender()) }
    var language by remember { mutableStateOf(LANGUAGE_PLACEHOLDER) }
    // Which picker dialog is open: "country" / "gender" / "language" / null.
    var picker by remember { mutableStateOf<String?>(null) }
    var bio by remember { mutableStateOf(editStore.bio()) }
    var coverUri by remember { mutableStateOf(editStore.mediaUri("cover")) }
    var mediaUris by remember {
        mutableStateOf(
            PROFILE_MEDIA_SLOTS
                .filter { it.slot != "cover" }
                .associate { it.slot to editStore.mediaUri(it.slot) },
        )
    }
    var ageCount by remember { mutableStateOf(editStore.ageChangeCount()) }
    var countryCount by remember { mutableStateOf(editStore.countryChangeCount()) }
    var genderCount by remember { mutableStateOf(editStore.genderChangeCount()) }

    // One photo picker for cover + media tiles: `pendingSlot` says
    // which tile the next pick fills. `notice` is declared here —
    // before the launcher that calls it (Kotlin locals must be
    // declared before use).
    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }
    var pendingSlot by remember { mutableStateOf<String?>(null) }
    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        val slot = pendingSlot ?: return@rememberLauncherForActivityResult
        pendingSlot = null
        if (uri != null) {
            val uriString = uri.toString()
            if (slot == "cover") {
                coverUri = uriString
            } else {
                mediaUris = mediaUris + (slot to uriString)
            }
            editStore.setMediaUri(slot, uriString)
            notice("Photo saved locally.")
        }
    }

    BackHandler { if (picker != null) picker = null else onBack() }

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

            // ---- Cover photo (Flutter slot `cover`, 1600×1000) ----
            Text(
                text = "Cover photo",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable {
                        navGuard.tryNavigate {
                            pendingSlot = "cover"
                            mediaPicker.launch("image/*")
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (coverUri != null) {
                    AsyncImage(
                        model = coverUri,
                        contentDescription = "Cover photo",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text("Add cover photo", color = VybeDColors.Muted, fontSize = 14.sp)
                }
            }
            if (coverUri != null) {
                Row {
                    TextButton(
                        onClick = {
                            coverUri = null
                            editStore.setMediaUri("cover", null)
                        },
                    ) { Text("Remove cover photo", color = VybeDColors.Gold) }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = {
                            pendingSlot = "cover"
                            mediaPicker.launch("image/*")
                        },
                    ) { Text("Change cover", color = Color.White) }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Bio (Flutter `maxLength: 160`, `maxLines: 3`) ----
            Text(
                text = "Bio",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(PROFILE_BIO_MAX_LENGTH) },
                placeholder = { Text("Tell people about yourself", color = VybeDColors.Muted) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth(),
                colors = editFieldColors(),
            )
            Text(
                text = "${bio.length}/$PROFILE_BIO_MAX_LENGTH",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Media tiles (Flutter `life_1` / `travel` / `life_2`
            // / `life_3`): tap to pick a photo, X to remove it. ----
            Text(
                text = "Photos",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                for (slot in PROFILE_MEDIA_SLOTS.filter { it.slot != "cover" }) {
                    val uri = mediaUris[slot.slot]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .clickable {
                                    navGuard.tryNavigate {
                                        pendingSlot = slot.slot
                                        mediaPicker.launch("image/*")
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (uri != null) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = slot.label,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(VybeDColors.Danger)
                                        .clickable {
                                            mediaUris = mediaUris + (slot.slot to null)
                                            editStore.setMediaUri(slot.slot, null)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add ${slot.label}",
                                    tint = VybeDColors.Muted,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = slot.label,
                            color = VybeDColors.Muted,
                            fontSize = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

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
            // 3-change limit (Flutter `app_state.dart:141`): at 0 the
            // field locks (lock icon, no editing).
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
                enabled = canChangeField(ageCount),
                trailingIcon = {
                    if (!canChangeField(ageCount)) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "No changes left",
                            tint = VybeDColors.Muted,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = editFieldColors(),
            )
            Text(
                text = "${changesRemaining(ageCount)} changes left",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Country / gender / language rows (local pickers) ----
            // Country and gender share the 3-change limit; a locked row
            // shows a lock icon and does not open its picker.
            EditRow(
                label = "Country",
                value = countryName,
                subtitle = "${changesRemaining(countryCount)} changes left",
                locked = !canChangeField(countryCount),
                onClick = {
                    navGuard.tryNavigate { picker = "country" }
                },
            )
            EditRow(
                label = "Gender",
                value = gender ?: "Not set",
                subtitle = "${changesRemaining(genderCount)} changes left",
                locked = !canChangeField(genderCount),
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
                                // Batch 2 part 4: bio + change counts.
                                // A change only counts when the saved
                                // value actually differs (Flutter parity).
                                editStore.setBio(bio)
                                editStore.recordAgeChange(savedDob, editStore.savedDob())
                                editStore.setSavedDob(savedDob)
                                editStore.recordCountryChange(countryName, editStore.savedCountry())
                                editStore.setSavedCountry(countryName)
                                editStore.recordGenderChange(gender, editStore.savedGender())
                                editStore.setSavedGender(gender)
                                ageCount = editStore.ageChangeCount()
                                countryCount = editStore.countryChangeCount()
                                genderCount = editStore.genderChangeCount()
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
private fun EditRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    subtitle: String? = null,
    locked: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !locked, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            if (subtitle != null) {
                Text(subtitle, color = VybeDColors.Muted, fontSize = 11.sp)
            }
        }
        Text(value, color = VybeDColors.Muted, fontSize = 14.sp)
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = if (locked) Icons.Default.Lock else Icons.Default.ChevronRight,
            contentDescription = if (locked) "Locked" else null,
            tint = VybeDColors.Muted,
        )
    }
}
