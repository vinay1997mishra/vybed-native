package com.vybed.app.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vybed.app.data.state.AppState
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/**
 * Compose UI tests (Phase 8 follow-up) — the first real UI tests in
 * this repo (§5 #20 was NOT BUILT until now).
 *
 * They EXECUTE on any KVM/HVF-capable machine or a real device
 * (`connectedDebugAndroidTest`); on GitHub CI they are only
 * compile-checked (`assembleDebugAndroidTest` in the `ui-test` job),
 * because the hosted runners here cannot boot an emulator at all —
 * proven 2026-12-08 on ubuntu-latest, ubuntu-24.04 (both: no KVM,
 * `-accel off` refused by the x86_64 image) and macos-latest (no
 * nested virtualization, HVF unsupported). Local-only app: no network,
 * no backend, no device needed beyond the emulator/device.
 *
 * What they check (navigation smoke, the level a unit test cannot see):
 * - Signed out -> LoginScreen with "Continue with Google".
 * - Signed in (local sign-in) -> HomeShell with all 5 bottom tabs.
 * - Tapping Me shows the Me screen (Follow stats); tapping Discover
 *   shows the Discover screen (Search rooms).
 * - Single-tap rule at UI level: tapping the Me tab 10 times fast
 *   still leaves exactly ONE Me screen (one "Follow" node) — no
 *   duplicate pages.
 */
class VybeDAppTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var appState: AppState

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        // Fresh prefs per test, or the previous test's sign-in leaks in
        // (restoreSession would put the next test straight into HomeShell).
        context.getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().commit()
        appState = AppState(context)
    }

    private fun setAppContent() {
        composeTestRule.setContent { VybeDApp(appState) }
    }

    /** Waits until the HomeShell bottom bar is on screen. */
    private fun waitForHomeShell() {
        composeTestRule.waitUntil(timeoutMillis = 15_000) {
            composeTestRule.onAllNodesWithText("Party")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    /** Bottom-bar tab node, selected by test tag (the label text also
     * appears as a screen title, so text matching is ambiguous). */
    private fun tabNode(label: String) =
        composeTestRule.onNodeWithTag("tab_$label")

    @Test
    fun loginScreen_showsGoogleButton_whenSignedOut() {
        setAppContent()
        composeTestRule.onNodeWithText("Continue with Google").assertIsDisplayed()
    }

    @Test
    fun homeShell_showsFiveTabs_whenSignedIn() {
        appState.localSignIn("Tester", "email")
        setAppContent()
        waitForHomeShell()
        listOf("Party", "Discover", "Family", "Message", "Me").forEach { tab ->
            composeTestRule.onNodeWithText(tab).assertIsDisplayed()
        }
    }

    @Test
    fun tappingMeTab_showsMeScreen() {
        appState.localSignIn("Tester", "email")
        setAppContent()
        waitForHomeShell()
        tabNode("Me").performClick()
        composeTestRule.onNodeWithText("Follow").assertIsDisplayed()
    }

    @Test
    fun tappingDiscoverTab_showsDiscoverScreen() {
        appState.localSignIn("Tester", "email")
        setAppContent()
        waitForHomeShell()
        tabNode("Discover").performClick()
        composeTestRule.onNodeWithText("Search rooms").assertIsDisplayed()
    }

    @Test
    fun tappingMeTabTenTimes_showsExactlyOneMeScreen() {
        appState.localSignIn("Tester", "email")
        setAppContent()
        waitForHomeShell()
        repeat(10) { tabNode("Me").performClick() }
        val followNodes = composeTestRule.onAllNodesWithText("Follow")
            .fetchSemanticsNodes()
        assertEquals(1, followNodes.size)
    }
}
