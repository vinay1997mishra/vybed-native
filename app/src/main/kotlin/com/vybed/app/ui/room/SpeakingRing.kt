package com.vybed.app.ui.room

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Speaking ring / waves — seat avatar ke aas-paas (Flutter
 * `_LiveMicWaves` / `_LiveMicWavePainter`, `room_screen.dart`).
 * Jo bol raha ho uske avatar ke around pulsing ring + 3 expanding
 * waves nikalte hain. LiveKit `ActiveSpeakersChanged` se
 * [com.vybed.app.data.voice.VoiceController.speakingIdentities]
 * aata hai; RoomScreen use collect karke [SeatTile] ko deta hai.
 *
 * Rang: standard purple-to-teal, VIP16+ gold.
 * - Standard: purple `0xFF8B7CFF` -> teal `0xFF56F2C2` (Flutter
 *   painter ka `Color.lerp`, factor `0.30 + level * 0.70`).
 * - VIP16+: gold `0xFFD4AF37` (`VybeDColors.Gold`) -> bright gold
 *   `0xFFFFD54A` (`VybeDColors.GoldBright`), wahi factor.
 *
 * Level: LiveKit client bolne walon ki identities deta hai,
 * per-speaker volume nahi — isliye ring ek steady level
 * ([SPEAKING_RING_LEVEL]) par pulse karta hai. Volume aane par
 * sirf ye constant badalna hai, painter waisa hi rahega.
 */

/** VIP level jisse ring gold ho jata hai. */
const val SPEAKING_RING_VIP_GOLD_MIN_LEVEL: Int = 16

/** Standard ring — purple (Flutter `_LiveMicWavePainter`). */
const val SPEAKING_RING_PURPLE_ARGB: Long = 0xFF8B7CFF

/** Standard ring — teal (Flutter `_LiveMicWavePainter`). */
const val SPEAKING_RING_TEAL_ARGB: Long = 0xFF56F2C2

/** Gold ring (VIP16+) — `VybeDColors.Gold`. */
const val SPEAKING_RING_GOLD_ARGB: Long = 0xFFD4AF37

/** Gold ring (VIP16+) — `VybeDColors.GoldBright`. */
const val SPEAKING_RING_GOLD_BRIGHT_ARGB: Long = 0xFFFFD54A

/** Steady speaking level — LiveKit yahan per-speaker volume nahi deta. */
const val SPEAKING_RING_LEVEL: Float = 0.75f

/** Ek wave loop ki duration — Flutter `_LiveMicWaves` (760ms). */
const val SPEAKING_RING_LOOP_MILLIS: Int = 760

/** Do ARGB rangon ka lerp (factor 0..1), pure + unit-testable. */
fun lerpArgb(from: Long, to: Long, factor: Float): Long {
    fun channel(shift: Int): Int {
        val a = ((from shr shift) and 0xFF).toInt()
        val b = ((to shr shift) and 0xFF).toInt()
        return (a + (b - a) * factor).roundToInt().coerceIn(0, 255)
    }
    val a = channel(24)
    val r = channel(16)
    val g = channel(8)
    val b = channel(0)
    return (a.toLong() shl 24) or (r.toLong() shl 16) or
        (g.toLong() shl 8) or b.toLong()
}

/**
 * Speaking ring ka rang (ARGB): VIP16+ gold -> bright gold, baaki
 * purple -> teal. Factor Flutter jaisa: `0.30 + level * 0.70`.
 */
fun speakingRingColorArgb(vipLevel: Int, level: Float): Long {
    val factor = (0.30f + level * 0.70f).coerceIn(0f, 1f)
    val (from, to) =
        if (vipLevel >= SPEAKING_RING_VIP_GOLD_MIN_LEVEL) {
            SPEAKING_RING_GOLD_ARGB to SPEAKING_RING_GOLD_BRIGHT_ARGB
        } else {
            SPEAKING_RING_PURPLE_ARGB to SPEAKING_RING_TEAL_ARGB
        }
    return lerpArgb(from, to, factor)
}

/** Ek wave ki opacity — Flutter painter: `(1 - progress) * (0.20 + level * 0.68)`, max 0.88. */
fun speakingWaveAlpha(progress: Float, level: Float): Float =
    ((1f - progress) * (0.20f + level * 0.68f)).coerceIn(0f, 0.88f)

/** Wave ka radius — base se bahar ki taraf, Flutter painter parity. */
fun speakingWaveRadiusPx(
    baseRadiusPx: Float,
    progress: Float,
    outerPaddingPx: Float,
): Float = baseRadiusPx + progress * outerPaddingPx

/** Edge ring ki stroke width — Flutter painter parity. */
fun speakingRingEdgeStrokePx(compact: Boolean, level: Float): Float =
    (if (compact) 1.15f else 1.45f) + level * 0.85f

/** Wave ki stroke width — Flutter painter parity. */
fun speakingWaveStrokePx(compact: Boolean, level: Float): Float =
    (if (compact) 1.0f else 1.25f) + level * (if (compact) 0.75f else 1.05f)

/**
 * Pulsing speaking ring: avatar ke bahar ek edge circle + 3
 * expanding/fading waves (760ms loop, Flutter parity). Canvas
 * avatar se 12dp (compact: 9dp) bada hota hai, isliye ring avatar
 * ke bahar nikalta hai — layout size nahi badalta, [SeatTile] me
 * ye avatar Box ke peeche, usi size ke outer Box me baithta hai.
 */
@Composable
fun SpeakingRing(
    avatarSize: Dp,
    vipLevel: Int,
    modifier: Modifier = Modifier,
) {
    val compact = avatarSize < 48.dp
    val outerPadding = if (compact) 9.dp else 12.dp
    val transition = rememberInfiniteTransition(label = "speaking-ring")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(SPEAKING_RING_LOOP_MILLIS, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "speaking-ring-phase",
    )
    val ringColor = Color(speakingRingColorArgb(vipLevel, SPEAKING_RING_LEVEL))
    Canvas(modifier = modifier.size(avatarSize + outerPadding * 2)) {
        val baseRadius = avatarSize.toPx() / 2f + if (compact) 1.2f else 1.8f
        val center = Offset(size.width / 2f, size.height / 2f)
        // Edge ring, avatar ke bilkul bahar.
        drawCircle(
            color = ringColor.copy(
                alpha = (0.30f + SPEAKING_RING_LEVEL * 0.55f).coerceIn(0.30f, 0.90f),
            ),
            radius = baseRadius,
            center = center,
            style = Stroke(width = speakingRingEdgeStrokePx(compact, SPEAKING_RING_LEVEL)),
        )
        // 3 expanding waves, Flutter _LiveMicWavePainter parity.
        for (index in 0 until 3) {
            val progress = (phase + index / 3f) % 1f
            val alpha = speakingWaveAlpha(progress, SPEAKING_RING_LEVEL)
            if (alpha <= 0.02f) continue
            drawCircle(
                color = ringColor.copy(alpha = alpha),
                radius = speakingWaveRadiusPx(baseRadius, progress, outerPadding.toPx()),
                center = center,
                style = Stroke(width = speakingWaveStrokePx(compact, SPEAKING_RING_LEVEL)),
            )
        }
    }
}
