package com.vybed.app.ui.room

import com.vybed.app.data.state.isValidOwnerId
import com.vybed.app.data.state.normalizeOwnerId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Treasury tests (Mr. Wrong, 2026-12-08 — FINAL). Pure JVM, no
 * Android runtime: only the pure functions are under test — the
 * [TreasuryStore] class itself only wraps them around prefs.
 *
 * Covers: send / withdraw, amount + ID validation, search
 * (Dashboard -> ID search -> open user -> Manage), VIP grant,
 * diamond deduct, history (both directions + per-user, newest
 * first), and serialize/parse round-trips.
 */
class TreasuryStoreTest {

    private fun fundedState() = TreasuryState(
        treasuryBalance = 10_000L,
        userBalances = mapOf("5" to 1_000L, "7654001" to 500L),
        knownUsers = mapOf("5" to "Aarav"),
    )

    // ---- Send ----

    @Test
    fun send_success_reducesTreasuryAndCreditsUser() {
        val next = applyTreasurySend(fundedState(), "5", 2_000L, nowMs = 1_000L)
        assertEquals(8_000L, next.treasuryBalance)
        assertEquals(3_000L, next.userBalances["5"])
        assertEquals(500L, next.userBalances["7654001"])
    }

    @Test
    fun send_moreThanBalance_validateReturnsErrorAndApplyIsNoOp() {
        val state = fundedState()
        assertEquals(
            "Not enough coins in the Treasury.",
            validateTreasurySend(state.treasuryBalance, "5", "20000"),
        )
        assertEquals(state, applyTreasurySend(state, "5", 20_000L, nowMs = 1_000L))
    }

    @Test
    fun send_invalidAmount_applyIsNoOp() {
        val state = fundedState()
        assertEquals(state, applyTreasurySend(state, "5", 0L, nowMs = 1_000L))
        assertEquals(state, applyTreasurySend(state, "5", -5L, nowMs = 1_000L))
    }

    // ---- Withdraw ----

    @Test
    fun withdraw_success_increasesTreasuryAndDebitsUser() {
        val next = applyTreasuryWithdraw(fundedState(), "5", 400L, nowMs = 1_000L)
        assertEquals(10_400L, next.treasuryBalance)
        assertEquals(600L, next.userBalances["5"])
    }

    @Test
    fun withdraw_moreThanUserBalance_rejected() {
        val state = fundedState()
        assertEquals(
            "That user does not have enough coins in their wallet.",
            validateTreasuryWithdraw(
                userBalance = treasuryUserBalance(state, "5"),
                userIdRaw = "5",
                amountText = "2000",
            ),
        )
        assertEquals(state, applyTreasuryWithdraw(state, "5", 2_000L, nowMs = 1_000L))
    }

    // ---- Amount + ID validation ----

    @Test
    fun amount_zeroNegativeAndText_rejected() {
        assertNull(parseTreasuryAmount("0"))
        assertNull(parseTreasuryAmount("-5"))
        assertNull(parseTreasuryAmount("abc"))
        assertNull(parseTreasuryAmount(""))
        assertEquals(10_000L, parseTreasuryAmount("10,000"))
        assertEquals(5L, parseTreasuryAmount("5"))
    }

    @Test
    fun userId_singleDigit_accepted() {
        assertEquals("5", validateTreasuryUserId("5"))
        assertEquals("7", validateTreasuryUserId("7"))
    }

    @Test
    fun userId_emptyAndLetters_rejected() {
        assertNull(validateTreasuryUserId(""))
        assertNull(validateTreasuryUserId("   "))
        assertNull(validateTreasuryUserId("abc"))
        assertNull(validateTreasuryUserId("12a"))
        assertNull(validateTreasuryUserId("a12"))
    }

    @Test
    fun userId_onlyZeros_rejected() {
        assertNull(validateTreasuryUserId("0"))
        assertNull(validateTreasuryUserId("000"))
    }

    @Test
    fun userId_leadingZeroSpelling_normalizes() {
        assertEquals("5", validateTreasuryUserId("05"))
        assertEquals("7654001", validateTreasuryUserId("07654001"))
        assertEquals("7654001", validateTreasuryUserId("0765 4001"))
    }

