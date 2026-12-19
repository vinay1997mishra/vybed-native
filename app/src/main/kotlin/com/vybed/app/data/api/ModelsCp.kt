package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * CP / misc / support models (Phase 9, group §2.9 — the LAST Phase 9
 * group).
 *
 * Every shape was recovered from the Worker route handlers
 * (`apps/worker/src/index.js` `/api/cp/...`, `/api/feedback`,
 * `/api/crash-report`, `/api/legal/consent`, `/api/h5-sign`,
 * `/api/rooms/{id}/avatar`, `/api/files`, `/api/user-files` +
 * `apps/worker/src/tinni_social.js` `cp*()` / `feedback*()` /
 * `submitCrashReport()` handlers + `apps/worker/src/aladdin_lamp.js`)
 * + the Dart call sites (`lib/infra/backend_api.dart` CP / feedback /
 * crash / legal / h5-sign / room-avatar / upload methods,
 * `lib/screens/mine_social_screens.dart` CpScreen + CpRankingScreen,
 * `lib/screens/home_shell.dart` CP invite poll,
 * `lib/screens/profile_screen.dart` + `lib/screens/room_screen.dart`
 * CP state reads, `lib/infra/crash_reporter.dart`).
 * Same defensive rules as [Models.kt]: every field has a default,
 * unknown keys are ignored, numbers may arrive as JSON numbers OR
 * numeric strings, booleans as booleans OR 0/1.
 *
 * ## Verified contract facts (Worker, not Dart — Dart has no models)
 * - **CP costs 20,000,000 coins** (Vinay, 2026-11-20), paid by the
 *   requester up front when the request is sent; NO refund if the
 *   partner rejects. A disconnect ASK costs another 20,000,000, paid
 *   up front by the asker, no refund if the partner refuses. A direct
 *   breakup (`POST /api/cp/disconnect`) costs 20,000,000 too — but no
 *   app screen calls it directly; the app uses the request/respond
 *   flow. Cancelling a PENDING invite via direct disconnect costs
 *   nothing extra (the 20M request fee stays non-refunded).
 * - **CP needs mutual follows first** (`cp_friend_required`): the
 *   requester and the target must follow each other, and neither may
 *   already have a pending/active CP (`cp_already_active` /
 *   `target_cp_already_active`).
 * - **CP state** (`cpState()` in `tinni_social.js`): the
 *   `cp_relationships` row (`c.*`) + the partner's name / avatar key /
 *   public id for BOTH sides + computed fields. `level` starts at 1;
 *   the level target is 150,000,000 + (level - 1) * 100,000,000 gift
 *   coins in EACH direction (`level_sending` / `level_receiving`
 *   must BOTH reach it). `love_days` counts from `activated_at`
 *   (falls back to `created_at`), 0 while pending. `heartbeat_choice`
 *   is the VIEWER's choice, `partner_heartbeat_choice` the partner's.
 * - **Ring** (`cpStateWithRing()`): `ring_name` / `ring_asset_key` /
 *   `ring_tier` are added by the Worker from the cosmetics catalog;
 *   no ring -> empty strings + tier 0. Setting a ring needs an ACTIVE
 *   CP + an owned `ring` cosmetic (`cp_not_active` 409,
 *   `ring_not_found` 404, `ring_not_owned` 403); an empty `ring_id`
 *   CLEARS the ring.
 * - **Disconnect ask** (`relationDisconnectRequest`): once asked, the
 *   partner has 24 h to respond; after that the ask times out
 *   (`disconnect_state: 'timedOut'`). Refusing sets
 *   `disconnect_state: 'refused'`; accepting DELETES the row (the
 *   response `cp` is then null). The asker asking twice returns the
 *   same state; the partner asking while an ask is open gets
 *   `cp_disconnect_waiting_for_response`.
 * - **Heartbeat** (`relationHeartbeat`): actions `start` (both
 *   choices cleared, state `selecting`), `choose` (choice `A` / `B`
 *   only — anything else is `invalid_heartbeat_choice`; when both
 *   chose, state becomes `matched` or `failed`), `close` (back to
 *   `idle`, choices cleared), `state` (read only). Anything else is
 *   `invalid_heartbeat_action`. All need an ACTIVE CP
 *   (`cp_not_active`).
 * - **CP invite DM**: a request writes a permanent `cp_invite` DM
 *   (Accept/Reject once — the kind then becomes `cp_invite_accepted`
 *   / `cp_invite_rejected` forever); a reject deletes the CP row but
 *   keeps the DM verdict.
 * - **Memories**: max 500 chars (`cp_memory_required` when blank),
 *   active CP only (`cp_not_active`); list is newest-first, max 100.
 * - **Ranking**: ACTIVE CPs only, ordered by level DESC, intimacy
 *   DESC, updated_at ASC; `rank` is 1-based in that order.
 * - **Feedback**: message min 3 chars (`feedback_too_short`);
 *   `screenshot_key`, when sent, must match
 *   `users/<id>/misc/feedback-<name>.(jpg|jpeg|png|webp)` or the
 *   Worker throws `invalid_screenshot_key`. History is newest-first,
 *   max 100; every submit also writes an owner notification.
 * - **Crash reports**: error min 3 chars (`crash_error_too_short`);
 *   rate limit 5 per user per hour (`crash_rate_limited`); every
 *   report also writes an owner notification.
 * - **Legal consent**: GET answers for the SESSION user (the `user_id`
 *   is never sent — the token decides); POST is idempotent
 *   (`INSERT OR IGNORE`); a missing `version` is `version_required`
 *   on both.
 * - **H5 sign**: the Worker allow-lists page keys
 *   (`H5_PAGE_KEY_PATTERN`); anything else is `invalid_h5_page`
 *   (400). The signed URL is a random one-time path, 120 s expiry
 *   (`H5_SIGN_TTL_SECONDS = 120` — the Dart comment saying 30 s is
 *   stale), tied to the session user. Without the Worker secret
 *   configured the route is `asset_auth_not_configured` (503).
 * - **Room avatar**: owner only (`room_owner_required` 403); the key
 *   must be `rooms/<roomId>/avatar-*.jpg|jpeg|png|webp`
 *   (`invalid_avatar_key` 400); the OLD room DP file is deleted from
 *   R2 at once, and the change broadcasts live (`room_updated`).
 *   Response is `{ok, avatar_key}`.
 * - **Uploads**: `PUT /api/files` (public bucket) and
 *   `PUT /api/user-files` (private bucket `darkvibex-id-info`) take
 *   the raw bytes as the body with the key in the `x-file-key`
 *   header; the Worker checks the bytes match the declared content
 *   type (JPEG/PNG/WebP magic, MP4 `ftyp`) and the key belongs to the
 *   caller. Max 5 MB images, 20 MB `video/mp4`. Both return
 *   `{ok, key}` (201). The private route only accepts the caller's
 *   own `users/<userId>/<id-number|dp|sms|misc>/<file>` keys.
 *
 * ## Idempotency quirk (honest, not hidden)
 * The three money-moving CP POSTs — `cpRequest`, `cpDisconnectRequest`
 * (the ask) and `cpDisconnect` (direct breakup), 20,000,000 coins each
 * — are sent a fresh `idempotency_key` per attempt (Phase 9 §1 rule),
 * BUT the Worker currently reads NO key on any CP route, so the key is
 * forward-compat only: a retry today re-executes (request ->
 * `cp_already_active` with the coins already cut; disconnect ask ->
 * the same state back; direct disconnect -> a SECOND 20M debit if the
 * first one went through). Dart sends no key on these routes either.
 * If the Worker ever adds dedup here, the client already sends the key
 * and retries must reuse the same one.
 *
 * ## What is NOT here (verified, not missing)
 * - **Lamp / Aladdin endpoints are NOT ported.** The Dart methods
 *   `aladdinLampStatus`, `claimAladdinLampTask`, `recordAladdinShare`,
 *   `inviteAladdinMic` exist in `backend_api.dart` but have ZERO call
 *   sites anywhere else in the app — dead code (the lamp was replaced
 *   by the Wishing Well H5 page). Phase 9 ports only what the Flutter
 *   app actually calls.
 * - **Wishing Well has NO Dart methods**: the app only signs
 *   `wishing-well.html` via `signH5Page`; the H5 page itself talks to
 *   the Worker (`/api/rooms/{id}/wishing-well/...`) from JavaScript.
 * - **`POST /api/roles/validate` and `POST /api/users/upsert`** have
 *   no app call sites either — Worker-only routes, not ported.
 * - **No Owner Panel routes** (`/api/owner/...`) — not part of the app
 *   (PLAN.md). No `*Result` Dart wrappers (`createRoomResult`,
 *   `joinRoomResult`, `saveRoomSettingsResult`,
 *   `sendDirectMessageResult`, `sendGameRoomMessageResult`,
 *   `sendRoomMessageResult`, `setSeatResult`) — they are the same
 *   calls returning the raw Map; the native client returns the typed
 *   model instead. `roomMessages` is a Dart wrapper around
 *   `roomMessagesState` (already ported in §2.3).
 */

