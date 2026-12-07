package com.vybed.app.ui.message

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Message tab — DM inbox (Dart `MessagesScreen` in `messages_screen.dart`).
 *
 * Phase 2 part C state: inbox + chat screen UI, local-only.
 *
 * LOCAL PLACEHOLDER — backend later: the conversations below are local
 * placeholder data (names, last messages, times, unread counts) so the
 * inbox UI can be built and tapped through. The real inbox comes from
 * the server (`GET /api/messages/inbox`) when the backend arrives, and
 * sending a message will go through the server then — right now a sent
 * message is only added to the in-memory list of the open chat and is
 * lost on restart. No demo/fake claim is made anywhere: every
 * placeholder is labelled as such.
 *
 * TODO Phase 2 (backend): inbox API, real send/receive, unread sync,
 * mute/delete actions, pic/gift DM — Dart `MessagesScreen`.
 */

/** LOCAL PLACEHOLDER — backend later: one inbox conversation. */
private data class LocalConversation(
    val id: String,
    val name: String,
    val lastMessage: String,
    val time: String,
    val unread: Int,
)

/** LOCAL PLACEHOLDER — backend later: one chat bubble. */
private data class LocalChatMessage(
    val text: String,
    val fromMe: Boolean,
    val time: String,
)

/** LOCAL PLACEHOLDER — backend later: placeholder inbox, 6 conversations. */
private fun placeholderConversations(): List<LocalConversation> = listOf(
    LocalConversation(
        id = "dm_aarav",
        name = "Aarav",
        lastMessage = "Room me aa jao, singing chal rahi hai!",
        time = "18:42",
        unread = 2,
    ),
    LocalConversation(
        id = "dm_meera",
        name = "Meera",
        lastMessage = "Kal wali shayari bahut acchi thi",
        time = "17:15",
        unread = 1,
    ),
    LocalConversation(
        id = "dm_rohan",
        name = "Rohan",
        lastMessage = "Game khelte hain aaj raat?",
        time = "15:03",
        unread = 0,
    ),
    LocalConversation(
        id = "dm_anita",
        name = "Anita",
        lastMessage = "Thanks for the gift!",
        time = "Yesterday",
        unread = 0,
    ),
    LocalConversation(
        id = "dm_kabir",
        name = "Kabir",
        lastMessage = "Late night baatein, 11 baje",
        time = "Yesterday",
        unread = 3,
    ),
    LocalConversation(
        id = "dm_sana",
        name = "Sana",
        lastMessage = "Voice room ka link bhej do",
        time = "Mon",
        unread = 0,
    ),
)

/** LOCAL PLACEHOLDER — backend later: static starter messages per chat. */
private fun placeholderMessages(conversationId: String): List<LocalChatMessage> = when (conversationId) {
    "dm_aarav" -> listOf(
        LocalChatMessage("Hi! Room kab khologe?", fromMe = false, time = "18:30"),
        LocalChatMessage("Abhi 10 minute me kholta hoon", fromMe = true, time = "18:32"),
        LocalChatMessage("Room me aa jao, singing chal rahi hai!", fromMe = false, time = "18:42"),
    )
    "dm_meera" -> listOf(
        LocalChatMessage("Kal wali shayari bahut acchi thi", fromMe = false, time = "17:15"),
    )
    "dm_rohan" -> listOf(
        LocalChatMessage("Game khelte hain aaj raat?", fromMe = false, time = "15:03"),
    )
    "dm_anita" -> listOf(
        LocalChatMessage("Thanks for the gift!", fromMe = false, time = "Yesterday"),
    )
    "dm_kabir" -> listOf(
        LocalChatMessage("Late night baatein, 11 baje", fromMe = false, time = "Yesterday"),
    )
    else -> listOf(
        LocalChatMessage("Voice room ka link bhej do", fromMe = false, time = "Mon"),
    )
}

@Composable
fun MessageScreen(navGuard: NavGuard) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // LOCAL PLACEHOLDER — backend later: inbox state lives in memory.
    val conversations = remember {
        mutableStateListOf<LocalConversation>().apply {
            addAll(placeholderConversations())
        }
    }
    // Per-chat message lists, in memory only.
    val chatMessages = remember { mutableStateMapOf<String, SnapshotStateList<LocalChatMessage>>() }
    // Local switch between inbox and chat — no navigation, just state.
    var openChatId by remember { mutableStateOf<String?>(null) }

    val openChat = openChatId?.let { id -> conversations.firstOrNull { it.id == id } }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (openChat != null) {
                ChatScreen(
                    conversation = openChat,
                    messages = chatMessages.getOrPut(openChat.id) {
                        mutableStateListOf<LocalChatMessage>().apply {
                            addAll(placeholderMessages(openChat.id))
                        }
                    },
                    onBack = { openChatId = null },
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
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
                                navGuard.tryNavigate {
                                    // TODO Phase 2 (backend): new-message /
                                    // user-picker flow — no user list yet.
                                    notice("New message comes in Phase 2")
                                }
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
                    if (conversations.isEmpty()) {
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
                                    text = "Your direct messages will appear here.",
                                    color = VybeDColors.Muted,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(conversations, key = { it.id }) { conversation ->
                                ConversationRow(
                                    conversation = conversation,
                                    onTap = {
                                        navGuard.tryNavigate {
                                            // Opening a chat marks it read
                                            // locally; unread sync is backend.
                                            val index = conversations.indexOfFirst {
                                                it.id == conversation.id
                                            }
                                            if (index >= 0 && conversations[index].unread > 0) {
                                                conversations[index] = conversations[index]
                                                    .copy(unread = 0)
                                            }
                                            openChatId = conversation.id
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: LocalConversation,
    onTap: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onTap)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // LOCAL PLACEHOLDER — backend later: no avatar source yet;
        // initial-letter tile until the backend arrives.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleMid),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = conversation.name.firstOrNull()?.uppercase() ?: "?",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
        }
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
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = conversation.time,
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = conversation.lastMessage,
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (conversation.unread > 0) {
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

/**
 * Chat screen UI — same file, switched from the inbox by local state
 * ([MessageScreen.openChatId]). LOCAL PLACEHOLDER — backend later:
 * messages are static local data; sending only appends to the
 * in-memory list, nothing is sent to a server.
 */
@Composable
private fun ChatScreen(
    conversation: LocalConversation,
    messages: SnapshotStateList<LocalChatMessage>,
    onBack: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }

    fun send() {
        val text = draft.trim()
        if (text.isEmpty()) return
        // LOCAL PLACEHOLDER — backend later: local-only append.
        messages.add(LocalChatMessage(text = text, fromMe = true, time = "Now"))
        draft = ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header: back + name.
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
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.PurpleMid),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = conversation.name.firstOrNull()?.uppercase() ?: "?",
                    color = VybeDColors.Gold,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = conversation.name,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Message list.
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(messages, key = { index, _ -> index }) { _, message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.fromMe) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    },
                ) {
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
                        Text(
                            text = message.time,
                            color = if (message.fromMe) {
                                VybeDColors.DarkText.copy(alpha = 0.7f)
                            } else {
                                VybeDColors.Muted
                            },
                            fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.End),
                        )
                    }
                }
            }
        }
        // Typing box + send.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Type a message") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = { send() },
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
}
