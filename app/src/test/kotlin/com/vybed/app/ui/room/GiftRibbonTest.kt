package com.vybed.app.ui.room

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-logic tests for the gift ribbon banner: tier mapping, panel
 * colours (exact Flutter values), geometry and the settled 2s-hold
 * animation duration.
 */
class GiftRibbonTest {

    @Test
    fun tierMapping_matchesFlutter() {
        assertNull(giftRibbonTierForVipLevel(0))
        assertEquals(GiftRibbonTier.BASIC, giftRibbonTierForVipLevel(1))
        assertEquals(GiftRibbonTier.BASIC, giftRibbonTierForVipLevel(4))
        assertEquals(GiftRibbonTier.PREMIUM, giftRibbonTierForVipLevel(5))
        assertEquals(GiftRibbonTier.PREMIUM, giftRibbonTierForVipLevel(10))
        assertEquals(GiftRibbonTier.ROYAL, giftRibbonTierForVipLevel(11))
        assertEquals(GiftRibbonTier.ROYAL, giftRibbonTierForVipLevel(15))
        assertEquals(GiftRibbonTier.SUPER_PREMIUM, giftRibbonTierForVipLevel(16))
        assertEquals(GiftRibbonTier.SUPER_PREMIUM, giftRibbonTierForVipLevel(18))
        assertNull(giftRibbonTierForVipLevel(19))
        assertNull(giftRibbonTierForVipLevel(-1))
    }

    @Test
    fun panelColors_basicTierGoldPlaque() {
        val colors = giftRibbonPanelColorsForVipLevel(3)
        assertEquals(0xFFD09E48L, colors.panel)
        assertEquals(0xFF8C641EL, colors.border)
        assertEquals(0xFF785514L, colors.vipText)
        assertEquals(0xFF6E4E12L, colors.nameText)
        assertEquals(0xFF6E4E12L, colors.giftText)
    }

    @Test
    fun panelColors_vip0FallsBackToBasic() {
        assertEquals(
            giftRibbonPanelColorsForVipLevel(1),
            giftRibbonPanelColorsForVipLevel(0),
        )
    }

    @Test
    fun panelColors_royalTierDeepPurple() {
        val colors = giftRibbonPanelColorsForVipLevel(12)
        assertEquals(0xFF300873L, colors.panel)
        assertEquals(0xFFD4AF69L, colors.border)
        assertEquals(0xFFE8C882L, colors.vipText)
        assertEquals(0xFFC8AA64L, colors.giftText)
    }

    @Test
    fun panelColors_premiumAndSuperPremiumAreBlackAndGold() {
        val premium = giftRibbonPanelColorsForVipLevel(7)
        val superPremium = giftRibbonPanelColorsForVipLevel(17)
        assertEquals(premium, superPremium)
        assertEquals(0xFF050508L, premium.panel)
        assertEquals(0xFFD4AF69L, premium.border)
        assertEquals(0xFFE8C882L, premium.vipText)
    }

    @Test
    fun geometry_aspectThreeAndPanelFractions() {
        assertEquals(3.0f, GIFT_RIBBON_ASPECT_RATIO)
        assertEquals(0.315f, GIFT_RIBBON_PANEL_LEFT)
        assertEquals(0.40f, GIFT_RIBBON_PANEL_TOP)
        assertEquals(0.685f, GIFT_RIBBON_PANEL_RIGHT)
        assertEquals(0.72f, GIFT_RIBBON_PANEL_BOTTOM)
        assertEquals(0.37f, GIFT_RIBBON_PANEL_RIGHT - GIFT_RIBBON_PANEL_LEFT, 0.001f)
        assertEquals(0.32f, GIFT_RIBBON_PANEL_BOTTOM - GIFT_RIBBON_PANEL_TOP, 0.001f)
    }

    @Test
    fun visibleDuration_isSlidePlusTwoSecondHold() {
        assertEquals(400L + 2_000L, GIFT_RIBBON_VISIBLE_MS)
        assertEquals(LUCKY_TOP_BANNER_SLIDE_MS + LUCKY_TOP_BANNER_HOLD_MS, GIFT_RIBBON_VISIBLE_MS)
    }
}
