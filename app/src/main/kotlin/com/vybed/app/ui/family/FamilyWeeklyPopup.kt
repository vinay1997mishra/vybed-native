package com.vybed.app.ui.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Weekly Rewards as a DISMISSIBLE launch popup (Mr. Wrong,
 * 2026-12-08 — "App khule hi aaye lekin isme kuch dikhe to"):
 * the app opens on Weekly Rewards with full content (tiers +
 * progress + top-15 + Claim), and the user closes it with the X /
 * back button or by tapping outside. After dismiss it opens only
 * on tap (Family tab -> Weekly).
 *
 * WIRING — for the coordinator to add in HomeShell (this file does
 * NOT touch HomeShell):
 *
 * ```kotlin
 * // HomeShell — imports to add:
 * //   import com.vybed.app.ui.family.FamilyStore
 * //   import com.vybed.app.ui.family.WeeklyRewardsPopup
 * //   import com.vybed.app.ui.family.shouldShowWeeklyOnLaunch
 *
 * // HomeShell, next to the other remember{} state (selectedTab ...):
 * var weeklyPopupShown by remember { mutableStateOf(false) }
 * var weeklyPopupDismissed by remember { mutableStateOf(false) }
 * // HomeShell has no family variable — FamilyScreen builds its own
 * // store, so the popup reads the same store here:
 * val weeklyFamilyStore = remember { FamilyStore(context) }
 * val weeklyFamily by weeklyFamilyStore.family.collectAsState()
 *
 * // HomeShell, inside the Scaffold content Box (only when no room
 * // is open), after the tab content:
 * if (shouldShowWeeklyOnLaunch(weeklyPopupShown, weeklyPopupDismissed)) {
 *     WeeklyRewardsPopup(
 *         family = weeklyFamily,
 *         appState = appState,
 *         navGuard = navGuard,
 *         onDismiss = {
 *             weeklyPopupShown = true
 *             weeklyPopupDismissed = true
 *         },
 *     )
 * }
 * ```
 *
 * Per-launch behaviour of that snippet: first launch -> popup
 * shows (both flags false); dismiss -> both flags true, popup never
 * returns this launch; next app launch -> flags reset (remember),
 * popup shows again; tap on Family -> Weekly still works any time
 * (FamilyRoute.Weekly — unchanged).
 */
@Composable
fun WeeklyRewardsPopup(
    family: Family?,
    appState: AppState,
    navGuard: NavGuard,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(0.dp))
                .background(VybeDColors.PurpleDeep),
            color = VybeDColors.PurpleDeep,
        ) {
            FamilyWeeklyScreen(
                family = family,
                appState = appState,
                navGuard = navGuard,
                onBack = onDismiss,
                isPopup = true,
            )
        }
    }
}
