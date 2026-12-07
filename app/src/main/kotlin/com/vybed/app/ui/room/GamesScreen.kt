package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/** One game on the room games list. [h5Key] null = local mini-game. */
private data class RoomGame(
    val name: String,
    val detail: String,
    val glyph: String,
    val h5Key: String?,
)

private val RoomGames: List<RoomGame> = listOf(
    RoomGame("Ludo", "Classic board game", "\uD83C\uDFB2", "ludo"),
    RoomGame("Girls Party", "Pick the winning girl", "\uD83D\uDC83", "girls-party"),
    RoomGame("Greedy Girl", "Greedy girl rounds", "\uD83D\uDC83", "greedy-girl"),
    RoomGame("Fruit Party", "Spin the fruits — local", "\uD83C\uDF52", null),
)

/** Local fruit set for the Fruit Party mini-game. */
private val FruitPartyFruits: List<String> = listOf(
    "\uD83C\uDF4E", "\uD83C\uDF4A", "\uD83C\uDF47", "\uD83C\uDF52", "\uD83C\uDF53", "\uD83C\uDF51",
)

/**
 * Games screen — Phase 3 part B, LOCAL ONLY.
 *
 * Floating Games button in the room opens this local list. Ludo,
 * Girls Party and Greedy Girl open their H5 page (existing
 * [H5Screen] pattern, placeholder URLs until the backend lands).
 * Fruit Party is a small local mini-game: spin, match fruits, keep
 * a local score — no "comes later" notice anywhere.
 */
@Composable
fun GamesScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
) {
    var openH5Key by remember { mutableStateOf<String?>(null) }
    var fruitPartyOpen by remember { mutableStateOf(false) }

    val h5Key = openH5Key
    if (h5Key != null) {
        H5Screen(
            title = H5Pages.titleFor(h5Key),
            url = H5Pages.urlFor(h5Key),
            navGuard = navGuard,
            onBack = { openH5Key = null },
        )
        return
    }
    if (fruitPartyOpen) {
        FruitPartyScreen(onBack = { fruitPartyOpen = false })
        return
    }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Games",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(RoomGames) { game ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleCard)
                            .clickable {
                                if (game.h5Key != null) {
                                    openH5Key = game.h5Key
                                } else {
                                    fruitPartyOpen = true
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(text = game.glyph, fontSize = 30.sp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = game.name,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = game.detail,
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = null,
                            tint = VybeDColors.Gold,
                        )
                    }
                }
            }
        }
    }
}

/** Fruit Party — a small local spin game (no server, no coins). */
@Composable
private fun FruitPartyScreen(
    onBack: () -> Unit,
) {
    var fruits by remember { mutableStateOf(listOf("\uD83C\uDF4E", "\uD83C\uDF4A", "\uD83C\uDF47")) }
    var score by remember { mutableIntStateOf(0) }
    var spins by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf("Tap Spin to play!") }

    Scaffold(
        containerColor = Color.Transparent,
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(VybeDColors.PurpleDeep)
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Fruit Party",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(text = "Local game — just for fun, no coins.", color = VybeDColors.Muted, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                fruits.forEach { fruit ->
                    Text(
                        text = fruit,
                        fontSize = 56.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleCard)
                            .padding(12.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = result,
                color = VybeDColors.Gold,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Score: $score  •  Spins: $spins",
                color = Color.White,
                fontSize = 14.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = {
                    val rolled = List(3) { FruitPartyFruits.random() }
                    fruits = rolled
                    spins += 1
                    if (rolled.distinct().size == 1) {
                        score += 10
                        result = "Three of a kind! +10 points"
                    } else if (rolled.distinct().size == 2) {
                        score += 2
                        result = "A pair! +2 points"
                    } else {
                        result = "No match — spin again!"
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Spin", fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}
