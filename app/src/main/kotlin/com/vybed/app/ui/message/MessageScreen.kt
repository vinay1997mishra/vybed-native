package com.vybed.app.ui.message

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.voice.VoiceController
import com.vybed.app.ui.call.DirectCallScreen
import com.vybed.app.ui.call.IncomingCall
import com.vybed.app.ui.call.IncomingCallHost
import com.vybed.app.ui.call.IncomingCallStore
import com.vybed.app.ui.gifts.BackpackStore
import com.vybed.app.ui.gifts.CustomGiftStore
import com.vybed.app.ui.gifts.GiftCategory
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.gifts.giftItemForOwned
import com.vybed.app.ui.gifts.giftsForCategory
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.settings.BlocklistStore
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Message tab — DM inbox + chat (Dart `messages_screen.dart` and
 * `conversation_screen.dart`).
 *
 * Phase 4, Page 3 of 4 — LOCAL ONLY when [api] is null (no backend,
 * no network): conversations (unread + muted), per-chat messages
 * (text, gifts, red envelopes) and the official feed are persisted
 * in "vybed_local" through [MessageStore], so everything survives a
 * restart. Opening a chat marks it read. Every tap does something
 * real: new-message picker, gift picker, red-envelope create/claim,
 * official feed, mute and delete.
 *
 * Batch 1c wiring: pass a [BackendApi] + [userId] (connect step)
 * and the store syncs instead — inbox/thread/official refresh,
 * server sends, server mute/delete, server envelope send/claim,
 * plus the Flutter 5s foreground poll (inbox refresh + incoming
 * 1-to-1-call check) and the FCM push-token sync. A null/error
 * server response keeps the local state and the error surfaces as
 * a snackbar — never raw JSON, never a crash.
 *
 * NOTE (backend later): red envelopes are VIP6-gated in the Flutter
 * app — that gating is backend data and is NOT enforced here; see
 * [MessageStore].
 */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageScreen(
    navGuard: NavGuard,
    /** Batch 1c: null (default) = disconnected, local-only. Set by the connect step. */
    api: BackendApi? = null,
    /** Batch 1c: my user id for the server calls; null = disconnected. */
    userId: String? = null,
    /** LiveKit wiring (2026-12-08): null = voice nahi. */
    voiceController: VoiceController? = null,
) {
    val context = LocalContext.current
    val store = remember(api, userId) {
        MessageStore(
            context,
            api,
            userId,
            // Global Block gap e: a DM to a blocked user is refused
            // before sending (the store surfaces "You can't message
            // this user" via takeLastError, like a server refusal).
            isUserBlocked = { BlocklistStore.get(context).isBlocked(it) },
        )
    }
    val state by store.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // Batch 1c — Flutter `MessagesScreen.initState` 5s foreground
    // poll (audit §3 row 2): inbox refresh + incoming-call check,
    // only while connected and only while this tab is composed
    // (leaving the tab cancels the effect, like Flutter's
    // foreground-only timer). Also the first-run refresh + FCM
    // push-token sync. Disconnected: the whole block is a no-op.
    LaunchedEffect(store) {
        if (!store.isConnected) return@LaunchedEffect
        store.refreshInbox()
        store.refreshOfficial()
        store.syncPushToken()
        while (true) {
            delay(5_000)
            store.syncPushToken()
            store.refreshInbox()
            store.checkIncomingCall()
        }
    }

    // Local view switch — inbox / chat / picker / official feed.
    var openChatId by remember { mutableStateOf<String?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var showOfficial by remember { mutableStateOf(false) }
    var openOfficialId by remember { mutableStateOf<String?>(null) }

    // Batch 2 — 1-to-1 calls: the ringing call published by
    // MessageStore.checkIncomingCall (5s poll, Batch 1c) drives the
    // incoming-call dialog; accepting or tapping the header call
    // button opens DirectCallScreen. Local-only until connected.
    val incomingCallStore = remember { IncomingCallStore() }
    val ringingCall by store.incomingCall.collectAsState()
    var activeCall by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(ringingCall) {
        val call = ringingCall ?: return@LaunchedEffect
        val callerName = state.conversations
            .firstOrNull { it.id == call.callerUserId }?.name ?: "Unknown caller"
        val createdMillis = if (call.createdAt < 1_000_000_000_000L) call.createdAt * 1000L else call.createdAt
        incomingCallStore.showIncoming(
            IncomingCall(
                callId = call.id,
                callerName = callerName,
                createdAtMillis = createdMillis,
            ),
        )
    }
    // Long-press action sheet target + delete confirmation target.
    var actionTarget by remember { mutableStateOf<DmConversation?>(null) }
    var confirmDelete by remember { mutableStateOf<DmConversation?>(null) }

    val openChat = openChatId?.let { id -> state.conversations.firstOrNull { it.id == id } }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                openChat != null -> ChatScreen(
                    store = store,
                    conversation = openChat,
                    messages = state.messages[openChat.id].orEmpty(),
                    onBack = { openChatId = null },
                    onNotice = ::notice,
                    onCall = { conversation ->
                        navGuard.tryNavigate {
                            scope.launch {
                                val response = if (store.isConnected) {
                                    store.startDirectCall(conversation.id)
                                } else {
                                    null
                                }
                                val callId = response?.takeIf { it.ok }?.call?.id
                                    ?: "local-${conversation.id}-${System.currentTimeMillis()}"
                                if (response != null && !response.ok) {
                                    notice(response.error ?: "Could not start the call.")
                                    return@launch
                                }
                                activeCall = callId to conversation.name
                            }
                        }
                    },
                )
                showPicker -> UserPickerScreen(
                    users = pickerUsers(state.conversations),
                    onBack = { showPicker = false },
                    onPick = { user ->
                        navGuard.tryNavigate {
                            store.ensureConversation(user.id, user.name)
                            showPicker = false
                            openChatId = user.id
                        }
                    },
                )
                showOfficial -> OfficialFeedScreen(
                    messages = state.official,
                    openMessageId = openOfficialId,
                    onBack = {
                        if (openOfficialId != null) openOfficialId = null
                        else showOfficial = false
                    },
                    onOpen = { openOfficialId = it.id },
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 12.dp),
                    ) {
                        Text(
                            text = "Messages",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.align(Alignment.CenterStart),
                        )
                        IconButton(
                            onClick = {
                                navGuard.tryNavigate { showPicker = true }
                            },
                            modifier = Modifier.align(Alignment.CenterEnd),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "New message",
                                tint = VybeDColors.Gold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Official / system feed row (Dart `_SystemFeedScreen`).
                    OfficialRow(onTap = { navGuard.tryNavigate { showOfficial = true } })
                    if (state.conversations.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mail,
                                    contentDescription = null,
                                    tint = VybeDColors.PurpleLight,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )
                                Text(
                                    text = "No conversations yet",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap + to start a new conversation.",
                                    color = VybeDColors.Muted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(state.conversations, key = { it.id }) { conversation ->
                                ConversationRow(
                                    conversation = conversation,
                                    // WhatsApp-style: the inbox shows the
                                    // Seen ticks when the last message is mine.
                                    lastStatus = state.messages[conversation.id]
                                        ?.lastOrNull()
                                        ?.deliveryStatus(),
                                    onTap = {
                                        navGuard.tryNavigate {
                                            store.markRead(conversation.id)
                                            openChatId = conversation.id
                                        }
                                    },
                                    onLongPress = { actionTarget = conversation },
                                )
                            }
                        }
                    }
                }
            }

            // ---- 1-to-1 call overlays (Batch 2) ----
            IncomingCallHost(
                store = incomingCallStore,
                onAccepted = { call ->
                    scope.launch { store.respondDirectCall(call.callId, true) }
                    activeCall = call.callId to call.callerName
                },
            )
            activeCall?.let { (callId, peerName) ->
                DirectCallScreen(
                    callId = callId,
                    peerName = peerName,
                    onClose = {
                        scope.launch { store.endDirectCall(callId) }
                        activeCall = null
                    },
                    voiceController = voiceController,
                )
            }

            // ---- Long-press actions: mute / delete (Dart parity) ----
            actionTarget?.let { target ->
                ModalBottomSheet(
                    onDismissRequest = { actionTarget = null },
                    sheetState = rememberModalBottomSheetState(),
                    containerColor = VybeDColors.PurpleMid,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = target.name,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    // Batch 1c: server mute first when
                                    // connected (local flag from the
                                    // server list), local toggle when
                                    // disconnected. The notice reads
                                    // the flag AFTER the call.
                                    scope.launch {
                                        store.toggleMuteRemote(target.id)
                                        val muted = store.conversation(target.id)?.muted
                                            ?: target.muted
                                        notice(
                                            if (muted) "${target.name} muted"
                                            else "${target.name} unmuted",
                                        )
                                        store.takeLastError()?.let { notice(it) }
                                        actionTarget = null
                                    }
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeOff,
                                contentDescription = null,
                                tint = VybeDColors.Gold,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (target.muted) "Unmute" else "Mute",
                                color = Color.White,
                                fontSize = 15.sp,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    actionTarget = null
                                    confirmDelete = target
                                }
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = VybeDColors.Danger,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Delete conversation",
                                color = VybeDColors.Danger,
                                fontSize = 15.sp,
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }
                }
            }

            // ---- Delete confirmation ----
            confirmDelete?.let { target ->
                AlertDialog(
                    onDismissRequest = { confirmDelete = null },
                    title = { Text("Delete conversation?") },
                    text = {
                        Text(
                            "This deletes the chat with ${target.name} and all " +
                                "its messages on this device.",
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                // Batch 1c: server delete-for-me first
                                // when connected; the chat only closes
                                // when the delete actually applied.
                                scope.launch {
                                    val deleted = store.deleteConversationRemote(target.id)
                                    if (deleted) {
                                        if (openChatId == target.id) openChatId = null
                                        confirmDelete = null
                                        notice("Conversation deleted")
                                    } else {
                                        confirmDelete = null
                                        store.takeLastError()?.let { notice(it) }
                                            ?: notice("Couldn't delete conversation")
                                    }
                                }
                            },
                        ) { Text("Delete", color = VybeDColors.Danger) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
                    },
                )
            }
        }
    }
}

