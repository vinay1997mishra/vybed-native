package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the Phase 1 models ([Models.kt]).
 *
 * Sample JSON is constructed from the Worker handlers (route code +
 * SQL SELECT lists), not from live calls — no network. The tests pin
 * the defensive rules: unknown keys are ignored, missing optional
 * fields are tolerated, numbers may arrive as strings, and D1's 0/1
 * integers are accepted where the model has a boolean.
 */
class ModelsTest {

    @Test
    fun `session response parses full worker payload`() {
        val json = """
            {
              "ok": true,
              "token": "jwt-token",
              "provider": "email",
              "user": {
                "id": "e_abc123",
                "public_id": "12345678",
                "display_name": "Test User",
                "role": "user",
                "role_tag": "coin-seller",
                "coins": 8000000,
                "diamonds": 250,
                "vip_level": 3,
                "avatar_key": "users/e_abc123/dp/pic.jpg",
                "date_of_birth": "2000-01-15",
                "country_code": "IN",
                "country_name": "India",
                "flag_emoji": "🇮🇳",
                "gender": "male",
                "bio": "hello",
                "profile_setup_required": 0,
                "age_change_count": 1,
                "country_change_count": 0,
                "gender_change_count": 0,
                "language": "English"
              }
            }
        """.trimIndent()
        val session = VybeDJson.decodeFromString<SessionResponse>(json)
        assertTrue(session.ok)
        assertEquals("jwt-token", session.token)
        assertEquals("email", session.provider)
        val user = session.user!!
        assertEquals("e_abc123", user.id)
        assertEquals("12345678", user.publicId)
        assertEquals("Test User", user.displayName)
        assertEquals("coin-seller", user.roleTag)
        assertEquals(8_000_000L, user.coins)
        assertEquals(250L, user.diamonds)
        assertEquals(3, user.vipLevel)
        assertEquals("IN", user.countryCode)
        assertFalse(user.profileSetupRequired)
        assertEquals(1, user.ageChangeCount)
    }

    @Test
    fun `session response tolerates missing optional fields and unknown keys`() {
        val json = """
            {
              "ok": true,
              "token": "jwt-token",
              "user": {"id": "g_xyz", "display_name": "G User"},
              "some_future_key": {"nested": true},
              "another_unknown": 42
            }
        """.trimIndent()
        val session = VybeDJson.decodeFromString<SessionResponse>(json)
        assertTrue(session.ok)
        assertEquals("g_xyz", session.user?.id)
        assertEquals("G User", session.user?.displayName)
        // Missing numeric fields stay null (not zero) — callers keep
        // their current balance instead of overwriting with 0.
        assertNull(session.user?.coins)
        assertNull(session.user?.diamonds)
        assertNull(session.user?.vipLevel)
        assertNull(session.provider)
    }

    @Test
    fun `session response tolerates numbers as strings and 1 as true`() {
        val json = """
            {
              "ok": true,
              "token": "t",
              "user": {
                "id": "e_1",
                "coins": "8000000",
                "diamonds": "120",
                "vip_level": "5",
                "profile_setup_required": 1
              }
            }
        """.trimIndent()
        val session = VybeDJson.decodeFromString<SessionResponse>(json)
        assertEquals(8_000_000L, session.user?.coins)
        assertEquals(120L, session.user?.diamonds)
        assertEquals(5, session.user?.vipLevel)
        assertTrue(session.user?.profileSetupRequired == true)
    }

    @Test
    fun `empty object decodes to defaults without crashing`() {
        val session = VybeDJson.decodeFromString<SessionResponse>("{}")
        assertFalse(session.ok)
        assertNull(session.token)
        assertNull(session.user)
        val rooms = VybeDJson.decodeFromString<RoomListResponse>("{}")
        assertTrue(rooms.rooms.isEmpty())
        val wallet = VybeDJson.decodeFromString<WalletResponse>("{}")
        assertNull(wallet.wallet)
        assertTrue(wallet.ledger.isEmpty())
    }

    @Test
    fun `auth config parses google client id and otp flag`() {
        val config = VybeDJson.decodeFromString<AuthConfig>(
            """{"ok":true,"google_web_client_id":"123.apps.googleusercontent.com","email_otp_configured":true}""",
        )
        assertTrue(config.ok)
        assertEquals("123.apps.googleusercontent.com", config.googleWebClientId)
        assertTrue(config.emailOtpConfigured)
    }

    @Test
    fun `api config parses settings map and announcements`() {
        val json = """
            {
              "ok": true,
              "settings": {
                "feature.voice": {"enabled": true},
                "feature.gifts": {"enabled": false, "message": "off"},
                "maintenance": {"enabled": false, "message": ""}
              },
              "announcements": [
                {"id": "a1", "title": "Hello", "body": "World", "updated_at": 1700000000000}
              ]
            }
        """.trimIndent()
        val config = VybeDJson.decodeFromString<ApiConfig>(json)
        assertTrue(config.isFeatureEnabled("feature.voice"))
        assertFalse(config.isFeatureEnabled("feature.gifts"))
        assertTrue(config.isFeatureEnabled("feature.not_present"))
        assertEquals(1, config.announcements.size)
        assertEquals("Hello", config.announcements[0].title)
        assertEquals(1_700_000_000_000L, config.announcements[0].updatedAt)
    }

