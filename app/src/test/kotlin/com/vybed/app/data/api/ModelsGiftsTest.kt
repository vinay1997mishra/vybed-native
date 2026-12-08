package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Gifts / store / cosmetics / VIP models (Phase 9 §2.4) — decode the
 * exact shapes the Worker handlers return, and encode the exact
 * request bodies the Dart client sends. No live server involved.
 */
class ModelsGiftsTest {

    @Test
    fun sendGift_decodeWorkerShape() {
        val json = """{"ok":true,"event_id":"ev1","gift_cost":900000,"gift_count":3,"gift_total_cost":2700000,"gift_list_price":1000000,"gift_discount":0.1,"lucky_multiplier":0,"lucky_win_coins":0,"gift_name":"Heart Crystal","sender_name":"Asha","receiver_name":"Ravi","sender_vip_level":8,"gift_ribbon":{"tier":"gold","id":"vip8-entry","name":"VIP8 Entry","asset_key":"entry-effects/vip8-entry.png","url":"https://example.com/entry-effects/vip8-entry.png","vip_level":8,"kind":"entry_effect"},"owner_price_override":false,"sender_coin_balance":5300000,"receiver_diamond_balance":2700120,"cp_progress":0,"cp_state":null,"progress_pending":false}"""
        val decoded = VybeDJson.decodeFromString<SendGiftResponse>(json)
        assertTrue(decoded.ok)
        assertFalse(decoded.duplicate)
        assertEquals("ev1", decoded.eventId)
        assertEquals(900000L, decoded.giftCost)
        assertEquals(3, decoded.giftCount)
        assertEquals(2700000L, decoded.giftTotalCost)
        assertEquals(0.1, decoded.giftDiscount, 0.0001)
        assertEquals("entry_effect", decoded.giftRibbon?.kind)
        assertEquals(8, decoded.giftRibbon?.vipLevel)
        assertEquals(5300000L, decoded.senderCoinBalance)
        assertEquals(2700120L, decoded.receiverDiamondBalance)

        // Idempotent duplicate: same key returns the original event.
        val dupJson = """{"ok":true,"duplicate":true,"event_id":"ev1","gift_cost":900000,"gift_count":3,"gift_total_cost":2700000,"lucky_multiplier":0,"lucky_win_coins":0,"gift_name":"Heart Crystal","sender_coin_balance":5300000,"receiver_diamond_balance":2700120}"""
        val dup = VybeDJson.decodeFromString<SendGiftResponse>(dupJson)
        assertTrue(dup.duplicate)
        assertEquals("ev1", dup.eventId)
        assertEquals(2700000L, dup.giftTotalCost)
        assertNull(dup.giftRibbon)
    }