@Composable
private fun OfficialRow(onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(VybeDColors.Gold),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Verified,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "VybeD Official",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Official notices and app information",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun ConversationRow(
    conversation: DmConversation,
    lastStatus: DmStatus?,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onTap, onLongClick = onLongPress)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // GIF DP: conversation avatar (animated .gif when the backend
        // delivers an avatar URL); initial tile until then.
        UserAvatar(
            imageUrl = null,
            displayName = conversation.name,
            modifier = Modifier.size(48.dp),
            fontSize = 20.sp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.name,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (conversation.muted) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.VolumeOff,
                        contentDescription = "Muted",
                        tint = VybeDColors.Muted,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = conversation.time,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Seen ticks, only when the last message is mine
                // (null for incoming last messages).
                lastStatus?.let { status ->
                    MessageTicks(
                        status = status,
                        tint = if (status == DmStatus.SEEN) {
                            SeenBlue
                        } else {
                            VybeDColors.Muted
                        },
                        modifier = Modifier.padding(end = 4.dp),
                    )
                }
                Text(
                    text = conversation.lastMessage.ifEmpty { "No messages yet" },
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // Muted conversations show no unread badge.
                if (conversation.unread > 0 && !conversation.muted) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.Gold),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (conversation.unread > 9) "9+" else conversation.unread.toString(),
                            color = VybeDColors.DarkText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                        )
                    }
                }
            }
        }
    }
}

