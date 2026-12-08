package com.vybed.app.ui.me

/**
 * VIP data — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * Level names are the Flutter VIP medal tier names
 * (`medal_gallery_screen.dart` `_vipTier`); privileges are the Flutter
 * `vip_policy.dart` privilege list (title + description + min/max level).
 * No assets, no server — names and privileges only, shown locally.
 */
object VipData {

    const val MAX_LEVEL: Int = 18

    fun levelName(level: Int): String = when (level) {
        1 -> "First Light"
        2 -> "Amethyst"
        3 -> "Azure Crest"
        4 -> "Phoenix"
        5 -> "Emerald Elite"
        6 -> "Royal Wings"
        7 -> "Sun Crown"
        8 -> "Sapphire Guard"
        9 -> "Rose Jewel"
        10 -> "Platinum"
        11 -> "Fire Regent"
        12 -> "Glacier"
        13 -> "Verdant Crown"
        14 -> "Mystic"
        15 -> "Celestial"
        16 -> "Oceanic"
        17 -> "Crimson Throne"
        else -> "VybeD Apex"
    }

    data class Privilege(
        val title: String,
        val description: String,
        val minLevel: Int,
        val maxLevel: Int? = null,
    ) {
        fun appliesTo(level: Int): Boolean =
            level >= minLevel && (maxLevel == null || level <= maxLevel)
    }

    val privileges: List<Privilege> = listOf(
        Privilege("VIP Logo", "Level-specific VIP identity logo.", 1),
        Privilege("Headframe", "Premium avatar headframe that improves with VIP level.", 1),
        Privilege("Display at the front", "Priority placement in online/member lists.", 1),
        Privilege("View Visitors", "See profile visitors.", 1),
        Privilege("EXP Boost 1.1x", "Earn 1.1x VIP EXP on every coin purchase.", 1),
        Privilege("Chat Bubble", "VIP chat bubble with richer styles at higher levels.", 2),
        Privilege("Customized Avatar Frame", "Use a premium customized avatar frame.", 1),
        Privilege("Exclusive Card Background", "Use an exclusive VIP profile-card background.", 1),
        Privilege("Change Room Background", "Use a custom background in your own room.", 3),
        Privilege("Exclusive Gifts", "Send special VIP gifts with exclusive effects.", 3),
        Privilege("Entrance Effect", "Level-specific room entrance banner/effect.", 4),
        Privilege("Daily Rewards", "Daily coin rewards, claimable every day from VIP5.", 5),
        Privilege("Fantasy Card", "Premium profile/fantasy card that improves with level.", 5),
        Privilege("Free Say Hi", "4 free Say Hi messages; each message is limited to 30 words.", 5),
        Privilege("Picture Welcome", "Set a picture in the room welcome message.", 5),
        Privilege("Message Roaming", "Cloud message history: VIP5-7 30 days, VIP8+ 45 days.", 5),
        Privilege("Show ID", "Decorative Show-ID skin. VIP14 style remains for VIP15-18.", 5),
        Privilege("EXP Boost 1.2x", "Earn 1.2x VIP EXP on every coin purchase.", 5),
        Privilege("Coins Bonus +5%", "Get 5% extra coins free on every coin purchase.", 5),
        Privilege("Name Colour", "Show your name in a custom VIP colour (VIP5-18).", 5, 18),
        Privilege("Entrance Vehicle", "Level-specific entrance vehicle; higher VIP means more premium vehicles. VIP5-15 bottom 40%, VIP16-18 full-screen.", 5),
        Privilege("Message Red Envelope", "Send red-envelope rewards in private messages.", 6),
        Privilege("Dynamic Avatar", "Use an animated/dynamic avatar.", 7),
        Privilege("Nickname Light Effect", "Exclusive nickname light effect from VIP8 through VIP17.", 8, 17),
        Privilege("Disable Say Hi", "Prevent other users from initiating Say Hi with you.", 8),
        Privilege("Gift Discount 10%", "Pay 10% less for every gift you send.", 8),
        Privilege("Exclusive Mic Emoticon", "Use a special animated microphone emoticon while speaking.", 9),
        Privilege("Exclusive Customer Service", "Dedicated VIP support channel.", 9),
        Privilege("Priority Message", "Your messages appear at the top in crowded rooms.", 9),
        Privilege("Send Pictures in Chatroom", "Send picture messages inside chatrooms.", 10),
        Privilege("Hide Charm Level", "Hide charm level on public surfaces.", 10),
        Privilege("VIP-Only Rooms", "Enter rooms reserved for VIP members.", 10),
        Privilege("Hide Visitor Records", "Hide your visitor records.", 11),
        Privilege("Anonymous on Ranking List", "Appear as a mysterious/anonymous user on rankings.", 11),
        Privilege("EXP Boost 1.4x", "Earn 1.4x VIP EXP on every coin purchase.", 11),
        Privilege("Coins Bonus +10%", "Get 10% extra coins free on every coin purchase.", 11),
        Privilege("Remove From Seat Protection", "Protect your occupied seat from forced removal.", 13),
        Privilege("Anti-Mute", "Protection from being muted in rooms.", 13),
        Privilege("Enter Chat Room Invisible", "Enter rooms without a public join notice.", 14),
        Privilege("Kick Out Protection", "Protection from normal room kick actions.", 14),
        Privilege("Gift Discount 20%", "Pay 20% less for every gift you send.", 14),
        Privilege("Unique ID", "Unique ID customization unlocked from VIP15.", 15),
        Privilege("Privacy Protection", "Protect profile/avatar media from ordinary save/screenshot flows where supported.", 15),
        Privilege("Exclusive Mic Effect", "Premium effect around your mic/avatar while speaking.", 16),
        Privilege("60-Day Validity", "VIP16-18 validity extends from 30 days to 60 days.", 16),
        Privilege("EXP Boost 1.5x", "Earn 1.5x VIP EXP on every coin purchase.", 16),
        Privilege("Coins Bonus +20%", "Get 20% extra coins free on every coin purchase.", 16),
        Privilege("Mic Chair", "Personal premium chair/effect while on mic.", 18),
        Privilege("Anonymous Everywhere", "When enabled, hide your name on game wins, banners, room history and other public activity surfaces.", 18),
        Privilege("Honorary Title", "Top-tier honorary VIP title.", 18),
        Privilege("Gift Discount 30%", "Pay 30% less for every gift you send.", 18),
    )

