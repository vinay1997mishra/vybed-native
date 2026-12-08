package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for Batch 2 part 4 room chat + top-banner queue. */
class RoomChatLogicTest {

    // ---- Mentions (Flutter mention_autocomplete.dart) ----

    @Test
    fun parseMention_atStart() {
        assertEquals(MentionQuery(0, ""), parseMentionQuery("@", 1))
        assertEquals(MentionQuery(0, "ar"), parseMentionQuery("@ar", 3))
    }

    @Test
    fun parseMention_afterSpace() {
        // Flutter `MentionQuery.start` is the "@" index (3 here);
        // cursor is the text end (6 — "hi @bo" is 6 chars, 8 is out
        // of range and returns null).
        assertEquals(MentionQuery(3, "bo"), parseMentionQuery("hi @bo", 6))
    }

    @Test
    fun parseMention_emailLike_isNull() {
        assertNull(parseMentionQuery("abc@x", 5))
    }

    @Test
    fun parseMention_spaceAfterAt_isNull() {
        assertNull(parseMentionQuery("@a b", 4))
        assertNull(parseMentionQuery("hello", 5))
        assertNull(parseMentionQuery("@a", 99))
    }

    @Test
    fun insertMention_replacesQueryWithNameAndSpace() {
        val (text, cursor) = insertMention(
            "hi @ar",
            MentionQuery(3, "ar"),
            MentionCandidate("u1", "Ara"),
            6,
        )
        assertEquals("hi @Ara ", text)
        assertEquals(8, cursor)
    }

    @Test
    fun mentionCandidates_filtersByNameOrId_cappedAt8() {
        val users = (1..10).map { MentionCandidate("u$it", "Guest$it") } +
            listOf(MentionCandidate("u99", "Ara"))
        assertEquals(listOf("Ara"), mentionCandidates("ar", users).map { it.displayName })
        assertEquals(8, mentionCandidates("", users).size)
    }

    // ---- Cache merge (Flutter local_message_cache.dart) ----

    @Test
    fun mergeChatCache_freshWins_sortedOldestFirst() {
        val cached = listOf(
            ChatCacheRow("id:1", 100L, "A", "old"),
            ChatCacheRow("id:2", 200L, "B", "cached"),
        )
        val fresh = listOf(
            ChatCacheRow("id:2", 200L, "B", "fresh"),
            ChatCacheRow("id:3", 50L, "C", "earliest"),
        )
        val merged = mergeChatCache(cached, fresh)
        assertEquals(listOf("earliest", "old", "fresh"), merged.map { it.text })
    }

    @Test
    fun chatEventKey_idWinsElseContentKey() {
        assertEquals("id:42", chatEventKey("42", "u1", "100", "hi", null))
        assertEquals("u1|100|hi|img", chatEventKey(null, "u1", "100", "hi", "img"))
        assertEquals("u1|100|hi|", chatEventKey("", "u1", "100", "hi", null))
    }

    @Test
    fun chatScrollTarget_lastIndex() {
        assertEquals(0, chatScrollTarget(0))
        assertEquals(0, chatScrollTarget(1))
        assertEquals(4, chatScrollTarget(5))
    }

    // ---- Seat reactions (Flutter room_screen.dart _syncSeatReactions) ----

    @Test
    fun seatReactionFromText_emojiOnly() {
        assertEquals("❤️", seatReactionFromText("❤️"))
        assertNull(seatReactionFromText("hello"))
        assertNull(seatReactionFromText("❤️ hello"))
        assertNull(seatReactionFromText("1234567890123"))
    }

    @Test
    fun pandaMarker_parsesOnlyKnownNames() {
        assertEquals("happy", pandaEmoteNameFromMarker("[panda:happy]"))
        assertNull(pandaEmoteNameFromMarker("[panda:nope]"))
        assertNull(pandaEmoteNameFromMarker("happy"))
        assertTrue(PANDA_EMOTE_NAMES.size == 20)
    }

    @Test
    fun seatReactionDuration_panda5s_emoji3s() {
        assertEquals(5_000L, seatReactionDurationMillis(true))
        assertEquals(3_000L, seatReactionDurationMillis(false))
    }

