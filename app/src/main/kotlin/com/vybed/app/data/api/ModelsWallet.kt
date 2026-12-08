package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wallet / coins / diamonds / rewards models — Phase 9, group §2.5
 * (AUDIT §2.5).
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
 *
 * Money calls in this group (`roleWalletCoinTransfer`,
 * `coinSellerTransfer`, `withdrawInviteDollars`) carry a fresh
 * `idempotency_key` per attempt (`ApiClient.newIdempotencyKey`); a
 * retry of the same attempt reuses the SAME key, so the Worker
 * returns the original transfer instead of moving the money twice.
 *
 * Welcome pack: there is NO welcome-pack endpoint. The pack is
 * derived in Dart (`app_state.dart`) from the VIP status:
 * `vip.grant_source == 'welcome_pack'` (+ `grant_expires_at`) — it
 * is already covered by the §2.4 `vipStatus` model, so nothing is
 * ported here.
 */

// ---------------------------------------------------------------------------
// Recharge providers — GET /api/recharge-providers
// ---------------------------------------------------------------------------

/**
 * `GET /api/recharge-providers` response: `{ok, providers}`.
 * Verified from `index.js`: the Worker SELECTs `coin_seller` /
 * `merchant` users (`id, public_id, display_name, avatar_key, role`),
 * `public_id` replaced by `'Hidden'` when the owner set
 * `invisible_id`, ordered sellers first, LIMIT 200.
 */
@Serializable
data class RechargeProvidersResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("providers")
    val providers: List<RechargeProvider> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One recharge provider row (a coin seller or a merchant). */
@Serializable
data class RechargeProvider(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("role")
    val role: String = "",
)

// ---------------------------------------------------------------------------
// Play Billing packs + verify — GET /api/play/packs, POST /api/play/verify
// ---------------------------------------------------------------------------

/**
 * `GET /api/play/packs` response: `{ok, packs,
 * first_recharge_available}`. Verified from `index.js` +
 * `play_billing.js` `PLAY_PACKS`: `coins_8000000` $1 → 8,000,000
 * coins, `coins_16000000` $2, `coins_40000000` $5, `coins_80000000`
 * $10 ($1 = ₹110 in Play Console; `usd_value` is what the 150 EXP
 * per $1 rule is based on).
 */
@Serializable
data class PlayPacksResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("packs")
    val packs: List<PlayPack> = emptyList(),
    @SerialName("first_recharge_available")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val firstRechargeAvailable: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** One Play Billing pack (server truth; the Dart static fallback list in `play_billing.dart` mirrors it). */
@Serializable
data class PlayPack(
    @SerialName("product_id")
    val productId: String = "",
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("usd_value")
    @Serializable(with = FlexibleIntSerializer::class)
    val usdValue: Int = 0,
)

/**
 * `POST /api/play/verify` request. DART-PARITY QUIRK: the body uses
 * camelCase keys (`productId`, `purchaseToken`) — the Worker reads
 * `body.productId` / `body.purchaseToken` — unlike every other
 * endpoint in this file, which uses snake_case.
 */
@Serializable
data class VerifyPlayPurchaseRequest(
    @SerialName("productId")
    val productId: String,
    @SerialName("purchaseToken")
    val purchaseToken: String,
)

/**
 * `POST /api/play/verify` response: `{ok, duplicate,
 * coins_credited, bonus_coins, exp_awarded, vip_level,
 * first_recharge}`. Verified from `play_billing.js`
 * `verifyPlayPurchase()`: a repeat verify of a granted token returns
 * the stored result with `duplicate: true` and credits nothing
 * twice; the first recharge doubles the coins (`bonus_coins` ==
 * pack coins) + grants VIP1 for 10 days. Error codes:
 * `invalid_product`, `invalid_purchase_token`, `play_not_configured`
 * (503), `purchase_token_owner_mismatch` / `purchase_processing`
 * (409), `purchase_verification_failed`, `purchase_canceled`,
 * `purchase_not_completed`, `purchase_refunded`, `user_not_found`.
 *
 * VERIFY-BEFORE-CONSUME (Dart `play_billing.dart` rule, ported):
 * the caller must only complete (consume) the Play purchase when
 * this returns `ok == true`. The Worker itself also consumes on
 * Google after granting, but the local purchase must never be
 * consumed on an unverified / failed result.
 */
