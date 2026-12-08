package com.vybed.app.ui.room

/**
 * Room chat + top-banner pure logic (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity, verified against the reference (read-only):
 * - Mention autocomplete: `widgets/mention_autocomplete.dart`
 *   (`parseMentionQuery`, `applyMention`) + `room_screen.dart:11508`
 *   (`_onRoomChatTextChanged`), `:11534` (`_mentionCandidates`),
 *   `:11570` (`_insertMention`), `:11522` (focus closes the list).
 * - Local message cache: `infra/local_message_cache.dart`
 *   (`merge` / `messageKey` / `persistable`) — fresh wins on id
 *   conflict, rows without an id dedup on a content key, sorted
 *   oldest-first, never pruned by age.
 * - Chat event key: `room_screen.dart:1172` (`_roomMessageEventKey`).
 * - Seat reactions: `room_screen.dart:1046` (`_showSeatReaction`,
 *   3s), `:1074` (`_showSeatPandaEmote`, 5s), `:1116`
 *   (`_syncSeatReactions` — emoji-only latest message per user,
 *   4s freshness guard, panda marker checked first) +
 *   `vip/vip_visual_assets.dart` (`kPandaEmoteNames`, 20 names;
 *   `pandaEmoteNameFromMarker` — `"[panda:happy]"`).
 * - Chat message options: `room_screen.dart:5956`
 *   (`_showChatMessageOptions` — Copy + Report only).
 * - Generic top-banner queue: `room_screen.dart:8685`
 *   (`_enqueueTopBanner` — dedup keys, cap 10, one at a time),
 *   `:8706` (`_showNextTopBanner`), `widgets/top_room_banner.dart`
 *   (kinds gift/lucky/game/rocket/vip/event, per-kind gradients,
 *   `rocketGradientForLevel`, kind labels) + `:7124`
 *   (`_onTopBannerTap` — confirm "Enter this room?" first).
 * - Owner banner routing: `home_shell.dart:1060`
 *   (`_openOwnerBanner` — `welcome` / `official` / `room:<id>` /
 *   `rankings` / `discover` / `https` links).
 * - Room info level: `room_screen.dart:2096` — Lv =
 *   (gift lifetime total / 10,000,000), clamped 0–30.
 * - Owner/admin tags: `room_screen.dart:3595,5134` — owner red home,
 *   admin blue person, on seats + chat + profile.
 *
 * No Android runtime here — every function is pure and unit-tested.
 * No live calls: the queue/cache/reactions all run on local state
 * until the backend connects (Batch 4).
 */

/** "@" position + query text after it, up to the cursor. */
data class MentionQuery(val start: Int, val query: String)

/** One user that can be @-mentioned in room chat. */
data class MentionCandidate(
    val userId: String,
    val displayName: String,
    val vipLevel: Int = 0,
)

/**
 * Finds "@query" before the cursor: the "@" must be at the start or
 * after a space (never inside an email-like word) and no space may
 * sit between "@" and the cursor. Null when there is no mention.
 * Flutter `parseMentionQuery` (`mention_autocomplete.dart:25`).
 */
fun parseMentionQuery(text: String, cursorOffset: Int): MentionQuery? {
    if (cursorOffset < 0 || cursorOffset > text.length) return null
    var i = cursorOffset - 1
    while (i >= 0) {
        val ch = text[i]
        if (ch == ' ') return null
        if (ch == '@') {
            if (i == 0 || text[i - 1] == ' ') {
                return MentionQuery(start = i, query = text.substring(i + 1, cursorOffset))
            }
            return null
        }
        i--
    }
    return null
}

/** Candidates whose name or id contains [query] (case-insensitive), max 8. */
fun mentionCandidates(
    query: String,
    users: List<MentionCandidate>,
): List<MentionCandidate> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return users.take(8)
    return users.filter {
        it.displayName.lowercase().contains(q) || it.userId.lowercase().contains(q)
    }.take(8)
}

/**
 * Replaces "@query" (from [query].start to the cursor) with
 * "@Name " and returns the new text + cursor offset after the name.
 * Flutter `applyMention` (`mention_autocomplete.dart:43`).
 */
