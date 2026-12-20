package com.vybed.app.ui.gifts

import android.content.Context
import com.vybed.app.data.api.GiftCatalogEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/**
 * Gift catalogue — server first (jeevant, 2026-12-18).
 *
 * The live list comes from `GET /api/gifts/catalog`
 * ([GiftCatalogEntry.toGiftItem] + [mergeServerGifts]): id, name,
 * price, category and every media key (`asset_key` / `svga_key` /
 * `video_key`) are the server's, so a gift added on the server shows
 * in the box with its real photo and price, no APK needed. The
 * bundled list below (extracted from the Worker `gift_catalog.js`:
 * normal 33, lucky/glass 65, CP 19, plus 4 exclusive extras) is only
 * the offline/failure fallback and the media-key filler for server
 * rows that carry no key of their own.
 *
 * CP gifts are DROPPED (Mr. Wrong): they never render anywhere —
 * [allGifts], every category and the server merge all filter the
 * "cp" category out, so a CP row can never come back through the
 * server list either.
 */

/** One gift in the catalogue. coinCost is Long: top gifts cost 30,000,000. */
data class GiftItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coinCost: Long,
    val vipLevel: Int,
    val category: String,
    /**
     * Worker `gift_catalog.js` `svga_key` (e.g. "gifts/svga/rose.svga"),
     * "" = no SVGA file. 33 normal gifts have one (Phase 8 follow-up);
     * emoji stays as the fallback for gifts without one and for SVGA
     * load failures. Flutter rule: SVGA plays only at unit cost >= 20,000.
     */
    val svgaKey: String = "",
    /**
     * Worker `video_key` (MP4, e.g. "gifts/video/<id>.mp4"), "" = no
     * video file. The STATIC Worker catalogue (`gift_catalog.js`
     * `BASE_GIFT_CATALOG` + extras, 121 entries) carries NO `video_key`
     * at all — the value only arrives via owner D1 overrides
     * (`effectiveGiftCatalog`, `owner_catalog` kind='gift') at runtime,
     * so no static mapping can be filled in here. The field + player
     * are ready: when the server sends a `video_key` with a gift event
     * (connect time), the overlay plays it with no rework. Until then
     * every catalogue entry stays "" and video playback is dormant.
     * Flutter precedence (`room_screen.dart`): big SVGA first, then
     * video, then GLB, else the photo/fallback — see JeevantBigGift.
     */
    val videoKey: String = "",
    /**
     * Server `asset_key` — the gift's real photo object key. Wins
     * over the category-derived key in [giftImageKey]; "" = derive
     * from category/id (bundled gifts) or no photo (designed
     * fallback art, never blank, never emoji).
     */
    val assetKey: String = "",
)

/** The gift categories (Flutter `gifts_screen.dart` labels, minus CP). */
enum class GiftCategory(val label: String) {
    POPULAR("Popular"),
    NORMAL("Normal"),
    GIFT_BOX("Gift Box"),
    LUCKY("Lucky"),
    // CP tab dropped with the CP gifts — never returns.
    COUNTRY("Country"),
    LUXURY("Luxury"),
    BACKPACK("Backpack"),
    EXCLUSIVE("Exclusive"),
    CUSTOM("Custom"),
}

