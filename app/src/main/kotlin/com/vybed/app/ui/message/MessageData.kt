package com.vybed.app.ui.message

import android.content.Context
import android.content.SharedPreferences
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CallMuteSettingsResponse
import com.vybed.app.data.api.DirectCall
import com.vybed.app.data.api.DirectCallResponse
import com.vybed.app.data.api.DirectMessage
import com.vybed.app.data.api.InboxRow
import com.vybed.app.data.api.RedEnvelope
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.room.dedupeByUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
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
    /**
     * Batch 1c wiring: server identity of this row, set when the
     * server confirms a send (`message_id` / `event_id`) or when a
     * thread/envelope refresh maps a server row onto it. Null for
     * local-only rows. Thread/envelope merges dedup on this field,
     * so a sent message never shows twice after a refresh.
     */
    val serverId: String? = null,
    /**
     * Batch 1c wiring: server red-envelope id
     * (`sendInboxRedEnvelope.envelope_id`), set on a successful
     * server send. Null for local-only envelopes (claimed locally).
     * The server claim call needs this id.
     */
    val envelopeId: String? = null,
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

// ---------------------------------------------------------------------------
// Batch 1c — pure server-mapping helpers (no Context, unit-tested).
// The server sends epoch times in millis (Date.now()) on some rows
// and seconds on others; [epochToMillis] normalises both so the
// thread merge and the inbox time never show 1970.
// ---------------------------------------------------------------------------

/** Server epoch → millis: values already in millis pass through, seconds are scaled up. */
fun epochToMillis(value: Long): Long =
    if (value > 1_000_000_000_000L) value else value * 1_000L

/**
 * Display time for a server timestamp, same vocabulary as the seeds:
 * today → "HH:mm", yesterday → "Yesterday", this week → "EEE"
 * ("Mon"), older → "MMM d". Zero/negative → "Now".
 */
fun formatMessageTime(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Now"
    val millis = epochToMillis(epochMillis)
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = millis }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (sameDay) return SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val isYesterday = yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    if (isYesterday) return "Yesterday"
    val weekAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
    if (then.after(weekAgo)) return SimpleDateFormat("EEE", Locale.US).format(Date(millis))
    return SimpleDateFormat("MMM d", Locale.US).format(Date(millis))
}

/** Server inbox rows → local conversations (server is truth for name/preview/unread/muted). */
fun mapInboxRows(rows: List<InboxRow>): List<DmConversation> =
    rows.map {
        DmConversation(
            id = it.id,
            name = it.name,
            lastMessage = it.preview,
            time = formatMessageTime(it.createdAt),
            unread = it.unread,
            muted = it.muted,
        )
    }

/** Inbox-preview text for a thread row (gift / envelope rows show a label, not an empty string). */
fun threadPreview(message: DmMessage): String = when (message.kind) {
    DmKind.TEXT -> message.text
    DmKind.GIFT -> "Sent ${message.giftName} 🎁"
    DmKind.ENVELOPE -> "Red envelope 🧧"
}

/**
 * One server thread row → local message, or null when the row has no
 * native rendering. `cp_invite` rows render an Accept/Reject card in
 * Flutter — native has no such card (audit §3 row 29), so they are
 * skipped, never shown as blank text. `gift` rows carry no gift
 * metadata in [DirectMessage] (no cost/glyph), so the gift name is
 * the row text and the cost stays 0. Image rows have no IMAGE kind
 * in [DmKind] (audit §3 row 33) — they show as "[Photo]".
 */
