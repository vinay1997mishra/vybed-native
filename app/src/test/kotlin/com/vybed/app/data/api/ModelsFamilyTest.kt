package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Family models (Phase 9 §2.8) — decode the exact shapes the Worker
 * handlers return, and encode the exact request bodies the Dart
 * client sends. No live server involved.
 */
class ModelsFamilyTest {

    @Test
    fun familyList_decodeWorkerShape() {
        // `level` is an OBJECT {level, next_exp} in list rows — not a
        // plain int (see ModelsFamily.kt header).
        val decoded = VybeDJson.decodeFromString<FamilyListResponse>(
            """{"ok":true,"families":[{"id":"family-abc","name":"VybeD Family","tag":"VYBED","notice":"Welcome to VybeD Family ❤️","leader_user_id":"u1","experience":"3240000000","wallet_coins":40500000,"logo_key":"families/family-abc/logo.png","approval_required":1,"created_at":1700000000000,"updated_at":1700000000000,"leader_name":"Ravi","leader_avatar_key":"a/u1.png","leader_country_code":"IN","member_count":44,"level":{"level":4,"next_exp":4367000000},"member_limit":83}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(1, decoded.families.size)
        val row = decoded.families[0]
        assertEquals("family-abc", row.id)
        assertEquals("VYBED", row.tag)
        // Numeric-string experience decodes via the lenient scalars.
        assertEquals(3240000000L, row.experience)
        assertEquals(40500000L, row.walletCoins)
        assertTrue(row.approvalRequired)
        assertEquals("Ravi", row.leaderName)
        assertEquals("IN", row.leaderCountryCode)
        assertEquals(44, row.memberCount)
        assertEquals(4, row.level.level)
        assertEquals(4367000000L, row.level.nextExp)
        assertEquals(83, row.memberLimit)
    }

    @Test
    fun familyState_decodeWorkerShape() {
        // `level` is a PLAIN INT here (spread) with `next_exp` beside it.
        val decoded = VybeDJson.decodeFromString<FamilyStateResponse>(
            """{"ok":true,"family":{"id":"family-abc","name":"VybeD Family","tag":"VYBED","notice":"Welcome!","leader_user_id":"u1","experience":3240000000,"wallet_coins":40500000,"logo_key":"families/family-abc/logo.png","approval_required":0,"name_changed_at":1700000000000,"tag_changed_at":1700000000000,"my_role":"manager","level":4,"next_exp":4367000000},"members":[{"user_id":"u1","role":"leader","joined_at":1700000000000,"display_name":"Ravi","avatar_key":"a/u1.png","public_id":"100001","received_coins":9000000,"last_seen_at":1700000001000},{"user_id":"u2","role":"member","joined_at":1700000001000,"display_name":"Asha","avatar_key":"","public_id":"Hidden","received_coins":0,"last_seen_at":0}],"join_requests":[{"user_id":"u3","created_at":1700000002000,"display_name":"Meera","avatar_key":""}]}""",
        )
        assertTrue(decoded.ok)
        val family = decoded.family
        assertEquals("family-abc", family?.id)
        assertEquals("manager", family?.myRole)
        assertEquals(4, family?.level)
        assertEquals(4367000000L, family?.nextExp)
        assertFalse(family?.approvalRequired ?: true)
        assertEquals(2, decoded.members.size)
        assertEquals("leader", decoded.members[0].role)
        assertEquals(9000000L, decoded.members[0].receivedCoins)
        assertEquals(1700000001000L, decoded.members[0].lastSeenAt)
        assertEquals("Hidden", decoded.members[1].publicId)
        assertEquals(0L, decoded.members[1].lastSeenAt)
        assertEquals(1, decoded.joinRequests.size)
        assertEquals("u3", decoded.joinRequests[0].userId)
        assertTrue(decoded.availableFamilies.isEmpty())
    }

    @Test
    fun familyState_notInFamily() {
        val decoded = VybeDJson.decodeFromString<FamilyStateResponse>(
            """{"ok":true,"family":null,"members":[],"join_requests":[],"available_families":[{"id":"family-abc","name":"VybeD Family","tag":"VYBED","notice":"","leader_user_id":"u1","experience":3240000000,"wallet_coins":0,"logo_key":"","approval_required":1,"created_at":0,"updated_at":0,"leader_name":"Ravi","leader_avatar_key":"","leader_country_code":"IN","member_count":44,"level":{"level":4,"next_exp":4367000000},"member_limit":83}]}""",
        )
        assertTrue(decoded.ok)
        assertNull(decoded.family)
        assertTrue(decoded.members.isEmpty())
        assertEquals(1, decoded.availableFamilies.size)
        assertEquals("family-abc", decoded.availableFamilies[0].id)
    }

    @Test
    fun createFamily_decodeWorkerShape() {
        val paid = VybeDJson.decodeFromString<CreateFamilyResponse>(
            """{"ok":true,"family_id":"family-abc","price_coins":90000000,"free":false}""",
        )
        assertTrue(paid.ok)
        assertEquals("family-abc", paid.familyId)
        assertEquals(90000000L, paid.priceCoins)
        assertFalse(paid.free)

        // Free creation (Wealth >= 30 / VIP >= 6): price 0.
        val free = VybeDJson.decodeFromString<CreateFamilyResponse>(
            """{"ok":true,"family_id":"family-xyz","price_coins":0,"free":true}""",
        )
        assertTrue(free.free)
        assertEquals(0L, free.priceCoins)

        val error = VybeDJson.decodeFromString<CreateFamilyResponse>(
            """{"ok":false,"error":"insufficient_coins"}""",
        )
        assertFalse(error.ok)
        assertEquals("insufficient_coins", error.error)
        assertNull(error.familyId)
    }

    @Test
    fun createFamily_requestEncoding() {
        val encoded = VybeDJson.encodeToString(
            CreateFamilyRequest("u1", "VybeD Family", "VYBED", true, "families/logo.png", "1700000000000-1-2"),
        )
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"name\":\"VybeD Family\""))
        assertTrue(encoded.contains("\"tag\":\"VYBED\""))
        // approval_required is REQUIRED (no default) so it is encoded
        // even when true — VybeDJson omits default-valued fields.
        assertTrue(encoded.contains("\"approval_required\":true"))
        assertTrue(encoded.contains("\"logo_key\":\"families/logo.png\""))
        assertTrue(encoded.contains("\"idempotency_key\":\"1700000000000-1-2\""))

        // No logo: the key is omitted (the Worker then throws logo_required).
        val noLogo = VybeDJson.encodeToString(
            CreateFamilyRequest("u1", "VybeD Family", "VYBED", false, null, "1700000000000-3-4"),
        )
        assertTrue(noLogo.contains("\"approval_required\":false"))
        assertFalse(noLogo.contains("logo_key"))
    }

    @Test
    fun requestFamilyJoin_decodeWorkerShape() {
        // Open family: direct join.
        val joined = VybeDJson.decodeFromString<FamilyJoinRequestResponse>(
            """{"ok":true,"joined":true}""",
        )
        assertTrue(joined.ok)
        assertTrue(joined.joined)

        // Approval family: request sent, `joined` absent -> false.
        val requested = VybeDJson.decodeFromString<FamilyJoinRequestResponse>(
            """{"ok":true}""",
        )
        assertTrue(requested.ok)
        assertFalse(requested.joined)

        val error = VybeDJson.decodeFromString<FamilyJoinRequestResponse>(
            """{"ok":false,"error":"already_in_family"}""",
        )
        assertFalse(error.ok)
        assertEquals("already_in_family", error.error)

        val encoded = VybeDJson.encodeToString(FamilyJoinRequest("u2", "family-abc"))
        assertEquals("""{"user_id":"u2","family_id":"family-abc"}""", encoded)
    }

    @Test
    fun resolveFamilyJoin_decodeWorkerShape() {
        val approved = VybeDJson.decodeFromString<FamilyJoinResolveResponse>(
            """{"ok":true,"approved":true}""",
        )
        assertTrue(approved.ok)
        assertTrue(approved.approved)

        // An admin rejecting: only leader/manager may reject.
        val denied = VybeDJson.decodeFromString<FamilyJoinResolveResponse>(
            """{"ok":false,"error":"family_permission_required"}""",
        )
        assertFalse(denied.ok)
        assertEquals("family_permission_required", denied.error)

        val encoded = VybeDJson.encodeToString(ResolveFamilyJoinRequest("u1", "u3", true))
        assertTrue(encoded.contains("\"approve\":true"))
    }

    @Test
    fun setFamilyAdminAndRole_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilySetRoleResponse>(
            """{"ok":true,"role":"admin"}""",
        )
        assertTrue(decoded.ok)
        assertEquals("admin", decoded.role)

        val limited = VybeDJson.decodeFromString<FamilySetRoleResponse>(
            """{"ok":false,"error":"family_admin_limit"}""",
        )
        assertEquals("family_admin_limit", limited.error)

        // Dart parity: the admin boolean is REQUIRED and encoded even
        // when false (demote to member).
        val adminEncoded = VybeDJson.encodeToString(SetFamilyAdminRequest("u1", "u2", false))
        assertTrue(adminEncoded.contains("\"admin\":false"))
        assertFalse(adminEncoded.contains("role"))

        // Worker role form: appointing a manager (no Dart call site).
        val roleEncoded = VybeDJson.encodeToString(SetFamilyRoleRequest("u1", "u2", "manager"))
        assertTrue(roleEncoded.contains("\"role\":\"manager\""))
        assertFalse(roleEncoded.contains("admin"))
    }

    @Test
    fun leaveFamily_decodeWorkerShape() {
        // Leader leaving alone: the family is disbanded.
        val disbanded = VybeDJson.decodeFromString<FamilyLeaveResponse>(
            """{"ok":true,"disbanded":true}""",
        )
        assertTrue(disbanded.ok)
        assertTrue(disbanded.disbanded)

        // Plain member leaving.
        val left = VybeDJson.decodeFromString<FamilyLeaveResponse>("""{"ok":true}""")
        assertTrue(left.ok)
        assertFalse(left.disbanded)

        val error = VybeDJson.decodeFromString<FamilyLeaveResponse>(
            """{"ok":false,"error":"family_leader_cannot_leave"}""",
        )
        assertEquals("family_leader_cannot_leave", error.error)
    }

    @Test
    fun updateFamilyNameTag_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<UpdateFamilyNameTagResponse>(
            """{"ok":true,"name":"VybeD Family","tag":"VYBED","name_changed_at":1700000000000,"tag_changed_at":1700000000000}""",
        )
        assertTrue(decoded.ok)
        assertEquals("VybeD Family", decoded.name)
        assertEquals(1700000000000L, decoded.nameChangedAt)

        // Name-only update: tag is omitted from the body.
        val encoded = VybeDJson.encodeToString(UpdateFamilyNameTagRequest("u1", "New Name", null))
        assertTrue(encoded.contains("\"name\":\"New Name\""))
        assertFalse(encoded.contains("tag"))

        val tooSoon = VybeDJson.decodeFromString<UpdateFamilyNameTagResponse>(
            """{"ok":false,"error":"family_name_change_too_soon"}""",
        )
        assertEquals("family_name_change_too_soon", tooSoon.error)
    }

    @Test
    fun updateFamilyNotice_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyNoticeResponse>(
            """{"ok":true,"notice":"Welcome to the family!"}""",
        )
        assertTrue(decoded.ok)
        assertEquals("Welcome to the family!", decoded.notice)

        val encoded = VybeDJson.encodeToString(UpdateFamilyNoticeRequest("u1", "Welcome!"))
        assertEquals("""{"user_id":"u1","notice":"Welcome!"}""", encoded)
    }

    @Test
    fun sendFamilyCoins_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<SendFamilyCoinsResponse>(
            """{"ok":true,"transfer_id":"family-transfer-1","receiver_user_id":"u2","coins":1000000,"coin_balance":4000000,"family_experience":3241000000,"family_level":{"level":4,"next_exp":4367000000}}""",
        )
        assertTrue(decoded.ok)
        assertEquals("family-transfer-1", decoded.transferId)
        assertEquals(1000000L, decoded.coins)
        assertEquals(4000000L, decoded.coinBalance)
        assertEquals(3241000000L, decoded.familyExperience)
        assertEquals(4, decoded.familyLevel?.level)

        // Insufficient coins comes back as HTTP 409 with the same body.
        val error = VybeDJson.decodeFromString<SendFamilyCoinsResponse>(
            """{"ok":false,"error":"insufficient_coins"}""",
        )
        assertFalse(error.ok)
        assertEquals("insufficient_coins", error.error)

        val encoded = VybeDJson.encodeToString(
            SendFamilyCoinsRequest("u2", 1000000L, "1700000000000-5-6"),
        )
        assertTrue(encoded.contains("\"receiver_user_id\":\"u2\""))
        assertTrue(encoded.contains("\"coins\":1000000"))
        assertTrue(encoded.contains("\"idempotency_key\":\"1700000000000-5-6\""))
    }

    @Test
    fun familyWalletTransfers_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyWalletTransfersResponse>(
            """{"ok":true,"transfers":[{"id":"family-transfer-1","sender_user_id":"u1","receiver_user_id":"u2","coins":1000000,"created_at":1700000000000,"sender_name":"Ravi","sender_avatar_key":"a/u1.png","sender_public_id":"100001","receiver_name":"Asha","receiver_avatar_key":"","receiver_public_id":"100002"}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(1, decoded.transfers.size)
        val row = decoded.transfers[0]
        assertEquals("u1", row.senderUserId)
        assertEquals("Ravi", row.senderName)
        assertEquals("100002", row.receiverPublicId)
        assertEquals(1000000L, row.coins)
    }

    @Test
    fun familyVault_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyVaultResponse>(
            """{"ok":true,"history":[{"id":"vault-1","kind":"level_up","detail":"Reached Lv.4","coins":10125000,"created_at":1700000000000},{"id":"vault-2","kind":"monthly_rank","detail":"Monthly rank No.1 (2026-11)","coins":40500000,"created_at":1699990000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(2, decoded.history.size)
        assertEquals("level_up", decoded.history[0].kind)
        assertEquals(10125000L, decoded.history[0].coins)
        assertEquals("monthly_rank", decoded.history[1].kind)
        assertEquals(40500000L, decoded.history[1].coins)
    }

    @Test
    fun familyCheckIn_decodeWorkerShape() {
        // Fresh check-in: +405,000 EXP + 8,100 coins.
        val fresh = VybeDJson.decodeFromString<FamilyCheckInResponse>(
            """{"ok":true,"already_checked_in":false,"exp_awarded":405000,"coins_awarded":8100}""",
        )
        assertTrue(fresh.ok)
        assertFalse(fresh.alreadyCheckedIn)
        assertEquals(405000L, fresh.expAwarded)
        assertEquals(8100L, fresh.coinsAwarded)

        // Same-day repeat: original EXP, no coins_awarded key.
        val repeat = VybeDJson.decodeFromString<FamilyCheckInResponse>(
            """{"ok":true,"already_checked_in":true,"exp_awarded":405000}""",
        )
        assertTrue(repeat.alreadyCheckedIn)
        assertEquals(405000L, repeat.expAwarded)
        assertEquals(0L, repeat.coinsAwarded)

        val error = VybeDJson.decodeFromString<FamilyCheckInResponse>(
            """{"ok":false,"error":"join_family_first"}""",
        )
        assertEquals("join_family_first", error.error)
    }

    @Test
    fun familyTasks_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyTasksResponse>(
            """{"ok":true,"signed_in":true,"sign_in_exp":405000,"stay":{"minutes":12,"awarded":false},"mic":{"minutes":10,"awarded":true}}""",
        )
        assertTrue(decoded.ok)
        assertTrue(decoded.signedIn)
        assertEquals(405000L, decoded.signInExp)
        assertEquals(12, decoded.stay.minutes)
        assertFalse(decoded.stay.awarded)
        assertEquals(10, decoded.mic.minutes)
        assertTrue(decoded.mic.awarded)
    }

    @Test
    fun familyTaskProgress_decodeWorkerShape() {
        // Mic threshold (10 min) reached: awarded now.
        val awarded = VybeDJson.decodeFromString<FamilyTaskProgressResponse>(
            """{"ok":true,"kind":"mic","minutes":10,"threshold":10,"awarded":true,"awarded_now":true,"exp_awarded":2025000,"coins_awarded":8100}""",
        )
        assertTrue(awarded.ok)
        assertEquals("mic", awarded.kind)
        assertEquals(10, awarded.minutes)
        assertEquals(10, awarded.threshold)
        assertTrue(awarded.awardedNow)
        assertEquals(2025000L, awarded.expAwarded)
        assertEquals(8100L, awarded.coinsAwarded)

        // Stay below the 20-min threshold: no award yet.
        val pending = VybeDJson.decodeFromString<FamilyTaskProgressResponse>(
            """{"ok":true,"kind":"stay","minutes":12,"threshold":20,"awarded":false,"awarded_now":false,"exp_awarded":0,"coins_awarded":0}""",
        )
        assertEquals(20, pending.threshold)
        assertFalse(pending.awarded)

        val error = VybeDJson.decodeFromString<FamilyTaskProgressResponse>(
            """{"ok":false,"error":"not_in_family_room"}""",
        )
        assertEquals("not_in_family_room", error.error)

        val encoded = VybeDJson.encodeToString(FamilyTaskProgressRequest("u1", "stay", 1))
        assertEquals("""{"user_id":"u1","kind":"stay","minutes":1}""", encoded)
    }

    @Test
    fun familyDetail_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyDetailResponse>(
            """{"ok":true,"family":{"id":"family-abc","name":"VybeD Family","tag":"VYBED","notice":"Welcome!","leader_user_id":"u1","leader_name":"Ravi","leader_avatar_key":"a/u1.png","experience":3240000000,"level":4,"next_exp":4367000000,"level_band":{"min":1,"max":5,"colour":"teal"},"monthly_exp":1200000000,"rank":"Bronze III","rank_progress":300000000,"rank_need":900000000,"rank_next":"Bronze II","wallet_coins":40500000,"logo_key":"families/family-abc/logo.png","approval_required":1,"member_count":44,"check_ins_today":12,"my_contributed_exp":405000,"is_member":true,"my_role":"member"},"top_members":{"charm":{"rank":1,"user_id":"u2","display_name":"Asha","avatar_key":"","public_id":"100002","role":"member","given_exp":0,"received_exp":500000000,"active_minutes":0,"value":500000000},"wealth":null,"active":{"rank":1,"user_id":"u1","display_name":"Ravi","avatar_key":"a/u1.png","public_id":"100001","role":"leader","given_exp":0,"received_exp":0,"active_minutes":320,"value":320}},"members":[{"user_id":"u1","role":"leader","joined_at":1700000000000,"display_name":"Ravi","avatar_key":"a/u1.png","public_id":"100001","received_coins":0,"last_seen_at":1700000001000}],"join_requests":[],"room":{"id":"100001","name":"Ravi's Room","owner_user_id":"u1","seat_count":12,"live_count":8,"family_live_count":5},"wheel":{"draws_total":8,"draws_used":2,"draws_left":6,"has_spun":false,"spins_left":1,"top_prize":653064,"segments":[104490,130614,174150,217689,261225,326535,435375,653064]}}""",
        )
        assertTrue(decoded.ok)
        val family = decoded.family
        assertEquals("family-abc", family?.id)
        assertEquals(4, family?.level)
        assertEquals(4367000000L, family?.nextExp)
        assertEquals("teal", family?.levelBand?.colour)
        assertEquals(1, family?.levelBand?.min)
        assertEquals(5, family?.levelBand?.max)
        assertEquals(1200000000L, family?.monthlyExp)
        assertEquals("Bronze III", family?.rank)
        assertEquals(300000000L, family?.rankProgress)
        assertEquals(900000000L, family?.rankNeed)
        assertEquals("Bronze II", family?.rankNext)
        assertEquals(40500000L, family?.walletCoins)
        assertEquals(44, family?.memberCount)
        assertEquals(12, family?.checkInsToday)
        assertTrue(family?.isMember ?: false)
        assertEquals("member", family?.myRole)
        assertEquals("Asha", decoded.topMembers.charm?.displayName)
        assertEquals(500000000L, decoded.topMembers.charm?.value)
        assertNull(decoded.topMembers.wealth)
        assertEquals(320L, decoded.topMembers.active?.activeMinutes)
        assertEquals(1, decoded.members.size)
        assertEquals("100001", decoded.room?.id)
        assertEquals(8, decoded.room?.liveCount)
        assertEquals(5, decoded.room?.familyLiveCount)
        val wheel = decoded.wheel
        assertEquals(8, wheel?.drawsTotal)
        assertEquals(6, wheel?.drawsLeft)
        assertFalse(wheel?.hasSpun ?: true)
        assertEquals(1, wheel?.spinsLeft)
        assertEquals(653064L, wheel?.topPrize)
        assertEquals(listOf(104490L, 130614L, 174150L, 217689L, 261225L, 326535L, 435375L, 653064L), wheel?.segments)
    }

    @Test
    fun familyDetail_nonMember() {
        // Outsiders see no vault balance and no role.
        val decoded = VybeDJson.decodeFromString<FamilyDetailResponse>(
            """{"ok":true,"family":{"id":"family-abc","name":"VybeD Family","tag":"VYBED","notice":"","leader_user_id":"u1","leader_name":"Ravi","leader_avatar_key":"","experience":0,"level":1,"next_exp":1783000000,"level_band":{"min":1,"max":5,"colour":"teal"},"monthly_exp":0,"rank":"Iron III","rank_progress":0,"rank_need":225000000,"rank_next":"Iron II","wallet_coins":null,"logo_key":"","approval_required":1,"member_count":1,"check_ins_today":0,"my_contributed_exp":0,"is_member":false,"my_role":null},"top_members":{"charm":null,"wealth":null,"active":null},"members":[],"join_requests":[],"room":null,"wheel":{"draws_total":5,"draws_used":0,"draws_left":5,"has_spun":false,"spins_left":1,"top_prize":653064,"segments":[104490,130614,174150,217689,261225,326535,435375,653064]}}""",
        )
        assertTrue(decoded.ok)
        assertNull(decoded.family?.walletCoins)
        assertNull(decoded.family?.myRole)
        assertFalse(decoded.family?.isMember ?: true)
        assertNull(decoded.room)
        assertEquals(5, decoded.wheel?.drawsTotal)
    }

    @Test
    fun familyMonthlyRanking_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyMonthlyRankingResponse>(
            """{"ok":true,"kind":"charm","month_key":"2026-12","members":[{"rank":1,"user_id":"u2","display_name":"Asha","avatar_key":"","public_id":"100002","role":"member","given_exp":100000,"received_exp":500000000,"active_minutes":45,"value":500000000},{"rank":2,"user_id":"u1","display_name":"Ravi","avatar_key":"a/u1.png","public_id":"100001","role":"leader","given_exp":200000,"received_exp":100000000,"active_minutes":320,"value":100000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals("charm", decoded.kind)
        assertEquals("2026-12", decoded.monthKey)
        assertEquals(2, decoded.members.size)
        assertEquals(1, decoded.members[0].rank)
        assertEquals(500000000L, decoded.members[0].value)
        assertEquals(320L, decoded.members[1].activeMinutes)

        val error = VybeDJson.decodeFromString<FamilyMonthlyRankingResponse>(
            """{"ok":false,"error":"family_not_found"}""",
        )
        assertEquals("family_not_found", error.error)
    }

    @Test
    fun familyTrends_decodeWorkerShape() {
        // liked_by_me arrives as 0/1 from the Worker's EXISTS() check.
        val decoded = VybeDJson.decodeFromString<FamilyTrendsResponse>(
            """{"ok":true,"posts":[{"id":"family-post-1","user_id":"u1","display_name":"Ravi","avatar_key":"a/u1.png","text":"I was born!","created_at":1700000000000,"like_count":3,"comment_count":1,"liked_by_me":1},{"id":"family-post-2","user_id":"u2","display_name":"Asha","avatar_key":"","text":"Hello family!","created_at":1700000001000,"like_count":0,"comment_count":0,"liked_by_me":0}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(2, decoded.posts.size)
        assertEquals("I was born!", decoded.posts[0].text)
        assertEquals(3, decoded.posts[0].likeCount)
        assertTrue(decoded.posts[0].likedByMe)
        assertFalse(decoded.posts[1].likedByMe)
    }

    @Test
    fun familyTrendWrites_decodeWorkerShape() {
        val post = VybeDJson.decodeFromString<CreateFamilyTrendPostResponse>(
            """{"ok":true,"post_id":"family-post-9"}""",
        )
        assertEquals("family-post-9", post.postId)
        assertEquals(
            """{"user_id":"u1","text":"Hello family!"}""",
            VybeDJson.encodeToString(CreateFamilyTrendPostRequest("u1", "Hello family!")),
        )

        // Like is a toggle: a second tap unlikes.
        val liked = VybeDJson.decodeFromString<LikeFamilyTrendPostResponse>(
            """{"ok":true,"liked":true}""",
        )
        assertTrue(liked.liked)
        val unliked = VybeDJson.decodeFromString<LikeFamilyTrendPostResponse>(
            """{"ok":true,"liked":false}""",
        )
        assertFalse(unliked.liked)
        assertEquals(
            """{"user_id":"u1","post_id":"family-post-1"}""",
            VybeDJson.encodeToString(LikeFamilyTrendPostRequest("u1", "family-post-1")),
        )

        val comment = VybeDJson.decodeFromString<CommentFamilyTrendPostResponse>(
            """{"ok":true,"comment_id":"family-comment-7"}""",
        )
        assertEquals("family-comment-7", comment.commentId)
        assertEquals(
            """{"user_id":"u1","post_id":"family-post-1","text":"Welcome!"}""",
            VybeDJson.encodeToString(CommentFamilyTrendPostRequest("u1", "family-post-1", "Welcome!")),
        )
    }

    @Test
    fun familyTrendComments_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyTrendCommentsResponse>(
            """{"ok":true,"comments":[{"id":"family-comment-7","user_id":"u2","display_name":"Asha","avatar_key":"","text":"Welcome!","created_at":1700000001000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(1, decoded.comments.size)
        assertEquals("Welcome!", decoded.comments[0].text)

        val error = VybeDJson.decodeFromString<FamilyTrendCommentsResponse>(
            """{"ok":false,"error":"family_post_not_found"}""",
        )
        assertEquals("family_post_not_found", error.error)
    }

    @Test
    fun familyWeekly_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyWeeklyResponse>(
            """{"ok":true,"family_id":"family-abc","family_name":"VybeD Family","week_key":"2026-12-07","week_ends_at":1700000000000,"server_time":1699990000000,"total":200000000,"tier_index":0,"tiers":[{"threshold":148500000,"leader_coins":6750000,"reached":true},{"threshold":315000000,"leader_coins":15150000,"reached":false},{"threshold":765000000,"leader_coins":37875000,"reached":false}],"next_tier_threshold":315000000,"eligibility_coins":7200000,"this_period":{"total":200000000,"ranking":[{"rank":1,"user_id":"u1","display_name":"Ravi","avatar_key":"a/u1.png","role":"leader","weekly_gifts":150000000},{"rank":2,"user_id":"u2","display_name":"Asha","avatar_key":"","role":"member","weekly_gifts":50000000}]},"last_period":{"total":100000000,"ranking":[{"rank":1,"user_id":"u2","display_name":"Asha","avatar_key":"","role":"member","weekly_gifts":100000000}]},"last_period_week_key":"2026-11-30","my_rank":1,"my_weekly_gifts":150000000,"last_settled":[{"user_id":"u1","kind":"leader","rank_value":0,"coins":6750000,"detail":"Weekly tier 1"},{"user_id":"u2","kind":"top","rank_value":1,"coins":2400000,"detail":"Weekly top 1"}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals("2026-12-07", decoded.weekKey)
        assertEquals(200000000L, decoded.total)
        assertEquals(0, decoded.tierIndex)
        assertEquals(3, decoded.tiers.size)
        assertTrue(decoded.tiers[0].reached)
        assertFalse(decoded.tiers[1].reached)
        assertEquals(315000000L, decoded.nextTierThreshold)
        assertEquals(7200000L, decoded.eligibilityCoins)
        assertEquals(2, decoded.thisPeriod.ranking.size)
        assertEquals(150000000L, decoded.thisPeriod.ranking[0].weeklyGifts)
        assertEquals(1, decoded.lastPeriod.ranking.size)
        assertEquals("2026-11-30", decoded.lastPeriodWeekKey)
        assertEquals(1, decoded.myRank)
        assertEquals(150000000L, decoded.myWeeklyGifts)
        assertEquals(2, decoded.lastSettled.size)
        assertEquals("leader", decoded.lastSettled[0].kind)
        assertEquals(2400000L, decoded.lastSettled[1].coins)

        // Top tier reached: no next tier.
        val topTier = VybeDJson.decodeFromString<FamilyWeeklyResponse>(
            """{"ok":true,"tier_index":2,"next_tier_threshold":null,"total":800000000}""",
        )
        assertEquals(2, topTier.tierIndex)
        assertNull(topTier.nextTierThreshold)
    }

    @Test
    fun familyLuckyWheelSpin_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyLuckyWheelSpinResponse>(
            """{"ok":true,"coins":261225,"draws_left":4,"draws_total":7,"top_prize":653064,"segments":[104490,130614,174150,217689,261225,326535,435375,653064]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(261225L, decoded.coins)
        assertEquals(4, decoded.drawsLeft)
        assertEquals(7, decoded.drawsTotal)
        assertEquals(653064L, decoded.topPrize)
        assertEquals(8, decoded.segments.size)

        // Second spin the same day: no double win.
        val spun = VybeDJson.decodeFromString<FamilyLuckyWheelSpinResponse>(
            """{"ok":false,"error":"already_spun"}""",
        )
        assertEquals("already_spun", spun.error)
        val noDraws = VybeDJson.decodeFromString<FamilyLuckyWheelSpinResponse>(
            """{"ok":false,"error":"no_draws_left"}""",
        )
        assertEquals("no_draws_left", noDraws.error)

        val encoded = VybeDJson.encodeToString(
            FamilyLuckyWheelSpinRequest("u1", "family-abc", "1700000000000-7-8"),
        )
        assertTrue(encoded.contains("\"user_id\":\"u1\""))
        assertTrue(encoded.contains("\"family_id\":\"family-abc\""))
        assertTrue(encoded.contains("\"idempotency_key\":\"1700000000000-7-8\""))
    }

    @Test
    fun familyLuckyDrawRecords_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<FamilyLuckyDrawRecordsResponse>(
            """{"ok":true,"records":[{"id":"lucky-draw-1","user_id":"u2","display_name":"Asha","coins":261225,"created_at":1700000000000}]}""",
        )
        assertTrue(decoded.ok)
        assertEquals(1, decoded.records.size)
        assertEquals("Asha", decoded.records[0].displayName)
        assertEquals(261225L, decoded.records[0].coins)
    }

    @Test
    fun familyResponses_emptyObjectDefaults() {
        // A bare {} decodes to defaults, never a crash.
        val list = VybeDJson.decodeFromString<FamilyListResponse>("{}")
        assertFalse(list.ok)
        assertTrue(list.families.isEmpty())
        val state = VybeDJson.decodeFromString<FamilyStateResponse>("{}")
        assertNull(state.family)
        val detail = VybeDJson.decodeFromString<FamilyDetailResponse>("{}")
        assertNull(detail.family)
        assertNull(detail.room)
        assertNull(detail.wheel)
        val weekly = VybeDJson.decodeFromString<FamilyWeeklyResponse>("{}")
        assertEquals(-1, weekly.tierIndex)
        assertEquals(7200000L, weekly.eligibilityCoins)
        val spin = VybeDJson.decodeFromString<FamilyLuckyWheelSpinResponse>("{}")
        assertEquals(0L, spin.coins)
        assertTrue(spin.segments.isEmpty())
    }
}
