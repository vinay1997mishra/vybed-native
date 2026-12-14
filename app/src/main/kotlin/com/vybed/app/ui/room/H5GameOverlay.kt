package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.vybed.app.ui.h5.GreedyGameBridge
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * H5 games overlay (Batch 2 part 4, LOCAL ONLY).
 *
 * Flutter parity (`screens/room_screen.dart:13617`, verified
 * read-only): Girls Party / Greedy Girl (and the lamp page) play in
 * a bottom overlay OVER the room — the room (header + seats + chat)
 * stays visible in the top part. The overlay is 75% of the screen
 * height, rounded top corners, with an X at the top-right to close
 * it. The H5 page itself rides the same [H5Screen] wrapper (with
 * its guard + error UI) as every other H5 page.
 *
 * The page URLs come from [H5Pages.urlFor] — since the GCloud
 * connect (2026-12-11) those are the shared bucket pages on the
 * live GCloud API (`?app=native&api=...`), no longer placeholders.
 */

/** Overlay height fraction (Flutter `height * 0.75`). */
const val H5_GAME_OVERLAY_FRACTION: Float = 0.75f

/** H5 page keys playable in the room overlay (Flutter `_overlayGamePage`). */
val H5_GAME_OVERLAY_KEYS: List<String> = listOf("girls-party", "greedy-girl")

/** Title for an overlay game key (via the shared H5 page titles). */
fun h5GameOverlayTitle(pageKey: String): String = H5Pages.titleFor(pageKey)

/**
 * Bottom 75% overlay with an H5 game page inside. The room stays
 * visible above it; closing returns to the room (the game does not
 * pop the room screen).
 */
@Composable
fun H5GameOverlay(
    pageKey: String,
    navGuard: NavGuard,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    greedyBridge: GreedyGameBridge? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(H5_GAME_OVERLAY_FRACTION)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(VybeDColors.PurpleDeep),
    ) {
        H5Screen(
            title = h5GameOverlayTitle(pageKey),
            url = H5Pages.urlFor(pageKey),
            navGuard = navGuard,
            onBack = onClose,
            greedyBridge = greedyBridge,
        )
    }
}
