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
import androidx.compose.foundation.layout.width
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
import com.vybed.app.ui.party.placeholderRooms
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/** Words in [text] (blank = 0). Pure, unit-testable. */
fun sayHiWordCount(text: String): Int {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return 0
    return trimmed.split(Regex("\\s+")).size
}

/**
 * Say Hi — Phase 7, Part 2 (LOCAL ONLY, no backend).
 *
 * Flutter parity (`vip_policy.dart` + `room_screen.dart` Free Say Hi):
 * a VIP5 privilege — 4 free Say Hi messages a day, each limited to
 * 30 words. Locally the limit is enforced and sends are saved on this
 * phone; the VIP5 gate is enforced at the entry point (the VipScreen
 * row — the only caller — refuses below VIP5 with a clear notice).
 */
@Composable
fun SayHiScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var recipient by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf(store.sayHiRemainingToday()) }
    var sent by remember { mutableStateOf(store.sayHiSentList()) }
    val wordCount = sayHiWordCount(draft)
    val overLimit = wordCount > MeLocalStore.SAY_HI_MAX_WORDS

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // Local people to say hi to (room owners from the Party list).
    val people = remember {
        placeholderRooms().map { it.ownerName }.distinct()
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
            MeSubHeader(title = "Say Hi", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                "$remaining of ${MeLocalStore.SAY_HI_FREE_PER_DAY} free Say Hi left today",
                color = VybeDColors.Gold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            MeLocalNote("Free Say Hi is a VIP5 privilege in the full app — 4 free messages a day, 30 words each. Sends are saved on this phone only.")
            Spacer(modifier = Modifier.height(16.dp))

            MeSectionLabel("Say hi to")
            Spacer(modifier = Modifier.height(8.dp))
            people.forEach { person ->
                val selected = recipient == person
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) VybeDColors.Gold.copy(alpha = 0.18f) else VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { recipient = person } }
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("👋", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        person,
                        color = if (selected) VybeDColors.Gold else Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        Text("Selected", color = VybeDColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()

            MeSectionLabel("Your message")
            Spacer(modifier = Modifier.height(8.dp))
            MeTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = "Say hello in 30 words or less…",
                singleLine = false,
                minLines = 3,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "$wordCount / ${MeLocalStore.SAY_HI_MAX_WORDS} words" + if (overLimit) " — too long" else "",
                color = if (overLimit) VybeDColors.Danger else VybeDColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            MeGoldButton(
                text = "Send Say Hi",
                enabled = recipient != null && draft.isNotBlank() && !overLimit && remaining > 0,
                onClick = {
                    navGuard.tryNavigate {
                        val to = recipient ?: return@tryNavigate
                        if (store.sendSayHi(to, draft, wordCount)) {
                            remaining = store.sayHiRemainingToday()
                            sent = store.sayHiSentList()
                            draft = ""
                            notice("Say Hi sent to $to.")
                        } else if (remaining <= 0) {
                            notice("No free Say Hi left today — come back tomorrow.")
                        } else {
                            notice("Message must be 1–30 words.")
                        }
                    }
                },
            )
            MeSpacer()

            MeSectionLabel("Sent (local)")
            Spacer(modifier = Modifier.height(8.dp))
            if (sent.isEmpty()) {
                Text("No Say Hi sent yet.", color = VybeDColors.Muted, fontSize = 13.sp)
            } else {
                sent.forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "To ${item.to}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(item.date, color = VybeDColors.Muted, fontSize = 11.sp)
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(item.text, color = VybeDColors.Muted, fontSize = 13.sp)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
