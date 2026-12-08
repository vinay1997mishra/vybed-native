package com.vybed.app.ui.family

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vybed.app.ui.me.MeGoldButton
import com.vybed.app.ui.me.MeSubHeader
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Create-family extras — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/create_family_screen.dart`.
 * The existing native `FamilyManageScreens.kt:98` create screen has
 * name/tag/motto only (audit §5 §6); this screen adds what it lacks:
 * - Cost constants (`:14,18-19`): `kFamilyCreateCostCoins` =
 *   90,000,000; free at Wealth ≥ 30 or VIP ≥ 6.
 * - `_loadWealthLevel` (`:66`): wealth level from `socialStats`.
 * - `_isFree` (`:78`): VIP ≥ 6 or Wealth ≥ 30.
 * - `_canCreate` (`:89`): name + tag (≥ 2 chars each) + logo +
 *   explicitly chosen application setting + enough coins (unless
 *   free). The button stays disabled until everything is filled
 *   ("jab tak sab kuch fill up nhi hoga tab tak family create nhi
 *   hogi", "Bina choose kiye na chale").
 * - `_previewName` / `_previewTag` (`:98,100`): live emblem preview.
 * - `_pickLogo` (`:110`): gallery pick, JPG/PNG/WebP, ≤ 5 MB, upload
 *   to `family-logos/<userId>-<micros>.<ext>`. Logo is mandatory
 *   ("Logo ke bina family create hi nhi hogi").
 *
 * The logo bytes + content type go back through [onCreate]; the
 * coordinator uploads and calls `BackendApi.createFamily` at connect
 * time. No live call is made here.
 */

/** Cost of creating a family, in coins — Flutter `kFamilyCreateCostCoins`. */
const val FAMILY_CREATE_COST_COINS: Long = 90_000_000L

/** Free creation thresholds — Flutter `kFamilyCreateFreeWealthLevel` / `kFamilyCreateFreeVipLevel`. */
const val FAMILY_CREATE_FREE_WEALTH_LEVEL: Int = 30
const val FAMILY_CREATE_FREE_VIP_LEVEL: Int = 6

/** Max logo size — Flutter `_pickLogo` (5 MB). */
const val FAMILY_LOGO_MAX_BYTES: Long = 5L * 1024L * 1024L

/** True when creation is free: VIP ≥ 6 or Wealth ≥ 30 (Flutter `_isFree`). */
fun isFreeFamilyCreate(vipLevel: Int, wealthLevel: Int): Boolean =
    vipLevel >= FAMILY_CREATE_FREE_VIP_LEVEL || wealthLevel >= FAMILY_CREATE_FREE_WEALTH_LEVEL

/**
 * Flutter `_canCreate`: name + tag ≥ 2 chars, a logo, an explicitly
 * chosen application setting, and enough coins unless free.
 */
fun canCreateFamily(
    name: String,
    tag: String,
    hasLogo: Boolean,
    approvalRequired: Boolean?,
    isFree: Boolean,
    coins: Long,
): Boolean =
    name.trim().length >= 2 &&
        tag.trim().length >= 2 &&
        hasLogo &&
        approvalRequired != null &&
        (isFree || coins >= FAMILY_CREATE_COST_COINS)

/** Flutter `_previewName`: the typed name, or "Family name". */
fun previewFamilyName(name: String): String =
    name.trim().ifEmpty { "Family name" }

/** Flutter `_previewTag`: the typed tag upper-cased, or "Family tag". */
fun previewFamilyTag(tag: String): String {
    val typed = tag.trim()
    // Only the TYPED tag is upper-cased — the "Family tag"
    // placeholder keeps its case (upper-casing it gave "FAMILY TAG").
    return if (typed.isEmpty()) "Family tag" else typed.uppercase()
}

/** Logo content type, or null when the extension is not JPG/PNG/WebP. */
fun familyLogoContentType(fileName: String): String? {
    val ext = fileName.substringAfterLast('.', "").lowercase().let {
        if (it == "jpeg") "jpg" else it
    }
    return when (ext) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg" -> "image/jpeg"
        else -> null
    }
}

/** Flutter `_pickLogo` key: `family-logos/<userId>-<micros>.<ext>`. */
fun familyLogoKey(userId: String, micros: Long, extension: String): String =
    "family-logos/$userId-$micros.$extension"

@Composable
fun CreateFamilyExtrasScreen(
    vipLevel: Int,
    wealthLevel: Int,
    coins: Long,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onCreate: (
        name: String,
        tag: String,
        approvalRequired: Boolean,
        logoBytes: ByteArray,
        logoContentType: String,
        logoFileName: String,
    ) -> Unit = { _, _, _, _, _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var approvalRequired by remember { mutableStateOf<Boolean?>(null) }
    var logoBytes by remember { mutableStateOf<ByteArray?>(null) }
    var logoContentType by remember { mutableStateOf<String?>(null) }
    var logoFileName by remember { mutableStateOf<String?>(null) }
    var logoError by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    val isFree = remember(vipLevel, wealthLevel) { isFreeFamilyCreate(vipLevel, wealthLevel) }
    val canCreate = !creating && canCreateFamily(
        name, tag, logoBytes != null, approvalRequired, isFree, coins,
    )

    val logoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes == null) {
                logoError = "Family logo could not be read"
                return@launch
            }
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "logo.jpg"
            val contentType = familyLogoContentType(fileName)
            if (contentType == null) {
                logoError = "Choose a JPG, PNG or WebP photo"
                return@launch
            }
            if (bytes.size.toLong() > FAMILY_LOGO_MAX_BYTES) {
                logoError = "Choose a photo smaller than 5 MB"
                return@launch
            }
            logoBytes = bytes
            logoContentType = contentType
            logoFileName = fileName
            logoError = null
        }
    }

    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Create family", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            // Live emblem preview — Flutter `_previewName` / `_previewTag`.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(VybeDColors.Gold),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = previewFamilyTag(tag).firstOrNull()?.toString() ?: "?",
                        color = Color.Black,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = previewFamilyName(name),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = previewFamilyTag(tag),
                        color = VybeDColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Text(text = "Family name", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(text = "Family tag", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = tag,
                onValueChange = { tag = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Logo picker — mandatory (Flutter `_pickLogo`).
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable { logoLauncher.launch("image/*") }
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = logoFileName ?: "Pick a family logo (required)",
                    color = if (logoFileName == null) VybeDColors.Muted else Color.White,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f),
                )
                Text(text = "Choose", color = VybeDColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (logoError != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = logoError ?: "", color = Color(0xFFFF8D8D), fontSize = 12.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))

            // Application setting — must be explicitly chosen.
            Text(
                text = "Join applications",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                for ((label, value) in listOf("Open to all" to false, "Approval required" to true)) {
                    val selected = approvalRequired == value
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                            )
                            .clickable { approvalRequired = value }
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isFree) {
                    "Free — VIP $FAMILY_CREATE_FREE_VIP_LEVEL or Wealth $FAMILY_CREATE_FREE_WEALTH_LEVEL"
                } else {
                    "Cost: $FAMILY_CREATE_COST_COINS coins"
                },
                color = if (isFree) VybeDColors.Gold else Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MeGoldButton(
                text = if (creating) "Creating…" else "Create family",
                enabled = canCreate,
                onClick = {
                    val bytes = logoBytes ?: return@MeGoldButton
                    val contentType = logoContentType ?: return@MeGoldButton
                    val fileName = logoFileName ?: return@MeGoldButton
                    val approval = approvalRequired ?: return@MeGoldButton
                    creating = true
                    navGuard.tryNavigate {
                        onCreate(name.trim(), tag.trim().uppercase(), approval, bytes, contentType, fileName)
                    }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