    @Test
    fun chatMessageOptions_copyAndReport() {
        assertEquals(
            listOf(ChatMessageOption.COPY, ChatMessageOption.REPORT),
            chatMessageOptions(),
        )
    }

    // ---- Top-banner queue (Flutter _enqueueTopBanner / top_room_banner.dart) ----

    @Test
    fun enqueueTopBanner_dedupsByKey_capsAt10() {
        var queue = emptyList<TopBannerItem>()
        var seen = emptySet<String>()
        repeat(12) { i ->
            val (q, s) = enqueueTopBanner(queue, seen, TopBannerItem("k$i", "t$i", TopBannerKind.GIFT))
            queue = q; seen = s
        }
        assertEquals(10, queue.size)
        assertEquals("k2", queue.first().key)
        // Re-delivery of a seen key is ignored.
        val (q2, _) = enqueueTopBanner(queue, seen, TopBannerItem("k5", "dup", TopBannerKind.GIFT))
        assertEquals(10, q2.size)
        assertTrue(q2.none { it.text == "dup" })
    }

    @Test
    fun ownerBannerAutoSlide_is5Seconds() {
        assertEquals(5_000L, OWNER_BANNER_AUTO_SLIDE_MS)
    }

    @Test
    fun topBannerGradient_rocketVariesByLevel() {        assertEquals(listOf(0xFF1565C0L, 0xFF0D47A1L), rocketGradientForLevel(2))
        assertEquals(listOf(0xFF00897BL, 0xFF00695CL), rocketGradientForLevel(5))
        assertEquals(listOf(0xFFFFB300L, 0xFFFF6F00L), rocketGradientForLevel(18))
        assertEquals(listOf(0xFFE91E63L, 0xFF9C27B0L), topBannerGradient(TopBannerKind.GIFT))
        assertEquals(listOf(0xFF00897BL, 0xFF00695CL), topBannerGradient(TopBannerKind.ROCKET, 6))
    }

    @Test
    fun resolveBannerRoute_allFlutterCases() {
        assertEquals(BannerRoute.Welcome, resolveBannerRoute("welcome"))
        assertEquals(BannerRoute.Official, resolveBannerRoute("official-info"))
        assertEquals(BannerRoute.Room("123"), resolveBannerRoute("room:123"))
        assertEquals(BannerRoute.Rankings, resolveBannerRoute("rankings"))
        assertEquals(BannerRoute.Discover, resolveBannerRoute("discover"))
        assertEquals(
            BannerRoute.External("https://example.com/x"),
            resolveBannerRoute("https://example.com/x"),
        )
        assertEquals(BannerRoute.None, resolveBannerRoute("room:"))
        assertEquals(BannerRoute.None, resolveBannerRoute("http://example.com"))
        assertEquals(BannerRoute.None, resolveBannerRoute(""))
    }

    @Test
    fun roomLevelFromGiftTotal_clamped0to30() {
        assertEquals(0, roomLevelFromGiftTotal(0L))
        assertEquals(1, roomLevelFromGiftTotal(10_000_000L))
        assertEquals(30, roomLevelFromGiftTotal(999_000_000L))
    }

    @Test
    fun seatRoleFor_ownerAdminMember() {
        assertEquals(SeatRole.OWNER, seatRoleFor("o", "o", setOf("a")))
        assertEquals(SeatRole.ADMIN, seatRoleFor("a", "o", setOf("a")))
        assertEquals(SeatRole.MEMBER, seatRoleFor("m", "o", setOf("a")))
    }

    @Test
    fun vipNameColor_goldFrom8_purpleFrom5() {
        assertEquals(0xFFFFD54AL, vipNameColorArgb(8))
        assertEquals(0xFFB1A6FFL, vipNameColorArgb(5))
        assertEquals(0xFFFFFFFFL, vipNameColorArgb(0))
        assertNull(vipNameGradientArgb(4))
        assertEquals(2, vipNameGradientArgb(5)?.size)
    }

    @Test
    fun vipExpBoostText_policySteps() {
        assertEquals("1.0x", vipExpBoostText(0))
        assertEquals("1.1x", vipExpBoostText(1))
        assertEquals("1.2x", vipExpBoostText(5))
        assertEquals("1.4x", vipExpBoostText(11))
        assertEquals("1.5x", vipExpBoostText(16))
    }
}
