package com.vybed.app.ui.me

import com.vybed.app.ui.room.dedupeByUserId

/**
 * CP state machines — Phase 8 follow-up (Social gaps). Pure Kotlin,
 * JVM-testable; the [CpStore] class only persists these states in prefs.
 *
 * Flutter parity (`screens/mine_social_screens.dart` + `infra/backend_api.dart`):
 *
 * - Relation (`cpState` / `cpRequest` / `cpRespond` / `cpDisconnect*`):
 *   NONE → request sent (REQUESTED_OUTGOING, "CP invitation sent. Waiting
 *   for your friend to accept.") → partner accepts (PAIRED). An incoming
 *   request is REQUESTED_INCOMING with Accept / Decline. Disconnect is
 *   itself a request: PAIRED → DISCONNECT_REQUESTED_OUTGOING → partner
 *   accepts → NONE (or declines → PAIRED). [deriveRelation] composes the
 *   relation from the stored pieces.
 * - Heartbeat (`cpHeartbeat`, actions start / choose / close / state):
 *   IDLE → start → SELECTING (pick ❤️ A or ❤️ B) → my choice made →
 *   WAITING_PARTNER → partner's choice arrives → MATCHED (same choice)
 *   or MISMATCHED → close → IDLE. [heartbeatState] is the `state`
 *   read (the server defaults a missing action to `state`); the
 *   server calls the failure phase `failed` — locally it stays
 *   MISMATCHED, and the connect step maps `failed` → MISMATCHED.
 * - Ranking (`cpRanking`, GET /api/cp/ranking): pairs with level +
 *   intimacy; the Square tab shows love days from the pair's start time.
 *   [loveDays] mirrors Flutter (`inDays + 1`, min 1, 0 when unset);
 *   [sortCpRanking] orders by level, then intimacy, then updated_at —
 *   the server order (level DESC, intimacy DESC, updated_at ASC).
 * - Costs (ModelsCp.kt doc + Worker `tinni_social.js`): a CP request,
 *   a disconnect ask and a direct disconnect each cost
 *   [CP_REQUEST_COST_COINS] coins, paid up front, no refund on
 *   reject / refuse. [CP_MEMORY_MAX_CHARS] is the server memory cap.
 * - Disconnect ask expiry: the partner has 24 h to answer
 *   ([CP_DISCONNECT_TIMEOUT_MS], Worker
 *   `RELATION_DISCONNECT_TIMEOUT_MS`); [disconnectAskExpired] is the
 *   pure check, [CpStore] persists `disconnect_requested_at`.
 */

/**
 * Coins one CP money action costs (ModelsCp.kt doc + Worker
 * `tinni_social.js`): a CP request, a disconnect ask and a direct
 * disconnect each cost 20,000,000 coins, paid up front, no refund on
 * reject / refuse. No coins move locally — the screen shows the cost
 * and checks the local balance before sending; the server cuts the
 * coins at connect time.
 */
const val CP_REQUEST_COST_COINS: Long = 20_000_000L

/** Max chars of one CP memory (`text`) on the server (ModelsCp.kt). */
const val CP_MEMORY_MAX_CHARS: Int = 500

/**
 * How long a disconnect ask stays open (Worker
 * `RELATION_DISCONNECT_TIMEOUT_MS = 24*60*60*1000`): after this the
 * ask times out (`disconnect_state: 'timedOut'`).
 */
const val CP_DISCONNECT_TIMEOUT_MS: Long = 24L * 60L * 60L * 1000L

/** CP relation states (Flutter `relationState` / `disconnect_state`). */
enum class CpRelation {
    NONE,
    REQUESTED_OUTGOING,
    REQUESTED_INCOMING,
    PAIRED,
    DISCONNECT_REQUESTED_OUTGOING,
    DISCONNECT_REQUESTED_INCOMING,
}

/** The composed relation + the other person's name (or null when NONE). */
data class CpRelationState(val relation: CpRelation, val otherName: String?)

/**
 * Pure derivation: partner set → PAIRED (or a disconnect state when a
 * disconnect request is pending); otherwise an outstanding request wins.
 */
fun deriveRelation(
    partner: String?,
    outgoingRequest: String?,
    incomingRequest: String?,
    disconnectOutgoing: Boolean,
    disconnectIncoming: Boolean,
): CpRelationState {
    if (partner != null) {
        return when {
            disconnectOutgoing -> CpRelationState(CpRelation.DISCONNECT_REQUESTED_OUTGOING, partner)
            disconnectIncoming -> CpRelationState(CpRelation.DISCONNECT_REQUESTED_INCOMING, partner)
            else -> CpRelationState(CpRelation.PAIRED, partner)
        }
    }
    return when {
        !incomingRequest.isNullOrBlank() -> CpRelationState(CpRelation.REQUESTED_INCOMING, incomingRequest)
        !outgoingRequest.isNullOrBlank() -> CpRelationState(CpRelation.REQUESTED_OUTGOING, outgoingRequest)
        else -> CpRelationState(CpRelation.NONE, null)
    }
}

