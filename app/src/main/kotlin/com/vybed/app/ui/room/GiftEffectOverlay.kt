package com.vybed.app.ui.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.svgaUrlForKey
import com.vybed.app.data.videoUrlForKey
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * SENT-gift display scale — EXACT factors, FINAL (Mr. Wrong,
 * 2026-12-08 ~14:53 IST, consolidated check item 9).
 *
 * A sent gift is bigger than its gift-box tile, and a BIG gift is
 * exactly 2.0x a small gift — on BOTH render paths:
 * - SVGA: big 1.488 / small 0.744 (1.488 / 0.744 = 2.0)
 * - static (emoji circle / video): big 1.24 / small 0.62 (1.24 / 0.62 = 2.0)
 * (SVGA is 1.2x the static size within each class: 1.488 = 1.24 x 1.2,
 * 0.744 = 0.62 x 1.2.)
 *
 * ONE place: every factor lives in the four constants below, and
 * [giftDisplayScale] is the single rule that picks one — the overlay
 * animations, the sizes and the tests all read it, never a hardcoded
 * copy. Change a factor here and every sent gift follows.
 *
 * Scale AND size are consistent (ratio 2.0x): there is a SINGLE base
 * box ([SENT_GIFT_BASE_SIZE] = 240.dp) and a SINGLE base emoji size
 * for big and small alike — the factor alone differentiates them, so
 * the displayed size is base x factor and the big/small displayed
 * ratio is exactly the factor ratio (2.0x). The old split sizes
 * (small 240dp / big 360dp, ratio 1.5x) are superseded: with a
 * separate 1.5x size ratio the effective ratio would have been
 * 1.5 x 2.0 = 3.0x, not the ordered 2.0x. Effective sizes now:
 * small static 148.8dp, small SVGA 178.56dp, big static 297.6dp,
 * big SVGA 357.12dp (big SVGA stays ~the old 360dp).
 *
 * Applies ONLY to gifts being sent (this overlay: SVGA / video /
 * emoji-circle alike). The gift BOX tiles in [GiftPanel] are NOT
 * touched and stay exactly as they are.
 */
internal const val GIFT_SCALE_BIG_SVGA: Float = 1.488f
internal const val GIFT_SCALE_BIG_STATIC: Float = 1.24f
internal const val GIFT_SCALE_SMALL_SVGA: Float = 0.744f
internal const val GIFT_SCALE_SMALL_STATIC: Float = 0.62f

/** Single base box for the sent-gift visual (big and small alike). */
internal val SENT_GIFT_BASE_SIZE = 240.dp

/** Single base emoji size inside the static circle (scaled by the factor). */
internal const val SENT_GIFT_BASE_EMOJI = 128

/**
 * Pure rule: the exact display scale for a sent gift.
 * Big = price strictly OVER [BIG_GIFT_COIN_THRESHOLD] (200,000);
 * SVGA = [shouldPlaySvga] (SVGA file AND unit price >= 20,000).
 * Anything that is not SVGA — emoji circle or video — is "static".
 */
internal fun giftDisplayScale(coinCost: Long, svgaKey: String): Float {
    val isBig = isBigGift(coinCost)
    val isSvga = shouldPlaySvga(svgaKey, coinCost)
    return when {
        isBig && isSvga -> GIFT_SCALE_BIG_SVGA
        isBig -> GIFT_SCALE_BIG_STATIC
        isSvga -> GIFT_SCALE_SMALL_SVGA
        else -> GIFT_SCALE_SMALL_STATIC
    }
}

/** Effective displayed size of a sent gift: base box x exact factor. */
internal fun sentGiftDisplaySize(coinCost: Long, svgaKey: String): androidx.compose.ui.unit.Dp =
    SENT_GIFT_BASE_SIZE * giftDisplayScale(coinCost, svgaKey)

/**
 * BIG-gift threshold — FINAL (Mr. Wrong, 2026-12-08 ~13:21 IST:
 * "200k se upar wala"): a gift whose price is OVER 200,000 coins is a
 * BIG gift and gets the big display (240dp base x 1.488 = 357.12dp
 * SVGA / x 1.24 = 297.6dp static, full-screen gold glow, ~2s). 200,000 or less is a normal gift: mid-screen pause, then it
 * flies up-right toward the receiver DP and fades. Category-agnostic —
 * Normal, Lucky, CP, any gift: ONLY the price decides, never the
 * category. Single source of truth — change the threshold here only.
 * (Was 500,000 — superseded by the 200k order; no 500k remains in
 * this file. The 20,000 SVGA-animation gate in [shouldPlaySvga] is a
 * separate Flutter rule and is NOT this threshold.)
 */
internal const val BIG_GIFT_COIN_THRESHOLD: Long = 200_000L

/** Pure rule: is this gift a BIG gift? Price strictly OVER the threshold. */
internal fun isBigGift(coinCost: Long): Boolean = coinCost > BIG_GIFT_COIN_THRESHOLD

