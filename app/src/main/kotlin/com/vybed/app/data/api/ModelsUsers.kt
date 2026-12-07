package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Users / profile / social models — Phase 9, group §2.2 (AUDIT §2.2).
 *
 * Every shape was verified against the Worker handlers + the Dart call
 * sites that read the fields (see the per-model notes). Same defensive
 * rules as `Models.kt`: every field has a default, unknown keys are
 * ignored, numbers/booleans may arrive as strings/0-1.
 *
 * One shared row type covers the user lists: the Worker returns
 * `id` for followers/following/friends rows but `user_id` for
 * blocked/visitor rows — both keys are modelled and [SocialUserRow.effectiveId]
 * picks whichever is present.
 */

// ---------------------------------------------------------------------------
// Shared user row (followers / following / friends / blocked / visitors / search)
// ---------------------------------------------------------------------------

/**
 * One user row from a social list. Verified column sets:
 * - followers: `id, public_id, display_name, avatar_key, created_at, mutual`
 *   (`tinni_social.js` `listFollowers`).
 * - blocked: `user_id, display_name, public_id, avatar_key, created_at`
 *   (`index.js` `/api/social/blocked`).
 * - visitors: `user_id, display_name, avatar_key, first_visited_at,
 *   last_visited_at, visit_count` (`index.js` `/api/users/:id/visitors`,
 *   last 50, ever-growing total).
 * - search users: same user shape (Dart maps the rows generically).
 */
@Serializable
data class SocialUserRow(
    @SerialName("id")
    val id: String = "",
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
    @SerialName("mutual")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val mutual: Boolean = false,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int = 0,
    @SerialName("first_visited_at")
    val firstVisitedAt: String? = null,
    @SerialName("last_visited_at")
    val lastVisitedAt: String? = null,
    @SerialName("visit_count")
    @Serializable(with = FlexibleLongSerializer::class)
    val visitCount: Long = 0,
) {
    /** The user's id, whichever key the endpoint used. */
    val effectiveId: String get() = userId.ifBlank { id }
}

// ---------------------------------------------------------------------------
// Social stats — GET /api/social/stats
// ---------------------------------------------------------------------------

/** One level block: `{level, next_threshold, thresholds}`. */
@Serializable
data class LevelThreshold(
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
    @SerialName("next_threshold")
    @Serializable(with = FlexibleLongSerializer::class)
    val nextThreshold: Long? = null,
    @SerialName("thresholds")
    val thresholds: List<Long> = emptyList(),
)

/**
 * `profileStats` (`tinni_social.js`): counts + lifetime coins +
 * wealth/charm/dollar levels. No visitors count here — visitors come
 * from the visitors endpoint.
 */
