package com.vybed.app.ui.games

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Local Ludo board — Phase 8 follow-up (Games gaps).
 *
 * Exact port of Flutter `screens/local_ludo_screen.dart` (LocalLudoScreen
 * + `_BoardPainter`) over [LocalLudoGame]: pass-and-play on one device,
 * 2 players (red vs yellow) or 4 players. The board is a native Compose
 * Canvas (15x15 grid, 52 track cells, home lanes, token numbers) — the
 * same cells, homes, lanes and safe squares as Flutter. Free local game:
 * no coins, no wallet changes. The SERVER Ludo board is a different game
 * (needs the backend) and stays on the H5 page in Game Rooms.
 */
@Composable
fun LocalLudoScreen(playerCount: Int, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val game = remember(playerCount) { LocalLudoGame(playerCount = playerCount) }
    var tick by remember { mutableIntStateOf(0) }

    fun refresh() {
        tick++
    }

    // ---- F14 (2026-12-09): opaque — the transparent Scaffold let the
    // room behind show through (room title "210" + icons + "Empty" seat
    // row overlapped the board). PurpleDeep is fully opaque (0xFF1E0B33).
    Scaffold(
        containerColor = VybeDColors.PurpleDeep,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Ludo • $playerCount players",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = {
                    navGuard.tryNavigate {
                        game.reset()
                        refresh()
                    }
                }) {
                    Icon(
                        imageVector = Icons.Default.RestartAlt,
                        contentDescription = "Restart game",
                        tint = VybeDColors.Gold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(12.dp),
            ) {
                Text(
                    text = "Free local pass-and-play • no coins or wallet changes",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Pass the device after each turn. Roll a 6 to bring a token out of home.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // ---- Board (keyed by tick so every move repaints) ----
            key(tick) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                ) {
                    drawLudoBoard(game, size.minDimension)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ---- Player chips ----
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (player in game.players) {
                    val finished = game.tokens[player].orEmpty().count { it.isFinished }
                    val active = player == game.currentPlayer && game.winner == null
                    Text(
                        text = "${LocalLudoGame.label(player)} • $finished/4",
                        color = if (active) Color.Black else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (active) ludoColor(player)
                                else ludoColor(player).copy(alpha = 0.35f),
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ---- Status + dice + move ----
            Card(
                colors = CardDefaults.cardColors(containerColor = VybeDColors.PurpleMid),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = game.status,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    val rolled = game.rolled
                    if (rolled != null) {
                        Text(text = "🎲  $rolled", fontSize = 36.sp)
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Button(
                        onClick = {
                            navGuard.tryNavigate {
                                game.roll()
                                refresh()
                            }
                        },
                        enabled = rolled == null && game.winner == null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VybeDColors.Gold,
                            contentColor = Color.Black,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(imageVector = Icons.Default.Casino, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Roll dice", fontWeight = FontWeight.Bold)
                    }
                    if (rolled != null && game.winner == null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Choose a movable token",
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (index in game.movableIndexes) {
                                OutlinedButton(
                                    onClick = {
                                        navGuard.tryNavigate {
                                            game.move(index)
                                            refresh()
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Token ${index + 1}", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        if (game.movableIndexes.isEmpty()) {
                            Text(
                                text = "No movable token — turn passes.",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    if (game.winner != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                navGuard.tryNavigate {
                                    game.reset()
                                    refresh()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VybeDColors.Gold,
                                contentColor = Color.Black,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Play again", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))

            // ---- Per-player token list ----
            for (player in game.players) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = VybeDColors.PurpleMid),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(36.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(ludoColor(player)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = LocalLudoGame.label(player).take(1),
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = LocalLudoGame.label(player),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = game.tokens[player].orEmpty().joinToString("  •  ") { token ->
                                    when {
                                        token.isFinished -> "✓"
                                        token.isHome -> "Home"
                                        token.progress < 52 -> "Track ${token.progress + 1}/52"
                                        else -> "Lane ${token.progress - 51}/6"
                                    }
                                },
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = "${game.tokens[player].orEmpty().count { it.isFinished }}/4",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** Player-count chooser shown before the local Ludo board opens. */
@Composable
fun LudoPlayerChooser(navGuard: NavGuard, onPick: (Int) -> Unit, onBack: () -> Unit) {
    BackHandler { onBack() }
    // F14 (2026-12-09): opaque, same reason as LocalLudoScreen above —
    // the chooser is the same overlay over the room.
    Scaffold(containerColor = VybeDColors.PurpleDeep) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Ludo",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "How many players?",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Pass-and-play on this device — free, no coins involved.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { navGuard.tryNavigate { onPick(2) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("2 Players — Red vs Yellow", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { navGuard.tryNavigate { onPick(4) } },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("4 Players — Red, Green, Yellow, Blue", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/** Player colours (Flutter `_colors`). */
fun ludoColor(player: LudoPlayer): Color = when (player) {
    LudoPlayer.RED -> Color(0xFFE5484D)
    LudoPlayer.GREEN -> Color(0xFF31B46C)
    LudoPlayer.YELLOW -> Color(0xFFF2C94C)
    LudoPlayer.BLUE -> Color(0xFF3C82F6)
}

/** The 52 track cells, in order (Flutter `_BoardPainter._cells`). */
private val LUDO_TRACK_CELLS: List<Offset> = listOf(
    Offset(1f, 6f), Offset(2f, 6f), Offset(3f, 6f), Offset(4f, 6f), Offset(5f, 6f),
    Offset(6f, 5f), Offset(6f, 4f), Offset(6f, 3f), Offset(6f, 2f), Offset(6f, 1f),
    Offset(6f, 0f), Offset(7f, 0f), Offset(8f, 0f),
    Offset(8f, 1f), Offset(8f, 2f), Offset(8f, 3f), Offset(8f, 4f), Offset(8f, 5f),
    Offset(9f, 6f), Offset(10f, 6f), Offset(11f, 6f), Offset(12f, 6f), Offset(13f, 6f),
    Offset(14f, 6f), Offset(14f, 7f), Offset(14f, 8f),
    Offset(13f, 8f), Offset(12f, 8f), Offset(11f, 8f), Offset(10f, 8f), Offset(9f, 8f),
    Offset(8f, 9f), Offset(8f, 10f), Offset(8f, 11f), Offset(8f, 12f), Offset(8f, 13f),
    Offset(8f, 14f), Offset(7f, 14f), Offset(6f, 14f),
    Offset(6f, 13f), Offset(6f, 12f), Offset(6f, 11f), Offset(6f, 10f), Offset(6f, 9f),
    Offset(5f, 8f), Offset(4f, 8f), Offset(3f, 8f), Offset(2f, 8f), Offset(1f, 8f),
    Offset(0f, 8f), Offset(0f, 7f), Offset(0f, 6f),
)

/** Home-lane cells per player (Flutter `laneColors`). */
private val LUDO_HOME_LANES: Map<LudoPlayer, List<Offset>> = mapOf(
    LudoPlayer.RED to (1..6).map { Offset(it.toFloat(), 7f) },
    LudoPlayer.GREEN to (1..6).map { Offset(7f, it.toFloat()) },
    LudoPlayer.YELLOW to (13 downTo 8).map { Offset(it.toFloat(), 7f) },
    LudoPlayer.BLUE to (13 downTo 8).map { Offset(7f, it.toFloat()) },
)

/**
 * The board painter — direct port of Flutter `_BoardPainter.paint`:
 * cream board, coloured home corners, safe cells in light blue, home
 * lanes tinted, centre square, tokens as coloured circles with numbers.
 */
fun DrawScope.drawLudoBoard(game: LocalLudoGame, side: Float) {
    val cell = side / 15f
    drawRoundRect(
        color = Color(0xFFF7F0DF),
        topLeft = Offset.Zero,
        size = Size(side, side),
        cornerRadius = CornerRadius(18f, 18f),
    )

    val homes: Map<LudoPlayer, Rect> = mapOf(
        LudoPlayer.RED to Rect(0f, 0f, 6 * cell, 6 * cell),
        LudoPlayer.GREEN to Rect(9 * cell, 0f, 6 * cell, 6 * cell),
        LudoPlayer.YELLOW to Rect(9 * cell, 9 * cell, 6 * cell, 6 * cell),
        LudoPlayer.BLUE to Rect(0f, 9 * cell, 6 * cell, 6 * cell),
    )
    for ((player, rect) in homes) {
        drawRoundRect(
            color = ludoColor(player).copy(alpha = 0.22f),
            topLeft = Offset(rect.left + cell * 0.18f, rect.top + cell * 0.18f),
            size = Size(rect.width - cell * 0.36f, rect.height - cell * 0.36f),
            cornerRadius = CornerRadius(cell, cell),
        )
        val inner = Rect(
            rect.left + cell * 1.25f,
            rect.top + cell * 1.25f,
            rect.right - cell * 1.25f,
            rect.bottom - cell * 1.25f,
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(inner.left, inner.top),
            size = Size(inner.width, inner.height),
            cornerRadius = CornerRadius(cell * 0.45f, cell * 0.45f),
        )
    }

    val safeCells = setOf(0, 8, 13, 21, 26, 34, 39, 47)
    for (i in LUDO_TRACK_CELLS.indices) {
        val point = LUDO_TRACK_CELLS[i]
        drawRoundRect(
            color = if (i in safeCells) Color(0xFF50D8FF) else Color.White,
            topLeft = Offset(point.x * cell + 1f, point.y * cell + 1f),
            size = Size(cell - 2f, cell - 2f),
            cornerRadius = CornerRadius(cell * 0.12f, cell * 0.12f),
        )
    }
    for ((player, lane) in LUDO_HOME_LANES) {
        for (point in lane) {
            drawRect(
                color = ludoColor(player).copy(alpha = 0.34f),
                topLeft = Offset(point.x * cell + 1f, point.y * cell + 1f),
                size = Size(cell - 2f, cell - 2f),
            )
        }
    }
    val centerPath = Path().apply {
        moveTo(6 * cell, 6 * cell)
        lineTo(9 * cell, 6 * cell)
        lineTo(9 * cell, 9 * cell)
        lineTo(6 * cell, 9 * cell)
        close()
    }
    drawPath(centerPath, Color(0xFFDDD2BC))

    val textPaint = Paint().apply {
        color = android.graphics.Color.WHITE
        textSize = maxOf(7f, cell * 0.3f)
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    for (player in game.players) {
        val list = game.tokens[player].orEmpty()
        for (i in list.indices) {
            val token = list[i]
            val point: Offset = when {
                token.isHome -> {
                    val home = homes[player]!!
                    val slots = listOf(
                        Offset(2f, 2f), Offset(4f, 2f), Offset(2f, 4f), Offset(4f, 4f),
                    )
                    val slot = slots[i]
                    Offset((home.left / cell + slot.x) * cell, (home.top / cell + slot.y) * cell)
                }
                token.progress < 52 -> {
                    val index = (LocalLudoGame.OFFSETS[player]!! + token.progress) % 52
                    val c = LUDO_TRACK_CELLS[index]
                    Offset((c.x + 0.5f) * cell, (c.y + 0.5f) * cell)
                }
                else -> {
                    val lane = LUDO_HOME_LANES[player]!!
                    val c = lane[token.progress - 52]
                    Offset((c.x + 0.5f) * cell, (c.y + 0.5f) * cell)
                }
            }
            val color = ludoColor(player)
            drawCircle(color = color, radius = cell * 0.28f, center = point)
            drawCircle(
                color = Color.White,
                radius = cell * 0.28f,
                center = point,
                style = Stroke(width = maxOf(1f, cell * 0.06f)),
            )
            textPaint.color = if (player == LudoPlayer.YELLOW) {
                android.graphics.Color.BLACK
            } else {
                android.graphics.Color.WHITE
            }
            drawContext.canvas.nativeCanvas.drawText(
                "${i + 1}",
                point.x,
                point.y + textPaint.textSize * 0.35f,
                textPaint,
            )
        }
    }
}