/** New-message user picker — search filters the local user list. */
@Composable
private fun UserPickerScreen(
    users: List<DmConversation>,
    onBack: () -> Unit,
    onPick: (DmConversation) -> Unit,
) {
    BackHandler { onBack() }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, users) {
        if (query.isBlank()) users
        else users.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to messages",
                    tint = Color.White,
                )
            }
            Text(
                text = "New message",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search users") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = VybeDColors.Muted,
                )
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No users match \"$query\"",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { it.id }) { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(user) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        UserAvatar(
                            imageUrl = null,
                            displayName = user.name,
                            modifier = Modifier.size(44.dp),
                            fontSize = 18.sp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = user.name,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** Official / system feed — list + detail view (Dart `_SystemFeedScreen`). */
@Composable
private fun OfficialFeedScreen(
    messages: List<OfficialMessage>,
    openMessageId: String?,
    onBack: () -> Unit,
    onOpen: (OfficialMessage) -> Unit,
) {
    BackHandler { onBack() }
    val open = openMessageId?.let { id -> messages.firstOrNull { it.id == id } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "VybeD Official",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        if (open != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Text(
                    text = open.title,
                    color = VybeDColors.Gold,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = open.time, color = VybeDColors.Muted, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(text = open.body, color = Color.White, fontSize = 15.sp)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(messages, key = { it.id }) { message ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(message) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Text(
                            text = message.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = message.body,
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = message.time,
                            color = VybeDColors.Muted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Chat screen UI — same file, switched from the inbox by local state.
 * Text, gifts and red envelopes are all local-only and persisted
 * through [MessageStore].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatScreen(
    store: MessageStore,
    conversation: DmConversation,
    messages: List<DmMessage>,
    onBack: () -> Unit,
    onNotice: (String) -> Unit,
    /** Batch 2: header call button — opens DirectCallScreen. */
    onCall: (DmConversation) -> Unit = {},
) {
    BackHandler { onBack() }
    var draft by remember { mutableStateOf("") }
    var showGiftSheet by remember { mutableStateOf(false) }
    var showEnvelopeSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Batch 1c: "(local only)" suffixes below only apply when
    // disconnected; connected sends/claims go through the server.
    val localOnlySuffix = if (store.isConnected) "" else " (local only)"

    // Local-only delivery simulation: opening the chat means the
    // channel is live, so my sent messages are delivered.
    LaunchedEffect(conversation.id) {
        store.markOutgoingDelivered(conversation.id)
        // Batch 1c: server thread + envelopes on open (no-op when
        // disconnected). Reading the thread marks messages read
        // server-side, so merged `read_at` values turn the Seen
        // ticks real instead of simulated.
        if (store.isConnected) {
            store.refreshThread(conversation.id)
            store.refreshEnvelopes(conversation.id)
        }
    }
    // Claim sheet tracks the envelope by id and looks it up from the
    // live message list, so it refreshes to "already claimed" after
    // a claim instead of holding a stale snapshot.
    var claimTargetId by remember { mutableStateOf<String?>(null) }
    val claimTarget = claimTargetId?.let { id -> messages.firstOrNull { it.id == id } }

    // A NEW incoming message while the chat is open means the other
    // side read my messages — mark them Seen. The remembered
    // baseline (per chat) stops the first composition — seeded
    // replies already there — from marking everything Seen at once;
    // only a genuinely new incoming message triggers it.
    var baselineIncomingId by remember(conversation.id) { mutableStateOf<String?>(null) }
    val lastIncomingId = messages.lastOrNull { !it.fromMe }?.id
    LaunchedEffect(lastIncomingId) {
        val id = lastIncomingId ?: return@LaunchedEffect
        if (baselineIncomingId == null) {
            baselineIncomingId = id
            return@LaunchedEffect
        }
        if (baselineIncomingId != id) {
            baselineIncomingId = id
            store.markOutgoingSeen(conversation.id)
        }
    }

    // Batch 1c: server send first when connected (nothing is
    // appended on failure, so the draft stays for a retry); local
    // send when disconnected. The server error, if any, shows as a
    // plain-words snackbar — never raw JSON.
    fun sendText() {
        val text = draft
        scope.launch {
            if (store.sendMessage(conversation.id, text)) draft = ""
            store.takeLastError()?.let { onNotice(it) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header: back + name (+ muted mark).
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to messages",
                    tint = Color.White,
                )
            }
            UserAvatar(
                imageUrl = null,
                displayName = conversation.name,
                modifier = Modifier.size(40.dp),
                fontSize = 17.sp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = conversation.name,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            // Batch 2: 1-to-1 call button (Flutter chat header).
            IconButton(onClick = { onCall(conversation) }) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call ${conversation.name}",
                    tint = VybeDColors.Gold,
                )
            }
            if (conversation.muted) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.VolumeOff,
                    contentDescription = "Muted",
                    tint = VybeDColors.Muted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        // Message list.
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.fromMe) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    },
                ) {
                    when (message.kind) {
                        DmKind.TEXT -> TextBubble(message = message)
                        DmKind.GIFT -> GiftBubble(message = message)
                        DmKind.ENVELOPE -> EnvelopeBubble(
                            message = message,
                            onTap = { claimTargetId = message.id },
                        )
                    }
                }
            }
        }
        // Typing box + gift / envelope / send.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { showGiftSheet = true }) {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = "Send a gift",
                    tint = VybeDColors.Gold,
                )
            }
            IconButton(onClick = { showEnvelopeSheet = true }) {
                Text(
                    text = "\uD83E\uDDE7",
                    fontSize = 22.sp,
                )
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Type a message") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(4.dp))
            IconButton(
                onClick = { sendText() },
                enabled = draft.isNotBlank(),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send message",
                    tint = if (draft.isNotBlank()) VybeDColors.Gold else VybeDColors.Muted,
                )
            }
        }
    }

    // ---- Gift picker sheet (reuses the room gift catalogue) ----
    if (showGiftSheet) {
        ModalBottomSheet(
            onDismissRequest = { showGiftSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = VybeDColors.PurpleMid,
        ) {
            DmGiftPicker(
                onSend = { gift ->
                    // Batch 1c: server gift send when connected
                    // (nothing appended on failure); local when not.
                    scope.launch {
                        if (store.sendGiftMessage(conversation.id, gift)) {
                            showGiftSheet = false
                            onNotice("${gift.name} sent$localOnlySuffix")
                        }
                        store.takeLastError()?.let { onNotice(it) }
                    }
                },
                onClose = { showGiftSheet = false },
            )
        }
    }

    // ---- Red envelope create sheet ----
    if (showEnvelopeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showEnvelopeSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = VybeDColors.PurpleMid,
        ) {
            EnvelopeCreateSheet(
                onSend = { total, slots ->
                    // Batch 1c: server envelope first when connected
                    // (never retried — a second send would cut coins
                    // again); local when disconnected.
                    scope.launch {
                        if (store.sendEnvelopeMessage(conversation.id, total, slots)) {
                            showEnvelopeSheet = false
                            onNotice("Red envelope sent$localOnlySuffix")
                        }
                        store.takeLastError()?.let { onNotice(it) }
                    }
                },
                onClose = { showEnvelopeSheet = false },
            )
        }
    }

    // ---- Red envelope claim sheet ----
    claimTarget?.let { envelope ->
        ModalBottomSheet(
            onDismissRequest = { claimTargetId = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = VybeDColors.PurpleMid,
        ) {
            EnvelopeClaimSheet(
                message = envelope,
                onClaim = {
                    // Batch 1c: server claim (server amount wins)
                    // when connected and the envelope has a server
                    // id; local claim otherwise. On failure the
                    // envelope stays unclaimed and the error shows.
                    scope.launch {
                        val amount = store.claimEnvelopeMessage(conversation.id, envelope.id)
                        if (amount != null) {
                            onNotice("You received $amount coins$localOnlySuffix")
                        }
                        store.takeLastError()?.let { onNotice(it) }
                    }
                },
                onClose = { claimTargetId = null },
            )
        }
    }
}

