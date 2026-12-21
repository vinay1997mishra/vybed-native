package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Rooms models — Phase 9, group §2.3 core (AUDIT §2.3).
 *
 * Every shape was verified against the Worker handlers + the Dart call
 * sites (see the per-model notes). Same defensive rules as `Models.kt`:
 * every field has a default, unknown keys are ignored, numbers/booleans
 * may arrive as strings/0-1.
 *
 * Request-model rule (learned in PR #28): a default-valued request
 * field is dropped by the encoder, so request models use REQUIRED
 * fields (interface defaults pass the values explicitly) or NULLABLE
 * fields (nulls are omitted — the Dart conditional-inclusion parity).
 */

// ---------------------------------------------------------------------------
// Join / leave / seat / members admin
// ---------------------------------------------------------------------------

/** `POST /api/rooms/:id/join` request (`password` only when set). */
@Serializable
data class JoinRoomRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("display_name")
    val displayName: String,
    @SerialName("password")
    val password: String? = null,
)

/** `POST /api/rooms/:id/lock` request — automatic 4-digit password room. */
@Serializable
data class RoomLockRequest(
    @SerialName("locked")
    val locked: Boolean,
)

/** `POST /api/rooms/:id/lock/check` request (password only when given). */
@Serializable
data class RoomLockCheckRequest(
    @SerialName("password")
    val password: String? = null,
)

/** Room lock reply — password sirf room owner ko aata hai, dusre ko null. */
@Serializable
data class RoomLockResponse(
    @SerialName("ok")
    val ok: Boolean = false,
    @SerialName("error")
    val error: String? = null,
    @SerialName("locked")
    val locked: Boolean = false,
    @SerialName("password")
    val password: String? = null,
)

/** `POST /api/rooms/:id/leave` request. */
@Serializable
data class LeaveRoomRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/rooms/:id/delete` request. NOTE — the Worker handler
 * (2026-11-20 rule, still live) returns 403
 * `room_delete_owner_panel_only` for app deletes: only the platform
 * owner deletes rooms, from the owner panel. The native Room Owner
 * Panel (PR #23, Mr. Wrong 2026-12-08: the ROOM owner deletes their
 * OWN room) deletes locally today; this method is the server sync for
 * when the backend rule follows the new order — until then the server
 * answers 403 and the client reports `ok == false`.
 */
@Serializable
data class DeleteRoomRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * Seat actions on the GCloud backend (native-api): the actor is the
 * session user, so bodies carry NO `user_id` — the old Worker route
 * `POST /api/rooms/:id/seat` does not exist on native-api and every
 * seat sync failed with 404 `not_found` ("Something went wrong"),
 * the optimistic seat was reverted and gift recipients never formed.
 * Routes: `seats/take`, `seats/leave`, `seats/mute`, `seats/lock`,
 * `seats/unlock`, `seats/request`, `seats/resolve`, `seats/invite`,
 * `seats/accept-invite`, `seats/chat-ban`.
 */
@Serializable
data class TakeSeatRequest(
    @SerialName("seat_index")
    val seatIndex: Int,
)

/** `POST /api/rooms/:id/seats/mute` request. */
@Serializable
data class SeatMuteRequest(
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("muted")
    val muted: Boolean,
)

/** `POST /api/rooms/:id/seats/invite` request. */
@Serializable
data class SeatInviteRequest(
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("seat_index")
    val seatIndex: Int,
)

/** `POST /api/rooms/:id/seats/chat-ban` request. */
@Serializable
data class SeatChatBanRequest(
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("banned")
    val banned: Boolean,
)

/** `POST /api/rooms/:id/members` — set/remove admin. */
@Serializable
data class RoomMemberAdminRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("action")
    val action: String,
)

/** `POST /api/rooms/:id/members` — remove / ban a member. */
@Serializable
data class RemoveRoomMemberRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("ban")
    val ban: Boolean,
)

// ---------------------------------------------------------------------------
// Seat controls — GET /api/rooms/:id/controls, POST .../controls
// ---------------------------------------------------------------------------

/** One `room_seat_controls` row: `seat_index, locked, room_muted`. */
@Serializable
data class SeatControlRow(
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int = 0,
    @SerialName("locked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val locked: Boolean = false,
    @SerialName("room_muted")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val roomMuted: Boolean = false,
)

/** One pending seat request: `user_id, seat_index, created_at, display_name, avatar_key`. */
@Serializable
data class SeatRequestRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int = 0,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
)

/** A pending seat invite: `seat_index, invited_by, created_at, invited_by_name`. */
@Serializable
data class SeatInviteRow(
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int = 0,
    @SerialName("invited_by")
    val invitedBy: String = "",
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("invited_by_name")
    val invitedByName: String? = null,
)

/**
 * `GET /api/rooms/:id/controls` response (`loadRoomControlsState`):
 * `{ok, mic_mode, public_screen_enabled, seat_controls,
 * seat_requests, chat_banned, seat_invite}`.
 */
@Serializable
data class RoomControlsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("mic_mode")
    val micMode: String = "free",
    @SerialName("public_screen_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val publicScreenEnabled: Boolean = true,
    @SerialName("seat_controls")
    val seatControls: List<SeatControlRow> = emptyList(),
    @SerialName("seat_requests")
    val seatRequests: List<SeatRequestRow> = emptyList(),
    @SerialName("chat_banned")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val chatBanned: Boolean = false,
    @SerialName("seat_invite")
    val seatInvite: SeatInviteRow? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/controls` request (optional fields sent only when set). */
