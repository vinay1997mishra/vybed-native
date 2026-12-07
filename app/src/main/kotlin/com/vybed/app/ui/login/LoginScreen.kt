package com.vybed.app.ui.login

import android.app.Activity
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.rememberNavGuard
import com.vybed.app.ui.settings.TermsPrivacyScreen
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Login screen — mirrors the Dart `LoginScreen` (`login_screen.dart`):
 *
 * - "Continue with Google" (LOCAL PLACEHOLDER — backend later: no
 *   Credential Manager call, no token — just a local sign-in).
 * - "Email / Gmail Login" dialog: email + password, with "Reset password"
 *   and "Create Email ID" actions.
 * - Create Email ID: profile form FIRST (name, DOB, country, gender,
 *   language, avatar, terms), then email -> OTP (6-digit, any code
 *   accepted locally) -> password (min 8, confirmed) -> account created.
 * - Profile-setup form after a first login (same fields, Dart parity).
 * - Language selector (Dart's 8 supported languages).
 * - Loading + error states; error banner like the Dart screen.
 *
 * Gaps vs Dart (all marked TODO in code):
 * - Profile SAVE is local now (`AppState.applyLocalProfile`) — no
 *   server call until the backend lands.
 * - Reset password (Phase 8) and Terms & Privacy (Phase 8): local
 *   screens now — no server, OTP is any 6 digits, nothing is stored.
 * - Avatar upload comes with the backend: the photo is picked and kept
 *   locally for now. Camera capture needs FileProvider wiring (Phase 2);
 *   Gallery works now.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    appState: AppState,
) {
    val uiState by viewModel.uiState.collectAsState()
    // Dart _hydrateProfileFields parity: prefill the name from the
    // session when the account already has one (AppState contract
    // exposes displayName; DOB/country/gender are NOT exposed as
    // StateFlows, so they cannot be hydrated).
    val sessionDisplayName by appState.displayName.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navGuard = rememberNavGuard()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // ---- profile-form state (Dart _LoginScreenState parity) ----
    var name by remember { mutableStateOf("") }
    LaunchedEffect(sessionDisplayName) {
        val prefill = sessionDisplayName
        if (name.isEmpty() &&
            !prefill.isNullOrBlank() &&
            prefill != "VybeD User"
        ) {
            name = prefill
        }
    }
    var dobMillis by remember { mutableStateOf<Long?>(defaultDobMillis()) }
    var selectedCountry by remember { mutableStateOf<Country?>(null) }
    var selectedGender by remember { mutableStateOf<String?>(null) }
    var selectedLanguage by remember { mutableStateOf("English") }
    var agreedToTerms by remember { mutableStateOf(false) }
    var avatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var avatarExtension by remember { mutableStateOf("jpg") }

    // ---- dialog / sheet state ----
    var showEmailLogin by remember { mutableStateOf(false) }
    var showCreateEmail by remember { mutableStateOf(false) }
    var showOtp by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var showResetPassword by remember { mutableStateOf(false) }
    var showTerms by remember { mutableStateOf(false) }
    var showCountrySheet by remember { mutableStateOf(false) }
    var showDobPicker by remember { mutableStateOf(false) }
    var showAvatarSheet by remember { mutableStateOf(false) }
    var createEmailPrefill by remember { mutableStateOf("") }

    // Phase 8: the Terms & Privacy screen replaces the login screen
    // while open (MeScreen pattern); back returns here.
    if (showTerms) {
        TermsPrivacyScreen(navGuard = navGuard) {
            showTerms = false
            navGuard.closeOverlay()
        }
        return
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null) {
            notice("Could not read that photo.")
            return@rememberLauncherForActivityResult
        }
        val ext = when (context.contentResolver.getType(uri)) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/jpeg" -> "jpg"
            else -> null
        }
        if (ext == null) {
            notice("Choose a JPG, PNG or WebP photo")
            return@rememberLauncherForActivityResult
        }
        avatarBytes = bytes
        avatarExtension = ext
    }

    val showProfileForm = uiState.needsProfileSetup || uiState.emailSignupDraft
    val busy = uiState.busy

    fun validateProfile(): Boolean {
        when {
            name.trim().isEmpty() -> notice("Enter your name")
            dobMillis == null -> notice("Select your date of birth")
            selectedCountry == null -> notice("Select your country and flag")
            selectedGender == null -> notice("Select male or female")
            selectedLanguage !in SupportedLanguages -> notice("Select a supported language")
            !agreedToTerms -> notice("Please agree to the Terms and Privacy notice")
            else -> return true
        }
        return false
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "VybeD",
                    color = VybeDColors.Gold,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (showProfileForm) {
                        "Complete your profile to continue"
                    } else {
                        "Sign in or create your account"
                    },
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )

                if (showProfileForm) {
                    Spacer(modifier = Modifier.height(22.dp))
                    // Avatar (Dart: 98dp gold-ring circle, "Tap to add DP").
                    AvatarPicker(
                        avatarBytes = avatarBytes,
                        enabled = !busy,
                        onTap = {
                            navGuard.tryOpenOverlay { showAvatarSheet = true }
                        },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Tap to add DP", color = VybeDColors.Muted, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(18.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 60) name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = loginFieldColors(),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Date of birth row.
                    FieldRow(
                        label = "Date of birth",
                        value = dobMillis?.let { formatDobLabel(it) } ?: "Date of birth",
                        enabled = !busy,
                        onTap = {
                            navGuard.tryOpenOverlay { showDobPicker = true }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Country row.
                    FieldRow(
                        label = "Country",
                        value = selectedCountry?.let { "${it.flagEmoji} ${it.name}" }
                            ?: "Choose country",
                        enabled = !busy,
                        onTap = {
                            navGuard.tryOpenOverlay { showCountrySheet = true }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    // Gender chips (Dart: Male / Female ChoiceChips).
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedGender == "male",
                            onClick = { selectedGender = "male" },
                            label = { Text("Male") },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = selectedGender == "female",
                            onClick = { selectedGender = "female" },
                            label = { Text("Female") },
                            enabled = !busy,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    LanguageSelector(
                        selected = selectedLanguage,
                        enabled = !busy,
                        onSelect = { selectedLanguage = it },
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    TextButton(
                        onClick = {
                            navGuard.tryOpenOverlay { showTerms = true }
                        },
                        enabled = !busy,
                    ) {
                        Text("Read Terms & Privacy", color = VybeDColors.Gold)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Checkbox(
                            checked = agreedToTerms,
                            onCheckedChange = { agreedToTerms = it },
                            enabled = !busy,
                        )
                        Text(
                            text = "I have read and agree to the Terms and Privacy notice, including the Refunds policy.",
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    if (uiState.emailSignupDraft) {
                        GoldButton(
                            text = "Continue to Email Sign-up",
                            busy = busy,
                            enabled = !busy && agreedToTerms,
                            onClick = {
                                if (!validateProfile()) return@GoldButton
                                createEmailPrefill = uiState.pendingSignupEmail
                                navGuard.tryOpenOverlay { showCreateEmail = true }
                            },
                        )
                        TextButton(
                            onClick = {
                                viewModel.setEmailSignupDraft(false)
                            },
                            enabled = !busy,
                        ) {
                            Text("Back to Login", color = VybeDColors.Gold)
                        }
                    } else {
                        // Google first-login profile form. Save is local
                        // now (`saveProfile()` -> `AppState.applyLocalProfile`);
                        // "Enter for now" stays as a fallback, so a new
                        // Google user is never stuck.
                        GoldButton(
                            text = "Save & Enter VybeD",
                            busy = busy,
                            enabled = !busy && agreedToTerms,
                            onClick = {
                                if (!validateProfile()) return@GoldButton
                                viewModel.saveProfile(
                                    displayName = name.trim(),
                                    dateOfBirth = dobMillis?.let { formatDobApi(it) } ?: "",
                                    countryCode = selectedCountry?.countryCode,
                                    countryName = selectedCountry?.name,
                                    flagEmoji = selectedCountry?.flagEmoji,
                                    gender = selectedGender,
                                    language = selectedLanguage,
                                )
                            },
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                if (!validateProfile()) return@TextButton
                                viewModel.enterWithoutSavingProfile()
                            },
                            enabled = !busy,
                        ) {
                            Text("Enter VybeD for now", color = VybeDColors.Muted)
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.height(18.dp))
                    LanguageSelector(
                        selected = selectedLanguage,
                        enabled = !busy,
                        onSelect = { selectedLanguage = it },
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    GoldButton(
                        text = "Continue with Google",
                        busy = busy,
                        enabled = !busy,
                        onClick = {
                            val act = activity
                            if (act == null) {
                                notice("Google Login is not available here.")
                            } else {
                                viewModel.signInWithGoogle(act)
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(11.dp))
                    OutlinedButton(
                        onClick = {
                            navGuard.tryOpenOverlay { showEmailLogin = true }
                        },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text("Email / Gmail Login", color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(11.dp))
                }

                // Error banner (Dart parity: red-tinted box under the buttons).
                uiState.error?.let { error ->
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                VybeDColors.Danger.copy(alpha = 0.14f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            )
                            .border(
                                1.dp,
                                VybeDColors.Danger.copy(alpha = 0.55f),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            )
                            .padding(13.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = error,
                            color = VybeDColors.Danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "By continuing, you agree to use VybeD responsibly.",
                    color = VybeDColors.Muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // ------------------------------------------------------------------
    // Dialogs & sheets (all opened through NavGuard's overlay lock, so a
    // double-tap can never stack two of them).
    // ------------------------------------------------------------------

    if (showEmailLogin) {
        EmailLoginDialog(
            busy = busy,
            onDismiss = {
                showEmailLogin = false
                navGuard.closeOverlay()
            },
            onResetPassword = {
                showEmailLogin = false
                navGuard.closeOverlay()
                navGuard.tryOpenOverlay { showResetPassword = true }
            },
            onCreateEmail = { email ->
                showEmailLogin = false
                navGuard.closeOverlay()
                viewModel.setEmailSignupDraft(true, email)
            },
            onLogin = { email, password ->
                viewModel.signInWithEmail(email, password) { ok ->
                    if (ok) {
                        showEmailLogin = false
                        navGuard.closeOverlay()
                    }
                }
            },
        )
    }

    if (showCreateEmail) {
        CreateEmailDialog(
            initialEmail = createEmailPrefill,
            busy = busy,
            onDismiss = {
                showCreateEmail = false
                navGuard.closeOverlay()
            },
            onSendOtp = { email ->
                viewModel.startEmailSignup(email) { ok ->
                    if (ok) {
                        showCreateEmail = false
                        navGuard.closeOverlay()
                        navGuard.tryOpenOverlay { showOtp = true }
                    }
                }
            },
        )
    }

    if (showOtp) {
        OtpDialog(
            busy = busy,
            onDismiss = {
                showOtp = false
                navGuard.closeOverlay()
            },
            onVerify = { otp ->
                viewModel.verifyEmailOtp(otp) { ok ->
                    if (ok) {
                        showOtp = false
                        navGuard.closeOverlay()
                        navGuard.tryOpenOverlay { showPassword = true }
                    }
                }
            },
        )
    }

    if (showPassword) {
        CreatePasswordDialog(
            busy = busy,
            onDismiss = {
                showPassword = false
                navGuard.closeOverlay()
            },
            onCreate = { password ->
                viewModel.completeEmailSignup(
                    password = password,
                    name = name.trim(),
                    dateOfBirth = dobMillis?.let { formatDobApi(it) } ?: "",
                ) { ok ->
                    if (ok) {
                        showPassword = false
                        navGuard.closeOverlay()
                    }
                }
            },
        )
    }

    if (showResetPassword) {
        ResetPasswordDialog(
            busy = busy,
            onDismiss = {
                showResetPassword = false
                navGuard.closeOverlay()
            },
            onReset = { email, otp, newPassword ->
                viewModel.resetPasswordLocal(email, otp, newPassword) { ok ->
                    if (ok) {
                        showResetPassword = false
                        navGuard.closeOverlay()
                        notice("Password reset (local only) — signed in.")
                    }
                }
            },
        )
    }

    if (showCountrySheet) {
        CountryPickerSheet(
            onDismiss = {
                showCountrySheet = false
                navGuard.closeOverlay()
            },
            onSelect = { country ->
                selectedCountry = country
                showCountrySheet = false
                navGuard.closeOverlay()
            },
        )
    }

    if (showDobPicker) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = dobMillis,
            yearRange = 1900..Calendar.getInstance().get(Calendar.YEAR),
        )
        DatePickerDialog(
            onDismissRequest = {
                showDobPicker = false
                navGuard.closeOverlay()
            },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { dobMillis = it }
                    showDobPicker = false
                    navGuard.closeOverlay()
                }) { Text("OK", color = VybeDColors.Gold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDobPicker = false
                    navGuard.closeOverlay()
                }) { Text("Cancel", color = VybeDColors.Gold) }
            },
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showAvatarSheet) {
        ModalBottomSheet(
            onDismissRequest = {
                showAvatarSheet = false
                navGuard.closeOverlay()
            },
            sheetState = rememberModalBottomSheetState(),
            containerColor = VybeDColors.PurpleMid,
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                SheetRow(
                    label = "Gallery",
                    onClick = {
                        showAvatarSheet = false
                        navGuard.closeOverlay()
                        galleryLauncher.launch("image/*")
                    },
                )
                SheetRow(
                    label = "Camera",
                    onClick = {
                        showAvatarSheet = false
                        navGuard.closeOverlay()
                        // TODO Phase 2: camera capture needs FileProvider wiring.
                        notice("Camera photo comes with profile save (Phase 2).")
                    },
                )
            }
        }
    }
}

// ----------------------------------------------------------------------
// Small pieces
// ----------------------------------------------------------------------

@Composable
private fun loginFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VybeDColors.Gold,
    unfocusedBorderColor = VybeDColors.PurpleLight,
    focusedLabelColor = VybeDColors.Gold,
    unfocusedLabelColor = VybeDColors.Muted,
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = VybeDColors.Gold,
)

@Composable
private fun GoldButton(
    text: String,
    busy: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = VybeDColors.Gold,
            contentColor = Color.Black,
            disabledContainerColor = VybeDColors.Gold.copy(alpha = 0.45f),
        ),
        modifier = Modifier.fillMaxWidth().height(54.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = Color.Black,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FieldRow(
    label: String,
    value: String,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                VybeDColors.PurpleLight,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
            )
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp))
            .clickable(enabled = enabled, onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Column {
            Text(label, color = VybeDColors.Muted, fontSize = 12.sp)
            Text(value, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector(
    selected: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text("Language") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            enabled = enabled,
            colors = loginFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            SupportedLanguages.forEach { language ->
                DropdownMenuItem(
                    text = { Text(language) },
                    onClick = {
                        onSelect(language)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AvatarPicker(
    avatarBytes: ByteArray?,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    val bitmap = remember(avatarBytes) {
        avatarBytes?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(98.dp)
            .clip(CircleShape)
            .border(2.dp, VybeDColors.Gold, CircleShape)
            .background(VybeDColors.PurpleMid)
            .clickable(enabled = enabled, onClick = onTap),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            androidx.compose.foundation.Image(
                bitmap = bitmap,
                contentDescription = "Profile photo",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Icon(
                imageVector = Icons.Default.Person,
                contentDescription = null,
                tint = VybeDColors.Gold,
                modifier = Modifier.size(46.dp),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(32.dp)
                .clip(CircleShape)
                .background(VybeDColors.Gold),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

@Composable
private fun SheetRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

// ----------------------------------------------------------------------
// Dialogs
// ----------------------------------------------------------------------

@Composable
private fun EmailLoginDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onResetPassword: () -> Unit,
    onCreateEmail: (String) -> Unit,
    onLogin: (String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Email / Gmail Login") },
        text = {
            Column {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email / Gmail ID") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("VybeD Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onLogin(email.trim(), password) },
                enabled = !busy && email.contains("@") && password.isNotEmpty(),
            ) { Text("Login") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onResetPassword, enabled = !busy) {
                    Text("Reset password")
                }
                TextButton(
                    onClick = { onCreateEmail(email.trim()) },
                    enabled = !busy,
                ) { Text("Create Email ID") }
            }
        },
    )
}

@Composable
private fun CreateEmailDialog(
    initialEmail: String,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSendOtp: (String) -> Unit,
) {
    var email by remember { mutableStateOf(initialEmail) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Email ID") },
        text = {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email / Gmail ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onSendOtp(email.trim()) },
                enabled = !busy && email.contains("@"),
            ) { Text("Send OTP") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

@Composable
private fun OtpDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onVerify: (String) -> Unit,
) {
    var otp by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify Email OTP") },
        text = {
            OutlinedTextField(
                value = otp,
                onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) otp = it },
                label = { Text("6-digit OTP") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(
                onClick = { onVerify(otp.trim()) },
                enabled = !busy && otp.length == 6,
            ) { Text("Verify") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

@Composable
private fun CreatePasswordDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = password.length >= 8 && password == confirm
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create VybeD Password") },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Minimum 8 characters", color = VybeDColors.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(password) }, enabled = !busy && valid) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

/**
 * Reset password — Phase 8 (was a dead "comes in Phase 2" notice).
 * One dialog, three fields: email + 6-digit OTP + new password
 * (confirmed). LOCAL PLACEHOLDER — backend later: no OTP is sent,
 * any 6-digit code is accepted, and no password is stored anywhere.
 */
@Composable
private fun ResetPasswordDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onReset: (String, String, String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = email.contains("@") && otp.length == 6 &&
        password.length >= 8 && password == confirm
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reset VybeD Password") },
        text = {
            Column {
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email / Gmail ID") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = otp,
                    onValueChange = { if (it.length <= 6 && it.all { c -> c.isDigit() }) otp = it },
                    label = { Text("6-digit OTP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm New Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text("Minimum 8 characters", color = VybeDColors.Muted, fontSize = 11.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = { onReset(email.trim(), otp.trim(), password) },
                enabled = !busy && valid,
            ) {
                Text("Reset password")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountryPickerSheet(
    onDismiss: () -> Unit,
    onSelect: (Country) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val visible = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            AllCountries
        } else {
            AllCountries.filter {
                it.name.lowercase().contains(q) ||
                    it.countryCode.lowercase().contains(q) ||
                    it.phoneCode.contains(q)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VybeDColors.PurpleMid,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search country") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = loginFieldColors(),
            )
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.fillMaxWidth().height(420.dp),
            ) {
                items(visible.size) { index ->
                    val country = visible[index]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(country) }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(country.flagEmoji, fontSize = 24.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            country.name,
                            color = Color.White,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        Text("+${country.phoneCode}", color = VybeDColors.Muted, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------
// DOB helpers (Dart parity: default = 21 years ago; label dd/MM/yyyy;
// API value yyyy-MM-dd).
// ----------------------------------------------------------------------

private fun defaultDobMillis(): Long {
    val cal = Calendar.getInstance()
    cal.add(Calendar.YEAR, -21)
    return cal.timeInMillis
}

private fun formatDobLabel(millis: Long): String =
    SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(millis))

private fun formatDobApi(millis: Long): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(millis))
