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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.cp.CpLevelScreen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.store.CosmeticsStore
import com.vybed.app.ui.store.StoreCatalog
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * CP Nest (Phase 4, page 4 of 4; request/respond + heartbeat added
 * in the Phase 8 follow-up).
 *
 * Dart parity (`mine_social_screens.dart` CpScreen):
 *
 * - No partner: pick someone from the local contacts list to send a CP
 *   request. The request stays PENDING ("CP invitation sent. Waiting for
 *   your friend to accept.") with a Cancel button — the partner is set
 *   only when the request is accepted, never instantly. An incoming
 *   request shows Accept / Decline (the request itself arrives from the
 *   server after the backend connects; the respond flow is real).
 * - Partner: ring button toggles the CP ring on/off (only when a ring
 *   is owned — buy one in the Store; the server needs an owned `ring`
 *   cosmetic for `cpSetRing`), memories list with add (title + note,
 *   capped at 500 chars combined — the server `text` limit) and delete,
 *   heartbeat panel (start → pick ❤️ A / ❤️ B → wait for the partner →
 *   matched / mismatched → close), disconnect as a REQUEST (partner
 *   must accept; an incoming disconnect ask shows Accept / Decline).
 * - Costs: a CP request, a disconnect ask and a direct disconnect each
 *   cost 20,000,000 coins in the full app — no coins move locally yet,
 *   so the cost is shown on the request rows, the disconnect-ask dialog
 *   and the pending-request note, and the local balance is checked
 *   before sending (insufficient = a clear notice). A disconnect ask
 *   expires 24 h after it was made (server: `timedOut`).
 * - CP Ranking button opens [CpRankingScreen] (CP Ranking + CP Square
 *   tabs; rows come from the server after the backend connects).
 *
 * Server wiring (Batch 1d): when [CpStore] has a [BackendApi]
 * attached, opening the screen pulls `cpState` (partner / ring /
 * requests / disconnect / heartbeat) and the memories, and
 * respond / disconnect / heartbeat / ring / add-memory go through
 * the server first. With no api attached everything is local-only,
 * exactly as before; a failed / unanswered server call keeps the
 * local state and shows a notice (never raw JSON). Two flows stay
 * local-only: SENDING a request (the picker only has display
 * names — the server needs a mutual-follow user id; see
 * [CpStore.sendRequestOnServer]) and CANCELLING a request (no
 * server cancel endpoint exists).
 */
@Composable
fun CpScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val cpStore = remember { CpStore.get(context) }
    val cosmeticsStore = remember { CosmeticsStore(context) }
    val coins by appState.coins.collectAsState()
    val userId by appState.userId.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var partner by remember { mutableStateOf(store.cpPartner()) }
    // Batch 2: CP level data for CpLevelScreen (server when
    // connected; local defaults until then).
    var cpLevel by remember { mutableStateOf(1) }
    var cpIntimacy by remember { mutableStateOf(0L) }
    var cpLevelSending by remember { mutableStateOf(0L) }
    var cpLevelReceiving by remember { mutableStateOf(0L) }
    var cpActivatedAt by remember { mutableStateOf(0L) }
    var showLevelScreen by remember { mutableStateOf(false) }
    var ringOn by remember { mutableStateOf(store.cpRingOn()) }
    var memories by remember { mutableStateOf(store.cpMemories()) }
    var confirmDisconnect by remember { mutableStateOf(false) }
    var addMemory by remember { mutableStateOf(false) }
    var memoryTitle by remember { mutableStateOf("") }
    var memoryNote by remember { mutableStateOf("") }
    var openScreen by remember { mutableStateOf<String?>(null) }

    val outgoingRequest by cpStore.outgoingRequest.collectAsState()
    val incomingRequest by cpStore.incomingRequest.collectAsState()
    val disconnectOutgoing by cpStore.disconnectOutgoing.collectAsState()
    val disconnectIncoming by cpStore.disconnectIncoming.collectAsState()
    val heartbeat by cpStore.heartbeat.collectAsState()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // The server needs an ACTIVE CP + an OWNED ring cosmetic to set a
    // ring (`cpSetRing(ringId)`; "" clears it). Locally the ring is a
    // boolean, so turning it on requires owning at least one ring
    // from the Store; at connect time the first owned ring id is sent.
    fun ownsAnyRing(): Boolean =
        StoreCatalog.itemsForKind(StoreCatalog.KIND_RING).any { cosmeticsStore.isOwned(it.id) }

    // A disconnect ask expires 24 h after it was made (server: `timedOut`).
    LaunchedEffect(disconnectOutgoing, disconnectIncoming) {
        if (cpStore.clearExpiredDisconnectAsk()) {
            notice("Disconnect request expired after 24 h.")
        }
    }

    // When connected, pull the server CP state on open (partner /
    // ring / requests / disconnect / heartbeat) and the memories.
    // A null / not-ok answer keeps the local state. A valid answer
    // with no CP deliberately does NOT clear a local partner — only
    // an explicit disconnect does.
    LaunchedEffect(userId) {
        val uid = userId ?: return@LaunchedEffect
        if (!cpStore.hasApi) return@LaunchedEffect
        val cp = cpStore.refreshFromServer() ?: return@LaunchedEffect
        if (cp.state == "active") {
            val name = cp.partnerName(uid)
            store.setCpPartner(name)
            partner = name
            val ring = cp.ringId != null
            store.setCpRing(ring)
            ringOn = ring
            // Batch 2: level data for CpLevelScreen.
            cpLevel = cp.level
            cpIntimacy = cp.intimacy
            cpLevelSending = cp.levelSending
            cpLevelReceiving = cp.levelReceiving
            cpActivatedAt = cp.activatedAt
        }
        val rows = cpStore.memoriesFromServer()
        if (rows != null) {
            // The server keeps ONE text field per memory; the local
            // title+note split is flattened (title = text).
            memories = rows.map {
                MeLocalStore.CpMemory(
                    title = it.body,
                    note = "",
                    date = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(it.createdAt)),
                )
            }
        }
    }

    if (openScreen == "ranking") {
        CpRankingScreen(navGuard) { openScreen = null }
        return
    }

    // Batch 2: tapping the partner opens the CP level screen.
    if (showLevelScreen && partner != null) {
        CpLevelScreen(
            partnerName = partner ?: "",
            partnerAvatarUrl = null,
            level = cpLevel,
            intimacy = cpIntimacy,
            levelSending = cpLevelSending,
            levelReceiving = cpLevelReceiving,
            loveDays = loveDays(cpActivatedAt, System.currentTimeMillis()),
            navGuard = navGuard,
            onBack = { showLevelScreen = false },
        )
        return
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect CP", color = Color.White) },
            text = {
                Text(
                    "Ask ${partner ?: "your CP partner"} to disconnect? They must accept before the CP ends. In the full app asking costs 20,000,000 coins, paid up front and not refunded if they refuse." +
                        if (cpStore.hasApi) "" else " This is local only — nothing is sent to a server.",
                    color = Color.White,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    navGuard.tryNavigate {
                        if (coins < CP_REQUEST_COST_COINS) {
                            notice("Not enough coins — asking to disconnect costs 20,000,000 coins.")
                        } else if (cpStore.hasApi) {
                            scope.launch {
                                val response = cpStore.requestDisconnectOnServer()
                                if (response?.ok == true) {
                                    confirmDisconnect = false
                                    notice("Disconnect requested — waiting for your partner to accept.")
                                } else {
                                    notice("Could not send the disconnect request — try again.")
                                }
                            }
                        } else {
                            cpStore.setDisconnectOutgoing(true)
                            confirmDisconnect = false
                            notice("Disconnect requested (local) — waiting for your partner to accept.")
                        }
                    }
                }) { Text("Ask to disconnect", color = VybeDColors.Danger) }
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

            // ---- Incoming CP request (accept / decline) ----
            val incoming = incomingRequest
            if (incoming != null && partner == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(16.dp),
                ) {
                    Text(
                        text = "$incoming sent you a CP request.",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Accept to become CP partners, or decline to turn it down.",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                navGuard.tryNavigate {
                                    if (cpStore.hasApi) {
                                        scope.launch {
                                            val response = cpStore.respondOnServer(true)
                                            val cp = response?.cp
                                            if (response?.ok == true && cp != null) {
                                                val name = cp.partnerName(userId ?: "")
                                                store.setCpPartner(name)
                                                partner = name
                                                notice("You are now CP partners with $name.")
                                            } else {
                                                notice("Could not accept — try again.")
                                            }
                                        }
                                    } else {
                                        store.setCpPartner(incoming)
                                        cpStore.setIncomingRequest(null)
                                        partner = incoming
                                        notice("You are now CP partners with $incoming (local).")
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VybeDColors.Gold,
                                contentColor = Color.Black,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Accept CP", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(
                            onClick = {
                                navGuard.tryNavigate {
                                    if (cpStore.hasApi) {
                                        scope.launch {
                                            val response = cpStore.respondOnServer(false)
                                            if (response?.ok == true) {
                                                notice("CP request from $incoming declined.")
                                            } else {
                                                notice("Could not decline — try again.")
                                            }
                                        }
                                    } else {
                                        cpStore.setIncomingRequest(null)
                                        notice("CP request from $incoming declined (local).")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Decline", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            val currentPartner = partner
            if (currentPartner == null) {
                // ---- No partner: request UI with local user picker ----
                val outgoing = outgoingRequest
                if (outgoing != null) {
                    Text(
                        "CP invitation sent.",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "CP invitation sent to $outgoing. Waiting for your friend to accept.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Cancelling is free — the 20,000,000-coin request fee is not refunded in the full app.",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    MeSpacer()
                    MePurpleButton("Cancel request") {
                        navGuard.tryNavigate {
                            cpStore.setOutgoingRequest(null)
                            notice("CP request to $outgoing cancelled (local).")
                        }
                    }
                } else {
                    Text(
                        "No CP partner yet.",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Pick someone to send a CP request to. A request costs 20,000,000 coins in the full app — no coins move locally yet. CP needs mutual follows there; the server checks that when the request is sent. Local only — the request stays pending until they accept.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                    MeSpacer()
                    MeSectionLabel("People (local contacts)")
                    Spacer(modifier = Modifier.height(8.dp))
                    // Server wiring note: these are display names only
                    // — the server needs a mutual-follow USER ID to
                    // send a request (`cpRequest`), so sending stays
                    // local until the picker carries real ids (see
                    // CpStore.sendRequestOnServer).
                    for (name in LOCAL_CP_CONTACTS) {
                        MeRow(
                            title = name,
                            subtitle = "Send CP request • 20,000,000 coins",
                            onClick = {
                                navGuard.tryNavigate {
                                    if (coins < CP_REQUEST_COST_COINS) {
                                        notice("Not enough coins — a CP request costs 20,000,000 coins.")
                                    } else {
                                        cpStore.setOutgoingRequest(name)
                                        notice("CP request sent to $name (local).")
                                    }
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            } else {
                // ---- Partner state (tap → CP level screen) ----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        navGuard.tryNavigate { showLevelScreen = true }
                    },
                ) {
                // GIF DP: CP partner avatar (animated .gif when the
                // backend delivers an avatar URL).
                UserAvatar(
                    imageUrl = null,
                    displayName = currentPartner,
                    modifier = Modifier.size(64.dp),
                    fontSize = 26.sp,
                )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(currentPartner, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Your CP partner (local)", color = VybeDColors.Muted, fontSize = 12.sp)
                    }
                }
                MeSpacer()

                // ---- Incoming disconnect ask (accept / decline) ----
                if (disconnectIncoming) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(16.dp),
                    ) {
                        Text(
                            text = "$currentPartner wants to disconnect.",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    navGuard.tryNavigate {
                                        if (cpStore.hasApi) {
                                            scope.launch {
                                                val response = cpStore.respondDisconnectOnServer(true)
                                                if (response?.ok == true) {
                                                    store.setCpPartner(null)
                                                    store.setCpRing(false)
                                                    partner = null
                                                    ringOn = false
                                                    notice("CP disconnected.")
                                                } else {
                                                    notice("Could not disconnect — try again.")
                                                }
                                            }
                                        } else {
                                            store.setCpPartner(null)
                                            store.setCpRing(false)
                                            cpStore.setDisconnectIncoming(false)
                                            cpStore.setDisconnectOutgoing(false)
                                            partner = null
                                            ringOn = false
                                            notice("CP disconnected (local).")
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VybeDColors.Gold,
                                    contentColor = Color.Black,
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Accept disconnect", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    navGuard.tryNavigate {
                                        if (cpStore.hasApi) {
                                            scope.launch {
                                                val response = cpStore.respondDisconnectOnServer(false)
                                                if (response?.ok == true) {
                                                    notice("Disconnect declined — you are still CP partners.")
                                                } else {
                                                    notice("Could not decline — try again.")
                                                }
                                            }
                                        } else {
                                            cpStore.setDisconnectIncoming(false)
                                            notice("Disconnect declined — you are still CP partners (local).")
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Decline", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                    MeSpacer()
                }

                // ---- Outgoing disconnect request (pending) ----
                if (disconnectOutgoing && !disconnectIncoming) {
                    Text(
                        "Disconnect requested — waiting for $currentPartner to accept.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                    )
                    MeSpacer()
                    MePurpleButton("Cancel disconnect request") {
                        navGuard.tryNavigate {
                            cpStore.setDisconnectOutgoing(false)
                            notice("Disconnect request cancelled (local).")
                        }
                    }
                    MeSpacer()
                }

                // ---- Ring button ----
                MeGoldButton(
                    text = if (ringOn) "💍  Ring on — tap to turn off" else "💍  Show CP ring",
                    onClick = {
                        navGuard.tryNavigate {
                            val next = !ringOn
                            if (next && !ownsAnyRing()) {
                                notice("You don't own a ring yet — buy one in the Store first.")
                            } else if (cpStore.hasApi) {
                                // The server needs an owned ring id to
                                // set one (null clears it); the first
                                // owned ring is sent.
                                val ringId = if (next) {
                                    StoreCatalog.itemsForKind(StoreCatalog.KIND_RING)
                                        .firstOrNull { cosmeticsStore.isOwned(it.id) }?.id
                                } else {
                                    null
                                }
                                scope.launch {
                                    if (cpStore.setRingOnServer(ringId)) {
                                        store.setCpRing(next)
                                        ringOn = next
                                        notice(if (next) "CP ring on." else "CP ring off.")
                                    } else {
                                        notice("Could not change the ring — try again.")
                                    }
                                }
                            } else {
                                store.setCpRing(next)
                                ringOn = next
                                notice(if (next) "CP ring on." else "CP ring off.")
                            }
                        }
                    },
                )
                MeSpacer()

                // ---- Heartbeat panel ----
                HeartbeatPanel(
                    heartbeat = heartbeat,
                    navGuard = navGuard,
                    onStart = {
                        if (cpStore.hasApi) {
                            scope.launch { cpStore.heartbeatOnServer("start") }
                        } else {
                            cpStore.startHeartbeatRound()
                        }
                    },
                    onChoose = { choice ->
                        if (cpStore.hasApi) {
                            scope.launch { cpStore.heartbeatOnServer("choose", choice) }
                        } else {
                            cpStore.chooseHeartbeatChoice(choice)
                        }
                    },
                    onClose = {
                        if (cpStore.hasApi) {
                            scope.launch { cpStore.heartbeatOnServer("close") }
                        } else {
                            cpStore.closeHeartbeatRound()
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
                                val title = memoryTitle.trim()
                                val note = memoryNote.trim()
                                if (cpStore.hasApi) {
                                    // The server keeps ONE text field;
                                    // title + note join into it (the
                                    // 500-char cap is enforced locally
                                    // by addCpMemory, same as server).
                                    val text = if (note.isBlank()) title else "$title\n$note"
                                    scope.launch {
                                        if (cpStore.addMemoryOnServer(text)) {
                                            store.addCpMemory(title, note)
                                            memories = store.cpMemories()
                                            memoryTitle = ""
                                            memoryNote = ""
                                            addMemory = false
                                            notice("Memory saved.")
                                        } else {
                                            notice("Could not save the memory — try again.")
                                        }
                                    }
                                } else {
                                    store.addCpMemory(title, note)
                                    memories = store.cpMemories()
                                    memoryTitle = ""
                                    memoryNote = ""
                                    addMemory = false
                                    notice("Memory saved locally.")
                                }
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

                // ---- Disconnect (request, partner must accept) ----
                if (!disconnectOutgoing && !disconnectIncoming) {
                    MePurpleButton("Disconnect CP") {
                        navGuard.tryNavigate { confirmDisconnect = true }
                    }
                    MeSpacer()
                }
            }

            // ---- CP Ranking (both states) ----
            MePurpleButton("CP Ranking") {
                navGuard.tryNavigate { openScreen = "ranking" }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Heartbeat panel (Flutter `mine_social_screens.dart`): IDLE shows the
 * Heartbeat button; SELECTING shows ❤️ A / ❤️ B; WAITING_PARTNER shows
 * both picks (partner "waiting" until the server delivers their choice);
 * MATCHED / MISMATCHED show the result + Close Heartbeat.
 */
@Composable
private fun HeartbeatPanel(
    heartbeat: CpHeartbeat,
    navGuard: NavGuard,
    onStart: () -> Unit,
    onChoose: (String) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleMid)
            .padding(16.dp),
    ) {
        Text(
            text = when (heartbeat.phase) {
                CpHeartbeatPhase.IDLE -> "Heartbeat"
                CpHeartbeatPhase.SELECTING -> "Choose heartbeat"
                CpHeartbeatPhase.WAITING_PARTNER -> "Heartbeat: waiting for partner"
                CpHeartbeatPhase.MATCHED -> "Heartbeat matched ❤️"
                CpHeartbeatPhase.MISMATCHED -> "Heartbeat did not match"
            },
            color = VybeDColors.Gold,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (heartbeat.phase != CpHeartbeatPhase.IDLE) {
            Text(
                text = "You: ${heartbeat.myChoice.ifEmpty { "waiting" }} • Partner: ${heartbeat.partnerChoice.ifEmpty { "waiting" }}",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        when (heartbeat.phase) {
            CpHeartbeatPhase.IDLE -> {
                MeGoldButton("❤️  Heartbeat") {
                    navGuard.tryNavigate { onStart() }
                }
            }
            CpHeartbeatPhase.SELECTING -> {
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { navGuard.tryNavigate { onChoose("A") } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("❤️ A", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { navGuard.tryNavigate { onChoose("B") } },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("❤️ B", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
            else -> {
                OutlinedButton(
                    onClick = { navGuard.tryNavigate { onClose() } },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Close Heartbeat", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (heartbeat.phase == CpHeartbeatPhase.WAITING_PARTNER) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your partner's choice arrives from the server after the backend connects.",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
            )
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
