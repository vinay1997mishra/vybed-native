package com.vybed.app.ui.message

import android.content.Context
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.room.dedupeByUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Message — Phase 4, Page 3 of 4 (LOCAL ONLY, no backend, no network).
 *
 * All DM state lives in the shared local prefs file "vybed_local"
 * (same file [AppState] uses), key [KEY_MESSAGE_JSON], as one JSON
 * document: conversations (unread + muted), per-chat messages
 * (text, gifts, red envelopes) and the official feed. Every mutation
 * saves immediately and updates the flow, so sent messages, gifts
 * and envelopes survive a restart.
 *
 * NOTE (backend later): in the Flutter app, red envelopes are gated
 * on the VIP6 privilege (`hasVipPrivilege('red_envelope')`) and
 * sending goes through the server. That gating is backend data, so
 * it is NOT enforced here — envelopes are local-only and ungated,
 * and the VIP6 check comes back with the backend.
 */

@Serializable
enum class DmKind {
    TEXT,
    GIFT,
    ENVELOPE,
}

@Serializable
data class DmMessage(
    val id: String,
    val text: String = "",
    val fromMe: Boolean = true,
    val time: String = "Now",
    val kind: DmKind = DmKind.TEXT,
    val giftName: String = "",
    val giftGlyph: String = "",
    val giftCost: Int = 0,
    val envelopeTotal: Long = 0L,
    val envelopeSlots: Int = 0,
    val envelopeClaimed: Boolean = false,
    val envelopeClaimedAmount: Long = 0L,
    /**
     * Delivery tracking (LOCAL ONLY, no backend, no network).
     * `delivered` = the other side's device received it;
     * `readAt` (epoch millis, null = not read yet) = the other side
     * read it — same meaning as the API model's `read_at`
     * (`DirectMessage.readAt` in ModelsMessages.kt). When the backend
     * connects, `readAt` comes from the server read receipt instead
     * of this local simulation; the status derivation below stays.
     * Both fields default, so JSON saved by older builds still
     * decodes (Sent).
     */
    val delivered: Boolean = false,
    val readAt: Long? = null,
)

/**
 * Outgoing-message delivery status, WhatsApp-style:
 * SENT (single tick) -> DELIVERED (double tick) -> SEEN (blue
 * double tick). Never moves backwards — once SEEN, always SEEN.
 */
@Serializable
enum class DmStatus {
    SENT,
    DELIVERED,
    SEEN,
}

/**
 * Delivery status of this message, or null when no status is ever
 * shown — incoming messages never carry a Seen tick.
 * Seen needs a real `readAt`: without it the message is at most
 * DELIVERED, never SEEN.
 */
fun DmMessage.deliveryStatus(): DmStatus? {
    if (!fromMe) return null
    return when {
        readAt != null -> DmStatus.SEEN
        delivered -> DmStatus.DELIVERED
        else -> DmStatus.SENT
    }
}

/** True only for my own messages the other side has read. */
fun DmMessage.isSeen(): Boolean = fromMe && readAt != null

/**
 * Pure list transforms for the local read simulation — no Context,
 * so the unit suite can cover every transition (see
 * MessageSeenTest). Both only touch MY outgoing messages, never
 * incoming ones, and never move a status backwards.
 */
fun List<DmMessage>.withOutgoingDelivered(): List<DmMessage> =
    map { if (it.fromMe && it.readAt == null) it.copy(delivered = true) else it }

fun List<DmMessage>.withOutgoingSeen(readAtMillis: Long): List<DmMessage> =
    map {
        if (it.fromMe && it.readAt == null) {
            it.copy(delivered = true, readAt = readAtMillis)
        } else {
            it
        }
    }

@Serializable
data class DmConversation(
    val id: String,
    val name: String,
    val lastMessage: String = "",
    val time: String = "Now",
    val unread: Int = 0,
    val muted: Boolean = false,
)