    @Test
    fun validateSend_errorsInOrder() {
        val state = fundedState()
        assertNotNull(validateTreasurySend(state.treasuryBalance, "", "100"))
        assertNotNull(validateTreasurySend(state.treasuryBalance, "abc", "100"))
        assertEquals(
            "Enter a coin amount above 0.",
            validateTreasurySend(state.treasuryBalance, "5", "0"),
        )
        assertNull(validateTreasurySend(state.treasuryBalance, "5", "100"))
        assertNull(validateTreasurySend(state.treasuryBalance, "05", "100"))
    }

    // ---- ID validation reuses the Owner Panel rule (no duplicate logic) ----

    @Test
    fun ownerIdValidation_sameRuleAsOwnerPanel() {
        // normalizeOwnerId / isValidOwnerId (AppState) — the Manage
        // screen calls these, it does not re-implement them.
        assertEquals("5", normalizeOwnerId("5"))
        assertEquals("5", normalizeOwnerId("05"))
        assertNull(normalizeOwnerId("abc"))
        assertNull(normalizeOwnerId("0"))
        assertNull(normalizeOwnerId(""))
        assertTrue(isValidOwnerId("7"))
        assertFalse(isValidOwnerId("12a"))
        assertFalse(isValidOwnerId("0"))
    }

    // ---- History ----

    @Test
    fun history_recordsBothDirections_newestFirst() {
        val afterSend = applyTreasurySend(fundedState(), "5", 2_000L, nowMs = 1_000L)
        val afterWithdraw = applyTreasuryWithdraw(afterSend, "5", 500L, nowMs = 2_000L)
        assertEquals(2, afterWithdraw.history.size)
        // Newest first: the withdraw (t=2000) comes before the send (t=1000).
        assertEquals(TreasuryDirection.WITHDRAW, afterWithdraw.history[0].direction)
        assertEquals(500L, afterWithdraw.history[0].amount)
        // Treasury was 8,000 after the send, so +500 withdraw = 8,500
        // (not 10,500 — the funded 10,000 minus the 2,000 send).
        assertEquals(8_500L, afterWithdraw.history[0].treasuryBalanceAfter)
        assertEquals(TreasuryDirection.SEND, afterWithdraw.history[1].direction)
        assertEquals(2_000L, afterWithdraw.history[1].amount)
        assertEquals(8_000L, afterWithdraw.history[1].treasuryBalanceAfter)
        // Before/after wallet values ride along for every move.
        assertEquals(3_000L, afterWithdraw.history[1].newValue)
        assertEquals(1_000L, afterWithdraw.history[1].previousValue)
        assertEquals(2_500L, afterWithdraw.history[0].newValue)
        assertEquals(3_000L, afterWithdraw.history[0].previousValue)
    }

    @Test
    fun repeatSendWithdraw_sameUser_keepsCorrectBalances() {
        var state = fundedState()
        state = applyTreasurySend(state, "5", 2_000L, nowMs = 1_000L)
        state = applyTreasurySend(state, "5", 1_000L, nowMs = 2_000L)
        state = applyTreasuryWithdraw(state, "5", 1_500L, nowMs = 3_000L)
        assertEquals(8_500L, state.treasuryBalance)
        assertEquals(2_500L, state.userBalances["5"])
        assertEquals(3, state.history.size)
    }

    @Test
    fun history_perUser_onlyThatUser() {
        val afterSend = applyTreasurySend(fundedState(), "5", 2_000L, nowMs = 1_000L)
        val afterOther = applyTreasurySend(afterSend, "7654001", 100L, nowMs = 2_000L)
        assertEquals(1, historyForUser(afterOther, "5").size)
        assertEquals(1, historyForUser(afterOther, "7654001").size)
        assertEquals(emptyList<TreasuryRecord>(), historyForUser(afterOther, "7"))
        assertEquals(emptyList<TreasuryRecord>(), historyForUser(afterOther, "abc"))
    }

    // ---- Dashboard search ----

    @Test
    fun search_exactInternalId_found() {
        val dir = treasuryDirectory(fundedState())
        val found = findTreasuryUser("7654001", dir)
        assertNotNull(found)
        assertEquals("7654001", found?.userId)
    }

    @Test
    fun search_singleDigitId_found() {
        val dir = treasuryDirectory(fundedState())
        val found = findTreasuryUser("5", dir)
        assertNotNull(found)
        assertEquals("Aarav", found?.displayName)
    }