@Serializable
data class SetRoomControlRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("action")
    val action: String,
    @SerialName("seat_index")
    val seatIndex: Int? = null,
    @SerialName("target_user_id")
    val targetUserId: String? = null,
    @SerialName("enabled")
    val enabled: Boolean? = null,
    @SerialName("locked")
    val locked: Boolean? = null,
    @SerialName("muted")
    val muted: Boolean? = null,
    @SerialName("banned")
    val banned: Boolean? = null,
    @SerialName("accepted")
    val accepted: Boolean? = null,
    @SerialName("mic_mode")
    val micMode: String? = null,
    @SerialName("vip_only")
    val vipOnly: Int? = null,
)

/**
 * `POST /api/rooms/:id/controls` response: `{ok}` plus the
 * action-specific field (`mic_mode` / `public_screen_enabled` /
 * `vip_only`, depending on the action).
 */
@Serializable
data class RoomControlResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("mic_mode")
    val micMode: String? = null,
    @SerialName("public_screen_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val publicScreenEnabled: Boolean? = null,
    @SerialName("vip_only")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipOnly: Int? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/seats/resolve` request. */
@Serializable
data class ResolveRoomSeatRequestRequest(
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("approved")
    val approved: Boolean,
)

// ---------------------------------------------------------------------------
// Room settings — GET/POST /api/rooms/:id/settings
// ---------------------------------------------------------------------------

/**
 * The room settings object (`loadRoomSettingsState` returns
 * `{ok, settings}` — the merged room + room_settings row). Fields are
 * the POST body fields plus the read-only row columns.
 */
@Serializable
data class RoomSettings(
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("seat_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatCount: Int = 12,
    @SerialName("locked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val locked: Boolean = false,
    @SerialName("announcement")
    val announcement: String = "",
    @SerialName("theme_id")
    val themeId: String = "dark",
    @SerialName("group_pk_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val groupPkEnabled: Boolean = false,
    @SerialName("welcome_image_key")
    val welcomeImageKey: String = "",
    @SerialName("party_mode")
    val partyMode: String = "Friends-making Party",
    @SerialName("room_mode")
    val roomMode: String = "voice",
    @SerialName("seat_theme_id")
    val seatThemeId: String = "royal-gold",
    @SerialName("mic_mode")
    val micMode: String = "free",
    @SerialName("public_screen_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val publicScreenEnabled: Boolean = true,
    @SerialName("vip_only")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipOnly: Int = 0,
)

/** `GET /api/rooms/:id/settings` response: `{ok, settings}`. */
@Serializable
data class RoomSettingsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("settings")
    val settings: RoomSettings? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/settings` request (all fields always sent, Dart parity). */
@Serializable
data class SaveRoomSettingsRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("name")
    val name: String,
    @SerialName("seat_count")
    val seatCount: Int,
    @SerialName("locked")
    val locked: Boolean,
    @SerialName("announcement")
    val announcement: String,
    @SerialName("theme_id")
    val themeId: String,
    @SerialName("group_pk_enabled")
    val groupPkEnabled: Boolean,
    @SerialName("welcome_image_key")
    val welcomeImageKey: String,
    @SerialName("party_mode")
    val partyMode: String,
    @SerialName("room_mode")
    val roomMode: String,
    @SerialName("seat_theme_id")
    val seatThemeId: String,
)

