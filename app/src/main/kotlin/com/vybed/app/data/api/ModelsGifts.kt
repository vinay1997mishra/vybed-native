package com.vybed.app.data.api

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Gifts / store / cosmetics / VIP models — Phase 9, group §2.4
 * (AUDIT §2.4).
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

/** Accepts a JSON number, a numeric string, or a double; garbage -> 0.0. */
object FlexibleDoubleSerializer : KSerializer<Double> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleDouble", PrimitiveKind.DOUBLE)

    override fun serialize(encoder: Encoder, value: Double) {
        encoder.encodeDouble(value)
    }

    override fun deserialize(decoder: Decoder): Double {
        val element = decoder.decodeSerializableValue(JsonElement.serializer())
        if (element is JsonNull) return 0.0
        val primitive = element as? JsonPrimitive ?: return 0.0
        primitive.doubleOrNull?.let { return it }
        primitive.longOrNull?.let { return it.toDouble() }
        return primitive.content.toDoubleOrNull() ?: 0.0
    }
}

// ---------------------------------------------------------------------------
// Send gift — POST /api/gifts/send
// ---------------------------------------------------------------------------

/**
 * `POST /api/gifts/send` request. Dart `sendGift` body, in order:
 * `room_id` (omitted for a DM gift — no room), `sender_user_id`,
 * `receiver_user_id`, `gift_id`, `coin_cost`, `count`,
 * `idempotency_key` (fresh per attempt; a retry of the same attempt
 * reuses the SAME key — Worker `transfer_idempotency.js` / gift-event
 * UNIQUE partial index on `idempotency_key`).
 *
 * ONE request: gift + sender coins cut + receiver diamonds (Worker
 * `index.js` gifts/send handler). The server re-prices the gift
 * (owner override + VIP discount — VIP8-13 10%, VIP14-17 20%, VIP18
 * 30% off), so `coin_cost` here is the listed price and the debited
 * amount is `gift_total_cost` in the response.
 *
 * `count` is REQUIRED here (no `= 1` default): `VybeDJson` leaves
 * `encodeDefaults` at its `false` default, so a default-valued field
 * would be dropped from the body — but Dart always sends `count`
 * (default 1). The interface keeps the `count = 1` default and passes
 * it explicitly, exactly like the other request models.
 */