fun DirectMessage.toDmMessage(myUserId: String): DmMessage? {
    if (kind == "cp_invite") return null
    val fromMe = senderUserId == myUserId
    val mappedKind = if (kind == "gift") DmKind.GIFT else DmKind.TEXT
    val displayText = when {
        mappedKind == DmKind.GIFT -> text.ifBlank { "Gift" }
        imageKey != null && text.isBlank() -> "[Photo]"
        else -> text
    }
    return DmMessage(
        id = id.ifBlank { messageNewId() },
        text = if (mappedKind == DmKind.GIFT) "" else displayText,
        fromMe = fromMe,
        time = formatMessageTime(createdAt),
        kind = mappedKind,
        giftName = if (mappedKind == DmKind.GIFT) displayText else "",
        giftGlyph = if (mappedKind == DmKind.GIFT) "🎁" else "",
        // Server read_at is the truth for Seen — but never move a
        // status backwards: a locally-simulated read stays Seen.
        delivered = fromMe,
        readAt = readAt?.let { epochToMillis(it) },
        serverId = id.ifBlank { null },
    )
}

/**
 * Merges server thread rows into the local list (Flutter `_load`:
 * cache-first + server wins). Server rows replace the local row
 * with the same [DmMessage.serverId] (or id) in place, so local
 * order is kept; genuinely new server rows append in server order;
 * local-only rows (unsent gifts / local envelopes / rows the server
 * never saw) are kept. A local Seen (`readAt`) is never cleared by
 * a server row that has no `read_at` yet.
 */
fun mergeThreadMessages(
    local: List<DmMessage>,
    server: List<DirectMessage>,
    myUserId: String,
): List<DmMessage> {
    val mapped = server.mapNotNull { it.toDmMessage(myUserId) }
    val byServerId = mapped.filter { it.serverId != null }.associateBy { it.serverId }
    val byId = mapped.associateBy { it.id }
    val seenServerIds = mutableSetOf<String>()
    val merged = local.map { existing ->
        val serverRow = existing.serverId?.let { byServerId[it] }
            ?: byId[existing.id]
            ?: return@map existing
        serverRow.serverId?.let { seenServerIds += it }
        seenServerIds += serverRow.id
        // Never move Seen backwards (see [toDmMessage]).
        if (existing.readAt != null && serverRow.readAt == null) {
            serverRow.copy(readAt = existing.readAt, delivered = true)
        } else {
            serverRow
        }
    }
    val appended = mapped.filter { it.id !in seenServerIds && it.serverId !in seenServerIds }
    return merged + appended
}

/** One server envelope row → local envelope message (slots are local-only: the server has none). */
fun RedEnvelope.toDmMessage(myUserId: String): DmMessage {
    val fromMe = senderUserId == myUserId
    val claimed = claimedByMe || status == "claimed"
    val amount = amount ?: 0L
    return DmMessage(
        id = "env:$id",
        text = "",
        fromMe = fromMe,
        time = formatMessageTime(createdAt),
        kind = DmKind.ENVELOPE,
        envelopeTotal = amount,
        // Server envelopes have no slot count — one envelope, one
        // claim — so the local even split is 1 slot = full amount.
        envelopeSlots = 1,
        envelopeClaimed = claimed,
        envelopeClaimedAmount = if (claimed) amount else 0L,
        serverId = id.ifBlank { null },
        envelopeId = id.ifBlank { null },
    )
}

/**
 * Merges server envelope rows into the local list, same rules as
 * [mergeThreadMessages]: replace in place by [DmMessage.envelopeId],
 * append genuinely new rows, keep local-only envelopes.
 */
fun mergeEnvelopeRows(
    local: List<DmMessage>,
    server: List<RedEnvelope>,
    myUserId: String,
): List<DmMessage> {
    val mapped = server.map { it.toDmMessage(myUserId) }
    val byEnvelopeId = mapped.filter { it.envelopeId != null }.associateBy { it.envelopeId }
    val seenIds = mutableSetOf<String>()
    val merged = local.map { existing ->
        val serverRow = existing.envelopeId?.let { byEnvelopeId[it] } ?: return@map existing
        serverRow.envelopeId?.let { seenIds += it }
        seenIds += serverRow.id
        // A locally-claimed envelope stays claimed even if the
        // server row has not caught up yet.
        if (existing.envelopeClaimed && !serverRow.envelopeClaimed) {
            serverRow.copy(
                envelopeClaimed = true,
                envelopeClaimedAmount = existing.envelopeClaimedAmount,
            )
        } else {
            serverRow
        }
    }
    return merged + mapped.filter { it.id !in seenIds && it.envelopeId !in seenIds }
}

