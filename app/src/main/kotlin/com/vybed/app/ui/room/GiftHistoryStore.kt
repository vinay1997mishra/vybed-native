package com.vybed.app.ui.room

import android.content.Context
import com.vybed.app.data.jsonEscape
import com.vybed.app.data.jsonLongField
import com.vybed.app.data.jsonStringField
import com.vybed.app.data.splitTopLevelObjects
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local gift history — the real ledger: every gift the app sends or
 * receives is recorded here (gift name, coins, from whom, to whom,
 * when), newest first. (The Manage screen that used to display one
 * user's gifts is NOT in the app — Treasury/Dashboard/Manage live in
 * the Owner Panel (web) only, Mr. Wrong 2026-12-08 ~15:51 IST — but
 * the ledger itself stays: `RoomViewModel.sendGiftToRecipients`
 * records into it, and the Owner Panel reads it later.)
 *
 * No real gift history exists locally yet — the only gift list in
 * the app is a placeholder ranking ([LocalGiftRanking] in
 * `GiftRankingScreen.kt`), which must NOT be shown as a user's
 * history. This store is the real ledger: every gift the app sends
 * or receives is recorded here (gift name, coins, from whom, to
 * whom, when), newest first, and the Manage screen shows one
 * user's gifts from it ([giftsForUser]).
 *
 * LOCAL SCOPE (honest split): the store starts EMPTY — "No gifts
 * yet" until a gift is actually recorded. Nobody records into it
 * yet: the coordinator wires the gift-send / gift-receive flows to
 * [GiftHistoryStore.recordGift] (or the backend sync fills it when
 * the backend connects). Nothing is seeded, nothing is faked.
 *
 * Pure functions ([recordGiftEntry], [giftsForUser],
 * [giftsSentByUser], [giftsReceivedByUser] and the serialize/parse
 * helpers) are JVM-testable; the [GiftHistoryStore] class only
 * wraps them around prefs (same "vybed_local" file as the other
 * local stores).
 */

/**
 * One sent / received gift. [coins] is the gift's coin value — what the
 * SENDER spent (always 100%). [isLucky] marks a Lucky gift: its
 * RECEIVED value is only 20% ([receivedCoins] — Mr. Wrong, 2026-12-09),
 * which is what the seat-heart calculator / ranking / Owner Panel read.
 * Old stored rows have no flag and read as normal (100%).
 */
data class GiftHistoryEntry(
    val giftName: String,
    val coins: Long,
    val fromUserId: String,
    val toUserId: String,
    val createdAtMillis: Long,
    val isLucky: Boolean = false,
) {
    /** What the receiver actually got for this gift (Lucky: 20%). */
    val receivedCoins: Long get() = luckyReceivedCoins(coins, isLucky)
}

/** Gift-history cap: only the newest 100 gifts are kept. */
const val MAX_GIFT_HISTORY: Int = 100

/**
 * Pure rule: normalize a raw user ID, or null when it is not a usable
 * internal ID. Digits only (spaces are ignored, so "0765 4001" is
 * the same user as "7654001"); 1-digit IDs are fine; empty, letters
 * and all-zeros ("0", "000") are rejected. The result is the
 * [normalizeUserId] key — leading zeros stripped, so "05" and "5"
 * are the same user. (Moved here from the deleted Treasury store —
 * gift history still needs the same internal-ID check.)
 */
fun validateInternalUserId(raw: String): String? {
    val cleaned = raw.trim().replace(" ", "")
    if (cleaned.isEmpty()) return null
    if (!cleaned.all { it.isDigit() }) return null
    val normalized = normalizeUserId(cleaned)
    return normalized.ifEmpty { null }
}

/**
 * Pure rule: the list after recording one gift (newest first,
 * capped at [MAX_GIFT_HISTORY]). Invalid entries (blank gift
 * name, blank ids, coins <= 0) leave the list unchanged.
 */
fun recordGiftEntry(
    entries: List<GiftHistoryEntry>,
    entry: GiftHistoryEntry,
): List<GiftHistoryEntry> {
    if (entry.giftName.isBlank()) return entries
    if (validateInternalUserId(entry.fromUserId) == null) return entries
    if (validateInternalUserId(entry.toUserId) == null) return entries
    if (entry.coins <= 0L) return entries
    return (listOf(entry) + entries).take(MAX_GIFT_HISTORY)
}

/**
 * Pure rule: every gift involving [userIdRaw] (sent by them or
 * received by them), newest first. An invalid id has no gifts.
 */
fun giftsForUser(
    entries: List<GiftHistoryEntry>,
    userIdRaw: String,
): List<GiftHistoryEntry> {
    val userId = validateInternalUserId(userIdRaw) ?: return emptyList()
    return entries.filter { it.fromUserId == userId || it.toUserId == userId }
}

/** Pure rule: gifts [userIdRaw] sent, newest first. */
fun giftsSentByUser(
    entries: List<GiftHistoryEntry>,
    userIdRaw: String,
): List<GiftHistoryEntry> {
    val userId = validateInternalUserId(userIdRaw) ?: return emptyList()
    return entries.filter { it.fromUserId == userId }
}

