package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Family models (Phase 9, group §2.8).
 *
 * Every shape was recovered from the Worker route handlers
 * (`apps/worker/src/index.js` `/api/family/...` routes +
 * `apps/worker/src/tinni_social.js` `family*()` handlers +
 * `apps/worker/src/family_rules.js` constants) + the Dart call sites
 * (`lib/infra/backend_api.dart` family methods,
 * `lib/screens/family_detail_screen.dart`,
 * `lib/screens/family_members_screen.dart`,
 * `lib/screens/family_wallet_screen.dart`,
 * `lib/screens/mine_social_screens.dart`,
 * `lib/screens/top_families_screen.dart`,
 * `lib/screens/room_screen.dart` family-task timer).
 * Same defensive rules as [Models.kt]: every field has a default,
 * unknown keys are ignored, numbers may arrive as JSON numbers OR
 * numeric strings, booleans as booleans OR 0/1.
 *
 * ## Verified contract facts (Worker, not Dart — Dart has no models)
 * - **Create costs 90,000,000 coins**, free for Wealth Level >= 30 or
 *   VIP Level >= 6; a **logo is mandatory** (`logo_required` without
 *   one); name 2–20 chars, tag 2–10 chars upper-cased; name/tag can
 *   each change only once per 30 days, leader only.
 * - **Roles: leader > manager > admin > member.** Level caps on
 *   appointment (leader never counted): Lv.1 0 managers / 1 admin,
 *   Lv.2 1/3, Lv.5 2/5, Lv.10 3/10, Lv.15 3/12, Lv.20 4/14, Lv.30
 *   5/18, Lv.40 5/21, Lv.50 10/30. Leader auto-transfers after 15
 *   days inactive (longest-joined manager, else admin, else member);
 *   a leader can only leave when alone — then the family is
 *   **disbanded** (`disbanded: true`).
 * - **Join:** approval families take a request (`joined` absent);
 *   open families join directly (`joined: true`). Resolve: leader /
 *   manager / admin may APPROVE, but only leader / manager may
 *   REJECT (`family_permission_required` for an admin reject).
 * - **Check-in:** +405,000 family EXP + 8,100 coins, once a day.
 *   Tasks: stay in a family room 20 min -> +1,215,000 EXP + 8,100
 *   coins; mic on 10 min -> +2,025,000 EXP + 8,100 coins; reported
 *   1 minute at a time from the room (`stay` / `mic` kinds).
 * - **Wheel:** one spin per user per day; the family's draws per day
 *   depend on its monthly rank (Iron III 5 draws, +1 per rank, up to
 *   Diamond I 22); prizes scale with family level (x3 Lv.1–9, x4.5
 *   Lv.10–19, x6 Lv.20–29, x7.5 Lv.30–39, x9 Lv.40–49, x12 Lv.50);
 *   every spin wins coins.
 * - **Weekly:** week runs Monday 00:00 – Sunday 23:59 UTC+3; tiers
 *   148,500,000 / 315,000,000 / 765,000,000 weekly gift coins;
 *   top-15 rewards need > 7,200,000 weekly gifts each.
 * - **Monthly ranking kinds:** `charm` (gifts received) / `wealth`
 *   (gifts given) / `active` (minutes in the family room); settles
 *   on the 1st — top-10 families get vault coins.
 * - **Vault:** the balance comes only with `familyDetail` (members
 *   only — `null` for outsiders); `/vault` is the reward history
 *   (level-up + monthly top-10) only.
 * - **`level` is TWO shapes** (Worker inconsistency, confirmed by
 *   `top_families_screen.dart` `familyLevelOf`): the LIST rows carry
 *   `level` as an OBJECT `{level, next_exp}` ([FamilyLevelInfo]),
 *   while `familyState` / `familyDetail` SPREAD it, so there `level`
 *   is a plain int and `next_exp` is a sibling field (`null` at
 *   Lv.50). Both are modelled exactly as the Worker sends them.
 *
 * ## Idempotency quirk (honest, not hidden)
 * The three money-moving POSTs in this group — `createFamily`
 * (90M-coin cost), `sendFamilyCoins` (transfer) and
 * `familyLuckyWheelSpin` (credits the win) — are sent a fresh
 * `idempotency_key` per attempt (Phase 9 §1 rule), BUT the Worker
 * currently reads NO key on any of these routes, so the key is
 * forward-compat only: a retry today re-executes (create ->
 * `already_in_family`; send -> a SECOND transfer; spin ->
 * `already_spun`, so no double win). Dart sends no key on these
 * routes either. If the Worker ever adds dedup here, the client
 * already sends the key and retries must reuse the same one.
 *
 * ## What is NOT here (verified, not missing)
 * - **No vault contribute / withdraw endpoint exists.** The family
 *   vault only ever RECEIVES coins from the server (level-up rewards
 *   + monthly top-10 settlement); members move coins between each
 *   other with `/api/family/wallet/send`, and the balance is read
 *   from `familyDetail`. There is nothing to port for vault writes.
 * - **No family disband endpoint exists.** Disbanding is the
 *   leader-leaving-alone path of `/api/family/leave`.
 * - **No manager-appointment call site in Dart.** The Flutter app
 *   only ever toggles admin (`admin: true/false`); the Worker route
 *   also accepts `body.role` (`manager`/`admin`/`member`, wins over
 *   `admin`), so [BackendApi.setFamilyRole] ports that Worker field
 *   for manager appointment — Dart parity is [BackendApi.setFamilyAdmin].
 */