fun insertMention(
    text: String,
    query: MentionQuery,
    candidate: MentionCandidate,
    cursorOffset: Int,
): Pair<String, Int> {
    if (query.start < 0 || query.start > text.length) return text to cursorOffset
    val end = cursorOffset.coerceIn(0, text.length)
    if (end < query.start) return text to cursorOffset
    val replacement = "@${candidate.displayName} "
    val newText = text.substring(0, query.start) + replacement + text.substring(end)
    return newText to (query.start + replacement.length)
}

/** Dedup key for a chat row: server id wins, else a content key. */
fun chatEventKey(
    id: String?,
    userId: String,
    createdAt: String,
    text: String,
    imageKey: String?,
): String {
    if (!id.isNullOrBlank()) return "id:$id"
    return listOf(userId, createdAt, text, imageKey ?: "").joinToString("|")
}

/** One cached chat row (local message cache, Flutter parity). */
data class ChatCacheRow(
    val key: String,
    val createdAtMillis: Long,
    val senderName: String,
    val text: String,
    val imageKey: String? = null,
)

/**
 * Merges cached + fresh rows: fresh wins on key conflict, result
 * sorted oldest-first by created_at. Nothing is ever pruned by age.
 * Flutter `LocalMessageCache.merge` (`local_message_cache.dart:29`).
 */
fun mergeChatCache(
    cached: List<ChatCacheRow>,
    fresh: List<ChatCacheRow>,
): List<ChatCacheRow> {
    val byKey = linkedMapOf<String, ChatCacheRow>()
    for (row in cached + fresh) byKey[row.key] = row
    return byKey.values.sortedBy { it.createdAtMillis }
}

/** Local-chat scroll target: the last message index (or 0 when empty). */
fun chatScrollTarget(messageCount: Int): Int = (messageCount - 1).coerceAtLeast(0)

/** The 20 panda seat emotes, panel order (Flutter `kPandaEmoteNames`). */
val PANDA_EMOTE_NAMES: List<String> = listOf(
    "happy", "sad", "crying", "angry", "love",
    "laughing", "sleeping", "cool", "surprised", "winking",
    "kissing", "blushing", "hungry", "dancing", "waving",
    "clapping", "thinking", "scared", "silly", "party",
)

/** True when [name] is one of the 20 panda emotes. */
fun isPandaEmoteName(name: String?): Boolean = name != null && name in PANDA_EMOTE_NAMES

/**
 * Parses `"[panda:happy]"` back into `"happy"`. Null for anything else.
 * Flutter `pandaEmoteNameFromMarker` (`vip_visual_assets.dart:776`).
 */
fun pandaEmoteNameFromMarker(text: String?): String? {
    val trimmed = (text ?: "").trim()
    val match = Regex("^\\[panda:([a-z]+)\\]$").find(trimmed) ?: return null
    val name = match.groupValues.getOrNull(1) ?: ""
    return if (isPandaEmoteName(name)) name else null
}

/**
 * A chat line that is a seat reaction: emoji-only, at most 12 chars,
 * no letters or digits — the same filter as Flutter
 * `_syncSeatReactions` (`room_screen.dart:1116`). Returns the emoji
 * or null. Panda markers are checked first by the caller.
 */
fun seatReactionFromText(text: String): String? {
    val trimmed = text.trim()
    if (trimmed.isEmpty() || trimmed.length > 12) return null
    if (trimmed.any { it.isLetterOrDigit() }) return null
    return trimmed
}

/** How long a seat reaction shows: emoji 3s, panda 5s (Flutter). */
fun seatReactionDurationMillis(isPanda: Boolean): Long = if (isPanda) 5_000L else 3_000L

/** Long-press options on a room chat message (Flutter: Copy + Report). */
enum class ChatMessageOption { COPY, REPORT }

/** Flutter `_showChatMessageOptions` offers Copy + Report for every message. */
fun chatMessageOptions(): List<ChatMessageOption> =
    listOf(ChatMessageOption.COPY, ChatMessageOption.REPORT)

