package com.vybed.app.ui.settings

import com.vybed.app.ui.login.SupportedLanguages
import com.vybed.app.ui.login.validateResetPassword
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 gap-fix tests (pure logic, no Android runtime):
 *
 * - The language list is the Flutter 8, in order, single-sourced
 *   from the login list; Arabic is the only RTL language.
 * - Reset-password validation: bad email / bad OTP / short password
 *   each fail with the right message; a valid triple passes.
 */
class LanguageSettingsTest {

    @Test
    fun languages_areTheFlutterEightInOrder() {
        assertEquals(
            listOf(
                "English",
                "Hindi",
                "Arabic",
                "Bengali",
                "Malayalam",
                "Baluchi",
                "Chinese (Simplified)",
                "Chinese (Traditional)",
            ),
            AppLanguages.all,
        )
        assertEquals(8, SupportedLanguages.size)
        assertEquals(SupportedLanguages, AppLanguages.all)
    }

    @Test
    fun rtl_isArabicOnly() {
        assertTrue(AppLanguages.isRtl("Arabic"))
        AppLanguages.all.filter { it != "Arabic" }.forEach {
            assertEquals(false, AppLanguages.isRtl(it))
        }
    }

    @Test
    fun resetPasswordValidation_rejectsBadInput() {
        assertEquals(
            "Enter a valid email address.",
            validateResetPassword("not-an-email", "123456", "password123"),
        )
        assertEquals(
            "Enter the 6-digit OTP.",
            validateResetPassword("a@b.com", "123", "password123"),
        )
        assertEquals(
            "Enter the 6-digit OTP.",
            validateResetPassword("a@b.com", "12ab56", "password123"),
        )
        assertEquals(
            "Password must be at least 8 characters.",
            validateResetPassword("a@b.com", "123456", "short"),
        )
    }

    @Test
    fun resetPasswordValidation_acceptsValidTriple() {
        assertNull(validateResetPassword("a@b.com", "123456", "password123"))
        assertNull(validateResetPassword("  a@b.com  ", " 123456 ", "password123"))
    }
}
