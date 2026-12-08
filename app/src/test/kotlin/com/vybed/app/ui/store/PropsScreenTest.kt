package com.vybed.app.ui.store

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-logic tests for the props bag. */
class PropsScreenTest {

    @Test
    fun propsEquipLabel_states() {
        assertEquals("Using", propsEquipLabel(isEquipped = true, isExpired = false))
        assertEquals("Expired", propsEquipLabel(isEquipped = false, isExpired = true))
        assertEquals("Use", propsEquipLabel(isEquipped = false, isExpired = false))
    }
}
