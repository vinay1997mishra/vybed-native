package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Messages / DM / calls models — Phase 9, group §2.6 (AUDIT §2.6).
 *
 * Every shape was verified against the Worker handlers
 * (`apps/worker/src/index.js` + `tinni_social.js`) + the Dart call
 * sites (`lib/infra/backend_api.dart`, `lib/screens/
 * messages_screen.dart`, `conversation_screen.dart`,
 * `direct_call_screen.dart`). Same defensive rules as `Models.kt`:
 * every field has a default, unknown keys are ignored, numbers may
 * arrive as JSON numbers OR numeric strings, booleans as booleans OR
 * 0/1 integers.
 *
 * Request-model rule (learned in PR #28): a default-valued request
 * field is dropped by the encoder, so request models use REQUIRED
 * fields (interface defaults pass the values explicitly) or NULLABLE
 * fields (nulls are omitted — the Dart conditional-inclusion parity).
 *
 * Money in this group — DM red envelopes:
 * `sendInboxRedEnvelope` cuts the sender's coins at send time and
 * `claimInboxRedEnvelope` credits the receiver. DART PARITY: NEITHER
 * sends an `idempotency_key` — the Worker reads none on these routes
 * (unlike the `transfer_idempotency.js` routes in §2.5), so a retried
 * send creates a SECOND envelope and cuts the coins again. Callers
 * must never blind-retry a red-envelope send whose outcome is
 * unknown. The claim side is safe: the Worker dedups by claim token
 * and returns `duplicate: true` on a re-claim.
 *
 * Direct calls bill 400,000 coins/minute from the caller, first
 * minute at accept, settled per minute on the 2 s status poll; the
 * call ends `insufficient_coins` when the caller runs out. FCM push
 * covers the 3 types in AUDIT §6: `direct_message`, `incoming_call`,
 * `missed_call` — the client side is only the token sync below
 * (`registerPushDevice` / `setMessagePushEnabled`).
 */

// ---------------------------------------------------------------------------
// DM inbox — GET /api/messages/inbox?user_id=
// ---------------------------------------------------------------------------

/**
 * `GET /api/messages/inbox` response: `{ok, inbox}`.
 * Verified from `index.js`: one row per other user (latest message
 * first, LIMIT 200), `id` is the OTHER user's id, `unread` counts
 * that person's unread messages to the caller, `muted` is the
 * per-person message-mute flag. A conversation the caller deleted
 * never returns — the delete flag persists even when new messages
 * arrive (see [DeleteConversationResponse]).
 */
@Serializable
data class InboxResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("inbox")
    val inbox: List<InboxRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One inbox row (one conversation, latest message first). */
@Serializable
data class InboxRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("preview")
    val preview: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("image_key")
    val imageKey: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("unread")
    @Serializable(with = FlexibleIntSerializer::class)
    val unread: Int = 0,
    @SerialName("muted")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val muted: Boolean = false,
)

// ---------------------------------------------------------------------------
// DM thread — GET /api/messages/thread?user_id=&other_user_id=
// ---------------------------------------------------------------------------

/**
 * `GET /api/messages/thread` response: `{ok, messages}`.
 * Verified from `index.js`: rows oldest first, `kind` is `'text'`
 * (older rows) or `'cp_invite'` (CP invite DMs render Accept/Reject).
 * LIMIT is 20 for non-VIP; VIP reads up to 2000 rows inside the VIP
 * `message_retention_days` window. Reading the thread marks the other
 * person's messages read (`read_at` set) server-side.
 */
@Serializable
data class MessageThreadResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("messages")
    val messages: List<DirectMessage> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One direct message row (thread + the live `dm` broadcast shape). */
