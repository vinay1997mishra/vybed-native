package com.vybed.app.data.live

import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Live polls — READY-ONLY (Phase 8 follow-up / "sab kuch ready").
 *
 * The app refreshes live data two ways: the [LiveSocket] pushes
 * events, and these polls re-fetch what the socket does NOT push.
 * Intervals are Flutter parity, verified 2026-12-08 from the Dart
 * sources:
 *
 * - ROOM 6 s — `room_screen.dart` `roomPollTimer` (room state, seats,
 *   chat, gifts).
 * - GAMES 3 s — `room_gift_ranking_screen.dart` ("Same 3s poll as the
 *   room screen") — gift ranking + game rooms.
 * - LUDO 5 s — `ludo_screen.dart` board refresh.
 * - CALL 2 s — direct-call screen refresh (`room_screen.dart`).
 * - INBOX 5 s — `messages_screen.dart` incoming-call check + inbox
 *   refresh (foreground only, like Flutter).
 * - CP 30 s — periodic CP heartbeat re-check (the Flutter heartbeat
 *   itself fires on user action in `mine_social_screens.dart`; the
 *   30 s periodic re-check is the scheduled design for the native
 *   client — re-verify the exact cadence at connect time).
 * - DIAMONDS 6 s — diamonds are NEVER live (Mr. Wrong, 2026-12-05):
 *   they update only by this poll (Flutter `refreshWallet`).
 *
 * READY-ONLY: the kinds, intervals and scheduler are built and
 * unit-tested, but NOTHING in the app starts a poll — no fetch lambda
 * is registered, no request is sent. The connect step registers the
 * Phase 9 API client's fetch calls here (one line per kind) and the
 * polls start running; until then the scheduler stays idle.
 */
enum class LivePollKind(val intervalSeconds: Long) {
    ROOM(6),
    GAMES(3),
    LUDO(5),
    CALL(2),
    INBOX(5),
    CP(30),
    DIAMONDS(6),
}

/**
 * Poll scheduler: one repeating timer per kind, each running its
 * registered fetch. Starting the same kind twice replaces the old
 * timer (never two timers for one kind). Fetches run on the
 * scheduler thread and must post to the main thread themselves if
 * they touch UI/state — same rule as [LiveSocket] handlers.
 */
class LivePolls(
    private val scheduler: ScheduledExecutorService =
        Executors.newSingleThreadScheduledExecutor { runnable ->
            Thread(runnable, "vybed-live-polls").apply { isDaemon = true }
        },
) {

    private val lock = Any()
    private val timers = mutableMapOf<LivePollKind, ScheduledFuture<*>>()

    /** True when [kind]'s poll is currently running. */
    fun isRunning(kind: LivePollKind): Boolean =
        synchronized(lock) { timers[kind]?.isCancelled == false }

    /** Starts (or restarts) [kind]'s poll, running [fetch] every interval. */
    fun start(kind: LivePollKind, fetch: () -> Unit) {
        synchronized(lock) {
            timers[kind]?.cancel(false)
            timers[kind] = scheduler.scheduleAtFixedRate(
                Runnable {
                    try {
                        fetch()
                    } catch (_: Exception) {
                        // One failed fetch must not kill the poll.
                    }
                },
                kind.intervalSeconds,
                kind.intervalSeconds,
                TimeUnit.SECONDS,
            )
        }
    }

    /** Stops [kind]'s poll (no-op when it is not running). */
    fun stop(kind: LivePollKind) {
        synchronized(lock) {
            timers.remove(kind)?.cancel(false)
        }
    }

    /** Stops every poll. Used on sign-out / room leave. */
    fun stopAll() {
        synchronized(lock) {
            for (timer in timers.values) timer.cancel(false)
            timers.clear()
        }
    }
}
