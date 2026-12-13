package com.vybed.app.ui.me

/**
 * VIP catalogue — Phase 7, Part 2 (LOCAL ONLY, no backend).
 *
 * Exact lists from the Flutter/Worker sources — no guessing:
 * - Frames / tags / entry effects / profile cards: the animal per VIP
 *   level in `vip/vip_visual_assets.dart` (`vipFrameAnimals`,
 *   `vipTagAnimals`, `vipEntryEffectAnimals`, `vipProfileCardAnimAnimals`
 *   + `vipProfileCardStillAnimals`): 1 cat, 2 swan, 3 dolphin, 4 fox,
 *   5 deer, 6 wolf, 7 eagle, 8 panther, 9 cobra, 10 lion, 11 tiger,
 *   12 mammoth, 13 gorilla, 14 bear, 15 kraken, 16 leviathan,
 *   17 phoenix, 18 dragon. Animated frames / profile-card videos exist
 *   for VIP5-18 only; VIP1-4 have the still only.
 * - Vehicles: the 14-animal set in Worker `vehicle_entry_animals.js`
 *   (VIP5 = tier 1 … VIP18 = tier 14), with the Worker descriptions
 *   (the "superpower" for each animal). Layout: VIP5-15 bottom 40%
 *   of the screen; VIP16-18 full-screen.
 * - Medals: VIP medals 1-18 (Flutter `medal_gallery_screen.dart`
 *   `_vipTier` names) + rocket medals 1-18 (`rocketTier`).
 * - Daily reward: the Worker `vip_daily_rewards.js` formula — min
 *   level 5; per-day coins = (level $ value × 0.70) / 30 at
 *   $1 = 8,000,000 coins; level $ value = total EXP / 150.
 *   The VipScreen claim is wired to this formula (via
 *   [MeLocalStore.vipDailyCoins]) and gated at VIP5; the amount the
 *   server would pay is still only settled at connect time.
 */
object VipCatalog {

    /** Animal per VIP level (1-18), Flutter `vipFrameAnimals`. */
    fun animalForLevel(level: Int): String = when (level) {
        1 -> "cat"
        2 -> "swan"
        3 -> "dolphin"
        4 -> "fox"
        5 -> "deer"
        6 -> "wolf"
        7 -> "eagle"
        8 -> "panther"
        9 -> "cobra"
        10 -> "lion"
        11 -> "tiger"
        12 -> "mammoth"
        13 -> "gorilla"
        14 -> "bear"
        15 -> "kraken"
        16 -> "leviathan"
        17 -> "phoenix"
        else -> "dragon"
    }

    /** Display glyph for an animal (local still preview). */
    fun emojiForAnimal(animal: String): String = when (animal) {
        "cat" -> "🐱"
        "swan" -> "🦢"
        "dolphin" -> "🐬"
        "fox" -> "🦊"
        "deer" -> "🦌"
        "wolf" -> "🐺"
        "eagle" -> "🦅"
        "panther" -> "🐆"
        "cobra" -> "🐍"
        "lion" -> "🦁"
        "tiger" -> "🐅"
        "mammoth" -> "🦣"
        "gorilla" -> "🦍"
        "bear" -> "🐻"
        "kraken" -> "🐙"
        "leviathan" -> "🐋"
        "phoenix" -> "🔥"
        else -> "🐉"
    }

    // ---- Frames (18) ----

    data class VipFrame(
        val level: Int,
        val name: String,
        val animal: String,
        /** Animated (WebM/VAP video) exists for VIP5-18 only. */
        val animated: Boolean,
    )

    fun frames(): List<VipFrame> = (1..VipData.MAX_LEVEL).map { level ->
        VipFrame(
            level = level,
            name = VipData.levelName(level),
            animal = animalForLevel(level),
            animated = level >= 5,
        )
    }

    // ---- Tags (18) ----

    data class VipTag(val level: Int, val name: String, val animal: String)

    fun tags(): List<VipTag> = (1..VipData.MAX_LEVEL).map { level ->
        VipTag(level = level, name = VipData.levelName(level), animal = animalForLevel(level))
    }

    // ---- Medals (VIP 18 + Rocket 18) ----

    data class VipMedal(val level: Int, val name: String, val animal: String)

    /** VIP medals 1-18. VIP1-4 are shield medals; VIP5-18 are medals. */
    fun vipMedals(): List<VipMedal> = (1..VipData.MAX_LEVEL).map { level ->
        VipMedal(level = level, name = VipData.levelName(level), animal = animalForLevel(level))
    }

    data class RocketMedal(val level: Int, val tier: String)

    fun rocketMedals(): List<RocketMedal> = (1..VipData.MAX_LEVEL).map { level ->
        RocketMedal(level = level, tier = VipData.rocketTier(level))
    }