@Serializable
data class DirectMessage(
    @SerialName("id")
    val id: String = "",
    @SerialName("sender_user_id")
    val senderUserId: String = "",
    @SerialName("receiver_user_id")
    val receiverUserId: String = "",
    @SerialName("kind")
    val kind: String = "text",
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("read_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val readAt: Long? = null,
    @SerialName("image_key")
    val imageKey: String? = null,
    @SerialName("active_bubble_id")
    val activeBubbleId: String? = null,
    @SerialName("active_bubble_asset_key")
    val activeBubbleAssetKey: String? = null,
    @SerialName("active_bubble_video_key")
    val activeBubbleVideoKey: String? = null,
)

// ---------------------------------------------------------------------------
// Send a direct message — POST /api/messages/send
// ---------------------------------------------------------------------------

/** `POST /api/messages/send` request (`image_key` only when sending a picture). */
@Serializable
data class SendDirectMessageRequest(
    @SerialName("sender_user_id")
    val senderUserId: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("text")
    val text: String,
    @SerialName("image_key")
    val imageKey: String? = null,
)

/**
 * `POST /api/messages/send` response: `{ok, message_id, image_key}`
 * (201) or an error body. Verified from `index.js`: text is trimmed
 * and capped at 1000 chars; `content_blocked` (+ `category`) when
 * the text trips the content filter; `invalid_image_key` unless the
 * key starts with `messages/<sender>/` and ends .jpg/.jpeg/.png/.webp;
 * `friends_required` (403 — mutual follow both ways is required);
 * `blocked_user` (403); `messages_disabled` (403, owner setting).
 */
@Serializable
data class SendDirectMessageResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("message_id")
    val messageId: String? = null,
    @SerialName("image_key")
    val imageKey: String? = null,
    @SerialName("category")
    val category: String? = null,
    // First abusive DM (2026-12-21): sent masked (201, [text] is
    // the starred text) and chat banned 2 hours at once.
    @SerialName("text")
    val text: String? = null,
    @SerialName("chat_banned")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val chatBanned: Boolean = false,
    @SerialName("banned_until")
    val bannedUntil: Long? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Delete a conversation — POST /api/messages/conversation/delete
// ---------------------------------------------------------------------------

/** `POST /api/messages/conversation/delete` request. */
@Serializable
data class DeleteConversationRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("other_user_id")
    val otherUserId: String,
)

/**
 * `POST /api/messages/conversation/delete` response: `{ok, deleted}`.
 * Verified from `index.js`: delete-for-me ONLY — no message row is
 * deleted; the Worker only records a per-user hidden flag
 * (`user_deleted_conversations`), so the other person keeps every
 * message. The flag PERSISTS: a new message from that person does
 * not bring the chat back. `deleted` counts the messages this delete
 * hid from the deleter (0 when re-deleting with no new messages).
 */
@Serializable
data class DeleteConversationResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("deleted")
    @Serializable(with = FlexibleLongSerializer::class)
    val deleted: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Message mute — POST /api/messages/mute-user + unmute-user,
// GET /api/messages/muted-users
// ---------------------------------------------------------------------------

/**
 * Shared mute/unmute request for DM messages AND direct calls
 * (`muted_user_id` is the person being muted). The Worker rejects
 * muting yourself (`invalid_mute_target`).
 */
@Serializable
data class MuteUserRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("muted_user_id")
    val mutedUserId: String,
)

/**
 * Mute/unmute response for DM messages: `{ok, muted_user_ids}` —
 * the full current mute list after the change. Muting only silences
 * the push notification: messages still arrive, still show in the
 * inbox with their unread count.
 */