    @Test
    fun search_leadingZeroSpelling_found() {
        val dir = treasuryDirectory(fundedState())
        assertEquals("5", findTreasuryUser("05", dir)?.userId)
        assertEquals("7654001", findTreasuryUser("07654001", dir)?.userId)
    }

    @Test
    fun search_unknownId_notFound() {
        val dir = treasuryDirectory(fundedState())
        assertNull(findTreasuryUser("7", dir))
        assertNull(findTreasuryUser("99999999", dir))
    }

    @Test
    fun search_invalidId_notFound() {
        val dir = treasuryDirectory(fundedState())
        assertNull(findTreasuryUser("", dir))
        assertNull(findTreasuryUser("abc", dir))
        assertNull(findTreasuryUser("0", dir))
        assertNull(findTreasuryUser("12a", dir))
    }

    @Test
    fun manageFlow_openedUserIsSearchedUser_historyBelongsToThatUser() {
        // Dashboard: search "05" -> opens user "5" -> Manage ->
        // send/withdraw -> that user's history shows it, nobody else's does.
        var state = fundedState()
        val opened = findTreasuryUser("05", treasuryDirectory(state))
        assertEquals("5", opened?.userId)
        state = applyTreasurySend(state, opened!!.userId, 2_000L, nowMs = 1_000L)
        state = applyTreasuryWithdraw(state, opened.userId, 500L, nowMs = 2_000L)
        val mine = historyForUser(state, opened.userId)
        assertEquals(2, mine.size)
        assertEquals(TreasuryDirection.WITHDRAW, mine[0].direction)
        assertEquals(TreasuryDirection.SEND, mine[1].direction)
        assertEquals(emptyList<TreasuryRecord>(), historyForUser(state, "7654001"))
    }

    @Test
    fun directory_mergesBalancesHistoryAndExtraNames() {
        val state = TreasuryState(
            userBalances = mapOf("5" to 100L),
            history = listOf(
                TreasuryRecord("7", TreasuryDirection.SEND, 50L, 950L, 1_000L),
            ),
            knownUsers = mapOf("5" to "Aarav"),
        )
        // Extra users overlay real names; a placeholder never
        // overwrites a real name, and a real name beats a placeholder.
        val dir = treasuryDirectory(
            state,
            extraUsers = listOf(
                TreasuryUser("5", TREASURY_UNKNOWN_NAME),
                TreasuryUser("7", "Meera"),
                TreasuryUser("9", "Kabir"),
            ),
        )
        assertEquals("Aarav", dir["5"]?.displayName)
        assertEquals("Meera", dir["7"]?.displayName)
        assertEquals("Kabir", dir["9"]?.displayName)
        assertEquals("5", findTreasuryUser("05", dir)?.userId)
    }

    // ---- VIP grant ----

    @Test
    fun vipGrant_setsLevelAndRecordsHistory() {
        val state = fundedState()
        val next = applyVipGrant(state, "5", 5, nowMs = 1_000L)
        assertEquals(5, next.vipLevels["5"])
        assertEquals(1, next.history.size)
        val record = next.history[0]
        assertEquals(TreasuryDirection.VIP_GRANT, record.direction)
        assertEquals(5L, record.amount)
        assertEquals(0L, record.previousValue)
        assertEquals(5L, record.newValue)
        // Coins, diamonds and the Treasury never move on a VIP grant.
        assertEquals(state.treasuryBalance, next.treasuryBalance)
        assertEquals(state.userBalances, next.userBalances)
        assertEquals(state.diamondBalances, next.diamondBalances)
    }

    @Test
    fun vipGrant_changeLevel_recordsOldAndNew() {
        var state = applyVipGrant(fundedState(), "5", 5, nowMs = 1_000L)
        state = applyVipGrant(state, "5", 8, nowMs = 2_000L)
        assertEquals(8, state.vipLevels["5"])
        assertEquals(5L, state.history[0].previousValue)
        assertEquals(8L, state.history[0].newValue)
    }

