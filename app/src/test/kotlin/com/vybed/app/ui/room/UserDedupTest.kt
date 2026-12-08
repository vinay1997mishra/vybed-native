package com.vybed.app.ui.room

import com.vybed.app.ui.me.CpRankingEntry
import com.vybed.app.ui.me.VisitorEntry
import com.vybed.app.ui.me.parseVisitors
import com.vybed.app.ui.me.sortCpRanking
import com.vybed.app.ui.settings.BlockedUser
import com.vybed.app.ui.settings.parseBlocklist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * User dedup tests (Mr. Wrong, 2026-12-08, FINAL — 1 ID in 1 room,
 * 1 ID in the gift box). Pure JVM, no Android runtime.
 *
 * The rule under test: every user shows EXACTLY ONCE — a duplicate id
 * collapses to one row, and NO other user disappears because of the
 * dedup. 5 users with 1 duplicate in -> 5 out, never 4.
 */
class UserDedupTest {

    private data class User(val id: String, val name: String)

    private val fiveWithOneDup = listOf(
        User("u1", "Aarav"),
        User("u2", "Meera"),
        User("u3", "Rohan"),
        User("u2", "Meera again"),
        User("u4", "Anita"),
        User("u5", "Kabir"),
    )

    @Test
    fun normalize_leadingZerosAndSpacesAreSameUser() {
        // Tinni rule (public_user_id.dart): "07654001", "0765 4001"
        // and "7654001" are the same user; display-padded "09100001"
        // is stored "9100001" with a 0 in front.
        assertEquals("7654001", normalizeUserId("07654001"))
        assertEquals("7654001", normalizeUserId("0765 4001"))
        assertEquals("7654001", normalizeUserId("7654001"))
        assertEquals("9100001", normalizeUserId("09100001"))
        assertEquals("", normalizeUserId(""))
        assertEquals("", normalizeUserId("000"))
    }

    @Test
    fun dedupe_paddedAndStoredSpellingsCollapseToOne() {
        val out = dedupeByUserId(
            listOf(User("09100001", "A"), User("9100001", "A again"), User("u2", "B")),
        ) { it.id }
        assertEquals(2, out.size)
        assertEquals("09100001", out[0].id) // first occurrence kept, as-is
    }

    @Test
    fun dedupe_idsDifferingBeyondLeadingZerosStayDistinct() {
        // "91000001" vs "9100001" differ by more than leading zeros —
        // they may be two different users, so they must NOT merge.
        val out = dedupeByUserId(
            listOf(User("91000001", "A"), User("9100001", "B")),
        ) { it.id }
        assertEquals(2, out.size)
    }

    @Test
    fun dedupe_duplicateUserShownOnce() {
        val out = dedupeByUserId(
            listOf(User("u1", "A"), User("u1", "A"), User("u2", "B")),
        ) { it.id }
        assertEquals(listOf(User("u1", "A"), User("u2", "B")), out)
    }

    @Test
    fun dedupe_fiveUsersWithOneDuplicate_stillFiveNotFour() {
        val out = dedupeByUserId(fiveWithOneDup) { it.id }
        assertEquals(5, out.size)
        assertEquals(listOf("u1", "u2", "u3", "u4", "u5"), out.map { it.id })
    }

    @Test
    fun dedupe_firstOccurrenceWins_orderKept() {
        val out = dedupeByUserId(fiveWithOneDup) { it.id }
        // The duplicate "u2" keeps its FIRST name, and stays in its
        // first position — it is not moved, renamed, or dropped.
        assertEquals("Meera", out[1].name)
        assertEquals(listOf("u1", "u2", "u3", "u4", "u5"), out.map { it.id })
    }

    @Test
    fun dedupe_emptyListStaysEmpty() {
        assertEquals(emptyList<User>(), dedupeByUserId(emptyList<User>()) { it.id })
    }

    @Test
    fun dedupe_allUniqueUnchanged() {
        val unique = listOf(User("u1", "A"), User("u2", "B"), User("u3", "C"))
        assertEquals(unique, dedupeByUserId(unique) { it.id })
    }

    @Test
    fun dedupe_singleItemUnchanged() {
        val one = listOf(User("u1", "A"))
        assertEquals(one, dedupeByUserId(one) { it.id })
    }

    @Test
    fun dedupeUserIds_plainIdList() {
        assertEquals(
            listOf("a", "b", "c"),
            dedupeUserIds(listOf("a", "b", "a", "c", "b")),
        )
        assertEquals(emptyList<String>(), dedupeUserIds(emptyList()))
    }

    @Test
    fun dedupeRecipients_giftBoxSameUserOnce() {
        val recipients = listOf(
            Recipient("owner", "Aarav"),
            Recipient("guest-1", "Ara"),
            Recipient("guest-1", "Ara"),
            Recipient("guest-2", "Rio"),
        )
        val out = dedupeRecipients(recipients)
        assertEquals(3, out.size)
        assertEquals(listOf("owner", "guest-1", "guest-2"), out.map { it.id })
    }

