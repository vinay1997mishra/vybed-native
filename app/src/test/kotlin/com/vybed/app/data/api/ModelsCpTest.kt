package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CP / misc / support models (Phase 9 §2.9) — decode the exact shapes
 * the Worker handlers return, and encode the exact request bodies the
 * Dart client sends. No live server involved.
 */
class ModelsCpTest {

    private val activeCpJson = """{"user_a":"u1","user_b":"u2","state":"active","intimacy":"45000000","level":"1","requested_by":"u1","created_at":1764000000000,"updated_at":1765100000000,"activated_at":1765000000000,"ring_id":"ring-gold-1","ring_name":"Golden Ring","ring_asset_key":"rings/gold.json","ring_tier":3,"cycle_a_to_b":45000000,"cycle_b_to_a":30000000,"pair_a_to_b":45000000,"pair_b_to_a":30000000,"level_sending":45000000,"level_receiving":30000000,"next_level_target":150000000,"next_level_sending_required":150000000,"next_level_receiving_required":150000000,"level_sending_remaining":105000000,"level_receiving_remaining":120000000,"love_days":12,"heartbeat_choice":"A","partner_heartbeat_choice":"B","heartbeat_state":"selecting","heartbeat_choice_a":"A","heartbeat_choice_b":"B","heartbeat_updated_at":1765100000000,"disconnect_state":"none","disconnect_requested_by":null,"disconnect_requested_at":0,"user_a_name":"Ravi","user_a_avatar_key":"a/u1.png","user_a_public_id":"100001","user_b_name":"Asha","user_b_avatar_key":"a/u2.png","user_b_public_id":"100002","previous_level_threshold":0,"next_level_threshold":150000000}"""

