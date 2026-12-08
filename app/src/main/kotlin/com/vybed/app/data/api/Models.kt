package com.vybed.app.data.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Data models, Phase 1 (Part B).
 *
 * The Flutter app has ZERO typed JSON models (no `fromJson`/`toJson`
 * anywhere — everything is `Map<String, dynamic>` parsed inline at
 * call sites). These classes were therefore recovered from:
 *  - the Worker route handlers (`apps/worker/src/index.js`) and the
 *    SQL they SELECT (the exact column lists are the field lists),
 *  - the D1 schema (`apps/worker/schema.sql`),
 *  - the Dart call sites that read the fields
 *    (`lib/infra/backend_api.dart`, `lib/app/app_state.dart`).
 *
 * Defensive rules (the Worker is inconsistent across endpoints):
 *  - every field has a default, so a missing field never crashes;
 *  - [VybeDJson] ignores unknown extra keys;
 *  - numbers may arrive as JSON numbers OR numeric strings (the Dart
 *    code does `int.tryParse(value.toString())` everywhere), so
 *    [FlexibleLongSerializer] / [FlexibleIntSerializer] accept both;
 *  - booleans may arrive as JSON booleans OR 0/1 integers (D1 stores
 *    `profile_setup_required` as INTEGER), so
 *    [FlexibleBooleanSerializer] accepts both.
 */

// ---------------------------------------------------------------------------
// JSON config + lenient scalars
// ---------------------------------------------------------------------------

/** Shared JSON config for every API payload. */
val VybeDJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    // An explicit JSON null for a field counts as "absent" and the
    // field default is used — never a crash on a null the Worker sent.
    explicitNulls = false
}

/** Accepts a JSON number, a numeric string, or a double; garbage -> 0. */
object FlexibleLongSerializer : KSerializer<Long> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLong", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: Long) {
        encoder.encodeLong(value)
    }

    override fun deserialize(decoder: Decoder): Long {
        val element = decoder.decodeSerializableValue(JsonElement.serializer())
        if (element is JsonNull) return 0L
        val primitive = element as? JsonPrimitive ?: return 0L
        primitive.longOrNull?.let { return it }
        primitive.doubleOrNull?.let { return it.toLong() }
        return primitive.content.toLongOrNull() ?: 0L
    }
}

/** Accepts a JSON number, a numeric string, or a double; garbage -> 0. */
object FlexibleIntSerializer : KSerializer<Int> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleInt", PrimitiveKind.INT)

    override fun serialize(encoder: Encoder, value: Int) {
        encoder.encodeInt(value)
    }

    override fun deserialize(decoder: Decoder): Int {
        val element = decoder.decodeSerializableValue(JsonElement.serializer())
        if (element is JsonNull) return 0
        val primitive = element as? JsonPrimitive ?: return 0
        primitive.longOrNull?.let { return it.toInt() }
        primitive.doubleOrNull?.let { return it.toInt() }
        return primitive.content.toIntOrNull() ?: 0
    }
}

/**
 * Accepts a JSON boolean, 0/1 (integer or string), or "true"/"false".
 * Garbage -> false.
 */
object FlexibleBooleanSerializer : KSerializer<Boolean> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleBoolean", PrimitiveKind.BOOLEAN)

    override fun serialize(encoder: Encoder, value: Boolean) {
        encoder.encodeBoolean(value)
    }

    override fun deserialize(decoder: Decoder): Boolean {
        val element = decoder.decodeSerializableValue(JsonElement.serializer())
        if (element is JsonNull) return false
        val primitive = element as? JsonPrimitive ?: return false
        primitive.booleanOrNull?.let { return it }
        return when (primitive.content.trim().lowercase()) {
            "1", "true", "yes" -> true
            else -> false
        }
    }
}

// ---------------------------------------------------------------------------
// Generic envelope
// ---------------------------------------------------------------------------

/**
 * Every Worker response carries `ok` on success and `error` (a stable
 * machine code such as `invalid_session`, `content_blocked`,
 * `seat_locked`) on failure. All response models below carry both.
 */
@Serializable
data class OkResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Auth / config
// ---------------------------------------------------------------------------

/**
 * `GET /api/auth/config` — no auth required.
 * Worker (`index.js` ~line 5573): `{ok, google_web_client_id,
 * email_otp_configured}`. Verified.
 */
