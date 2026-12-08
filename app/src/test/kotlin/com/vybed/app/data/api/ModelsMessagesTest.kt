package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Messages / DM / calls models (Phase 9 §2.6) — decode the exact
 * shapes the Worker handlers return, and encode the exact request
 * bodies the Dart client sends. No live server involved.
 */
class ModelsMessagesTest {

    @Test
    fun inbox_decodeWorkerShape() {
        val json = """{"ok":true,"inbox":[{"id":"u2","name":"Ravi","preview":"Hello there","avatar_key":"avatars/u2.png","image_key":null,"created_at":1700000000000,"unread":3,"muted":false},{"id":"u3","name":"Asha","preview":"📷 Photo","avatar_key":null,"image_key":"messages/u3/img1.jpg","created_at":"1699900000000","unread":0,"muted":1}]}"""
        val decoded = VybeDJson.decodeFromString<InboxResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.inbox.size)
        assertEquals("u2", decoded.inbox[0].id)
        assertEquals("Ravi", decoded.inbox[0].name)
        assertEquals("Hello there", decoded.inbox[0].preview)
        assertEquals(3, decoded.inbox[0].unread)
        assertFalse(decoded.inbox[0].muted)
        assertNull(decoded.inbox[0].imageKey)
        // Numeric-string created_at + 0/1 muted decode via the lenient scalars.
        assertEquals(1699900000000L, decoded.inbox[1].createdAt)
        assertEquals("📷 Photo", decoded.inbox[1].preview)
        assertEquals("messages/u3/img1.jpg", decoded.inbox[1].imageKey)
        assertTrue(decoded.inbox[1].muted)
    }

    @Test
    fun messageThread_decodeWorkerShape() {
        val json = """{"ok":true,"messages":[{"id":"m1","sender_user_id":"u1","receiver_user_id":"u2","kind":"text","text":"Hi","created_at":1700000000000,"read_at":1700000001000,"image_key":null,"active_bubble_id":null,"active_bubble_asset_key":null,"active_bubble_video_key":null},{"id":"m2","sender_user_id":"u2","receiver_user_id":"u1","kind":"text","text":"","created_at":1700000002000,"read_at":null,"image_key":"messages/u2/pic.jpg","active_bubble_id":"bubble-gold","active_bubble_asset_key":"bubbles/gold.png","active_bubble_video_key":"bubbles/gold.mp4"},{"id":"m3","sender_user_id":"u1","receiver_user_id":"u2","kind":"cp_invite","text":"CP invite","created_at":1700000003000,"read_at":null,"image_key":null}]}"""
        val decoded = VybeDJson.decodeFromString<MessageThreadResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(3, decoded.messages.size)
        assertEquals("text", decoded.messages[0].kind)
        assertEquals(1700000001000L, decoded.messages[0].readAt)
        assertNull(decoded.messages[1].readAt)
        assertEquals("messages/u2/pic.jpg", decoded.messages[1].imageKey)
        assertEquals("bubble-gold", decoded.messages[1].activeBubbleId)
        assertEquals("bubbles/gold.png", decoded.messages[1].activeBubbleAssetKey)
        assertEquals("bubbles/gold.mp4", decoded.messages[1].activeBubbleVideoKey)
        // CP invite DMs carry kind='cp_invite' so the app renders Accept/Reject.
        assertEquals("cp_invite", decoded.messages[2].kind)
    }

    @Test
    fun sendDirectMessage_decodeWorkerShape() {
        val sent = VybeDJson.decodeFromString<SendDirectMessageResponse>("""{"ok":true,"message_id":"m9","image_key":null}""")
        assertTrue(sent.ok)
        assertEquals("m9", sent.messageId)
        assertNull(sent.imageKey)

        // Content filter hit: error body with the category.
        val blocked = VybeDJson.decodeFromString<SendDirectMessageResponse>("""{"ok":false,"error":"content_blocked","category":"profanity"}""")
        assertFalse(blocked.ok)
        assertEquals("content_blocked", blocked.error)
        assertEquals("profanity", blocked.category)

        // DM needs a mutual follow both ways.
        val friends = VybeDJson.decodeFromString<SendDirectMessageResponse>("""{"ok":false,"error":"friends_required"}""")
        assertEquals("friends_required", friends.error)
    }

    @Test
    fun deleteConversation_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<DeleteConversationResponse>("""{"ok":true,"deleted":42}""")
        assertTrue(decoded.ok)
        assertEquals(42L, decoded.deleted)

        // Re-deleting with no new messages hides nothing.
        val again = VybeDJson.decodeFromString<DeleteConversationResponse>("""{"ok":true,"deleted":0}""")
        assertEquals(0L, again.deleted)
    }

    @Test
    fun messageMute_decodeWorkerShape() {
        val muted = VybeDJson.decodeFromString<MessageMuteResponse>("""{"ok":true,"muted_user_ids":["u2","u3"]}""")
        assertTrue(muted.ok)
        assertEquals(listOf("u2", "u3"), muted.mutedUserIds)

        val unmuted = VybeDJson.decodeFromString<MessageMuteResponse>("""{"ok":true,"muted_user_ids":[]}""")
        assertTrue(unmuted.mutedUserIds.isEmpty())

        val err = VybeDJson.decodeFromString<MessageMuteResponse>("""{"ok":false,"error":"invalid_mute_target"}""")
        assertFalse(err.ok)
        assertEquals("invalid_mute_target", err.error)
    }

    @Test
    fun mutedMessageUsers_decodeWorkerShape() {
        val json = """{"ok":true,"users":[{"id":"u2","display_name":"Ravi","avatar_key":"avatars/u2.png","public_id":"7654321"}]}"""
        val decoded = VybeDJson.decodeFromString<MutedMessageUsersResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.users.size)
        assertEquals("Ravi", decoded.users[0].displayName)
        assertEquals("7654321", decoded.users[0].publicId)
    }

    @Test
    fun officialMessages_decodeWorkerShape() {
        val json = """{"ok":true,"notices":[{"id":"n1","title":"Maintenance","body":"Servers down at midnight","created_at":1700000000000}]}"""
        val decoded = VybeDJson.decodeFromString<OfficialMessagesResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.notices.size)
        assertEquals("Maintenance", decoded.notices[0].title)
        assertEquals("Servers down at midnight", decoded.notices[0].body)
    }

    @Test
    fun activityMessages_decodeWorkerShape() {
        val json = """{"ok":true,"activity":[{"id":"wallet:l1","kind":"wallet","title":"gift_sent","body":"+100000 coins • Balance 5200000","created_at":1700000000000,"is_read":false},{"id":"visit:u2:1699900000000","kind":"visitor","title":"Profile visitor","body":"Ravi visited your profile","created_at":1699900000000,"is_read":1},{"id":"gift:ev1","kind":"gift","title":"Gift received","body":"Asha sent a gift worth 500000 coins","created_at":1699800000000,"is_read":0}]}"""
        val decoded = VybeDJson.decodeFromString<ActivityMessagesResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(3, decoded.activity.size)
        assertEquals("wallet", decoded.activity[0].kind)
        assertEquals("wallet:l1", decoded.activity[0].id)
        assertFalse(decoded.activity[0].isRead)
        assertEquals("visitor", decoded.activity[1].kind)
        assertTrue(decoded.activity[1].isRead)
        assertEquals("gift", decoded.activity[2].kind)
        assertFalse(decoded.activity[2].isRead)
    }

    @Test
    fun markActivityRead_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<MarkActivityReadResponse>("""{"ok":true,"read_count":2}""")
        assertTrue(decoded.ok)
        assertEquals(2, decoded.readCount)

        // Unknown ids are ignored by the Worker: 0 receipts.
        val none = VybeDJson.decodeFromString<MarkActivityReadResponse>("""{"ok":true,"read_count":0}""")
        assertEquals(0, none.readCount)
    }

    @Test
    fun redEnvelopes_decodeWorkerShape() {
        val json = """{"ok":true,"envelopes":[{"id":"e1","sender_user_id":"u1","receiver_user_id":"u2","amount":500000,"status":"open","created_at":1700000000000,"expires_at":1700086400000,"claimed_at":null,"sender_name":"Me","receiver_name":"Ravi","claimed_by_me":0},{"id":"e2","sender_user_id":"u3","receiver_user_id":"u2","amount":null,"status":"open","created_at":1700000001000,"expires_at":1700086401000,"claimed_at":null,"sender_name":"Asha","receiver_name":"Ravi","claimed_by_me":false}]}"""
        val decoded = VybeDJson.decodeFromString<RedEnvelopesResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.envelopes.size)
        assertEquals(500000L, decoded.envelopes[0].amount)
        assertEquals("open", decoded.envelopes[0].status)
        assertNull(decoded.envelopes[0].claimedAt)
        assertFalse(decoded.envelopes[0].claimedByMe)
        // The amount is hidden (null) from viewers who are neither
        // sender nor claimer.
        assertNull(decoded.envelopes[1].amount)
        assertEquals("Asha", decoded.envelopes[1].senderName)
    }

    @Test
    fun sendRedEnvelope_decodeWorkerShape() {
        val sent = VybeDJson.decodeFromString<SendRedEnvelopeResponse>("""{"ok":true,"envelope_id":"e9","expires_at":1700086400000}""")
        assertTrue(sent.ok)
        assertEquals("e9", sent.envelopeId)
        assertEquals(1700086400000L, sent.expiresAt)

        // VIP6+ required, or not enough coins.
        val err = VybeDJson.decodeFromString<SendRedEnvelopeResponse>("""{"ok":false,"error":"insufficient_coins_or_vip_expired"}""")
        assertFalse(err.ok)
        assertEquals("insufficient_coins_or_vip_expired", err.error)

        val vip = VybeDJson.decodeFromString<SendRedEnvelopeResponse>("""{"ok":false,"error":"vip6_required_for_red_envelope"}""")
        assertEquals("vip6_required_for_red_envelope", vip.error)
    }

    @Test
    fun claimRedEnvelope_decodeWorkerShape() {
        val claimed = VybeDJson.decodeFromString<ClaimRedEnvelopeResponse>("""{"ok":true,"amount":500000}""")
        assertTrue(claimed.ok)
        assertEquals(500000L, claimed.amount)
        assertFalse(claimed.duplicate)

        // Re-claim: same amount, duplicate flag, no second credit.
        val dup = VybeDJson.decodeFromString<ClaimRedEnvelopeResponse>("""{"ok":true,"amount":500000,"duplicate":true}""")
        assertTrue(dup.duplicate)
        assertEquals(500000L, dup.amount)

        val err = VybeDJson.decodeFromString<ClaimRedEnvelopeResponse>("""{"ok":false,"error":"envelope_expired_claimed_or_not_for_you"}""")
        assertFalse(err.ok)
        assertEquals("envelope_expired_claimed_or_not_for_you", err.error)
    }

    @Test
    fun directCall_decodeWorkerShape() {
        val json = """{"ok":true,"call":{"id":"c1","caller_user_id":"u1","receiver_user_id":"u2","state":"ringing","created_at":1700000000000,"answered_at":null,"ended_at":null,"updated_at":1700000000000,"call_kind":"direct","cost_coins_per_minute":400000,"receiver_diamonds_per_minute":0,"receiver_earning_eligible":0,"billed_minutes":0,"caller_cost_coins":0,"receiver_reward_diamonds":0,"end_reason":null,"missed_notified":0,"caller_name":"Me","caller_avatar_key":null,"receiver_name":"Ravi","receiver_avatar_key":"avatars/u2.png"}}"""
        val decoded = VybeDJson.decodeFromString<DirectCallResponse>(json)
        assertTrue(decoded.ok)
        val call = decoded.call!!
        assertEquals("c1", call.id)
        assertEquals("ringing", call.state)
        assertEquals(400000L, call.costCoinsPerMinute)
        assertEquals(0L, call.billedMinutes)
        assertFalse(call.receiverEarningEligible)
        assertNull(call.answeredAt)
        assertNull(call.endReason)
        assertEquals("Ravi", call.receiverName)

        // Active call after the first minute was billed.
        val active = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":true,"call":{"id":"c1","caller_user_id":"u1","receiver_user_id":"u2","state":"active","created_at":1700000000000,"answered_at":1700000005000,"ended_at":null,"updated_at":1700000065000,"call_kind":"direct","cost_coins_per_minute":400000,"receiver_diamonds_per_minute":0,"receiver_earning_eligible":0,"billed_minutes":1,"caller_cost_coins":400000,"receiver_reward_diamonds":0,"caller_name":"Me","receiver_name":"Ravi"}}""")
        assertEquals("active", active.call?.state)
        assertEquals(1L, active.call?.billedMinutes)
        assertEquals(400000L, active.call?.callerCostCoins)
        assertEquals(1700000005000L, active.call?.answeredAt)
    }

    @Test
    fun directCall_errorShapes() {
        // Caller cannot afford the first minute.
        val poor = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":false,"error":"insufficient_coins","required_coins":400000}""")
        assertFalse(poor.ok)
        assertEquals("insufficient_coins", poor.error)
        assertEquals(400000L, poor.requiredCoins)
        assertNull(poor.call)

        // Receiver muted all calls (or this caller).
        val muted = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":false,"error":"call_muted"}""")
        assertEquals("call_muted", muted.error)

        // Either side already ringing/active.
        val busy = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":false,"error":"user_busy"}""")
        assertEquals("user_busy", busy.error)

        // No incoming call: ok with a null call.
        val none = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":true,"call":null}""")
        assertTrue(none.ok)
        assertNull(none.call)

        // Respond on a call that stopped ringing.
        val stale = VybeDJson.decodeFromString<DirectCallResponse>("""{"ok":false,"error":"call_not_ringing"}""")
        assertEquals("call_not_ringing", stale.error)
    }

    @Test
    fun callMuteSettings_decodeWorkerShape() {
        val json = """{"ok":true,"mute_all":false,"ringtone":"chime","muted_user_ids":["u3"]}"""
        val decoded = VybeDJson.decodeFromString<CallMuteSettingsResponse>(json)
        assertTrue(decoded.ok)
        assertFalse(decoded.muteAll)
        assertEquals("chime", decoded.ringtone)
        assertEquals(listOf("u3"), decoded.mutedUserIds)

        // Defaults: mute off, classic ringtone, nobody muted.
        val defaults = VybeDJson.decodeFromString<CallMuteSettingsResponse>("""{"ok":true,"mute_all":0,"ringtone":"classic","muted_user_ids":[]}""")
        assertFalse(defaults.muteAll)
        assertEquals("classic", defaults.ringtone)
        assertTrue(defaults.mutedUserIds.isEmpty())

        // Unknown ringtone value passes through (the Worker coerces it to classic server-side).
        val unknown = VybeDJson.decodeFromString<CallMuteSettingsResponse>("""{"ok":true,"mute_all":true,"ringtone":"loud","muted_user_ids":[]}""")
        assertTrue(unknown.muteAll)
        assertEquals("loud", unknown.ringtone)
    }

    @Test
    fun mutedCallUsers_decodeWorkerShape() {
        val json = """{"ok":true,"users":[{"id":"u3","display_name":"Asha","avatar_key":null,"public_id":"1234567"}]}"""
        val decoded = VybeDJson.decodeFromString<MutedCallUsersResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.users.size)
        assertEquals("Asha", decoded.users[0].displayName)
        assertNull(decoded.users[0].avatarKey)
    }

    @Test
    fun pushDevice_decodeWorkerShape() {
        val ok = VybeDJson.decodeFromString<PushDeviceResponse>("""{"ok":true,"enabled":true}""")
        assertTrue(ok.ok)
        assertTrue(ok.enabled)

        // Disabling deletes the token row.
        val off = VybeDJson.decodeFromString<PushDeviceResponse>("""{"ok":true,"enabled":false}""")
        assertFalse(off.enabled)

        // A token belongs to its first registrant.
        val stolen = VybeDJson.decodeFromString<PushDeviceResponse>("""{"ok":false,"error":"push_token_owned_by_another_user"}""")
        assertFalse(stolen.ok)
        assertEquals("push_token_owned_by_another_user", stolen.error)
    }

    @Test
    fun pushPreferences_decodeWorkerShape() {
        val on = VybeDJson.decodeFromString<PushPreferencesResponse>("""{"ok":true,"message_enabled":true}""")
        assertTrue(on.ok)
        assertTrue(on.messageEnabled)

        val off = VybeDJson.decodeFromString<PushPreferencesResponse>("""{"ok":true,"message_enabled":false}""")
        assertFalse(off.messageEnabled)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        // SendDirectMessageRequest: image_key omitted for text-only.
        assertEquals(
            """{"sender_user_id":"u1","receiver_user_id":"u2","text":"Hi"}""",
            VybeDJson.encodeToString(SendDirectMessageRequest("u1", "u2", "Hi")),
        )
        assertEquals(
            """{"sender_user_id":"u1","receiver_user_id":"u2","text":"","image_key":"messages/u1/pic.jpg"}""",
            VybeDJson.encodeToString(SendDirectMessageRequest("u1", "u2", "", "messages/u1/pic.jpg")),
        )
        // DeleteConversationRequest / MuteUserRequest: exact Dart bodies.
        assertEquals(
            """{"user_id":"u1","other_user_id":"u2"}""",
            VybeDJson.encodeToString(DeleteConversationRequest("u1", "u2")),
        )
        assertEquals(
            """{"user_id":"u1","muted_user_id":"u2"}""",
            VybeDJson.encodeToString(MuteUserRequest("u1", "u2")),
        )
        // MarkActivityReadRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","item_ids":["wallet:l1","gift:ev1"]}""",
            VybeDJson.encodeToString(MarkActivityReadRequest("u1", listOf("wallet:l1", "gift:ev1"))),
        )
        // SendRedEnvelopeRequest: exact Dart body — NOTE: no
        // idempotency_key (Dart parity; the Worker reads none here).
        assertEquals(
            """{"sender_user_id":"u1","receiver_user_id":"u2","amount":500000}""",
            VybeDJson.encodeToString(SendRedEnvelopeRequest("u1", "u2", 500000)),
        )
        assertEquals(
            """{"user_id":"u2"}""",
            VybeDJson.encodeToString(ClaimRedEnvelopeRequest("u2")),
        )
        // StartDirectCallRequest / RespondDirectCallRequest / EndDirectCallRequest.
        assertEquals(
            """{"user_id":"u1","receiver_user_id":"u2"}""",
            VybeDJson.encodeToString(StartDirectCallRequest("u1", "u2")),
        )
        assertEquals(
            """{"user_id":"u2","call_id":"c1","accept":true}""",
            VybeDJson.encodeToString(RespondDirectCallRequest("u2", "c1", true)),
        )
        assertEquals(
            """{"user_id":"u1","call_id":"c1"}""",
            VybeDJson.encodeToString(EndDirectCallRequest("u1", "c1")),
        )
        // SetCallMuteSettingsRequest: only set fields are sent.
        assertEquals(
            """{"user_id":"u1","mute_all":true}""",
            VybeDJson.encodeToString(SetCallMuteSettingsRequest("u1", true, null)),
        )
        assertEquals(
            """{"user_id":"u1","ringtone":"chime"}""",
            VybeDJson.encodeToString(SetCallMuteSettingsRequest("u1", null, "chime")),
        )
        assertEquals(
            """{"user_id":"u1","mute_all":false,"ringtone":"gentle"}""",
            VybeDJson.encodeToString(SetCallMuteSettingsRequest("u1", false, "gentle")),
        )
        // RegisterPushDeviceRequest: device_key omitted when unknown
        // (the Worker falls back to the x-device-id header). Note the
        // key order: device_key is last in this model (see the model
        // doc) — the Worker reads the body by key.
        assertEquals(
            """{"user_id":"u1","token":"fcm-token-abc","platform":"android","enabled":true}""",
            VybeDJson.encodeToString(RegisterPushDeviceRequest("u1", "fcm-token-abc", "android", true)),
        )
        assertEquals(
            """{"user_id":"u1","token":"fcm-token-abc","platform":"android","enabled":false,"device_key":"dev-1"}""",
            VybeDJson.encodeToString(RegisterPushDeviceRequest("u1", "fcm-token-abc", "android", false, "dev-1")),
        )
        // PushPreferencesRequest: exact Dart body.
        assertEquals(
            """{"user_id":"u1","message_enabled":false}""",
            VybeDJson.encodeToString(PushPreferencesRequest("u1", false)),
        )
    }
}
