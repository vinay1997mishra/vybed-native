package com.vybed.app.ui.components

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleTagImageTest {
    @Test
    fun merchantAndCoinSellerResolveToTagPng() {
        assertTrue(roleTagUrl("merchant")!!.endsWith("/tags/role-merchant.png"))
        assertTrue(roleTagUrl("coin-seller")!!.endsWith("/tags/role-coin-seller.png"))
        assertTrue(roleTagUrl(" Merchant ")!!.endsWith("/tags/role-merchant.png"))
    }

    @Test
    fun unknownOrEmptyTagRendersNothing() {
        assertNull(roleTagUrl(null))
        assertNull(roleTagUrl(""))
        assertNull(roleTagUrl("super-admin"))
    }
}