@Serializable
data class SendGiftRequest(
    @SerialName("room_id")
    val roomId: String? = null,
    @SerialName("sender_user_id")
    val senderUserId: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("gift_id")
    val giftId: String,
    @SerialName("coin_cost")
    val coinCost: Long,
    @SerialName("count")
    val count: Int,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * The gift ribbon attached to a gift event/response
 * (`gift_ribbon_catalog.js` `giftRibbonForVipLevel`): `{tier, id,
 * name, asset_key, url, vip_level, kind}`. `kind` is `entry_effect`
 * for VIP1-18 (the sender's VIP entry effect) and `gift_ribbon` for
 * the VIP0/basic fallback; `vip_level` is the sender's own level.
 */
@Serializable
data class GiftRibbon(
    @SerialName("tier")
    val tier: String = "",
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("asset_key")
    val assetKey: String = "",
    @SerialName("url")
    val url: String? = null,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int = 0,
    @SerialName("kind")
    val kind: String = "",
)

/**
 * `POST /api/gifts/send` response. Success (`ok: true`) AND the
 * idempotent-duplicate shape (`duplicate: true` — a retry with the
 * same `idempotency_key` returns the original event instead of a
 * second gift) share this class: the duplicate carries the same
 * fields, minus `gift_list_price`, `gift_discount`, `gift_ribbon`,
 * `owner_price_override`, `sender_vip_level`, `cp_progress`,
 * `cp_state`, `progress_pending`.
 *
 * Dart call sites read: `sender_coin_balance`,
 * `receiver_diamond_balance`, `gift_count`, `gift_total_cost`,
 * `lucky_multiplier`, `lucky_win_coins`, `event_id`.
 */
@Serializable
data class SendGiftResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("event_id")
    val eventId: String? = null,
    /** Unit cost actually charged (after the VIP discount). */
    @SerialName("gift_cost")
    @Serializable(with = FlexibleLongSerializer::class)
    val giftCost: Long = 0,
    @SerialName("gift_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val giftCount: Int = 0,
    /** Total debited (unit cost x count). */
    @SerialName("gift_total_cost")
    @Serializable(with = FlexibleLongSerializer::class)
    val giftTotalCost: Long = 0,
    @SerialName("gift_list_price")
    @Serializable(with = FlexibleLongSerializer::class)
    val giftListPrice: Long = 0,
    /** VIP discount fraction actually applied (0 / 0.10 / 0.20 / 0.30). */
    @SerialName("gift_discount")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val giftDiscount: Double = 0.0,
    @SerialName("lucky_multiplier")
    @Serializable(with = FlexibleIntSerializer::class)
    val luckyMultiplier: Int = 0,
    @SerialName("lucky_win_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val luckyWinCoins: Long = 0,
    @SerialName("gift_name")
    val giftName: String? = null,
    @SerialName("sender_name")
    val senderName: String? = null,
    @SerialName("receiver_name")
    val receiverName: String? = null,
    @SerialName("sender_vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val senderVipLevel: Int = 0,
    @SerialName("gift_ribbon")
    val giftRibbon: GiftRibbon? = null,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("sender_coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val senderCoinBalance: Long? = null,
    @SerialName("receiver_diamond_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiverDiamondBalance: Long? = null,
    @SerialName("cp_progress")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val cpProgress: Double = 0.0,
    /** CP state object (`recordCpGiftProgress`); shape kept as JSON. */
    @SerialName("cp_state")
    val cpState: JsonObject? = null,
    @SerialName("progress_pending")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val progressPending: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Custom gifts — GET/POST /api/custom-gifts
// ---------------------------------------------------------------------------

/**
 * One `custom_gifts` row (`GET /api/custom-gifts` SELECT):
 * `id, user_id, name, asset_key, coin_cost, status, created_at,
 * updated_at`. The handler returns the caller's own gifts plus every
 * `approved` gift (200 max).
 */
@Serializable
data class CustomGiftRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("asset_key")
    val assetKey: String? = null,
    @SerialName("coin_cost")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinCost: Long = 0,
    @SerialName("status")
    val status: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0,
)

/** `GET /api/custom-gifts?user_id=` response: `{ok, gifts}`. */
@Serializable
data class CustomGiftsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("gifts")
    val gifts: List<CustomGiftRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Unique IDs — GET /api/unique-ids/catalog, POST /api/unique-ids/purchase
// ---------------------------------------------------------------------------

/**
 * One unique-ID catalog entry (`unique_id_store.js`
 * `BASE_UNIQUE_ID_CATALOG` + owner pricing spread):
 * `public_id, price_coins, duration_days, permanent, owner_price_override,
 * owner_free`. `duration_days` 0 = permanent.
 */
@Serializable
data class UniqueIdCatalogEntry(
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0,
    @SerialName("duration_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val durationDays: Int? = null,
    @SerialName("permanent")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val permanent: Boolean = false,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("owner_free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerFree: Boolean = false,
)

/** `GET /api/unique-ids/catalog` response: `{ok, unique_ids}`. */
@Serializable
data class UniqueIdCatalogResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("unique_ids")
    val uniqueIds: List<UniqueIdCatalogEntry> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/unique-ids/purchase` request. */
@Serializable
data class PurchaseUniqueIdRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("public_id")
    val publicId: String,
)

/** The `wallet` object in the unique-ID purchase response. */
@Serializable
data class PurchaseUniqueIdWallet(
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0,
    @SerialName("diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val diamonds: Long = 0,
)

/**
 * `POST /api/unique-ids/purchase` response: `{ok, public_id,
 * expires_at, wallet, price_coins, duration_days, free,
 * owner_price_override, vip}` (`expires_at` null = permanent).
 * The Dart screen reads `wallet.coins` / `wallet.diamonds` and then
 * refreshes VIP.
 */
@Serializable
data class PurchaseUniqueIdResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("public_id")
    val publicId: String? = null,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long? = null,
    @SerialName("wallet")
    val wallet: PurchaseUniqueIdWallet? = null,
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0,
    @SerialName("duration_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val durationDays: Int? = null,
    @SerialName("free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val free: Boolean = false,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("vip")
    val vip: VipStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Store cosmetics — GET /api/cosmetics/:userId,
// POST /api/cosmetics/{purchase,equip,unequip}
// ---------------------------------------------------------------------------

/**
 * One cosmetic catalog entry (`cosmetics.js` `COSMETIC_CATALOG` +
 * `vehicle_entry_animals.js` + owner pricing spread from
 * `ownerUserPricingForCatalog`: `price_coins, duration_days,
 * owner_price_override, owner_free`).
 *
 * Kinds: `frame`, `vehicle`, `profile_card`, `ring`,
 * `profile_background`, `entry`, `bubble`. Vehicle entries carry the
 * extra `emoji, category, rarity, style_id, video_file, video_key,
 * layout, backgroundTheme, colors, description` fields; frames carry
 * `animation_type, animation_ms`; `reward_only` items (rocket-chest
 * frames) cannot be bought (`reward_only_item`, 403).
 */
@Serializable
data class CosmeticCatalogItem(
    @SerialName("id")
    val id: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("emoji")
    val emoji: String? = null,
    @SerialName("category")
    val category: String? = null,
    @SerialName("rarity")
    val rarity: String? = null,
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0,
    @SerialName("min_vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val minVipLevel: Int = 0,
    @SerialName("duration_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val durationDays: Int? = null,
    @SerialName("tier")
    @Serializable(with = FlexibleIntSerializer::class)
    val tier: Int = 0,
    @SerialName("animation_type")
    val animationType: String? = null,
    @SerialName("animation_ms")
    @Serializable(with = FlexibleIntSerializer::class)
    val animationMs: Int = 0,
    @SerialName("reward_only")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val rewardOnly: Boolean = false,
    @SerialName("asset_key")
    val assetKey: String? = null,
    @SerialName("video_key")
    val videoKey: String? = null,
    @SerialName("glb_key")
    val glbKey: String? = null,
    @SerialName("media_type")
    val mediaType: String? = null,
    @SerialName("style_id")
    val styleId: String? = null,
    @SerialName("video_file")
    val videoFile: String? = null,
    /** Vehicle layout object (`{anchor, heightFraction}`); kept as JSON. */
    @SerialName("layout")
    val layout: JsonObject? = null,
    @SerialName("backgroundTheme")
    val backgroundTheme: String? = null,
    @SerialName("colors")
    val colors: List<String> = emptyList(),
    @SerialName("description")
    val description: String? = null,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("owner_free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerFree: Boolean = false,
)

/**
 * One owned cosmetic row (`cosmetics.js` `ownedCosmetics`:
 * `user_cosmetics` + `user_props`):
 * `item_id, kind, acquired_at, expires_at, active` (D1 0/1).
 * Dart `refreshCosmetics` reads `active` (true or "1") + `kind` +
 * `item_id`, and `asset_key` from the catalog for the active frame.
 */
@Serializable
data class OwnedCosmeticRow(
    @SerialName("item_id")
    val itemId: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("acquired_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val acquiredAt: Long = 0,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0,
    @SerialName("active")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = false,
)

/** `GET /api/cosmetics/:userId` response: `{ok, items, owned}`. */
@Serializable
data class CosmeticsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("items")
    val items: List<CosmeticCatalogItem> = emptyList(),
    @SerialName("owned")
    val owned: List<OwnedCosmeticRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/cosmetics/purchase` request. `recipient_user_id` only
 * when gifting the item to someone else (defaults to the buyer).
 * NOTE — Dart parity: the Flutter client sends NO `idempotency_key`
 * on this call (the Worker dedups via the `already_owned` check +
 * refund instead), so neither does this client.
 */
@Serializable
data class PurchaseCosmeticRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("item_id")
    val itemId: String,
    @SerialName("recipient_user_id")
    val recipientUserId: String? = null,
)

/**
 * `POST /api/cosmetics/purchase` response: `{ok, item_id, kind,
 * coin_balance, price_coins, free, owner_price_override, expires_at,
 * recipient_user_id}`. The `vip_level_required` error also carries
 * `required_level`.
 */
@Serializable
data class PurchaseCosmeticResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("item_id")
    val itemId: String? = null,
    @SerialName("kind")
    val kind: String? = null,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long? = null,
    @SerialName("price_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val priceCoins: Long = 0,
    @SerialName("free")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val free: Boolean = false,
    @SerialName("owner_price_override")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ownerPriceOverride: Boolean = false,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long? = null,
    @SerialName("recipient_user_id")
    val recipientUserId: String? = null,
    @SerialName("required_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val requiredLevel: Int? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/cosmetics/equip` and `POST /api/cosmetics/unequip` request. */
@Serializable
data class EquipCosmeticRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("item_id")
    val itemId: String,
)

/**
 * `POST /api/cosmetics/equip` / `unequip` response: `{ok, item_id,
 * kind}`. The equip `vip_level_required` error also carries
 * `required_level`.
 */
@Serializable
data class EquipCosmeticResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("item_id")
    val itemId: String? = null,
    @SerialName("kind")
    val kind: String? = null,
    @SerialName("required_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val requiredLevel: Int? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// VIP — GET /api/vip/:userId, daily-reward, preferences, unique-id, say-hi
// ---------------------------------------------------------------------------

/**
 * One VIP visual (`index.js` `vipVisualsForLevel` `find()` shape):
 * `id, kind, name, asset_key, video_key, glb_key, media_type,
 * animation_type, animation_ms`. The tag/medal/scenic-banner/badge
 * visuals come from their own catalogs in the same shape.
 */
@Serializable
data class VipVisual(
    @SerialName("id")
    val id: String = "",
    @SerialName("kind")
    val kind: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("asset_key")
    val assetKey: String = "",
    @SerialName("video_key")
    val videoKey: String = "",
    @SerialName("glb_key")
    val glbKey: String = "",
    @SerialName("media_type")
    val mediaType: String = "",
    @SerialName("animation_type")
    val animationType: String = "",
    @SerialName("animation_ms")
    @Serializable(with = FlexibleIntSerializer::class)
    val animationMs: Int = 0,
)

/**
 * The `visuals` object on `GET /api/vip/:userId` (only when the VIP
 * is active; `{}` when inactive, level < 1, or no visual for a slot).
 */
@Serializable
data class VipVisuals(
    @SerialName("frame")
    val frame: VipVisual? = null,
    @SerialName("chat_box")
    val chatBox: VipVisual? = null,
    @SerialName("entry_effect")
    val entryEffect: VipVisual? = null,
    @SerialName("vip_banner")
    val vipBanner: VipVisual? = null,
    @SerialName("vehicle_entry")
    val vehicleEntry: VipVisual? = null,
    @SerialName("mini_profile_panel")
    val miniProfilePanel: VipVisual? = null,
    @SerialName("vip_tag")
    val vipTag: VipVisual? = null,
    @SerialName("vip_medal")
    val vipMedal: VipVisual? = null,
    @SerialName("vip_scenic_banner")
    val vipScenicBanner: VipVisual? = null,
    @SerialName("profile_card_anim")
    val profileCardAnim: VipVisual? = null,
    @SerialName("vip_badge")
    val vipBadge: VipVisual? = null,
)

/**
 * The VIP status object (`vip_store.js` `getVipStatus` payload +
 * `vip_policy.js` `vipCapabilities` spread, plus the temporary-grant
 * fields when a grant lifts the effective level).
 *
 * Dart `refreshVip` reads: `level`, `exp_balance`,
 * `total_received_coins`, `active_until`. The capabilities drive the
 * privilege gates (`customer_service_enabled` = VIP9+ for support
 * tickets, `free_say_hi_remaining` = 4 per VIP cycle, VIP5+).
 * `friend_limit` is null while VIP is active (unlimited) and 300
 * otherwise. `exp_multiplier` / `coins_bonus_pct` /
 * `gift_discount_pct` are fractions (1.1 / 0.05 / 0.10 …).
 */
@Serializable
data class VipStatus(
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
    @SerialName("exp_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val expBalance: Long = 0,
    @SerialName("total_received_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalReceivedCoins: Long = 0,
    @SerialName("active_until")
    @Serializable(with = FlexibleLongSerializer::class)
    val activeUntil: Long? = null,
    @SerialName("active")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = false,
    @SerialName("custom_id")
    val customId: String? = null,
    @SerialName("custom_id_expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val customIdExpiresAt: Long? = null,
    @SerialName("preferences")
    val preferences: Map<String, Boolean> = emptyMap(),
    @SerialName("free_say_hi_remaining")
    @Serializable(with = FlexibleIntSerializer::class)
    val freeSayHiRemaining: Int = 0,
    @SerialName("free_say_hi_max_words")
    @Serializable(with = FlexibleIntSerializer::class)
    val freeSayHiMaxWords: Int = 30,
    @SerialName("exp_multiplier")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val expMultiplier: Double = 1.0,
    @SerialName("coins_bonus_pct")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val coinsBonusPct: Double = 0.0,
    @SerialName("gift_discount_pct")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val giftDiscountPct: Double = 0.0,
    @SerialName("friend_bonus")
    @Serializable(with = FlexibleIntSerializer::class)
    val friendBonus: Int = 0,
    @SerialName("friend_limit")
    @Serializable(with = FlexibleIntSerializer::class)
    val friendLimit: Int? = null,
    @SerialName("friends_unlimited")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val friendsUnlimited: Boolean = false,
    @SerialName("exclusive_gifts_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val exclusiveGiftsEnabled: Boolean = false,
    @SerialName("exclusive_mic_emoticon_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val exclusiveMicEmoticonEnabled: Boolean = false,
    @SerialName("honorary_title_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val honoraryTitleEnabled: Boolean = false,
    @SerialName("room_seat_limit")
    @Serializable(with = FlexibleIntSerializer::class)
    val roomSeatLimit: Int = 12,
    @SerialName("room_background_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val roomBackgroundEnabled: Boolean = false,
    @SerialName("picture_welcome_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val pictureWelcomeEnabled: Boolean = false,
    @SerialName("red_envelope_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val redEnvelopeEnabled: Boolean = false,
    @SerialName("room_images_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val roomImagesEnabled: Boolean = false,
    @SerialName("customer_service_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val customerServiceEnabled: Boolean = false,
    @SerialName("seat_protection_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val seatProtectionEnabled: Boolean = false,
    @SerialName("kick_protection_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val kickProtectionEnabled: Boolean = false,
    @SerialName("message_retention_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val messageRetentionDays: Int = 0,
    @SerialName("show_id_style_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val showIdStyleLevel: Int = 0,
    @SerialName("nickname_light_enabled")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val nicknameLightEnabled: Boolean = false,
    @SerialName("entrance_vehicle_tier")
    @Serializable(with = FlexibleIntSerializer::class)
    val entranceVehicleTier: Int = 0,
    @SerialName("validity_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val validityDays: Int = 30,
    /** Temporary-grant fields (welcome pack / first recharge). */
    @SerialName("grant_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val grantLevel: Int? = null,
    @SerialName("grant_expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val grantExpiresAt: Long? = null,
    @SerialName("grant_source")
    val grantSource: String? = null,
    /** `GET /api/vip/:userId` only: visuals for the active level. */
    @SerialName("visuals")
    val visuals: VipVisuals? = null,
)

/** `GET /api/vip/:userId` response: `{ok, vip}`. */
@Serializable
data class VipStatusResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("vip")
    val vip: VipStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * VIP daily reward — GET status + POST claim share this class
 * (`vip_daily_rewards.js`). Status: `{ok, eligible, active, level,
 * amount_coins, claimed_today, claimed_coins, day}`. Claim adds
 * `duplicate, reward, coin_balance` (and spreads the fresh status
 * after them). VIP5+ only, once per UTC day, server-idempotent
 * (`vip-daily-reward:<user>:<day>` ledger reference).
 *
 * Dart reads: `eligible`, `amount_coins`, `claimed_today`,
 * `claimed_coins` (status); `ok`, `error`, `reward`, `coin_balance`
 * (claim).
 */
@Serializable
data class VipDailyRewardResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("eligible")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val eligible: Boolean = false,
    @SerialName("active")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val active: Boolean = false,
    @SerialName("level")
    @Serializable(with = FlexibleIntSerializer::class)
    val level: Int = 0,
    @SerialName("amount_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val amountCoins: Long = 0,
    @SerialName("claimed_today")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimedToday: Boolean = false,
    @SerialName("claimed_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val claimedCoins: Long = 0,
    @SerialName("day")
    @Serializable(with = FlexibleLongSerializer::class)
    val day: Long = 0,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("reward")
    @Serializable(with = FlexibleLongSerializer::class)
    val reward: Long = 0,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/vip/:userId/preferences` request (`key`, `enabled`). */
@Serializable
data class UpdateVipPreferenceRequest(
    @SerialName("key")
    val key: String,
    @SerialName("enabled")
    val enabled: Boolean,
)

/** `POST /api/vip/:userId/preferences` response: `{ok, vip}`. */
@Serializable
data class VipPreferenceResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("vip")
    val vip: VipStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/vip/:userId/unique-id` request (VIP15+, 3–20 chars). */
@Serializable
data class ChangeVipUniqueIdRequest(
    @SerialName("custom_id")
    val customId: String,
)

/**
 * `POST /api/vip/:userId/unique-id` response: `{ok, custom_id, vip}`.
 * Dart reads `custom_id` and then refreshes VIP.
 */
@Serializable
data class ChangeVipUniqueIdResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("custom_id")
    val customId: String? = null,
    @SerialName("vip")
    val vip: VipStatus? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/vip/:userId/say-hi` request (VIP5+, max 30 words). */
@Serializable
data class SendVipSayHiRequest(
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("message")
    val message: String,
)

/** The `usage` object in the Say-Hi response (`vip_actions.js`). */
@Serializable
data class SayHiUsage(
    @SerialName("used")
    @Serializable(with = FlexibleIntSerializer::class)
    val used: Int = 0,
    @SerialName("remaining")
    @Serializable(with = FlexibleIntSerializer::class)
    val remaining: Int = 0,
    @SerialName("max_words")
    @Serializable(with = FlexibleIntSerializer::class)
    val maxWords: Int = 30,
    @SerialName("message_id")
    val messageId: String? = null,
)

/**
 * `POST /api/vip/:userId/say-hi` response: `{ok, usage}`. Dart reads
 * `usage.remaining` into the free-Say-Hi counter.
 */
@Serializable
data class VipSayHiResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("usage")
    val usage: SayHiUsage? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// VIP support tickets — GET/POST /api/vip/:userId/support-tickets[/...]
// ---------------------------------------------------------------------------

/**
 * One `vip_support_tickets` row (list + detail SELECT):
 * `id, subject, status, created_at, updated_at`. VIP9+ only
 * (`vip9_required_for_support`, 403).
 */
@Serializable
data class VipSupportTicketRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("subject")
    val subject: String = "",
    @SerialName("status")
    val status: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0,
)

/** `GET /api/vip/:userId/support-tickets` response: `{ok, tickets}`. */
@Serializable
data class VipSupportTicketsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("tickets")
    val tickets: List<VipSupportTicketRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/vip/:userId/support-tickets` request. */
@Serializable
data class CreateVipSupportTicketRequest(
    @SerialName("subject")
    val subject: String,
    @SerialName("message")
    val message: String,
)

/**
 * `POST /api/vip/:userId/support-tickets` response: `{ok, ticket_id}`.
 * Dart returns the `ticket_id` string (null on failure).
 */
@Serializable
data class CreateVipSupportTicketResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("ticket_id")
    val ticketId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One `vip_support_messages` row: `id, sender_type, body, created_at`. */
@Serializable
data class VipSupportMessageRow(
    @SerialName("id")
    val id: String = "",
    @SerialName("sender_type")
    val senderType: String = "",
    @SerialName("body")
    val body: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0,
)

/**
 * `GET /api/vip/:userId/support-tickets/:ticketId` response:
 * `{ok, ticket, messages}`.
 */
@Serializable
data class VipSupportTicketResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("ticket")
    val ticket: VipSupportTicketRow? = null,
    @SerialName("messages")
    val messages: List<VipSupportMessageRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST .../support-tickets/:ticketId/reply` request. */
@Serializable
data class ReplyVipSupportTicketRequest(
    @SerialName("message")
    val message: String,
)