@Serializable
data class OfficialMessage(
    val id: String,
    val title: String,
    val body: String,
    val time: String,
)

@Serializable
data class MessageState(
    val conversations: List<DmConversation> = emptyList(),
    val messages: Map<String, List<DmMessage>> = emptyMap(),
    val official: List<OfficialMessage> = emptyList(),
)

fun messageNowTime(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

fun messageNewId(): String = UUID.randomUUID().toString().take(8)

/** LOCAL PLACEHOLDER — backend later: seed inbox, 6 conversations. */
fun seedConversations(): List<DmConversation> = listOf(
    DmConversation("dm_aarav", "Aarav", "Room me aa jao, singing chal rahi hai!", "18:42", unread = 2),
    DmConversation("dm_meera", "Meera", "Kal wali shayari bahut acchi thi", "17:15", unread = 1),
    DmConversation("dm_rohan", "Rohan", "Game khelte hain aaj raat?", "15:03"),
    DmConversation("dm_anita", "Anita", "Thanks for the gift!", "Yesterday"),
    DmConversation("dm_kabir", "Kabir", "Late night baatein, 11 baje", "Yesterday", unread = 3),
    DmConversation("dm_sana", "Sana", "Voice room ka link bhej do", "Mon"),
)

/** LOCAL PLACEHOLDER — backend later: seed starter messages per chat. */
fun seedMessages(conversationId: String): List<DmMessage> = when (conversationId) {
    "dm_aarav" -> listOf(
        DmMessage(messageNewId(), "Hi! Room kab khologe?", fromMe = false, time = "18:30"),
        // Already read by the other side — shows the blue Seen ticks.
        DmMessage(
            messageNewId(), "Abhi 10 minute me kholta hoon", fromMe = true, time = "18:32",
            delivered = true, readAt = System.currentTimeMillis(),
        ),
        DmMessage(messageNewId(), "Room me aa jao, singing chal rahi hai!", fromMe = false, time = "18:42"),
    )
    "dm_meera" -> listOf(
        DmMessage(messageNewId(), "Kal wali shayari bahut acchi thi", fromMe = false, time = "17:15"),
    )
    "dm_rohan" -> listOf(
        DmMessage(messageNewId(), "Game khelte hain aaj raat?", fromMe = false, time = "15:03"),
    )
    "dm_anita" -> listOf(
        DmMessage(messageNewId(), "Thanks for the gift!", fromMe = false, time = "Yesterday"),
    )
    "dm_kabir" -> listOf(
        DmMessage(messageNewId(), "Late night baatein, 11 baje", fromMe = false, time = "Yesterday"),
    )
    else -> listOf(
        DmMessage(messageNewId(), "Voice room ka link bhej do", fromMe = false, time = "Mon"),
    )
}

/** LOCAL PLACEHOLDER — backend later: official/system feed seed. */
fun seedOfficialMessages(): List<OfficialMessage> = listOf(
    OfficialMessage(
        id = "off_welcome",
        title = "Welcome to the VybeD Family",
        body = "Welcome to VybeD! Here you can join voice rooms, sing, chat " +
            "with friends, send gifts and play games. Open the Party tab " +
            "to find a room, or create your own room from the Mine tab.",
        time = "Today",
    ),
    OfficialMessage(
        id = "off_gifts",
        title = "New gifts have arrived",
        body = "Fresh gifts are now in the gift catalogue — Lucky, Luxury and " +
            "Exclusive categories have new items. Open any chat, tap the " +
            "gift button and take a look. Gifts sent here are local only " +
            "for now.",
        time = "Yesterday",
    ),
    OfficialMessage(
        id = "off_safety",
        title = "Stay safe in rooms",
        body = "Never share your password, OTP or payment details with anyone " +
            "in a room or in DMs. VybeD staff will never ask for them. " +
            "If someone bothers you, mute or report them from their profile.",
        time = "Mon",
    ),
)

/**
 * Extra local users for the new-message picker — the 6 inbox people
 * plus more names from the placeholder rooms. LOCAL PLACEHOLDER —
 * backend later: the real picker comes from the server user search.
 */
fun pickerUsers(existing: List<DmConversation>): List<DmConversation> {
    val extra = listOf(
        "dm_vicky" to "Vicky",
        "dm_simran" to "Simran",
        "dm_zara" to "Zara",
        "dm_imran" to "Imran",
        "dm_kingkhan" to "King Khan",
        "dm_rani" to "Rani",
        "dm_priya" to "Priya",
        "dm_arjun" to "Arjun",
        "dm_neha" to "Neha",
        "dm_nisha" to "Nisha",
    )
    val all = existing + extra
        .filterNot { (id, _) -> existing.any { it.id == id } }
        .map { (id, name) -> DmConversation(id = id, name = name) }
    return all.sortedBy { it.name }
}

/**
 * Local message store — one JSON document in "vybed_local".
 * Every mutation saves immediately and updates the flow.
 */
class MessageStore(context: Context) {
    companion object {
        private const val KEY_MESSAGE_JSON = "message_state_v1"
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(load())
    val state: StateFlow<MessageState> = _state.asStateFlow()

    init {
        // First run: persist the seed. This lives in `init`, NOT in
        // `load()` — `load()` runs as the argument of the `_state`
        // initializer above, so `_state` is still null there and a
        // `save()` call from inside `load()` would NPE on first run
        // (same fix as NotificationStore).
        if (prefs.getString(KEY_MESSAGE_JSON, null) == null) {
            save(_state.value)
        }
    }

    private fun load(): MessageState {
        val raw = prefs.getString(KEY_MESSAGE_JSON, null)
        val saved = raw?.let { runCatching { json.decodeFromString<MessageState>(it) }.getOrNull() }
        // One conversation, one row: a persisted inbox from an older
        // build may hold the same conversation id twice.
        if (saved != null) return saved.copy(
            conversations = dedupeByUserId(saved.conversations) { it.id },
        )
        // First run: seed the placeholder inbox + official feed.
        // Pure — no save() here (see `init` above).
        val conversations = seedConversations()
        val messages = conversations.associate { it.id to seedMessages(it.id) }
        return MessageState(
            conversations = conversations,
            messages = messages,
            official = seedOfficialMessages(),
        )
    }

    private fun save(state: MessageState) {
        prefs.edit().putString(KEY_MESSAGE_JSON, json.encodeToString(MessageState.serializer(), state)).apply()
        _state.value = state
    }

    private fun update(transform: (MessageState) -> MessageState) {
        save(transform(_state.value))
    }

    fun conversation(id: String): DmConversation? =
        _state.value.conversations.firstOrNull { it.id == id }

    fun messagesFor(id: String): List<DmMessage> =
        _state.value.messages[id].orEmpty()

    /** Opens (or creates) a conversation for a picked user. */
    fun ensureConversation(id: String, name: String): DmConversation {
        val existing = conversation(id)
        if (existing != null) return existing
        val created = DmConversation(id = id, name = name, time = "Now")
        update { state ->
            state.copy(conversations = listOf(created) + state.conversations)
        }
        return created
    }

    /** Opening a chat marks it read locally. */
    fun markRead(id: String) {
        update { state ->
            state.copy(
                conversations = state.conversations.map {
                    if (it.id == id && it.unread > 0) it.copy(unread = 0) else it
                },
            )
        }
    }

    /**
     * Local read simulation, SENT -> DELIVERED: opening the chat
     * means the conversation channel is live, so my sent messages
     * have reached the other side's device. Never touches incoming
     * messages and never moves a SEEN message backwards.
     */
    fun markOutgoingDelivered(id: String) {
        update { state ->
            state.copy(
                messages = state.messages + (
                    id to state.messages[id].orEmpty().withOutgoingDelivered()
                    ),
            )
        }
    }

    /**
     * Local read simulation, DELIVERED -> SEEN, plus the hook the
     * backend read receipt will call later: when the server says the
     * other side read my messages it maps `read_at` onto
     * [DmMessage.readAt] here and the ticks turn blue. Until then
     * the chat screen calls this when a new incoming message
     * arrives while the chat is open (a reply means they read mine).
     * Test hook: call directly to drive the Seen transition.
     */
    fun markOutgoingSeen(id: String, readAtMillis: Long = System.currentTimeMillis()) {
        update { state ->
            state.copy(
                messages = state.messages + (
                    id to state.messages[id].orEmpty().withOutgoingSeen(readAtMillis)
                    ),
            )
        }
    }

    private fun appendMessage(id: String, message: DmMessage, lastMessage: String) {
        update { state ->
            state.copy(
                messages = state.messages + (id to (state.messages[id].orEmpty() + message)),
                conversations = state.conversations.map {
                    if (it.id == id) it.copy(lastMessage = lastMessage, time = message.time) else it
                },
            )
        }
    }

    fun sendText(id: String, text: String): Boolean {
        if (text.isBlank()) return false
        appendMessage(
            id = id,
            message = DmMessage(
                id = messageNewId(), text = text.trim(), fromMe = true,
                time = messageNowTime(), kind = DmKind.TEXT,
            ),
            lastMessage = text.trim(),
        )
        return true
    }

    fun sendGift(id: String, gift: GiftItem) {
        appendMessage(
            id = id,
            message = DmMessage(
                id = messageNewId(), fromMe = true, time = messageNowTime(),
                kind = DmKind.GIFT, giftName = gift.name,
                // DmMessage.giftCost stays Int (persisted JSON compat);
                // every catalogue gift fits (max 30,000,000).
                giftGlyph = gift.emoji,
                giftCost = gift.coinCost.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            ),
            lastMessage = "Sent ${gift.name} 🎁",
        )
    }

    /**
     * Sends a red envelope. Returns false when the amount is invalid
     * (total <= 0, slots outside 1..20, or less than 1 coin per slot).
     */
    fun sendEnvelope(id: String, total: Long, slots: Int): Boolean {
        if (total <= 0L || slots !in 1..20 || total < slots) return false
        appendMessage(
            id = id,
            message = DmMessage(
                id = messageNewId(), fromMe = true, time = messageNowTime(),
                kind = DmKind.ENVELOPE, envelopeTotal = total, envelopeSlots = slots,
            ),
            lastMessage = "Sent a red envelope 🧧",
        )
        return true
    }

    /**
     * Claims an envelope (local only). Even split: total / slots.
     * Returns the claimed amount, or null when already claimed.
     */
    fun claimEnvelope(conversationId: String, messageId: String): Long? {
        val message = messagesFor(conversationId).firstOrNull { it.id == messageId }
            ?: return null
        if (message.kind != DmKind.ENVELOPE || message.envelopeClaimed) return null
        val amount = (message.envelopeTotal / message.envelopeSlots.coerceAtLeast(1))
            .coerceAtLeast(1L)
        update { state ->
            state.copy(
                messages = state.messages + (
                    conversationId to state.messages[conversationId].orEmpty().map {
                        if (it.id == messageId) {
                            it.copy(envelopeClaimed = true, envelopeClaimedAmount = amount)
                        } else {
                            it
                        }
                    }
                    ),
            )
        }
        return amount
    }

    /** Mute / unmute a conversation (persisted). */
    fun toggleMute(id: String) {
        update { state ->
            state.copy(
                conversations = state.conversations.map {
                    if (it.id == id) it.copy(muted = !it.muted) else it
                },
            )
        }
    }

    /** Deletes a conversation and all its messages locally. */
    fun deleteConversation(id: String) {
        update { state ->
            state.copy(
                conversations = state.conversations.filterNot { it.id == id },
                messages = state.messages - id,
            )
        }
    }
}
