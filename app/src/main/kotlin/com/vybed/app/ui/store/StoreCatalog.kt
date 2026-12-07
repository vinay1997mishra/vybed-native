package com.vybed.app.ui.store

import com.vybed.app.ui.me.VipCatalog

/**
 * Native Store catalogue — Phase 7, Part 3 (LOCAL ONLY, no backend).
 *
 * Exact items from Worker `cosmetics.js` (`COSMETIC_CATALOG`) + the
 * 14 vehicles from Worker `vehicle_entry_animals.js` (shared with
 * [VipCatalog.vehicles] — one source, no duplication):
 *
 * - Frames 25 (21 + 4 rocket-chest reward-only), profile cards 7,
 *   rings 3, profile backgrounds 3, entry effects 10, chat bubbles 8,
 *   vehicles 14 = 70 items. Every price is 0 coins in the Worker
 *   catalog — buying is free locally; the purchase is still recorded
 *   (ownership + wallet ledger) and nothing is ever charged.
 * - `durationDays` 0 = permanent (same meaning as the Unique ID
 *   catalog); otherwise the item expires that many days after buying.
 * - `rewardOnly` frames (rocket-chest frames) are inventory-only
 *   rewards in the full app — shown here but not buyable.
 * - Emoji are local still previews; the 3D previews stay in the WebView
 *   store (no SceneView yet — Phase 8).
 */
data class StoreItem(
    val id: String,
    val kind: String,
    val name: String,
    val emoji: String,
    val priceCoins: Long,
    val minVipLevel: Int,
    val durationDays: Int,
    val tier: Int,
    val rewardOnly: Boolean = false,
) {
    val permanent: Boolean get() = durationDays <= 0
}

object StoreCatalog {

    const val KIND_FRAME: String = "frame"
    const val KIND_VEHICLE: String = "vehicle"
    const val KIND_PROFILE_CARD: String = "profile_card"
    const val KIND_RING: String = "ring"
    const val KIND_PROFILE_BACKGROUND: String = "profile_background"
    const val KIND_ENTRY: String = "entry"
    const val KIND_BUBBLE: String = "bubble"

    private fun frame(id: String, name: String, emoji: String, tier: Int, rewardOnly: Boolean = false) =
        StoreItem(id, KIND_FRAME, name, emoji, 0L, 0, 0, tier, rewardOnly)

    private fun card(id: String, name: String, emoji: String, tier: Int) =
        StoreItem(id, KIND_PROFILE_CARD, name, emoji, 0L, 0, 30, tier)

    private fun ring(id: String, name: String, emoji: String, tier: Int) =
        StoreItem(id, KIND_RING, name, emoji, 0L, 0, 30, tier)

    private fun bg(id: String, name: String, emoji: String, tier: Int) =
        StoreItem(id, KIND_PROFILE_BACKGROUND, name, emoji, 0L, 0, 30, tier)

    private fun entry(id: String, name: String, emoji: String, tier: Int) =
        StoreItem(id, KIND_ENTRY, name, emoji, 0L, 0, 30, tier)

    private fun bubble(id: String, name: String, emoji: String, tier: Int, durationDays: Int = 30) =
        StoreItem(id, KIND_BUBBLE, name, emoji, 0L, 0, durationDays, tier)

