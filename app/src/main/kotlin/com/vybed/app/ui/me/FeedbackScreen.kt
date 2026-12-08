package com.vybed.app.ui.me

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.FeedbackRow
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Feedback (Phase 4, page 4 of 4).
 *
 * Dart parity (`mine_social_screens.dart` FeedbackScreen): category +
 * text, submit, history below. Locally, submissions are saved on
 * this phone and listed below the form.
 *
 * Server wiring (Batch 1d): pass a [BackendApi] and the screen also
 * submits to `POST /api/feedback` and loads `GET /api/feedback` on
 * open. With no api (the default) everything is local-only, exactly
 * as before. A null / not-ok server answer keeps the local list —
 * never a crash, never raw JSON on screen. No live connection is
 * made here — the client is only constructed (and passed in) at
 * connect time. No screenshot attach yet (Flutter has one; the
 * native picker + upload do not exist).
 */
@Composable
fun FeedbackScreen(navGuard: NavGuard, onBack: () -> Unit, api: BackendApi? = null) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(FEEDBACK_CATEGORIES.first()) }
    var text by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(store.feedbackList().reversed()) }

    // Batch 2: screenshot attach (Flutter has one). The picker
    // validates type/size; the R2 key is computed from the file name
    // and sent with the feedback when connected.
    var screenshotBytes by remember { mutableStateOf<ByteArray?>(null) }
    var screenshotName by remember { mutableStateOf<String?>(null) }
    var screenshotContentType by remember { mutableStateOf<String?>(null) }

    // The logged-in user id from the shared prefs (mirrors
    // AppState.KEY_USER_ID, private there). Null when logged out —
    // the screen stays local-only then.
    val userId = remember {
        context.getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
            .getString("user_id", null)?.takeIf { it.isNotBlank() }
    }

    // When connected, the server history replaces the local list on
    // open (newest first, as the server sends it). A null / not-ok
    // answer keeps the local list.
    LaunchedEffect(api, userId) {
        val uid = userId ?: return@LaunchedEffect
        val remote = api ?: return@LaunchedEffect
        val history = feedbackHistoryViaApi(remote, uid)
        if (history != null) submitted = history
    }

    fun notice(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        // R4 F19: imePadding so the open keyboard pushes the
        // scrollable content above it — the text field + Submit stay
        // reachable instead of hiding behind the keyboard.
        // (Manifest already uses adjustResize, so the IME inset is
        // delivered; without imePadding the Scaffold padding alone
        // never accounts for it.)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Feedback", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            MeSectionLabel("Category")
            Spacer(modifier = Modifier.height(8.dp))
            for (option in FEEDBACK_CATEGORIES) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { category = option } }
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (category == option) "●  $option" else "○  $option",
                        color = if (category == option) VybeDColors.Gold else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()

            MeSectionLabel("Your feedback")
            Spacer(modifier = Modifier.height(8.dp))
            MeTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = "Tell us what you think…",
                singleLine = false,
                minLines = 5,
            )
            Spacer(modifier = Modifier.height(12.dp))
            // Batch 2: screenshot attach (optional, Flutter parity).
            FeedbackScreenshotPicker(
                navGuard = navGuard,
                onScreenshotReady = { bytes, contentType, fileName ->
                    screenshotBytes = bytes
                    screenshotContentType = contentType
                    screenshotName = fileName
                },
                onScreenshotRemoved = {
                    screenshotBytes = null
                    screenshotContentType = null
                    screenshotName = null
                },
                onInvalid = { notice(it) },
            )
            Spacer(modifier = Modifier.height(12.dp))
            MeGoldButton(
                text = "Submit feedback",
                enabled = text.isNotBlank(),
                onClick = {
                    navGuard.tryNavigate {
                        val message = text.trim()
                        val uid = userId
                        val remote = api
                        if (remote != null && uid != null) {
                            // Connected: the server takes it first; only
                            // on success is it also kept locally (so it
                            // shows in the history right away). A failed
                            // send keeps the text and says so.
                            scope.launch {
                                val shotKey = screenshotName?.let {
                                    feedbackScreenshotKey(
                                        uid,
                                        System.currentTimeMillis(),
                                        normalizedFeedbackImageExtension(it),
                                    )
                                }
                                val sent = if (shotKey != null) {
                                    submitFeedbackWithScreenshotViaApi(
                                        remote, uid, category, message,
                                        feedbackDeviceInfo(), shotKey,
                                    )
                                } else {
                                    submitFeedbackViaApi(remote, uid, category, message, feedbackDeviceInfo())
                                }
                                if (sent) {
                                    store.addFeedback(category, message)
                                    submitted = store.feedbackList().reversed()
                                    text = ""
                                    screenshotBytes = null
                                    screenshotName = null
                                    screenshotContentType = null
                                    notice("Feedback sent. Thank you!")
                                } else {
                                    notice("Could not send feedback — try again.")
                                }
                            }
                        } else {
                            store.addFeedback(category, message)
                            submitted = store.feedbackList().reversed()
                            text = ""
                            screenshotBytes = null
                            screenshotName = null
                            screenshotContentType = null
                            notice("Feedback saved locally. Thank you!")
                        }
                    }
                },
            )
            MeSpacer()

            MeSectionLabel("Your submitted feedback")
            Spacer(modifier = Modifier.height(8.dp))
            if (submitted.isEmpty()) {
                Text("Nothing submitted yet.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                for (item in submitted) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                item.category,
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(item.date, color = VybeDColors.Muted, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(item.text, color = Color.White, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private val FEEDBACK_CATEGORIES: List<String> = listOf(
    "General",
    "Bug report",
    "Feature request",
    "Room issue",
    "Payment issue",
    "Other",
)

// ---------------------------------------------------------------------------
// Server wiring (Batch 1d) — Context-free helpers, unit-tested with a
// fake BackendApi (FeedbackWiringTest). Null api / null / not-ok
// response = keep the local list.
// ---------------------------------------------------------------------------

/** Device info sent with feedback (Flutter sends device info too). */
fun feedbackDeviceInfo(): String = "${Build.MODEL} / Android ${Build.VERSION.RELEASE}"

/** One server feedback row -> a local history item (same "yyyy-MM-dd HH:mm" date as the local list). */
fun feedbackItemFromRow(row: FeedbackRow): MeLocalStore.FeedbackItem =
    MeLocalStore.FeedbackItem(
        category = row.category.ifBlank { "General" },
        text = row.message,
        date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(row.createdAt)),
    )

/** `POST /api/feedback` — true only when the server accepted it. */
suspend fun submitFeedbackViaApi(
    api: BackendApi?,
    userId: String,
    category: String,
    message: String,
    deviceInfo: String? = null,
): Boolean {
    val response = api?.submitFeedback(userId, category, message, deviceInfo) ?: return false
    return response.ok
}

/** `GET /api/feedback?user_id=` — the server history (newest first), or null to keep the local list. */
suspend fun feedbackHistoryViaApi(api: BackendApi?, userId: String): List<MeLocalStore.FeedbackItem>? {
    val response = api?.feedbackHistory(userId) ?: return null
    if (!response.ok) return null
    return response.feedback.map(::feedbackItemFromRow)
}
