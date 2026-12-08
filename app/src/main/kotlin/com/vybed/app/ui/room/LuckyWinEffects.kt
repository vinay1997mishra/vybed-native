package com.vybed.app.ui.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lucky win effects — LOCAL ONLY (2026-12-08, reference video UPDATE §3–§4,
 * crop 11-gold-coin-rain.png).
 *
 * The video is an EXAMPLE only (how it should look); the other app's
 * name/code is never used. Two pieces, both Canvas/native Compose —
 * no image or SVGA resources needed, nothing to download:
 *
 * 1. [GoldCoinRain] — full-screen overlay on a BIG Lucky win
 *    (multiplier >= 100x): golden star-coins falling all over the
 *    screen + light rays/beams shining from the centre + confetti.
 *    Runs ~2.8s ([LUCKY_COIN_RAIN_MS]) then calls [onDone] and
 *    stops — one forward animation, no infinite loop.
 * 2. [WinOrbPopup] — blue glowing orb, centre screen: "Win X" big +
 *    "N Times" below (video: "Win 90000, 30 Times" / "Win 30000,
 *    10 Times" / "Win 60000, 20 Times"). Scales in with a glow and
 *    auto-dismisses after ~3s ([LUCKY_WIN_ORB_VISIBLE_MS]) through
 *    [onDismiss]; the caller owns the visibility state.
 *
 * Neither overlay has any click/pointer handler, so taps pass
 * straight through to the room below. No network here: no sockets,
 * no API calls.
 */

// ---- Gold coin rain ----

/** One falling gold coin: all values are fractions of the canvas. */
private data class CoinParticle(
    val xFrac: Float,
    val radius: Float,
    val speed: Float,
    val delayFrac: Float,
    val swayPhase: Float,
    val spinPhase: Float,
)

/** One falling confetti piece. */
private data class ConfettiParticle(
    val xFrac: Float,
    val size: Float,
    val speed: Float,
    val delayFrac: Float,
    val swayPhase: Float,
    val color: Color,
    val spinSpeed: Float,
)

private val CONFETTI_COLORS = listOf(
    Color(0xFFFFD54A),
    Color(0xFFFF5A7A),
    Color(0xFF64B5F6),
    Color(0xFFFFFFFF),
    Color(0xFF81C784),
    Color(0xFFFF8F00),
)

/** 5-point star path (the glyph stamped on every gold coin). */
private fun starPath(
    cx: Float,
    cy: Float,
    outerRx: Float,
    outerRy: Float,
    innerRx: Float,
    innerRy: Float,
): Path {
    val path = Path()
    val points = 5
    for (i in 0 until points * 2) {
        val angle = -PI.toFloat() / 2f + i * PI.toFloat() / points
        val rx = if (i % 2 == 0) outerRx else innerRx
        val ry = if (i % 2 == 0) outerRy else innerRy
        val x = cx + cos(angle) * rx
        val y = cy + sin(angle) * ry
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * Gold coin rain (video UPDATE §3, crop 11): golden star-coins
 * falling all over the screen, light rays beaming from the centre,
 * confetti falling with them.
 *
 * The particles are built once from a FIXED seed, so the rain looks
 * the same every time (deterministic-ish); only the single [progress]
 * animation moves. When it reaches 1 (~2.8s) [onDone] fires once
 * and the overlay is done — it never loops.
 */
@Composable
fun GoldCoinRain(onDone: () -> Unit) {
    val progress = remember { Animatable(0f) }
    // Fixed seed: the same coins, rays and confetti every rain.
    val coins = remember {
        val random = Random(20261208L)
        List(26) {
            CoinParticle(
                xFrac = random.nextFloat(),
                radius = 22f + random.nextFloat() * 26f,
                speed = 0.75f + random.nextFloat() * 0.5f,
                delayFrac = random.nextFloat() * 0.35f,
                swayPhase = random.nextFloat() * 6.28f,
                spinPhase = random.nextFloat() * 6.28f,
            )
        }
    }
    val confetti = remember {
        val random = Random(20261209L)
        List(20) {
            ConfettiParticle(
                xFrac = random.nextFloat(),
                size = 12f + random.nextFloat() * 10f,
                speed = 0.7f + random.nextFloat() * 0.6f,
                delayFrac = random.nextFloat() * 0.4f,
                swayPhase = random.nextFloat() * 6.28f,
                color = CONFETTI_COLORS[random.nextInt(CONFETTI_COLORS.size)],
                spinSpeed = 0.5f + random.nextFloat(),
            )
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = LUCKY_COIN_RAIN_MS.toInt()))
        onDone()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h * 0.42f

        // Warm glow at the centre, fading as the rain ends.
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF8DC).copy(alpha = 0.55f * (1f - p * 0.6f)),
                    Color(0xFFFFD54A).copy(alpha = 0.25f * (1f - p)),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = min(w, h) * 0.55f,
            ),
            radius = min(w, h) * 0.55f,
            center = Offset(cx, cy),
        )

        // Light rays / beams from the centre, slowly rotating.
        val rayR = max(w, h)
        for (i in 0 until 12) {
            val angle = (i * 30f + p * 28f) * (PI.toFloat() / 180f)
            val spread = 4f * (PI.toFloat() / 180f)
            val ray = Path().apply {
                moveTo(cx, cy)
                lineTo(cx + cos(angle - spread) * rayR, cy + sin(angle - spread) * rayR)
                lineTo(cx + cos(angle + spread) * rayR, cy + sin(angle + spread) * rayR)
                close()
            }
            drawPath(
                path = ray,
                color = Color(0xFFFFF59D).copy(alpha = 0.15f * (1f - p)),
            )
        }

        // Golden coins: fall top -> bottom with a sideways sway and a
        // spin (the face narrows to an ellipse edge-on, like a real
        // tumbling coin). Fade in at the top, out at the bottom.
        for (coin in coins) {
            val ep = ((p * coin.speed - coin.delayFrac) / (1f - coin.delayFrac))
                .coerceIn(0f, 1f)
            if (ep <= 0f) continue
            val x = coin.xFrac * w + sin(p * 5f + coin.swayPhase) * 26f
            val y = -coin.radius + ep * (h + 2f * coin.radius)
            val alpha = min(ep / 0.08f, (1f - ep) / 0.12f).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            val spin = abs(cos(p * 6f + coin.spinPhase))
            val rxFactor = 0.35f + 0.65f * spin
            val center = Offset(x, y)
            // Dark gold rim, bright gold face.
            drawCircle(
                color = VybeDColors.GoldDark.copy(alpha = alpha),
                radius = coin.radius,
                center = center,
            )
            drawOval(
                color = VybeDColors.GoldBright.copy(alpha = alpha),
                topLeft = Offset(x - coin.radius * rxFactor, y - coin.radius * 0.86f),
                size = Size(coin.radius * 2f * rxFactor, coin.radius * 1.72f),
            )
            // Star glyph on the face, squashed with the spin.
            drawPath(
                path = starPath(
                    cx = x,
                    cy = y,
                    outerRx = coin.radius * 0.52f * rxFactor,
                    outerRy = coin.radius * 0.52f,
                    innerRx = coin.radius * 0.22f * rxFactor,
                    innerRy = coin.radius * 0.22f,
                ),
                color = VybeDColors.GoldDeep.copy(alpha = alpha),
            )
        }

        // Confetti: small coloured rects, falling + tumbling.
        for (piece in confetti) {
            val ep = ((p * piece.speed - piece.delayFrac) / (1f - piece.delayFrac))
                .coerceIn(0f, 1f)
            if (ep <= 0f) continue
            val x = piece.xFrac * w + sin(p * 4f + piece.swayPhase) * 32f
            val y = -piece.size + ep * (h + 2f * piece.size)
            val alpha = min(ep / 0.08f, (1f - ep) / 0.12f).coerceIn(0f, 1f)
            if (alpha <= 0f) continue
            rotate(
                degrees = p * 720f * piece.spinSpeed + piece.swayPhase * 57f,
                pivot = Offset(x, y),
            ) {
                drawRect(
                    color = piece.color.copy(alpha = alpha),
                    topLeft = Offset(x - piece.size / 2f, y - piece.size / 4f),
                    size = Size(piece.size, piece.size / 2f),
                )
            }
        }
    }
}