/** Pure rule: gifts [userIdRaw] received, newest first. */
fun giftsReceivedByUser(
    entries: List<GiftHistoryEntry>,
    userIdRaw: String,
): List<GiftHistoryEntry> {
    val userId = validateInternalUserId(userIdRaw) ?: return emptyList()
    return entries.filter { it.toUserId == userId }
}

/**
 * Pure rule: total RECEIVED value of [userIdRaw]'s gifts — Lucky gifts
 * count only 20% (Mr. Wrong, 2026-12-09). The seat-heart calculator
 * reads this, never the raw sent sum.
 */
fun totalReceivedCoinsByUser(
    entries: List<GiftHistoryEntry>,
    userIdRaw: String,
): Long {
    val userId = validateInternalUserId(userIdRaw) ?: return 0L
    return entries.filter { it.toUserId == userId }.sumOf { it.receivedCoins }
}

/** Serialize gift history to the stored JSON array (newest first). */
fun serializeGiftHistory(entries: List<GiftHistoryEntry>): String {
    val sb = StringBuilder("[")
    entries.forEachIndexed { index, entry ->
        if (index > 0) sb.append(",")
        sb.append("{")
            .append("\"gift_name\":\"").append(jsonEscape(entry.giftName)).append("\",")
            .append("\"coins\":").append(entry.coins.coerceAtLeast(0L)).append(",")
            .append("\"from_user_id\":\"").append(jsonEscape(entry.fromUserId)).append("\",")
            .append("\"to_user_id\":\"").append(jsonEscape(entry.toUserId)).append("\",")
            .append("\"created_at\":").append(entry.createdAtMillis).append(",")
            .append("\"is_lucky\":").append(if (entry.isLucky) 1 else 0)
            .append("}")
    }
    sb.append("]")
    return sb.toString()
}

/** Parse the stored JSON gift-history array (newest first). Bad rows are skipped. */
fun parseGiftHistory(raw: String?): List<GiftHistoryEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    return try {
        splitTopLevelObjects(raw.trim()).mapNotNull { obj ->
            val giftName = jsonStringField(obj, "gift_name")?.trim().orEmpty()
            if (giftName.isEmpty()) return@mapNotNull null
            val fromUserId = validateInternalUserId(
                jsonStringField(obj, "from_user_id")?.trim().orEmpty(),
            ) ?: return@mapNotNull null
            val toUserId = validateInternalUserId(
                jsonStringField(obj, "to_user_id")?.trim().orEmpty(),
            ) ?: return@mapNotNull null
            val coins = jsonLongField(obj, "coins")
            if (coins <= 0L) return@mapNotNull null
            GiftHistoryEntry(
                giftName = giftName,
                coins = coins,
                fromUserId = fromUserId,
                toUserId = toUserId,
                createdAtMillis = jsonLongField(obj, "created_at"),
                // Old stored rows have no flag -> 0 -> normal (100%).
                isLucky = jsonLongField(obj, "is_lucky") == 1L,
            )
        }.sortedByDescending { it.createdAtMillis }.take(MAX_GIFT_HISTORY)
    } catch (_: Exception) {
        emptyList()
    }
}

/**
 * Prefs-backed gift history. Same pattern as the other local
 * stores: one singleton per process, plain prefs keys in the
 * shared "vybed_local" file.
 */
class GiftHistoryStore(context: Context) {
    companion object {
        private var instance: GiftHistoryStore? = null

        /** Singleton per process — one source of truth for gift history. */
        fun get(context: Context): GiftHistoryStore =
            instance ?: GiftHistoryStore(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _entries = MutableStateFlow(
        parseGiftHistory(prefs.getString("treasury_gift_history", null)),
    )

    /** All recorded gifts, newest first (empty until a gift is recorded). */
    val entries: StateFlow<List<GiftHistoryEntry>> = _entries.asStateFlow()

    /** Every gift involving [userIdRaw] (sent or received), newest first. */
    fun giftsFor(userIdRaw: String): List<GiftHistoryEntry> =
        giftsForUser(_entries.value, userIdRaw)

    /**
     * Record one gift. Invalid entries (blank name/ids, coins <= 0)
     * are ignored and return false; otherwise returns true.
     * The coordinator calls this from the gift-send / gift-receive
     * flows — nothing calls it yet, so the list stays empty until
     * wired (honest empty state, not seeded data).
     */
    fun recordGift(
        fromUserId: String,
        toUserId: String,
        giftName: String,
        coins: Long,
        nowMs: Long = System.currentTimeMillis(),
        isLucky: Boolean = false,
    ): Boolean {
        val next = recordGiftEntry(
            _entries.value,
            GiftHistoryEntry(
                giftName = giftName.trim(),
                coins = coins,
                fromUserId = fromUserId,
                toUserId = toUserId,
                createdAtMillis = nowMs,
                isLucky = isLucky,
            ),
        )
        if (next === _entries.value) return false
        _entries.value = next
        prefs.edit().putString("treasury_gift_history", serializeGiftHistory(next)).apply()
        return true
    }
}
