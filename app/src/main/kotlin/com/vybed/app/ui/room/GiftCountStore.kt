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
 * Batch 2 integration: the ViewModel now accepts a `count`
 * parameter, so the whole count goes out in ONE call — charge
 * `price x count x recipients` once, one ledger write per
 * recipient. No per-copy loop, no cap.
 */

/** Exact Flutter Combo chips (`room_screen.dart:4416`). */
val GIFT_COUNT_OPTIONS: List<Int> = listOf(1, 7, 77, 120, 177, 777, 7777)

/** Combo ring window (Flutter `_startGiftComboTimer`, 5s). */
const val GIFT_COMBO_WINDOW_MS: Long = 5_000L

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

/**
 * Combo-button server queue (2026-12-20 final bar): har touch ka
 * gift/counting turant screen par, lekin server par touch count-batch
 * me jate hain — ek batch me zyada se zyada itne touch (har ID ko ek
 * send, count = touch ginati). Select All par har touch ke alag
 * 12 send se kuch gift gir jate the; batch se hisaab exact rehta hai.
 */
const val COMBO_BATCH_MAX_TOUCHES: Int = 20

/** Pehle pending touch ke baad batch bhejne ki der (ms). */
const val COMBO_BATCH_WINDOW_MS: Long = 800L

/** Batch abhi bhejo ya nahi: cap bhar gaya to turant. */
fun comboBatchReady(pendingTouches: Int): Boolean =
    pendingTouches >= COMBO_BATCH_MAX_TOUCHES

/**
 * Combo recipient filter: seat/room chhod chuka ID drop, baki sab
 * par gift chalti rahe. Seated list khali ho (poll glitch) to koi
 * drop nahi — gift rukni nahi chahiye.
 */
fun comboRecipientsStillSeated(
    recipientIds: List<String>,
    seatedUserIds: Set<String>,
): List<String> =
    if (seatedUserIds.isEmpty()) recipientIds
    else recipientIds.filter { it in seatedUserIds }
