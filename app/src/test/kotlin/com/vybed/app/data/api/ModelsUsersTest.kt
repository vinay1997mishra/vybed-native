package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Users / social model tests (Phase 9, group §2.2): decode the exact
 * JSON shapes the Worker sends (verified from the handlers — see
 * `ModelsUsers.kt`), plus request encoding. No network.
 */
class ModelsUsersTest {

    @Test
    fun socialStatsResponse_decodesWorkerShape() {
        val json = """{"ok":true,"stats":{"user_id":"u1","following_count":3,"followers_count":12,"lifetime_sent_coins":5000000,"lifetime_received_coins":9000000,"total_recharged_usd_cents":2500,"wealth":{"level":2,"next_threshold":10000000,"thresholds":[100000,500000,1000000]},"charm":{"level":1,"next_threshold":500000,"thresholds":[100000,500000]},"dollar_level":{"level":0,"next_threshold":100,"thresholds":[100,500]}}}"""
        val decoded = VybeDJson.decodeFromString<SocialStatsResponse>(json)
        assertTrue(decoded.ok)
        val stats = decoded.stats!!
        assertEquals(3L, stats.followingCount)
        assertEquals(12L, stats.followersCount)
        assertEquals(5_000_000L, stats.lifetimeSentCoins)
        assertEquals(2, stats.wealth.level)
        assertEquals(10_000_000L, stats.wealth.nextThreshold)
        assertEquals(1, stats.charm.level)
    }

    @Test
    fun visitorsResponse_last50PlusTotal() {
        val json = """{"ok":true,"visitors":[{"user_id":"u9","display_name":"Ara","avatar_key":"users/u9/dp/a.webp","first_visited_at":"2026-12-01T10:00:00Z","last_visited_at":"2026-12-07T09:00:00Z","visit_count":4}],"total":123}"""
        val decoded = VybeDJson.decodeFromString<VisitorsResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(123L, decoded.total)
        assertEquals(1, decoded.visitors.size)
        val row = decoded.visitors[0]
        assertEquals("u9", row.effectiveId)
        assertEquals("Ara", row.displayName)
        assertEquals(4L, row.visitCount)
    }

    @Test
    fun followersResponse_idKeyAndMutual() {
        val json = """{"ok":true,"followers":[{"id":"u2","public_id":"P123","display_name":"Rio","avatar_key":null,"created_at":"2026-12-02T00:00:00Z","mutual":true}]}"""
        val decoded = VybeDJson.decodeFromString<FollowersResponse>(json)
        assertEquals(1, decoded.followers.size)
        val row = decoded.followers[0]
        assertEquals("u2", row.effectiveId)
        assertEquals("P123", row.publicId)
        assertTrue(row.mutual)
    }

    @Test
    fun searchResponse_roomsAndUsers() {
        val json = """{"ok":true,"rooms":[{"id":"r1","name":"Party"}],"users":[{"user_id":"u3","display_name":"Mia"}]}"""
        val decoded = VybeDJson.decodeFromString<SearchResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1, decoded.rooms.size)
        assertEquals("r1", decoded.rooms[0].id)
        assertEquals(1, decoded.users.size)
        assertEquals("u3", decoded.users[0].effectiveId)
    }

    @Test
    fun profileMediaResponse_slotMap() {
        val json = """{"ok":true,"media":{"slot1":"users/u1/profile-media-a.webp","slot2":null}}"""
        val decoded = VybeDJson.decodeFromString<ProfileMediaResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("users/u1/profile-media-a.webp", decoded.media["slot1"])
        assertTrue(decoded.media.containsKey("slot2"))
    }

    @Test
    fun medalsResponse_idNameColor() {
        val json = """{"ok":true,"medals":[{"id":"vip","name":"VIP","color":"#D09A0A"},{"id":"gifter","name":"Gift Sender","color":"#A55EEA"},{"id":"rocket","name":"Rocket Lv.3","color":"#FF6B9A","level":3}]}"""
        val decoded = VybeDJson.decodeFromString<MedalsResponse>(json)
        assertEquals(3, decoded.medals.size)
        assertEquals("vip", decoded.medals[0].id)
        assertEquals(3, decoded.medals[2].level)
    }

    @Test
    fun idLevelResponse_statusAndRewards() {
        val json = """{"ok":true,"level":{"level":5,"exp":1200,"exp_to_next":13000,"total_exp":25000,"gift_coins_consumed":4000,"gift_coins_per_exp":400,"daily_exp":145,"daily_rewards":{"room_entry":70,"room_share":75},"claimed_levels":[1,2],"rewards":[{"level":1,"unlocked":true,"items":[{"id":"gift-1","label":"Level 1 gift","kind":"gift"}],"claimed":true},{"level":5,"unlocked":true,"items":[{"id":"gift-5","label":"Level 5 gift","kind":"gift"},{"id":"medal-5","label":"Lv.5 medal","kind":"medal"}],"claimed":false}]}}"""
        val decoded = VybeDJson.decodeFromString<IdLevelResponse>(json)
        assertTrue(decoded.ok)
        val status = decoded.level!!
        assertEquals(5, status.level)
        assertEquals(400L, status.giftCoinsPerExp)
        assertEquals(listOf(1, 2), status.claimedLevels)
        assertEquals(2, status.rewards.size)
        assertTrue(status.rewards[0].claimed)
        assertFalse(status.rewards[1].claimed)
        assertEquals("medal", status.rewards[1].items[1].kind)
    }

    @Test
    fun blockedUsersResponse_userIdKey() {
        val json = """{"ok":true,"blocked":[{"user_id":"u7","display_name":"Bad","public_id":"Hidden","avatar_key":null,"created_at":"2026-12-03T00:00:00Z"}]}"""
        val decoded = VybeDJson.decodeFromString<BlockedUsersResponse>(json)
        assertEquals(1, decoded.blocked.size)
        assertEquals("u7", decoded.blocked[0].effectiveId)
        assertEquals("Hidden", decoded.blocked[0].publicId)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        assertEquals(
            """{"user_id":"u1","target_user_id":"u2","follow":true}""",
            VybeDJson.encodeToString(SetUserFollowRequest("u1", "u2", true)),
        )
        assertEquals(
            """{"user_id":"u1","target_user_id":"u2","blocked":false}""",
            VybeDJson.encodeToString(SetUserBlockedRequest("u1", "u2", false)),
        )
        assertEquals(
            """{"slot":"slot1","asset_key":"users/u1/profile-media-a.webp"}""",
            VybeDJson.encodeToString(SaveProfileMediaRequest("slot1", "users/u1/profile-media-a.webp")),
        )
        assertEquals(
            """{"slot":"slot1","confirm_remove":true}""",
            VybeDJson.encodeToString(DeleteProfileMediaRequest("slot1", true)),
        )
        assertEquals(
            """{"user_id":"u1","level":5}""",
            VybeDJson.encodeToString(ClaimIdLevelRewardRequest("u1", 5)),
        )
    }
}