// ---------------------------------------------------------------------------
// Room themes — GET/POST /api/rooms/:id/themes
// ---------------------------------------------------------------------------

/** One theme row: `id, name, asset_key, price_coins, created_at, expires_at, starts_at, owner_global, permanent`. */
@Serializable
data class RoomThemeRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("asset_key")
    val assetKey: String = "",
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long? = null,
    @SerialName("starts_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val startsAt: Long? = null,
    @SerialName("owner_global")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerGlobal: Boolean = false,
    @SerialName("permanent")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val permanent: Boolean = false,
)

/** `GET /api/rooms/:id/themes` response: `{ok, user_price_coins, user_duration_days, user_free, owner_price_override, themes}`. */
@Serializable
data class RoomThemesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("user_price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val userPriceCoins: Long = 0,
    @SerialName("user_duration_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val userDurationDays: Int = 0,
    @SerialName("user_free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val userFree: Boolean = false,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("themes")
    val themes: List<RoomThemeRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/themes` request (all fields always sent, Dart parity). */
@Serializable
data class CreateRoomThemeRequest(
    @SerialName("name")
    val name: String,
    @SerialName("asset_key")
    val assetKey: String,
    @SerialName("policy_confirmed")
    val policyConfirmed: Boolean,
    @SerialName("duration_days")
    val durationDays: Int,
    @SerialName("permanent")
    val permanent: Boolean,
)

// ---------------------------------------------------------------------------
// Room messages — GET/POST /api/rooms/:id/messages, POST .../messages/clear
// ---------------------------------------------------------------------------

/** One `room_messages` row (`loadRoomMessagesState` SELECT). */
@Serializable
data class RoomMessageRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("active_vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val activeVipLevel: Int = 0,
    @SerialName("is_anonymous")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isAnonymous: Boolean = false,
    @SerialName("is_room_owner")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isRoomOwner: Boolean = false,
    @SerialName("is_room_admin")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isRoomAdmin: Boolean = false,
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
    @SerialName("image_key")
    val imageKey: String? = null,
    @SerialName("active_bubble_id")
    val activeBubbleId: String? = null,
    @SerialName("active_bubble_asset_key")
    val activeBubbleAssetKey: String? = null,
)

/** `GET /api/rooms/:id/messages` response: `{messages, owner_cleared_at, admin_cleared_at}`. */
@Serializable
data class RoomMessagesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("messages")
    val messages: List<RoomMessageRow> = emptyList(),
    @SerialName("owner_cleared_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val ownerClearedAt: Long = 0,
    @SerialName("admin_cleared_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val adminClearedAt: Long = 0,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/messages` request (`image_key` only when set). */
@Serializable
data class SendRoomMessageRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("text")
    val text: String,
    @SerialName("image_key")
    val imageKey: String? = null,
)

/** `POST /api/rooms/:id/messages` response: `{ok, message}` (+ `error: content_blocked` on filter hit). */
@Serializable
data class SendRoomMessageResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("message")
    val message: RoomMessageRow? = null,
    // First abusive message (2026-12-21): sent masked (201) and
    // chat banned 2 hours at once — app toasts immediately.
    @SerialName("chat_banned")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val chatBanned: Boolean = false,
    @SerialName("banned_until")
    val bannedUntil: Long? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/messages/clear` request. */
@Serializable
data class ClearRoomChatRequest(
    @SerialName("user_id")
    val userId: String,
)

// ---------------------------------------------------------------------------
// Gift events / rankings — GET .../gift-events, .../gift-ranking, /api/rankings
// ---------------------------------------------------------------------------

/** One `gift_events` row (`loadRoomGiftEventsState` SELECT). */
@Serializable
data class GiftEventRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("sender_user_id")
    val senderUserId: String = "",
    @SerialName("receiver_user_id")
    val receiverUserId: String = "",
    @SerialName("gift_id")
    val giftId: String = "",
    @SerialName("coin_cost")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinCost: Long = 0,
    @SerialName("count")
    @Serializable(with = FlexibleIntSerializer::class)
    val count: Int = 0,
    @SerialName("lucky_multiplier")
    @Serializable(with = FlexibleIntSerializer::class)
    val luckyMultiplier: Int = 0,
    @SerialName("lucky_win_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val luckyWinCoins: Long = 0,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
    @SerialName("sender_name")
    val senderName: String? = null,
    @SerialName("receiver_name")
    val receiverName: String? = null,
)

/** `GET /api/rooms/:id/gift-events` response: `{ok, events}`. */
@Serializable
data class RoomGiftEventsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("events")
    val events: List<GiftEventRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One gift-ranking row: `user_id, display_name, avatar_key, sent_coins, gift_count`. */
@Serializable
data class GiftRankingRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("sent_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val sentCoins: Long = 0,
    @SerialName("gift_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val giftCount: Int = 0,
)

/** `GET /api/rooms/:id/gift-ranking` response: `{ok, ranking}`. */
@Serializable
data class RoomGiftRankingResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("ranking")
    val ranking: List<GiftRankingRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One global ranking row. kind=room: `room_id, room_name, display_id,
 * owner_name, avatar_key, is_anonymous, online, score`; kind=user:
 * `user_id, public_id, display_name, avatar_key, is_anonymous,
 * score, gift_count`.
 */
@Serializable
data class RankingRow(
    @SerialName("room_id")
    val roomId: String? = null,
    @SerialName("room_name")
    val roomName: String? = null,
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("display_id")
    val displayId: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("owner_name")
    val ownerName: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("is_anonymous")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isAnonymous: Boolean = false,
    @SerialName("online")
    @Serializable(with = FlexibleIntSerializer::class)
    val online: Int = 0,
    @SerialName("score")
    @Serializable(with = FlexibleLongSerializer::class)
    val score: Long = 0,
    @SerialName("gift_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val giftCount: Int = 0,
)

/** `GET /api/rankings?kind=&period=` response: `{ok, kind, period, ranking}`. */
@Serializable
data class GlobalRankingResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("kind")
    val kind: String = "",
    @SerialName("period")
    val period: String = "",
    @SerialName("ranking")
    val ranking: List<RankingRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Rocket reward — GET/POST /api/rooms/:id/rocket-reward[/claim]
// ---------------------------------------------------------------------------

/** One rocket tier: `{group, label, max_winners, frame_winners, coin_min, coin_max, frame_days}`. */
@Serializable
data class RocketRewardTier(
    @SerialName("group")
    val group: String = "",
    @SerialName("label")
    val label: String = "",
    @SerialName("max_winners")
    @Serializable(with = FlexibleIntSerializer::class)
    val maxWinners: Int = 0,
    @SerialName("frame_winners")
    @Serializable(with = FlexibleIntSerializer::class)
    val frameWinners: Int = 0,
    @SerialName("coin_min")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinMin: Long = 0,
    @SerialName("coin_max")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinMax: Long = 0,
    @SerialName("frame_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val frameDays: Int = 0,
)

/** An existing rocket claim row (subset of the `rocket_reward_claims` columns). */
@Serializable
data class RocketRewardClaim(
    @SerialName("id")
    val id: String? = null,
    @SerialName("room_id")
    val roomId: String? = null,
    @SerialName("reward_group")
    val rewardGroup: String? = null,
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("reward_type")
    val rewardType: String? = null,
    @SerialName("coin_amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinAmount: Long = 0,
    @SerialName("frame_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val frameDays: Int = 0,
    @SerialName("frame_delivery_status")
    val frameDeliveryStatus: String? = null,
    @SerialName("claimed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val claimedAt: Long = 0,
)

/** `GET /api/rooms/:id/rocket-reward?level=` response (`rocket_rewards.js`). */
@Serializable
data class RocketRewardResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("rocket_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val rocketLevel: Int = 0,
    @SerialName("tier")
    val tier: RocketRewardTier? = null,
    @SerialName("lifetime_total")
    @Serializable(with = FlexibleLongSerializer::class)
    val lifetimeTotal: Long = 0,
    @SerialName("target_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val targetCoins: Long? = null,
    @SerialName("target_configured")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val targetConfigured: Boolean = false,
    @SerialName("reached")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val reached: Boolean = false,
    @SerialName("claimed_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val claimedCount: Int = 0,
    @SerialName("remaining_winners")
    @Serializable(with = FlexibleIntSerializer::class)
    val remainingWinners: Int = 0,
    @SerialName("entry_rank")
    @Serializable(with = FlexibleIntSerializer::class)
    val entryRank: Int? = null,
    @SerialName("claim")
    val claim: RocketRewardClaim? = null,
    @SerialName("can_claim")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val canClaim: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/rocket-reward/claim` request. */
@Serializable
data class ClaimRocketRewardRequest(
    @SerialName("rocket_level")
    val rocketLevel: Int,
)

// ---------------------------------------------------------------------------
// Blacklist / join mode / join requests / claim reward / report / follow
// ---------------------------------------------------------------------------

/** One `room_bans` row: `user_id, banned_by, created_at, display_name, public_id, avatar_key`. */
@Serializable
data class RoomBlacklistRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("banned_by")
    val bannedBy: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
)

/** `GET /api/rooms/:id/blacklist` response: `{ok, blacklist}`. */
@Serializable
data class RoomBlacklistResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("blacklist")
    val blacklist: List<RoomBlacklistRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/blacklist` request (unblock = delete the ban). */
@Serializable
data class UnblockRoomMemberRequest(
    @SerialName("target_user_id")
    val targetUserId: String,
)

/** `GET /api/rooms/:id/join-mode` response: `{ok, join_mode}`. */
@Serializable
data class RoomJoinModeResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("join_mode")
    val joinMode: String = "direct",
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/join-mode` request. */
@Serializable
data class SetRoomJoinModeRequest(
    @SerialName("join_mode")
    val joinMode: String,
)

/** One pending join request: `user_id, display_name, public_id, avatar_key, created_at`. */
@Serializable
data class JoinRequestRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
)