    @Test
    fun vipGrant_removeVip_levelZeroAndHistory() {
        var state = applyVipGrant(fundedState(), "5", 5, nowMs = 1_000L)
        state = applyVipGrant(state, "5", 0, nowMs = 2_000L)
        assertFalse(state.vipLevels.containsKey("5"))
        assertEquals(0, treasuryVipLevel(state, "5"))
        assertEquals(TreasuryDirection.VIP_GRANT, state.history[0].direction)
        assertEquals(0L, state.history[0].amount)
        assertEquals(5L, state.history[0].previousValue)
    }

    @Test
    fun vipGrant_invalidLevel_rejected() {
        val state = fundedState()
        assertNotNull(validateVipGrant("5", 19))
        assertNotNull(validateVipGrant("5", -1))
        assertNotNull(validateVipGrant("abc", 5))
        assertNull(validateVipGrant("5", 18))
        assertNull(validateVipGrant("5", 0))
        assertEquals(state, applyVipGrant(state, "5", 19, nowMs = 1_000L))
        assertEquals(state, applyVipGrant(state, "5", -1, nowMs = 1_000L))
        assertTrue(isValidVipLevel(0))
        assertTrue(isValidVipLevel(18))
        assertFalse(isValidVipLevel(19))
    }

    // ---- Diamond deduct ----

    @Test
    fun diamondDeduct_decreasesDiamonds_coinsUntouched() {
        val state = fundedState().copy(diamondBalances = mapOf("5" to 1_000L))
        val next = applyTreasuryDiamondDeduct(state, "5", 400L, nowMs = 1_000L)
        assertEquals(600L, next.diamondBalances["5"])
        assertEquals(state.userBalances, next.userBalances)
        assertEquals(state.treasuryBalance, next.treasuryBalance)
    }

    @Test
    fun diamondDeduct_moreThanBalance_rejected() {
        val state = fundedState().copy(diamondBalances = mapOf("5" to 300L))
        assertEquals(
            "That user does not have enough diamonds.",
            validateTreasuryDiamondDeduct(
                diamondBalance = treasuryDiamondBalance(state, "5"),
                userIdRaw = "5",
                amountText = "500",
            ),
        )
        assertEquals(state, applyTreasuryDiamondDeduct(state, "5", 500L, nowMs = 1_000L))
        assertNull(
            validateTreasuryDiamondDeduct(
                diamondBalance = treasuryDiamondBalance(state, "5"),
                userIdRaw = "5",
                amountText = "300",
            ),
        )
    }

    @Test
    fun diamondDeduct_historyEntry_beforeAfter() {
        val state = fundedState().copy(diamondBalances = mapOf("5" to 1_000L))
        val next = applyTreasuryDiamondDeduct(state, "5", 250L, nowMs = 1_000L)
        assertEquals(1, next.history.size)
        val record = next.history[0]
        assertEquals(TreasuryDirection.DIAMOND_DEDUCT, record.direction)
        assertEquals(250L, record.amount)
        assertEquals(1_000L, record.previousValue)
        assertEquals(750L, record.newValue)
        assertEquals(1, historyForUser(next, "5").size)
    }

    // ---- Serialize / parse round-trips ----

    @Test
    fun history_serializeParse_roundTrip() {
        val records = listOf(
            TreasuryRecord("5", TreasuryDirection.WITHDRAW, 500L, 10_500L, 3_000L, 3_000L, 2_500L),
            TreasuryRecord("5", TreasuryDirection.DIAMOND_DEDUCT, 250L, 10_000L, 2_000L, 1_000L, 750L),
            TreasuryRecord("5", TreasuryDirection.VIP_GRANT, 5L, 10_000L, 1_500L, 0L, 5L),
            TreasuryRecord("5", TreasuryDirection.SEND, 2_000L, 8_000L, 1_000L, 1_000L, 3_000L),
        )
        val parsed = parseTreasuryHistory(serializeTreasuryHistory(records))
        assertEquals(records, parsed)
        assertEquals(emptyList<TreasuryRecord>(), parseTreasuryHistory(null))
        assertEquals(emptyList<TreasuryRecord>(), parseTreasuryHistory("not json"))
    }

