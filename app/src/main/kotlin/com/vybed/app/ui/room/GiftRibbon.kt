package com.vybed.app.ui.room

/**
 * Gift ribbon banner — Batch 2, part 3. LOCAL ONLY.
 *
 * Flutter parity: `_showGiftRibbon` (`screens/room_screen.dart:8720`)
 * + `GiftRibbonBanner` (`widgets/gift_ribbon_banner.dart:41`). A room
 * gift shows a full-width VIP ribbon: the VIP level written BIG and
 * bold (the most prominent text), sender -> receiver on one line,
 * gift name below. VIP1-18 use the sender's VIP entry-effect banner,
 * VIP0 the tier ribbon (aspect 3.0). Centre-panel fractions and
 * per-tier panel colours are shared by both shapes
 * (`vip/vip_visual_assets.dart`: panel x 0.315-0.685, y 0.40-0.72;
 * tier 1 gold plaque + dark bronze text; tiers 2 and 4 black + gold
 * text; tier 3 deep purple + gold text).
 *
 * The R2 ribbon image itself is NOT loaded here: Flutter builds its
 * URL from a hidden asset-base URL (`hidden_url.dart`) that the
 * native app does not carry, so the native banner renders the same
 * layout + tier colours as a gradient panel. The image variant is a
 * follow-up once the asset base is available to native. The panel
 * geometry, tier mapping and colours below are exact Flutter ports
 * and unit-tested.
 *
 * Animation (settled top-banner rule, same as Lucky): right → 2s
 * hold → left ([LUCKY_TOP_BANNER_HOLD_MS] / [LUCKY_TOP_BANNER_SLIDE_MS]).
 * The ribbon goes through the SAME shared top slot as the Lucky
 * banner — one banner at a time, never stacked ([GiftRibbonBroadcast]
 * mirrors [LuckyWinBroadcast]; a new banner replaces the showing
 * one). `RoomScreen` renders it in its banner slot (follow-up wiring
 * — this batch owns `LuckyGiftDisplay.kt`, not `RoomScreen.kt`).
 */

/** One gift ribbon: who sent which gift to whom, at which VIP level. */
data class GiftRibbon(
    val vipLevel: Int,
    val senderName: String,
    val receiverName: String,
    val giftName: String,
    val senderAvatarUrl: String? = null,
)

/** VIP tier of a ribbon (Flutter `GiftRibbonTier`). */
enum class GiftRibbonTier { BASIC, PREMIUM, ROYAL, SUPER_PREMIUM }

/** Centre-panel colours, ARGB longs (Flutter `GiftRibbonPanelColors`). */
data class GiftRibbonPanelColors(
    val panel: Long,
    val border: Long,
    val vipText: Long,
    val nameText: Long,
    val giftText: Long,
)

/** Ribbon image aspect (2736x912, Flutter `kGiftRibbonAspectRatio`). */
const val GIFT_RIBBON_ASPECT_RATIO: Float = 3.0f

/** Centre-panel fractions (Flutter `kGiftRibbonPanel*`). */
const val GIFT_RIBBON_PANEL_LEFT: Float = 0.315f
const val GIFT_RIBBON_PANEL_TOP: Float = 0.40f
const val GIFT_RIBBON_PANEL_RIGHT: Float = 0.685f
const val GIFT_RIBBON_PANEL_BOTTOM: Float = 0.72f

/**
 * How long the ribbon stays visible: slide-in + 2s hold (the settled
 * top-banner animation). Flutter's ribbon timer is 4s; the native
 * top slot uses the settled 2s-hold animation for every banner kind.
 */
const val GIFT_RIBBON_VISIBLE_MS: Long =
    LUCKY_TOP_BANNER_SLIDE_MS.toLong() + LUCKY_TOP_BANNER_HOLD_MS

/**
 * Strict tier for a VIP level (Flutter `giftRibbonTierForVipLevel`):
 * 1-4 basic, 5-10 premium, 11-15 royal, 16-18 super premium.
 * Null for VIP0 / out of range (the caller falls back to basic).
 */
fun giftRibbonTierForVipLevel(level: Int): GiftRibbonTier? = when {
    level < 1 || level > 18 -> null
    level >= 16 -> GiftRibbonTier.SUPER_PREMIUM
    level >= 11 -> GiftRibbonTier.ROYAL
    level >= 5 -> GiftRibbonTier.PREMIUM
    else -> GiftRibbonTier.BASIC
}

/** Panel colours for one tier (Flutter `giftRibbonPanelColorsForTier`). */
fun giftRibbonPanelColorsForTier(tier: GiftRibbonTier): GiftRibbonPanelColors = when (tier) {
    GiftRibbonTier.BASIC -> GiftRibbonPanelColors(
        panel = 0xFFD09E48L,
        border = 0xFF8C641EL,
        vipText = 0xFF785514L,
        nameText = 0xFF6E4E12L,
        giftText = 0xFF6E4E12L,
    )
    GiftRibbonTier.ROYAL -> GiftRibbonPanelColors(
        panel = 0xFF300873L,
        border = 0xFFD4AF69L,
        vipText = 0xFFE8C882L,
        nameText = 0xFFE8C882L,
        giftText = 0xFFC8AA64L,
    )
    GiftRibbonTier.PREMIUM, GiftRibbonTier.SUPER_PREMIUM -> GiftRibbonPanelColors(
        panel = 0xFF050508L,
        border = 0xFFD4AF69L,
        vipText = 0xFFE8C882L,
        nameText = 0xFFE8C882L,
        giftText = 0xFFC8AA64L,
    )
}

/**
 * Panel colours for a VIP level (Flutter
 * `giftRibbonPanelColorsForVipLevel`): basic tier colours for
 * VIP0 / no-VIP — every gift gets a ribbon.
 */
fun giftRibbonPanelColorsForVipLevel(level: Int): GiftRibbonPanelColors =
    giftRibbonPanelColorsForTier(giftRibbonTierForVipLevel(level) ?: GiftRibbonTier.BASIC)