@Serializable
data class VerifyPlayPurchaseResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("coins_credited")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsCredited: Long = 0L,
    @SerialName("bonus_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val bonusCoins: Long = 0L,
    @SerialName("exp_awarded")
    @Serializable(with = FlexibleLongSerializer::class)
    val expAwarded: Long = 0L,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int = 0,
    @SerialName("first_recharge")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val firstRecharge: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Coin / diamond histories — GET /api/wallet/coins/history,
// GET /api/wallet/diamonds/history
// ---------------------------------------------------------------------------

/**
 * `GET /api/wallet/coins/history` response: `{ok, current_coins,
 * gifts, seller_received}`. Verified from `index.js`: `gifts` are
 * the last 200 sent gifts (`gift_events` where the user is the
 * sender, `coin_cost AS coins`); `seller_received` are the last 200
 * `wallet_ledger` rows of kind `coin_seller_received` /
 * `merchant_received` (coins that landed in a role wallet).
 */
@Serializable
data class CoinsHistoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("current_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val currentCoins: Long = 0L,
    @SerialName("gifts")
    val gifts: List<WalletGiftHistoryRow> = emptyList(),
    @SerialName("seller_received")
    val sellerReceived: List<WalletSellerReceivedRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `GET /api/wallet/diamonds/history` response: `{ok,
 * current_diamonds, gifts, conversions}`. Verified from `index.js`:
 * `gifts` are the last 200 received gifts (`gift_events` where the
 * user is the receiver, `coin_cost AS diamonds`); `conversions` are
 * the last 200 `diamond_conversions` rows.
 */
@Serializable
data class DiamondsHistoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("current_diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val currentDiamonds: Long = 0L,
    @SerialName("gifts")
    val gifts: List<WalletGiftHistoryRow> = emptyList(),
    @SerialName("conversions")
    val conversions: List<DiamondConversionRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * One gift row of either history. The two endpoints SELECT the same
 * columns under different aliases — the coins history names the
 * RECEIVER (`receiver_name`, `receiver_public_id`,
 * `receiver_user_id`, `coin_cost AS coins`) and the diamonds history
 * names the SENDER (`sender_name`, `sender_public_id`,
 * `sender_user_id`, `coin_cost AS diamonds`) — so both sides are
 * modelled, each defaulting to absent.
 */
@Serializable
data class WalletGiftHistoryRow(
    @SerialName("id")
    val id: String? = null,
    @SerialName("gift_id")
    val giftId: String? = null,
    @SerialName("receiver_name")
    val receiverName: String? = null,
    @SerialName("receiver_public_id")
    val receiverPublicId: String? = null,
    @SerialName("receiver_user_id")
    val receiverUserId: String? = null,
    @SerialName("sender_name")
    val senderName: String? = null,
    @SerialName("sender_public_id")
    val senderPublicId: String? = null,
    @SerialName("sender_user_id")
    val senderUserId: String? = null,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val diamonds: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * One `wallet_ledger` row of kind `coin_seller_received` /
 * `merchant_received`, as returned by the coins history.
 * `wallet_type` is `'merchant'` for `merchant_received`, else
 * `'coin_seller'`.
 */
@Serializable
data class WalletSellerReceivedRow(
    @SerialName("id")
    val id: String? = null,
    @SerialName("kind")
    val kind: String? = null,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("reference_id")
    val referenceId: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("wallet_type")
    val walletType: String? = null,
)

/** One `diamond_conversions` row (`id, diamonds, coins, rate, created_at`). */
@Serializable
data class DiamondConversionRow(
    @SerialName("id")
    val id: String? = null,
    @SerialName("diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val diamonds: Long = 0L,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rate: Double = 0.0,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

// ---------------------------------------------------------------------------
// Diamond convert — POST /api/wallet/diamonds/convert
// ---------------------------------------------------------------------------

/** `POST /api/wallet/diamonds/convert` request: `{user_id, diamonds}`. */
@Serializable
data class ConvertDiamondsRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("diamonds")
    val diamonds: Long,
)

/**
 * `POST /api/wallet/diamonds/convert` response: `{ok,
 * conversion_id, diamonds, coins, current_diamonds, current_coins,
 * rate}`. Verified from `index.js`: the rate is a fixed 0.6 and the
 * amount MUST be a multiple of 5 (5 diamonds = 3 coins), else
 * `diamonds_must_be_multiple_of_5` (400); `invalid_diamond_amount`
 * (400) for a non-positive amount; `insufficient_diamonds` (409)
 * when the guarded batch finds too few diamonds.
 */
@Serializable
data class ConvertDiamondsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("conversion_id")
    val conversionId: String? = null,
    @SerialName("diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val diamonds: Long = 0L,
    @SerialName("coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val coins: Long = 0L,
    @SerialName("current_diamonds")
    @Serializable(with = FlexibleLongSerializer::class)
    val currentDiamonds: Long = 0L,
    @SerialName("current_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val currentCoins: Long = 0L,
    @SerialName("rate")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val rate: Double = 0.0,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Role wallets — GET /api/wallet/role-detail,
// POST /api/wallet/role-credential, POST /api/wallet/role-coins/transfer,
// POST /api/wallet/coin-seller-transfer
// ---------------------------------------------------------------------------

/**
 * `GET /api/wallet/role-detail` response: `{ok, wallet}`. The
 * `wallet` object is the `RoleWallet` already modelled in
 * `Models.kt` (verified from `role_wallets.js`
 * `roleWalletDetail()`: `{wallet_type, balance_coins, status,
 * banned, credential_set, transactions}`). Errors: 403
 * `<type>_role_required` when the user's role is not the wallet
 * type (platform_owner excepted).
 */
@Serializable
data class RoleWalletDetailResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("wallet")
    val wallet: RoleWallet? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/wallet/role-credential` request: `{user_id,
 * wallet_type, credential, old_credential?}`. Verified from
 * `index.js`: a `coin_seller` credential must be exactly 4 digits
 * (the PIN), any other wallet type (`merchant`) needs 6–32 chars;
 * changing an already-set credential requires `old_credential`
 * (else 403 `old_credential_required`).
 */
@Serializable
data class SetRoleWalletCredentialRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("wallet_type")
    val walletType: String,
    @SerialName("credential")
    val credential: String,
    @SerialName("old_credential")
    val oldCredential: String? = null,
)

/** `POST /api/wallet/role-credential` response: `{ok, wallet_type}`. */
@Serializable
data class RoleWalletCredentialResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("wallet_type")
    val walletType: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/wallet/role-coins/transfer` request: `{user_id,
 * wallet_type, receiver_user_id, receiver_wallet_type?, coins,
 * credential, idempotency_key}`. `receiver_wallet_type` is
 * `'normal'` (a user's normal wallet) or `'coin_seller'` (a coin
 * seller's seller wallet — merchant senders only); a seller wallet
 * sends only to a normal wallet. Money call: fresh
 * `idempotency_key` per attempt.
 */
@Serializable
data class RoleWalletCoinTransferRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("wallet_type")
    val walletType: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("receiver_wallet_type")
    val receiverWalletType: String? = null,
    @SerialName("coins")
    val coins: Long,
    @SerialName("credential")
    val credential: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/wallet/coin-seller-transfer` request (legacy route,
 * same shared orchestration as `role-coins/transfer`):
 * `{seller_user_id, receiver_user_id, coins, pin,
 * idempotency_key}`. The PIN must be 4 digits, else 403
 * `coin_seller_pin_required`. Money call: fresh `idempotency_key`
 * per attempt.
 */
@Serializable
data class CoinSellerTransferRequest(
    @SerialName("seller_user_id")
    val sellerUserId: String,
    @SerialName("receiver_user_id")
    val receiverUserId: String,
    @SerialName("coins")
    val coins: Long,
    @SerialName("pin")
    val pin: String,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * VIP EXP award attached to a role-wallet transfer
 * (`vip_store.js` `awardSellerVipExp`): `{vip, awarded_exp,
 * multiplier, exp_boost, level_up, previous_level, new_level,
 * duplicate?}`. `vip` is the full VIP status payload (same shape
 * as §2.4 `VipStatus`). The award is idempotent on the transfer id,
 * so a retried transfer returns the stored award.
 */
@Serializable
data class VipExpAward(
    @SerialName("vip")
    val vip: VipStatus? = null,
    @SerialName("awarded_exp")
    @Serializable(with = FlexibleLongSerializer::class)
    val awardedExp: Long = 0L,
    @SerialName("multiplier")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val multiplier: Double = 0.0,
    @SerialName("exp_boost")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val expBoost: Double = 0.0,
    @SerialName("level_up")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val levelUp: Boolean = false,
    @SerialName("previous_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val previousLevel: Int = 0,
    @SerialName("new_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val newLevel: Int = 0,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
)

/**
 * Referral-dollar commission attached to a role-wallet transfer
 * (`invite_rewards.js` `recordRechargeInviteCommission`): the
 * receiver's inviter earns 5% of the transfer in dollars (a seller
 * transfer counts as a recharge; transfers under 80,000 coins round
 * to $0 and earn nothing). `applied: false` carries a `reason`
 * (`no_inviter`, `window_expired`, `commission_rounds_to_zero`).
 */
@Serializable
data class InviteDollarCommission(
    @SerialName("applied")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val applied: Boolean = false,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("inviter_user_id")
    val inviterUserId: String? = null,
    @SerialName("invitee_user_id")
    val inviteeUserId: String? = null,
    @SerialName("source_purchase_token")
    val sourcePurchaseToken: String? = null,
    @SerialName("recharge_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val rechargeUsdCents: Long = 0L,
    @SerialName("commission_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val commissionUsdCents: Long = 0L,
    @SerialName("rate_bps")
    @Serializable(with = FlexibleIntSerializer::class)
    val rateBps: Int = 0,
    @SerialName("rate_percent")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val ratePercent: Double = 0.0,
    @SerialName("reason")
    val reason: String? = null,
)

/**
 * Response of both role-wallet transfer routes
 * (`role-coins/transfer` and the legacy `coin-seller-transfer` —
 * they share `runRoleTransfer` in `index.js`): `{ok, duplicate?,
 * transfer_id, sender_role_coin_balance, receiver_wallet_type,
 * receiver_coin_balance?, receiver_role_coin_balance?,
 * coins_bonus, vip_award?, invite_dollar_commission?, warnings?}`.
 * `receiver_coin_balance` is set when the coins land in a normal
 * wallet, `receiver_role_coin_balance` when they land in a seller
 * wallet. `coins_bonus` is the VIP purchase bonus (VIP5-10 +5%,
 * VIP11-15 +10%, VIP16-18 +20% — normal-wallet receipts only).
 * `duplicate: true` means the idempotency key was already used and
 * this is the stored original result. A completed transfer whose
 * extras failed still returns `ok: true` with a `warnings` entry
 * (`vip_exp_failed` / `invite_dollar_commission_failed`) — the
 * money moved; the award is recovered by retrying the same key.
 * Error codes: `invalid_coin_amount`, `invalid_receiver`,
 * `invalid_receiver_wallet`, `receiver_not_found`,
 * `receiver_not_coin_seller`, `insufficient_role_wallet_coins`,
 * `invalid_wallet_credential` / `wallet_credential_locked` (403 —
 * 5 failed PIN attempts lock the PIN for 15 minutes),
 * `wallet_credential_not_set` (403), `duplicate_transfer_in_progress`
 * (409).
 */
@Serializable
data class RoleWalletTransferResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("transfer_id")
    val transferId: String? = null,
    @SerialName("sender_role_coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val senderRoleCoinBalance: Long? = null,
    @SerialName("receiver_wallet_type")
    val receiverWalletType: String? = null,
    @SerialName("receiver_coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiverCoinBalance: Long? = null,
    @SerialName("receiver_role_coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiverRoleCoinBalance: Long? = null,
    @SerialName("coins_bonus")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsBonus: Long = 0L,
    @SerialName("vip_award")
    val vipAward: VipExpAward? = null,
    @SerialName("invite_dollar_commission")
    val inviteDollarCommission: InviteDollarCommission? = null,
    @SerialName("warnings")
    val warnings: List<String> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Weekly sign-in — GET/POST /api/rewards/weekly-signin
// ---------------------------------------------------------------------------

/**
 * `GET /api/rewards/weekly-signin` response: `{ok, current_day,
 * claimed_through, claimed_today, can_claim, rewards}`. Verified
 * from `index.js` `weeklySignInStatus()`: a missed day resets the
 * streak to day 1; claiming day 7 restarts the cycle at day 1.
 * `rewards` is the server-authoritative 7-day list
 * (`WEEKLY_SIGN_IN_REWARDS` — 1,000,000 / 700,000 / 1,000,000 /
 * 1,200,000 / 1,000,000 / 1,400,000 / 2,000,000 coins, set
 * 2026-12-06; the older 70k/90k/… values in AUDIT §2.5 are stale).
 */
@Serializable
data class WeeklySignInResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("current_day")
    @Serializable(with = FlexibleIntSerializer::class)
    val currentDay: Int = 1,
    @SerialName("claimed_through")
    @Serializable(with = FlexibleIntSerializer::class)
    val claimedThrough: Int = 0,
    @SerialName("claimed_today")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimedToday: Boolean = false,
    @SerialName("can_claim")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val canClaim: Boolean = false,
    @SerialName("rewards")
    val rewards: List<Long> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rewards/weekly-signin` request: `{user_id}`. */
@Serializable
data class ClaimWeeklySignInRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/rewards/weekly-signin` response: the claim result
 * (`reward`, `claimed_day`, `receipt_day`, `receipt_reward`,
 * `coin_balance`, `duplicate`) spread over the fresh status
 * (`current_day`, `claimed_through`, `claimed_today`, `can_claim`,
 * `rewards`). Verified from `index.js` `claimWeeklySignIn()`:
 * claiming twice in one day returns `ok: true, duplicate: true,
 * reward: 0` — never an error. DART-PARITY QUIRK: the Dart client
 * maps an `already_claimed_today` error, but the Worker never sends
 * it (the duplicate-success shape above is the real contract).
 */
@Serializable
data class WeeklySignInClaimResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("reward")
    @Serializable(with = FlexibleLongSerializer::class)
    val reward: Long = 0L,
    @SerialName("claimed_day")
    @Serializable(with = FlexibleIntSerializer::class)
    val claimedDay: Int = 0,
    @SerialName("receipt_day")
    @Serializable(with = FlexibleIntSerializer::class)
    val receiptDay: Int = 0,
    @SerialName("receipt_reward")
    @Serializable(with = FlexibleLongSerializer::class)
    val receiptReward: Long = 0L,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long = 0L,
    @SerialName("current_day")
    @Serializable(with = FlexibleIntSerializer::class)
    val currentDay: Int = 1,
    @SerialName("claimed_through")
    @Serializable(with = FlexibleIntSerializer::class)
    val claimedThrough: Int = 0,
    @SerialName("claimed_today")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimedToday: Boolean = false,
    @SerialName("can_claim")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val canClaim: Boolean = false,
    @SerialName("rewards")
    val rewards: List<Long> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Mine tasks — GET /api/tasks, POST /api/tasks/claim
// ---------------------------------------------------------------------------

/**
 * `GET /api/tasks` response: `{ok, tasks}`. Verified from
 * `tinni_social.js` `taskState()` (shared by the VybeD route):
 * five fixed tasks — `profile_complete` (100), `follow_one`
 * (100), `enter_room` (100), `send_gift` (200), `join_family`
 * (300) — each with `completed` (server-derived) and `claimed`.
 */
@Serializable
data class MineTasksResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("tasks")
    val tasks: List<MineTask> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** One Mine task. */
@Serializable
data class MineTask(
    @SerialName("id")
    val id: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("reward_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val rewardCoins: Long = 0L,
    @SerialName("completed")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val completed: Boolean = false,
    @SerialName("claimed")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimed: Boolean = false,
)

/** `POST /api/tasks/claim` request: `{user_id, task_id}`. */
@Serializable
data class ClaimMineTaskRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("task_id")
    val taskId: String,
)

/**
 * `POST /api/tasks/claim` response: `{ok, task, tasks,
 * coin_balance}`. Verified from `tinni_social.js` `claimTask()`:
 * the claimed task (now `claimed: true`), the refreshed task list,
 * and the post-claim coin balance. Errors: `task_not_found`,
 * `task_not_complete`, `task_already_claimed` (400).
 */
@Serializable
data class ClaimMineTaskResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("task")
    val task: MineTask? = null,
    @SerialName("tasks")
    val tasks: List<MineTask> = emptyList(),
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Invite / referral — GET /api/invite/summary, POST /api/invite/bind,
// POST /api/invite/withdraw
// ---------------------------------------------------------------------------

/**
 * `GET /api/invite/summary` response: `{ok, ...summary,
 * invite_link}`. Verified from `invite_rewards.js`
 * `inviteRewardSummary()` + the `index.js` handler, which spreads
 * the summary and appends `invite_link` (`<origin>/invite/<code>`).
 * The invitation code IS the user's public ID. Rules: unlimited
 * invites; the enter-code window closes 48 h after the ID is
 * created; a successful invite pays the inviter a fixed 800,000
 * coins once; every invitee recharge within 90 days of binding pays
 * the inviter 5% in dollars (500 bps); dollars are withdrawable at
 * $3 (300 cents) to a coin seller / merchant, who gets 11,000,000
 * coins per $1 into their seller wallet.
 */
@Serializable
data class InviteSummaryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("invitation_code")
    val invitationCode: String = "",
    @SerialName("coins_per_usd")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsPerUsd: Long = 0L,
    @SerialName("invite_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val inviteCount: Int = 0,
    @SerialName("invite_window_open")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val inviteWindowOpen: Boolean = false,
    @SerialName("invite_window_ends_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val inviteWindowEndsAt: Long = 0L,
    @SerialName("invite_window_hours")
    @Serializable(with = FlexibleIntSerializer::class)
    val inviteWindowHours: Int = 0,
    @SerialName("fixed_reward_per_successful_invite")
    @Serializable(with = FlexibleLongSerializer::class)
    val fixedRewardPerSuccessfulInvite: Long = 0L,
    @SerialName("successful_invite_reward_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val successfulInviteRewardCoins: Long = 0L,
    @SerialName("referral_dollar_balance_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val referralDollarBalanceUsdCents: Long = 0L,
    @SerialName("referral_dollar_commission_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val referralDollarCommissionUsdCents: Long = 0L,
    @SerialName("referral_commission_rate_bps")
    @Serializable(with = FlexibleIntSerializer::class)
    val referralCommissionRateBps: Int = 0,
    @SerialName("referral_commission_rate_percent")
    @Serializable(with = FlexibleDoubleSerializer::class)
    val referralCommissionRatePercent: Double = 0.0,
    @SerialName("referral_commission_window_days")
    @Serializable(with = FlexibleIntSerializer::class)
    val referralCommissionWindowDays: Int = 0,
    @SerialName("referral_withdrawal_min_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val referralWithdrawalMinUsdCents: Long = 0L,
    @SerialName("referral_withdrawal_coins_per_usd")
    @Serializable(with = FlexibleLongSerializer::class)
    val referralWithdrawalCoinsPerUsd: Long = 0L,
    @SerialName("referral_dollar_commissions")
    val referralDollarCommissions: List<InviteDollarCommissionRow> = emptyList(),
    @SerialName("referral_dollar_withdrawals")
    val referralDollarWithdrawals: List<InviteDollarWithdrawalRow> = emptyList(),
    @SerialName("bound_to")
    val boundTo: InviteBindingSummary? = null,
    @SerialName("invited_users")
    val invitedUsers: List<InvitedUserRow> = emptyList(),
    @SerialName("invite_link")
    val inviteLink: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One referral-dollar commission row (last 50, newest first). */
@Serializable
data class InviteDollarCommissionRow(
    @SerialName("invitee_user_id")
    val inviteeUserId: String = "",
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("recharge_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val rechargeUsdCents: Long = 0L,
    @SerialName("commission_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val commissionUsdCents: Long = 0L,
    @SerialName("status")
    val status: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** One past referral-dollar withdrawal row (last 50, newest first). */
@Serializable
data class InviteDollarWithdrawalRow(
    @SerialName("provider_user_id")
    val providerUserId: String = "",
    @SerialName("provider_role")
    val providerRole: String = "",
    @SerialName("provider_public_id")
    val providerPublicId: String = "",
    @SerialName("provider_name")
    val providerName: String = "",
    @SerialName("provider_avatar_key")
    val providerAvatarKey: String? = null,
    @SerialName("amount_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val amountUsdCents: Long = 0L,
    @SerialName("coins_credited")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsCredited: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** The inviter this user is bound to (`bound_to` — null when unbound). */
@Serializable
data class InviteBindingSummary(
    @SerialName("inviter_user_id")
    val inviterUserId: String = "",
    @SerialName("inviter_public_id")
    val inviterPublicId: String = "",
    @SerialName("inviter_name")
    val inviterName: String = "",
    @SerialName("inviter_avatar_key")
    val inviterAvatarKey: String? = null,
    @SerialName("invitation_code")
    val invitationCode: String = "",
    @SerialName("bound_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val boundAt: Long = 0L,
)

/** One invited user row. */
@Serializable
data class InvitedUserRow(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("public_id")
    val publicId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("bound_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val boundAt: Long = 0L,
    @SerialName("referral_commission_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val referralCommissionUsdCents: Long = 0L,
    @SerialName("total_recharge_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalRechargeUsdCents: Long = 0L,
    @SerialName("fixed_reward_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val fixedRewardCoins: Long = 0L,
)

/**
 * `POST /api/invite/bind` request: `{user_id, invitation_code,
 * device_key?}`. `device_key` is sent only when the device key is
 * known (Dart conditional inclusion) — the server enforces "one
 * device, one invite code" only when a key arrives.
 */
@Serializable
data class BindInvitationCodeRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("invitation_code")
    val invitationCode: String,
    @SerialName("device_key")
    val deviceKey: String? = null,
)

/**
 * `POST /api/invite/bind` response: `{ok, binding}`. The binding is
 * the fresh bind (`already_bound: false` + the inviter + the fixed
 * 800,000-coin reward) or the existing one (`already_bound: true`,
 * no reward fields). Errors (400/409): `invitation_code_required`,
 * `invitation_code_not_found`, `cannot_invite_self`,
 * `invite_window_expired`, `device_already_used_invite`.
 */
@Serializable
data class BindInvitationResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("binding")
    val binding: InviteBinding? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One invite binding (fresh or already-bound). */
@Serializable
data class InviteBinding(
    @SerialName("already_bound")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val alreadyBound: Boolean = false,
    @SerialName("inviter_user_id")
    val inviterUserId: String = "",
    @SerialName("inviter_public_id")
    val inviterPublicId: String? = null,
    @SerialName("inviter_name")
    val inviterName: String? = null,
    @SerialName("invitation_code")
    val invitationCode: String = "",
    @SerialName("fixed_reward_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val fixedRewardCoins: Long? = null,
    @SerialName("bound_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val boundAt: Long = 0L,
)

/**
 * `POST /api/invite/withdraw` request: `{user_id,
 * provider_user_id, amount_usd_cents, idempotency_key}`. Money
 * call: fresh `idempotency_key` per attempt — a retry returns the
 * stored withdrawal instead of paying twice.
 */
@Serializable
data class WithdrawInviteDollarsRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("provider_user_id")
    val providerUserId: String,
    @SerialName("amount_usd_cents")
    val amountUsdCents: Long,
    @SerialName("idempotency_key")
    val idempotencyKey: String,
)

/**
 * `POST /api/invite/withdraw` response: `{ok, withdrawal}`. NOTE:
 * the inner object is the flat result of `invite_rewards.js`
 * `withdrawInviteDollars()` (`{ok, duplicate, withdrawal_id,
 * user_id, provider_user_id, provider_role, amount_usd_cents,
 * coins_credited, dollar_balance_usd_cents_after?,
 * provider_seller_wallet_balance_after?, created_at}`) — the
 * handler wraps it as `{ok: true, withdrawal}`. Minimum $3 (300
 * cents); the provider gets 11,000,000 coins per $1 (110,000 per
 * cent) into their seller wallet. Errors:
 * `invalid_withdrawal_request`, `withdrawal_below_minimum`,
 * `cannot_withdraw_to_self`, `provider_not_found`,
 * `provider_not_seller_or_merchant`,
 * `insufficient_referral_dollar_balance` (409),
 * `idempotency_key_conflict` (409).
 */
@Serializable
data class WithdrawInviteDollarsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("withdrawal")
    val withdrawal: InviteWithdrawal? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One referral-dollar withdrawal (flat Worker result). */
@Serializable
data class InviteWithdrawal(
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("withdrawal_id")
    val withdrawalId: String? = null,
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("provider_user_id")
    val providerUserId: String = "",
    @SerialName("provider_role")
    val providerRole: String = "",
    @SerialName("amount_usd_cents")
    @Serializable(with = FlexibleLongSerializer::class)
    val amountUsdCents: Long = 0L,
    @SerialName("coins_credited")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinsCredited: Long = 0L,
    @SerialName("dollar_balance_usd_cents_after")
    @Serializable(with = FlexibleLongSerializer::class)
    val dollarBalanceUsdCentsAfter: Long? = null,
    @SerialName("provider_seller_wallet_balance_after")
    @Serializable(with = FlexibleLongSerializer::class)
    val providerSellerWalletBalanceAfter: Long? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)
