package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rooms-core models (Phase 9 §2.3) — decode the exact shapes the
 * Worker handlers return, and encode the exact request bodies the
 * Dart client sends. No live server involved.
 */
class ModelsRoomsTest {

    @Test
    fun controls_decodeWorkerShape() {
        val json = """{"ok":true,"mic_mode":"free","public_screen_enabled":true,"seat_controls":[{"seat_index":0,"locked":false,"room_muted":false}],"seat_requests":[{"user_id":"u1","seat_index":3,"created_at":"2026-12-08T00:00:00Z","display_name":"Asha","avatar_key":"av/1.png"}],"chat_banned":false,"seat_invite":{"seat_index":2,"invited_by":"owner1","created_at":"2026-12-08T00:00:00Z","invited_by_name":"Owner"}}"""
        val decoded = VybeDJson.decodeFromString<RoomControlsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("free", decoded.micMode)
        assertEquals(1, decoded.seatControls.size)
        assertEquals(0, decoded.seatControls[0].seatIndex)
        assertEquals("u1", decoded.seatRequests[0].userId)
        assertEquals(3, decoded.seatRequests[0].seatIndex)
        assertEquals(2, decoded.seatInvite?.seatIndex)
        assertEquals("owner1", decoded.seatInvite?.invitedBy)
    }

    @Test
    fun settings_decodeWorkerShape() {
        val json = """{"ok":true,"settings":{"room_id":"r1","owner_user_id":"u9","name":"Music Room","seat_count":12,"locked":false,"announcement":"Welcome","theme_id":"dark","group_pk_enabled":false,"welcome_image_key":"","party_mode":"Friends-making Party","room_mode":"voice","seat_theme_id":"royal-gold","mic_mode":"free","public_screen_enabled":true,"vip_only":0}}"""
        val decoded = VybeDJson.decodeFromString<RoomSettingsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("r1", decoded.settings?.roomId)
        assertEquals("Music Room", decoded.settings?.name)
        assertEquals(12, decoded.settings?.seatCount)
        assertEquals("royal-gold", decoded.settings?.seatThemeId)
    }

    @Test
    fun settings_decodeOwnerLockCode() {
        // The owner sees `lock_code` when locked; it is not part of the
        // shared model (unknown keys are ignored), so it must not break
        // decoding.
        val json = """{"ok":true,"settings":{"room_id":"r1","name":"Secret","locked":true,"lock_code":"1234","seat_count":8}}"""
        val decoded = VybeDJson.decodeFromString<RoomSettingsResponse>(json)
        assertTrue(decoded.ok)
        assertTrue(decoded.settings!!.locked)
        assertEquals(8, decoded.settings!!.seatCount)
    }

    @Test
    fun themes_decodeWorkerShape() {
        val json = """{"ok":true,"user_price_coins":5000,"user_duration_days":7,"user_free":false,"owner_price_override":true,"themes":[{"id":"t1","name":"Gold","asset_key":"themes/gold.png","price_coins":5000,"created_at":1700000000000,"expires_at":null,"starts_at":null,"owner_global":true,"permanent":false}]}"""
        val decoded = VybeDJson.decodeFromString<RoomThemesResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(5000L, decoded.userPriceCoins)
        assertTrue(decoded.ownerPriceOverride)
        assertEquals("t1", decoded.themes[0].id)
        assertTrue(decoded.themes[0].ownerGlobal)
    }

    @Test
    fun messages_decodeWorkerShape() {
        val json = """{"messages":[{"id":"m1","user_id":"u1","display_name":"Asha","avatar_key":"av/1.png","active_vip_level":5,"is_anonymous":false,"is_room_owner":true,"is_room_admin":false,"text":"hello","created_at":1700000000000,"image_key":null,"active_bubble_id":null,"active_bubble_asset_key":null}],"owner_cleared_at":0,"admin_cleared_at":0}"""
        val decoded = VybeDJson.decodeFromString<RoomMessagesResponse>(json)
        assertEquals(1, decoded.messages.size)
        assertEquals("hello", decoded.messages[0].text)
        assertEquals(5, decoded.messages[0].activeVipLevel)
        assertTrue(decoded.messages[0].isRoomOwner)
    }