// ---------------------------------------------------------------------------
// Shared family shapes
// ---------------------------------------------------------------------------

/**
 * A family level as the LIST rows (and `familyTransferCoins`) send
 * it: an OBJECT `{level, next_exp}`. `next_exp` is null at Lv.50.
 * See the file header — `familyState` / `familyDetail` spread this
 * instead, so there `level` is a plain int.
 */
@Serializable
data class FamilyLevelInfo(
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 1,
    @SerialName("next_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextExp: Long? = null,
)

/** One level-band object (`familyDetail.family.level_band`): `{min, max, colour}`. */
@Serializable
data class FamilyLevelBand(
    @SerialName("min")
    @Serializable(with = FlexibleIntSerializer::class)
    val min: Int = 1,
    @SerialName("max")
    @Serializable(with = FlexibleIntSerializer::class)
    val max: Int = 5,
    /** British spelling, as the Worker sends it (`teal`, `gold`, `pink-gold`, …). */
    @SerialName("colour")
    val colour: String = "",
)

/**
 * One family member row — the same SELECT in `familyState` and in
 * `familyDetail` (role order leader > manager > admin > member,
 * then `joined_at`). `received_coins` is the member's lifetime
 * family-wallet receipts; `last_seen_at` is 0 when never seen.
 */
@Serializable
data class FamilyMemberRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("role")
    val role: String = "member",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("joined_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val joinedAt: Long = 0L,
    @SerialName("received_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val receivedCoins: Long = 0L,
    @SerialName("last_seen_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val lastSeenAt: Long = 0L,
)

/** One pending join request (leader / manager / admin only). */
@Serializable
data class FamilyJoinRequestRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * One monthly-ranking row — also the shape of each `top_members`
 * entry (`charm` / `wealth` / `active` top member of the HOME tab).
 * `value` is the ranked column for the requested kind
 * (`received_exp` / `given_exp` / `active_minutes`).
 */
@Serializable
data class FamilyMonthlyRankingRow(
    @SerialName("rank")
    @Serializable(with = FlexibleIntSerializer::class)
    val rank: Int = 0,
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("role")
    val role: String = "member",
    @SerialName("given_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val givenExp: Long = 0L,
    @SerialName("received_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val receivedExp: Long = 0L,
    @SerialName("active_minutes")
    @Serializable(with = FlexibleLongSerializer::class)
    val activeMinutes: Long = 0L,
    @SerialName("value")
    @Serializable(with = FlexibleLongSerializer::class)
    val value: Long = 0L,
)

/** The family's room (`familyDetail.room`): the leader's voice room, or null. */
@Serializable
data class FamilyRoomSummary(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("seat_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatCount: Int = 0,
    @SerialName("live_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val liveCount: Int = 0,
    @SerialName("family_live_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val familyLiveCount: Int = 0,
)

/**
 * Wheel state (`familyDetail.wheel`): draws left today, whether the
 * viewer already spun, top prize and the 8 segment values — all
 * scaled to the family's level. `spins_left` is 1 when the viewer
 * has not spun yet, else 0.
 */
@Serializable
data class FamilyWheelState(
    @SerialName("draws_total")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawsTotal: Int = 0,
    @SerialName("draws_used")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawsUsed: Int = 0,
    @SerialName("draws_left")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawsLeft: Int = 0,
    @SerialName("has_spun")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val hasSpun: Boolean = false,
    @SerialName("spins_left")
    @Serializable(with = FlexibleIntSerializer::class)
    val spinsLeft: Int = 0,
    @SerialName("top_prize")
    @Serializable(with = FlexibleLongSerializer::class)
    val topPrize: Long = 0L,
    /** The 8 segment coin values (level-scaled), not weights. */
    @SerialName("segments")
    val segments: List<Long> = emptyList(),
)

// ---------------------------------------------------------------------------
// Family list + my family state
// ---------------------------------------------------------------------------

/**
 * One row of `GET /api/family/list` — the full `families` row plus
 * the leader's name/avatar/country, `member_count`, `level` as an
 * OBJECT ([FamilyLevelInfo]) and the level's `member_limit`.
 * Ordered by experience desc, member count desc, created asc.
 */
@Serializable
data class FamilyListRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("tag")
    val tag: String = "",
    @SerialName("notice")
    val notice: String = "",
    @SerialName("leader_user_id")
    val leaderUserId: String = "",
    @SerialName("experience")
    @Serializable(with = FlexibleLongSerializer::class)
    val experience: Long = 0L,
    @SerialName("wallet_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletCoins: Long = 0L,
    @SerialName("logo_key")
    val logoKey: String = "",
    @SerialName("approval_required")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val approvalRequired: Boolean = true,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    @SerialName("leader_name")
    val leaderName: String = "",
    @SerialName("leader_avatar_key")
    val leaderAvatarKey: String = "",
    @SerialName("leader_country_code")
    val leaderCountryCode: String = "",
    @SerialName("member_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val memberCount: Int = 0,
    /** OBJECT `{level, next_exp}` here — not a plain int (see header). */
    @SerialName("level")
    val level: FamilyLevelInfo = FamilyLevelInfo(),
    /** "44/45" style limit — grows with the family level (Lv.1 60 … Lv.50 495). */
    @SerialName("member_limit")
    @Serializable(with = FlexibleIntSerializer::class)
    val memberLimit: Int = 60,
)

/** `GET /api/family/list?limit=100(&country=)` response. */
@Serializable
data class FamilyListResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("families")
    val families: List<FamilyListRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * The `family` object of `GET /api/family` (my family state).
 * `level` is a PLAIN INT here (the level object is spread) and
 * `next_exp` is a sibling field. `my_role` is the caller's role
 * (`leader` / `manager` / `admin` / `member`).
 */
@Serializable
data class FamilyStateFamily(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("tag")
    val tag: String = "",
    @SerialName("notice")
    val notice: String = "",
    @SerialName("leader_user_id")
    val leaderUserId: String = "",
    @SerialName("experience")
    @Serializable(with = FlexibleLongSerializer::class)
    val experience: Long = 0L,
    @SerialName("wallet_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletCoins: Long = 0L,
    @SerialName("logo_key")
    val logoKey: String = "",
    @SerialName("approval_required")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val approvalRequired: Boolean = true,
    @SerialName("name_changed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val nameChangedAt: Long = 0L,
    @SerialName("tag_changed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val tagChangedAt: Long = 0L,
    @SerialName("my_role")
    val myRole: String = "",
    /** Plain int here (spread) — null at Lv.50 is `next_exp`, not this. */
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 1,
    @SerialName("next_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextExp: Long? = null,
)

/**
 * `GET /api/family?user_id=` response. When the user is in no
 * family, `family` is null and `available_families` carries the top
 * 100 families (same rows as [FamilyListResponse]).
 */
@Serializable
data class FamilyStateResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("family")
    val family: FamilyStateFamily? = null,
    @SerialName("members")
    val members: List<FamilyMemberRow> = emptyList(),
    @SerialName("join_requests")
    val joinRequests: List<FamilyJoinRequestRow> = emptyList(),
    @SerialName("available_families")
    val availableFamilies: List<FamilyListRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Create / update / join / roles / leave / notice
// ---------------------------------------------------------------------------

/**
 * `POST /api/family/create` request. Verified (Dart + Worker).
 * `approval_required` is REQUIRED (no default): [VybeDJson] omits
 * default-valued fields, and Dart always sends it. `logo_key` is
 * omitted when null/blank — but the Worker then throws
 * `logo_required`: a family cannot be created without a logo.
 * Money call: 90,000,000 coins (free for Wealth >= 30 / VIP >= 6).
 * `idempotency_key` is sent forward-compat — the Worker reads no key
 * on this route today (see the file header).
 */
@Serializable
data class CreateFamilyRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("name")
    val name: String,
    @SerialName("tag")
    val tag: String,
    @SerialName("approval_required")
    val approvalRequired: Boolean,
    @SerialName("logo_key")
    val logoKey: String? = null,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/family/create` response (201). `price_coins` is 0 when
 * the creation was free (`free: true`).
 * Errors: `already_in_family`, `invalid_family_name_or_tag`,
 * `content_blocked`, `family_name_or_tag_in_use`, `logo_required`,
 * `insufficient_coins`, `user_not_found`.
 */
@Serializable
data class CreateFamilyResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("family_id")
    val familyId: String? = null,
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0L,
    @SerialName("free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val free: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/family/join-request` request. Verified (Dart + Worker).
 */
@Serializable
data class FamilyJoinRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("family_id")
    val familyId: String,
)

/**
 * `POST /api/family/join-request` response. `joined` is true only
 * for a DIRECT join (open family); an approval family returns
 * `{ok: true}` with `joined` absent/false — the Dart client returns
 * both flags for exactly this reason.
 * Errors: `already_in_family`, `family_not_found`, `family_full`.
 */
@Serializable
data class FamilyJoinRequestResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("joined")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val joined: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/join-request/resolve` request. Verified (Dart + Worker). */
@Serializable
data class ResolveFamilyJoinRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    /** `approve` is REQUIRED: the Worker reads `body.approve === true`. */
    @SerialName("approve")
    val approve: Boolean,
)

/**
 * `POST /api/family/join-request/resolve` response.
 * Errors: `family_admin_required` (not leader/manager/admin),
 * `family_permission_required` (admin rejecting),
 * `family_join_request_not_found`, `already_in_family`, `family_full`.
 */
@Serializable
data class FamilyJoinResolveResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("approved")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val approved: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/family/admin` request, Dart parity: the Flutter app
 * only ever toggles admin. `admin` is REQUIRED (no default) — the
 * Worker reads `body.admin === true` when no `role` is sent.
 */
@Serializable
data class SetFamilyAdminRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("admin")
    val admin: Boolean,
)

/**
 * `POST /api/family/admin` request, Worker `role` form: `role`
 * (`manager` / `admin` / `member`) wins over `admin` when present.
 * No Dart call site sends this — it is the only way to appoint a
 * manager. `role` is REQUIRED; anything else throws
 * `invalid_family_role` on the Worker.
 */
@Serializable
data class SetFamilyRoleRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("role")
    val role: String,
)

/**
 * `POST /api/family/admin` response: `{ok, role}` — the target's
 * role AFTER the change.
 * Errors: `invalid_family_member` (not same family / target is the
 * leader / self), `family_permission_required` (manager touching a
 * manager or appointing one; admin/member setting any role),
 * `invalid_family_role`, `family_manager_limit` / `family_admin_limit`.
 */
@Serializable
data class FamilySetRoleResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("role")
    val role: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/member/remove` request. Verified (Dart + Worker). */
@Serializable
data class RemoveFamilyMemberRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
)

/** `POST /api/family/leave` request. Verified (Dart + Worker). */
@Serializable
data class LeaveFamilyRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/family/leave` response. `disbanded` is true only when
 * the LEADER left alone — the whole family was deleted. A leader
 * with other members left gets `family_leader_cannot_leave`; a
 * non-member leaving returns plain `{ok: true}`. Leaving / being
 * removed clears the user's personal family EXP.
 * Errors: `family_leader_cannot_leave`.
 */
@Serializable
data class FamilyLeaveResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("disbanded")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val disbanded: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/family/update` request. Verified (Dart + Worker):
 * only the fields being changed are sent. At least one of `name` /
 * `tag` must be present or the Worker throws `nothing_to_update`;
 * each changes at most once per 30 days, leader only.
 */
@Serializable
data class UpdateFamilyNameTagRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("name")
    val name: String? = null,
    @SerialName("tag")
    val tag: String? = null,
)

/**
 * `POST /api/family/update` response: the family's name/tag after
 * the change, with the change timestamps.
 * Errors: `not_in_family`, `family_leader_required`,
 * `invalid_family_name_or_tag`, `content_blocked`,
 * `family_name_change_too_soon` / `family_tag_change_too_soon`,
 * `family_name_or_tag_in_use`, `nothing_to_update`.
 */
@Serializable
data class UpdateFamilyNameTagResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("name")
    val name: String = "",
    @SerialName("tag")
    val tag: String = "",
    @SerialName("name_changed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val nameChangedAt: Long = 0L,
    @SerialName("tag_changed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val tagChangedAt: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/notice` request. Verified (Dart + Worker). */
@Serializable
data class UpdateFamilyNoticeRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("notice")
    val notice: String,
)

/**
 * `POST /api/family/notice` response: `{ok, notice}` — the saved
 * notice (max 300 chars). Leader / manager / admin only.
 * Errors: `family_admin_required`.
 */
@Serializable
data class FamilyNoticeResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("notice")
    val notice: String = "",
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Family wallet (member-to-member coins) + vault history
// ---------------------------------------------------------------------------

/**
 * `POST /api/family/wallet/send` request. Verified (Dart + Worker):
 * the sender is the SESSION user (no `user_id` in the body — the
 * route verifies the session, not a body field). Money call:
 * `idempotency_key` is sent forward-compat — the Worker reads no key
 * on this route today (see the file header); a retry moves the coins
 * a second time. The transfer also adds 1:1 family EXP to the
 * sender's family. Returns 201.
 */
@Serializable
data class SendFamilyCoinsRequest(
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("coins")
    val coins: Long,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/family/wallet/send` response (201).
 * `family_level` is the OBJECT `{level, next_exp}`.
 * Errors: `invalid_coin_amount`, `invalid_family_member`
 * (self-send), `family_member_required` (not same family),
 * `insufficient_coins` (HTTP 409).
 */
@Serializable
data class SendFamilyCoinsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("transfer_id")
    val transferId: String? = null,
    @SerialName("receiver_user_id")
    val receiverUserId: String? = null,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long = 0L,
    @SerialName("family_experience")
    @Serializable(with = FlexibleLongSerializer::class)
    val familyExperience: Long = 0L,
    @SerialName("family_level")
    val familyLevel: FamilyLevelInfo? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * One `family_wallet_transfers` row: sender/receiver names, avatar
 * keys and public IDs are joined in by the Worker.
 */
@Serializable
data class FamilyWalletTransferRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("sender_user_id")
    val senderUserId: String = "",
    @SerialName("receiver_user_id")
    val receiverUserId: String = "",
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("sender_name")
    val senderName: String = "",
    @SerialName("sender_avatar_key")
    val senderAvatarKey: String = "",
    @SerialName("sender_public_id")
    val senderPublicId: String = "",
    @SerialName("receiver_name")
    val receiverName: String = "",
    @SerialName("receiver_avatar_key")
    val receiverAvatarKey: String = "",
    @SerialName("receiver_public_id")
    val receiverPublicId: String = "",
)

/**
 * `GET /api/family/wallet/transfers?limit=` response. The user is the
 * session user (no `user_id` param); non-members get an empty list.
 */
@Serializable
data class FamilyWalletTransfersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("transfers")
    val transfers: List<FamilyWalletTransferRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One `family_vault_history` row. `kind` is `level_up` (detail
 * `Reached Lv.<n>`) or `monthly_rank` (detail `Monthly rank No.<n>
 * (<month>)`); `coins` is what the vault received.
 */
@Serializable
data class FamilyVaultHistoryRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("detail")
    val detail: String = "",
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * `GET /api/family/vault?family_id=&limit=` response — the reward
 * history only. The vault BALANCE is not here; it comes with
 * `familyDetail` (members only).
 */
@Serializable
data class FamilyVaultResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("history")
    val history: List<FamilyVaultHistoryRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Check-in + daily tasks
// ---------------------------------------------------------------------------

/** `POST /api/family/check-in` request. Verified (Dart + Worker). */
@Serializable
data class FamilyCheckInRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/family/check-in` response. A fresh check-in awards
 * +405,000 family EXP + 8,100 coins; a same-day repeat returns
 * `already_checked_in: true` with the original `exp_awarded` and no
 * `coins_awarded`. Errors: `join_family_first`.
 */
@Serializable
data class FamilyCheckInResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("already_checked_in")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val alreadyCheckedIn: Boolean = false,
    @SerialName("exp_awarded")
    @Serializable(with = FlexibleLongSerializer::class)
    val expAwarded: Long = 0L,
    @SerialName("coins_awarded")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsAwarded: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** One daily task's status for today (`stay` / `mic`). */
@Serializable
data class FamilyTaskStatusRow(
    @SerialName("minutes")
    @Serializable(with = FlexibleIntSerializer::class)
    val minutes: Int = 0,
    @SerialName("awarded")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val awarded: Boolean = false,
)

/**
 * `GET /api/family/tasks` response: today's sign-in + stay/mic
 * progress for the session user. Errors: `not_in_family`.
 */
@Serializable
data class FamilyTasksResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("signed_in")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val signedIn: Boolean = false,
    @SerialName("sign_in_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val signInExp: Long = 0L,
    @SerialName("stay")
    val stay: FamilyTaskStatusRow = FamilyTaskStatusRow(),
    @SerialName("mic")
    val mic: FamilyTaskStatusRow = FamilyTaskStatusRow(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/family/task/progress` request. Verified (Dart + Worker):
 * the room reports 1 minute at a time. `kind` is `stay` or `mic` —
 * the Worker normalises anything else to `stay`.
 */
@Serializable
data class FamilyTaskProgressRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("kind")
    val kind: String,
    @SerialName("minutes")
    val minutes: Int,
)

/**
 * `POST /api/family/task/progress` response. `threshold` is 20 for
 * `stay`, 10 for `mic`; reaching it awards once (stay +1,215,000
 * EXP + 8,100 coins; mic +2,025,000 EXP + 8,100 coins).
 * Errors: `invalid_minutes`, `not_in_family`, `not_in_family_room`
 * (not inside a room whose owner is a family member).
 */
@Serializable
data class FamilyTaskProgressResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("kind")
    val kind: String = "",
    @SerialName("minutes")
    @Serializable(with = FlexibleIntSerializer::class)
    val minutes: Int = 0,
    @SerialName("threshold")
    @Serializable(with = FlexibleIntSerializer::class)
    val threshold: Int = 0,
    @SerialName("awarded")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val awarded: Boolean = false,
    @SerialName("awarded_now")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val awardedNow: Boolean = false,
    @SerialName("exp_awarded")
    @Serializable(with = FlexibleLongSerializer::class)
    val expAwarded: Long = 0L,
    @SerialName("coins_awarded")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsAwarded: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Family detail + monthly ranking
// ---------------------------------------------------------------------------

/**
 * The `family` object of `GET /api/family/detail` (HOME tab).
 * `level` is a PLAIN INT here (spread); `wallet_coins` is null for
 * non-members; `my_role` is null for non-members; `rank` is the
 * monthly-EXP rank name (`Iron III` … `Diamond I`).
 */
@Serializable
data class FamilyDetailFamily(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("tag")
    val tag: String = "",
    @SerialName("notice")
    val notice: String = "",
    @SerialName("leader_user_id")
    val leaderUserId: String = "",
    @SerialName("leader_name")
    val leaderName: String = "",
    @SerialName("leader_avatar_key")
    val leaderAvatarKey: String = "",
    @SerialName("experience")
    @Serializable(with = FlexibleLongSerializer::class)
    val experience: Long = 0L,
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 1,
    @SerialName("next_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextExp: Long? = null,
    @SerialName("level_band")
    val levelBand: FamilyLevelBand? = null,
    @SerialName("monthly_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val monthlyExp: Long = 0L,
    @SerialName("rank")
    val rank: String = "",
    @SerialName("rank_progress")
    @Serializable(with = FlexibleLongSerializer::class)
    val rankProgress: Long = 0L,
    @SerialName("rank_need")
    @Serializable(with = FlexibleLongSerializer::class)
    val rankNeed: Long = 0L,
    @SerialName("rank_next")
    val rankNext: String? = null,
    /** Null for non-members — never read as 0. */
    @SerialName("wallet_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletCoins: Long? = null,
    @SerialName("logo_key")
    val logoKey: String = "",
    @SerialName("approval_required")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val approvalRequired: Boolean = true,
    @SerialName("member_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val memberCount: Int = 0,
    @SerialName("check_ins_today")
    @Serializable(with = FlexibleIntSerializer::class)
    val checkInsToday: Int = 0,
    @SerialName("my_contributed_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val myContributedExp: Long = 0L,
    @SerialName("is_member")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isMember: Boolean = false,
    /** Null for non-members. */
    @SerialName("my_role")
    val myRole: String? = null,
)

/** `top_members` of `familyDetail`: the #1 of each monthly star, or null. */
@Serializable
data class FamilyTopMembers(
    @SerialName("charm")
    val charm: FamilyMonthlyRankingRow? = null,
    @SerialName("wealth")
    val wealth: FamilyMonthlyRankingRow? = null,
    @SerialName("active")
    val active: FamilyMonthlyRankingRow? = null,
)

/**
 * `GET /api/family/detail?family_id=` response (HOME tab): header,
 * EXP card, rank, announcement, top members, member list, family
 * room, wheel state. `join_requests` is non-empty only for the
 * leader / managers / admins of this family.
 */
@Serializable
data class FamilyDetailResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("family")
    val family: FamilyDetailFamily? = null,
    @SerialName("top_members")
    val topMembers: FamilyTopMembers = FamilyTopMembers(),
    @SerialName("members")
    val members: List<FamilyMemberRow> = emptyList(),
    @SerialName("join_requests")
    val joinRequests: List<FamilyJoinRequestRow> = emptyList(),
    @SerialName("room")
    val room: FamilyRoomSummary? = null,
    @SerialName("wheel")
    val wheel: FamilyWheelState? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `GET /api/family/monthly-ranking?family_id=&kind=` response.
 * `kind` is normalised by the Worker to `charm` / `wealth` /
 * `active` (anything else becomes `charm`); `month_key` is
 * `YYYY-MM`. Errors: `family_not_found`.
 */
@Serializable
data class FamilyMonthlyRankingResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("kind")
    val kind: String = "",
    @SerialName("month_key")
    val monthKey: String = "",
    @SerialName("members")
    val members: List<FamilyMonthlyRankingRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Trends feed
// ---------------------------------------------------------------------------

/**
 * One Trends post. `liked_by_me` is whether the SESSION user liked
 * it; `like_count` / `comment_count` are live counts.
 */
@Serializable
data class FamilyTrendPostRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("like_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val likeCount: Int = 0,
    @SerialName("comment_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val commentCount: Int = 0,
    @SerialName("liked_by_me")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val likedByMe: Boolean = false,
)

/** `GET /api/family/trends?family_id=&limit=` response. */
@Serializable
data class FamilyTrendsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("posts")
    val posts: List<FamilyTrendPostRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/trends/post` request (members only, max 500 chars). */
@Serializable
data class CreateFamilyTrendPostRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("text")
    val text: String,
)

/**
 * `POST /api/family/trends/post` response (201). The post is also
 * the family's auto "I was born!" post on create / join.
 * Errors: `not_in_family`, `invalid_post_text`, `content_blocked`.
 */
@Serializable
data class CreateFamilyTrendPostResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("post_id")
    val postId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/trends/like` request. Verified (Dart + Worker). */
@Serializable
data class LikeFamilyTrendPostRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("post_id")
    val postId: String,
)

/**
 * `POST /api/family/trends/like` response — a TOGGLE: liking an
 * already-liked post unlikes it (`liked: false`).
 * Errors: `family_post_not_found`, `not_in_family`.
 */
@Serializable
data class LikeFamilyTrendPostResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("liked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val liked: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/family/trends/comment` request (max 500 chars). */
@Serializable
data class CommentFamilyTrendPostRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("post_id")
    val postId: String,
    @SerialName("text")
    val text: String,
)

/**
 * `POST /api/family/trends/comment` response (201).
 * Errors: `family_post_not_found`, `not_in_family`,
 * `invalid_post_text`, `content_blocked`.
 */
@Serializable
data class CommentFamilyTrendPostResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("comment_id")
    val commentId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One Trends comment (oldest first, max 100). */
@Serializable
data class FamilyTrendCommentRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** `GET /api/family/trends/comments?post_id=` response. */
@Serializable
data class FamilyTrendCommentsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("comments")
    val comments: List<FamilyTrendCommentRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Weekly rewards
// ---------------------------------------------------------------------------

/** One weekly tier: `{threshold, leader_coins, reached}`. */
@Serializable
data class FamilyWeeklyTierRow(
    @SerialName("threshold")
    @Serializable(with = FlexibleLongSerializer::class)
    val threshold: Long = 0L,
    @SerialName("leader_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val leaderCoins: Long = 0L,
    @SerialName("reached")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val reached: Boolean = false,
)

/** One member's weekly gifting, ranked (this / last period). */
@Serializable
data class FamilyWeeklyRankingRow(
    @SerialName("rank")
    @Serializable(with = FlexibleIntSerializer::class)
    val rank: Int = 0,
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("role")
    val role: String = "member",
    @SerialName("weekly_gifts")
    @Serializable(with = FlexibleLongSerializer::class)
    val weeklyGifts: Long = 0L,
)

/** One week's totals + member ranking. */
@Serializable
data class FamilyWeeklyPeriod(
    @SerialName("total")
    @Serializable(with = FlexibleLongSerializer::class)
    val total: Long = 0L,
    @SerialName("ranking")
    val ranking: List<FamilyWeeklyRankingRow> = emptyList(),
)

/** One settled weekly reward row (last week): `kind` is `leader` / `top` / `leader_items` / `member_items` / `top_items`. */
@Serializable
data class FamilyWeeklySettledRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("rank_value")
    @Serializable(with = FlexibleIntSerializer::class)
    val rankValue: Int = 0,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("detail")
    val detail: String = "",
)

/**
 * `GET /api/family/weekly?family_id=` response. `tier_index` is -1
 * when no tier is reached yet; `next_tier_threshold` is null when
 * the top tier is reached; `my_rank` is 0 when the viewer is not
 * ranked; `last_settled` is last week's settled rewards.
 * Errors: `family_not_found`.
 */
@Serializable
data class FamilyWeeklyResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("family_id")
    val familyId: String = "",
    @SerialName("family_name")
    val familyName: String = "",
    @SerialName("week_key")
    val weekKey: String = "",
    @SerialName("week_ends_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val weekEndsAt: Long = 0L,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("total")
    @Serializable(with = FlexibleLongSerializer::class)
    val total: Long = 0L,
    @SerialName("tier_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val tierIndex: Int = -1,
    @SerialName("tiers")
    val tiers: List<FamilyWeeklyTierRow> = emptyList(),
    @SerialName("next_tier_threshold")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextTierThreshold: Long? = null,
    @SerialName("eligibility_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val eligibilityCoins: Long = 7200000L,
    @SerialName("this_period")
    val thisPeriod: FamilyWeeklyPeriod = FamilyWeeklyPeriod(),
    @SerialName("last_period")
    val lastPeriod: FamilyWeeklyPeriod = FamilyWeeklyPeriod(),
    @SerialName("last_period_week_key")
    val lastPeriodWeekKey: String = "",
    @SerialName("my_rank")
    @Serializable(with = FlexibleIntSerializer::class)
    val myRank: Int = 0,
    @SerialName("my_weekly_gifts")
    @Serializable(with = FlexibleLongSerializer::class)
    val myWeeklyGifts: Long = 0L,
    @SerialName("last_settled")
    val lastSettled: List<FamilyWeeklySettledRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Lucky wheel
// ---------------------------------------------------------------------------

/** `POST /api/family/lucky-wheel/spin` request. Verified (Dart + Worker). */
@Serializable
data class FamilyLuckyWheelSpinRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("family_id")
    val familyId: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/family/lucky-wheel/spin` response. `coins` is the won
 * amount (every spin wins); `segments` is the 8 level-scaled prize
 * values the wheel shows. `draws_left` counts the FAMILY's draws
 * left today, not the caller's — the caller gets one spin a day.
 * Money call: `idempotency_key` is sent forward-compat — the Worker
 * reads no key on this route today (see the file header); a retry
 * returns `already_spun` instead of a second win.
 * Errors: `join_family_first`, `family_not_found`, `already_spun`,
 * `no_draws_left`.
 */
@Serializable
data class FamilyLuckyWheelSpinResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("draws_left")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawsLeft: Int = 0,
    @SerialName("draws_total")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawsTotal: Int = 0,
    @SerialName("top_prize")
    @Serializable(with = FlexibleLongSerializer::class)
    val topPrize: Long = 0L,
    @SerialName("segments")
    val segments: List<Long> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One of today's lucky-draw records (the wheel win banner feed). */
@Serializable
data class FamilyLuckyDrawRecordRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * `GET /api/family/lucky-draw-records?family_id=&limit=` response —
 * today's records only (since UTC midnight).
 * Errors: `family_not_found`.
 */
@Serializable
data class FamilyLuckyDrawRecordsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("records")
    val records: List<FamilyLuckyDrawRecordRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)
