package com.vybed.app.ui.settings

import com.vybed.app.ui.login.SupportedLanguages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8 gap-fix tests (pure logic, no Android runtime):
 *
 * - The language list is the Flutter 8, in order, single-sourced
 *   from the login list; Arabic is the only RTL language.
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

}