    private val cosmetics: List<StoreItem> = listOf(
        frame("frame_golden_crown", "Royal Crown", "👑", 18),
        frame("frame_pink_heart", "Love Heart", "💗", 8),
        frame("frame_blue_butterfly", "Angel Wings", "🪽", 8),
        frame("frame_red_rose", "Dark Rose", "🌹", 10),
        frame("frame_purple_star", "Galaxy Star", "⭐", 10),
        frame("frame_golden_flower", "Dragon Flame", "🐉", 12),
        frame("frame_pink_blossom", "Ice Crystal", "❄️", 12),
        frame("frame_blue_angel_crown", "Ocean Pearl", "🦪", 14),
        frame("frame_red_black_royal_wings", "Golden Dragon", "🐉", 16),
        frame("frame_purple_butterfly", "Butterfly Dream", "🦋", 14),
        frame("frame_blue_magic_butterfly", "Blue Magic Butterfly", "🦋", 10),
        frame("frame_golden_butterfly_queen", "Golden Butterfly", "🦋", 12),
        frame("frame_purple_dream_butterfly", "Purple Dream", "🦋", 14),
        frame("frame_royal_love", "Nature Flower", "🌸", 16),
        frame("frame_green_nature", "Phoenix Fire", "🔥", 8),
        frame("frame_neon_butterfly", "Neon Butterfly", "🦋", 14),
        frame("frame_crystal_aurora", "Crystal Aurora", "🌌", 15),
        frame("frame_neon_comet", "Neon Comet", "☄️", 16),
        frame("frame_rose_galaxy", "Rose Galaxy", "🌹", 17),
        frame("frame_solar_empress", "Solar Empress", "👑", 18),
        frame("frame_emerald_dragon", "Emerald Dragon", "🐉", 18),
        frame("rocket_frame_aurora", "Rocket Aurora", "🚀", 10, rewardOnly = true),
        frame("rocket_frame_neon_wings", "Rocket Neon Wings", "🪽", 12, rewardOnly = true),
        frame("rocket_frame_golden_comet", "Rocket Golden Comet", "☄️", 16, rewardOnly = true),
        frame("rocket_frame_purple_nova", "Rocket Purple Nova", "🌌", 18, rewardOnly = true),

        card("profile-card-royal-gold", "Royal Gold Card", "👑", 1),
        card("profile-card-pink-heart", "Pink Heart Card", "💗", 1),
        card("profile-card-crystal-star", "Crystal Star Card", "⭐", 3),
        card("profile-card-vip-queen", "Queen Card", "👸", 8),
        card("profile-card-family-leader", "Family Leader Card", "👨‍👩‍👧‍👦", 10),
        card("profile-card-birthday", "Birthday Card", "🎂", 1),
        card("profile-card-winner", "Winner Card", "🏆", 5),

        ring("ring-heart", "Heart Ring", "💍", 1),
        ring("ring-crystal", "Crystal Ring", "💎", 3),
        ring("ring-royal", "Royal Ring", "👑", 8),

        bg("profile-bg-night", "Night Royal", "🌃", 1),
        bg("profile-bg-heart", "Heart Glow", "💗", 3),
        bg("profile-bg-diamond", "Diamond Hall", "💎", 8),

        entry("entry-golden-sports-car", "Golden Sports Car", "🏎️", 1),
        entry("entry-angel-wings", "Angel Wings", "🪽", 4),
        entry("entry-rose-love-castle", "Rose Love Castle", "🏰", 6),
        entry("entry-royal-lion", "Royal Lion", "🦁", 8),
        entry("entry-luxury-yacht", "Luxury Yacht", "🛥️", 10),
        entry("entry-princess-castle", "Princess Castle", "🏰", 12),
        entry("entry-phoenix-fire", "Phoenix Fire", "🔥", 14),
        entry("entry-diamond-ice", "Diamond Ice", "❄️", 16),
        entry("entry-rocket-star", "Rocket Star", "🚀", 17),
        entry("entry-winner-trophy", "Winner Trophy", "🏆", 18),

        bubble("bubble-gold", "Golden Bubble", "💬", 1),
        bubble("bubble-heart", "Heart Bubble", "💗", 2),
        bubble("bubble-king", "King Bubble", "👑", 10),
        bubble("bubble-dream", "Dream Bubble", "💭", 4),
        bubble("bubble-nature", "Nature Bubble", "🌿", 5, durationDays = 0),
        bubble("bubble-dragon", "Dragon Bubble", "🐉", 8),
        bubble("bubble-ice", "Ice Bubble", "❄️", 6),
        bubble("bubble-sakura", "Sakura Bubble", "🌸", 5),
    )

    private fun vehicleItem(vehicle: VipCatalog.VipVehicle): StoreItem =
        StoreItem(
            id = vehicle.id,
            kind = KIND_VEHICLE,
            name = vehicle.name,
            emoji = vehicle.emoji,
            priceCoins = 0L,
            minVipLevel = vehicle.minVipLevel,
            durationDays = 30,
            tier = vehicle.tier,
        )

    /** All 70 store items (56 cosmetics + 14 vehicles). */
    fun allItems(): List<StoreItem> = cosmetics + VipCatalog.vehicles().map(::vehicleItem)

    fun itemsForKind(kind: String): List<StoreItem> = allItems().filter { it.kind == kind }

    fun itemById(id: String): StoreItem? = allItems().firstOrNull { it.id == id }

    /** Shop categories in the Flutter `CosmeticsShopScreen` order. */
    val categories: List<Pair<String, String>> = listOf(
        "Profile" to KIND_PROFILE_CARD,
        "Unique ID" to "unique_id",
        "Ring" to KIND_RING,
        "Entrance" to KIND_ENTRY,
        "Vehicles" to KIND_VEHICLE,
        "VIP Banner" to "vip_banner",
        "Chat Box" to KIND_BUBBLE,
        "Profile Background" to KIND_PROFILE_BACKGROUND,
        "Frame" to KIND_FRAME,
        "Room Theme" to "room_theme",
    )
}
