package com.vybed.app.ui.room

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * App-wide Lucky win broadcast — LOCAL ONLY (2026-12-08, Mr. Wrong
 * order: the top Lucky banner shows in EVERY room).
 *
 * The top Lucky banner is a GLOBAL announcement: when a Lucky win
 * happens in ANY room, its banner shows in EVERY room — INCLUDING
 * the room where the win happened. The winning room is never
 * excluded: winning room + every other room, nowhere is missed.
 * (The banner itself is someone's win broadcast — usually another
 * room's winner — but your own win shows to you the same way.)
 *
 * How it works — ONE shared flow, single source, no per-room copy:
 * [RoomViewModel.applyGiftSend] publishes each big win here (the
 * SAME [LuckyBanner] instance it also keeps in its local
 * `_luckyBanner` slot). Every [RoomScreen] collects [banner] and
 * renders it. The shared flow is the SINGLE SOURCE for the rendered
 * banner — that is the DEDUP RULE: the winning room sees its own win
 * through this flow, exactly like every other room, so the banner
 * can never show twice in one room (no local + shared double).
 * A new big win anywhere replaces the banner everywhere; [dismiss]
 * clears it everywhere.
 *
 * Local-only for now: no sockets, no API calls. When the backend
 * connects, only the PUBLISH source changes (a server push instead
 * of the local ViewModel call) — this flow, the UI and the dedup
 * rule stay exactly as they are.
 */
object LuckyWinBroadcast {

    private val _banner = MutableStateFlow<LuckyBanner?>(null)

    /** The latest big Lucky win banner, app-wide, or null. */
    val banner: StateFlow<LuckyBanner?> = _banner.asStateFlow()

    /** Publishes a big win to every room (winning room included). */
    fun publish(banner: LuckyBanner) {
        _banner.value = banner
    }

    /** Clears the banner in every room (auto-dismiss after a few seconds). */
    fun dismiss() {
        _banner.value = null
    }
}
