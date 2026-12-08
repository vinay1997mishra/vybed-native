package com.vybed.app.ui.me

/**
 * VIP section extras (Batch 2 part 4, LOCAL ONLY, UI presentation).
 *
 * Flutter parity (`vip/vip_policy.dart:79–84` + `screens/vip_section_screen.dart`, verified read-only):
 * - Six privileges exist in the Flutter VIP policy but are NOT in
 *   native `VipData.privileges` — VIP Logo (VIP1), Headframe (VIP1),
 *   Display at the front (VIP1), View Visitors (VIP1), EXP Boost
 *   1.1x (VIP1), Chat Bubble (VIP2). `VipData.kt` constants are
 *   owned by Batch 3 and must NOT change here, so these six are
 *   presented as a UI-only list in this file (same titles,
 *   descriptions and min levels as the Flutter policy) and shown in
 *   the VIP level detail under "Also unlocked".
 * - Identity grid (`vip_section_screen.dart` `_identityItems`):
 *   Coins Bonus (+5% VIP5, +10% VIP11, +20% VIP16), Label, VIP
 *   Medal, Frame, Profile Card, Ride, Chat Bubble, Gift Banner.
 * - EXP bar: cumulative EXP thresholds per level are
 *   `VipCatalog.totalExpForLevel` (Flutter `VipPolicy.levels`) —
 *   the bar shows the level thresholds with the current level
 *   marked. There is no local current-EXP value, so no fake
 *   progress fill is ever shown.
 * - Level tabs: levels 1–18, selectable; the detail shows that
 *   level's privileges (Flutter `vip_screen.dart` shows only
 *   privileges unlocked up to the user's level).
 */

/** One of the six Flutter-policy privileges missing from VipData. */
data class VipSectionPrivilege(
    val id: String,
    val title: String,
    val description: String,
    val minLevel: Int,
)

/** The six missing privileges (Flutter `vip_policy.dart:79–84`). */
val MISSING_VIP_SECTION_PRIVILEGES: List<VipSectionPrivilege> = listOf(
    VipSectionPrivilege(
        "vip_logo", "VIP Logo",
        "Level-specific VIP identity logo.", 1,
    ),
    VipSectionPrivilege(
        "headframe", "Headframe",
        "Premium avatar headframe that improves with VIP level.", 1,
    ),
    VipSectionPrivilege(
        "display_front", "Display at the front",
        "Priority placement in online/member lists.", 1,
    ),
    VipSectionPrivilege(
        "view_visitors", "View Visitors",
        "See profile visitors.", 1,
    ),
    VipSectionPrivilege(
        "exp_boost_1_1x", "EXP Boost 1.1x",
        "Earn 1.1x VIP EXP on every coin purchase.", 1,
    ),
    VipSectionPrivilege(
        "chat_bubble", "Chat Bubble",
        "VIP chat bubble with richer styles at higher levels.", 2,
    ),
)

/** Missing privileges unlocked at [level]. */
fun missingVipSectionPrivilegesFor(level: Int): List<VipSectionPrivilege> =
    MISSING_VIP_SECTION_PRIVILEGES.filter { level >= it.minLevel }

/** One identity-grid item (Flutter `_identityItems`). */
data class VipIdentityItem(
    val label: String,
    val minLevel: Int,
    val note: String? = null,
    val isNew: Boolean = false,
)

/**
 * Identity grid for a VIP animal at [level]: coins bonus (+5%
 * VIP5, +10% VIP11, +20% VIP16), Label, VIP Medal, Frame, Profile
 * Card, Ride, Chat Bubble, Gift Banner.
 */
fun vipIdentityItems(level: Int, animalName: String): List<VipIdentityItem> {
    val coinsBonus = when {
        level >= 16 -> 20
        level >= 11 -> 10
        level >= 5 -> 5
        else -> 0
    }
    return listOf(
        VipIdentityItem(
            label = if (coinsBonus > 0) "Coins Bonus +$coinsBonus%" else "Coins Bonus",
            // minLevel 1, not 5: Flutter's `_IdentityGrid` shows the
            // Coins Bonus row at EVERY level (locked with a "From VIP5"
            // note below VIP5) — the native grid has no locked styling,
            // so the row must be present from level 1 to match.
            minLevel = 1,
            note = if (coinsBonus > 0) "On every purchase" else "From VIP5",
        ),
        VipIdentityItem("Label", 1),
        VipIdentityItem("VIP Medal", 1),
        VipIdentityItem("Frame", 1, note = "Animal frame"),
        VipIdentityItem("Profile Card", 5),
        VipIdentityItem("Ride: $animalName", 5),
        VipIdentityItem("Chat Bubble", 2),
        VipIdentityItem("Gift Banner", 1, isNew = true),
    )
}

/** Identity items unlocked at [level]. */
fun vipIdentityItemsFor(level: Int, animalName: String): List<VipIdentityItem> =
    vipIdentityItems(level, animalName).filter { level >= it.minLevel }

/** EXP needed to go from [level] to the next level (0 at VIP18). */
fun vipExpToNextLevel(level: Int): Long {
    if (level < 1 || level >= VipData.MAX_LEVEL) return 0L
    return VipCatalog.totalExpForLevel(level + 1) - VipCatalog.totalExpForLevel(level)
}

/** Level position on the 1–18 EXP bar (0.0–1.0, a position — not EXP). */
fun vipLevelPositionFraction(level: Int): Float =
    (level.coerceIn(0, VipData.MAX_LEVEL)).toFloat() / VipData.MAX_LEVEL.toFloat()

/** Cumulative EXP thresholds for the EXP bar (levels 1–18). */
fun vipExpThresholds(): List<Long> =
    (1..VipData.MAX_LEVEL).map { VipCatalog.totalExpForLevel(it) }