    // ---- Vehicles (14) ----

    data class VipVehicle(
        val id: String,
        val name: String,
        val emoji: String,
        val category: String,
        val rarity: String,
        val minVipLevel: Int,
        val tier: Int,
        /** Superpower description, Worker `vehicle_entry_animals.js`. */
        val description: String,
        /** VIP5-15: bottom 40%; VIP16-18: full-screen. */
        val fullScreen: Boolean,
    )

    fun vehicles(): List<VipVehicle> = listOf(
        VipVehicle("vehicle_deer", "Deer", "🦌", "Land", "Rare", 5, 1, "Cinematic realistic-anime Deer — running through a moonlit forest, roaring, glowing antlers unleashing a superpower energy blast.", false),
        VipVehicle("vehicle_wolf", "Wolf", "🐺", "Land", "Rare", 6, 2, "Cinematic realistic-anime Wolf — running through a dark night forest, howling at the full moon, blue superpower aura shockwave.", false),
        VipVehicle("vehicle_eagle", "Eagle", "🦅", "Air", "Rare", 7, 3, "Cinematic realistic-anime Eagle — diving through golden clouds, wings spread wide, screeching, lightning superpower from its wings.", false),
        VipVehicle("vehicle_panther", "Panther", "🐆", "Land", "Epic", 8, 4, "Cinematic realistic-anime Panther — leaping through a neon night jungle, roaring, dark purple shadow superpower energy blast.", false),
        VipVehicle("vehicle_cobra", "Cobra", "🐍", "Land", "Epic", 9, 5, "Cinematic realistic-anime Cobra — striking in a golden temple, hood spread wide, hissing, fiery golden venom superpower blast.", false),
        VipVehicle("vehicle_lion", "Lion", "🦁", "Land", "Epic", 10, 6, "Cinematic realistic-anime Lion — running on a savanna at sunset, rearing up and roaring, golden superpower shockwave from its glowing mane.", false),
        VipVehicle("vehicle_tiger", "Tiger", "🐅", "Land", "Epic", 11, 7, "Ultra-premium realistic-anime Tiger — running through a jungle at sunset, roaring, fiery orange superpower shockwave, glowing stripes.", false),
        VipVehicle("vehicle_mammoth", "Mammoth", "🦣", "Land", "Legendary", 12, 8, "Ultra-premium realistic-anime Mammoth — charging through a snowy mountain valley, trumpeting, icy blue superpower shockwave from glowing tusks.", false),
        VipVehicle("vehicle_gorilla", "Gorilla", "🦍", "Land", "Legendary", 13, 9, "Ultra-premium realistic-anime Gorilla — running through the jungle, chest-pounding and roaring, golden earth superpower shockwave.", false),
        VipVehicle("vehicle_bear", "Bear", "🐻", "Land", "Legendary", 14, 10, "Ultra-premium realistic-anime Bear — running through a pine forest, standing and roaring, fiery red superpower shockwave from glowing claws. Video is 8 s, not 10 s.", false),
        VipVehicle("vehicle_kraken", "Kraken", "🐙", "Water", "Legendary", 15, 11, "Ultra-premium realistic-anime Kraken — rising from a stormy ocean, tentacles waving, roaring, deep blue water superpower whirlpool blast.", false),
        VipVehicle("vehicle_leviathan", "Leviathan", "🐋", "Water", "Mythic", 16, 12, "SUPER-premium realistic-anime Leviathan — colossal sea serpent flying through storm clouds and ocean, roaring, massive water + lightning superpower blast. Full-screen.", true),
        VipVehicle("vehicle_phoenix", "Phoenix", "🔥", "Air", "Mythic", 17, 13, "SUPER-premium realistic-anime Phoenix — fire phoenix flying toward camera, wings spread wide, glowing orange eyes, massive fire superpower blast, long golden tail feathers. Full-screen.", true),
        VipVehicle("vehicle_dragon", "Dragon", "🐉", "Air", "Mythic", 18, 14, "SUPER-premium realistic-anime Dragon — golden dragon flying through golden clouds and storm sky, roaring, massive golden fire + lightning superpower blast. Full-screen.", true),
    )

    /**
     * The vehicle emoji a user at [vipLevel] rides in on (highest
     * vehicle whose min level they reach). "" below VIP5 — no vehicle
     * exists yet. Pure: the room entry effect + the Me/store previews
     * use this so the fallback is always the same vehicle.
     */
    fun vehicleEmojiForVipLevel(vipLevel: Int): String =
        vehicles()
            .filter { it.minVipLevel <= vipLevel }
            .maxByOrNull { it.minVipLevel }
            ?.emoji ?: ""

