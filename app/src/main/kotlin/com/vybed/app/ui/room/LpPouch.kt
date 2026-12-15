package com.vybed.app.ui.room

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/**
 * LP (Red Pocket) luxury money pouch — approved preview v6 jaisa:
 * gehra laal velvet bag, bandha gathered munh, sunehri dori + ruby
 * gaanth + tassel, aas-paas gold coins, beech me gold LP medallion.
 * Pure Canvas, koi image/demo nahi.
 */
@Composable
fun LpPouchArt(modifier: Modifier = Modifier, size: Dp = 84.dp) {
    Canvas(modifier = modifier.size(size)) {
        val s = this.size.minDimension / 210f
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f + 6f * s
        fun p(dx: Float, dy: Float) = Offset(cx + dx * s, cy + dy * s)
        val gold = Color(0xFFFFC94D)
        val goldLight = Color(0xFFFFF0B4)
        val goldDark = Color(0xFFBE7300)
        val red = Color(0xFFDE1E34)
        val redDark = Color(0xFF7A0519)

        // Sunehri glow
        listOf(104f to 0.10f, 84f to 0.16f, 66f to 0.22f).forEach { (r, a) ->
            drawCircle(Color(0xFFFFB923).copy(alpha = a), r * s, p(0f, 0f))
        }
        drawCircle(gold.copy(alpha = 0.45f), 88f * s, p(0f, 0f), style = Stroke(2f * s))

        fun coin(dx: Float, dy: Float, r: Float, label: Float = 20f) {
            drawCircle(Color(0xFFFFC42D), r * s, p(dx, dy))
            drawCircle(goldLight, r * s, p(dx, dy), style = Stroke(2f * s))
            drawCircle(goldDark, r * 0.62f * s, p(dx, dy), style = Stroke(2f * s))
            drawContext.canvas.nativeCanvas.drawText(
                "$", cx + dx * s, cy + dy * s + label * s * 0.36f,
                Paint().apply {
                    color = android.graphics.Color.rgb(150, 85, 0)
                    textSize = label * s
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                    isAntiAlias = true
                },
            )
        }
        // Peeche sunehre sikke
        coin(-66f, -34f, 14f); coin(66f, -38f, 15f)
        coin(-72f, 22f, 12f); coin(72f, 18f, 13f)
        coin(-60f, 54f, 11f); coin(60f, 54f, 11f)

        // Phoola hua velvet bag body (gradient)
        val body = Path().apply {
            for (i in 0..72) {
                val t = i / 72f * 2f * Math.PI.toFloat()
                val rx = if (sin(t) > -0.25f) 58f else 44f
                val pt = p(cos(t) * rx, 20f + sin(t) * 56f)
                if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
            }
            close()
        }
        drawPath(
            body,
            Brush.verticalGradient(
                listOf(Color(0xFFEB1C37), Color(0xFF8C0A20)),
                startY = cy - 40f * s, endY = cy + 80f * s,
            ),
        )
        drawPath(body, gold, style = Stroke(5f * s))
        // Velvet fold lines
        listOf(-38f, -20f, 20f, 38f).forEach { dx ->
            drawArc(
                redDark.copy(alpha = 0.75f), 300f, 120f, false,
                topLeft = p(dx - 17f, -22f), size = Size(34f * s, 94f * s),
                style = Stroke(3f * s),
            )
            drawArc(
                Color(0xFFFF7882).copy(alpha = 0.45f), 305f, 110f, false,
                topLeft = p(dx - 13f, -18f), size = Size(26f * s, 86f * s),
                style = Stroke(2f * s),
            )
        }
        // Sunehri kadhai dots
        listOf(-44f to 8f, -46f to 34f, 44f to 8f, 46f to 34f, -30f to 60f, 30f to 60f)
            .forEach { (dx, dy) -> drawCircle(Color(0xFFFFD75A), 4f * s, p(dx, dy)) }
        // Niche sunehri patti + gems
        drawArc(
            Color(0xFFFFBE28), 25f, 130f, false,
            topLeft = p(-52f, -6f), size = Size(104f * s, 84f * s),
            style = Stroke(7f * s),
        )
        listOf(
            Triple(-34f, 58f, Color(0xFF00DCC8)),
            Triple(0f, 70f, Color(0xFFFF465A)),
            Triple(34f, 58f, Color(0xFF5AAACE)),
        ).forEach { (dx, dy, col) ->
            val gem = Path().apply {
                moveTo(cx + dx * s, cy + (dy - 9f) * s)
                lineTo(cx + (dx + 8f) * s, cy + dy * s)
                lineTo(cx + dx * s, cy + (dy + 9f) * s)
                lineTo(cx + (dx - 8f) * s, cy + dy * s)
                close()
            }
            drawPath(gem, col)
            drawPath(gem, goldLight, style = Stroke(1.5f * s))
        }
        // Upar bandha gathered munh
        listOf(-34f to 34f, -22f to 50f, -9f to 58f, 5f to 58f, 18f to 50f, 31f to 36f)
            .forEach { (dx, hh) ->
                drawOval(
                    red, topLeft = p(dx - 13f, -30f - hh),
                    size = Size(26f * s, (hh + 6f) * s),
                )
                drawOval(
                    gold, topLeft = p(dx - 13f, -30f - hh),
                    size = Size(26f * s, (hh + 6f) * s), style = Stroke(2f * s),
                )
                drawLine(
                    redDark.copy(alpha = 0.8f), p(dx, -26f - hh), p(dx, -30f),
                    strokeWidth = 2f * s, cap = StrokeCap.Round,
                )
            }
        // Munh se jhaankte sikke
        coin(-16f, -66f, 13f, 17f); coin(14f, -70f, 15f, 17f); coin(0f, -80f, 12f, 17f)
        // Moti sunehri dori
        drawRoundRect(
            Color(0xFFFFBE28), topLeft = p(-40f, -44f),
            size = Size(80f * s, 22f * s),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f * s),
        )
        drawRoundRect(
            goldLight, topLeft = p(-40f, -44f),
            size = Size(80f * s, 22f * s),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(11f * s),
            style = Stroke(2f * s),
        )
        var dx = -34f
        while (dx <= 34f) {
            drawLine(goldDark, p(dx, -43f), p(dx + 5f, -23f), strokeWidth = 2f * s)
            dx += 9f
        }
        // Latke tassel (dori ke dono side)
        listOf(-1f, 1f).forEach { side ->
            val x1 = side * 48f
            drawLine(gold, p(side * 10f, -30f), p(x1, -4f), strokeWidth = 5f * s, cap = StrokeCap.Round)
            drawCircle(Color(0xFFFFD746), 9f * s, p(x1, -4f))
            drawCircle(goldLight, 9f * s, p(x1, -4f), style = Stroke(2f * s))
            listOf(-6f, 0f, 6f).forEach { k ->
                drawLine(
                    Color(0xFFFFBE28), p(x1 + k, 3f), p(x1 + k * 1.7f, 24f),
                    strokeWidth = 3f * s, cap = StrokeCap.Round,
                )
            }
        }
        // Ruby gaanth
        drawCircle(Color(0xFFFFD746), 14f * s, p(0f, -32f))
        drawCircle(Color(0xFFAA6400), 14f * s, p(0f, -32f), style = Stroke(2f * s))
        val ruby = Path().apply {
            moveTo(cx, cy - 41f * s); lineTo(cx + 8f * s, cy - 32f * s)
            lineTo(cx, cy - 23f * s); lineTo(cx - 8f * s, cy - 32f * s); close()
        }
        drawPath(ruby, Color(0xFFDC143C))
        drawPath(ruby, goldLight, style = Stroke(1.5f * s))
        // Chota crown + bada LP medallion
        listOf(-14f, 0f, 14f).forEach { cdx ->
            val spike = Path().apply {
                moveTo(cx + (cdx - 7f) * s, cy - 2f * s)
                lineTo(cx + cdx * s, cy - 16f * s)
                lineTo(cx + (cdx + 7f) * s, cy - 2f * s); close()
            }
            drawPath(spike, Color(0xFFFFCD3C))
            drawPath(spike, goldLight, style = Stroke(1.5f * s))
        }
        drawRoundRect(
            Color(0xFFFFCD3C), topLeft = p(-24f, -7f),
            size = Size(48f * s, 13f * s),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * s),
        )
        drawCircle(Color(0xFFFFCD3C), 30f * s, p(0f, 32f))
        drawCircle(goldLight, 30f * s, p(0f, 32f), style = Stroke(4f * s))
        drawCircle(goldDark, 22f * s, p(0f, 32f), style = Stroke(3f * s))
        for (a in 0 until 360 step 30) {
            val rad = Math.toRadians(a.toDouble())
            drawCircle(
                Color(0xFFAA6400), 2.5f * s,
                p((26f * cos(rad)).toFloat(), 32f + (26f * sin(rad)).toFloat()),
            )
        }
        drawContext.canvas.nativeCanvas.drawText(
            "LP", cx, cy + 32f * s + 10f * s,
            Paint().apply {
                color = android.graphics.Color.rgb(140, 70, 0)
                textSize = 28f * s
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            },
        )
        // Velvet sheen + sparkles
        drawOval(
            Color.White.copy(alpha = 0.16f), topLeft = p(-48f, -8f),
            size = Size(30f * s, 56f * s),
        )
        listOf(-76f to -62f, 76f to -58f, -78f to 52f, 78f to 56f, 0f to -98f)
            .forEach { (sx, sy) ->
                drawContext.canvas.nativeCanvas.drawText(
                    "✦", cx + sx * s, cy + sy * s + 8f * s,
                    Paint().apply {
                        color = android.graphics.Color.rgb(255, 235, 150)
                        textSize = 22f * s
                        textAlign = Paint.Align.CENTER
                        isAntiAlias = true
                    },
                )
            }
    }
}

/**
 * LP OPEN popup — screen ke beech me card, sirf OPEN button.
 * Bahar kahin bhi touch = popup gayab (bina claim). Card touch se
 * gayab nahi hota; OPEN touch = coins wallet me auto add.
 */
@Composable
fun LpOpenPopup(onDismiss: () -> Unit, onOpen: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF4A1226), Color(0xFF2E0A1E))),
                )
                .border(2.dp, Color(0xFFFFC94D), RoundedCornerShape(36.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { /* card touch: gayab nahi */ }
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LpPouchArt(size = 190.dp)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Lucky Pocket",
                color = Color(0xFFFFE18A),
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .width(190.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xFFFFBE28))
                    .border(2.dp, Color(0xFFFFF5BE), RoundedCornerShape(28.dp))
                    .clickable { onOpen() }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "OPEN",
                    color = Color(0xFF783C00),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
    }
}