/**
 * WhatsApp-style delivery ticks, outgoing messages only:
 * single tick = Sent, double tick = Delivered, blue double tick =
 * Seen. Incoming messages never get ticks ([DmMessage.deliveryStatus]
 * returns null for them).
 */
@Composable
private fun MessageTicks(
    status: DmStatus,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = if (status == DmStatus.SENT) Icons.Default.Done else Icons.Default.DoneAll,
        contentDescription = when (status) {
            DmStatus.SENT -> "Sent"
            DmStatus.DELIVERED -> "Delivered"
            DmStatus.SEEN -> "Seen"
        },
        tint = tint,
        modifier = modifier.size(14.dp),
    )
}

/** WhatsApp blue for Seen ticks; the muted tint for Sent/Delivered. */
private val SeenBlue = Color(0xFF53BDEB)

@Composable
private fun TextBubble(message: DmMessage) {
    Column(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .clip(
                RoundedCornerShape(
                    topStart = 14.dp,
                    topEnd = 14.dp,
                    bottomStart = if (message.fromMe) 14.dp else 4.dp,
                    bottomEnd = if (message.fromMe) 4.dp else 14.dp,
                ),
            )
            .background(
                if (message.fromMe) VybeDColors.Gold else VybeDColors.PurpleMid,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            text = message.text,
            color = if (message.fromMe) VybeDColors.DarkText else Color.White,
            fontSize = 14.sp,
        )
        Row(
            modifier = Modifier.align(Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message.time,
                color = if (message.fromMe) {
                    VybeDColors.DarkText.copy(alpha = 0.7f)
                } else {
                    VybeDColors.Muted
                },
                fontSize = 10.sp,
            )
            // Delivery ticks — my messages only, next to the time.
            if (message.fromMe) {
                Spacer(modifier = Modifier.width(4.dp))
                val status = message.deliveryStatus() ?: DmStatus.SENT
                MessageTicks(
                    status = status,
                    tint = if (status == DmStatus.SEEN) {
                        SeenBlue
                    } else {
                        VybeDColors.DarkText.copy(alpha = 0.7f)
                    },
                )
            }
        }
    }
}

