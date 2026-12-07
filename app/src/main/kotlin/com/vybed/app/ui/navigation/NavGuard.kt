package com.vybed.app.ui.navigation

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Single-tap navigation guard — Mr. Wrong's rule (2026-12-07), ported from
 * the Flutter `NavGuard` (`~/workspace/navguard-work/sib_nav_guard.dart`):
 *
 * - Koi bhi tab karne par ek hi page khulna chahiye; 10 baar lagatar tab
 *   karne par bhi sirf 1 page khule.
 * - Ek page khulne ke baad, jab tak wo page band nahi hota, tab tak dusra
 *   page nahi khulega — ek hi time par ek hi page.
 * - Kisi bhi tab me same time ek ka hi response hoga: ek navigation chal
 *   rahi ho to dusri ignore hoti hai.
 *
 * Flutter version tracks the top [ModalRoute] + an overlay depth counter.
 * Compose has no Navigator stack in the Phase 1 shell (tabs switch state;
 * sheets/dialogs are state-driven), so the same rule is enforced here with:
 *  1. a debounce window — taps arriving inside [windowMs] of the last
 *     accepted navigation are ignored (covers the "10 rapid taps = 1 page"
 *     case), and
 *  2. an overlay lock — while a sheet/dialog/page opened through this guard
 *     is still open ([overlayOpen] == true), no further navigation is
 *     accepted (covers "no second page while one page is open").
 *
 * Callers MUST call [closeOverlay] when the sheet/dialog they opened is
 * dismissed, otherwise navigation stays locked. [tryNavigate] is for
 * instant actions (tab switches, button taps); [tryOpenOverlay] is for
 * sheets/dialogs.
 *
 * GAME BET IS THE EXCEPTION (Mr. Wrong: "Game bet ko chod kar"): bet
 * buttons must respond to every tap, however fast or repeated. Bet
 * handlers must NEVER call this guard. (No bets exist in Phase 1.)
 */
class NavGuard(
    /** Minimum gap between two accepted navigations. */
    private val windowMs: Long = 700L,
) {
    private val lastAcceptedAt = AtomicLong(0L)
    private val navigating = AtomicBoolean(false)
    private val overlayOpen = AtomicBoolean(false)

    /**
     * Runs [action] once if no navigation is in flight, no overlay is open,
     * and the debounce window has passed since the last accepted navigation.
     * Returns true when the action ran, false when the tap was ignored.
     */
    fun tryNavigate(action: () -> Unit): Boolean {
        if (navigating.get() || overlayOpen.get()) return false
        val now = SystemClock.uptimeMillis()
        val last = lastAcceptedAt.get()
        if (now - last < windowMs) return false
        if (!lastAcceptedAt.compareAndSet(last, now)) return false
        if (!navigating.compareAndSet(false, true)) return false
        try {
            action()
        } finally {
            navigating.set(false)
        }
        return true
    }

    /**
     * Same as [tryNavigate], but additionally marks an overlay (sheet /
     * dialog / page) as open. While it is open, every other [tryNavigate]
     * and [tryOpenOverlay] call is ignored. The opener must call
     * [closeOverlay] on dismiss — there is no automatic release, because
     * only the opener knows when its overlay actually closed.
     */
    fun tryOpenOverlay(action: () -> Unit): Boolean {
        if (navigating.get() || overlayOpen.get()) return false
        val now = SystemClock.uptimeMillis()
        val last = lastAcceptedAt.get()
        if (now - last < windowMs) return false
        if (!lastAcceptedAt.compareAndSet(last, now)) return false
        if (!overlayOpen.compareAndSet(false, true)) return false
        try {
            action()
        } catch (e: Exception) {
            overlayOpen.set(false)
            throw e
        }
        return true
    }

    /** Releases the overlay lock. Call when the guarded sheet/dialog closes. */
    fun closeOverlay() {
        overlayOpen.set(false)
    }

    /** True while a guarded overlay is open. */
    fun isOverlayOpen(): Boolean = overlayOpen.get()

    /** Test/support hook: clears all guard state. */
    fun reset() {
        lastAcceptedAt.set(0L)
        navigating.set(false)
        overlayOpen.set(false)
    }
}

/** One [NavGuard] per navigation host (e.g. one per [HomeShell]). */
@Composable
fun rememberNavGuard(windowMs: Long = 700L): NavGuard =
    remember { NavGuard(windowMs) }
