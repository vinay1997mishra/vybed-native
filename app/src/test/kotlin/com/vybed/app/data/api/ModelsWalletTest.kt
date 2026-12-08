package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Wallet / coins / diamonds / rewards models (Phase 9 §2.5) — decode
 * the exact shapes the Worker handlers return, and encode the exact
 * request bodies the Dart client sends. No live server involved.
 */
class ModelsWalletTest {

    @Test
    fun rechargeProviders_decodeWorkerShape() {
        val json = """{"ok":true,"providers":[{"user_id":"s1","public_id":"1234567","display_name":"Coin Seller","avatar_key":"avatars/s1.png","role":"coin_seller"},{"user_id":"m1","public_id":"Hidden","display_name":"Merchant","avatar_key":null,"role":"merchant"}]}"""
        val decoded = VybeDJson.decodeFromString<RechargeProvidersResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.providers.size)
        assertEquals("s1", decoded.providers[0].userId)
        assertEquals("coin_seller", decoded.providers[0].role)
        // invisible_id hides the public id behind 'Hidden'.
        assertEquals("Hidden", decoded.providers[1].publicId)
        assertNull(decoded.providers[1].avatarKey)
    }

    @Test
    fun playPacks_decodeWorkerShape() {
        val json = """{"ok":true,"packs":[{"product_id":"coins_8000000","coins":8000000,"usd_value":1},{"product_id":"coins_16000000","coins":16000000,"usd_value":2},{"product_id":"coins_40000000","coins":40000000,"usd_value":5},{"product_id":"coins_80000000","coins":80000000,"usd_value":10}],"first_recharge_available":true}"""
        val decoded = VybeDJson.decodeFromString<PlayPacksResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(4, decoded.packs.size)
        assertEquals("coins_8000000", decoded.packs[0].productId)
        assertEquals(8000000L, decoded.packs[0].coins)
        assertEquals(1, decoded.packs[0].usdValue)
        assertEquals(80000000L, decoded.packs[3].coins)
        assertTrue(decoded.firstRechargeAvailable)
    }

    @Test
    fun verifyPlayPurchase_decodeWorkerShape() {
        // First recharge: coins doubled, VIP1 granted.
        val first = VybeDJson.decodeFromString<VerifyPlayPurchaseResponse>("""{"ok":true,"duplicate":false,"coins_credited":8000000,"bonus_coins":8000000,"exp_awarded":240000,"vip_level":1,"first_recharge":true}""")
        assertTrue(first.ok)
        assertFalse(first.duplicate)
        assertEquals(8000000L, first.coinsCredited)
        assertEquals(8000000L, first.bonusCoins)
        assertEquals(240000L, first.expAwarded)
        assertEquals(1, first.vipLevel)
        assertTrue(first.firstRecharge)

        // Repeat verify of a granted token: stored result, no double credit.
        val dup = VybeDJson.decodeFromString<VerifyPlayPurchaseResponse>("""{"ok":true,"duplicate":true,"coins_credited":8000000,"bonus_coins":8000000,"exp_awarded":240000,"vip_level":1,"first_recharge":true}""")
        assertTrue(dup.duplicate)
        assertEquals(8000000L, dup.coinsCredited)

        // Failed verification.
        val err = VybeDJson.decodeFromString<VerifyPlayPurchaseResponse>("""{"ok":false,"error":"purchase_verification_failed"}""")
        assertFalse(err.ok)
        assertEquals("purchase_verification_failed", err.error)
    }

    @Test
    fun coinsHistory_decodeWorkerShape() {
        val json = """{"ok":true,"current_coins":5300000,"gifts":[{"id":"ev1","gift_id":"rose","receiver_name":"Ravi","receiver_public_id":"7654321","receiver_user_id":"u2","coins":100000,"created_at":1700000000000}],"seller_received":[{"id":"l1","kind":"coin_seller_received","coins":8000000,"reference_id":"t1","created_at":1700000000000,"wallet_type":"coin_seller"}]}"""
        val decoded = VybeDJson.decodeFromString<CoinsHistoryResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(5300000L, decoded.currentCoins)
        assertEquals(1, decoded.gifts.size)
        assertEquals("rose", decoded.gifts[0].giftId)
        assertEquals("Ravi", decoded.gifts[0].receiverName)
        assertEquals(100000L, decoded.gifts[0].coins)
        assertNull(decoded.gifts[0].senderName)
        assertEquals(1, decoded.sellerReceived.size)
        assertEquals("coin_seller_received", decoded.sellerReceived[0].kind)
        assertEquals(8000000L, decoded.sellerReceived[0].coins)
        assertEquals("coin_seller", decoded.sellerReceived[0].walletType)
    }

    @Test
    fun diamondsHistory_decodeWorkerShape() {
        val json = """{"ok":true,"current_diamonds":2700120,"gifts":[{"id":"ev1","gift_id":"rose","sender_name":"Asha","sender_public_id":"1234567","sender_user_id":"u1","diamonds":100000,"created_at":1700000000000}],"conversions":[{"id":"c1","diamonds":100,"coins":60,"rate":0.6,"created_at":1700000000000}]}"""
        val decoded = VybeDJson.decodeFromString<DiamondsHistoryResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2700120L, decoded.currentDiamonds)
        assertEquals(1, decoded.gifts.size)
        assertEquals("Asha", decoded.gifts[0].senderName)
        assertEquals(100000L, decoded.gifts[0].diamonds)
        assertNull(decoded.gifts[0].receiverName)
        assertEquals(1, decoded.conversions.size)
        assertEquals(100L, decoded.conversions[0].diamonds)
        assertEquals(60L, decoded.conversions[0].coins)
        assertEquals(0.6, decoded.conversions[0].rate, 0.0001)
    }

    @Test
    fun convertDiamonds_decodeWorkerShape() {
        val json = """{"ok":true,"conversion_id":"conv1","diamonds":100,"coins":60,"current_diamonds":2700020,"current_coins":5360000,"rate":0.6}"""
        val decoded = VybeDJson.decodeFromString<ConvertDiamondsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("conv1", decoded.conversionId)
        assertEquals(100L, decoded.diamonds)
        assertEquals(60L, decoded.coins)
        assertEquals(2700020L, decoded.currentDiamonds)
        assertEquals(5360000L, decoded.currentCoins)
        assertEquals(0.6, decoded.rate, 0.0001)

        // Not a multiple of 5: rejected, nothing moves.
        val err = VybeDJson.decodeFromString<ConvertDiamondsResponse>("""{"ok":false,"error":"diamonds_must_be_multiple_of_5"}""")
        assertFalse(err.ok)
        assertEquals("diamonds_must_be_multiple_of_5", err.error)

        // Too few diamonds: 409.
        val poor = VybeDJson.decodeFromString<ConvertDiamondsResponse>("""{"ok":false,"error":"insufficient_diamonds"}""")
        assertEquals("insufficient_diamonds", poor.error)
    }

    @Test
    fun roleWalletDetail_decodeWorkerShape() {
        val json = """{"ok":true,"wallet":{"wallet_type":"coin_seller","balance_coins":80000000,"status":"active","banned":false,"credential_set":true,"transactions":[{"id":"l1","kind":"coin_send","coin_amount":-8000000,"coin_balance_after":72000000,"counterparty_user_id":"u2","counterparty_public_id":"7654321","reference_id":"t1","created_at":1700000000000}]}}"""
        val decoded = VybeDJson.decodeFromString<RoleWalletDetailResponse>(json)
        assertTrue(decoded.ok)
        val wallet = decoded.wallet!!
        assertEquals("coin_seller", wallet.walletType)
        assertEquals(80000000L, wallet.balanceCoins)
        assertEquals("active", wallet.status)
        assertFalse(wallet.banned)
        assertTrue(wallet.credentialSet)
        assertEquals(1, wallet.transactions.size)
        assertEquals("coin_send", wallet.transactions[0].kind)
        assertEquals(-8000000L, wallet.transactions[0].coinAmount)
        assertEquals("7654321", wallet.transactions[0].counterpartyPublicId)

        // Wrong role: 403 <type>_role_required.
        val err = VybeDJson.decodeFromString<RoleWalletDetailResponse>("""{"ok":false,"error":"coin_seller_role_required"}""")
        assertFalse(err.ok)
        assertEquals("coin_seller_role_required", err.error)
        assertNull(err.wallet)
    }

    @Test
    fun roleWalletCredential_decodeWorkerShape() {
        val ok = VybeDJson.decodeFromString<RoleWalletCredentialResponse>("""{"ok":true,"wallet_type":"coin_seller"}""")
        assertTrue(ok.ok)
        assertEquals("coin_seller", ok.walletType)

        val err = VybeDJson.decodeFromString<RoleWalletCredentialResponse>("""{"ok":false,"error":"coin_seller_pin_must_be_4_digits"}""")
        assertFalse(err.ok)
        assertEquals("coin_seller_pin_must_be_4_digits", err.error)

        val needOld = VybeDJson.decodeFromString<RoleWalletCredentialResponse>("""{"ok":false,"error":"old_credential_required"}""")
        assertEquals("old_credential_required", needOld.error)
    }

    @Test
    fun roleWalletTransfer_decodeWorkerShape() {
        val json = """{"ok":true,"transfer_id":"t1","sender_role_coin_balance":72000000,"receiver_wallet_type":"normal","receiver_coin_balance":13300000,"coins_bonus":400000,"vip_award":{"vip":{"level":5,"exp_balance":1000,"total_received_coins":8000000,"active_until":1705000000000,"active":true,"custom_id":null,"preferences":{},"free_say_hi_remaining":4,"free_say_hi_max_words":30,"exp_multiplier":1.0,"coins_bonus_pct":0.05,"gift_discount_pct":0,"friend_bonus":0,"friend_limit":null,"friends_unlimited":true,"room_seat_limit":20,"message_retention_days":30,"show_id_style_level":5,"entrance_vehicle_tier":1,"validity_days":30},"awarded_exp":150,"multiplier":0.00001875,"exp_boost":1.0,"level_up":false,"previous_level":5,"new_level":5},"invite_dollar_commission":{"applied":true,"inviter_user_id":"u9","invitee_user_id":"u2","source_purchase_token":"t1","recharge_usd_cents":100,"commission_usd_cents":5,"rate_bps":500,"rate_percent":5}}"""
        val decoded = VybeDJson.decodeFromString<RoleWalletTransferResponse>(json)
        assertTrue(decoded.ok)
        assertFalse(decoded.duplicate)
        assertEquals("t1", decoded.transferId)
        assertEquals(72000000L, decoded.senderRoleCoinBalance)
        assertEquals("normal", decoded.receiverWalletType)
        assertEquals(13300000L, decoded.receiverCoinBalance)
        assertNull(decoded.receiverRoleCoinBalance)
        assertEquals(400000L, decoded.coinsBonus)
        assertEquals(150L, decoded.vipAward?.awardedExp)
        assertEquals(5, decoded.vipAward?.vip?.level)
        assertFalse(decoded.vipAward?.levelUp == true)
        assertTrue(decoded.inviteDollarCommission?.applied == true)
        assertEquals(5L, decoded.inviteDollarCommission?.commissionUsdCents)
        assertEquals(500, decoded.inviteDollarCommission?.rateBps)

        // Idempotent duplicate: same key returns the original transfer.
        val dup = VybeDJson.decodeFromString<RoleWalletTransferResponse>("""{"ok":true,"duplicate":true,"transfer_id":"t1","sender_role_coin_balance":72000000,"receiver_wallet_type":"normal","receiver_coin_balance":13300000,"coins_bonus":400000,"vip_award":null,"invite_dollar_commission":null}""")
        assertTrue(dup.duplicate)
        assertEquals("t1", dup.transferId)
        assertNull(dup.vipAward)

        // Merchant -> seller wallet: coins land in a role wallet.
        val sellerReceipt = VybeDJson.decodeFromString<RoleWalletTransferResponse>("""{"ok":true,"transfer_id":"t2","sender_role_coin_balance":1000000,"receiver_wallet_type":"coin_seller","receiver_role_coin_balance":9000000,"coins_bonus":0,"vip_award":null,"invite_dollar_commission":null}""")
        assertEquals("coin_seller", sellerReceipt.receiverWalletType)
        assertEquals(9000000L, sellerReceipt.receiverRoleCoinBalance)
        assertNull(sellerReceipt.receiverCoinBalance)
        assertEquals(0L, sellerReceipt.coinsBonus)

        // Extras failed but the money moved: ok + warning.
        val warned = VybeDJson.decodeFromString<RoleWalletTransferResponse>("""{"ok":true,"transfer_id":"t3","sender_role_coin_balance":1000000,"receiver_wallet_type":"normal","receiver_coin_balance":5000000,"coins_bonus":0,"warnings":["vip_exp_failed"]}""")
        assertTrue(warned.ok)
        assertEquals(listOf("vip_exp_failed"), warned.warnings)

        // PIN locked after 5 failed attempts.
        val locked = VybeDJson.decodeFromString<RoleWalletTransferResponse>("""{"ok":false,"error":"wallet_credential_locked"}""")
        assertFalse(locked.ok)
        assertEquals("wallet_credential_locked", locked.error)
    }

    @Test
    fun weeklySignIn_decodeWorkerShape() {
        // Server rewards are the 2026-12-06 values (1m / 700k / 1m /
        // 1.2m / 1m / 1.4m / 2m) — not the older 70k/90k values.
        val status = VybeDJson.decodeFromString<WeeklySignInResponse>("""{"ok":true,"current_day":3,"claimed_through":2,"claimed_today":false,"can_claim":true,"rewards":[1000000,700000,1000000,1200000,1000000,1400000,2000000]}""")
        assertTrue(status.ok)
        assertEquals(3, status.currentDay)
        assertEquals(2, status.claimedThrough)
        assertFalse(status.claimedToday)
        assertTrue(status.canClaim)
        assertEquals(listOf(1000000L, 700000L, 1000000L, 1200000L, 1000000L, 1400000L, 2000000L), status.rewards)

        // Claim: reward + fresh status spread over the result.
        val claim = VybeDJson.decodeFromString<WeeklySignInClaimResponse>("""{"ok":true,"duplicate":false,"reward":1000000,"claimed_day":3,"receipt_day":3,"receipt_reward":1000000,"coin_balance":6300000,"current_day":3,"claimed_through":3,"claimed_today":true,"can_claim":false,"rewards":[1000000,700000,1000000,1200000,1000000,1400000,2000000]}""")
        assertTrue(claim.ok)
        assertFalse(claim.duplicate)
        assertEquals(1000000L, claim.reward)
        assertEquals(3, claim.receiptDay)
        assertEquals(6300000L, claim.coinBalance)
        assertTrue(claim.claimedToday)

        // Second claim the same day: ok + duplicate, reward 0 — never an error.
        val dup = VybeDJson.decodeFromString<WeeklySignInClaimResponse>("""{"ok":true,"duplicate":true,"reward":0,"claimed_day":3,"receipt_day":3,"receipt_reward":0,"coin_balance":6300000,"current_day":3,"claimed_through":3,"claimed_today":true,"can_claim":false,"rewards":[1000000,700000,1000000,1200000,1000000,1400000,2000000]}""")
        assertTrue(dup.duplicate)
        assertEquals(0L, dup.reward)
    }

    @Test
    fun mineTasks_decodeWorkerShape() {
        val json = """{"ok":true,"tasks":[{"id":"profile_complete","title":"Complete your profile","reward_coins":100,"completed":true,"claimed":false},{"id":"follow_one","title":"Follow 1 user","reward_coins":100,"completed":false,"claimed":false},{"id":"enter_room","title":"Enter a Party room","reward_coins":100,"completed":true,"claimed":true},{"id":"send_gift","title":"Send your first gift","reward_coins":200,"completed":false,"claimed":false},{"id":"join_family","title":"Join a Family","reward_coins":300,"completed":false,"claimed":false}]}"""
        val decoded = VybeDJson.decodeFromString<MineTasksResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(5, decoded.tasks.size)
        assertEquals("profile_complete", decoded.tasks[0].id)
        assertEquals(100L, decoded.tasks[0].rewardCoins)
        assertTrue(decoded.tasks[0].completed)
        assertFalse(decoded.tasks[0].claimed)
        assertEquals(200L, decoded.tasks[3].rewardCoins)
        assertEquals(300L, decoded.tasks[4].rewardCoins)

        // Claim: claimed task + refreshed list + new balance.
        val claim = VybeDJson.decodeFromString<ClaimMineTaskResponse>("""{"ok":true,"task":{"id":"profile_complete","title":"Complete your profile","reward_coins":100,"completed":true,"claimed":true},"tasks":[{"id":"profile_complete","title":"Complete your profile","reward_coins":100,"completed":true,"claimed":true}],"coin_balance":5100}""")
        assertTrue(claim.ok)
        assertEquals("profile_complete", claim.task?.id)
        assertTrue(claim.task?.claimed == true)
        assertEquals(5100L, claim.coinBalance)

        // Already claimed: error, no double pay.
        val err = VybeDJson.decodeFromString<ClaimMineTaskResponse>("""{"ok":false,"error":"task_already_claimed"}""")
        assertFalse(err.ok)
        assertEquals("task_already_claimed", err.error)
    }

    @Test
    fun inviteSummary_decodeWorkerShape() {
        val json = """{"ok":true,"invitation_code":"1234567","coins_per_usd":8000000,"invite_count":2,"invite_window_open":true,"invite_window_ends_at":1700172800000,"invite_window_hours":48,"fixed_reward_per_successful_invite":800000,"successful_invite_reward_coins":1600000,"referral_dollar_balance_usd_cents":450,"referral_dollar_commission_usd_cents":500,"referral_commission_rate_bps":500,"referral_commission_rate_percent":5,"referral_commission_window_days":90,"referral_withdrawal_min_usd_cents":300,"referral_withdrawal_coins_per_usd":11000000,"referral_dollar_commissions":[{"invitee_user_id":"u2","public_id":"7654321","display_name":"Ravi","avatar_key":null,"recharge_usd_cents":100,"commission_usd_cents":5,"status":"active","created_at":1700000000000}],"referral_dollar_withdrawals":[{"provider_user_id":"s1","provider_role":"coin_seller","provider_public_id":"1111111","provider_name":"Seller","provider_avatar_key":null,"amount_usd_cents":300,"coins_credited":33000000,"created_at":1700000000000}],"bound_to":{"inviter_user_id":"u9","inviter_public_id":"9999999","inviter_name":"Asha","inviter_avatar_key":null,"invitation_code":"9999999","bound_at":1699900000000},"invited_users":[{"user_id":"u2","public_id":"7654321","display_name":"Ravi","avatar_key":null,"bound_at":1700000000000,"referral_commission_usd_cents":5,"total_recharge_usd_cents":100,"fixed_reward_coins":800000}],"invite_link":"https://example.com/invite/1234567"}"""
        val decoded = VybeDJson.decodeFromString<InviteSummaryResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("1234567", decoded.invitationCode)
        assertEquals(8000000L, decoded.coinsPerUsd)
        assertEquals(2, decoded.inviteCount)
        assertTrue(decoded.inviteWindowOpen)
        assertEquals(48, decoded.inviteWindowHours)
        assertEquals(800000L, decoded.fixedRewardPerSuccessfulInvite)
        assertEquals(1600000L, decoded.successfulInviteRewardCoins)
        assertEquals(450L, decoded.referralDollarBalanceUsdCents)
        assertEquals(500, decoded.referralCommissionRateBps)
        assertEquals(5.0, decoded.referralCommissionRatePercent, 0.0001)
        assertEquals(90, decoded.referralCommissionWindowDays)
        assertEquals(300L, decoded.referralWithdrawalMinUsdCents)
        assertEquals(11000000L, decoded.referralWithdrawalCoinsPerUsd)
        assertEquals(1, decoded.referralDollarCommissions.size)
        assertEquals(5L, decoded.referralDollarCommissions[0].commissionUsdCents)
        assertEquals(1, decoded.referralDollarWithdrawals.size)
        assertEquals(33000000L, decoded.referralDollarWithdrawals[0].coinsCredited)
        assertEquals("Asha", decoded.boundTo?.inviterName)
        assertEquals(1, decoded.invitedUsers.size)
        assertEquals(100L, decoded.invitedUsers[0].totalRechargeUsdCents)
        assertEquals("https://example.com/invite/1234567", decoded.inviteLink)
    }

    @Test
    fun bindInvitation_decodeWorkerShape() {
        // Fresh bind: inviter + fixed 800,000-coin reward.
        val fresh = VybeDJson.decodeFromString<BindInvitationResponse>("""{"ok":true,"binding":{"already_bound":false,"inviter_user_id":"u9","inviter_public_id":"9999999","inviter_name":"Asha","invitation_code":"9999999","fixed_reward_coins":800000,"bound_at":1700000000000}}""")
        assertTrue(fresh.ok)
        assertFalse(fresh.binding?.alreadyBound == true)
        assertEquals("u9", fresh.binding?.inviterUserId)
        assertEquals("Asha", fresh.binding?.inviterName)
        assertEquals(800000L, fresh.binding?.fixedRewardCoins)

        // Already bound: no reward fields.
        val bound = VybeDJson.decodeFromString<BindInvitationResponse>("""{"ok":true,"binding":{"already_bound":true,"inviter_user_id":"u9","invitation_code":"9999999","bound_at":1699900000000}}""")
        assertTrue(bound.binding?.alreadyBound == true)
        assertNull(bound.binding?.fixedRewardCoins)

        // One device, one invite code.
        val err = VybeDJson.decodeFromString<BindInvitationResponse>("""{"ok":false,"error":"device_already_used_invite"}""")
        assertFalse(err.ok)
        assertEquals("device_already_used_invite", err.error)
    }

    @Test
    fun withdrawInviteDollars_decodeWorkerShape() {
        // The handler wraps the flat Worker result as {ok, withdrawal}.
        val json = """{"ok":true,"withdrawal":{"ok":true,"duplicate":false,"withdrawal_id":"w1","user_id":"u1","provider_user_id":"s1","provider_role":"coin_seller","amount_usd_cents":300,"coins_credited":33000000,"dollar_balance_usd_cents_after":150,"provider_seller_wallet_balance_after":113000000,"created_at":1700000000000}}"""
        val decoded = VybeDJson.decodeFromString<WithdrawInviteDollarsResponse>(json)
        assertTrue(decoded.ok)
        val w = decoded.withdrawal!!
        assertFalse(w.duplicate)
        assertEquals("w1", w.withdrawalId)
        assertEquals("s1", w.providerUserId)
        assertEquals("coin_seller", w.providerRole)
        assertEquals(300L, w.amountUsdCents)
        assertEquals(33000000L, w.coinsCredited)
        assertEquals(150L, w.dollarBalanceUsdCentsAfter)
        assertEquals(113000000L, w.providerSellerWalletBalanceAfter)

        // Idempotent duplicate: same key returns the stored withdrawal.
        val dup = VybeDJson.decodeFromString<WithdrawInviteDollarsResponse>("""{"ok":true,"withdrawal":{"ok":true,"duplicate":true,"withdrawal_id":"w1","user_id":"u1","provider_user_id":"s1","provider_role":"coin_seller","amount_usd_cents":300,"coins_credited":33000000,"created_at":1700000000000}}""")
        assertTrue(dup.withdrawal?.duplicate == true)
        assertNull(dup.withdrawal?.dollarBalanceUsdCentsAfter)

        // Below the $3 minimum.
        val err = VybeDJson.decodeFromString<WithdrawInviteDollarsResponse>("""{"ok":false,"error":"withdrawal_below_minimum"}""")
        assertFalse(err.ok)
        assertEquals("withdrawal_below_minimum", err.error)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        // ConvertDiamondsRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","diamonds":100}""",
            VybeDJson.encodeToString(ConvertDiamondsRequest("u1", 100)),
        )
        // SetRoleWalletCredentialRequest: old_credential omitted on first set.
        assertEquals(
            """{"user_id":"u1","wallet_type":"coin_seller","credential":"1234"}""",
            VybeDJson.encodeToString(SetRoleWalletCredentialRequest("u1", "coin_seller", "1234")),
        )
        assertEquals(
            """{"user_id":"u1","wallet_type":"coin_seller","credential":"5678","old_credential":"1234"}""",
            VybeDJson.encodeToString(SetRoleWalletCredentialRequest("u1", "coin_seller", "5678", "1234")),
        )
        // RoleWalletCoinTransferRequest: receiver_wallet_type omitted for a normal wallet.
        assertEquals(
            """{"user_id":"u1","wallet_type":"coin_seller","receiver_user_id":"u2","coins":8000000,"credential":"1234","idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(RoleWalletCoinTransferRequest("u1", "coin_seller", "u2", null, 8000000, "1234", "1700000000000-1-2")),
        )
        assertEquals(
            """{"user_id":"u1","wallet_type":"merchant","receiver_user_id":"s1","receiver_wallet_type":"coin_seller","coins":8000000,"credential":"secret1","idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(RoleWalletCoinTransferRequest("u1", "merchant", "s1", "coin_seller", 8000000, "secret1", "1700000000000-1-2")),
        )
        // CoinSellerTransferRequest: exact Dart body (legacy route).
        assertEquals(
            """{"seller_user_id":"s1","receiver_user_id":"u2","coins":8000000,"pin":"1234","idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(CoinSellerTransferRequest("s1", "u2", 8000000, "1234", "1700000000000-1-2")),
        )
        // VerifyPlayPurchaseRequest: camelCase keys — the one Dart-parity quirk.
        assertEquals(
            """{"productId":"coins_8000000","purchaseToken":"tok-abc"}""",
            VybeDJson.encodeToString(VerifyPlayPurchaseRequest("coins_8000000", "tok-abc")),
        )
        // ClaimWeeklySignInRequest / ClaimMineTaskRequest: exact Dart bodies.
        assertEquals(
            """{"user_id":"u1"}""",
            VybeDJson.encodeToString(ClaimWeeklySignInRequest("u1")),
        )
        assertEquals(
            """{"user_id":"u1","task_id":"profile_complete"}""",
            VybeDJson.encodeToString(ClaimMineTaskRequest("u1", "profile_complete")),
        )
        // BindInvitationCodeRequest: device_key omitted when unknown.
        assertEquals(
            """{"user_id":"u1","invitation_code":"9999999"}""",
            VybeDJson.encodeToString(BindInvitationCodeRequest("u1", "9999999")),
        )
        assertEquals(
            """{"user_id":"u1","invitation_code":"9999999","device_key":"dev-1"}""",
            VybeDJson.encodeToString(BindInvitationCodeRequest("u1", "9999999", "dev-1")),
        )
        // WithdrawInviteDollarsRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","provider_user_id":"s1","amount_usd_cents":300,"idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(WithdrawInviteDollarsRequest("u1", "s1", 300, "1700000000000-1-2")),
        )
    }
}