/**
 * User-facing text for a failed call, or null when there was
 * no error to report. Error codes map to
 * plain words; an unknown code becomes a generic reason, and a null
 * (offline / transport — the client returned no response at all)
 * becomes a generic connection-failed reason. Never raw JSON.
 */
fun mapServerError(error: String?): String = when (error) {
    null -> "Connection failed, dobara try karo"
    "content_blocked" -> "Message blocked"
    "chat_banned" -> "Your chat is banned for 2 hours."
    "friends_required" -> "You need to follow each other to send messages"
    "blocked_user" -> "You can't message this user"
    "messages_disabled" -> "Messages are disabled"
    "vip6_required_for_red_envelope" -> "Red envelopes need VIP6"
    "insufficient_coins_or_vip_expired" -> "Not enough coins or VIP expired"
    "receiver_not_found" -> "User not found"
    "invalid_red_envelope" -> "Invalid envelope"
    "envelope_expired_claimed_or_not_for_you" -> "Envelope expired or already claimed"
    "invalid_mute_target" -> "You can't mute yourself"
    "call_muted" -> "This user muted calls"
    "user_busy" -> "User is busy on another call"
    "insufficient_coins" -> "Not enough coins for the call"
    "call_not_found", "call_not_ringing" -> "Call is no longer available"
    else -> "Kuch galat hua, dobara try karo"
}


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
 *
 * Batch 1c wiring (audit §3): [api] is an OPTIONAL
 * [BackendApi] — default null = disconnected, and every behaviour
 * below is then EXACTLY the old local-only behaviour (local DM
 * store, envelopes, mute/delete, Seen simulation). When [api] is
 * non-null and [userId] is set ([isConnected]), the `suspend`
 * methods below call the matching [BackendApi] method first and
 * only apply the local change when the server confirms (`ok=true`).
 * A null response (offline / transport), an `ok=false` response,
 * or a thrown exception keeps the last-known local state untouched
 * and records a plain-words error for [takeLastError] — never a
 * crash, never raw JSON. The plain synchronous methods
 * ([sendText], [sendGift], [sendEnvelope], [claimEnvelope],
 * [toggleMute], [deleteConversation]) stay the local leg: the
 * suspend methods call them after a server success, and
 * disconnected callers use them directly.
 *
 * No live connection is built here: the caller supplies [api]
 * (the connect step owns the real client); this file never
 * constructs one. 1-to-1 call UI is Batch 2 — the call methods
 * below only wire the API calls and expose the ringing call on
 * [incomingCall] for that UI.
 */