    fun privilegesFor(level: Int): List<Privilege> =
        privileges.filter { it.appliesTo(level) }

    // ---- VIP policy — pure port of Flutter `vip/vip_policy.dart`
    // (mirrors Worker `vip_policy.js`). Batch 3: these had no local
    // computation functions — only server `VipStatus` fields.
    // `active` = the VIP is currently active; inactive VIPs earn at
    // base rates and get no bonus / discount / anti-mute.
    // ----

    /** Friend limit: none while active, 300 when inactive. */
    fun friendLimit(level: Int, active: Boolean): Int? = if (active) null else 300

    /** Friend bonus (always 0 — the limit is the only friend rule). */
    fun friendBonus(level: Int): Int = 0

    /** Max room seats at any VIP level. */
    fun maxRoomSeats(level: Int): Int = 42

    /** Message-history retention: VIP8+ 45 days, VIP5–7 30 days, below VIP5 none (capped at 45). */
    fun messageRetentionDays(level: Int): Int = when {
        level >= 8 -> 45
        level >= 5 -> 30
        else -> 0
    }

    /** Show-ID style level: none below VIP5; the VIP14 style stays for VIP15–18. */
    fun showIdStyleLevel(level: Int): Int = when {
        level < 5 -> 0
        level > 14 -> 14
        else -> level
    }

