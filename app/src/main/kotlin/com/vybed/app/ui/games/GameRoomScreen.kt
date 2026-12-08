package com.vybed.app.ui.games

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.gifts.allGifts
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Shared game room — Phase 6, LOCAL ONLY.
 *
 * One room where voice + chat + gifts + games live together
 * (Flutter `game_room_screen.dart` parity, local only): 8 seats to
 * sit/stand on, a mic mute toggle, local chat, a quick gift picker
 * (real local coins), and the room's game. The game opens as a 75%
 * overlay — the bottom 75% of the screen, the area above it
 * transparent so the room shows through (same rule as the room
 * games overlay). A Ludo room opens the native local board (2/4 players,
 * pass-and-play — the same board as the room Games tab); the SERVER
 * Ludo board (rooms, bets, live state) still needs the backend.
 */
@Composable
fun GameRoomScreen(
    room: GameRoom,
    appState: AppState,
    navGuard: NavGuard,
    onLeave: () -> Unit,
    onBack: () -> Unit,
) {
    val myName = appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You"
    var seated by remember { mutableStateOf(false) }
    var micMuted by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var messages by remember {
        mutableStateOf(
            listOf(
                "Host" to "Welcome to ${room.name}!",
                room.hostName to "Good luck everyone — the game starts soon.",
            ),
        )
    }
    var showGifts by remember { mutableStateOf(false) }
    var showGame by remember { mutableStateOf(false) }
    var showLudo by remember { mutableStateOf(false) }
    var ludoPlayers by remember { mutableStateOf<Int?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val coins by appState.coins.collectAsState()

    BackHandler {
        when {
            showGifts -> showGifts = false
            showGame -> showGame = false
            else -> onBack()
        }
    }

    val gameConfig = when (room.gameKey) {
        "girls-party" -> GIRLS_PARTY_CONFIG
        "greedy-girl" -> GREEDY_GIRL_CONFIG
        "fruit-party" -> FRUIT_PARTY_CONFIG
        else -> null
    }

    // ---- Ludo room: native local board (same as the room Games tab) ----
    if (showLudo) {
        val players = ludoPlayers
        if (players == null) {
            LudoPlayerChooser(
                navGuard = navGuard,
                onPick = { count -> ludoPlayers = count },
                onBack = { showLudo = false },
            )
        } else {
            LocalLudoScreen(
                playerCount = players,
                navGuard = navGuard,
                onBack = {
                    ludoPlayers = null
                    showLudo = false
                },
            )
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(VybeDColors.PurpleDeep)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ---- Header ----
            Row(
                modifier = Modifier.fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = room.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                    Text(
                        text = "${gameRoomGameName(room.gameKey)} • ${room.memberCount} members • Host: ${room.hostName}",
                        color = VybeDColors.Muted, fontSize = 12.sp,
                    )
                }
                Button(
                    onClick = onLeave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.PurpleCard, contentColor = Color.White,
                    ),
                ) { Text("Leave", fontWeight = FontWeight.Bold) }
            }

            // ---- Seats (8) ----
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val seats = listOf(room.hostName, "Ara", "Rio", "Mia", "Zed", "You", null, null)
                seats.forEach { name ->
                    val isMe = name == "You"
                    val occupied = name != null
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isMe && seated -> VybeDColors.Gold
                                        occupied -> VybeDColors.PurpleFallback
                                        else -> VybeDColors.PurpleCard
                                    },
                                )
                                .border(1.dp, VybeDColors.Gold.copy(alpha = 0.35f), CircleShape)
                                .clickable(enabled = isMe) { seated = !seated },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = when {
                                    isMe && seated -> "🎙"
                                    occupied -> name!!.first().uppercase()
                                    else -> "+"
                                },
                                color = if (isMe && seated) Color.Black else Color.White,
                                fontSize = 15.sp, fontWeight = FontWeight.Black,
                            )
                        }
                        Text(
                            text = when {
                                isMe -> if (seated) "You • on mic" else "You • tap to sit"
                                name != null -> name
                                else -> "Empty"
                            },
                            color = VybeDColors.Muted, fontSize = 9.sp, maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            // ---- Voice + games row ----
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { micMuted = !micMuted },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (micMuted) VybeDColors.PurpleCard else VybeDColors.Gold,
                        contentColor = if (micMuted) Color.White else Color.Black,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = if (micMuted) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = null, modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (micMuted) "Muted" else "Mic on", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { showGifts = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.PurpleCard, contentColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(imageVector = Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Gift", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = {
                        if (gameConfig != null) showGame = true else if (room.gameKey == "ludo") showLudo = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold, contentColor = Color.Black,
                    ),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(imageVector = Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play", fontWeight = FontWeight.ExtraBold)
                }
            }
            if (notice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = notice!!, color = Color(0xFFFF8A80), fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            // ---- Chat (local only — game-room chat is not saved) ----
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(messages) { (sender, text) ->
                    Text(
                        text = "$sender: $text",
                        color = if (sender == "Host") VybeDColors.Gold else Color.White,
                        fontSize = 13.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("Chat in this game room…", color = VybeDColors.Muted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = VybeDColors.Gold,
                        unfocusedBorderColor = VybeDColors.PurpleLight,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            messages = messages + (myName to draft.trim())
                            draft = ""
                        }
                    },
                ) {
                    Icon(imageVector = Icons.Default.Send, contentDescription = "Send", tint = VybeDColors.Gold)
                }
            }
            Text(
                text = "$coins coins (local only)",
                color = VybeDColors.Muted, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                textAlign = TextAlign.Center,
            )
        }

        // ---- Quick gift picker (bottom sheet) ----
        if (showGifts) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
                    .clickable { showGifts = false },
            )
            Column(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Text(text = "Send a gift", color = VybeDColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Black)
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = "To everyone in this game room (local only).", color = VybeDColors.Muted, fontSize = 12.sp)
                Spacer(modifier = Modifier.height(12.dp))
                val quickGifts = remember { allGifts().filter { it.coinCost in 100..100000 }.take(12) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                ) {
                    items(quickGifts) { gift ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(VybeDColors.PurpleCard)
                                .clickable {
                                    if (appState.adjustCoins(-gift.coinCost)) {
                                        appState.addTransaction(
                                            label = "Sent ${gift.name} in ${room.name}",
                                            coinsDelta = -gift.coinCost, diamondsDelta = 0L,
                                        )
                                        messages = messages + ("Host" to "$myName sent ${gift.name} ${gift.emoji} to the room!")
                                        notice = null
                                        showGifts = false
                                    } else {
                                        notice = "Not enough coins for ${gift.name}."
                                    }
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(text = gift.emoji, fontSize = 28.sp)
                            Text(text = gift.name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(text = "${gift.coinCost}", color = VybeDColors.Gold, fontSize = 10.sp)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Close",
                    color = VybeDColors.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.End).clickable { showGifts = false }.padding(6.dp),
                )
            }
        }

        // ---- Game as a 75% overlay: bottom 75%, area above transparent so the room shows through ----
        if (showGame && gameConfig != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.75f)
                        .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                        .background(VybeDColors.PurpleDeep)
                        .border(1.dp, VybeDColors.Gold.copy(alpha = 0.4f), RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)),
                ) {
                    BettingGameContent(
                        config = gameConfig,
                        appState = appState,
                        modifier = Modifier.weight(1f),
                        onClose = { showGame = false },
                    )
                }
            }
        }
    }
}
