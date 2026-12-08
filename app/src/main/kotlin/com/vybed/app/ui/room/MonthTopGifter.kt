package com.vybed.app.ui.room

/**
 * Month top-gifter chip + banner — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `monthTopGifterInRoom`
 * (`room/month_top_gifter.dart:7`, called from
 * `screens/room_screen.dart:2391`) and `_monthTopBanner`
 * (`screens/room_gift_ranking_screen.dart:132`). The monthly top
 * gifter shows ONLY while they are among the room members — the
 * moment they exit the room, the chip disappears.
 *
 * NOTE (Flutter, 2026-11-23, permanent): the room-header pill itself
 * was REMOVED in Flutter ("Kept after the header pill was removed…
 * never-delete rule" — the getter stays, the pill is gone). The
 * native chip below is built for the shared top-banner slot (the
 * same one-at-a-time slot as the Lucky banner and the gift ribbon),
 * NOT as a permanent header pill — and the banner variant is the
 * ranking-screen card (gold trophy, avatar, name, public ID, sent
 * coins). Both are rendered from [LuckyGiftDisplay.kt]; the
 * RoomScreen header / GiftRankingScreen wiring is a follow-up
 * (this batch may not edit those files).
 */

/** This month's top gifter in the room (server shape, local values). */
data class MonthTopGifter(
    val userId: String,
    val displayName: String,
    val publicId: String,
    val avatarUrl: String? = null,
    val sentCoins: Long = 0L,
)

/**
 * The Flutter rule, exact (`month_top_gifter.dart`): null top, a
 * blank top id, or a top gifter who is NOT in [memberIds] → null
 * (nothing shows). Otherwise the top gifter, as-is.
 */
fun monthTopGifterInRoom(
    top: MonthTopGifter?,
    memberIds: Collection<String>,
): MonthTopGifter? {
    if (top == null) return null
    if (top.userId.isBlank()) return null
    return if (top.userId in memberIds) top else null
}

/** "Top gifter" chip line: name + compact sent total. */
fun monthTopGifterChipText(top: MonthTopGifter): String =
    "Top gifter ${top.displayName} · ${compactCoinCount(top.sentCoins)}"

/** Ranking banner line: name + public ID + compact sent total. */
fun monthTopGifterBannerText(top: MonthTopGifter): String =
    "${top.displayName} (ID ${top.publicId}) · ${compactCoinCount(top.sentCoins)} sent"