    @Test
    fun `email otp start and verify responses parse`() {
        val start = VybeDJson.decodeFromString<EmailOtpStartResponse>(
            """{"ok":true,"request_id":"otp-abc","email":"a@b.c","purpose":"signup","expires_at":1700000600000}""",
        )
        assertTrue(start.ok)
        assertEquals("otp-abc", start.requestId)
        assertEquals(1_700_000_600_000L, start.expiresAt)

        val verify = VybeDJson.decodeFromString<EmailOtpVerifyResponse>(
            """{"ok":true,"email":"a@b.c","purpose":"signup","setup_token":"tok123","expires_at":1700000900000}""",
        )
        assertEquals("tok123", verify.setupToken)

        val error = VybeDJson.decodeFromString<EmailOtpStartResponse>(
            """{"ok":false,"error":"email_already_registered"}""",
        )
        assertFalse(error.ok)
        assertEquals("email_already_registered", error.error)
        assertNull(error.requestId)
    }

    @Test
    fun `room list parses worker listRooms shape`() {
        val json = """
            {
              "ok": true,
              "rooms": [
                {
                  "id": "12345678",
                  "display_id": "12345678",
                  "name": "Party Night",
                  "owner_name": "Host",
                  "owner_user_id": "u_1",
                  "online": 7,
                  "seat_count": 12,
                  "avatar_key": "rooms/12345678/avatar-x.jpg",
                  "party_mode": "Friends-making Party",
                  "room_mode": "voice",
                  "vip_only": 5,
                  "locked": 0,
                  "country_code": "IN",
                  "future_field": "ignored"
                },
                {"id": "87654321", "name": "Quiet Room", "owner_name": "H2", "owner_user_id": "u_2"}
              ]
            }
        """.trimIndent()
        val list = VybeDJson.decodeFromString<RoomListResponse>(json)
        assertEquals(2, list.rooms.size)
        val first = list.rooms[0]
        assertEquals("12345678", first.roomNumber)
        assertEquals(7, first.online)
        assertEquals(12, first.seatCount)
        assertEquals(5, first.vipOnlyLevel)
        assertFalse(first.locked)
        // Second room: every default applies, nothing crashes.
        val second = list.rooms[1]
        assertEquals(0, second.online)
        assertEquals(12, second.seatCount)
        assertEquals("Friends-making Party", second.partyMode)
        assertEquals("voice", second.roomMode)
        assertEquals("87654321", second.roomNumber)
    }

    @Test
    fun `wallet response parses user-row wallet plus ledger`() {
        val json = """
            {
              "ok": true,
              "wallet": {
                "id": "e_abc123",
                "display_name": "Test User",
                "coins": 8000000,
                "diamonds": 120,
                "vip_level": 0,
                "role": "user"
              },
              "ledger": [
                {"id": "l1", "kind": "gift_sent", "amount": -100, "balance_after": 7999900,
                 "reference_id": "g1", "created_at": 1700000000000}
              ]
            }
        """.trimIndent()
        val wallet = VybeDJson.decodeFromString<WalletResponse>(json)
        assertTrue(wallet.ok)
        assertEquals(8_000_000L, wallet.wallet?.coins)
        assertEquals(120L, wallet.wallet?.diamonds)
        assertEquals(1, wallet.ledger.size)
        assertEquals(-100L, wallet.ledger[0].amount)
        assertEquals(7_999_900L, wallet.ledger[0].balanceAfter)
    }

    @Test
    fun `gift catalog entry parses priced catalog shape`() {
        val json = """
            {
              "ok": true,
              "gifts": [
                {"id": "rose", "name": "Rose", "emoji": "🌹", "coin_cost": 100,
                 "vip_level": 0, "category": "normal",
                 "svga_key": "gifts/svga/rose.svga",
                 "asset_key": "gifts/normal-3d/rose.png"},
                {"id": "crown", "name": "Crown", "coin_cost": "1000", "category": "normal"}
              ]
            }
        """.trimIndent()
        val catalog = VybeDJson.decodeFromString<GiftCatalogResponse>(json)
        assertEquals(2, catalog.gifts.size)
        val rose = catalog.gifts[0]
        assertEquals("rose", rose.id)
        assertEquals(100L, rose.coinCost)
        assertEquals("gifts/svga/rose.svga", rose.svgaKey)
        assertFalse(rose.ownerPriceOverride)
        assertEquals(1000L, catalog.gifts[1].coinCost)
        assertNull(catalog.gifts[1].emoji)
    }

    @Test
    fun `room members parse loadRoomMemberRows shape`() {
        val json = """
            {
              "ok": true,
              "members": [
                {"user_id": "u_1", "display_name": "Owner", "seat_index": 0,
                 "mic_muted": 0, "is_owner": 1, "is_admin": 0, "chat_banned": 0,
                 "active_vip_level": 10, "public_id": "12345678"},
                {"user_id": "u_2", "display_name": "Guest", "seat_index": null,
                 "mic_muted": 1, "is_owner": 0, "is_admin": 0, "chat_banned": 0}
              ]
            }
        """.trimIndent()
        val members = VybeDJson.decodeFromString<RoomMembersResponse>(json)
        assertEquals(2, members.members.size)
        val owner = members.members[0]
        assertTrue(owner.isOwner)
        assertFalse(owner.micMuted)
        assertEquals(0, owner.seatIndex)
        assertEquals(10, owner.activeVipLevel)
        val guest = members.members[1]
        assertNull(guest.seatIndex)
        assertTrue(guest.micMuted)
    }
}