@Composable
private fun GiftBubble(message: DmMessage) {
    Column(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = message.giftGlyph, fontSize = 40.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = message.giftName,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${message.giftCost} coins",
            color = VybeDColors.Gold,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(
                text = "Gift sent (local only) • ${message.time}",
                color = VybeDColors.Muted,
                fontSize = 10.sp,
            )
            if (message.fromMe) {
                Spacer(modifier = Modifier.width(4.dp))
                val status = message.deliveryStatus() ?: DmStatus.SENT
                MessageTicks(
                    status = status,
                    tint = if (status == DmStatus.SEEN) SeenBlue else VybeDColors.Muted,
                )
            }
        }
    }
}

@Composable
private fun EnvelopeBubble(message: DmMessage, onTap: () -> Unit) {
    Column(
        modifier = Modifier
            .widthIn(max = 280.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFFB71C1C))
            .clickable(onClick = onTap)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "\uD83E\uDDE7", fontSize = 36.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Red envelope",
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "${message.envelopeTotal} coins • ${message.envelopeSlots} slots",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 12.sp,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 4.dp),
        ) {
            Text(
                text = if (message.envelopeClaimed) {
                    "Claimed: ${message.envelopeClaimedAmount} coins • ${message.time}"
                } else {
                    "Tap to claim • ${message.time}"
                },
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 10.sp,
            )
            if (message.fromMe) {
                Spacer(modifier = Modifier.width(4.dp))
                val status = message.deliveryStatus() ?: DmStatus.SENT
                MessageTicks(
                    status = status,
                    tint = if (status == DmStatus.SEEN) {
                        SeenBlue
                    } else {
                        Color.White.copy(alpha = 0.7f)
                    },
                )
            }
        }
    }
}