/** The 117 catalogue entries, copied exactly from gift-catalog-source.json. */
private val CATALOGUE: List<GiftItem> = listOf(
        GiftItem(id = "rose", name = "Rose", emoji = "🌹", coinCost = 100L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/rose.svga"),
        GiftItem(id = "crown", name = "Crown", emoji = "👑", coinCost = 1000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/crown.svga"),
        GiftItem(id = "hot-biryani", name = "Royal Biryani", emoji = "🍲", coinCost = 50000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-biryani.svga"),
        GiftItem(id = "rose-bouquet", name = "Rose Bouquet", emoji = "💐", coinCost = 150000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/rose-bouquet.svga"),
        GiftItem(id = "steaming-dim-sum", name = "Steaming Dim Sum", emoji = "🥟", coinCost = 168000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/steaming-dim-sum.svga"),
        GiftItem(id = "royal-saffron-feast", name = "Royal Saffron Feast", emoji = "🍛", coinCost = 208000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-saffron-feast.svga"),
        GiftItem(id = "chocolate-fountain", name = "Chocolate Fountain", emoji = "🍫", coinCost = 263000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/chocolate-fountain.svga"),
        GiftItem(id = "sushi-palace", name = "Sushi Palace", emoji = "🍣", coinCost = 332000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/sushi-palace.svga"),
        GiftItem(id = "royal-cake", name = "Royal Cake", emoji = "🎂", coinCost = 412000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-cake.svga"),
        GiftItem(id = "diamond-crown", name = "Diamond Crown", emoji = "👑", coinCost = 720000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/diamond-crown.svga"),
        GiftItem(id = "crystal-swan", name = "Crystal Swan", emoji = "🦢", coinCost = 973000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/crystal-swan.svga"),
        GiftItem(id = "diamond-yacht", name = "Diamond Yacht", emoji = "🛥️", coinCost = 1262000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/diamond-yacht.svga"),
        GiftItem(id = "luxury-jet", name = "Luxury Jet", emoji = "✈️", coinCost = 1420000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/luxury-jet.svga"),
        GiftItem(id = "star-castle", name = "Star Castle", emoji = "🏰", coinCost = 1585000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/star-castle.svga"),
        GiftItem(id = "aurora", name = "Aurora", emoji = "🌌", coinCost = 2322000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/aurora.svga"),
        GiftItem(id = "golden-lion", name = "Golden Lion", emoji = "🦁", coinCost = 3885000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/golden-lion.svga"),
        GiftItem(id = "fire-dragon", name = "Fire Dragon", emoji = "🐲", coinCost = 4134000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/fire-dragon.svga"),
        GiftItem(id = "cp-heart", name = "My Heart", emoji = "💗", coinCost = 44444L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-love-ring", name = "Love Ring", emoji = "💍", coinCost = 150000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-first-kiss", name = "First Kiss", emoji = "💏", coinCost = 500000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-royal-wedding", name = "Royal Wedding", emoji = "💒", coinCost = 850000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-hand-in-hand", name = "Hand In Hand", emoji = "💖", coinCost = 1200000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-forever-hug", name = "Forever Hug", emoji = "💖", coinCost = 1550000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-moonlight-date", name = "Moonlight Date", emoji = "💖", coinCost = 1900000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-rose-proposal", name = "Rose Proposal", emoji = "💖", coinCost = 2250000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-heart-fountain", name = "Heart Fountain", emoji = "💖", coinCost = 2600000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-love-carriage", name = "Love Carriage", emoji = "💖", coinCost = 2950000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-diamond-promise", name = "Diamond Promise", emoji = "💍", coinCost = 3300000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-garden-romance", name = "Garden Romance", emoji = "💖", coinCost = 3650000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-beach-wedding", name = "Beach Wedding", emoji = "💒", coinCost = 4000000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-valentine-palace", name = "Valentine Palace", emoji = "💖", coinCost = 4350000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-twin-hearts", name = "Twin Hearts", emoji = "💖", coinCost = 4700000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-anniversary-cake", name = "Anniversary Cake", emoji = "💖", coinCost = 5050000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-starlight-couple", name = "Starlight Couple", emoji = "💖", coinCost = 5400000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-eternal-vows", name = "Eternal Vows", emoji = "💒", coinCost = 5750000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "cp-infinity-love", name = "Infinity Love", emoji = "💖", coinCost = 6100000L, vipLevel = 0, category = "cp"),
        GiftItem(id = "matar-paneer", name = "Matar Paneer", emoji = "🍲", coinCost = 300000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/matar-paneer.svga"),
        GiftItem(id = "royal-lantern", name = "Royal Lantern", emoji = "🏮", coinCost = 500000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-lantern.svga"),
        GiftItem(id = "heart-crystal", name = "Heart Crystal", emoji = "💗", coinCost = 800000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/heart-crystal.svga"),
        GiftItem(id = "diya-blessing", name = "Diya Blessing", emoji = "🪔", coinCost = 250000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/diya-blessing.svga"),
        GiftItem(id = "magic-lamp", name = "Magic Lamp", emoji = "🪔", coinCost = 2000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/magic-lamp.svga"),
        GiftItem(id = "flower-swing", name = "Flower Swing", emoji = "🌺", coinCost = 1100000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/flower-swing.svga"),
        GiftItem(id = "palace-feast", name = "Palace Feast", emoji = "🍛", coinCost = 3000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/palace-feast.svga"),
        GiftItem(id = "peacock-dance", name = "Peacock Dance", emoji = "🦚", coinCost = 5000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/peacock-dance.svga"),
        GiftItem(id = "royal-elephant", name = "Royal Elephant", emoji = "🐘", coinCost = 6000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-elephant.svga"),
        GiftItem(id = "maharaja-carriage", name = "Maharaja Carriage", emoji = "🎠", coinCost = 8000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/maharaja-carriage.svga"),
        GiftItem(id = "galaxy-celebration", name = "Galaxy Celebration", emoji = "🌌", coinCost = 12000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/galaxy-celebration.svga"),
        GiftItem(id = "glass-cherry", name = "Cherry", emoji = "🍒", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-balloon", name = "Balloon", emoji = "🎈", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-music-note", name = "Music Note", emoji = "🎵", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-tulip", name = "Tulip", emoji = "🌷", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-lotus", name = "Lotus", emoji = "🪷", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-cloud", name = "Cloud", emoji = "☁️", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-snowflake", name = "Snowflake", emoji = "❄️", coinCost = 10L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-heart", name = "Heart", emoji = "❤️", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-star", name = "Star", emoji = "⭐", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-moon", name = "Moon", emoji = "🌙", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-lightning", name = "Lightning", emoji = "⚡", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-mushroom", name = "Mushroom", emoji = "🍄", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-autumn-leaf", name = "Autumn Leaf", emoji = "🍂", coinCost = 15L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-cupcake", name = "Cupcake", emoji = "🧁", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-ice-cream", name = "Ice Cream", emoji = "🍦", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-strawberry", name = "Strawberry", emoji = "🍓", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-mango", name = "Mango", emoji = "🥭", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-coral", name = "Coral", emoji = "🪸", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-starfish", name = "Starfish", emoji = "⭐", coinCost = 25L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-rose", name = "Rose", emoji = "🌹", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-butterfly", name = "Butterfly", emoji = "🦋", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-bee", name = "Bee", emoji = "🐝", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-sunflower", name = "Sunflower", emoji = "🌻", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-jellyfish", name = "Jellyfish", emoji = "🪼", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-seahorse", name = "Seahorse", emoji = "🐴", coinCost = 30L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-cat", name = "Cat", emoji = "🐱", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-dog", name = "Dog", emoji = "🐶", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-rabbit", name = "Rabbit", emoji = "🐰", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-panda", name = "Panda", emoji = "🐼", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-frog", name = "Frog", emoji = "🐸", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-turtle", name = "Turtle", emoji = "🐢", coinCost = 50L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-pot", name = "Flower Pot", emoji = "🪴", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-rainbow", name = "Rainbow", emoji = "🌈", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-fireworks", name = "Fireworks", emoji = "🎆", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-guitar", name = "Guitar", emoji = "🎸", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-snowman", name = "Snowman", emoji = "⛄", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-crab", name = "Crab", emoji = "🦀", coinCost = 100L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-car", name = "Car", emoji = "🚗", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-dolphin", name = "Dolphin", emoji = "🐬", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-swan", name = "Swan", emoji = "🦢", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-peacock", name = "Peacock", emoji = "🦚", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-octopus", name = "Octopus", emoji = "🐙", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-whale", name = "Whale", emoji = "🐳", coinCost = 150L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-lion", name = "Lion", emoji = "🦁", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-tiger", name = "Tiger", emoji = "🐅", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-elephant", name = "Elephant", emoji = "🐘", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-horse", name = "Horse", emoji = "🐎", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-penguin", name = "Penguin", emoji = "🐧", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-owl", name = "Owl", emoji = "🦉", coinCost = 200L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-fox", name = "Fox", emoji = "🦊", coinCost = 300L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-deer", name = "Deer", emoji = "🦌", coinCost = 300L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-koala", name = "Koala", emoji = "🐨", coinCost = 300L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-dragon", name = "Dragon", emoji = "🐉", coinCost = 300L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-diamond", name = "Diamond", emoji = "💎", coinCost = 500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-crown", name = "Crown", emoji = "👑", coinCost = 500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-crystal-ball", name = "Crystal Ball", emoji = "🔮", coinCost = 500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-magic-wand", name = "Magic Wand", emoji = "🪄", coinCost = 500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-unicorn", name = "Unicorn", emoji = "🦄", coinCost = 777L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-sun", name = "Sun", emoji = "☀️", coinCost = 777L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-hot-air-balloon", name = "Hot Air Balloon", emoji = "🎈", coinCost = 1000L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-rocket", name = "Rocket", emoji = "🚀", coinCost = 1000L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-treasure-chest", name = "Treasure Chest", emoji = "🗝️", coinCost = 2500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-golden-key", name = "Golden Key", emoji = "🔑", coinCost = 2500L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-castle", name = "Castle", emoji = "🏰", coinCost = 5000L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "glass-phoenix", name = "Phoenix", emoji = "🔥", coinCost = 5000L, vipLevel = 0, category = "lucky"),
        GiftItem(id = "royal-galaxy-castle", name = "Royal Galaxy Castle", emoji = "🏰", coinCost = 15000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/royal-galaxy-castle.svga"),
        GiftItem(id = "diamond-universe-throne", name = "Diamond Universe Throne", emoji = "👑", coinCost = 20000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/diamond-universe-throne.svga"),
        GiftItem(id = "golden-phoenix-empire", name = "Golden Phoenix Empire", emoji = "🔥", coinCost = 25000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/golden-phoenix-empire.svga"),
        GiftItem(id = "cosmic-dragon-palace", name = "Cosmic Dragon Palace", emoji = "🐉", coinCost = 28000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/cosmic-dragon-palace.svga"),
        GiftItem(id = "ultimate-royal-universe", name = "Ultimate Royal Universe", emoji = "🌌", coinCost = 30000000L, vipLevel = 0, category = "normal", svgaKey = "gifts/svga/ultimate-royal-universe.svga"),)

/** 4 exclusive extras (not in the Worker catalogue — local additions). */
private val EXCLUSIVE_EXTRAS: List<GiftItem> = listOf(
    GiftItem(id = "basic-star", name = "Star", emoji = "\u2B50", coinCost = 5000L, vipLevel = 0, category = "exclusive"),
    GiftItem(id = "vip-rose", name = "VIP Rose", emoji = "\uD83C\uDF39", coinCost = 10000L, vipLevel = 3, category = "exclusive"),
    GiftItem(id = "vip-crown", name = "Royal Crown", emoji = "\uD83D\uDC51", coinCost = 50000L, vipLevel = 3, category = "exclusive"),
    GiftItem(id = "vip-phoenix", name = "Golden Phoenix", emoji = "\uD83D\uDD25", coinCost = 100000L, vipLevel = 3, category = "exclusive"),
)

/** True for a dropped CP gift — never shown, never sent. */
fun isDroppedCpGift(gift: GiftItem): Boolean = gift.category == "cp"

/**
 * All bundled gifts the panel may show: the catalogue + exclusive
 * extras with every CP gift filtered out (102 today). The raw
 * [CATALOGUE] still holds the CP rows so a server CP row is
 * recognised and dropped the same way.
 */
fun allGifts(): List<GiftItem> =
    (CATALOGUE + EXCLUSIVE_EXTRAS).filterNot { isDroppedCpGift(it) }

/** One gift by id, or null when the id is not in the catalogue. */
fun giftById(id: String): GiftItem? = allGifts().firstOrNull { it.id == id }

/**
 * Real photo key for a gift (Worker `asset_key`), or "" when the gift
 * has no photo. Normal gifts: `gifts/normal-3d/<name>.png` (the name
 * is the SVGA file's base name — e.g. id `hot-biryani` ships as
 * `royal-biryani`); Lucky glass gifts: `gifts/glass/<name>.png`
 * (id `glass-rose` -> `rose`). CP / exclusive / custom gifts carry
 * no photo key. Pure — unit-tested.
 *
 * This key was missing from the native model entirely, so a sent
 * gift below the SVGA gate (every Lucky gift, cheap Normal gifts)
 * rendered a transparent blank box. The photo is the visual for
 * those gifts; emoji is never a fallback.
 */
fun giftImageKey(gift: GiftItem): String {
    // The server's own photo key always wins — a new server gift
    // shows its real photo even when its category has no derived key.
    gift.assetKey.trim().takeIf { it.isNotEmpty() }?.let { return it }
    return when (gift.category) {
        "lucky" -> "gifts/glass/${gift.id.removePrefix("glass-")}.png"
        "normal" -> {
            val base = gift.svgaKey.substringAfterLast('/').removeSuffix(".svga")
                .ifBlank { gift.id }
            "gifts/normal-3d/$base.png"
        }
        else -> ""
    }
}

/**
 * Small fast thumb key for [giftImageKey]: `gifts/thumb/<rest>.webp`
 * (256px, ~30KB — the full PNG is ~1-2.5MB and left the gift box /
 * sent effect blank while it downloaded). "" when there is no photo.
 * Pure — unit-tested.
 */
fun giftThumbKey(gift: GiftItem): String {
    val imageKey = giftImageKey(gift)
    // Only the mirrored gift-photo tree has 256px thumbs; any other
    // server key loads its full photo directly (no guessed thumb).
    if (!imageKey.startsWith("gifts/") || !imageKey.endsWith(".png")) return ""
    return "gifts/thumb/" + imageKey.removePrefix("gifts/").removeSuffix(".png") + ".webp"
}

/**
 * Gifts for a category, following the Flutter `gifts_screen.dart`
 * `_category()` rules:
 *
 * - Popular = all gifts.
 * - Luxury = category "luxury" OR coinCost >= 1,000,000.
 * - Gift Box = category "gift_box" (none exist in the catalogue, so
 *   this is empty — the caller shows an empty state).
 * - Country = category "country" (none exist — empty, same as above).
 * - Backpack = owned backpack gifts, passed in by the caller.
 * - Custom = locally-created custom gifts, passed in by the caller.
 * - Normal / Lucky = the explicit category. (No CP tab: CP gifts
 *   are dropped entirely.)
 */
fun giftsForCategory(
    category: GiftCategory,
    backpackGifts: List<GiftItem> = emptyList(),
    customGifts: List<GiftItem> = emptyList(),
): List<GiftItem> = when (category) {
    GiftCategory.POPULAR -> allGifts()
    GiftCategory.NORMAL -> CATALOGUE.filter { it.category == "normal" }
    GiftCategory.LUCKY -> CATALOGUE.filter { it.category == "lucky" }
    GiftCategory.LUXURY -> allGifts().filter { it.category == "luxury" || it.coinCost >= 1_000_000L }
    GiftCategory.GIFT_BOX -> CATALOGUE.filter { it.category == "gift_box" }
    GiftCategory.COUNTRY -> CATALOGUE.filter { it.category == "country" }
    GiftCategory.BACKPACK -> backpackGifts
    GiftCategory.EXCLUSIVE -> allGifts().filter { it.category == "exclusive" }
    GiftCategory.CUSTOM -> customGifts
}

/** Note shown when the gifts had to come from the saved local catalogue. */
const val LOCAL_FALLBACK_NOTE = "Couldn't load gifts — showing saved gifts."

/**
 * What a category tab resolved to, and whether the saved local
 * catalogue had to stand in for a failed / empty remote source.
 */
data class ResolvedCategoryGifts(
    val gifts: List<GiftItem>,
    val usedLocalFallback: Boolean,
)

/**
 * Resolves a category's gifts with a LOCAL fallback, so a tab can
 * never go empty because a server fetch failed (the Flutter failure:
 * empty disk cache + failed live fetch -> "No gifts available").
 *
 * - [remoteGifts] == null (today: no server yet, local only) -> the
 *   local catalogue, exactly as [giftsForCategory] gives it.
 * - [remoteGifts] non-empty for this category -> the remote gifts.
 * - [remoteGifts] empty / with nothing for this category -> the
 *   local catalogue instead, with [ResolvedCategoryGifts.usedLocalFallback]
 *   set, so the panel can say WHY it is showing saved gifts.
 * A category with no local entries at all (Gift Box, Country) still
 * resolves empty — there is nothing local to fall back to — and the
 * panel explains that with [emptyGiftsMessage] instead of a bare
 * "no gifts" line.
 */
fun resolveCategoryGifts(
    category: GiftCategory,
    backpackGifts: List<GiftItem> = emptyList(),
    customGifts: List<GiftItem> = emptyList(),
    remoteGifts: List<GiftItem>? = null,
): ResolvedCategoryGifts {
    val local = giftsForCategory(category, backpackGifts, customGifts)
    if (remoteGifts == null) return ResolvedCategoryGifts(local, false)
    val remote = remoteGifts
        .filterNot { isDroppedCpGift(it) }
        .filter { remoteGiftMatchesCategory(it, category, backpackGifts, customGifts) }
    if (remote.isNotEmpty()) return ResolvedCategoryGifts(remote, false)
    return ResolvedCategoryGifts(local, local.isNotEmpty())
}

/** Same category rule as [giftsForCategory], applied to a remote list. */
private fun remoteGiftMatchesCategory(
    gift: GiftItem,
    category: GiftCategory,
    backpackGifts: List<GiftItem>,
    customGifts: List<GiftItem>,
): Boolean = when (category) {
    GiftCategory.POPULAR -> true
    GiftCategory.NORMAL -> gift.category == "normal"
    GiftCategory.LUCKY -> gift.category == "lucky"
    GiftCategory.LUXURY -> gift.category == "luxury" || gift.coinCost >= 1_000_000L
    GiftCategory.GIFT_BOX -> gift.category == "gift_box"
    GiftCategory.COUNTRY -> gift.category == "country"
    GiftCategory.BACKPACK -> gift.id in backpackGifts.map { it.id }.toSet()
    GiftCategory.EXCLUSIVE -> gift.category == "exclusive"
    GiftCategory.CUSTOM -> gift.id in customGifts.map { it.id }.toSet()
}

/**
 * Empty-grid message for a category tab. Always carries the REASON
 * — never a bare "No gifts available":
 * - a search that matches nothing says what was searched for;
 * - a used local fallback says the load failed and saved gifts are shown;
 * - Gift Box / Country have no entries in the local catalogue at all;
 * - Backpack / Custom explain where gifts come from.
 */
fun emptyGiftsMessage(
    category: GiftCategory,
    search: String,
    usedLocalFallback: Boolean,
): String {
    if (search.isNotBlank()) return "No gifts match \"$search\"."
    if (usedLocalFallback) return LOCAL_FALLBACK_NOTE
    return when (category) {
        GiftCategory.GIFT_BOX, GiftCategory.COUNTRY ->
            "No ${category.label} gifts in the catalogue yet."
        GiftCategory.BACKPACK ->
            "Your backpack is empty — gifts you own will show here."
        GiftCategory.CUSTOM ->
            "No custom gifts yet — create one above."
        else -> "No gifts in this category yet."
    }
}

/** Case-insensitive name search over a gift list (the panel search field). */
fun searchGifts(gifts: List<GiftItem>, query: String): List<GiftItem> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return gifts
    return gifts.filter { it.name.contains(trimmed, ignoreCase = true) }
}

/** Total price of sending one gift to [recipientCount] people. */
fun totalGiftCost(gift: GiftItem, recipientCount: Int): Long =
    gift.coinCost * recipientCount.coerceAtLeast(0).toLong()

/**
 * One server catalog row as a panel gift. Every field is the
 * server's; a blank server media key falls back to the bundled
 * gift with the same id (its derived photo/SVGA still works), so a
 * server row can never blank out a gift the phone already knows.
 */
fun GiftCatalogEntry.toGiftItem(): GiftItem {
    val bundled = giftById(id)
    return GiftItem(
        id = id,
        name = name.ifBlank { bundled?.name ?: id },
        emoji = emoji?.takeIf { it.isNotBlank() } ?: bundled?.emoji ?: "",
        coinCost = if (coinCost > 0L) coinCost else bundled?.coinCost ?: 0L,
        vipLevel = vipLevel,
        category = category?.takeIf { it.isNotBlank() } ?: bundled?.category ?: "normal",
        svgaKey = svgaKey?.takeIf { it.isNotBlank() } ?: bundled?.svgaKey ?: "",
        videoKey = videoKey?.takeIf { it.isNotBlank() } ?: bundled?.videoKey ?: "",
        assetKey = assetKey?.takeIf { it.isNotBlank() } ?: bundled?.assetKey ?: "",
    )
}

/**
 * Server catalog merged over the bundled list: the server row wins
 * for every id it carries (price/photo/category are server truth),
 * bundled gifts the server did not mention stay (a partial server
 * list never empties a tab), server-only gifts are appended, and
 * CP rows are dropped from both sides. Duplicate server ids keep
 * the first row.
 */
fun mergeServerGifts(serverGifts: List<GiftItem>): List<GiftItem> {
    val serverById = LinkedHashMap<String, GiftItem>()
    for (gift in serverGifts) {
        if (gift.id.isBlank() || isDroppedCpGift(gift)) continue
        if (gift.id !in serverById) serverById[gift.id] = gift
    }
    val merged = allGifts().map { bundled -> serverById.remove(bundled.id) ?: bundled }
    return merged + serverById.values
}

// ---------------------------------------------------------------------------
// Server-catalog disk cache (gift box opens instantly, no re-download)
// ---------------------------------------------------------------------------

private const val GIFT_CACHE_FIELD_SEP = "\u001F"

/**
 * Encodes the merged server catalog for the disk cache: one gift
 * per line, unit-separated fields, backslash-escaped. Pure Kotlin
 * (no org.json) so it is JVM-unit-testable.
 */
fun encodeGiftCatalogCache(gifts: List<GiftItem>): String =
    gifts.filterNot { isDroppedCpGift(it) }.joinToString("\n") { gift ->
        listOf(
            gift.id, gift.name, gift.emoji, gift.coinCost.toString(),
            gift.vipLevel.toString(), gift.category, gift.svgaKey,
            gift.videoKey, gift.assetKey,
        ).joinToString(GIFT_CACHE_FIELD_SEP) { field ->
            field.replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace(GIFT_CACHE_FIELD_SEP, " ")
        }
    }

/** Decodes [encodeGiftCatalogCache]; garbage lines are skipped. */
fun decodeGiftCatalogCache(raw: String?): List<GiftItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split("\n").mapNotNull { line ->
        val fields = line.split(GIFT_CACHE_FIELD_SEP).map { field ->
            field.replace("\\n", "\n").replace("\\\\", "\\")
        }
        if (fields.size < 9 || fields[0].isBlank()) return@mapNotNull null
        GiftItem(
            id = fields[0],
            name = fields[1],
            emoji = fields[2],
            coinCost = fields[3].toLongOrNull() ?: 0L,
            vipLevel = fields[4].toIntOrNull() ?: 0,
            category = fields[5],
            svgaKey = fields[6],
            videoKey = fields[7],
            assetKey = fields[8],
        )
    }.filterNot { isDroppedCpGift(it) }
}

/**
 * Favourite gifts (star toggle in the panel), persisted in the shared
 * local prefs file "vybed_local", key "gift_favorites_v1", as a JSON
 * array of gift ids. Shown as a Favorites row at the top of Popular.
 */
class GiftFavorites(context: Context) {
    companion object {
        private const val KEY_FAVORITES = "gift_favorites_v1"
        private var instance: GiftFavorites? = null

        /** Singleton per process — one source of truth for favourites. */
        fun get(context: Context): GiftFavorites =
            instance ?: GiftFavorites(context.applicationContext).also { instance = it }
    }

    private val prefs = context.applicationContext
        .getSharedPreferences("vybed_local", Context.MODE_PRIVATE)

    private val _ids = MutableStateFlow(loadIds())
    /** Favourited gift ids. */
    val ids: StateFlow<Set<String>> = _ids.asStateFlow()

    private fun loadIds(): Set<String> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return emptySet()
        return try {
            val array = JSONArray(raw)
            buildSet {
                for (i in 0 until array.length()) add(array.optString(i))
            }.filter { it.isNotEmpty() }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun save(ids: Set<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        prefs.edit().putString(KEY_FAVORITES, array.toString()).apply()
    }

    /** Star / unstar a gift. */
    fun toggle(giftId: String) {
        val next = _ids.value.toMutableSet()
        if (!next.add(giftId)) next.remove(giftId)
        _ids.value = next
        save(next)
    }

    fun isFavorite(giftId: String): Boolean = giftId in _ids.value
}