@Serializable
data class MessageMuteResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("muted_user_ids")
    val mutedUserIds: List<String> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/messages/muted-users` response: `{ok, users}` (full user rows, not just ids). */
@Serializable
data class MutedMessageUsersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("users")
    val users: List<MutedUser> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One muted user row (`SELECT id,display_name,avatar_key,public_id FROM users`). */
@Serializable
data class MutedUser(
    @SerialName("id")
    val id: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("public_id")
    val publicId: String = "",
)

// ---------------------------------------------------------------------------
// Official messages — GET /api/messages/official
// ---------------------------------------------------------------------------

/** `GET /api/messages/official` response: `{ok, notices}` (latest 100). */
@Serializable
data class OfficialMessagesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("notices")
    val notices: List<OfficialNotice> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One official notice row (`official_notices` table). */
@Serializable
data class OfficialNotice(
    @SerialName("id")
    val id: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("body")
    val body: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

// ---------------------------------------------------------------------------
// Activity feed — GET /api/messages/activity, POST /api/messages/activity/read
// ---------------------------------------------------------------------------

/** `GET /api/messages/activity` response: `{ok, activity}` (latest 100, newest first). */
@Serializable
data class ActivityMessagesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("activity")
    val activity: List<ActivityItem> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One activity item. Verified from `tinni_social.js`
 * `activityFeed`: built from the wallet ledger (last 40, kind
 * `'wallet'`), profile visitors (last 30, kind `'visitor'`) and
 * received gifts (last 30, kind `'gift'`); `id` is prefixed
 * (`wallet:<id>` / `visit:<user>:<ts>` / `gift:<id>`) and `is_read`
 * comes from the read receipts.
 */
@Serializable
data class ActivityItem(
    @SerialName("id")
    val id: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("body")
    val body: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("is_read")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isRead: Boolean = false,
)

/** `POST /api/messages/activity/read` request (max 100 ids; ids the caller does not own are ignored). */
@Serializable
data class MarkActivityReadRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("item_ids")
    val itemIds: List<String>,
)

/** `POST /api/messages/activity/read` response: `{ok, read_count}`. */
@Serializable
data class MarkActivityReadResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("read_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val readCount: Int = 0,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// DM red envelopes — GET /api/messages/red-envelopes,
// POST /api/messages/red-envelope, POST /api/messages/red-envelope/:id/claim
// ---------------------------------------------------------------------------

/** `GET /api/messages/red-envelopes` response: `{ok, envelopes}` (oldest first, LIMIT 200). */
@Serializable
data class RedEnvelopesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("envelopes")
    val envelopes: List<RedEnvelope> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One red envelope row. Verified from `index.js`: `amount` is NULL
 * unless the viewer is the sender or has claimed it (other viewers
 * see the envelope but not the amount); `claimed_by_me` is the
 * 0/1 EXISTS flag; envelopes expire 24 h after send (`expires_at`).
 */
@Serializable
data class RedEnvelope(
    @SerialName("id")
    val id: String = "",
    @SerialName("sender_user_id")
    val senderUserId: String = "",
    @SerialName("receiver_user_id")
    val receiverUserId: String = "",
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long? = null,
    @SerialName("status")
    val status: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0L,
    @SerialName("claimed_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val claimedAt: Long? = null,
    @SerialName("sender_name")
    val senderName: String? = null,
    @SerialName("receiver_name")
    val receiverName: String? = null,
    @SerialName("claimed_by_me")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimedByMe: Boolean = false,
)

/** `POST /api/messages/red-envelope` request. `amount` is coins, must be >= 1. */
@Serializable
data class SendRedEnvelopeRequest(
    @SerialName("sender_user_id")
    val senderUserId: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("amount")
    val amount: Long,
)

/**
 * `POST /api/messages/red-envelope` response: `{ok, envelope_id,
 * expires_at}` (201). Verified from `index.js`: MONEY call — the
 * sender's coins are cut at send; the sender must be VIP6+ with an
 * active VIP (`vip6_required_for_red_envelope`, 403) and hold the
 * coins, else 409 `insufficient_coins_or_vip_expired`; the receiver
 * must exist (`receiver_not_found`, 404); sender == receiver is
 * rejected (`invalid_red_envelope`, 400). A `🎁 Red envelope` DM row
 * is written so the envelope shows in the thread.
 */
@Serializable
data class SendRedEnvelopeResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("envelope_id")
    val envelopeId: String? = null,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/messages/red-envelope/:id/claim` request. */
@Serializable
data class ClaimRedEnvelopeRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/messages/red-envelope/:id/claim` response: `{ok,
 * amount}` (+ `duplicate: true` on a re-claim of an already-claimed
 * envelope — the Worker dedups by claim token, so a retry returns
 * the original amount instead of crediting twice). Expired, already
 * claimed by the other side, or not-for-you claims fail with 409
 * `envelope_expired_claimed_or_not_for_you`.
 */
@Serializable
data class ClaimRedEnvelopeResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0L,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Direct (1-to-1) calls — POST /api/calls/start, GET /api/calls/incoming,
// POST /api/calls/respond, GET /api/calls/status, POST /api/calls/end
// ---------------------------------------------------------------------------

/**
 * One direct call row. Verified from `index.js` `directCallRow` (the
 * `direct_calls` columns + caller/receiver display name + avatar):
 * states are `ringing` / `active` / `declined` / `missed` / `ended`
 * (`missed` is set server-side by the idle-timeout expiry, with a
 * missed-call push); `end_reason` is `'insufficient_coins'` when the
 * call ended because the caller ran out of coins. Billing fields are
 * 0 until the call is accepted: 400,000 coins/minute from the caller
 * (`cost_coins_per_minute`), first minute billed at accept, settled
 * per minute on the 2 s status poll.
 */
@Serializable
data class DirectCall(
    @SerialName("id")
    val id: String = "",
    @SerialName("caller_user_id")
    val callerUserId: String = "",
    @SerialName("receiver_user_id")
    val receiverUserId: String = "",
    @SerialName("state")
    val state: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("answered_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val answeredAt: Long? = null,
    @SerialName("ended_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val endedAt: Long? = null,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    @SerialName("call_kind")
    val callKind: String = "direct",
    @SerialName("cost_coins_per_minute")
    @Serializable(with = FlexibleLongSerializer::class)
    val costCoinsPerMinute: Long = 0L,
    @SerialName("receiver_diamonds_per_minute")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiverDiamondsPerMinute: Long = 0L,
    @SerialName("receiver_earning_eligible")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val receiverEarningEligible: Boolean = false,
    @SerialName("billed_minutes")
    @Serializable(with = FlexibleLongSerializer::class)
    val billedMinutes: Long = 0L,
    @SerialName("caller_cost_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val callerCostCoins: Long = 0L,
    @SerialName("receiver_reward_diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiverRewardDiamonds: Long = 0L,
    @SerialName("end_reason")
    val endReason: String? = null,
    @SerialName("missed_notified")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val missedNotified: Boolean = false,
    @SerialName("caller_name")
    val callerName: String? = null,
    @SerialName("caller_avatar_key")
    val callerAvatarKey: String? = null,
    @SerialName("receiver_name")
    val receiverName: String? = null,
    @SerialName("receiver_avatar_key")
    val receiverAvatarKey: String? = null,
)

/**
 * Shared response for start / incoming / respond / status / end:
 * `{ok, call}`. `call` is null on `incoming` when nobody is ringing
 * the caller. Errors: `invalid_call_target` (400), `friends_required`
 * (403 — mutual follow both ways), `blocked_user` (403),
 * `call_muted` (403 — the receiver muted all calls or this caller),
 * `user_busy` (409 — either side already ringing/active),
 * `insufficient_coins` (409, with `required_coins: 400000`),
 * `call_not_found` (404), `call_not_ringing` (409, respond on a
 * non-ringing call).
 */
@Serializable
data class DirectCallResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("call")
    val call: DirectCall? = null,
    @SerialName("required_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val requiredCoins: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/calls/start` request. */
