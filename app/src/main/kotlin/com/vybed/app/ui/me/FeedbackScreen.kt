package com.vybed.app.ui.me

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Feedback — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * Dart parity (`mine_social_screens.dart` FeedbackScreen): category +
 * text, submit, history below. Here everything is stored locally in
 * "vybed_local" — submissions are saved on this phone and listed below
 * the form with a confirmation snackbar. No backend, nothing is sent.
 */
@Composable
fun FeedbackScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var category by remember { mutableStateOf(FEEDBACK_CATEGORIES.first()) }
    var text by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(store.feedbackList().reversed()) }

    fun notice(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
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
            MeGoldButton(
                text = "Submit feedback",
                enabled = text.isNotBlank(),
                onClick = {
                    navGuard.tryNavigate {
                        store.addFeedback(category, text.trim())
                        submitted = store.feedbackList().reversed()
                        text = ""
                        notice("Feedback saved locally. Thank you!")
                    }
                },
            )
            MeSpacer()

            MeSectionLabel("Your submitted feedback (local)")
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
