package com.vybed.app.ui.room

/**
 * Gift count selector + combo timer — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity (`screens/room_screen.dart:4416`): the room gift panel
 * shows Combo chips [1, 7, 77, 177, 777, 7777] — that many copies go
 * to EACH selected user in one send (4 users x combo 7 = 28 sends).
 * Total = gift price x count x recipients.
 *
 * Combo timer (Flutter `_startGiftComboTimer` / `_hideGiftCombo`,
 * `room_screen.dart:11345`): a 5s ring restarts on every send; when
 * it drains, the combo hides. The panel restarts the ring per send
 * and calls [RoomViewModel.resetGiftCombo] on expiry (the same reset
 * the room screen already calls when the gift sheet closes).
 *
 * 77-combo strip trigger (Mr. Wrong, 2026-12-08, settled rule): a
 * 77-combo ALWAYS runs the top Lucky banner, gift small or big, no
 * price check. The trigger itself lives in
 * [shouldShowLuckyBanner] (`LuckyGift.kt`, `count == 77`); this file
 * only names the count ([isStripTriggerCombo]) so the panel and the
 * tests share one definition of "77".
 *
 * Per-tap loop cap — READ THIS before removing it: the ViewModel's
 * [RoomViewModel.sendGiftToRecipients] takes NO count parameter (it
 * sends exactly 1 copy per recipient per call), and this batch may
 * not edit `RoomViewModel.kt`. So the panel executes a count as
 * repeated fast sends through the existing path (fire-and-forget —
 * no waiting for the gift effect, per the combo rule), at most
 * [GIFT_COUNT_SEND_LOOP_CAP] copies per tap. Each call also writes
 * one gift-history entry per recipient (`GiftHistoryStore.recordGift`
 * serialises + persists the whole history per entry), so an uncapped
 * 7777-copy loop would do tens of thousands of pref writes on one
 * tap. Once the ViewModel accepts a `count` parameter, replace the
 * panel loop with one call, charge `price x count x recipients`
 * once, and delete the cap. Until then the panel charges exactly
 * what it sends this tap ([giftSendTotal] on [copiesSentThisTap])
 * and tells the user how many copies are still unsent
 * ([remainingCopiesAfterTap]).
 */

/** Exact Flutter Combo chips (`room_screen.dart:4416`). */
val GIFT_COUNT_OPTIONS: List<Int> = listOf(1, 7, 77, 177, 777, 7777)

/** Combo ring window (Flutter `_startGiftComboTimer`, 5s). */
const val GIFT_COMBO_WINDOW_MS: Long = 5_000L

/**
 * Max copies executed per tap through the repeated fast-send path
 * (== the 77-combo strip trigger count, so one 77 tap always reaches
 * it). See the file header for why the cap exists.
 */
const val GIFT_COUNT_SEND_LOOP_CAP: Int = 77

/** Saturating multiply — totals must never overflow into negatives. */
private fun saturatedTimes(a: Long, b: Long): Long {
    if (a == 0L || b == 0L) return 0L
    if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE
    return a * b
}

/**
 * Total price of one send: gift price x count x recipients.
 * (Flutter: `total = price x count` per recipient, summed over the
 * selected recipients.) Zero/negative inputs cost nothing.
 */
fun giftSendTotal(priceCoins: Long, count: Int, recipientCount: Int): Long {
    if (priceCoins <= 0L || count <= 0 || recipientCount <= 0) return 0L
    return saturatedTimes(saturatedTimes(priceCoins, count.toLong()), recipientCount.toLong())
}

/** True when [balanceCoins] covers the whole send. */
fun canAffordGiftSend(
    balanceCoins: Long,
    priceCoins: Long,
    count: Int,
    recipientCount: Int,
): Boolean = giftSendTotal(priceCoins, count, recipientCount) <= balanceCoins

/**
 * Backpack copies a send consumes: count x recipients (backpack gifts
 * consume owned copies, not coins — Flutter `room_screen.dart:3922`).
 */
fun backpackCopiesNeeded(count: Int, recipientCount: Int): Int =
    if (count <= 0 || recipientCount <= 0) 0 else count * recipientCount

/** Copies the panel actually executes on this tap (capped). */
fun copiesSentThisTap(count: Int): Int = count.coerceIn(0, GIFT_COUNT_SEND_LOOP_CAP)

/** Copies still unsent after this tap (0 when the whole count went out). */
fun remainingCopiesAfterTap(count: Int): Int =
    (count - copiesSentThisTap(count)).coerceAtLeast(0)

/** True when this combo count ALWAYS runs the top Lucky banner. */
fun isStripTriggerCombo(comboCount: Int): Boolean =
    comboCount == LUCKY_BANNER_COMBO_TRIGGER

/** Ring fill 1.0 (full) → 0.0 (drained) across the 5s window. */
fun comboRingFraction(elapsedMs: Long): Float =
    (1f - elapsedMs.toFloat() / GIFT_COMBO_WINDOW_MS.toFloat()).coerceIn(0f, 1f)

/** Whole seconds left on the ring (5 → 1; 0 once expired). */
fun comboSecondsRemaining(elapsedMs: Long): Int =
    ((GIFT_COMBO_WINDOW_MS - elapsedMs + 999L) / 1000L).toInt().coerceIn(0, 5)

/** True once the 5s window has drained. */
fun isComboExpired(elapsedMs: Long): Boolean = elapsedMs >= GIFT_COMBO_WINDOW_MS