    /** Vehicle a VIP level rides in on, or null below VIP5. */
    fun vehicleForVipLevel(vipLevel: Int): VipVehicle? =
        vehicles()
            .filter { it.minVipLevel <= vipLevel }
            .maxByOrNull { it.minVipLevel }

    /**
     * Entry-effect glyph for EVERY VIP level 1-18: VIP5-18 ride their
     * vehicle animal, VIP1-4 show their entrance-banner animal (they
     * have no vehicle yet, but the entry effect still shows).
     * "" only at VIP0 / no VIP.
     */
    fun entryEmojiForVipLevel(vipLevel: Int): String = when {
        vipLevel < 1 -> ""
        vipLevel >= 5 -> vehicleEmojiForVipLevel(vipLevel)
        else -> emojiForAnimal(animalForLevel(vipLevel))
    }

    /** VIP16-18 entry is full-screen; VIP1-15 sits in the lower part. */
    fun entryFullScreenForVipLevel(vipLevel: Int): Boolean = vipLevel >= 16

    /**
     * Server vehicle-entry video key per VIP level (VIP5-18 animal
     * MP4 on the asset store, same keys as the Flutter app).
     * "" for VIP1-4 — they have no vehicle video, only the entry
     * banner below.
     */
    fun entryVideoKeyForVipLevel(vipLevel: Int): String =
        if (vipLevel in 5..18) "vehicles/vip$vipLevel-${animalForLevel(vipLevel)}.mp4" else ""

    /**
     * Server entry-banner image key per VIP level 1-18 (VIP17's
     * banner is a webp). "" only out of range.
     */
    fun entryBannerKeyForVipLevel(vipLevel: Int): String = when {
        vipLevel == 17 -> "vip/vip17-entry.webp"
        vipLevel in 1..18 -> "entry-effects/vip$vipLevel-entry.png"
        else -> ""
    }

    // ---- Entry effects (18) ----

    data class VipEntryEffect(val level: Int, val name: String, val animal: String)

    /** Room entrance banner per level. VIP17's banner is a webp on the server. */
    fun entryEffects(): List<VipEntryEffect> = (1..VipData.MAX_LEVEL).map { level ->
        VipEntryEffect(level = level, name = VipData.levelName(level), animal = animalForLevel(level))
    }

    // ---- Profile cards (18 stills, 14 animated) ----

    data class VipProfileCard(val level: Int, val name: String, val animal: String, val animated: Boolean)

    fun profileCards(): List<VipProfileCard> = (1..VipData.MAX_LEVEL).map { level ->
        VipProfileCard(
            level = level,
            name = VipData.levelName(level),
            animal = animalForLevel(level),
            animated = level >= 5,
        )
    }

    // ---- Daily reward (Worker vip_daily_rewards.js formula) ----

    /** Cumulative EXP to reach a VIP level (Flutter `VipPolicy.levels`). */
    fun totalExpForLevel(level: Int): Long = when (level) {
        1 -> 450L
        2 -> 1_200L
        3 -> 3_000L
        4 -> 7_500L
        5 -> 22_500L
        6 -> 60_000L
        7 -> 135_000L
        8 -> 225_000L
        9 -> 315_000L
        10 -> 420_000L
        11 -> 510_000L
        12 -> 615_000L
        13 -> 705_000L
        14 -> 810_000L
        15 -> 975_000L
        16 -> 1_140_000L
        17 -> 1_320_000L
        18 -> 1_500_000L
        else -> 0L
    }

    /** EXP earned per $1 of coin purchase. */
    const val EXP_PER_DOLLAR: Long = 150L

    /** EXP for a purchase of [dollars] dollars ($1 = 150 EXP). */
    fun expForDollars(dollars: Long): Long = dollars.coerceAtLeast(0L) * EXP_PER_DOLLAR

    /**
     * VIP level for cumulative [exp]: highest level whose threshold
     * (450 at VIP1 … 1,500,000 at VIP18) is reached, 0 below VIP1.
     */
    fun levelForExp(exp: Long): Int =
        (VipData.MAX_LEVEL downTo 1).firstOrNull { exp >= totalExpForLevel(it) } ?: 0

    /**
     * Server daily-reward coins for [level]: (level $ value × 0.70) / 30
     * at $1 = 8,000,000 coins; level $ value = total EXP / 150.
     * 0 below VIP5 (the server minimum).
     */
    fun dailyRewardCoinsForLevel(level: Int): Long {
        if (level < 5 || level > VipData.MAX_LEVEL) return 0L
        val dollars = totalExpForLevel(level) / 150L
        if (dollars <= 0L) return 0L
        return (dollars * 70L * 8_000_000L) / (100L * 30L)
    }

    /** Validity of a VIP level: 30 days for VIP1-15, 60 days for VIP16-18. */
    fun validityDaysForLevel(level: Int): Int = if (level >= 16) 60 else 30
}