@Serializable
data class AuthConfig(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("google_web_client_id")
    val googleWebClientId: String = "",
    @SerialName("email_otp_configured")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val emailOtpConfigured: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** One owner announcement row (`owner_announcements` table). Verified. */
@Serializable
data class Announcement(
    @SerialName("id")
    val id: String? = null,
    @SerialName("title")
    val title: String? = null,
    @SerialName("body")
    val body: String? = null,
    @SerialName("starts_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val startsAt: Long = 0L,
    @SerialName("ends_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val endsAt: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
)

/**
 * `GET /api/config` — auth required.
 * Worker: `{ok, settings, announcements}` where `settings` is a map
 * keyed by `feature.voice`, `feature.gifts`, `feature.games`,
 * `feature.messages`, `feature.room_creation`, `feature.aladdin_lamp`,
 * `feature.wishing_well`, `feature.red_pocket`, `feature.friends_call`,
 * `feature.visitors`, `maintenance` — each value an object such as
 * `{enabled: true, message: ""}`. The value shape is kept as
 * [JsonObject] on purpose: the owner panel can add keys without
 * breaking the client. Verified.
 */
@Serializable
data class ApiConfig(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("settings")
    val settings: Map<String, JsonObject> = emptyMap(),
    @SerialName("announcements")
    val announcements: List<Announcement> = emptyList(),
    @SerialName("error")
    val error: String? = null,
) {
    /** Convenience: is a feature flag enabled? Missing flag -> enabled. */
    fun isFeatureEnabled(key: String): Boolean {
        val setting = settings[key] ?: return true
        val enabled = setting["enabled"] as? JsonPrimitive ?: return true
        return enabled.booleanOrNull ?: (enabled.content == "1")
    }
}

/** `GET /health`. Verified only as `{ok: true}` by the Dart client. */
@Serializable
data class HealthResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Email OTP + sessions
// ---------------------------------------------------------------------------

/** `POST /api/session/email/start` request. Verified (Dart + Worker). */
@Serializable
data class EmailOtpStartRequest(
    @SerialName("email")
    val email: String,
    /** "signup" (default) or "reset". Verified in Worker. */
    @SerialName("purpose")
    val purpose: String = "signup",
)

/**
 * `POST /api/session/email/start` response.
 * Worker `startEmailOtp()`: `{ok, request_id, email, purpose,
 * expires_at}` (OTP valid 10 minutes). Verified.
 */
@Serializable
data class EmailOtpStartResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("request_id")
    val requestId: String? = null,
    @SerialName("email")
    val email: String? = null,
    @SerialName("purpose")
    val purpose: String? = null,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/session/email/verify` request. Verified (Dart + Worker). */
@Serializable
data class EmailOtpVerifyRequest(
    @SerialName("request_id")
    val requestId: String,
    /** 6 digits. Verified in Worker (`/^\d{6}$/`). */
    @SerialName("otp")
    val otp: String,
)

/**
 * `POST /api/session/email/verify` response.
 * Worker `verifyEmailOtpRequest()`: `{ok, email, purpose, setup_token,
 * expires_at}` (setup token valid 15 minutes, single-use). Verified.
 */
@Serializable
data class EmailOtpVerifyResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("email")
    val email: String? = null,
    @SerialName("purpose")
    val purpose: String? = null,
    @SerialName("setup_token")
    val setupToken: String? = null,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/session/email/complete` request. Verified (Dart + Worker). */
@Serializable
data class EmailCompleteRequest(
    @SerialName("setup_token")
    val setupToken: String,
    @SerialName("password")
    val password: String,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,
)

/** `POST /api/session/email/login` request. Verified (Dart + Worker). */
@Serializable
data class EmailLoginRequest(
    @SerialName("email")
    val email: String,
    @SerialName("password")
    val password: String,
)

/** `POST /api/session/google` and `POST /api/account/bind-google` request. */
@Serializable
data class GoogleSessionRequest(
    @SerialName("id_token")
    val idToken: String,
)

/**
 * `POST /api/account/bind-google` response.
 * Worker: `{ok, provider: "google", email, user_id}`. Verified.
 */
@Serializable
data class BindGoogleResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("provider")
    val provider: String? = null,
    @SerialName("email")
    val email: String? = null,
    @SerialName("user_id")
    val userId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// User profile — the shared user row
// ---------------------------------------------------------------------------

/**
 * The user row, as returned by every session endpoint (`/api/session/...`)
 * and by `GET /api/users/{id}`.
 *
 * Field list verified from the Worker's SELECTs (identical column list
 * in the email-complete, refresh, email-login and profile handlers):
 * `id, public_id, display_name, role, coins, diamonds, vip_level,
 * avatar_key, date_of_birth, country_code, country_name, flag_emoji,
 * gender, profile_setup_required, bio, age_change_count,
 * country_change_count, gender_change_count, language`.
 *
 * Extra fields the Worker adds on some routes (`role_tag`,
 * `active_vip_level`, `vip_custom_id`, `owner_tags`, `tags`,
 * `invisible_id`, `wallet_frozen`, `privacy_protection_enabled`,
 * `active_<kind>_id`) are modelled as nullable extras where the Dart
 * code reads them; everything else is ignored by [VybeDJson].
 *
 * NOTE: `GET /api/users/{id}` DELETES `coins`, `diamonds`,
 * `date_of_birth` and the change counts when the viewer is NOT the
 * owner (Worker audit fix) — so those fields are nullable here and a
 * null means "not visible to you", not zero. Callers must not
 * overwrite a known balance with a null from someone else's profile.
 */
@Serializable
data class UserProfile(
    @SerialName("id")
    val id: String = "",
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("role")
    val role: String? = null,
    /** Set by the owner panel (e.g. 'coin-seller'); null = no tag. Dart reads `user['role_tag']`. */
    @SerialName("role_tag")
    val roleTag: String? = null,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long? = null,
    @SerialName("diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val diamonds: Long? = null,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,
    @SerialName("country_code")
    val countryCode: String? = null,
    @SerialName("country_name")
    val countryName: String? = null,
    @SerialName("flag_emoji")
    val flagEmoji: String? = null,
    @SerialName("gender")
    val gender: String? = null,
    @SerialName("bio")
    val bio: String? = null,
    /** D1 stores this as INTEGER 0/1; the flexible serializer accepts both. */
    @SerialName("profile_setup_required")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val profileSetupRequired: Boolean = false,
    @SerialName("age_change_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val ageChangeCount: Int = 0,
    @SerialName("country_change_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val countryChangeCount: Int = 0,
    @SerialName("gender_change_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val genderChangeCount: Int = 0,
    @SerialName("language")
    val language: String? = null,
    /** `GET /api/users/{id}` only: the viewed user's ACTIVE vip level (0 when inactive). */
    @SerialName("active_vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val activeVipLevel: Int? = null,
    /** `GET /api/users/{id}` only: VIP custom ID, if any. */
    @SerialName("vip_custom_id")
    val vipCustomId: String? = null,
)

/**
 * Session response for `POST /api/session/email/complete`,
 * `POST /api/session/email/login`, `POST /api/session/google` and
 * `POST /api/session/refresh`.
 * Worker: `{ok, token, user, provider}` (+ `is_new_user` and
 * `needs_profile_setup` on the Google route). Verified.
 */
@Serializable
data class SessionResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("token")
    val token: String? = null,
    @SerialName("user")
    val user: UserProfile? = null,
    @SerialName("provider")
    val provider: String? = null,
    @SerialName("is_new_user")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isNewUser: Boolean = false,
    @SerialName("needs_profile_setup")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val needsProfileSetup: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `GET /api/users/{id}` response. Verified (Dart reads `['user']`). */
@Serializable
data class UserProfileResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("user")
    val user: UserProfile? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/users/profile` request. Verified (Dart `saveUserProfile`
 * + Worker handler). Optional fields are omitted when blank — the
 * Worker rejects an incomplete country and counts DOB/country/gender
 * changes (max 3 each).
 */
@Serializable
data class SaveProfileRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("display_name")
    val displayName: String,
    @SerialName("date_of_birth")
    val dateOfBirth: String,
    @SerialName("country_code")
    val countryCode: String? = null,
    @SerialName("country_name")
    val countryName: String? = null,
    @SerialName("flag_emoji")
    val flagEmoji: String? = null,
    @SerialName("gender")
    val gender: String? = null,
    @SerialName("bio")
    val bio: String? = null,
    @SerialName("language")
    val language: String? = null,
)

/**
 * `POST /api/users/profile` response. The Worker re-SELECTs the user
 * row after the update and returns it as `user`. Recovered from the
 * handler (the final SELECT + live broadcast); the exact success
 * envelope key was not read line-by-line — see the Part B report.
 */
@Serializable
data class SaveProfileResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("user")
    val user: UserProfile? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Rooms
// ---------------------------------------------------------------------------

/**
 * One room row from `GET /api/rooms` (and `GET /api/search`).
 *
 * Column list verified from the Worker's `listRooms()` SELECT:
 * `id, name, owner_user_id, seat_count, locked, vip_only,
 * country_code, display_id, avatar_key, party_mode, room_mode,
 * owner_name, online`. Field names here follow the Dart `RoomSummary`
 * class (`lib/app/app_state.dart`) — `vip_only` maps to
 * `vipOnlyLevel` (0 = open, 1 = VIP1+, 5 = VIP5+).
 */
@Serializable
data class RoomSummary(
    @SerialName("id")
    val id: String = "",
    @SerialName("display_id")
    val displayId: String? = null,
    @SerialName("name")
    val name: String = "",
    @SerialName("owner_name")
    val ownerName: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("online")
    @Serializable(with = FlexibleIntSerializer::class)
    val online: Int = 0,
    @SerialName("seat_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatCount: Int = 12,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("party_mode")
    val partyMode: String = "Friends-making Party",
    @SerialName("room_mode")
    val roomMode: String = "voice",
    @SerialName("vip_only")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipOnlyLevel: Int = 0,
    /** Extra Worker column (not in the Dart model): room locked flag. */
    @SerialName("locked")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val locked: Boolean = false,
    /** Extra Worker column (not in the Dart model): owner's country. */
    @SerialName("country_code")
    val countryCode: String? = null,
) {
    /**
     * Room number shown in the UI: ALWAYS the internal id
     * (Mr. Wrong, 2026-12-08 ~13:40 IST: "Andar ki id jaisi hi
     * dikhni chahiye"). The display id / public id / padded form is
     * NEVER shown — a second spelling of the same id is what made
     * one user look like two users. [displayId] stays on the model
     * for server parity; it is never used for display.
     */
    val roomNumber: String get() = id
}

/** `GET /api/rooms` response. Verified (Dart reads `['rooms']`). */
@Serializable
data class RoomListResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("rooms")
    val rooms: List<RoomSummary> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms` request. Verified (Dart `createRoomResult` + Worker). */
@Serializable
data class CreateRoomRequest(
    @SerialName("owner_user_id")
    val ownerUserId: String,
    @SerialName("owner_name")
    val ownerName: String,
    @SerialName("name")
    val name: String,
    @SerialName("seat_count")
    val seatCount: Int,
    @SerialName("party_mode")
    val partyMode: String = "Friends-making Party",
    @SerialName("room_mode")
    val roomMode: String = "voice",
    /** Worker accepts 0/1/5 (or true/false); 0 = open, 1 = VIP1+, 5 = VIP5+. */
    @SerialName("vip_only")
    val vipOnly: Int = 0,
)

/**
 * `POST /api/rooms` response. The room id equals the owner's public
 * ID number (Worker: `roomId = ownerPublicId`). Dart reads
 * `['room_id']`. Verified via the Dart call site.
 */
@Serializable
data class CreateRoomResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("room_id")
    val roomId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * One member row from `GET /api/rooms/{id}/members`.
 * Column list verified from the Worker's `loadRoomMemberRows()` SELECT.
 * `seat_index` is null when the member is in the room but not on a
 * seat; `mic_muted` is 0/1 in D1.
 */
@Serializable
data class RoomMember(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String? = null,
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("active_vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val activeVipLevel: Int = 0,
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("active_frame_id")
    val activeFrameId: String? = null,
    @SerialName("active_frame_asset_key")
    val activeFrameAssetKey: String? = null,
    @SerialName("active_vehicle_id")
    val activeVehicleId: String? = null,
    @SerialName("active_entry_id")
    val activeEntryId: String? = null,
    @SerialName("active_bubble_id")
    val activeBubbleId: String? = null,
    @SerialName("active_profile_card_id")
    val activeProfileCardId: String? = null,
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int? = null,
    @SerialName("mic_muted")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val micMuted: Boolean = false,
    @SerialName("joined_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val joinedAt: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    @SerialName("is_owner")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isOwner: Boolean = false,
    @SerialName("is_admin")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val isAdmin: Boolean = false,
    @SerialName("chat_banned")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val chatBanned: Boolean = false,
)

/** `GET /api/rooms/{id}/members` response. Verified (Dart reads `['members']`). */
@Serializable
data class RoomMembersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("members")
    val members: List<RoomMember> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Wallet
// ---------------------------------------------------------------------------

/**
 * `GET /api/wallet/{userId}` — the `wallet` object IS the user row
 * (Worker returns `ensureUser()` directly: id, public_id,
 * display_name, role, coins, diamonds, vip_level, avatar_key,
 * date_of_birth, country_code, country_name, flag_emoji, gender,
 * profile_setup_required, bio, age_change_count,
 * country_change_count, gender_change_count, language). Verified.
 * Reuses [UserProfile] so the two can never drift apart.
 */
@Serializable
data class WalletResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("wallet")
    val wallet: UserProfile? = null,
    @SerialName("ledger")
    val ledger: List<WalletLedgerEntry> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One `wallet_ledger` row. Verified from the Worker SELECT:
 * `id, kind, amount, balance_after, reference_id, created_at`.
 */
@Serializable
data class WalletLedgerEntry(
    @SerialName("id")
    val id: String? = null,
    @SerialName("kind")
    val kind: String? = null,
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0L,
    @SerialName("balance_after")
    @Serializable(with = FlexibleLongSerializer::class)
    val balanceAfter: Long? = null,
    @SerialName("reference_id")
    val referenceId: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * Role wallet detail (`GET /api/wallet/role-detail`).
 * Verified from `role_wallets.js` `roleWalletDetail()`: `{wallet_type,
 * balance_coins, status, banned, credential_set, transactions}`.
 * (Phase 1 scope: modelled for later phases; no Phase 1 endpoint
 * calls it yet.)
 */
@Serializable
data class RoleWallet(
    @SerialName("wallet_type")
    val walletType: String = "",
    @SerialName("balance_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val balanceCoins: Long = 0L,
    @SerialName("status")
    val status: String? = null,
    @SerialName("banned")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val banned: Boolean = false,
    @SerialName("credential_set")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val credentialSet: Boolean = false,
    @SerialName("transactions")
    val transactions: List<RoleWalletTransaction> = emptyList(),
)

/** One `role_wallet_ledger` row. Verified from `role_wallets.js`. */
@Serializable
data class RoleWalletTransaction(
    @SerialName("id")
    val id: String? = null,
    @SerialName("kind")
    val kind: String? = null,
    @SerialName("coin_amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinAmount: Long = 0L,
    @SerialName("coin_balance_after")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalanceAfter: Long? = null,
    @SerialName("counterparty_user_id")
    val counterpartyUserId: String? = null,
    @SerialName("counterparty_public_id")
    val counterpartyPublicId: String? = null,
    @SerialName("reference_id")
    val referenceId: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

// ---------------------------------------------------------------------------
// Gifts
// ---------------------------------------------------------------------------

/**
 * One gift-catalogue entry from `GET /api/gifts/catalog`.
 * Verified from `gift_catalog.js` (`BASE_GIFT_CATALOG`) + the Worker's
 * `loadPricedGiftCatalog()`, which spreads the catalog entry and
 * overrides `coin_cost` with the priced value and adds
 * `owner_price_override`:
 * `id, name, emoji, coin_cost, vip_level, category, svga_key,
 * asset_key` (+ `owner_price_override`).
 */
@Serializable
data class GiftCatalogEntry(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("emoji")
    val emoji: String? = null,
    @SerialName("coin_cost")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinCost: Long = 0L,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int = 0,
    @SerialName("category")
    val category: String? = null,
    @SerialName("svga_key")
    val svgaKey: String? = null,
    @SerialName("asset_key")
    val assetKey: String? = null,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
)

/** `GET /api/gifts/catalog` response. Verified (Dart reads `['gifts']`). */
@Serializable
data class GiftCatalogResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("gifts")
    val gifts: List<GiftCatalogEntry> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)