/** Heartbeat phases (Flutter `heartbeat_state`: idle / selecting / matched / ...). */
enum class CpHeartbeatPhase {
    IDLE,
    SELECTING,
    WAITING_PARTNER,
    MATCHED,
    MISMATCHED,
}

/** One heartbeat round: my choice + the partner's choice ("" = not picked yet). */
data class CpHeartbeat(
    val phase: CpHeartbeatPhase = CpHeartbeatPhase.IDLE,
    val myChoice: String = "",
    val partnerChoice: String = "",
)

/** The two heartbeat choices (Flutter: ❤️ A / ❤️ B). */
val CP_HEARTBEAT_CHOICES: List<String> = listOf("A", "B")

/** Start a heartbeat round: IDLE → SELECTING. Any other phase restarts it. */
fun startHeartbeat(): CpHeartbeat = CpHeartbeat(phase = CpHeartbeatPhase.SELECTING)

/**
 * Pick my choice (only from SELECTING, and only "A" or "B"):
 * SELECTING → WAITING_PARTNER. Anything else leaves the round unchanged.
 */
fun chooseHeartbeat(heartbeat: CpHeartbeat, choice: String): CpHeartbeat {
    if (heartbeat.phase != CpHeartbeatPhase.SELECTING) return heartbeat
    if (choice !in CP_HEARTBEAT_CHOICES) return heartbeat
    return heartbeat.copy(phase = CpHeartbeatPhase.WAITING_PARTNER, myChoice = choice)
}

/**
 * The partner's choice arrives (only from WAITING_PARTNER):
 * same choice → MATCHED, different → MISMATCHED.
 */
fun receivePartnerChoice(heartbeat: CpHeartbeat, choice: String): CpHeartbeat {
    if (heartbeat.phase != CpHeartbeatPhase.WAITING_PARTNER) return heartbeat
    if (choice !in CP_HEARTBEAT_CHOICES) return heartbeat
    return if (choice == heartbeat.myChoice) {
        heartbeat.copy(phase = CpHeartbeatPhase.MATCHED, partnerChoice = choice)
    } else {
        heartbeat.copy(phase = CpHeartbeatPhase.MISMATCHED, partnerChoice = choice)
    }
}

/** Close the round: any phase → IDLE (fresh round next time). */
fun closeHeartbeat(): CpHeartbeat = CpHeartbeat()

/**
 * The `state` heartbeat action: a read-only read of the current round
 * (the server defaults a missing action to `state`). Returns the
 * current phase — it never changes the round. Connect-time mapping:
 * the server reports the failure phase as `failed`; locally it is
 * [CpHeartbeatPhase.MISMATCHED].
 */
fun heartbeatState(heartbeat: CpHeartbeat): CpHeartbeatPhase = heartbeat.phase

/**
 * True when a disconnect ask opened at [requestedAtMillis] has timed
 * out at [nowMillis] (24 h, [CP_DISCONNECT_TIMEOUT_MS]). 0 / unset
 * never expires.
 */
fun disconnectAskExpired(requestedAtMillis: Long, nowMillis: Long): Boolean =
    requestedAtMillis > 0L && nowMillis - requestedAtMillis >= CP_DISCONNECT_TIMEOUT_MS

/** One CP pair on the ranking (Flutter `cpRanking` row). */
data class CpRankingEntry(
    val userA: String,
    val userB: String,
    val level: Int,
    val intimacy: Long,
    val activatedAtMillis: Long,
    /**
     * Last activity of the pair (server `updated_at`, the final
     * ranking tiebreak). Defaults to the activation time for local
     * rows, which carry no separate update time.
     */
    val updatedAtMillis: Long = activatedAtMillis,
)

/**
 * Love days for a pair (Flutter Square tab): whole days since
 * [activatedAtMillis] plus 1, at least 1; 0 when the start time is unset.
 */
fun loveDays(activatedAtMillis: Long, nowMillis: Long): Int {
    if (activatedAtMillis <= 0L) return 0
    val days = ((nowMillis - activatedAtMillis) / 86_400_000L).toInt() + 1
    return days.coerceIn(1, 999999)
}

/**
 * Ranking order — the SERVER order (ModelsCp.kt doc + Worker):
 * level DESC, intimacy DESC, updated_at ASC. Server rows already
 * arrive in this order (with 1-based `rank`); the local sort only
 * re-applies the same order so connect-time rows are never re-sorted
 * away from server rank. One pair, one row: the same pair twice
 * (either order — A|B and B|A are the same pair) keeps its first,
 * best-ranked row; every other pair stays.
 */
fun sortCpRanking(entries: List<CpRankingEntry>, nowMillis: Long): List<CpRankingEntry> =
    dedupeByUserId(entries) { "${minOf(it.userA, it.userB)}|${maxOf(it.userA, it.userB)}" }
        .sortedWith(
            compareByDescending<CpRankingEntry> { it.level }
                .thenByDescending { it.intimacy }
                .thenBy { it.updatedAtMillis },
        )