/** DM gift picker — same categories + prices as the room gift panel. */
@Composable
private fun DmGiftPicker(
    onSend: (GiftItem) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val backpackStore = remember { BackpackStore.get(context) }
    val customStore = remember { CustomGiftStore.get(context) }
    val ownedBackpack by backpackStore.owned.collectAsState()
    val customGifts by customStore.gifts.collectAsState()

    var category by remember { mutableStateOf(GiftCategory.POPULAR) }
    var selected by remember { mutableStateOf<GiftItem?>(null) }
    val gifts = remember(category, ownedBackpack, customGifts) {
        giftsForCategory(
            category,
            backpackGifts = ownedBackpack.map { giftItemForOwned(it) },
            customGifts = customGifts.map { it.toGiftItem() },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Send a gift",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local only — gifts are not sent to a server yet.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(GiftCategory.entries) { cat ->
                val isSelected = cat == category
                Text(
                    text = cat.label,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard,
                        )
                        .clickable { category = cat; selected = null }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
        ) {
            items(gifts) { gift ->
                val isSelected = gift == selected
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold.copy(alpha = 0.25f)
                            else VybeDColors.PurpleCard,
                        )
                        .clickable { selected = gift }
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = gift.emoji, fontSize = 30.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = gift.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${gift.coinCost} coins",
                        color = VybeDColors.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selected?.let { "${it.emoji} ${it.name} — ${it.coinCost} coins" }
                    ?: "Pick a gift first",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { selected?.let { onSend(it) } },
                enabled = selected != null,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Send", fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}

/** Red-envelope create sheet — total coins + slots, per-slot preview. */
@Composable
private fun EnvelopeCreateSheet(
    onSend: (total: Long, slots: Int) -> Unit,
    onClose: () -> Unit,
) {
    var totalText by remember { mutableStateOf("") }
    var slotsText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val total = totalText.toLongOrNull()
    val slots = slotsText.toIntOrNull()
    val valid = total != null && total > 0L && slots != null && slots in 1..20 && total >= slots
    val perSlot = if (valid) total!! / slots!! else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Text(
            text = "Send a red envelope",
            color = VybeDColors.Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local only — the envelope is claimed on this device. " +
                "VIP6 gating comes with the backend.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = totalText,
            onValueChange = { totalText = it.filter { ch -> ch.isDigit() }; error = null },
            label = { Text("Total coins") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = slotsText,
            onValueChange = { slotsText = it.filter { ch -> ch.isDigit() }; error = null },
            label = { Text("Number of slots (1–20)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when {
                perSlot != null -> "Each slot gets about $perSlot coins"
                totalText.isEmpty() || slotsText.isEmpty() -> "Enter a total and slots"
                else -> "Enter a valid amount (total > 0, slots 1–20, at least 1 coin per slot)"
            },
            color = if (perSlot != null) VybeDColors.Gold else VybeDColors.Muted,
            fontSize = 13.sp,
        )
        error?.let {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = it, color = VybeDColors.Danger, fontSize = 13.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            TextButton(onClick = onClose) { Text("Cancel") }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (valid) onSend(total!!, slots!!)
                    else error = "Enter a valid amount and slots first."
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB71C1C),
                    contentColor = Color.White,
                ),
            ) {
                Text("Send envelope", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** Red-envelope claim sheet — claim once, then shows "already claimed". */
@Composable
private fun EnvelopeClaimSheet(
    message: DmMessage,
    onClaim: () -> Unit,
    onClose: () -> Unit,
) {
    val perSlot = if (message.envelopeSlots > 0) {
        (message.envelopeTotal / message.envelopeSlots).coerceAtLeast(1L)
    } else {
        0L
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = "\uD83E\uDDE7", fontSize = 48.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Red envelope",
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${message.envelopeTotal} coins • ${message.envelopeSlots} slots",
            color = VybeDColors.Muted,
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        if (message.envelopeClaimed) {
            Text(
                text = "Already claimed",
                color = VybeDColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "You received ${message.envelopeClaimedAmount} coins (local only).",
                color = Color.White,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Text(
                text = "Each slot gets about $perSlot coins",
                color = Color.White,
                fontSize = 14.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onClaim,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFB71C1C),
                    contentColor = Color.White,
                ),
            ) {
                Text("Claim", fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onClose() }.padding(6.dp),
        )
    }
}