    @Test
    fun customGifts_decodeWorkerShape() {
        val json = """{"ok":true,"gifts":[{"id":"custom-abc","user_id":"u1","name":"My Rose","asset_key":"gifts/custom/rose.png","coin_cost":500000,"status":"approved","created_at":1700000000000,"updated_at":1700000000000}]}"""
        val decoded = VybeDJson.decodeFromString<CustomGiftsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.gifts.size)
        assertEquals("custom-abc", decoded.gifts[0].id)
        assertEquals("approved", decoded.gifts[0].status)
        assertEquals(500000L, decoded.gifts[0].coinCost)
    }

    @Test
    fun uniqueIdCatalog_decodeWorkerShape() {
        val json = """{"ok":true,"unique_ids":[{"public_id":"7777","price_coins":0,"duration_days":30,"permanent":false,"owner_price_override":false,"owner_free":false},{"public_id":"131313","price_coins":0,"duration_days":0,"permanent":true,"owner_price_override":false,"owner_free":true}]}"""
        val decoded = VybeDJson.decodeFromString<UniqueIdCatalogResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.uniqueIds.size)
        assertEquals("7777", decoded.uniqueIds[0].publicId)
        assertEquals(30, decoded.uniqueIds[0].durationDays)
        assertFalse(decoded.uniqueIds[0].permanent)
        assertTrue(decoded.uniqueIds[1].permanent)
        assertTrue(decoded.uniqueIds[1].ownerFree)
    }

    @Test
    fun purchaseUniqueId_decodeWorkerShape() {
        val json = """{"ok":true,"public_id":"7777","expires_at":1702592000000,"wallet":{"coins":7500000,"diamonds":120},"price_coins":0,"duration_days":30,"free":true,"owner_price_override":false,"vip":{"level":5,"exp_balance":15000,"total_received_coins":120000000,"active_until":1705000000000,"active":true,"custom_id":"7777","custom_id_expires_at":1702592000000,"preferences":{},"free_say_hi_remaining":4,"free_say_hi_max_words":30,"exp_multiplier":1.2,"coins_bonus_pct":0.05,"gift_discount_pct":0,"friend_bonus":0,"friend_limit":null,"friends_unlimited":true,"exclusive_gifts_enabled":true,"customer_service_enabled":false,"room_seat_limit":12,"message_retention_days":30,"show_id_style_level":5,"entrance_vehicle_tier":1,"validity_days":30}}"""
        val decoded = VybeDJson.decodeFromString<PurchaseUniqueIdResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("7777", decoded.publicId)
        assertEquals(7500000L, decoded.wallet?.coins)
        assertEquals(120L, decoded.wallet?.diamonds)
        assertTrue(decoded.free)
        assertEquals(5, decoded.vip?.level)
        assertTrue(decoded.vip?.active == true)
        assertEquals("7777", decoded.vip?.customId)
        assertEquals(1.2, decoded.vip?.expMultiplier ?: 0.0, 0.0001)
        assertNull(decoded.vip?.friendLimit)
        assertTrue(decoded.vip?.friendsUnlimited == true)
    }

    @Test
    fun cosmetics_decodeWorkerShape() {
        val json = """{"ok":true,"items":[{"id":"frame_golden_crown","kind":"frame","name":"Royal Crown","price_coins":0,"min_vip_level":0,"duration_days":0,"tier":18,"animation_type":"crown_shine","animation_ms":2000,"owner_price_override":false,"owner_free":false},{"id":"vehicle_deer","kind":"vehicle","name":"Deer","emoji":"🦌","category":"Land","rarity":"Rare","price_coins":0,"min_vip_level":5,"duration_days":30,"tier":1,"animation_type":"run","animation_ms":10000,"style_id":"deer","video_key":"vehicles/vip5-deer.mp4","layout":{"anchor":"bottom","heightFraction":0.4},"backgroundTheme":"moonlit-forest","colors":["#FFD700","#7FB3FF"],"description":"Deer entry","owner_price_override":true,"owner_free":false}],"owned":[{"item_id":"frame_golden_crown","kind":"frame","acquired_at":1700000000000,"expires_at":4102444800000,"active":1},{"item_id":"vehicle_deer","kind":"vehicle","acquired_at":1700000000000,"expires_at":1702592000000,"active":0}]}"""
        val decoded = VybeDJson.decodeFromString<CosmeticsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.items.size)
        assertEquals("frame", decoded.items[0].kind)
        assertEquals(18, decoded.items[0].tier)
        assertEquals("vehicle", decoded.items[1].kind)
        assertEquals("vehicles/vip5-deer.mp4", decoded.items[1].videoKey)
        assertTrue(decoded.items[1].ownerPriceOverride)
        assertEquals(2, decoded.owned.size)
        assertTrue(decoded.owned[0].active)
        assertFalse(decoded.owned[1].active)
    }

    @Test
    fun purchaseCosmetic_decodeWorkerShape() {
        val json = """{"ok":true,"item_id":"bubble-gold","kind":"bubble","coin_balance":7900000,"price_coins":100000,"free":false,"owner_price_override":false,"expires_at":1702592000000,"recipient_user_id":"u1"}"""
        val decoded = VybeDJson.decodeFromString<PurchaseCosmeticResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("bubble-gold", decoded.itemId)
        assertEquals("bubble", decoded.kind)
        assertEquals(7900000L, decoded.coinBalance)
        assertEquals(100000L, decoded.priceCoins)

        // VIP-gated error carries the required level.
        val err = VybeDJson.decodeFromString<PurchaseCosmeticResponse>("""{"ok":false,"error":"vip_level_required","required_level":5}""")
        assertFalse(err.ok)
        assertEquals("vip_level_required", err.error)
        assertEquals(5, err.requiredLevel)
    }

    @Test
    fun equipCosmetic_decodeWorkerShape() {
        val equip = VybeDJson.decodeFromString<EquipCosmeticResponse>("""{"ok":true,"item_id":"frame_golden_crown","kind":"frame"}""")
        assertTrue(equip.ok)
        assertEquals("frame_golden_crown", equip.itemId)
        assertEquals("frame", equip.kind)
        // Unequip returns the same shape.
        val unequip = VybeDJson.decodeFromString<EquipCosmeticResponse>("""{"ok":true,"item_id":"frame_golden_crown","kind":"frame"}""")
        assertTrue(unequip.ok)
    }

    @Test
    fun vipStatus_decodeWorkerShape() {
        val json = """{"ok":true,"vip":{"level":8,"exp_balance":45000,"total_received_coins":600000000,"active_until":1705000000000,"active":true,"custom_id":null,"custom_id_expires_at":null,"preferences":{"disable_say_hi":false},"free_say_hi_remaining":3,"free_say_hi_max_words":30,"exp_multiplier":1.2,"coins_bonus_pct":0.05,"gift_discount_pct":0.1,"friend_bonus":0,"friend_limit":null,"friends_unlimited":true,"exclusive_gifts_enabled":true,"exclusive_mic_emoticon_enabled":false,"honorary_title_enabled":false,"room_seat_limit":20,"room_background_enabled":true,"picture_welcome_enabled":true,"red_envelope_enabled":true,"room_images_enabled":false,"customer_service_enabled":false,"seat_protection_enabled":false,"kick_protection_enabled":false,"message_retention_days":45,"show_id_style_level":8,"nickname_light_enabled":true,"entrance_vehicle_tier":4,"validity_days":30,"visuals":{"frame":{"id":"frame_golden_flower","kind":"frame","name":"Dragon Flame","asset_key":"frames/vip8.png","video_key":"","glb_key":"","media_type":"","animation_type":"ember_sparkle","animation_ms":2000},"vip_tag":{"id":"vip-tag-8","kind":"tag","name":"VIP8","asset_key":"tags/vip8.png","video_key":"","glb_key":"","media_type":"","animation_type":"","animation_ms":0}}}}"""
        val decoded = VybeDJson.decodeFromString<VipStatusResponse>(json)
        assertTrue(decoded.ok)
        val vip = decoded.vip!!
        assertEquals(8, vip.level)
        assertEquals(45000L, vip.expBalance)
        assertTrue(vip.active)
        assertEquals(3, vip.freeSayHiRemaining)
        assertEquals(0.1, vip.giftDiscountPct, 0.0001)
        assertEquals(45, vip.messageRetentionDays)
        assertEquals(4, vip.entranceVehicleTier)
        assertEquals(false, vip.preferences["disable_say_hi"])
        assertEquals("frame_golden_flower", vip.visuals?.frame?.id)
        assertEquals("ember_sparkle", vip.visuals?.frame?.animationType)
        assertEquals("vip-tag-8", vip.visuals?.vipTag?.id)

        // Inactive VIP: no visuals, friend limit 300, grant fields absent.
        val inactive = VybeDJson.decodeFromString<VipStatusResponse>("""{"ok":true,"vip":{"level":0,"exp_balance":0,"total_received_coins":0,"active_until":null,"active":false,"custom_id":null,"preferences":{},"free_say_hi_remaining":4,"free_say_hi_max_words":30,"exp_multiplier":1.0,"coins_bonus_pct":0,"gift_discount_pct":0,"friend_bonus":0,"friend_limit":300,"friends_unlimited":false,"room_seat_limit":12,"message_retention_days":0,"show_id_style_level":0,"entrance_vehicle_tier":0,"validity_days":30,"visuals":{}}}""")
        assertFalse(inactive.vip!!.active)
        assertEquals(300, inactive.vip!!.friendLimit)
        assertNull(inactive.vip!!.visuals?.frame)
    }

    @Test
    fun vipDailyReward_decodeWorkerShape() {
        val status = VybeDJson.decodeFromString<VipDailyRewardResponse>("""{"ok":true,"eligible":true,"active":true,"level":5,"amount_coins":28000000,"claimed_today":false,"claimed_coins":0,"day":20000}""")
        assertTrue(status.ok)
        assertTrue(status.eligible)
        assertEquals(28000000L, status.amountCoins)
        assertFalse(status.claimedToday)

        val claim = VybeDJson.decodeFromString<VipDailyRewardResponse>("""{"ok":true,"duplicate":false,"reward":28000000,"coin_balance":36000000,"eligible":true,"active":true,"level":5,"amount_coins":28000000,"claimed_today":true,"claimed_coins":28000000,"day":20000}""")
        assertEquals(28000000L, claim.reward)
        assertEquals(36000000L, claim.coinBalance)
        assertTrue(claim.claimedToday)

        val locked = VybeDJson.decodeFromString<VipDailyRewardResponse>("""{"ok":false,"error":"vip_daily_reward_locked","eligible":false,"active":true,"level":3,"amount_coins":0,"claimed_today":false,"claimed_coins":0,"day":20000}""")
        assertFalse(locked.ok)
        assertEquals("vip_daily_reward_locked", locked.error)
        assertEquals(3, locked.level)
    }

    @Test
    fun vipPreference_decodeWorkerShape() {
        val json = """{"ok":true,"vip":{"level":8,"exp_balance":45000,"total_received_coins":600000000,"active_until":1705000000000,"active":true,"custom_id":null,"preferences":{"disable_say_hi":true},"free_say_hi_remaining":3,"free_say_hi_max_words":30,"exp_multiplier":1.2,"coins_bonus_pct":0.05,"gift_discount_pct":0.1,"friend_bonus":0,"friend_limit":null,"friends_unlimited":true,"room_seat_limit":20,"message_retention_days":45,"show_id_style_level":8,"entrance_vehicle_tier":4,"validity_days":30}}"""
        val decoded = VybeDJson.decodeFromString<VipPreferenceResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(true, decoded.vip?.preferences?.get("disable_say_hi"))
    }

    @Test
    fun vipUniqueId_decodeWorkerShape() {
        val json = """{"ok":true,"custom_id":"7777","vip":{"level":15,"exp_balance":90000,"total_received_coins":1500000000,"active_until":1705000000000,"active":true,"custom_id":"7777","custom_id_expires_at":1702592000000,"preferences":{},"free_say_hi_remaining":4,"free_say_hi_max_words":30,"exp_multiplier":1.4,"coins_bonus_pct":0.1,"gift_discount_pct":0.2,"friend_bonus":0,"friend_limit":null,"friends_unlimited":true,"room_seat_limit":30,"message_retention_days":45,"show_id_style_level":14,"entrance_vehicle_tier":11,"validity_days":30}}"""
        val decoded = VybeDJson.decodeFromString<ChangeVipUniqueIdResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("7777", decoded.customId)
        assertEquals(15, decoded.vip?.level)
        assertEquals("7777", decoded.vip?.customId)
    }

    @Test
    fun vipSayHi_decodeWorkerShape() {
        val json = """{"ok":true,"usage":{"used":1,"remaining":3,"max_words":30,"message_id":"msg1"}}"""
        val decoded = VybeDJson.decodeFromString<VipSayHiResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.usage?.used)
        assertEquals(3, decoded.usage?.remaining)
        assertEquals("msg1", decoded.usage?.messageId)
    }

    @Test
    fun vipSupportTickets_decodeWorkerShape() {
        val list = VybeDJson.decodeFromString<VipSupportTicketsResponse>("""{"ok":true,"tickets":[{"id":"t1","subject":"Login issue","status":"open","created_at":1700000000000,"updated_at":1700000000000}]}""")
        assertTrue(list.ok)
        assertEquals(1, list.tickets.size)
        assertEquals("open", list.tickets[0].status)

        val detail = VybeDJson.decodeFromString<VipSupportTicketResponse>("""{"ok":true,"ticket":{"id":"t1","subject":"Login issue","status":"open","created_at":1700000000000,"updated_at":1700001000000},"messages":[{"id":"m1","sender_type":"user","body":"Cannot log in","created_at":1700000000000},{"id":"m2","sender_type":"support","body":"Please try again","created_at":1700000500000}]}""")
        assertEquals("t1", detail.ticket?.id)
        assertEquals(2, detail.messages.size)
        assertEquals("support", detail.messages[1].senderType)

        val created = VybeDJson.decodeFromString<CreateVipSupportTicketResponse>("""{"ok":true,"ticket_id":"t2"}""")
        assertEquals("t2", created.ticketId)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        // SendGiftRequest: room gift carries room_id; DM gift omits it.
        assertEquals(
            """{"room_id":"r1","sender_user_id":"u1","receiver_user_id":"u2","gift_id":"rose","coin_cost":100,"count":3,"idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(SendGiftRequest("r1", "u1", "u2", "rose", 100, 3, "1700000000000-1-2")),
        )
        assertEquals(
            """{"sender_user_id":"u1","receiver_user_id":"u2","gift_id":"rose","coin_cost":100,"count":1,"idempotency_key":"1700000000000-1-2"}""",
            VybeDJson.encodeToString(SendGiftRequest(null, "u1", "u2", "rose", 100, 1, "1700000000000-1-2")),
        )
        // PurchaseUniqueIdRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","public_id":"7777"}""",
            VybeDJson.encodeToString(PurchaseUniqueIdRequest("u1", "7777")),
        )
        // PurchaseCosmeticRequest: recipient omitted unless gifting.
        assertEquals(
            """{"user_id":"u1","item_id":"bubble-gold"}""",
            VybeDJson.encodeToString(PurchaseCosmeticRequest("u1", "bubble-gold")),
        )
        assertEquals(
            """{"user_id":"u1","item_id":"bubble-gold","recipient_user_id":"u2"}""",
            VybeDJson.encodeToString(PurchaseCosmeticRequest("u1", "bubble-gold", "u2")),
        )
        // EquipCosmeticRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","item_id":"frame_golden_crown"}""",
            VybeDJson.encodeToString(EquipCosmeticRequest("u1", "frame_golden_crown")),
        )
        // UpdateVipPreferenceRequest: exact Dart body.
        assertEquals(
            """{"key":"disable_say_hi","enabled":true}""",
            VybeDJson.encodeToString(UpdateVipPreferenceRequest("disable_say_hi", true)),
        )
        // ChangeVipUniqueIdRequest: exact Dart body.
        assertEquals(
            """{"custom_id":"7777"}""",
            VybeDJson.encodeToString(ChangeVipUniqueIdRequest("7777")),
        )
        // SendVipSayHiRequest: exact Dart body.
        assertEquals(
            """{"receiver_user_id":"u2","message":"Hi there"}""",
            VybeDJson.encodeToString(SendVipSayHiRequest("u2", "Hi there")),
        )
        // CreateVipSupportTicketRequest: exact Dart body.
        assertEquals(
            """{"subject":"Login issue","message":"Cannot log in"}""",
            VybeDJson.encodeToString(CreateVipSupportTicketRequest("Login issue", "Cannot log in")),
        )
        // ReplyVipSupportTicketRequest: exact Dart body.
        assertEquals(
            """{"message":"Thanks, it works now"}""",
            VybeDJson.encodeToString(ReplyVipSupportTicketRequest("Thanks, it works now")),
        )
    }
}
