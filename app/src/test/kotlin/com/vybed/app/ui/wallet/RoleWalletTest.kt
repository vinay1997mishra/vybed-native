package com.vybed.app.ui.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the Phase 8 follow-up role wallets.
 * No Android framework needed: SHA-256 hashing, credential rules and the
 * Send Coins validation are all plain Kotlin. The prefs-backed
 * [RoleWalletStore] wrapper is compile-checked by CI only.
 */
class RoleWalletTest {

    @Test
    fun sha256Hex_matchesKnownVector() {
        // Well-known SHA-256 test vector for "abc".
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc"),
        )
    }

    @Test
    fun sha256Hex_isDeterministicHex64() {
        val hash = sha256Hex("vybed-pin-1234")
        assertEquals(64, hash.length)
        assertTrue(hash.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(hash, sha256Hex("vybed-pin-1234"))
        assertFalse(hash == sha256Hex("vybed-pin-1235"))
    }

    @Test
    fun isValidCredential_merchantIs6To32Chars() {
        assertFalse(isValidCredential(RoleWalletType.MERCHANT, "x"))
        assertFalse(isValidCredential(RoleWalletType.MERCHANT, "abcde"))
        assertTrue(isValidCredential(RoleWalletType.MERCHANT, "abcdef"))
        assertTrue(isValidCredential(RoleWalletType.MERCHANT, "my secret phrase 123"))
        assertTrue(isValidCredential(RoleWalletType.MERCHANT, "a".repeat(32)))
        assertFalse(isValidCredential(RoleWalletType.MERCHANT, ""))
        assertFalse(isValidCredential(RoleWalletType.MERCHANT, "a".repeat(33)))
    }

    @Test
    fun isValidCredential_coinSellerIsExactly4Digits() {
        assertTrue(isValidCredential(RoleWalletType.COIN_SELLER, "1234"))
        assertTrue(isValidCredential(RoleWalletType.COIN_SELLER, "0000"))
        assertFalse(isValidCredential(RoleWalletType.COIN_SELLER, "123"))
        assertFalse(isValidCredential(RoleWalletType.COIN_SELLER, "12345"))
        assertFalse(isValidCredential(RoleWalletType.COIN_SELLER, "12a4"))
        assertFalse(isValidCredential(RoleWalletType.COIN_SELLER, ""))
    }

    @Test
    fun credentialMatches_hashRoundTrip() {
        val hash = sha256Hex("1234")
        assertTrue(credentialMatches(hash, "1234"))
        assertFalse(credentialMatches(hash, "1235"))
        assertFalse(credentialMatches(hash, ""))
        assertFalse(credentialMatches(null, "1234"))
        assertFalse(credentialMatches("", "1234"))
    }

    @Test
    fun validateSend_rejectsBadReceiverAndAmountFirst() {
        assertEquals(
            "Enter the receiver VybeD ID.",
            validateSend(1000L, "", "100", true, true),
        )
        assertEquals(
            "Enter a coin amount above 0.",
            validateSend(1000L, "u123", "", true, true),
        )
        assertEquals(
            "Enter a coin amount above 0.",
            validateSend(1000L, "u123", "0", true, true),
        )
        assertEquals(
            "Enter a coin amount above 0.",
            validateSend(1000L, "u123", "abc", true, true),
        )
        assertEquals(
            "Enter a coin amount above 0.",
            validateSend(1000L, "u123", "-5", true, true),
        )
    }

    @Test
    fun validateSend_rejectsUnsetAndWrongCredential() {
        assertEquals(
            "Set the wallet credential first.",
            validateSend(1000L, "u123", "100", false, false),
        )
        assertEquals(
            "Wrong credential.",
            validateSend(1000L, "u123", "100", true, false),
        )
    }

    @Test
    fun validateSend_rejectsOverBalanceAndAcceptsValid() {
        assertEquals(
            "Not enough coins in this wallet.",
            validateSend(100L, "u123", "101", true, true),
        )
        assertEquals(
            "Not enough coins in this wallet.",
            validateSend(0L, "u123", "100", true, true),
        )
        assertNull(validateSend(100L, "u123", "100", true, true))
        assertNull(validateSend(1_000_000L, "u123", "999999", true, true))
    }

    @Test
    fun pinLockout_correctAttemptClearsFailures() {
        val now = 1_000_000L
        val afterWrong = recordPinAttempt(PinAttemptState(), matched = false, nowMs = now)
        assertEquals(1, afterWrong.failures)
        assertFalse(isPinLocked(afterWrong, now))
        val afterRight = recordPinAttempt(afterWrong, matched = true, nowMs = now + 1_000L)
        assertEquals(PinAttemptState(), afterRight)
    }

    @Test
    fun pinLockout_fiveWrongAttemptsLockFor15Minutes() {
        val now = 1_000_000L
        var state = PinAttemptState()
        repeat(4) { i ->
            state = recordPinAttempt(state, matched = false, nowMs = now + i)
            assertFalse(isPinLocked(state, now + i))
        }
        assertEquals(4, state.failures)
        state = recordPinAttempt(state, matched = false, nowMs = now + 4)
        assertEquals(5, state.failures)
        assertEquals(PIN_MAX_FAILURES, 5)
        assertEquals(PIN_LOCK_MS, 15L * 60L * 1000L)
        assertTrue(isPinLocked(state, now + 4))
        assertEquals(PIN_LOCK_MS, pinLockRemainingMs(state, now + 4))
    }

    @Test
    fun pinLockout_attemptsWhileLockedChangeNothing() {
        val now = 1_000_000L
        var state = PinAttemptState()
        repeat(5) { state = recordPinAttempt(state, matched = false, nowMs = now) }
        val locked = state
        // Wrong AND right attempts while locked leave the state untouched.
        assertEquals(locked, recordPinAttempt(locked, matched = false, nowMs = now + 1_000L))
        assertEquals(locked, recordPinAttempt(locked, matched = true, nowMs = now + 1_000L))
        assertTrue(isPinLocked(locked, now + 1_000L))
    }

    @Test
    fun pinLockout_lockExpiresAfter15MinutesAndCounterResets() {
        val now = 1_000_000L
        var state = PinAttemptState()
        repeat(5) { state = recordPinAttempt(state, matched = false, nowMs = now) }
        val lockedUntil = state.lockedUntilMs
        assertFalse(isPinLocked(state, lockedUntil))
        assertEquals(0L, pinLockRemainingMs(state, lockedUntil))
        // One wrong attempt after expiry counts as 1 — no instant re-lock.
        val afterExpiry = recordPinAttempt(state, matched = false, nowMs = lockedUntil)
        assertEquals(1, afterExpiry.failures)
        assertFalse(isPinLocked(afterExpiry, lockedUntil))
    }
}