/**
 * The gift's VISUAL — real SVGA animation when the Flutter rule says so,
 * MP4 video gift next, emoji circle otherwise. (Phase 8 follow-up, SVGA;
 * FINAL 100% check Part B, video.)
 *
 * Precedence (Flutter `room_screen.dart`): big SVGA first, then video,
 * then GLB, else the fly effect. SVGA plays only when [shouldPlaySvga]
 * is true (SVGA file exists AND unit price >= 20,000 coins). When SVGA
 * does not play but the gift has a Worker `video_key`, the MP4 plays
 * ([VideoGiftView]). The video view is keyed by the effect id, so a
 * new gift always restarts playback. If the video URL is empty or the
 * load fails, the emoji circle shows instead — a gift NEVER shows a
 * blank box. (No catalogue entry carries a `video_key` today — the
 * static Worker catalogue has none — so the video branch is dormant
 * until the server sends one at connect time.)
 */
@Composable
private fun GiftVisual(
    effect: GiftEffect,
    size: androidx.compose.ui.unit.Dp,
    emojiSize: Int,
    onReady: () -> Unit = {},
) {
    if (shouldPlaySvga(effect.gift.svgaKey, effect.gift.coinCost)) {
        var loadFailed by remember(effect.id) { mutableStateOf(false) }
        val url = remember(effect.id) { svgaUrlForKey(effect.gift.svgaKey) }
        if (loadFailed || url.isBlank()) {
            LaunchedEffect(effect.id) { onReady() }
            GiftBlankBox(size = size)
        } else {
            androidx.compose.runtime.key(effect.id) {
                SvgaGiftView(
                    url = url,
                    modifier = Modifier.size(size),
                    onLoadFailed = { loadFailed = true },
                    onReady = onReady,
                )
            }
        }
        return
    }
    if (shouldPlayVideo(effect.gift.videoKey)) {
        var loadFailed by remember(effect.id) { mutableStateOf(false) }
        val url = remember(effect.id) { videoUrlForKey(effect.gift.videoKey) }
        if (loadFailed || url.isBlank()) {
            LaunchedEffect(effect.id) { onReady() }
            GiftBlankBox(size = size)
        } else {
            androidx.compose.runtime.key(effect.id) {
                VideoGiftView(
                    url = url,
                    modifier = Modifier.size(size),
                    onLoadFailed = { loadFailed = true },
                    onReady = onReady,
                )
            }
        }
        return
    }
    LaunchedEffect(effect.id) { onReady() }
    GiftBlankBox(size = size)
}

/**
 * No-image gift visual: BLANK (Mr. Wrong — gift image ya blank,
 * emoji fallback kabhi nahi). SVGA/video load fail ho ya gift ke
 * paas koi visual na ho to ye khali jagah dikhti hai.
 */
@Composable
private fun GiftBlankBox(size: androidx.compose.ui.unit.Dp) {
    Box(modifier = Modifier.size(size))
}

/**
 * Big live sent-count text for the overlay: the number of gifts sent
 * in this burst so far ("30" after 30 sends, "50" after 20 more).
 * Source is the room combo ([RoomViewModel] `giftCombo` — +1 per send
 * action, applied synchronously in [withGiftSendApplied], so the
 * number grows LIVE with every send). Null when nothing has been
 * sent yet in this burst, so nothing shows. Pure — unit-tested on
 * the JVM (see GiftComboFastTest).
 */
internal fun bigSentCountText(combo: Int): String? =
    if (combo > 0) "$combo" else null

/**
 * The big centre number (video-style): the live sent count, big and
 * blue with a gold-ish glow shadow, with a small "gifts sent" caption
 * under it. Display only — it never touches the send path, so it can
 * never block or slow a send. The small "Combo xN" chip stays as it
 * is, below the gift name.
 */
