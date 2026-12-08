package com.vybed.app.ui.message

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.vybed.app.data.state.AppState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Instrumented first-run tests for [MessageStore] (Part C).
 *
 * Before the fix, constructing the store with no saved state NPE'd:
 * `_state = MutableStateFlow(load())` ran `load()`, which called
 * `save()`, which set `_state.value` while `_state` was still null.
 * The seed persist now lives in `init`, so first run must not crash,
 * must show the seed, and must persist it.
 *
 * Runs on a device/emulator (`connectedDebugAndroidTest`); on GitHub
 * CI it is only compile-checked, like the other androidTests.
 */
class MessageStoreFirstRunTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun firstRun_noSavedPrefs_doesNotCrashAndSeedsInbox() {
        // Would throw NullPointerException before the init-block fix.
        val store = MessageStore(context)
        val state = store.state.value
        assertEquals(6, state.conversations.size)
        assertEquals("Aarav", state.conversations.first().name)
        assertEquals(3, state.official.size)
        assertTrue(state.messages["dm_aarav"].orEmpty().isNotEmpty())
    }

    @Test
    fun firstRun_seedIsPersisted() {
        MessageStore(context)
        val prefs = context.getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
        assertTrue(prefs.contains("message_state_v1"))
    }

    @Test
    fun secondRun_loadsSavedStateNotFreshSeed() {
        val first = MessageStore(context)
        assertTrue(first.sendText("dm_aarav", "first-run probe"))
        // A fresh store reads the saved document, not a new seed.
        val second = MessageStore(context)
        val messages = second.state.value.messages["dm_aarav"].orEmpty()
        assertTrue(messages.any { it.text == "first-run probe" })
    }
}