    @Test
    fun cpState_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":$activeCpJson}""",
        )
        assertTrue(decoded.ok)
        val cp = decoded.cp
        assertEquals("u1", cp?.userA)
        assertEquals("u2", cp?.userB)
        assertEquals("active", cp?.state)
        // Numeric-string intimacy / level decode via the lenient scalars.
        assertEquals(45000000L, cp?.intimacy)
        assertEquals(1, cp?.level)
        assertEquals("u1", cp?.requestedBy)
        assertEquals(1765000000000L, cp?.activatedAt)
        assertEquals("ring-gold-1", cp?.ringId)
        assertEquals("Golden Ring", cp?.ringName)
        assertEquals("rings/gold.json", cp?.ringAssetKey)
        assertEquals(3, cp?.ringTier)
        assertEquals(45000000L, cp?.cycleAToB)
        assertEquals(30000000L, cp?.cycleBToA)
        assertEquals(45000000L, cp?.levelSending)
        assertEquals(30000000L, cp?.levelReceiving)
        assertEquals(150000000L, cp?.nextLevelTarget)
        assertEquals(105000000L, cp?.levelSendingRemaining)
        assertEquals(120000000L, cp?.levelReceivingRemaining)
        assertEquals(12, cp?.loveDays)
        assertEquals("A", cp?.heartbeatChoice)
        assertEquals("B", cp?.partnerHeartbeatChoice)
        assertEquals("selecting", cp?.heartbeatState)
        assertEquals("none", cp?.disconnectState)
        assertEquals("Ravi", cp?.userAName)
        assertEquals("100002", cp?.userBPublicId)
        assertEquals(0L, cp?.previousLevelThreshold)
        assertEquals(150000000L, cp?.nextLevelThreshold)
        // Partner helpers: the viewer is u1 (user_a), so the partner is u2.
        assertEquals("u2", cp?.partnerId("u1"))
        assertEquals("Asha", cp?.partnerName("u1"))
        assertEquals("a/u2.png", cp?.partnerAvatarKey("u1"))
        // And from the other side.
        assertEquals("u1", cp?.partnerId("u2"))
        assertEquals("Ravi", cp?.partnerName("u2"))
        assertEquals("a/u1.png", cp?.partnerAvatarKey("u2"))
    }

    @Test
    fun cpState_noCp() {
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":null}""",
        )
        assertTrue(decoded.ok)
        assertNull(decoded.cp)
    }

    @Test
    fun cpState_pendingInvite() {
        // Pending: no activation, no ring, no love days; the ring
        // decoration is empty strings + tier 0.
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":{"user_a":"u1","user_b":"u2","state":"pending","intimacy":0,"level":1,"requested_by":"u1","created_at":1764000000000,"updated_at":1764000000000,"ring_id":null,"ring_name":"","ring_asset_key":"","ring_tier":0,"cycle_a_to_b":0,"cycle_b_to_a":0,"pair_a_to_b":0,"pair_b_to_a":0,"level_sending":0,"level_receiving":0,"next_level_target":150000000,"next_level_sending_required":150000000,"next_level_receiving_required":150000000,"level_sending_remaining":150000000,"level_receiving_remaining":150000000,"love_days":0,"heartbeat_choice":null,"partner_heartbeat_choice":null,"heartbeat_state":"idle","disconnect_state":"none","user_a_name":"Ravi","user_b_name":"Asha","previous_level_threshold":0,"next_level_threshold":150000000}}""",
        )
        val cp = decoded.cp
        assertEquals("pending", cp?.state)
        assertEquals(0L, cp?.activatedAt)
        assertNull(cp?.ringId)
        assertEquals("", cp?.ringName)
        assertEquals(0, cp?.ringTier)
        assertEquals(0, cp?.loveDays)
        assertEquals("idle", cp?.heartbeatState)
        assertEquals(150000000L, cp?.levelSendingRemaining)
    }

    @Test
    fun cpRequest_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<CpRequestResponse>(
            """{"ok":true,"cp":$activeCpJson,"coin_balance":80000000}""",
        )
        assertTrue(decoded.ok)
        assertEquals("active", decoded.cp?.state)
        assertEquals(80000000L, decoded.coinBalance)

        // Not enough coins for the 20,000,000 request fee.
        val broke = VybeDJson.decodeFromString<CpRequestResponse>(
            """{"ok":false,"error":"insufficient_coins"}""",
        )
        assertFalse(broke.ok)
        assertEquals("insufficient_coins", broke.error)
        assertNull(broke.cp)
    }

    @Test
    fun cpRequest_requestEncoding() {
        val encoded = VybeDJson.encodeToString(
            CpRequestRequest("u1", "u2", "1700000000000-1-2"),
        )
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"target_user_id\":\"u2\""))
        assertTrue(encoded.contains("\"idempotency_key\":\"1700000000000-1-2\""))
    }

    @Test
    fun cpRespond_decodeWorkerShape() {
        // Accept: the CP is active.
        val accepted = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":$activeCpJson}""",
        )
        assertTrue(accepted.ok)
        assertEquals("active", accepted.cp?.state)

        // Reject: the row is deleted, the 20M fee is NOT refunded, and
        // the response cp is null.
        val rejected = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":null}""",
        )
        assertTrue(rejected.ok)
        assertNull(rejected.cp)

        // Answering your own request is not allowed.
        val waiting = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"cp_request_waiting_for_partner"}""",
        )
        assertEquals("cp_request_waiting_for_partner", waiting.error)
    }

    @Test
    fun cpRespond_requestEncoding() {
        // `accept` is REQUIRED (no default) so both values are encoded.
        val accept = VybeDJson.encodeToString(CpRespondRequest("u2", true))
        assertTrue(accept.contains("\"user_id\":\"u2\""))
        assertTrue(accept.contains("\"accept\":true"))
        val decline = VybeDJson.encodeToString(CpRespondRequest("u2", false))
        assertTrue(decline.contains("\"accept\":false"))
    }

    @Test
    fun cpDisconnectRequest_decodeWorkerShape() {
        // The ask landed: disconnect_state requested, 20M already cut.
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":{"user_a":"u1","user_b":"u2","state":"active","intimacy":45000000,"level":1,"created_at":1764000000000,"updated_at":1765100000000,"activated_at":1765000000000,"disconnect_state":"requested","disconnect_requested_by":"u1","disconnect_requested_at":1765100000000,"heartbeat_state":"idle","user_a_name":"Ravi","user_b_name":"Asha"}}""",
        )
        assertTrue(decoded.ok)
        assertEquals("requested", decoded.cp?.disconnectState)
        assertEquals("u1", decoded.cp?.disconnectRequestedBy)
        assertEquals(1765100000000L, decoded.cp?.disconnectRequestedAt)

        // The ask costs 20,000,000 up front.
        val broke = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"insufficient_coins"}""",
        )
        assertEquals("insufficient_coins", broke.error)
    }

    @Test
    fun cpDisconnectRespond_decodeWorkerShape() {
        // Accept: the row is deleted, cp is null.
        val accepted = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":null}""",
        )
        assertTrue(accepted.ok)
        assertNull(accepted.cp)

        // Refuse: the CP stays, disconnect_state is refused.
        val refused = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":{"user_a":"u1","user_b":"u2","state":"active","intimacy":45000000,"level":1,"created_at":1764000000000,"updated_at":1765100000000,"activated_at":1765000000000,"disconnect_state":"refused","disconnect_requested_by":"u1","disconnect_requested_at":1765100000000,"heartbeat_state":"idle","user_a_name":"Ravi","user_b_name":"Asha"}}""",
        )
        assertEquals("refused", refused.cp?.disconnectState)
    }

    @Test
    fun cpHeartbeat_decodeWorkerShape() {
        // Both chose A: matched.
        val matched = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":{"user_a":"u1","user_b":"u2","state":"active","intimacy":45000000,"level":1,"created_at":1764000000000,"updated_at":1765100000000,"activated_at":1765000000000,"heartbeat_state":"matched","heartbeat_choice":"A","partner_heartbeat_choice":"A","heartbeat_choice_a":"A","heartbeat_choice_b":"A","heartbeat_updated_at":1765100000000,"disconnect_state":"none","user_a_name":"Ravi","user_b_name":"Asha"}}""",
        )
        assertEquals("matched", matched.cp?.heartbeatState)
        assertEquals("A", matched.cp?.heartbeatChoice)
        assertEquals("A", matched.cp?.partnerHeartbeatChoice)

        // A bad choice is rejected, not stored.
        val bad = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"invalid_heartbeat_choice"}""",
        )
        assertEquals("invalid_heartbeat_choice", bad.error)
    }

    @Test
    fun cpHeartbeat_requestEncoding() {
        val choose = VybeDJson.encodeToString(CpHeartbeatRequest("u1", "choose", "A"))
        assertTrue(choose.contains("\"user_id\":\"u1\""))
        assertTrue(choose.contains("\"action\":\"choose\""))
        assertTrue(choose.contains("\"choice\":\"A\""))

        // No choice (start / close / state): the key is omitted.
        val start = VybeDJson.encodeToString(CpHeartbeatRequest("u1", "start", null))
        assertTrue(start.contains("\"action\":\"start\""))
        assertFalse(start.contains("choice"))
    }

    @Test
    fun cpDisconnect_decodeWorkerShape() {
        // Direct breakup: the row is deleted, cp is null.
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":null}""",
        )
        assertTrue(decoded.ok)
        assertNull(decoded.cp)

        val broke = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"insufficient_coins"}""",
        )
        assertEquals("insufficient_coins", broke.error)
    }

    @Test
    fun cpSetRing_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":true,"cp":$activeCpJson}""",
        )
        assertEquals("ring-gold-1", decoded.cp?.ringId)
        assertEquals("Golden Ring", decoded.cp?.ringName)

        // CP not active.
        val notActive = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"cp_not_active"}""",
        )
        assertEquals("cp_not_active", notActive.error)

        // Ring not owned.
        val notOwned = VybeDJson.decodeFromString<CpResponse>(
            """{"ok":false,"error":"ring_not_owned"}""",
        )
        assertEquals("ring_not_owned", notOwned.error)
    }

    @Test
    fun cpSetRing_requestEncoding() {
        val set = VybeDJson.encodeToString(CpSetRingRequest("u1", "ring-gold-1"))
        assertTrue(set.contains("\"user_id\":\"u1\""))
        assertTrue(set.contains("\"ring_id\":\"ring-gold-1\""))

        // `ring_id` is REQUIRED (no default): an empty string IS
        // encoded — that is how the ring is cleared.
        val clear = VybeDJson.encodeToString(CpSetRingRequest("u1", ""))
        assertTrue(clear.contains("\"ring_id\":\"\""))
    }

    @Test
    fun cpMemories_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<CpMemoriesResponse>(
            """{"ok":true,"memories":[{"id":"cp-memory-1","body":"First trip together","created_by":"u1","created_at":1765000000000},{"id":"cp-memory-2","body":"Movie night","created_by":"u2","created_at":1765100000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(2, decoded.memories.size)
        assertEquals("cp-memory-1", decoded.memories[0].id)
        assertEquals("First trip together", decoded.memories[0].body)
        assertEquals("u1", decoded.memories[0].createdBy)
        assertEquals(1765000000000L, decoded.memories[0].createdAt)
        assertEquals("u2", decoded.memories[1].createdBy)
    }

    @Test
    fun addCpMemory_decodeWorkerShapeAndEncoding() {
        // 201: the inserted memory row comes back.
        val decoded = VybeDJson.decodeFromString<AddCpMemoryResponse>(
            """{"ok":true,"memory":{"id":"cp-memory-3","body":"Anniversary dinner","created_by":"u1","created_at":1765200000000}}""",
        )
        assertTrue(decoded.ok)
        assertEquals("cp-memory-3", decoded.memory?.id)
        assertEquals("Anniversary dinner", decoded.memory?.body)

        // No active CP: nothing can be saved.
        val notActive = VybeDJson.decodeFromString<AddCpMemoryResponse>(
            """{"ok":false,"error":"cp_not_active"}""",
        )
        assertEquals("cp_not_active", notActive.error)
        assertNull(notActive.memory)

        val encoded = VybeDJson.encodeToString(AddCpMemoryRequest("u1", "Anniversary dinner"))
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"text\":\"Anniversary dinner\""))
    }

    @Test
    fun cpRanking_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<CpRankingResponse>(
            """{"ok":true,"ranking":[{"user_a":"u1","user_b":"u2","state":"active","intimacy":45000000,"level":2,"created_at":1764000000000,"updated_at":1765100000000,"activated_at":1765000000000,"user_a_name":"Ravi","user_a_avatar_key":"a/u1.png","user_b_name":"Asha","user_b_avatar_key":"a/u2.png","rank":1,"next_level_target":250000000},{"user_a":"u3","user_b":"u4","state":"active","intimacy":12000000,"level":1,"created_at":1764100000000,"updated_at":1765000000000,"activated_at":1765000000000,"user_a_name":"Meera","user_b_name":"Kabir","rank":2,"next_level_target":150000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(2, decoded.ranking.size)
        val first = decoded.ranking[0]
        assertEquals(1, first.rank)
        assertEquals(2, first.level)
        assertEquals(45000000L, first.intimacy)
        assertEquals("Ravi", first.userAName)
        assertEquals("Asha", first.userBName)
        assertEquals("a/u1.png", first.userAAvatarKey)
        assertEquals(250000000L, first.nextLevelTarget)
        assertEquals(1765000000000L, first.activatedAt)
        val second = decoded.ranking[1]
        assertEquals(2, second.rank)
        assertEquals(1, second.level)
        assertEquals("Meera", second.userAName)
        assertEquals("Kabir", second.userBName)
    }

    @Test
    fun feedbackHistory_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FeedbackHistoryResponse>(
            """{"ok":true,"feedback":[{"id":"feedback-1","category":"Bug","message":"Room voice cuts out","device_info":"Pixel 8, Android 14","screenshot_key":"","status":"submitted","created_at":1765000000000},{"id":"feedback-2","category":"Suggestion","message":"Add dark mode","device_info":"","screenshot_key":"users/u1/misc/feedback-abc.jpg","status":"submitted","created_at":1765100000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(2, decoded.feedback.size)
        assertEquals("feedback-1", decoded.feedback[0].id)
        assertEquals("Bug", decoded.feedback[0].category)
        assertEquals("Room voice cuts out", decoded.feedback[0].message)
        assertEquals("Pixel 8, Android 14", decoded.feedback[0].deviceInfo)
        assertEquals("submitted", decoded.feedback[0].status)
        assertEquals("users/u1/misc/feedback-abc.jpg", decoded.feedback[1].screenshotKey)
    }

    @Test
    fun submitFeedback_decodeWorkerShapeAndEncoding() {
        // 201: the inserted row (with user_id) comes back.
        val decoded = VybeDJson.decodeFromString<SubmitFeedbackResponse>(
            """{"ok":true,"feedback":{"id":"feedback-3","user_id":"u1","category":"Bug","message":"Room voice cuts out","device_info":"Pixel 8, Android 14","screenshot_key":"","status":"submitted","created_at":1765200000000}}""",
        )
        assertTrue(decoded.ok)
        assertEquals("feedback-3", decoded.feedback?.id)
        assertEquals("u1", decoded.feedback?.userId)
        assertEquals("Bug", decoded.feedback?.category)

        // Message too short.
        val short = VybeDJson.decodeFromString<SubmitFeedbackResponse>(
            """{"ok":false,"error":"feedback_too_short"}""",
        )
        assertEquals("feedback_too_short", short.error)

        // device_info / screenshot_key are omitted when null (Dart
        // sends them only when non-empty).
        val minimal = VybeDJson.encodeToString(SubmitFeedbackRequest("u1", "Bug", "Room voice cuts out", null, null))
        assertTrue(minimal.contains("\"user_id\":\"u1\""))
        assertTrue(minimal.contains("\"category\":\"Bug\""))
        assertTrue(minimal.contains("\"message\":\"Room voice cuts out\""))
        assertFalse(minimal.contains("device_info"))
        assertFalse(minimal.contains("screenshot_key"))

        val full = VybeDJson.encodeToString(
            SubmitFeedbackRequest("u1", "Bug", "Room voice cuts out", "Pixel 8", "users/u1/misc/feedback-abc.jpg"),
        )
        assertTrue(full.contains("\"device_info\":\"Pixel 8\""))
        assertTrue(full.contains("\"screenshot_key\":\"users/u1/misc/feedback-abc.jpg\""))
    }

    @Test
    fun submitCrashReport_decodeWorkerShapeAndEncoding() {
        // 201: the inserted row comes back.
        val decoded = VybeDJson.decodeFromString<CrashReportResponse>(
            """{"ok":true,"crash":{"id":"crash-1","user_id":"u1","error":"NullPointerException in room","stack":"at RoomScreen.kt:42","route":"room","device_info":"Pixel 8, Android 14","app_version":"1.0.0","created_at":1765200000000}}""",
        )
        assertTrue(decoded.ok)
        assertEquals("crash-1", decoded.crash?.id)
        assertEquals("NullPointerException in room", decoded.crash?.error)
        assertEquals("room", decoded.crash?.route)
        assertEquals("1.0.0", decoded.crash?.appVersion)

        // Rate limit: 5 per user per hour.
        val limited = VybeDJson.decodeFromString<CrashReportResponse>(
            """{"ok":false,"error":"crash_rate_limited"}""",
        )
        assertEquals("crash_rate_limited", limited.error)

        // All six fields are REQUIRED (no defaults): even the empty
        // strings are encoded — Dart sends them all on every call.
        val encoded = VybeDJson.encodeToString(
            CrashReportRequest("u1", "NullPointerException in room", "", "", "", ""),
        )
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"error\":\"NullPointerException in room\""))
        assertTrue(encoded.contains("\"stack\":\"\""))
        assertTrue(encoded.contains("\"route\":\"\""))
        assertTrue(encoded.contains("\"device_info\":\"\""))
        assertTrue(encoded.contains("\"app_version\":\"\""))
    }

    @Test
    fun legalConsent_decodeWorkerShapeAndEncoding() {
        // GET: already accepted.
        val accepted = VybeDJson.decodeFromString<LegalConsentResponse>(
            """{"ok":true,"accepted":true}""",
        )
        assertTrue(accepted.ok)
        assertTrue(accepted.accepted)

        // GET: not accepted yet.
        val notAccepted = VybeDJson.decodeFromString<LegalConsentResponse>(
            """{"ok":true,"accepted":false}""",
        )
        assertFalse(notAccepted.accepted)

        // POST: accepted + version echoed back.
        val posted = VybeDJson.decodeFromString<LegalConsentResponse>(
            """{"ok":true,"accepted":true,"version":"v3"}""",
        )
        assertTrue(posted.accepted)
        assertEquals("v3", posted.version)

        // Missing version.
        val missing = VybeDJson.decodeFromString<LegalConsentResponse>(
            """{"ok":false,"error":"version_required"}""",
        )
        assertEquals("version_required", missing.error)

        val encoded = VybeDJson.encodeToString(AcceptLegalConsentRequest("v3"))
        assertTrue(encoded.contains("\"version\":\"v3\""))
    }

    @Test
    fun h5Sign_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<H5SignResponse>(
            """{"ok":true,"url":"https://example.invalid/assets/secret/h5/abc123/wishing-well.html","exp":1765200120}""",
        )
        assertTrue(decoded.ok)
        assertEquals("https://example.invalid/assets/secret/h5/abc123/wishing-well.html", decoded.url)
        assertEquals(1765200120L, decoded.exp)

        // Key not on the Worker allow-list.
        val invalid = VybeDJson.decodeFromString<H5SignResponse>(
            """{"ok":false,"error":"invalid_h5_page"}""",
        )
        assertEquals("invalid_h5_page", invalid.error)
        assertNull(invalid.url)
    }

    @Test
    fun setRoomAvatar_decodeWorkerShapeAndEncoding() {
        val decoded = VybeDJson.decodeFromString<SetRoomAvatarResponse>(
            """{"ok":true,"avatar_key":"rooms/100001/avatar-1765200000000.jpg"}""",
        )
        assertTrue(decoded.ok)
        assertEquals("rooms/100001/avatar-1765200000000.jpg", decoded.avatarKey)

        // Only the room owner may set the room DP.
        val forbidden = VybeDJson.decodeFromString<SetRoomAvatarResponse>(
            """{"ok":false,"error":"room_owner_required"}""",
        )
        assertEquals("room_owner_required", forbidden.error)

        val encoded = VybeDJson.encodeToString(
            SetRoomAvatarRequest("u1", "rooms/100001/avatar-1765200000000.jpg"),
        )
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"avatar_key\":\"rooms/100001/avatar-1765200000000.jpg\""))
    }

    @Test
    fun fileUpload_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FileUploadResponse>(
            """{"ok":true,"key":"users/u1/dp-1765200000000.jpg"}""",
        )
        assertTrue(decoded.ok)
        assertEquals("users/u1/dp-1765200000000.jpg", decoded.key)

        // A key that is not the caller's own is rejected.
        val rejected = VybeDJson.decodeFromString<FileUploadResponse>(
            """{"ok":false,"error":"file_owner_required"}""",
        )
        assertFalse(rejected.ok)
        assertEquals("file_owner_required", rejected.error)
        assertNull(rejected.key)
    }

    @Test
    fun emptyObjectDefaults() {
        // Every response model decodes `{}` to its defaults — a missing
        // field never crashes.
        assertFalse(VybeDJson.decodeFromString<CpResponse>("{}").ok)
        assertNull(VybeDJson.decodeFromString<CpResponse>("{}").cp)
        assertFalse(VybeDJson.decodeFromString<CpRequestResponse>("{}").ok)
        assertTrue(VybeDJson.decodeFromString<CpMemoriesResponse>("{}").memories.isEmpty())
        assertTrue(VybeDJson.decodeFromString<CpRankingResponse>("{}").ranking.isEmpty())
        assertTrue(VybeDJson.decodeFromString<FeedbackHistoryResponse>("{}").feedback.isEmpty())
        assertFalse(VybeDJson.decodeFromString<LegalConsentResponse>("{}").accepted)
        assertNull(VybeDJson.decodeFromString<H5SignResponse>("{}").url)
        assertNull(VybeDJson.decodeFromString<SetRoomAvatarResponse>("{}").avatarKey)
        assertNull(VybeDJson.decodeFromString<FileUploadResponse>("{}").key)
        val cp = VybeDJson.decodeFromString<CpState>("{}")
        assertEquals("", cp.state)
        assertEquals(1, cp.level)
        assertEquals(0, cp.loveDays)
        assertEquals("idle", cp.heartbeatState)
        assertEquals("none", cp.disconnectState)
    }
}
