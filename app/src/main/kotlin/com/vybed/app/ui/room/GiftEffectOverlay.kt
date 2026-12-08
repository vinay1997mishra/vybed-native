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
 * SENT-gift sizes — 2.0x the old sizes, FINAL (2026-12-08).
 * Small gift: 120dp -> 240dp, emoji 64 -> 128. Big gift: 180dp ->
 * 360dp, emoji 96 -> 192. Applies ONLY to gifts being sent (this
 * overlay: SVGA / video / emoji-circle alike). The gift BOX tiles
 * in [GiftPanel] are NOT touched and stay exactly as they are.
 */
internal val SENT_GIFT_SMALL_SIZE = 240.dp
internal const val SENT_GIFT_SMALL_EMOJI = 128
internal val SENT_GIFT_BIG_SIZE = 360.dp
internal const val SENT_GIFT_BIG_EMOJI = 192

/**
 * BIG-gift threshold — FINAL (Mr. Wrong, 2026-12-08 ~13:21 IST:
 * "200k se upar wala"): a gift whose price is OVER 200,000 coins is a
 * BIG gift and gets the big display (360dp + full-screen gold glow,
 * ~2s). 200,000 or less is a normal gift: mid-screen pause, then it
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
private fun GiftVisual(effect: GiftEffect, size: androidx.compose.ui.unit.Dp, emojiSize: Int) {
    if (shouldPlaySvga(effect.gift.svgaKey, effect.gift.coinCost)) {
        var loadFailed by remember(effect.id) { mutableStateOf(false) }
        val url = remember(effect.id) { svgaUrlForKey(effect.gift.svgaKey) }
        if (loadFailed || url.isBlank()) {
            GiftEmojiCircle(emoji = effect.gift.emoji, size = size, emojiSize = emojiSize)
        } else {
            androidx.compose.runtime.key(effect.id) {
                SvgaGiftView(
                    url = url,
                    modifier = Modifier.size(size),
                    onLoadFailed = { loadFailed = true },
                )
            }
        }
        return
    }
    if (shouldPlayVideo(effect.gift.videoKey)) {
        var loadFailed by remember(effect.id) { mutableStateOf(false) }
        val url = remember(effect.id) { videoUrlForKey(effect.gift.videoKey) }
        if (loadFailed || url.isBlank()) {
            GiftEmojiCircle(emoji = effect.gift.emoji, size = size, emojiSize = emojiSize)
        } else {
            androidx.compose.runtime.key(effect.id) {
                VideoGiftView(
                    url = url,
                    modifier = Modifier.size(size),
                    onLoadFailed = { loadFailed = true },
                )
            }
        }
        return
    }
    GiftEmojiCircle(emoji = effect.gift.emoji, size = size, emojiSize = emojiSize)
}

/** The old emoji-in-a-gold-ring visual — now the SVGA fallback. */
@Composable
private fun GiftEmojiCircle(emoji: String, size: androidx.compose.ui.unit.Dp, emojiSize: Int) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        VybeDColors.GoldBright.copy(alpha = 0.55f),
                        VybeDColors.PurpleMid.copy(alpha = 0.85f),
                    ),
                ),
            )
            .border(3.dp, VybeDColors.Gold, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = emoji, fontSize = emojiSize.sp)
    }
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
    val scale = remember(effect.id) { Animatable(0.6f) }
    val alpha = remember(effect.id) { Animatable(1f) }
    // Two float animatables instead of Animatable<Offset>: avoids the
    // Offset.VectorConverter import (unresolved in this Compose version).
    val offsetX = remember(effect.id) { Animatable(0f) }
    val offsetY = remember(effect.id) { Animatable(0f) }

    LaunchedEffect(effect.id) {
        // Pop in with a gold glow, hold ~600ms, then fly up-right + fade.
        scale.animateTo(1.15f, tween(durationMillis = 250))
        scale.animateTo(1f, tween(durationMillis = 100))
        delay(250)
        launch { offsetX.animateTo(140f, tween(durationMillis = 300)) }
        launch { offsetY.animateTo(-340f, tween(durationMillis = 300)) }
        launch { alpha.animateTo(0f, tween(durationMillis = 300)) }
        launch { scale.animateTo(0.5f, tween(durationMillis = 300)) }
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
            GiftVisual(effect = effect, size = SENT_GIFT_SMALL_SIZE, emojiSize = SENT_GIFT_SMALL_EMOJI)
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
    val scale = remember(effect.id) { Animatable(0.7f) }
    val glow = remember(effect.id) { Animatable(0f) }

    LaunchedEffect(effect.id) {
        launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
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
            GiftVisual(effect = effect, size = SENT_GIFT_BIG_SIZE, emojiSize = SENT_GIFT_BIG_EMOJI)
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