    @Test
    fun history_parse_skipsBadRows() {
        val raw = "[" +
            "{\"user_id\":\"5\",\"direction\":\"send\",\"coins\":100,\"treasury_after\":900,\"created_at\":1000}," +
            "{\"user_id\":\"abc\",\"direction\":\"send\",\"coins\":100,\"treasury_after\":900,\"created_at\":2000}," +
            "{\"user_id\":\"5\",\"direction\":\"bogus\",\"coins\":100,\"treasury_after\":900,\"created_at\":3000}" +
            "]"
        val parsed = parseTreasuryHistory(raw)
        assertEquals(1, parsed.size)
        assertEquals(TreasuryDirection.SEND, parsed[0].direction)
    }

    @Test
    fun balances_serializeParse_roundTrip() {
        val balances = mapOf("5" to 1_000L, "7654001" to 500L)
        assertEquals(balances, parseTreasuryBalances(serializeTreasuryBalances(balances)))
        assertEquals(emptyMap<String, Long>(), parseTreasuryBalances(null))
        // Diamonds reuse the same shape.
        assertEquals(balances, parseTreasuryBalances(serializeTreasuryBalances(balances)))
    }

    @Test
    fun vipLevels_serializeParse_roundTrip() {
        val levels = mapOf("5" to 5, "7654001" to 18)
        assertEquals(levels, parseTreasuryVipLevels(serializeTreasuryVipLevels(levels)))
        assertEquals(emptyMap<String, Int>(), parseTreasuryVipLevels(null))
    }

    @Test
    fun knownUsers_serializeParse_roundTrip() {
        val known = mapOf("5" to "Aarav", "7654001" to "Meera")
        assertEquals(known, parseTreasuryKnownUsers(serializeTreasuryKnownUsers(known)))
        assertEquals(emptyMap<String, String>(), parseTreasuryKnownUsers(null))
    }

    // ---- Fund (coordinator wiring — Treasury starts at 0, so SEND
    // needs a local funding path from the owner's own wallet) ----

    @Test
    fun fund_success_growsTreasuryAndRecordsFund() {
        val state = TreasuryState(treasuryBalance = 1_000L)
        val next = applyTreasuryFund(state, "91000001", 5_000L, nowMs = 1_000L)
        assertEquals(6_000L, next.treasuryBalance)
        assertEquals(1, next.history.size)
        val record = next.history[0]
        assertEquals(TreasuryDirection.FUND, record.direction)
        assertEquals("91000001", record.userId)
        assertEquals(5_000L, record.amount)
        assertEquals(1_000L, record.previousValue)
        assertEquals(6_000L, record.newValue)
        assertEquals(6_000L, record.treasuryBalanceAfter)
    }

    @Test
    fun fund_invalidAmount_isNoOp() {
        val state = TreasuryState(treasuryBalance = 1_000L)
        assertEquals(state, applyTreasuryFund(state, "91000001", 0L, nowMs = 1_000L))
        assertEquals(state, applyTreasuryFund(state, "91000001", -5L, nowMs = 1_000L))
    }

    @Test
    fun fund_thenSend_worksEndToEnd() {
        // Empty Treasury -> fund from my wallet -> send to a user.
        val empty = TreasuryState()
        val funded = applyTreasuryFund(empty, "91000001", 10_000L, nowMs = 1_000L)
        val sent = applyTreasurySend(funded, "5", 2_000L, nowMs = 2_000L)
        assertEquals(8_000L, sent.treasuryBalance)
        assertEquals(2_000L, sent.userBalances["5"])
        assertEquals(TreasuryDirection.SEND, sent.history[0].direction)
        assertEquals(TreasuryDirection.FUND, sent.history[1].direction)
    }

    @Test
    fun fund_serializeParse_roundTrip() {
        val records = listOf(
            TreasuryRecord("91000001", TreasuryDirection.FUND, 5_000L, 6_000L, 1_000L, 1_000L, 6_000L),
            TreasuryRecord("5", TreasuryDirection.SEND, 100L, 5_900L, 2_000L, 0L, 100L),
        )
        val parsed = parseTreasuryHistory(serializeTreasuryHistory(records))
        assertEquals(2, parsed.size)
        assertEquals(TreasuryDirection.SEND, parsed[0].direction)
        assertEquals(TreasuryDirection.FUND, parsed[1].direction)
        assertEquals(5_000L, parsed[1].amount)
        assertEquals(1_000L, parsed[1].previousValue)
        assertEquals(6_000L, parsed[1].newValue)
    }
}
