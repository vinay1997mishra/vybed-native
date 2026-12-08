package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-logic tests for the gift count selector + combo timer.
 * No Android framework needed: totals, affordability, the per-tap
 * loop cap, the 5s ring and the 77-combo strip trigger are plain Kotlin.
 */
class GiftCountStoreTest {

    @Test
    fun countOptions_areExactlyFlutterChips() {
        assertEquals(listOf(1, 7, 77, 177, 777, 7777), GIFT_COUNT_OPTIONS)
    }

    @Test
    fun giftSendTotal_priceTimesCountTimesRecipients() {
        assertEquals(4_000L, giftSendTotal(4_000L, 1, 1))
        assertEquals(112_000L, giftSendTotal(4_000L, 7, 4))
        assertEquals(1_633_170_000L, giftSendTotal(5_000L, 7_777, 42))
        assertEquals(0L, giftSendTotal(4_000L, 0, 4))
        assertEquals(0L, giftSendTotal(4_000L, 7, 0))
        assertEquals(0L, giftSendTotal(0L, 7, 4))
    }

    @Test
    fun canAffordGiftSend_exactBalancePassesOneLessFails() {
        assertTrue(canAffordGiftSend(112_000L, 4_000L, 7, 4))
        assertFalse(canAffordGiftSend(111_999L, 4_000L, 7, 4))
        assertTrue(canAffordGiftSend(0L, 4_000L, 0, 4))
    }

    @Test
    fun backpackCopiesNeeded_countTimesRecipients() {
        assertEquals(28, backpackCopiesNeeded(7, 4))
        assertEquals(77, backpackCopiesNeeded(77, 1))
        assertEquals(0, backpackCopiesNeeded(0, 4))
        assertEquals(0, backpackCopiesNeeded(7, 0))
    }

    @Test
    fun copiesSentThisTap_capsAt77() {
        assertEquals(1, copiesSentThisTap(1))
        assertEquals(7, copiesSentThisTap(7))
        assertEquals(77, copiesSentThisTap(77))
        assertEquals(77, copiesSentThisTap(177))
        assertEquals(77, copiesSentThisTap(777))
        assertEquals(77, copiesSentThisTap(7_777))
        assertEquals(0, copiesSentThisTap(0))
        assertEquals(0, copiesSentThisTap(-5))
    }

    @Test
    fun remainingCopiesAfterTap_zeroWhenWholeCountSent() {
        assertEquals(0, remainingCopiesAfterTap(1))
        assertEquals(0, remainingCopiesAfterTap(77))
        assertEquals(100, remainingCopiesAfterTap(177))
        assertEquals(700, remainingCopiesAfterTap(777))
        assertEquals(7_700, remainingCopiesAfterTap(7_777))
    }

    @Test
    fun comboRingFraction_drainsOneToZeroOver5s() {
        assertEquals(1f, comboRingFraction(0L))
        assertEquals(0.5f, comboRingFraction(2_500L))
        assertEquals(0f, comboRingFraction(5_000L))
        assertEquals(0f, comboRingFraction(9_999L))
    }

    @Test
    fun comboSecondsRemaining_countsDownFiveToZero() {
        assertEquals(5, comboSecondsRemaining(0L))
        assertEquals(5, comboSecondsRemaining(1L))
        assertEquals(4, comboSecondsRemaining(1_000L))
        assertEquals(1, comboSecondsRemaining(4_999L))
        assertEquals(0, comboSecondsRemaining(5_000L))
        assertEquals(0, comboSecondsRemaining(9_999L))
    }

    @Test
    fun isComboExpired_atExactly5s() {
        assertFalse(isComboExpired(4_999L))
        assertTrue(isComboExpired(5_000L))
        assertTrue(isComboExpired(60_000L))
    }

    @Test
    fun stripTrigger_only77() {
        assertTrue(isStripTriggerCombo(77))
        assertFalse(isStripTriggerCombo(76))
        assertFalse(isStripTriggerCombo(78))
        assertFalse(isStripTriggerCombo(1))
    }

    @Test
    fun stripTrigger_77ComboRunsBannerEvenOnSmallTotal() {
        // Settled rule: 77 combo ALWAYS runs the banner, gift small
        // or big, no price check — the multiplier gate still applies.
        assertTrue(shouldShowLuckyBanner(100.0, 1_000L, 77))
        assertFalse(shouldShowLuckyBanner(99.0, 500_000L, 77))
        assertFalse(shouldShowLuckyBanner(100.0, 399_999L, 76))
        assertTrue(shouldShowLuckyBanner(100.0, 400_000L, 76))
    }
}
