package com.vybed.app.ui.me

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
 * - Heartbeat (`cpHeartbeat`, actions start / choose / close): IDLE →
 *   start → SELECTING (pick ❤️ A or ❤️ B) → my choice made → WAITING_PARTNER
 *   → partner's choice arrives → MATCHED (same choice) or MISMATCHED →
 *   close → IDLE.
 * - Ranking (`cpRanking`, GET /api/cp/ranking): pairs with level +
 *   intimacy; the Square tab shows love days from the pair's start time.
 *   [loveDays] mirrors Flutter (`inDays + 1`, min 1, 0 when unset);
 *   [sortCpRanking] orders by intimacy, then level, then love days.
 */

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

/** One CP pair on the ranking (Flutter `cpRanking` row). */
data class CpRankingEntry(
    val userA: String,
    val userB: String,
    val level: Int,
    val intimacy: Long,
    val activatedAtMillis: Long,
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

/** Ranking order: intimacy first, then level, then love days (all descending). */
fun sortCpRanking(entries: List<CpRankingEntry>, nowMillis: Long): List<CpRankingEntry> =
    entries.sortedWith(
        compareByDescending<CpRankingEntry> { it.intimacy }
            .thenByDescending { it.level }
            .thenByDescending { loveDays(it.activatedAtMillis, nowMillis) },
    )
