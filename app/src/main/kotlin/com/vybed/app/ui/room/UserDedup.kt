package com.vybed.app.ui.room

/**
 * User dedup — ONE id, ONE row (Mr. Wrong, 2026-12-08, FINAL).
 *
 * A room member list, a seat list and the gift box "To:" picker must
 * each show every user EXACTLY ONCE: a duplicate id is shown once,
 * and NO other user may disappear because of the dedup. (Tinni
 * showed the sender's own id twice in the gift box — fixed there by
 * `dedupeGiftRecipients`; Native gets the same rule up front, before
 * the bug can arrive.)
 *
 * Rules, everywhere this helper is used:
 * - dedup key is the USER ID only (never the display name — two
 *   different users may share a name, and one user may change theirs);
 * - the FIRST occurrence wins, the original order is kept, and every
 *   distinct user stays in the list: 5 users with 1 duplicate in
 *   -> 5 out, never 4;
 * - an empty list stays empty, an all-unique list is unchanged.
 *
 * Pure Kotlin, no Android runtime — JVM-testable.
 */

/**
 * Normalizes a user id for COMPARISON (not display): spaces removed,
 * leading zeros stripped — Tinni's `normalizePublicIdInput` rule
 * (public_user_id.dart): "07654001", "0765 4001" and "7654001" are
 * the same user; the display-padded form "09100001" is the stored
 * "9100001" with a 0 in front. Display ALWAYS shows the internal id
 * as-is (see the roomNumber rule) — normalization is only for
 * dedup keys, so a second spelling can never make one user look
 * like two. LIMIT (honest): ids that differ by more than leading
 * zeros ("91000001" vs "9100001") stay distinct — they may be two
 * different users, and merging them would be wrong.
 */
fun normalizeUserId(id: String): String {
    // Spaces out, leading zeros off — but every other character is
    // kept: dropping non-digits would merge distinct users ("a" and
    // "b" would both become ""), which breaks the ONE id, ONE row
    // rule. Numeric ids behave exactly as before.
    val digits = id.filter { it != ' ' }
    return digits.trimStart('0')
}

/**
 * Dedups any user list by user id: first occurrence wins, order is
 * kept, every distinct user stays. [idOf] extracts the user id
 * (e.g. `{ it.id }`, `{ it.userId }`). Comparison uses
 * [normalizeUserId], so "07654001" and "7654001" dedup to one row.
 */
fun <T> dedupeByUserId(list: List<T>, idOf: (T) -> String): List<T> {
    if (list.size < 2) return list
    val seen = HashSet<String>(list.size)
    val out = ArrayList<T>(list.size)
    for (item in list) {
        if (seen.add(normalizeUserId(idOf(item)))) out.add(item)
    }
    return out
}

/** Dedups a plain list of user ids: first occurrence wins, order kept. */
fun dedupeUserIds(ids: List<String>): List<String> = dedupeByUserId(ids) { it }

/** Dedups gift recipients by user id (the gift box "To:" list). */
fun dedupeRecipients(recipients: List<Recipient>): List<Recipient> =
    dedupeByUserId(recipients) { it.id }

/**
 * Why a seat join is refused — or [OK]. The room grid is positional:
 * seats are the sorted seated ids, so index < seated count means the
 * seat is OCCUPIED, and any index >= seated count is an empty seat.
 * A seat is "not available" ONLY when it is locked or the room is
 * full — never just because the tap landed on an empty seat (that was
 * the Tinni bug: "Seat not available" on a free seat).
 */
enum class SeatJoinResult {
    /** The seat is free and the user may sit down. */
    OK,
    /** The user is banned from this room. */
    BANNED,
    /**
     * The user was kicked for a while (2hrs / 24hrs / 7days) and the
     * kick has not expired yet — same refusal as a ban, told apart
     * so the notice can say "kicked" instead of "banned".
     */
    KICKED,
    /** The user is already seated — tap their own seat to stand up. */
    ALREADY_SEATED,
    /** That seat index already has someone on it. */
    OCCUPIED,
    /** That seat is locked by the owner/admin. */
    LOCKED,
    /** No free seat: the index is past the room, or every seat is taken. */
    FULL,
}

/**
 * Pure seat-availability check (JVM-testable, no ViewModel needed):
 * an empty seat always joins ([OK]); only a locked seat or a full
 * room refuses with [SeatJoinResult.LOCKED] / [SeatJoinResult.FULL].
 * Check order is deliberate: banned beats everything, then an
 * unexpired timed kick, then already-seated, then out-of-range/full,
 * then occupied, then locked.
 * A FULL room refuses every seat with FULL — even an index that
 * looks occupied — because there is no free seat left to take.
 */
fun seatJoinResult(
    seatIndex: Int,
    seatedCount: Int,
    seatCount: Int,
    lockedSeats: Set<Int>,
    bannedUserIds: Set<String>,
    userId: String,
    alreadySeated: Boolean,
    timedKickedUntilMillis: Map<String, Long> = emptyMap(),
    nowMillis: Long = System.currentTimeMillis(),
): SeatJoinResult = when {
    userId in bannedUserIds -> SeatJoinResult.BANNED
    isKickActive(timedKickedUntilMillis, userId, nowMillis) -> SeatJoinResult.KICKED
    alreadySeated -> SeatJoinResult.ALREADY_SEATED
    seatIndex < 0 || seatIndex >= seatCount -> SeatJoinResult.FULL
    seatedCount >= seatCount -> SeatJoinResult.FULL
    seatIndex < seatedCount -> SeatJoinResult.OCCUPIED
    seatIndex in lockedSeats -> SeatJoinResult.LOCKED
    else -> SeatJoinResult.OK
}

/** True only when [seatJoinResult] is [SeatJoinResult.OK]. */
fun canTakeSeat(
    seatIndex: Int,
    seatedCount: Int,
    seatCount: Int,
    lockedSeats: Set<Int>,
    bannedUserIds: Set<String>,
    userId: String,
    alreadySeated: Boolean,
    timedKickedUntilMillis: Map<String, Long> = emptyMap(),
    nowMillis: Long = System.currentTimeMillis(),
): Boolean = seatJoinResult(
    seatIndex = seatIndex,
    seatedCount = seatedCount,
    seatCount = seatCount,
    lockedSeats = lockedSeats,
    bannedUserIds = bannedUserIds,
    userId = userId,
    alreadySeated = alreadySeated,
    timedKickedUntilMillis = timedKickedUntilMillis,
    nowMillis = nowMillis,
) == SeatJoinResult.OK