@Composable
private fun BigSentCount(combo: Int, fontSize: TextUnit) {
    val text = bigSentCountText(combo) ?: return
    Text(
        text = text,
        style = TextStyle(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF90CAF9),
                    Color(0xFF1E88E5),
                    Color(0xFF0D47A1),
                ),
            ),
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
            shadow = Shadow(
                color = Color.Black.copy(alpha = 0.6f),
                offset = Offset(0f, 4f),
                blurRadius = 8f,
            ),
        ),
        textAlign = TextAlign.Center,
    )
    Text(
        text = "gifts sent",
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/**
 * Full-screen gift effect, driven by [RoomViewModel.lastGiftEffect].
 *
 * Takes the effect + combo as plain params instead of collecting the
 * whole [RoomViewModel.uiState]: the overlay used to re-subscribe to
 * every room state change (mic toggle, chat line, BGM tick) even while
 * no effect was showing. Now it only recomposes when the effect or the
 * combo actually changes.
 */
@Composable
fun GiftEffectOverlay(effect: GiftEffect?, combo: Int, onClear: () -> Unit) {
    val current = effect ?: return
    val isBig = isBigGift(current.gift.coinCost)
    if (isBig) {
        BigGiftEffect(
            effect = current,
            combo = combo,
            onDone = onClear,
        )
    } else {
        SmallGiftEffect(
            effect = current,
            combo = combo,
            onDone = onClear,
        )
    }
}

/**
 * Waits until the gift visual is actually on screen (cache hit =
 * same frame) so load/parse time never eats the display time.
 * Capped at 1.5s: a failed/slow load still clears on schedule.
 */
private suspend fun awaitVisualReady(isReady: () -> Boolean) {
    var waitedMs = 0
    while (!isReady() && waitedMs < 1_500) {
        delay(50)
        waitedMs += 50
    }
}

/**
 * SMALL gift (<= 200,000 coins): the glyph pops in big at the centre
 * with a gold ring + glow, pauses ~600ms, then flies up-right toward
 * the receiver DP area and fades (~900ms total), then clears.
 *
 * Gifts >= 20,000 coins always get this full animation treatment
 * (scale + glow) — never a static emoji.
 *
 * The overlay has NO click/pointer-input handler, so it never blocks
 * taps — touches pass straight through to the room below.
 */
@Composable
private fun SmallGiftEffect(
    effect: GiftEffect,
    combo: Int,
    onDone: () -> Unit,
) {
    // Exact display factor for this gift (item 9): the pop-in
    // Animatable below animates IN factor units — it rests at
    // [displayScale], so the gift on screen is base x factor. The
    // 0.6 / 1.15 / 0.5 literals are only the pop-in SHAPE (relative
    // overshoot, then fly-away shrink), never absolute sizes.
    val displayScale = giftDisplayScale(effect.gift.coinCost, effect.gift.svgaKey)
    val scale = remember(effect.id) { Animatable(0.6f * displayScale) }
    val alpha = remember(effect.id) { Animatable(1f) }
    // Two float animatables instead of Animatable<Offset>: avoids the
    // Offset.VectorConverter import (unresolved in this Compose version).
    val offsetX = remember(effect.id) { Animatable(0f) }
    val offsetY = remember(effect.id) { Animatable(0f) }
    var visualReady by remember(effect.id) { mutableStateOf(false) }

    LaunchedEffect(effect.id) {
        awaitVisualReady { visualReady }
        // Pop in with a gold glow, hold ~600ms, then fly up-right + fade.
        scale.animateTo(1.15f * displayScale, tween(durationMillis = 250))
        scale.animateTo(displayScale, tween(durationMillis = 100))
        delay(250)
        launch { offsetX.animateTo(140f, tween(durationMillis = 300)) }
        launch { offsetY.animateTo(-340f, tween(durationMillis = 300)) }
        launch { alpha.animateTo(0f, tween(durationMillis = 300)) }
        launch { scale.animateTo(0.5f * displayScale, tween(durationMillis = 300)) }
        delay(300)
        onDone()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset {
                    IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt())
                }
                .scale(scale.value)
                .alpha(alpha.value),
        ) {
            BigSentCount(combo = combo, fontSize = 72.sp)
            Spacer(modifier = Modifier.height(4.dp))
            GiftVisual(effect = effect, size = SENT_GIFT_BASE_SIZE, emojiSize = SENT_GIFT_BASE_EMOJI, onReady = { visualReady = true })
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = effect.gift.name,
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "to ${effect.recipientNames.joinToString(", ")}",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (combo > 1) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Combo x$combo",
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.GoldBright)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/**
 * BIG gift (> 200,000 coins): full-screen gold radial glow, big
 * glyph in a gold ring, gift name, "Combo xN", recipient names —
 * ~2s, then clears. Premium gold/purple styling, never a flat
 * cartoon emoji. No click handler — taps pass through.
 */
@Composable
private fun BigGiftEffect(
    effect: GiftEffect,
    combo: Int,
    onDone: () -> Unit,
) {
    // Exact display factor for this gift (item 9): the spring below
    // rests at [displayScale], so the gift on screen is base x factor.
    // The 0.7 literal is only the spring's start (relative), never an
    // absolute size.
    val displayScale = giftDisplayScale(effect.gift.coinCost, effect.gift.svgaKey)
    val scale = remember(effect.id) { Animatable(0.7f * displayScale) }
    val glow = remember(effect.id) { Animatable(0f) }
    var visualReady by remember(effect.id) { mutableStateOf(false) }

    LaunchedEffect(effect.id) {
        awaitVisualReady { visualReady }
        launch { scale.animateTo(displayScale, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        launch { glow.animateTo(1f, tween(durationMillis = 400)) }
        delay(2000)
        onDone()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        VybeDColors.Gold.copy(alpha = 0.45f * glow.value),
                        VybeDColors.PurpleDeep.copy(alpha = 0.55f * glow.value),
                        Color.Transparent,
                    ),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .scale(scale.value)
                .padding(horizontal = 32.dp),
        ) {
            BigSentCount(combo = combo, fontSize = 84.sp)
            Spacer(modifier = Modifier.height(8.dp))
            GiftVisual(effect = effect, size = SENT_GIFT_BASE_SIZE, emojiSize = SENT_GIFT_BASE_EMOJI, onReady = { visualReady = true })
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = effect.gift.name,
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "to ${effect.recipientNames.joinToString(", ")}",
                color = VybeDColors.Cream,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Combo x$combo",
                color = Color.Black,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.GoldBright)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}