    @Test
    fun giftEvents_decodeWorkerShape() {
        val json = """{"ok":true,"events":[{"id":"e1","sender_user_id":"u1","receiver_user_id":"u2","gift_id":"rose","coin_cost":100,"count":3,"lucky_multiplier":2,"lucky_win_coins":500,"created_at":1700000000000,"sender_name":"Asha","receiver_name":"Ravi"}]}"""
        val decoded = VybeDJson.decodeFromString<RoomGiftEventsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(3, decoded.events[0].count)
        assertEquals(2, decoded.events[0].luckyMultiplier)
        assertEquals(500L, decoded.events[0].luckyWinCoins)
    }

    @Test
    fun giftRanking_decodeWorkerShape() {
        val json = """{"ok":true,"ranking":[{"user_id":"u1","display_name":"Asha","avatar_key":"av/1.png","sent_coins":250000,"gift_count":12}]}"""
        val decoded = VybeDJson.decodeFromString<RoomGiftRankingResponse>(json)
        assertEquals(250000L, decoded.ranking[0].sentCoins)
        assertEquals(12, decoded.ranking[0].giftCount)
    }

    @Test
    fun globalRanking_decodeRoomAndUserRows() {
        val roomJson = """{"ok":true,"kind":"room","period":"day","ranking":[{"room_id":"r1","room_name":"Music","display_id":"101","owner_name":"Asha","avatar_key":"av/1.png","is_anonymous":false,"online":23,"score":9000}]}"""
        val roomDecoded = VybeDJson.decodeFromString<GlobalRankingResponse>(roomJson)
        assertEquals("room", roomDecoded.kind)
        assertEquals("r1", roomDecoded.ranking[0].roomId)
        assertEquals(23, roomDecoded.ranking[0].online)

        val userJson = """{"ok":true,"kind":"user","period":"week","ranking":[{"user_id":"u1","public_id":"102","display_name":"Ravi","avatar_key":null,"is_anonymous":false,"score":5000,"gift_count":7}]}"""
        val userDecoded = VybeDJson.decodeFromString<GlobalRankingResponse>(userJson)
        assertEquals("user", userDecoded.kind)
        assertEquals(7, userDecoded.ranking[0].giftCount)
    }

    @Test
    fun rocketReward_decodeWorkerShape() {
        val json = """{"ok":true,"room_id":"r1","rocket_level":1,"tier":{"group":"A","label":"Gold Rocket","max_winners":5,"frame_winners":2,"coin_min":1000,"coin_max":5000,"frame_days":7},"lifetime_total":3000,"target_coins":5000,"target_configured":true,"reached":false,"claimed_count":1,"remaining_winners":4,"entry_rank":2,"claim":null,"can_claim":false}"""
        val decoded = VybeDJson.decodeFromString<RocketRewardResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("A", decoded.tier?.group)
        assertEquals(3000L, decoded.lifetimeTotal)
        assertEquals(4, decoded.remainingWinners)
        assertEquals(2, decoded.entryRank)
        assertFalse(decoded.canClaim)
    }

    @Test
    fun blacklist_decodeWorkerShape() {
        val json = """{"ok":true,"blacklist":[{"user_id":"u7","banned_by":"owner1","created_at":"2026-12-08T00:00:00Z","display_name":"Rogue","public_id":"777","avatar_key":null}]}"""
        val decoded = VybeDJson.decodeFromString<RoomBlacklistResponse>(json)
        assertEquals(1, decoded.blacklist.size)
        assertEquals("u7", decoded.blacklist[0].userId)
        assertEquals("777", decoded.blacklist[0].publicId)
    }

    @Test
    fun claimRoomReward_decodeWorkerShape() {
        val json = """{"ok":true,"amount":10800,"coin_balance":8010800}"""
        val decoded = VybeDJson.decodeFromString<ClaimRoomRewardResponse>(json)
        assertEquals(10800L, decoded.amount)
        assertEquals(8010800L, decoded.coinBalance)
    }