// ---------------------------------------------------------------------------
// CP — the relationship row
// ---------------------------------------------------------------------------

/**
 * One CP relationship, as returned by `cpState()` (+ ring decoration
 * from `cpStateWithRing()`).
 *
 * The Worker spreads the whole `cp_relationships` row, so every D1
 * column is here: `user_a`, `user_b`, `state`, `intimacy`, `level`,
 * `requested_by`, `created_at`, `updated_at`, `ring_id`,
 * `cycle_a_to_b`, `cycle_b_to_a`, `activated_at`,
 * `disconnect_state`, `disconnect_requested_by`,
 * `disconnect_requested_at`, `heartbeat_state`, `heartbeat_choice_a`,
 * `heartbeat_choice_b`, `heartbeat_updated_at` — plus the joined
 * partner columns (`user_a_name`, `user_a_avatar_key`,
 * `user_a_public_id`, `user_b_name`, `user_b_avatar_key`,
 * `user_b_public_id`), the ring decoration (`ring_name`,
 * `ring_asset_key`, `ring_tier`) and the computed level/heartbeat
 * fields. Verified (Worker `tinni_social.js` + Dart call sites in
 * `mine_social_screens.dart`, `home_shell.dart`,
 * `profile_screen.dart`, `room_screen.dart`).
 */