/** `GET /api/rooms/:id/join-requests` response: `{ok, requests}`. */
@Serializable
data class RoomJoinRequestsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("requests")
    val requests: List<JoinRequestRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/join-requests/:uid/resolve` request. */
@Serializable
data class ResolveJoinRequestRequest(
    @SerialName("action")
    val action: String,
)

/** `POST /api/rooms/:id/claim-reward` request. */
@Serializable
data class ClaimRoomRewardRequest(
    @SerialName("type")
    val type: String,
)

/** `POST /api/rooms/:id/claim-reward` response: `{ok, amount, coin_balance}`. */
@Serializable
data class ClaimRoomRewardResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long = 0,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/report` request. */
@Serializable
data class ReportRoomRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("reason")
    val reason: String,
    @SerialName("details")
    val details: String,
)

/** `GET /api/rooms/:id/follow` response: `{ok, following}`. */
@Serializable
data class RoomFollowStatusResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("following")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val following: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/follow` request. */
@Serializable
data class SetRoomFollowRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("follow")
    val follow: Boolean,
)

/** `GET /api/rooms/:id/kick-status` response: `{ok, kicked}`. */
@Serializable
data class RoomKickStatusResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("kicked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val kicked: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Banners — GET /api/banners, GET /api/banners/global
// ---------------------------------------------------------------------------

/** One banner: `id, name, asset_key, link, starts_at, ends_at, sort_order, updated_at`. */
@Serializable
data class BannerRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("asset_key")
    val assetKey: String = "",
    @SerialName("link")
    val link: String = "",
    @SerialName("starts_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val startsAt: Long? = null,
    @SerialName("ends_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val endsAt: Long? = null,
    @SerialName("sort_order")
    @Serializable(with = FlexibleIntSerializer::class)
    val sortOrder: Int = 0,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0,
)

/** `GET /api/banners` response: `{ok, banners}`. */
@Serializable
data class BannersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("banners")
    val banners: List<BannerRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/banners/global` response: `{ok, items}`. */
@Serializable
data class GlobalBannersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("items")
    val items: List<BannerRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Room BGM — GET/POST /api/rooms/:id/bgm, POST .../bgm/stop
// ---------------------------------------------------------------------------

/** The room's now-playing BGM: `{room_id, song_title, singer, started_by_user_id, started_by_name, started_at, status}`. */
@Serializable
data class RoomBgm(
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("song_title")
    val songTitle: String = "",
    @SerialName("singer")
    val singer: String = "",
    @SerialName("started_by_user_id")
    val startedByUserId: String = "",
    @SerialName("started_by_name")
    val startedByName: String = "",
    @SerialName("started_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val startedAt: Long = 0,
    @SerialName("status")
    val status: String = "",
)

/** `GET /api/rooms/:id/bgm` response: `{ok, bgm}` (`bgm` null when stopped). */
@Serializable
data class RoomBgmResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("bgm")
    val bgm: RoomBgm? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/bgm` request (metadata only — songs stay local). */
@Serializable
data class BroadcastRoomBgmRequest(
    @SerialName("song_title")
    val songTitle: String,
    @SerialName("singer")
    val singer: String,
)