class MessageStore(
    context: Context? = null,
    private val api: BackendApi? = null,
    private val userId: String? = null,
    prefsOverride: SharedPreferences? = null,
    /**
     * Global Block enforcement (gap e): when supplied, a DM (text,
     * gift or envelope) to a blocked user is refused BEFORE any send
     * — local or server — with the same plain-words error the server
     * returns for `blocked_user`. The UI passes
     * `BlocklistStore.isBlocked`; tests pass a lambda. Null = no
     * local check (the server `blocked_user` error still applies).
     */
    private val isUserBlocked: ((String) -> Boolean)? = null,
) {
    companion object {
        private const val KEY_MESSAGE_JSON = "message_state_v1"
    }

    // Either a Context or an explicit prefs instance is required; tests
    // pass the in-memory prefs directly (no Android Context on the JVM).
    private val prefs = prefsOverride
        ?: requireNotNull(context) { "MessageStore needs a Context or prefsOverride" }
            .applicationContext
            .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** True only when a client AND a user id are both supplied. */
    val isConnected: Boolean get() = api != null && !userId.isNullOrBlank()

    /** Last failed server call, plain words (see [mapServerError]); cleared by [takeLastError]. */
    @Volatile
    private var lastError: String? = null

    /** Returns the last server error (if any) and clears it. */
    fun takeLastError(): String? {
        val error = lastError
        lastError = null
        return error
    }

    /** Ringing incoming 1-to-1 call, if any (set by [checkIncomingCall]; Batch 2 UI consumes it). */
    private val _incomingCall = MutableStateFlow<DirectCall?>(null)
    val incomingCall: StateFlow<DirectCall?> = _incomingCall.asStateFlow()

    /** Push-sync orchestrator (audit §3.4): token register-once + server push flag. */
    val pushSync = MessagePushSync(api = api, userId = userId, prefs = prefs)

    /**
     * Registers the handed-off FCM token with the server (once per
     * token per user — see [MessagePushSync.sync]). Defaults to the
     * token MainActivity handed off. False when disconnected, when
     * there is no token yet, or when the server did not confirm.
     */
    suspend fun syncPushToken(token: String? = MessagePushSync.pendingToken): Boolean =
        pushSync.sync(token)

    /** Server-side message-push on/off; true only when the server confirms. */
    suspend fun setMessagePushEnabled(enabled: Boolean): Boolean =
        pushSync.setMessagePushEnabled(enabled)

    /**
     * Runs a [BackendApi] call and returns its (nullable) response,
     * or null when disconnected / the call threw. The real client
     * already returns null on transport failure; the catch covers a
     * fake / future client that throws instead.
     */
    private suspend fun <T> safeApi(block: suspend BackendApi.() -> T?): T? {
        val client = api ?: return null
        return runCatching { client.block() }.getOrNull()
    }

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

    // ------------------------------------------------------------------
    // Batch 1c — server wiring (suspend; no-op when disconnected).
    // Every method: null / ok=false / throw → last-known local state
    // kept, error recorded for takeLastError(). Server-first, then
    // the local leg above — so a failed server call never creates a
    // local message / mute / delete the server never saw. Money
    // calls (envelopes, gifts) are never retried blind: an unknown
    // outcome keeps local state and reports the error.
    // ------------------------------------------------------------------

    /** Flutter `_refreshInbox` → `AppState.refreshInbox` (audit §3 row 4): server inbox replaces local rows. */
    suspend fun refreshInbox() {
        if (!isConnected) return
        val response = safeApi { inbox(userId.orEmpty()) }
        if (response?.ok != true) {
            if (response != null) lastError = mapServerError(response.error)
            return
        }
        val mapped = mapInboxRows(response.inbox)
        update { state ->
            state.copy(conversations = dedupeByUserId(mapped) { it.id })
        }
    }

    /**
     * Flutter `ConversationScreen._load` (audit §3 row 25): server
     * thread merged over the local cache (server wins, local-only
     * rows kept — see [mergeThreadMessages]). Reading the thread
     * marks the other side's messages read server-side, so the
     * merged `read_at` values turn the local Seen ticks real.
     */
    suspend fun refreshThread(conversationId: String) {
        if (!isConnected) return
        val response = safeApi { messageThread(userId.orEmpty(), conversationId) }
        if (response?.ok != true) {
            if (response != null) lastError = mapServerError(response.error)
            return
        }
        val merged = mergeThreadMessages(
            messagesFor(conversationId),
            response.messages,
            userId.orEmpty(),
        )
        val last = merged.lastOrNull()
        update { state ->
            state.copy(
                messages = state.messages + (conversationId to merged),
                conversations = state.conversations.map {
                    if (it.id == conversationId && last != null) {
                        it.copy(lastMessage = threadPreview(last), time = last.time)
                    } else {
                        it
                    }
                },
            )
        }
    }

    /** Flutter `_loadFeeds` official half (audit §3 row 10): server official notices replace the local feed. */
    suspend fun refreshOfficial() {
        if (api == null) return
        val response = safeApi { officialMessages() }
        if (response?.ok != true) {
            if (response != null) lastError = mapServerError(response.error)
            return
        }
        val mapped = response.notices.map {
            OfficialMessage(
                id = it.id,
                title = it.title,
                body = it.body,
                time = formatMessageTime(it.createdAt),
            )
        }
        update { state -> state.copy(official = mapped) }
    }

    /** Flutter `_load` envelopes half (audit §3 row 26): server envelope rows merged into the thread. */
    suspend fun refreshEnvelopes(conversationId: String) {
        if (!isConnected) return
        val response = safeApi { inboxRedEnvelopes(userId.orEmpty(), conversationId) }
        if (response?.ok != true) {
            if (response != null) lastError = mapServerError(response.error)
            return
        }
        val merged = mergeEnvelopeRows(
            messagesFor(conversationId),
            response.envelopes,
            userId.orEmpty(),
        )
        update { state ->
            state.copy(messages = state.messages + (conversationId to merged))
        }
    }

    /**
     * Refuses a DM to a user I blocked (gap e): nothing is sent and
     * [lastError] carries the plain-words "You can't message this
     * user". The server enforces the other direction (`blocked_user`
     * when THEY blocked me) — this is the local half.
     */
    private fun blockedByMe(id: String): Boolean {
        if (isUserBlocked?.invoke(id) != true) return false
        lastError = mapServerError("blocked_user")
        return true
    }

    /**
     * Flutter `ConversationScreen._send` (audit §3 row 32): server
     * `sendDirectMessage` first, then the local leg with the
     * returned `message_id` stamped as [DmMessage.serverId].
     * Server failure → nothing appended, draft kept by the caller.
     * Disconnected → the local leg, exactly as before.
     */
    suspend fun sendMessage(id: String, text: String): Boolean {
        if (text.isBlank()) return false
        if (blockedByMe(id)) return false
        if (!isConnected) return sendText(id, text)
        val response = safeApi {
            sendDirectMessage(userId.orEmpty(), id, text.trim())
        }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return false
        }
        // First abusive DM (2026-12-21): masked text is what shows,
        // and the 2-hour ban notice goes out at once via lastError.
        val shownText = response.text?.takeIf { it.isNotBlank() } ?: text.trim()
        if (response.chatBanned) {
            lastError = mapServerError("chat_banned")
        }
        appendMessage(
            id = id,
            message = DmMessage(
                id = messageNewId(), text = shownText, fromMe = true,
                time = messageNowTime(), kind = DmKind.TEXT,
                serverId = response.messageId,
            ),
            lastMessage = shownText,
        )
        return true
    }

    /**
     * Flutter `_sendGift` (audit §3 row 34): DM gift via
     * `sendGift(roomId = null, …)` — the server gift id is the
     * catalogue [GiftItem.id]. Server failure → nothing appended.
     * The returned `event_id` is stamped as [DmMessage.serverId].
     * Disconnected → the local leg, exactly as before.
     */
    suspend fun sendGiftMessage(id: String, gift: GiftItem): Boolean {
        if (blockedByMe(id)) return false
        if (!isConnected) {
            sendGift(id, gift)
            return true
        }
        val response = safeApi {
            sendGift(
                roomId = null,
                senderUserId = userId.orEmpty(),
                receiverUserId = id,
                giftId = gift.id,
                coinCost = gift.coinCost,
            )
        }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return false
        }
        sendGift(id, gift)
        stampServerId(id, DmKind.GIFT, response.eventId)
        return true
    }

    /**
     * Flutter `_sendEnvelope` (audit §3 row 30): server
     * `sendInboxRedEnvelope` first, then the local leg with the
     * returned `envelope_id` stamped as [DmMessage.envelopeId].
     * Server envelope = amount only (no slots — Flutter has none
     * either); the local 1..20 slots stay a display split. Never
     * retried: a null response keeps local state and reports the
     * error instead of risking a second envelope. VIP6 / coins are
     * enforced server-side. Disconnected → the local leg.
     */
    suspend fun sendEnvelopeMessage(id: String, total: Long, slots: Int): Boolean {
        if (total <= 0L || slots !in 1..20 || total < slots) return false
        if (blockedByMe(id)) return false
        if (!isConnected) return sendEnvelope(id, total, slots)
        val response = safeApi { sendInboxRedEnvelope(userId.orEmpty(), id, total) }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return false
        }
        if (!sendEnvelope(id, total, slots)) return false
        // Stamp the server id on the newest unstamped envelope only.
        update { state ->
            val list = state.messages[id].orEmpty()
            val targetIndex = list.indexOfLast {
                it.kind == DmKind.ENVELOPE && it.envelopeId == null
            }
            if (targetIndex < 0) return@update state
            val stamped = list.toMutableList()
            stamped[targetIndex] = stamped[targetIndex].copy(
                envelopeId = response.envelopeId,
                serverId = response.envelopeId,
            )
            state.copy(messages = state.messages + (id to stamped))
        }
        return true
    }

    /**
     * Flutter `_claimEnvelope` (audit §3 row 31): server claim
     * first when the envelope has a server id, then the local leg
     * marked with the SERVER amount (the server credit wins over
     * the local even split). Server failure → stays unclaimed.
     * Local-only envelopes (no server id) claim locally as before.
     */
    suspend fun claimEnvelopeMessage(conversationId: String, messageId: String): Long? {
        val message = messagesFor(conversationId).firstOrNull { it.id == messageId }
            ?: return null
        if (message.kind != DmKind.ENVELOPE || message.envelopeClaimed) return null
        val envelopeId = message.envelopeId
        if (!isConnected || envelopeId.isNullOrBlank()) {
            return claimEnvelope(conversationId, messageId)
        }
        val response = safeApi { claimInboxRedEnvelope(userId.orEmpty(), envelopeId) }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return null
        }
        val amount = response.amount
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

    /**
     * Flutter `_toggleMuteMessages` (audit §3 row 16): server
     * mute/unmute first, then the local flag is set from the
     * server's returned mute list (server truth). Server failure →
     * local flag untouched. Disconnected → the local toggle.
     */
    suspend fun toggleMuteRemote(id: String) {
        val current = conversation(id) ?: return
        if (!isConnected) {
            toggleMute(id)
            return
        }
        val response = if (!current.muted) {
            safeApi { muteMessageUser(userId.orEmpty(), id) }
        } else {
            safeApi { unmuteMessageUser(userId.orEmpty(), id) }
        }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return
        }
        val muted = response.mutedUserIds.contains(id)
        update { state ->
            state.copy(
                conversations = state.conversations.map {
                    if (it.id == id) it.copy(muted = muted) else it
                },
            )
        }
    }

    /**
     * Flutter `_confirmDeleteConversation` (audit §3 row 17):
     * server delete-for-me first, then the local delete. Server
     * failure → conversation kept. Returns true only when the local
     * delete was applied. Disconnected → the local delete.
     */
    suspend fun deleteConversationRemote(id: String): Boolean {
        if (!isConnected) {
            deleteConversation(id)
            return true
        }
        val response = safeApi { deleteConversation(userId.orEmpty(), id) }
        if (response?.ok != true) {
            lastError = mapServerError(response?.error)
            return false
        }
        deleteConversation(id)
        return true
    }

    /** Stamps [serverId] on the newest local message of [kind] in a conversation that has none yet. */
    private fun stampServerId(conversationId: String, kind: DmKind, serverId: String?) {
        if (serverId.isNullOrBlank()) return
        update { state ->
            val list = state.messages[conversationId].orEmpty()
            val targetIndex = list.indexOfLast { it.kind == kind && it.serverId == null }
            if (targetIndex < 0) return@update state
            val stamped = list.toMutableList()
            stamped[targetIndex] = stamped[targetIndex].copy(serverId = serverId)
            state.copy(messages = state.messages + (conversationId to stamped))
        }
    }

    // ------------------------------------------------------------------
    // Batch 1c — 1-to-1 call API wiring (audit §3.3). Thin
    // pass-throughs: no call UI lives here (Batch 2 owns
    // DirectCallScreen); these only call the matching BackendApi
    // method and return the response, or null when disconnected /
    // null / thrown. [checkIncomingCall] also publishes the ringing
    // call on [incomingCall] (Flutter 5s incoming-call poll).
    // ------------------------------------------------------------------

    /** Flutter `_checkIncomingCall` (audit §3 row 6): the ringing call for this user, or null. */
    suspend fun checkIncomingCall(): DirectCall? {
        if (!isConnected) return null
        val response = safeApi { incomingDirectCall(userId.orEmpty()) }
        val call = response?.takeIf { it.ok }?.call?.takeIf { it.state == "ringing" }
        _incomingCall.value = call
        return call
    }

    /** Flutter `_startCall` (audit §3 row 35): start a direct call. Errors surface in the response (`friends_required`, `call_muted`, `user_busy`, `insufficient_coins`). */
    suspend fun startDirectCall(receiverId: String): DirectCallResponse? {
        if (!isConnected) return null
        return safeApi { startDirectCall(userId.orEmpty(), receiverId) }
    }

    /** Flutter `respondDirectCall` (audit §3 row 8): accept or decline a ringing call. */
    suspend fun respondDirectCall(callId: String, accept: Boolean): DirectCallResponse? {
        if (!isConnected) return null
        return safeApi { respondDirectCall(userId.orEmpty(), callId, accept) }
    }

    /** Flutter `DirectCallScreen._refreshStatus` (audit §3 row 45): 2s status poll while a call is live. */
    suspend fun directCallStatus(callId: String): DirectCallResponse? {
        if (!isConnected) return null
        return safeApi { directCallStatus(userId.orEmpty(), callId) }
    }

    /** Flutter `DirectCallScreen._endCall` (audit §3 row 49): end a call (ringing or active). */
    suspend fun endDirectCall(callId: String): DirectCallResponse? {
        if (!isConnected) return null
        return safeApi { endDirectCall(userId.orEmpty(), callId) }
    }

    /** Flutter `CallSettingsScreen._load` (audit §3 row 58): call mute-all + ringtone + muted ids. */
    suspend fun loadCallMuteSettings(): CallMuteSettingsResponse? {
        if (!isConnected) return null
        return safeApi { callMuteSettings(userId.orEmpty()) }
    }

    /** Flutter `CallSettingsScreen._setMuteAll` (audit §3 row 59): set mute-all and/or ringtone. */
    suspend fun setCallMuteSettings(muteAll: Boolean? = null, ringtone: String? = null): CallMuteSettingsResponse? {
        if (!isConnected) return null
        return safeApi { setCallMuteSettings(userId.orEmpty(), muteAll, ringtone) }
    }

    /** Flutter `_toggleMuteCalls` / settings unmute (audit §3 rows 36, 61): mute calls from one person. */
    suspend fun muteCallsFor(peerId: String): CallMuteSettingsResponse? {
        if (!isConnected) return null
        return safeApi { muteCallUser(userId.orEmpty(), peerId) }
    }

    /** Flutter `CallSettingsScreen._unmuteUser` (audit §3 row 61): unmute calls from one person. */
    suspend fun unmuteCallsFor(peerId: String): CallMuteSettingsResponse? {
        if (!isConnected) return null
        return safeApi { unmuteCallUser(userId.orEmpty(), peerId) }
    }
}