    @Test
    fun dedupe_dedupsByIdNotByName() {
        // Two DIFFERENT users sharing one name both stay; one user
        // under two names collapses to one.
        val sameName = listOf(User("u1", "Alex"), User("u2", "Alex"))
        assertEquals(2, dedupeByUserId(sameName) { it.id }.size)
        val sameId = listOf(User("u1", "Alex"), User("u1", "Alexander"))
        assertEquals(listOf(User("u1", "Alex")), dedupeByUserId(sameId) { it.id })
    }

    // ---- Seat join: a free seat always joins; only locked / full refuse ----

    @Test
    fun seatJoin_emptySeat_ok() {
        assertEquals(
            SeatJoinResult.OK,
            seatJoinResult(
                seatIndex = 3, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
        assertTrue(
            canTakeSeat(
                seatIndex = 3, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    @Test
    fun seatJoin_lockedEmptySeat_lockedNotOk() {
        assertEquals(
            SeatJoinResult.LOCKED,
            seatJoinResult(
                seatIndex = 5, seatedCount = 3, seatCount = 12,
                lockedSeats = setOf(5), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
        assertFalse(
            canTakeSeat(
                seatIndex = 5, seatedCount = 3, seatCount = 12,
                lockedSeats = setOf(5), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    @Test
    fun seatJoin_fullRoom_fullNotOk() {
        // Every seat taken: an empty-looking index past the seated
        // rows is still FULL, not a free seat.
        assertEquals(
            SeatJoinResult.FULL,
            seatJoinResult(
                seatIndex = 11, seatedCount = 12, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
        // An index past the room is FULL too.
        assertEquals(
            SeatJoinResult.FULL,
            seatJoinResult(
                seatIndex = 12, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    @Test
    fun seatJoin_occupiedSeat_occupied() {
        assertEquals(
            SeatJoinResult.OCCUPIED,
            seatJoinResult(
                seatIndex = 1, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    @Test
    fun seatJoin_bannedUser_banned() {
        assertEquals(
            SeatJoinResult.BANNED,
            seatJoinResult(
                seatIndex = 3, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = setOf("me"),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    @Test
    fun seatJoin_alreadySeated_alreadySeated() {
        assertEquals(
            SeatJoinResult.ALREADY_SEATED,
            seatJoinResult(
                seatIndex = 3, seatedCount = 3, seatCount = 12,
                lockedSeats = emptySet(), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = true,
            ),
        )
    }

    @Test
    fun seatJoin_lockedLastFreeSeat_locked() {
        // The last free seat, locked: LOCKED (not OK, not FULL).
        assertEquals(
            SeatJoinResult.LOCKED,
            seatJoinResult(
                seatIndex = 11, seatedCount = 11, seatCount = 12,
                lockedSeats = setOf(11), bannedUserIds = emptySet(),
                userId = "me", alreadySeated = false,
            ),
        )
    }

    // ---- Dedup applied at the other user-list sites ----

    @Test
    fun visitors_parseVisitors_duplicateUserKeepsNewestOnce() {
        val raw = "[" +
            "{\"user_id\":\"u1\",\"display_name\":\"A\",\"public_id\":\"1\",\"visited_at\":1000}," +
            "{\"user_id\":\"u2\",\"display_name\":\"B\",\"public_id\":\"2\",\"visited_at\":2000}," +
            "{\"user_id\":\"u1\",\"display_name\":\"A\",\"public_id\":\"1\",\"visited_at\":3000}" +
            "]"
        val out: List<VisitorEntry> = parseVisitors(raw)
        assertEquals(listOf("u1", "u2"), out.map { it.userId })
        assertEquals(3000L, out.first { it.userId == "u1" }.visitedAtMillis)
    }

    @Test
    fun cpRanking_samePairTwiceEitherOrder_shownOnce() {
        val entries = listOf(
            CpRankingEntry("a", "b", level = 5, intimacy = 100, activatedAtMillis = 1),
            CpRankingEntry("c", "d", level = 4, intimacy = 90, activatedAtMillis = 1),
            CpRankingEntry("b", "a", level = 5, intimacy = 100, activatedAtMillis = 1),
        )
        val out = sortCpRanking(entries, nowMillis = 10L)
        assertEquals(2, out.size)
        assertEquals(listOf("a", "c"), out.map { it.userA })
    }

    @Test
    fun blocklist_parseBlocklist_duplicateUserKeepsNewestOnce() {
        val raw = "[" +
            "{\"user_id\":\"u1\",\"display_name\":\"A\",\"public_id\":\"1\",\"blocked_at\":1000}," +
            "{\"user_id\":\"u2\",\"display_name\":\"B\",\"public_id\":\"2\",\"blocked_at\":2000}," +
            "{\"user_id\":\"u1\",\"display_name\":\"A\",\"public_id\":\"1\",\"blocked_at\":3000}" +
            "]"
        val out: List<BlockedUser> = parseBlocklist(raw)
        assertEquals(listOf("u1", "u2"), out.map { it.userId })
        assertEquals(3000L, out.first { it.userId == "u1" }.blockedAtMillis)
    }
}