@Serializable
data class SocialStats(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("following_count")
    @Serializable(with = FlexibleLongSerializer::class)
    val followingCount: Long = 0,
    @SerialName("followers_count")
    @Serializable(with = FlexibleLongSerializer::class)
    val followersCount: Long = 0,
    @SerialName("lifetime_sent_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val lifetimeSentCoins: Long = 0,
    @SerialName("lifetime_received_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val lifetimeReceivedCoins: Long = 0,
    @SerialName("total_recharged_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalRechargedUsdCents: Long = 0,
    @SerialName("wealth")
    val wealth: LevelThreshold = LevelThreshold(),
    @SerialName("charm")
    val charm: LevelThreshold = LevelThreshold(),
    @SerialName("dollar_level")
    val dollarLevel: LevelThreshold = LevelThreshold(),
)

/** `GET /api/social/stats` response: `{ok, stats}`. */
@Serializable
data class SocialStatsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("stats")
    val stats: SocialStats? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Follow / block
// ---------------------------------------------------------------------------

/** `GET /api/social/follow` response: `{ok, following}`. */
@Serializable
data class FollowStatusResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("following")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val following: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/social/follow` request. */
@Serializable
data class SetUserFollowRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("follow")
    val follow: Boolean,
)

/** `POST /api/social/follow` response: `{ok, following}`. */
@Serializable
data class FollowResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("following")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val following: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/social/block` request. */
@Serializable
data class SetUserBlockedRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("target_user_id")
    val targetUserId: String,
    @SerialName("blocked")
    val blocked: Boolean,
)

/** `POST /api/social/block` response: `{ok, blocked}`. */
@Serializable
data class BlockResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("blocked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val blocked: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Lists — followers / following / friends / blocked / visitors / search
// ---------------------------------------------------------------------------

/** `GET /api/social/followers` response: `{ok, followers}`. */
@Serializable
data class FollowersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("followers")
    val followers: List<SocialUserRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/social/following` response: `{ok, following}`. */
@Serializable
data class FollowingResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("following")
    val following: List<SocialUserRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/social/blocked` response: `{ok, blocked}`. */
@Serializable
data class BlockedUsersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("blocked")
    val blocked: List<SocialUserRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/friends` response: `{ok, friends}`. */
@Serializable
data class FriendsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("friends")
    val friends: List<SocialUserRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/friends/add` request. */
@Serializable
data class AddFriendRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("friend_user_id")
    val friendUserId: String,
)

/** `POST /api/friends/remove` request. */
@Serializable
data class RemoveFriendRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("friend_user_id")
    val friendUserId: String,
)

/**
 * `GET /api/users/:id/visitors` response: last 50 visitors + the
 * ever-growing `total` (Mr. Wrong, 2026-12-05).
 */
@Serializable
data class VisitorsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("visitors")
    val visitors: List<SocialUserRow> = emptyList(),
    @SerialName("total")
    @Serializable(with = FlexibleLongSerializer::class)
    val total: Long = 0,
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/users/by-public-id` response: `{ok, user}`. */
@Serializable
data class UserByPublicIdResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("user")
    val user: UserProfile? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/search` response: `{ok, rooms, users}` (Dart reads both keys). */
@Serializable
data class SearchResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("rooms")
    val rooms: List<RoomSummary> = emptyList(),
    @SerialName("users")
    val users: List<SocialUserRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Profile language / avatar
// ---------------------------------------------------------------------------

/** `POST /api/users/language` request. */
@Serializable
data class SetUserLanguageRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("language")
    val language: String,
)

/** `POST /api/users/avatar` request. */
@Serializable
data class SetUserAvatarRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("avatar_key")
    val avatarKey: String,
)

// ---------------------------------------------------------------------------
// Profile media — GET/POST/DELETE /api/profile-media
// ---------------------------------------------------------------------------

/**
 * `GET /api/profile-media` response: `{ok, media}` where `media` is a
 * slot -> asset-key map (Dart: `Map<String, String?>`).
 */
@Serializable
data class ProfileMediaResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("media")
    val media: Map<String, String?> = emptyMap(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/profile-media` request. */
@Serializable
data class SaveProfileMediaRequest(
    @SerialName("slot")
    val slot: String,
    @SerialName("asset_key")
    val assetKey: String,
)

/** `DELETE /api/profile-media` request. */
@Serializable
data class DeleteProfileMediaRequest(
    @SerialName("slot")
    val slot: String,
    // No default here on purpose: the encoder drops default-valued
    // fields, and the Worker requires `confirm_remove: true` on every
    // delete (Dart always sends it). Callers pass `true` explicitly.
    @SerialName("confirm_remove")
    val confirmRemove: Boolean,
)

// ---------------------------------------------------------------------------
// Profile trends — GET/POST /api/profile/trends
// ---------------------------------------------------------------------------

/** One `profile_trends` row: `id, user_id, text, created_at`. */
@Serializable
data class ProfileTrendRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    val createdAt: String? = null,
)

/** `GET /api/profile/trends` response: `{ok, trends}`. */
@Serializable
data class ProfileTrendsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("trends")
    val trends: List<ProfileTrendRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/profile/trends` request. */
@Serializable
data class AddProfileTrendRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("text")
    val text: String,
)