// ---- Win orb popup ----

/**
 * Win orb popup (video UPDATE §4): a blue glowing orb, centre
 * screen — "Win X" big on top, "N Times" below (video: "Win 90000,
 * 30 Times" / "Win 30000, 10 Times" / "Win 60000, 20 Times").
 *
 * Scales in with a bouncy spring + glow, then auto-dismisses after
 * ~3s ([LUCKY_WIN_ORB_VISIBLE_MS]) through [onDismiss]. The caller
 * owns visibility: it shows this while `winOrb != null` and hides it
 * in `onDismiss` (see the RoomScreen wiring snippet in the Part A
 * report). A NEW win (new [LuckyWin.id]) restarts the scale-in and
 * the timer, so a fast second win is never swallowed by the first
 * one's timer. No click handler — taps pass through.
 */
@Composable
fun WinOrbPopup(win: LuckyWin, onDismiss: () -> Unit) {
    val scale = remember(win.id) { Animatable(0.55f) }
    val glow = remember(win.id) { Animatable(0f) }

    LaunchedEffect(win.id) {
        launch { scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
        launch { glow.animateTo(1f, tween(durationMillis = 400)) }
        delay(LUCKY_WIN_ORB_VISIBLE_MS)
        onDismiss()
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        // Halo: soft blue glow around the orb.
        Box(
            modifier = Modifier
                .size(340.dp)
                .scale(scale.value)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF64B5F6).copy(alpha = 0.45f * glow.value),
                            Color(0xFF1E88E5).copy(alpha = 0.18f * glow.value),
                            Color.Transparent,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            // The orb itself: deep blue, gold rim.
            Box(
                modifier = Modifier
                    .size(260.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF90CAF9),
                                Color(0xFF1E88E5),
                                Color(0xFF0D47A1),
                                Color(0xFF002171),
                            ),
                        ),
                    )
                    .border(
                        3.dp,
                        VybeDColors.GoldBright.copy(alpha = 0.9f * glow.value),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) {
                    Text(
                        text = "Win ${win.winCoins}",
                        color = VybeDColors.GoldBright,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${formatWinOrbMultiplierText(win.multiplier)} Times",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