    @Test
    fun banners_decodeWorkerShape() {
        val json = """{"ok":true,"banners":[{"id":"b1","name":"Festival","asset_key":"banners/fest.png","link":"https://example.com","starts_at":1700000000000,"ends_at":1701000000000,"sort_order":1,"updated_at":1700000000000}]}"""
        val decoded = VybeDJson.decodeFromString<BannersResponse>(json)
        assertEquals("Festival", decoded.banners[0].name)
        assertEquals("https://example.com", decoded.banners[0].link)
    }

    @Test
    fun roomBgm_decodeWorkerShape() {
        val json = """{"ok":true,"bgm":{"room_id":"r1","song_title":"Raabta","singer":"Arijit","started_by_user_id":"u1","started_by_name":"Asha","started_at":1700000000000,"status":"playing"}}"""
        val decoded = VybeDJson.decodeFromString<RoomBgmResponse>(json)
        assertEquals("Raabta", decoded.bgm?.songTitle)
        assertEquals("playing", decoded.bgm?.status)
        val stopped = VybeDJson.decodeFromString<RoomBgmResponse>("""{"ok":true,"bgm":null}""")
        assertEquals(null, stopped.bgm)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        // JoinRoomRequest: password omitted when null (Dart conditional).
        assertEquals(
            """{"user_id":"u1","display_name":"Asha"}""",
            VybeDJson.encodeToString(JoinRoomRequest("u1", "Asha")),
        )
        assertEquals(
            """{"user_id":"u1","display_name":"Asha","password":"1234"}""",
            VybeDJson.encodeToString(JoinRoomRequest("u1", "Asha", "1234")),
        )
        // Seat actions (native-api seats/*): actor is the session
        // user, bodies carry no user_id.
        assertEquals(
            """{"seat_index":3}""",
            VybeDJson.encodeToString(TakeSeatRequest(3)),
        )
        assertEquals(
            """{"target_user_id":"u2","muted":true}""",
            VybeDJson.encodeToString(SeatMuteRequest("u2", true)),
        )
        assertEquals(
            """{"target_user_id":"u2","approved":true}""",
            VybeDJson.encodeToString(ResolveRoomSeatRequestRequest("u2", true)),
        )
        // RoomMemberAdminRequest: exact Dart actions.
        assertEquals(
            """{"user_id":"owner1","target_user_id":"u2","action":"set_admin"}""",
            VybeDJson.encodeToString(RoomMemberAdminRequest("owner1", "u2", "set_admin")),
        )
        // SetRoomControlRequest: only set optional fields are sent.
        assertEquals(
            """{"user_id":"owner1","action":"lock_seat","seat_index":2,"locked":true}""",
            VybeDJson.encodeToString(SetRoomControlRequest("owner1", "lock_seat", seatIndex = 2, locked = true)),
        )
        // SaveRoomSettingsRequest: all fields always sent (Dart parity).
        assertEquals(
            """{"user_id":"owner1","name":"Music Room","seat_count":12,"locked":false,"announcement":"Welcome","theme_id":"dark","group_pk_enabled":false,"welcome_image_key":"","party_mode":"Friends-making Party","room_mode":"voice","seat_theme_id":"royal-gold"}""",
            VybeDJson.encodeToString(
                SaveRoomSettingsRequest("owner1", "Music Room", 12, false, "Welcome", "dark", false, "", "Friends-making Party", "voice", "royal-gold"),
            ),
        )
        // SendRoomMessageRequest: image_key omitted when null.
        assertEquals(
            """{"user_id":"u1","text":"hi"}""",
            VybeDJson.encodeToString(SendRoomMessageRequest("u1", "hi")),
        )
        // ClaimRocketRewardRequest: exact Dart body.
        assertEquals(
            """{"rocket_level":2}""",
            VybeDJson.encodeToString(ClaimRocketRewardRequest(2)),
        )
        // ReportRoomRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","reason":"spam","details":"repeated links"}""",
            VybeDJson.encodeToString(ReportRoomRequest("u1", "spam", "repeated links")),
        )
        // CreateRoomThemeRequest: all fields always sent (Dart parity).
        assertEquals(
            """{"name":"Gold","asset_key":"themes/gold.png","policy_confirmed":true,"duration_days":7,"permanent":false}""",
            VybeDJson.encodeToString(CreateRoomThemeRequest("Gold", "themes/gold.png", true, 7, false)),
        )
    }
}
