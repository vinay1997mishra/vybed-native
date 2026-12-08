package com.vybed.app.ui.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for create-family rules (Flutter `screens/create_family_screen.dart`). */
class CreateFamilyTest {

    @Test
    fun costAndFreeThresholds() {
        assertEquals(90_000_000L, FAMILY_CREATE_COST_COINS)
        assertEquals(30, FAMILY_CREATE_FREE_WEALTH_LEVEL)
        assertEquals(6, FAMILY_CREATE_FREE_VIP_LEVEL)
    }

    @Test
    fun isFreeFamilyCreate_vip6OrWealth30() {
        assertTrue(isFreeFamilyCreate(6, 0))
        assertTrue(isFreeFamilyCreate(10, 0))
        assertTrue(isFreeFamilyCreate(0, 30))
        assertTrue(isFreeFamilyCreate(0, 50))
        assertFalse(isFreeFamilyCreate(5, 29))
        assertFalse(isFreeFamilyCreate(0, 0))
    }

    @Test
    fun canCreateFamily_allOrNothing() {
        // Free path: everything filled except coins.
        assertTrue(canCreateFamily("Fam", "TG", true, false, true, 0L))
        // Paid path: exactly 90M works, 1 coin short does not.
        assertTrue(canCreateFamily("Fam", "TG", true, true, false, 90_000_000L))
        assertFalse(canCreateFamily("Fam", "TG", true, true, false, 89_999_999L))
        // Missing pieces block creation.
        assertFalse(canCreateFamily("F", "TG", true, true, true, 0L))
        assertFalse(canCreateFamily("Fam", "T", true, true, true, 0L))
        assertFalse(canCreateFamily("Fam", "TG", false, true, true, 0L))
        assertFalse(canCreateFamily("Fam", "TG", true, null, true, 0L))
    }

    @Test
    fun previewNameAndTag() {
        assertEquals("Family name", previewFamilyName(""))
        assertEquals("Dragon", previewFamilyName("  Dragon  "))
        assertEquals("Family tag", previewFamilyTag(""))
        assertEquals("DRG", previewFamilyTag("drg"))
        assertEquals("DRG", previewFamilyTag("  drg  "))
    }

    @Test
    fun familyLogoContentType_jpgPngWebpOnly() {
        assertEquals("image/jpeg", familyLogoContentType("logo.jpg"))
        assertEquals("image/jpeg", familyLogoContentType("logo.JPEG"))
        assertEquals("image/png", familyLogoContentType("logo.png"))
        assertEquals("image/webp", familyLogoContentType("logo.webp"))
        assertNull(familyLogoContentType("logo.gif"))
        assertNull(familyLogoContentType("logo"))
    }

    @Test
    fun familyLogoKey_shape() {
        assertEquals(
            "family-logos/u1-123.png",
            familyLogoKey("u1", 123L, "png"),
        )
    }
}