/**
 * Blocked-user filter for the room chat list (Global Block gap d):
 * a line whose sender is on my blocklist never renders — chat lines
 * and server gift lines both carry [LocalChatMessage.senderId].
 * System lines with no sender (welcome / announcements / my own
 * gift lines) always stay.
 */
fun filterRoomMessages(
    messages: List<LocalChatMessage>,
    blockedUserIds: Set<String>,
): List<LocalChatMessage> =
    messages.filter { it.senderId.isNullOrBlank() || it.senderId !in blockedUserIds }

// ---------------------------------------------------------------------------
// Generic top-banner queue (gift / lucky / game / rocket / vip / event)
// ---------------------------------------------------------------------------

/** Banner kinds (Flutter `TopBannerKind`, `top_room_banner.dart:28`). */
enum class TopBannerKind { GIFT, LUCKY, GAME, ROCKET, VIP, EVENT }

/** One queued top banner. `key` dedups re-delivery (poll + live). */
data class TopBannerItem(
    val key: String,
    val text: String,
    val kind: TopBannerKind,
    val roomId: String? = null,
    val rocketLevel: Int? = null,
    val avatarUrl: String? = null,
)

/** Max queued banners (Flutter `_enqueueTopBanner` cap). */
const val TOP_BANNER_QUEUE_CAP: Int = 10

/** Owner-banner carousel auto-slide interval, ms (Flutter: 5s auto-slide). */
const val OWNER_BANNER_AUTO_SLIDE_MS: Long = 5_000L

/**
 * Enqueues [item]: ignored when its key was already seen (poll +
 * live re-delivery), oldest dropped past the cap of 10. Returns the
 * new queue + seen-keys. Flutter `_enqueueTopBanner`.
 */
fun enqueueTopBanner(
    queue: List<TopBannerItem>,
    seenKeys: Set<String>,
    item: TopBannerItem,
): Pair<List<TopBannerItem>, Set<String>> {
    if (item.key in seenKeys) return queue to seenKeys
    val next = (queue + item).takeLast(TOP_BANNER_QUEUE_CAP)
    return next to (seenKeys + item.key)
}

/** Per-kind banner gradient colours (ARGB longs, Flutter `kindGradients`). */
fun topBannerGradient(kind: TopBannerKind, rocketLevel: Int? = null): List<Long> {
    if (kind == TopBannerKind.ROCKET && rocketLevel != null) {
        return rocketGradientForLevel(rocketLevel)
    }
    return when (kind) {
        TopBannerKind.GIFT -> listOf(0xFFE91E63L, 0xFF9C27B0L)
        TopBannerKind.LUCKY -> listOf(0xFFD32F2FL, 0xFFFF8F00L)
        TopBannerKind.GAME -> listOf(0xFF7B1FA2L, 0xFF512DA8L)
        TopBannerKind.ROCKET -> listOf(0xFF1565C0L, 0xFF0D47A1L)
        TopBannerKind.VIP -> listOf(0xFFFFB300L, 0xFF6A1B9AL)
        TopBannerKind.EVENT -> listOf(0xFFFF6D00L, 0xFFE65100L)
    }
}

/**
 * Rocket banner gradient per level: blue → teal → purple → pink →
 * orange → gold (Flutter `rocketGradientForLevel`).
 */
fun rocketGradientForLevel(level: Int): List<Long> = when {
    level <= 3 -> listOf(0xFF1565C0L, 0xFF0D47A1L)
    level <= 6 -> listOf(0xFF00897BL, 0xFF00695CL)
    level <= 9 -> listOf(0xFF7B1FA2L, 0xFF4A148CL)
    level <= 12 -> listOf(0xFFE91E63L, 0xFF880E4FL)
    level <= 15 -> listOf(0xFFFF6D00L, 0xFFBF360CL)
    else -> listOf(0xFFFFB300L, 0xFFFF6F00L)
}

