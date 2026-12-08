package com.vybed.app.ui.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the family rules screen (Flutter `infra/family_rules.dart:200`). */
class FamilyRulesScreenTest {

    @Test
    fun rulesSections_elevenVerbatim() {
        // Counted from the Dart list — 11 sections, not 12.
        assertEquals(11, familyRulesSections.size)
        assertEquals("What is family?", familyRulesSections[0].title)
        assertEquals("How to create a family?", familyRulesSections[1].title)
        assertEquals("Family rules", familyRulesSections.last().title)
    }

    @Test
    fun rulesSections_keyNumbersPresent() {
        val create = familyRulesSections[1].body
        assertTrue(create.contains("90,000,000"))
        assertTrue(create.contains("VIP 6"))
        val tasks = familyRulesSections[3].body
        assertTrue(tasks.contains("405,000 EXP + 8,100 coins"))
        assertTrue(tasks.contains("1,215,000 EXP"))
        assertTrue(tasks.contains("2,025,000 EXP"))
        val weekly = familyRulesSections[9].body
        assertTrue(weekly.contains("148,500,000"))
        assertTrue(weekly.contains("765,000,000"))
        assertTrue(weekly.contains("7,200,000"))
    }
}
