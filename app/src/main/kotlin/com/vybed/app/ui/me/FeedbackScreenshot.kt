package com.vybed.app.ui.me

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vybed.app.data.api.BackendApi
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Feedback screenshot attach + submit — Batch 2, part 1 (NEW file only;
 * `FeedbackScreen.kt` itself is untouched).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * `FeedbackScreen._pickScreenshot` (`:639`) + `_submit` (`:696`):
 * - Gallery pick, quality 84, max 1280×1280; only JPG/PNG/WebP;
 *   larger than 5 MB is refused.
 * - Upload key: `users/<userId>/misc/feedback-<epochMs>.<ext>`
 *   (private bucket, own misc folder only).
 * - Submit sends the message + category + device info + screenshot
 *   key; message must be at least 3 chars.
 * - Crash reports (`BackendApi.submitCrashReport`, `BackendApi.kt:1087`):
 *   max 5 per user per hour.
 *
 * The picker below validates locally and hands the picked bytes back
 * through [onScreenshotReady]; the coordinator uploads with
 * `BackendApi.uploadUserFile` and passes the returned key to
 * [submitFeedbackWithScreenshotViaApi]. No live call is made here.
 * Device info reuses [feedbackDeviceInfo] from `FeedbackScreen.kt`.
 */

/** Max screenshot size — Flutter `_pickScreenshot` (`:639`). */
const val FEEDBACK_SCREENSHOT_MAX_BYTES: Long = 5L * 1024L * 1024L

/** Max crash reports per user per hour — `BackendApi.kt:1087` doc. */
const val CRASH_REPORTS_PER_HOUR: Int = 5

/** Normalised extension: `jpeg` → `jpg`, lower-cased. */
fun normalizedFeedbackImageExtension(fileName: String): String {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    return if (ext == "jpeg") "jpg" else ext
}

/** Content type for a feedback screenshot, or null when unsupported. */
fun feedbackScreenshotContentType(fileName: String): String? =
    when (normalizedFeedbackImageExtension(fileName)) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "jpg" -> "image/jpeg"
        else -> null
    }

/** True when the picked bytes exceed the 5 MB limit. */
fun isFeedbackScreenshotTooLarge(sizeBytes: Long): Boolean =
    sizeBytes > FEEDBACK_SCREENSHOT_MAX_BYTES

/**
 * Upload key — Flutter `_pickScreenshot`:
 * `users/<userId>/misc/feedback-<epochMs>.<ext>`.
 */
fun feedbackScreenshotKey(userId: String, epochMillis: Long, extension: String): String =
    "users/$userId/misc/feedback-$epochMillis.$extension"

/** Flutter `_submit` (`:696`): the message must be at least 3 chars. */
fun isValidFeedbackMessage(message: String): Boolean = message.trim().length >= 3

/**
 * Crash-report rate limit: true when fewer than [maxPerHour] reports
 * were sent in the hour ending at [nowMillis].
 */
fun canSubmitCrashReport(
    sentAtMillis: List<Long>,
    nowMillis: Long,
    maxPerHour: Int = CRASH_REPORTS_PER_HOUR,
): Boolean {
    val hourAgo = nowMillis - 3_600_000L
    return sentAtMillis.count { it > hourAgo } < maxPerHour
}

/**
 * `POST /api/feedback` with a screenshot key — true only when the
 * server accepted it. Same shape as [submitFeedbackViaApi] in
 * `FeedbackScreen.kt`, plus the screenshot key.
 */
suspend fun submitFeedbackWithScreenshotViaApi(
    api: BackendApi?,
    userId: String,
    category: String,
    message: String,
    deviceInfo: String? = null,
    screenshotKey: String? = null,
): Boolean {
    val response = api?.submitFeedback(userId, category, message, deviceInfo, screenshotKey)
        ?: return false
    return response.ok
}

/**
 * Screenshot attach row for the feedback form: "Add screenshot"
 * opens the gallery; a picked image shows a preview + its name with
 * a remove button. Invalid files (wrong type / over 5 MB) are refused
 * with [onInvalid] instead of being attached.
 */
@Composable
fun FeedbackScreenshotPicker(
    navGuard: NavGuard,
    onScreenshotReady: (bytes: ByteArray, contentType: String, fileName: String) -> Unit,
    onScreenshotRemoved: () -> Unit = {},
    onInvalid: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var pickedName by remember { mutableStateOf<String?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull()
            }
            if (bytes == null) {
                onInvalid("Screenshot could not be read")
                return@launch
            }
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "screenshot.jpg"
            val contentType = feedbackScreenshotContentType(name)
            if (contentType == null) {
                onInvalid("Choose a JPG, PNG or WebP photo")
                return@launch
            }
            if (isFeedbackScreenshotTooLarge(bytes.size.toLong())) {
                onInvalid("Choose a photo smaller than 5 MB")
                return@launch
            }
            pickedUri = uri
            pickedName = name
            navGuard.tryNavigate { onScreenshotReady(bytes, contentType, name) }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (pickedUri == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { launcher.launch("image/*") }
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Add screenshot (optional)",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = pickedUri,
                    contentDescription = "Screenshot preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = pickedName ?: "screenshot",
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    pickedUri = null
                    pickedName = null
                    navGuard.tryNavigate { onScreenshotRemoved() }
                }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Remove screenshot",
                        tint = Color.White,
                    )
                }
            }
        }
    }
}
