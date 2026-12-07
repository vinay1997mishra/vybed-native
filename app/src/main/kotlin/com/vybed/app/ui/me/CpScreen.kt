package com.vybed.app.ui.me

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/**
 * CP Nest — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * Dart parity (`mine_social_screens.dart` CpScreen): CP status, request,
 * ring, memories, disconnect.
 * - No partner: pick someone from the local contacts list (names from
 *   this phone only — no server, no real request is sent; the pairing is
 *   stored locally as "requested" and shown as your CP partner).
 * - Partner: ring button toggles the CP ring on/off (local), memories
 *   list with add (title + note, local) and delete, disconnect with a
 *   confirm dialog (local only).
 * No backend, no coins move.
 */
@Composable
fun CpScreen(navGuard: NavGuard, onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var partner by remember { mutableStateOf(store.cpPartner()) }
    var ringOn by remember { mutableStateOf(store.cpRingOn()) }
    var memories by remember { mutableStateOf(store.cpMemories()) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var addMemory by remember { mutableStateOf(false) }
    var memoryTitle by remember { mutableStateOf("") }
    var memoryNote by remember { mutableStateOf("") }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect CP", color = Color.White) },
            text = {
                Text(
                    "Disconnect from ${partner ?: "your CP partner"}? This is local only — nothing is sent to a server.",
                    color = Color.White,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    navGuard.tryNavigate {
                        store.setCpPartner(null)
                        store.setCpRing(false)
                        partner = null
                        ringOn = false
                        confirmDisconnect = false
                        notice("CP disconnected (local).")
                    }
                }) { Text("Disconnect", color = VybeDColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) {
                    Text("Cancel", color = Color.White)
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
            MeSubHeader(title = "CP Nest", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            val currentPartner = partner
            if (currentPartner == null) {
                // ---- No partner: request UI with local user picker ----
                Text(
                    "No CP partner yet.",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Pick someone to send a CP request to. Local only — the pairing is saved on this phone.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
                MeSpacer()
                MeSectionLabel("People (local contacts)")
                Spacer(modifier = Modifier.height(8.dp))
                for (name in LOCAL_CP_CONTACTS) {
                    MeRow(
                        title = name,
                        subtitle = "Send CP request",
                        onClick = {
                            navGuard.tryNavigate {
                                store.setCpPartner(name)
                                partner = name
                                notice("CP request sent to $name (local).")
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            } else {
                // ---- Partner state ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.PurpleMid),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            currentPartner.firstOrNull()?.uppercase() ?: "?",
                            color = VybeDColors.Gold,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentPartner, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Your CP partner (local)", color = VybeDColors.Muted, fontSize = 12.sp)
                    }
                }
                MeSpacer()

                // ---- Ring button ----
                MeGoldButton(
                    text = if (ringOn) "💍  Ring on — tap to turn off" else "💍  Show CP ring",
                    onClick = {
                        navGuard.tryNavigate {
                            val next = !ringOn
                            store.setCpRing(next)
                            ringOn = next
                            notice(if (next) "CP ring on." else "CP ring off.")
                        }
                    },
                )
                MeSpacer()

                // ---- Memories ----
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MeSectionLabel("Memories")
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.Gold)
                            .clickable { navGuard.tryNavigate { addMemory = !addMemory } }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (addMemory) "Close" else "+ Add", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (addMemory) {
                    MeTextField(
                        value = memoryTitle,
                        onValueChange = { memoryTitle = it },
                        placeholder = "Memory title",
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MeTextField(
                        value = memoryNote,
                        onValueChange = { memoryNote = it },
                        placeholder = "A note about this memory",
                        singleLine = false,
                        minLines = 2,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    MeGoldButton(
                        text = "Save memory",
                        enabled = memoryTitle.isNotBlank(),
                        onClick = {
                            navGuard.tryNavigate {
                                store.addCpMemory(memoryTitle.trim(), memoryNote.trim())
                                memories = store.cpMemories()
                                memoryTitle = ""
                                memoryNote = ""
                                addMemory = false
                                notice("Memory saved locally.")
                            }
                        },
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
                if (memories.isEmpty()) {
                    Text("No memories yet — add your first one above.", color = VybeDColors.Muted, fontSize = 13.sp)
                } else {
                    for ((index, memory) in memories.withIndex()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(memory.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                if (memory.note.isNotBlank()) {
                                    Text(memory.note, color = VybeDColors.Muted, fontSize = 12.sp)
                                }
                                Text(memory.date, color = VybeDColors.Muted, fontSize = 11.sp)
                            }
                            TextButton(onClick = {
                                navGuard.tryNavigate {
                                    store.deleteCpMemory(index)
                                    memories = store.cpMemories()
                                    notice("Memory deleted.")
                                }
                            }) {
                                Text("Delete", color = VybeDColors.Danger, fontSize = 13.sp)
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                MeSpacer()

                // ---- Disconnect ----
                MePurpleButton("Disconnect CP") {
                    navGuard.tryNavigate { confirmDisconnect = true }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Local contact names for the CP picker — placeholder names on this phone only. */
private val LOCAL_CP_CONTACTS: List<String> = listOf(
    "Aarav",
    "Priya",
    "Rohan",
    "Sana",
    "Kabir",
    "Meera",
)
