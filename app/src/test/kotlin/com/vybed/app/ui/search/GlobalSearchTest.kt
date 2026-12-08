package com.vybed.app.ui.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure-logic tests for global search (Flutter `global_search_screen.dart`). */
class GlobalSearchTest {

    @Test
    fun debounceAndMinChars_matchFlutter() {
        assertEquals(350L, SEARCH_DEBOUNCE_MS)
        assertEquals(2, SEARCH_MIN_CHARS)
    }

    @Test
    fun isSearchableQuery_minTwoChars() {
        assertFalse(isSearchableQuery(""))
        assertFalse(isSearchableQuery(" "))
        assertFalse(isSearchableQuery("a"))
        assertTrue(isSearchableQuery("ab"))
        assertTrue(isSearchableQuery("  ab  "))
        assertTrue(isSearchableQuery("room 1"))
    }
}