@Serializable
data class CpState(
    @SerialName("user_a")
    val userA: String = "",
    @SerialName("user_b")
    val userB: String = "",
    /** `pending` (invite sent, waiting) or `active`. */
    @SerialName("state")
    val state: String = "",
    @SerialName("intimacy")
    @Serializable(with = FlexibleLongSerializer::class)
    val intimacy: Long = 0L,
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 1,
    @SerialName("requested_by")
    val requestedBy: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    /** Set when the CP was accepted; 0 while pending. */
    @SerialName("activated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val activatedAt: Long = 0L,
    /** Equipped ring id, or null when no ring is set. */
    @SerialName("ring_id")
    val ringId: String? = null,
    /** Ring display name from the cosmetics catalog ("" when no ring). */
    @SerialName("ring_name")
    val ringName: String = "",
    /** Ring asset key from the cosmetics catalog ("" when no ring). */
    @SerialName("ring_asset_key")
    val ringAssetKey: String = "",
    /** Ring tier from the cosmetics catalog (0 when no ring). */
    @SerialName("ring_tier")
    @Serializable(with = FlexibleIntSerializer::class)
    val ringTier: Int = 0,
    /** Gift coins sent A -> B this level cycle. */
    @SerialName("cycle_a_to_b")
    @Serializable(with = FlexibleLongSerializer::class)
    val cycleAToB: Long = 0L,
    /** Gift coins sent B -> A this level cycle. */
    @SerialName("cycle_b_to_a")
    @Serializable(with = FlexibleLongSerializer::class)
    val cycleBToA: Long = 0L,
    /** `pair_a_to_b` — same as `cycle_a_to_b`, viewer-independent. */
    @SerialName("pair_a_to_b")
    @Serializable(with = FlexibleLongSerializer::class)
    val pairAToB: Long = 0L,
    /** `pair_b_to_a` — same as `cycle_b_to_a`, viewer-independent. */
    @SerialName("pair_b_to_a")
    @Serializable(with = FlexibleLongSerializer::class)
    val pairBToA: Long = 0L,
    /** Viewer's sending progress this level cycle. */
    @SerialName("level_sending")
    @Serializable(with = FlexibleLongSerializer::class)
    val levelSending: Long = 0L,
    /** Viewer's receiving progress this level cycle. */
    @SerialName("level_receiving")
    @Serializable(with = FlexibleLongSerializer::class)
    val levelReceiving: Long = 0L,
    /** Gift coins each side must send to reach the next level. */
    @SerialName("next_level_target")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextLevelTarget: Long = 0L,
    @SerialName("next_level_sending_required")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextLevelSendingRequired: Long = 0L,
    @SerialName("next_level_receiving_required")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextLevelReceivingRequired: Long = 0L,
    @SerialName("level_sending_remaining")
    @Serializable(with = FlexibleLongSerializer::class)
    val levelSendingRemaining: Long = 0L,
    @SerialName("level_receiving_remaining")
    @Serializable(with = FlexibleLongSerializer::class)
    val levelReceivingRemaining: Long = 0L,
    /** Days together (from `activated_at`); 0 while pending. */
    @SerialName("love_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val loveDays: Int = 0,
    /** The VIEWER's heartbeat choice (`A` / `B` / null). */
    @SerialName("heartbeat_choice")
    val heartbeatChoice: String? = null,
    /** The PARTNER's heartbeat choice (`A` / `B` / null). */
    @SerialName("partner_heartbeat_choice")
    val partnerHeartbeatChoice: String? = null,
    /** `idle` / `selecting` / `matched` / `failed`. */
    @SerialName("heartbeat_state")
    val heartbeatState: String = "idle",
    @SerialName("heartbeat_choice_a")
    val heartbeatChoiceA: String? = null,
    @SerialName("heartbeat_choice_b")
    val heartbeatChoiceB: String? = null,
    @SerialName("heartbeat_updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val heartbeatUpdatedAt: Long = 0L,
    /** `none` / `requested` / `refused` / `timedOut`. */
    @SerialName("disconnect_state")
    val disconnectState: String = "none",
    @SerialName("disconnect_requested_by")
    val disconnectRequestedBy: String? = null,
    @SerialName("disconnect_requested_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val disconnectRequestedAt: Long = 0L,
    @SerialName("user_a_name")
    val userAName: String? = null,
    @SerialName("user_a_avatar_key")
    val userAAvatarKey: String? = null,
    @SerialName("user_a_public_id")
    val userAPublicId: String? = null,
    @SerialName("user_b_name")
    val userBName: String? = null,
    @SerialName("user_b_avatar_key")
    val userBAvatarKey: String? = null,
    @SerialName("user_b_public_id")
    val userBPublicId: String? = null,
    /** Level target for the PREVIOUS level (always 0 — the Worker hardcodes it). */
    @SerialName("previous_level_threshold")
    @Serializable(with = FlexibleLongSerializer::class)
    val previousLevelThreshold: Long = 0L,
    /** Same as `next_level_target`. */
    @SerialName("next_level_threshold")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextLevelThreshold: Long = 0L,
) {
    /**
     * The partner's user id for [viewerId] — the other side of the
     * pair. Same rule as the Dart screens (`cp['user_a'] == userId ?
     * cp['user_b'] : cp['user_a']`).
     */
    fun partnerId(viewerId: String): String =
        if (userA == viewerId) userB else userA

    /** The partner's display name for [viewerId] (Dart `_partnerName`). */
    fun partnerName(viewerId: String): String =
        if (userA == viewerId) userBName ?: "User" else userAName ?: "User"

    /** The partner's avatar key for [viewerId] (Dart `_partnerAvatarKey`). */
    fun partnerAvatarKey(viewerId: String): String? =
        if (userA == viewerId) userBAvatarKey else userAAvatarKey
}

/**
 * Shared CP response: `{ok, cp, error}`. The Worker returns exactly
 * this shape for `GET /api/cp`, `POST /api/cp/respond`,
 * `POST /api/cp/disconnect/request`,
 * `POST /api/cp/disconnect/respond`, `POST /api/cp/heartbeat`,
 * `POST /api/cp/disconnect` and `POST /api/cp/ring`. `cp` is null
 * when there is no CP (no relationship, rejected invite, accepted
 * disconnect, direct breakup).
 */
@Serializable
data class CpResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("cp")
    val cp: CpState? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/cp/request` request. Verified (Dart + Worker).
 * Money call: 20,000,000 coins, paid up front, no refund on reject.
 * `idempotency_key` is sent forward-compat — the Worker reads no key
 * on this route today (see the file header).
 */
@Serializable
data class CpRequestRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/cp/request` response (201). `coin_balance` is the
 * requester's balance AFTER the 20,000,000-coin debit.
 * Errors: `invalid_cp_target`, `cp_user_not_found`,
 * `cp_friend_required` (mutual follows needed),
 * `cp_already_active`, `target_cp_already_active`,
 * `insufficient_coins`.
 */
@Serializable
data class CpRequestResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("cp")
    val cp: CpState? = null,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/cp/respond` request. Verified (Dart + Worker).
 * `accept` is REQUIRED (no default): [VybeDJson] omits
 * default-valued fields, and Dart always sends it. The Worker reads
 * `accept === true` — only a real JSON `true` accepts.
 */
@Serializable
data class CpRespondRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("accept")
    val accept: Boolean,
)

/**
 * `POST /api/cp/disconnect/request` request. Verified (Dart +
 * Worker). Money call: 20,000,000 coins, paid up front by the asker,
 * no refund if the partner refuses. `idempotency_key` is sent
 * forward-compat — the Worker reads no key on this route today (see
 * the file header).
 */
@Serializable
data class CpDisconnectAskRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/cp/disconnect/respond` request. Verified (Dart +
 * Worker). `accept` is REQUIRED (no default): accepting DELETES the
 * CP row (response `cp` is null); refusing sets
 * `disconnect_state: 'refused'`.
 */
@Serializable
data class CpDisconnectRespondRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("accept")
    val accept: Boolean,
)

/**
 * `POST /api/cp/heartbeat` request. Verified (Dart + Worker).
 * `action` is REQUIRED (no default): `start` / `choose` / `close` /
 * `state` — the Worker defaults a missing action to `state`, but Dart
 * always sends one. `choice` is sent only for `choose` (`A` / `B`).
 */
@Serializable
data class CpHeartbeatRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("action")
    val action: String,
    @SerialName("choice")
    val choice: String? = null,
)

/**
 * `POST /api/cp/disconnect` request (direct breakup). Verified (Dart
 * + Worker). Money call: 20,000,000 coins. `idempotency_key` is sent
 * forward-compat — the Worker reads no key on this route today (see
 * the file header). NOTE: no app screen calls this directly — the app
 * uses the disconnect request/respond flow.
 */
@Serializable
data class CpDisconnectRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/cp/ring` request. Verified (Dart + Worker).
 * `ring_id` is REQUIRED (no default): Dart always sends the field —
 * the ring id, or `""` to CLEAR the ring. [VybeDJson] omits
 * default-valued fields, so a defaulted empty string would never
 * reach the Worker and the ring could never be cleared.
 */
@Serializable
data class CpSetRingRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("ring_id")
    val ringId: String,
)

// ---------------------------------------------------------------------------
// CP memories
// ---------------------------------------------------------------------------

/** One CP memory row (`cp_memories` table). Verified (Worker). */
@Serializable
data class CpMemoryRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("body")
    val body: String = "",
    @SerialName("created_by")
    val createdBy: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** `GET /api/cp/memories?user_id=` response (newest first, max 100). */
@Serializable
data class CpMemoriesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("memories")
    val memories: List<CpMemoryRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/cp/memories` request. Verified (Dart + Worker). */
@Serializable
data class AddCpMemoryRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("text")
    val text: String,
)

/** `POST /api/cp/memories` response (201). */
@Serializable
data class AddCpMemoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("memory")
    val memory: CpMemoryRow? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// CP ranking
// ---------------------------------------------------------------------------

/**
 * One CP ranking row. The Worker selects the whole
 * `cp_relationships` row (`c.*`) + both partners' name / avatar key —
 * the same columns as [CpState] but WITHOUT the public ids, the ring
 * decoration and the computed level/heartbeat fields — plus the
 * 1-based `rank` and `next_level_target`. Verified (Worker
 * `cpRanking()` + Dart `CpRankingScreen`: reads `user_a_name`,
 * `user_b_name`, `level`, `intimacy`, `activated_at` / `created_at`).
 */
@Serializable
data class CpRankingRow(
    @SerialName("user_a")
    val userA: String = "",
    @SerialName("user_b")
    val userB: String = "",
    @SerialName("state")
    val state: String = "",
    @SerialName("intimacy")
    @Serializable(with = FlexibleLongSerializer::class)
    val intimacy: Long = 0L,
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 1,
    @SerialName("requested_by")
    val requestedBy: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    @SerialName("activated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val activatedAt: Long = 0L,
    @SerialName("ring_id")
    val ringId: String? = null,
    @SerialName("cycle_a_to_b")
    @Serializable(with = FlexibleLongSerializer::class)
    val cycleAToB: Long = 0L,
    @SerialName("cycle_b_to_a")
    @Serializable(with = FlexibleLongSerializer::class)
    val cycleBToA: Long = 0L,
    @SerialName("disconnect_state")
    val disconnectState: String = "none",
    @SerialName("disconnect_requested_by")
    val disconnectRequestedBy: String? = null,
    @SerialName("disconnect_requested_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val disconnectRequestedAt: Long = 0L,
    @SerialName("heartbeat_state")
    val heartbeatState: String = "idle",
    @SerialName("heartbeat_choice_a")
    val heartbeatChoiceA: String? = null,
    @SerialName("heartbeat_choice_b")
    val heartbeatChoiceB: String? = null,
    @SerialName("heartbeat_updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val heartbeatUpdatedAt: Long = 0L,
    @SerialName("user_a_name")
    val userAName: String? = null,
    @SerialName("user_a_avatar_key")
    val userAAvatarKey: String? = null,
    @SerialName("user_b_name")
    val userBName: String? = null,
    @SerialName("user_b_avatar_key")
    val userBAvatarKey: String? = null,
    /** 1-based rank in level DESC / intimacy DESC / updated_at ASC order. */
    @SerialName("rank")
    @Serializable(with = FlexibleIntSerializer::class)
    val rank: Int = 0,
    @SerialName("next_level_target")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextLevelTarget: Long = 0L,
)

/** `GET /api/cp/ranking?limit=100` response. */
@Serializable
data class CpRankingResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("ranking")
    val ranking: List<CpRankingRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Feedback
// ---------------------------------------------------------------------------

/**
 * One feedback row (`user_feedback` table). The history SELECT is
 * `id, category, message, device_info, screenshot_key, status,
 * created_at` (no `user_id` — it is the caller's own history); the
 * submit response returns the full inserted row INCLUDING `user_id`.
 * Verified (Worker `feedbackHistory()` / `submitFeedback()`).
 */
@Serializable
data class FeedbackRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("category")
    val category: String = "",
    @SerialName("message")
    val message: String = "",
    @SerialName("device_info")
    val deviceInfo: String = "",
    @SerialName("screenshot_key")
    val screenshotKey: String = "",
    /** `submitted` on insert; the owner panel moves it on. */
    @SerialName("status")
    val status: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** `GET /api/feedback?user_id=` response (newest first, max 100). */
@Serializable
data class FeedbackHistoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("feedback")
    val feedback: List<FeedbackRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/feedback` request. Verified (Dart + Worker). The
 * message must be at least 3 chars (`feedback_too_short`); the
 * category defaults to `General` server-side when blank.
 * `device_info` / `screenshot_key` are omitted when null/blank —
 * Dart sends them only when non-empty.
 */
@Serializable
data class SubmitFeedbackRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("category")
    val category: String,
    @SerialName("message")
    val message: String,
    @SerialName("device_info")
    val deviceInfo: String? = null,
    @SerialName("screenshot_key")
    val screenshotKey: String? = null,
)

/** `POST /api/feedback` response (201). */
@Serializable
data class SubmitFeedbackResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("feedback")
    val feedback: FeedbackRow? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Crash reports
// ---------------------------------------------------------------------------

/** One crash-report row (`crash_reports` table). Verified (Worker). */
@Serializable
data class CrashReportRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("error")
    val error: String = "",
    @SerialName("stack")
    val stack: String = "",
    @SerialName("route")
    val route: String = "",
    @SerialName("device_info")
    val deviceInfo: String = "",
    @SerialName("app_version")
    val appVersion: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * `POST /api/crash-report` request. Verified (Dart
 * `submitCrashReport` + Worker). Dart sends ALL six fields on every
 * call (empty strings included), so all six are REQUIRED here (no
 * defaults): [VybeDJson] omits default-valued fields, and a defaulted
 * empty string would never reach the Worker. The error must be at
 * least 3 chars (`crash_error_too_short`); max 5 reports per user per
 * hour (`crash_rate_limited`).
 */
@Serializable
data class CrashReportRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("error")
    val error: String,
    @SerialName("stack")
    val stack: String,
    @SerialName("route")
    val route: String,
    @SerialName("device_info")
    val deviceInfo: String,
    @SerialName("app_version")
    val appVersion: String,
)

/** `POST /api/crash-report` response (201). */
@Serializable
data class CrashReportResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("crash")
    val crash: CrashReportRow? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/ghost2/problem-report` body (Ghost2, 2026-12-19). */
@Serializable
data class ProblemReportRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("type")
    val type: String,
    @SerialName("route")
    val route: String = "",
    @SerialName("duration_ms")
    val durationMs: Long? = null,
    @SerialName("error_code")
    val errorCode: String = "",
    @SerialName("gift_id")
    val giftId: String = "",
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("message")
    val message: String = "",
    @SerialName("device_info")
    val deviceInfo: String = "",
    @SerialName("app_version")
    val appVersion: String = "",
)

/** `POST /api/ghost2/problem-report` response. */
@Serializable
data class ProblemReportResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Legal consent
// ---------------------------------------------------------------------------

/**
 * `GET /api/legal/consent?version=` and `POST /api/legal/consent`
 * response. GET returns `{ok, accepted}`; POST returns
 * `{ok, accepted: true, version}`. The user is always the SESSION
 * user — no `user_id` is ever sent. A missing version is
 * `version_required` (400) on both. Verified (Worker + Dart
 * `room_screen.dart` legal gate).
 */
@Serializable
data class LegalConsentResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("accepted")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val accepted: Boolean = false,
    @SerialName("version")
    val version: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/legal/consent` request. Verified (Dart + Worker). */
@Serializable
data class AcceptLegalConsentRequest(
    @SerialName("version")
    val version: String,
)

// ---------------------------------------------------------------------------
// H5 signing
// ---------------------------------------------------------------------------

/**
 * `GET /api/h5-sign?key=` response. Verified (Worker + Dart
 * `signH5Page`). `url` is the signed one-time URL (random path,
 * 120 s expiry, tied to the session user); `exp` is the expiry as
 * unix seconds. Errors: `invalid_h5_page` (400 — key not on the
 * Worker allow-list), `asset_auth_not_configured` (503).
 */
@Serializable
data class H5SignResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("url")
    val url: String? = null,
    @SerialName("exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val exp: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Room avatar
// ---------------------------------------------------------------------------

/** `POST /api/rooms/{id}/avatar` request. Verified (Dart + Worker). */
@Serializable
data class SetRoomAvatarRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("avatar_key")
    val avatarKey: String,
)

/**
 * `POST /api/rooms/{id}/avatar` response. The Worker returns
 * `{ok: true, avatar_key}` and broadcasts the change live
 * (`room_updated`) to everyone in the room. Errors: `room_not_found`
 * (404), `room_owner_required` (403), `invalid_avatar_key` (400).
 */
@Serializable
data class SetRoomAvatarResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// File uploads
// ---------------------------------------------------------------------------

/**
 * `PUT /api/files` and `PUT /api/user-files` response (201).
 * The Worker returns `{ok: true, key}` — the stored R2 key, which is
 * the key the client sent in the `x-file-key` header. Verified
 * (Worker + Dart `uploadImage` / `uploadUserFile`, which return the
 * key or null).
 */
@Serializable
data class FileUploadResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("key")
    val key: String? = null,
    @SerialName("error")
    val error: String? = null,
)