/** `POST /api/profile/trends` response: `{ok, trend}` (201). */
@Serializable
data class AddProfileTrendResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("trend")
    val trend: ProfileTrendRow? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Medals — GET /api/medals
// ---------------------------------------------------------------------------

/**
 * One medal: `{id, name, color}` (+ `level` for rocket medals).
 * `medalState` (`tinni_social.js`): VIP / Gift Sender / Charm /
 * ID Level / Rocket (Top 1/2/3 on a launch).
 */
@Serializable
data class MedalRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("color")
    val color: String? = null,
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
)

/** `GET /api/medals` response: `{ok, medals}`. */
@Serializable
data class MedalsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("medals")
    val medals: List<MedalRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// ID level — GET /api/id-level, POST /api/id-level/room-share,
// POST /api/id-level/rewards/claim
// ---------------------------------------------------------------------------

/** One reward item: `{id, label, kind}` (`id_level_policy.js`). */
@Serializable
data class IdLevelRewardItem(
    @SerialName("id")
    val id: String = "",
    @SerialName("label")
    val label: String = "",
    @SerialName("kind")
    val kind: String = "",
)

/** One reward level: `{level, unlocked, items}` + `claimed` (added by `getIdLevelStatus`). */
@Serializable
data class IdLevelReward(
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
    @SerialName("unlocked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val unlocked: Boolean = false,
    @SerialName("items")
    val items: List<IdLevelRewardItem> = emptyList(),
    @SerialName("claimed")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimed: Boolean = false,
)

/** Daily EXP rates: `{room_entry, room_share}` (70 / 75 per day). */
@Serializable
data class IdLevelDailyRewards(
    @SerialName("room_entry")
    @Serializable(with = FlexibleLongSerializer::class)
    val roomEntry: Long = 0,
    @SerialName("room_share")
    @Serializable(with = FlexibleLongSerializer::class)
    val roomShare: Long = 0,
)

/**
 * `getIdLevelStatus` (`id_level.js`): level up to 200, EXP curve,
 * gift/daily EXP, claimed levels, rewards. 400 gift coins = 1 EXP.
 */
@Serializable
data class IdLevelStatus(
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
    @SerialName("exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val exp: Long = 0,
    @SerialName("exp_to_next")
    @Serializable(with = FlexibleLongSerializer::class)
    val expToNext: Long = 0,
    @SerialName("total_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalExp: Long = 0,
    @SerialName("gift_coins_consumed")
    @Serializable(with = FlexibleLongSerializer::class)
    val giftCoinsConsumed: Long = 0,
    @SerialName("gift_coins_per_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val giftCoinsPerExp: Long = 0,
    @SerialName("daily_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val dailyExp: Long = 0,
    @SerialName("daily_rewards")
    val dailyRewards: IdLevelDailyRewards = IdLevelDailyRewards(),
    @SerialName("claimed_levels")
    val claimedLevels: List<Int> = emptyList(),
    @SerialName("rewards")
    val rewards: List<IdLevelReward> = emptyList(),
)

/** `GET /api/id-level` response: `{ok, level}`. */
@Serializable
data class IdLevelResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("level")
    val level: IdLevelStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/id-level/room-share` request. */
@Serializable
data class ShareRoomForIdLevelRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("room_id")
    val roomId: String,
)

/** `POST /api/id-level/room-share` response: `{ok, id_level_daily_exp, level}`. */
@Serializable
data class IdLevelShareResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("id_level_daily_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val idLevelDailyExp: Long = 0,
    @SerialName("level")
    val level: IdLevelStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/id-level/rewards/claim` request. */
@Serializable
data class ClaimIdLevelRewardRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("level")
    val level: Int,
)