    /** VIP EXP boost on a coin purchase: VIP1–4 1.1x, VIP5–10 1.2x, VIP11–15 1.4x, VIP16–18 1.5x (inactive 1.0x). */
    fun expMultiplier(level: Int, active: Boolean): Double {
        if (!active) return 1.0
        return when {
            level >= 16 -> 1.5
            level >= 11 -> 1.4
            level >= 5 -> 1.2
            level >= 1 -> 1.1
            else -> 1.0
        }
    }

    /** Extra coins free on every coin purchase: VIP5–10 +5%, VIP11–15 +10%, VIP16–18 +20% (inactive 0). */
    fun coinsBonusRate(level: Int, active: Boolean): Double {
        if (!active) return 0.0
        return when {
            level >= 16 -> 0.20
            level >= 11 -> 0.10
            level >= 5 -> 0.05
            else -> 0.0
        }
    }

    /** Gift discount: VIP8–13 10%, VIP14–17 20%, VIP18 30% (inactive 0). */
    fun giftDiscountRate(level: Int, active: Boolean): Double {
        if (!active) return 0.0
        return when {
            level >= 18 -> 0.30
            level >= 14 -> 0.20
            level >= 8 -> 0.10
            else -> 0.0
        }
    }

    /** Solid name colour (ARGB) for an active VIP level, or null when the level has no colour (below VIP5, or VIP18 which is a gradient). */
    val nameColours: Map<Int, Long> = mapOf(
        5 to 0xFFFFD700L, // Gold
        6 to 0xFFFFB11BL, // Amber
        7 to 0xFFFF8C00L, // Orange
        8 to 0xFFC07DFFL, // Light Violet
        9 to 0xFF9B32FFL, // Purple
        10 to 0xFFA64DFFL, // Bright Purple
        11 to 0xFF4DC3FFL, // Sky Blue
        12 to 0xFF00E5FFL, // Cyan
        13 to 0xFF3D7BFFL, // Royal Blue
        14 to 0xFFFF5C8AL, // Rose
        15 to 0xFFFF2E4DL, // Crimson
        16 to 0xFFFF2EA6L, // Magenta
        17 to 0xFFFF4D00L, // Phoenix Fire
    )

    fun nameColourArgbForLevel(level: Int): Long? {
        if (level < 5 || level > 18) return null
        return nameColours[level]
    }

    /** Gradient name colours (ARGB) for an active VIP level, or null when the level uses a solid colour. Only VIP18 is a gradient (gold to red). */
    fun nameGradientArgbForLevel(level: Int): List<Long>? {
        if (level != 18) return null
        return listOf(0xFFFFD700L, 0xFFFF2E4DL)
    }

    /** Anti-mute: an active VIP13+ member cannot be muted by anyone else. */
    fun hasAntiMute(level: Int, active: Boolean): Boolean = active && level >= 13

    /** VIP-only room entry: a room with entry threshold N admits an active VIP of level N+. */
    fun canEnterVipOnlyRoom(level: Int, active: Boolean, requiredLevel: Int): Boolean =
        active && level >= requiredLevel

    /** Per-level rewards shown on the level detail (local, descriptive). */
    fun rewardsFor(level: Int): List<String> {
        val out = mutableListOf(
            "VIP $level avatar frame — ${levelName(level)}",
            "VIP $level medal — ${levelName(level)}",
        )
        if (level >= 5) out += "VIP $level entrance vehicle"
        if (level >= 5) out += "VIP $level profile-card background"
        if (level >= 8) out += "Nickname light effect"
        if (level >= 18) out += "VybeD Apex honorary title"
        return out
    }

    /** Rocket medal tier names (Flutter `medal_gallery_screen.dart`). */
    fun rocketTier(level: Int): String = when (level) {
        1 -> "Launch"
        2 -> "Blaze"
        3 -> "Comet"
        4 -> "Solar"
        5 -> "Nova"
        6 -> "Gold Rush"
        7 -> "Tidal"
        8 -> "Rose Jet"
        9 -> "Phantom"
        10 -> "Inferno"
        11 -> "Stellar"
        else -> "Orbit King"
    }
}
