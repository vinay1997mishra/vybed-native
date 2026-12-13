package com.vybed.app.ui.wallet

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Role-wallet rows appear only when that position was actually
 * given. A normal user (no role / unknown role / failed fetch)
 * sees neither the Merchant nor the Coin Seller row, and the two
 * positions never show together.
 */
class RoleWalletGateTest {

    @Test
    fun normalUserSeesNeitherRow() {
        for (role in listOf(null, "", "normal", "user", "owner", "admin")) {
            assertFalse(showMerchantWalletRow(role))
            assertFalse(showCoinSellerWalletRow(role))
        }
    }

    @Test
    fun merchantSeesOnlyMerchantRow() {
        assertTrue(showMerchantWalletRow("merchant"))
        assertFalse(showCoinSellerWalletRow("merchant"))
    }

    @Test
    fun coinSellerSeesOnlyCoinSellerRow() {
        for (role in listOf("coin_seller", "coinseller")) {
            assertTrue(showCoinSellerWalletRow(role))
            assertFalse(showMerchantWalletRow(role))
        }
    }
}
