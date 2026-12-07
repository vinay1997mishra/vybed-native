package com.vybed.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vybed.app.ui.theme.VybeDColors

/**
 * VIP animated frame — Phase 8 polish, NATIVE Compose Canvas.
 *
 * Why Canvas, not VAP/WebM-alpha (PLAN §6 Q12): the VAP/SVGA player
 * dependencies are NOT in this project yet — their artifact coordinates
 * were never verified against a real repository, and there is no local
 * build (no JDK on this VM) and no device here to verify a player
 * integration against. Adding an unverified dependency would risk a
 * red CI on a guess. So the animated frame is drawn natively: a
 * rotating gold petal ring + a shimmer sweep + a pulsing glow, all
 * Canvas + infiniteTransition, zero new dependencies. The server video
 * still plays in the full app; this is what the phone shows offline.
 * VAP/WebM-alpha + SceneView stay deferred — see PHASE8-REPORT.md.
 *
 * Animated frames are VIP5–18 only ([vipFrameIsAnimated]); VIP1–4
 * frames are stills.
 */

/** Animated frame video exists for VIP5–18; VIP1–4 are still only. */
fun vipFrameIsAnimated(level: Int): Boolean = level >= 5

/**
 * A gold petal ring that slowly rotates around [content], with a
 * shimmer arc sweeping the other way and a soft pulsing glow behind
 * it. Used for VIP5+ frame previews (VIP catalogue detail) and the
 * Me avatar frame at VIP5+.
 */
@Composable
fun AnimatedVipFrame(
    vipLevel: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "vip-frame")
    // One slow full turn (~12s) for the petals; the shimmer sweeps
    // the other way, twice as fast.
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "petal-rotation",
    )
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = -360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer-rotation",
    )
    val glow by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow-pulse",
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val radius = size.toPx() / 2f
            val centre = Offset(radius, radius)
            // Pulsing gold glow behind the ring.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        VybeDColors.Gold.copy(alpha = glow),
                        VybeDColors.PurpleMid.copy(alpha = 0.25f * glow),
                        Color.Transparent,
                    ),
                    center = centre,
                    radius = radius,
                ),
                radius = radius,
                center = centre,
            )
            // 12 gold petals, rotating slowly around the ring.
            rotate(degrees = rotation, pivot = centre) {
                for (i in 0 until 12) {
                    rotate(degrees = i * 30f, pivot = centre) {
                        drawOval(
                            color = VybeDColors.Gold.copy(alpha = 0.9f),
                            topLeft = Offset(
                                centre.x - 3.dp.toPx(),
                                centre.y - radius + 2.dp.toPx(),
                            ),
                            size = Size(6.dp.toPx(), 14.dp.toPx()),
                        )
                    }
                }
            }
            // Shimmer sweep: a bright gold arc going the other way.
            rotate(degrees = shimmer, pivot = centre) {
                drawArc(
                    color = VybeDColors.GoldBright.copy(alpha = 0.85f),
                    startAngle = -20f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                    size = Size(
                        (size - 8.dp).toPx(),
                        (size - 8.dp).toPx(),
                    ),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 3.dp.toPx(),
                    ),
                )
            }
            // Thin static gold ring so the frame reads even mid-sweep.
            drawCircle(
                color = VybeDColors.Gold.copy(alpha = 0.6f),
                radius = radius - 4.dp.toPx(),
                center = centre,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(),
                ),
            )
        }
        Box(
            modifier = Modifier.size(size * 0.78f),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
