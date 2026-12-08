package com.vybed.app.ui.me

/**
 * Medal gallery tabs (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity (`screens/medal_gallery_screen.dart` `_tabs`,
 * verified read-only) — one tab per medal series; Achievement gets
 * one tab per medal (6 tabs of 10 levels each):
 * VIP 1–18, Rocket 1–18, Wealth 1–18, Fan Club 1–18, Active Star,
 * Wealth Medal, Live Stream, Live Star, Top Gifter, Fan Power
 * (achievement, 10 each), Family 1–10, Charm 1–18, Noble 1–10,
 * Room Top 3, Event (1). 15 tabs total.
 *
 * Tile titles follow Flutter `_tileTitle`; tier subtitles exist
 * natively only for VIP (`VipData.levelName`) and Rocket
 * (`VipData.rocketTier`) — the other series' tier tables are
 * server/number data owned by Batch 3, so those tiles use a plain
 * "Level N" subtitle rather than an invented tier name.
 *
 * Ownership (local only): VIP owned when VIP level reaches the
 * medal level; Rocket owned when the local ID level reaches it
 * (existing native rules). The other series have no local level
 * data, so they show Locked with a how-to-earn note — never a
 * faked Owned.
 */

/** Medal series (Flutter `MedalSeries`, `widgets/level_medal.dart:8`). */
enum class MedalSeries {
    VIP, ROCKET, WEALTH, FANCLUB, ACHIEVEMENT, FAMILY, CHARM, NOBLE, ROOM, EVENT
}

/** One gallery tab: a series, its label, its tile count. */
data class MedalGalleryTab(
    val series: MedalSeries,
    val label: String,
    val count: Int,
    /** Achievement slug for the six achievement tabs, null otherwise. */
    val achievement: String? = null,
)

/** All 15 Flutter gallery tabs, in Flutter order. */
val MEDAL_GALLERY_TABS: List<MedalGalleryTab> = listOf(
    MedalGalleryTab(MedalSeries.VIP, "VIP 1–18", 18),
    MedalGalleryTab(MedalSeries.ROCKET, "Rocket 1–18", 18),
    MedalGalleryTab(MedalSeries.WEALTH, "Wealth 1–18", 18),
    MedalGalleryTab(MedalSeries.FANCLUB, "Fan Club 1–18", 18),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Active Star", 10, "active"),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Wealth Medal", 10, "wealth"),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Live Stream", 10, "live"),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Live Star", 10, "livestar"),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Top Gifter", 10, "topgifter"),
    MedalGalleryTab(MedalSeries.ACHIEVEMENT, "Fan Power", 10, "fanpower"),
    MedalGalleryTab(MedalSeries.FAMILY, "Family 1–10", 10),
    MedalGalleryTab(MedalSeries.CHARM, "Charm 1–18", 18),
    MedalGalleryTab(MedalSeries.NOBLE, "Noble 1–10", 10),
    MedalGalleryTab(MedalSeries.ROOM, "Room Top 3", 3),
    MedalGalleryTab(MedalSeries.EVENT, "Event", 1),
)

/** Tile title for a tab + level (Flutter `_tileTitle`). */
fun medalTileTitle(tab: MedalGalleryTab, level: Int): String = when (tab.series) {
    MedalSeries.VIP -> "VIP $level"
    MedalSeries.ROCKET -> "Rocket $level"
    MedalSeries.WEALTH -> "Wealth $level"
    MedalSeries.FANCLUB -> "Fan Club $level"
    MedalSeries.ACHIEVEMENT -> "${tab.label} $level"
    MedalSeries.FAMILY -> "Family $level"
    MedalSeries.CHARM -> "Charm $level"
    MedalSeries.NOBLE -> "Noble $level"
    MedalSeries.ROOM -> "Top $level"
    MedalSeries.EVENT -> "Event"
}

/**
 * Tile subtitle: VIP / Rocket use the native tier names; every
 * other series shows a plain level (tier tables are Batch 3 data).
 */
fun medalTileSubtitle(tab: MedalGalleryTab, level: Int): String = when (tab.series) {
    MedalSeries.VIP -> VipData.levelName(level)
    MedalSeries.ROCKET -> VipData.rocketTier(level)
    MedalSeries.ACHIEVEMENT -> "Lv. $level"
    else -> "Level $level"
}

/**
 * Is this medal owned locally? VIP: VIP level reaches it. Rocket:
 * local ID level reaches it. Everything else: no local level data
 * exists, so never owned (honest Locked, never faked).
 */
fun medalOwned(tab: MedalGalleryTab, level: Int, vipLevel: Int, idLevel: Int): Boolean =
    when (tab.series) {
        MedalSeries.VIP -> vipLevel >= level
        MedalSeries.ROCKET -> idLevel >= level
        else -> false
    }

/** How to earn this medal (local note shown on the detail). */
fun medalHowTo(tab: MedalGalleryTab, level: Int): String = when (tab.series) {
    MedalSeries.VIP -> "Reach VIP $level."
    MedalSeries.ROCKET -> "Reach ID level $level."
    MedalSeries.WEALTH -> "Reach Wealth level $level (server ranking)."
    MedalSeries.FANCLUB -> "Reach Fan Club level $level (server ranking)."
    MedalSeries.ACHIEVEMENT -> "Reach ${tab.label} level $level."
    MedalSeries.FAMILY -> "Reach Family level $level."
    MedalSeries.CHARM -> "Reach Charm level $level."
    MedalSeries.NOBLE -> "Reach Noble level $level."
    MedalSeries.ROOM -> "Finish Top $level in a room ranking."
    MedalSeries.EVENT -> "Earn the event medal during the event."
}