@Serializable
data class StartDirectCallRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
)

/** `POST /api/calls/respond` request (`accept` true = answer, false = decline). */
@Serializable
data class RespondDirectCallRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("call_id")
    val callId: String,
    @SerialName("accept")
    val accept: Boolean,
)

/** `POST /api/calls/end` request. */
@Serializable
data class EndDirectCallRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("call_id")
    val callId: String,
)

// ---------------------------------------------------------------------------
// Call mute + ringtone — GET/POST /api/calls/mute-settings,
// POST /api/calls/mute-user + unmute-user, GET /api/calls/muted-users
// ---------------------------------------------------------------------------

/**
 * Call mute settings response: `{ok, mute_all, ringtone,
 * muted_user_ids}` — the shape returned by GET mute-settings, POST
 * mute-settings, mute-user AND unmute-user (all four return the full
 * current settings). Verified from `index.js` `getCallMuteSettings`:
 * `ringtone` is one of `classic` / `chime` / `melody` / `gentle`
 * (default `classic`; an unknown ringtone on POST fails with
 * `invalid_ringtone`, a POST with nothing to update with
 * `nothing_to_update`). Muting is server-side so it survives
 * reinstall; a muted caller never rings and never notifies — the
 * caller gets `call_muted` instead.
 */
@Serializable
data class CallMuteSettingsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("mute_all")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val muteAll: Boolean = false,
    @SerialName("ringtone")
    val ringtone: String = "classic",
    @SerialName("muted_user_ids")
    val mutedUserIds: List<String> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/calls/mute-settings` request (only the set fields are sent — Dart conditional inclusion). */
@Serializable
data class SetCallMuteSettingsRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("mute_all")
    val muteAll: Boolean? = null,
    @SerialName("ringtone")
    val ringtone: String? = null,
)

/** `GET /api/calls/muted-users` response: `{ok, users}` (full user rows, not just ids). */
@Serializable
data class MutedCallUsersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("users")
    val users: List<MutedUser> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// FCM push token sync — POST /api/push/device, POST /api/push/preferences
// ---------------------------------------------------------------------------

/**
 * `POST /api/push/device` request. `platform` is always `'android'`;
 * `device_key` is optional — the Worker falls back to the
 * `x-device-id` header (which the client interceptor always sends
 * from the device-key provider) when the body omits it. `enabled`
 * false DELETES the token row instead of upserting it.
 *
 * Field order is deliberate: `device_key` is LAST so a null is
 * omitted by the encoder (same shape as `BindInvitationCodeRequest`
 * in §2.5); the Worker reads the body by key, so the order differs
 * from the Dart map literal without changing the request.
 */
@Serializable
data class RegisterPushDeviceRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("token")
    val token: String,
    @SerialName("platform")
    val platform: String,
    @SerialName("enabled")
    val enabled: Boolean,
    @SerialName("device_key")
    val deviceKey: String? = null,
)

/**
 * `POST /api/push/device` response: `{ok, enabled}`. Errors:
 * `invalid_push_device` (400 — token shorter than 16 or longer than
 * 4096 chars), `push_token_owned_by_another_user` (409 — a token
 * belongs to the user who registered it first and cannot be stolen
 * by re-registering it). Registering also creates the push-preference
 * row (message push on) when missing.
 */
@Serializable
data class PushDeviceResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val enabled: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/push/preferences` request (message push on/off; default true when never set). */
@Serializable
data class PushPreferencesRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("message_enabled")
    val messageEnabled: Boolean,
)

/** `POST /api/push/preferences` response: `{ok, message_enabled}`. */
@Serializable
data class PushPreferencesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("message_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val messageEnabled: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)