/** Small label above the banner text per kind (Flutter `kindLabels`). */
fun topBannerKindLabel(kind: TopBannerKind): String? = when (kind) {
    TopBannerKind.LUCKY -> "WIN"
    TopBannerKind.GAME -> "GAME"
    TopBannerKind.ROCKET -> "ROCKET"
    TopBannerKind.VIP -> "VIP"
    else -> null
}

/** Where an owner banner's link goes (Flutter `_openOwnerBanner`). */
sealed class BannerRoute {
    /** In-app welcome info page. */
    object Welcome : BannerRoute()

    /** In-app official info page. */
    object Official : BannerRoute()

    /** Open this room id (`room:<id>`). */
    data class Room(val roomId: String) : BannerRoute()

    /** In-app rankings. */
    object Rankings : BannerRoute()

    /** Discover tab. */
    object Discover : BannerRoute()

    /** External https link (opened in the browser). */
    data class External(val url: String) : BannerRoute()

    /** Nothing to open (unknown / empty link). */
    object None : BannerRoute()
}

/**
 * Resolves an owner banner's `link` to a route. Flutter
 * `_openOwnerBanner` (`home_shell.dart:1060`): `welcome` /
 * `welcome-info` → Welcome, `official(s)` → Official, `room:<id>`
 * → Room, `rankings`/`ranking` → Rankings, `discover` → Discover,
 * an `https` URL with a host → External, anything else → None.
 */
fun resolveBannerRoute(rawLink: String): BannerRoute {
    val link = rawLink.trim()
    val lower = link.lowercase()
    if (lower == "welcome" || lower == "welcome-info") return BannerRoute.Welcome
    if (lower == "officials" || lower == "official" || lower == "official-info") {
        return BannerRoute.Official
    }
    if (lower.startsWith("room:")) {
        val roomId = link.substring(5).trim()
        if (roomId.isNotEmpty()) return BannerRoute.Room(roomId)
        return BannerRoute.None
    }
    if (lower == "rankings" || lower == "ranking") return BannerRoute.Rankings
    if (lower == "discover") return BannerRoute.Discover
    if (lower.startsWith("https://")) {
        val host = link.removePrefix("https://").substringBefore("/").trim()
        if (host.isNotEmpty()) return BannerRoute.External(link)
    }
    return BannerRoute.None
}

/** Room level from gift lifetime total (Flutter: total ~/ 10,000,000, 0–30). */
fun roomLevelFromGiftTotal(totalCoins: Long): Int =
    (totalCoins / 10_000_000L).coerceIn(0L, 30L).toInt()

/** Seat/chat role tag: owner red home, admin blue person, else plain. */
enum class SeatRole { OWNER, ADMIN, MEMBER }

/** Role of [userId] in a room owned by [ownerId] with [adminIds]. */
fun seatRoleFor(userId: String, ownerId: String, adminIds: Set<String>): SeatRole =
    when {
        userId == ownerId -> SeatRole.OWNER
        userId in adminIds -> SeatRole.ADMIN
        else -> SeatRole.MEMBER
    }

/**
 * VIP name colour (ARGB long): gold from VIP8 ("Golden Name",
 * Flutter `vip_policy.dart`), purple tint VIP5–7 ("Name Colour"
 * VIP5–18), white below VIP5.
 */
fun vipNameColorArgb(level: Int): Long = when {
    level >= 8 -> 0xFFFFD54AL
    level >= 5 -> 0xFFB1A6FFL
    else -> 0xFFFFFFFFL
}

/** VIP name gradient (gold → amber) for VIP5+, null below VIP5. */
fun vipNameGradientArgb(level: Int): List<Long>? =
    if (level >= 5) listOf(0xFFFFD54AL, 0xFFFF8F00L) else null

/** EXP boost multiplier text for a VIP level (Flutter policy: 1.1x VIP1, 1.2x VIP5, 1.4x VIP11, 1.5x VIP16). */
fun vipExpBoostText(level: Int): String = when {
    level >= 16 -> "1.5x"
    level >= 11 -> "1.4x"
    level >= 5 -> "1.2x"
    level >= 1 -> "1.1x"
    else -> "1.0x"
}
