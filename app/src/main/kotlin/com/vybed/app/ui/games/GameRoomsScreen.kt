package com.vybed.app.ui.games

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Game-room lobby — Phase 6, LOCAL ONLY.
 *
 * Lists the local game rooms (seeded one per game on first run),
 * creates a new one (name + game picker, joined at once), joins an
 * existing one, and leaves a joined one. Joining opens
 * [GameRoomScreen] — the shared game room with voice + chat + gifts
 * + games in one place. Everything is local (see [GameRoomStore]).
 */
@Composable
fun GameRoomsScreen(
    appState: AppState,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { GameRoomStore(context) }
    val rooms by store.rooms.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newGameKey by remember { mutableStateOf("girls-party") }
    var openRoom by remember { mutableStateOf<GameRoom?>(null) }
    val myName = appState.displayName.value?.takeIf { it.isNotBlank() } ?: "You"

    val room = openRoom
    if (room != null) {
        GameRoomScreen(
            room = room,
            appState = appState,
            navGuard = remember { com.vybed.app.ui.navigation.NavGuard() },
            onLeave = {
                store.leaveRoom(room.id)
                openRoom = null
            },
            onBack = { openRoom = null },
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().background(VybeDColors.PurpleDeep),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Text(
                text = "Game Rooms",
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showCreate = !showCreate }) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Create game room", tint = VybeDColors.Gold)
            }
        }

        if (showCreate) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(14.dp),
            ) {
                Text(text = "Create a game room", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Room name", color = VybeDColors.Muted, fontSize = 13.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = VybeDColors.Gold,
                        unfocusedBorderColor = VybeDColors.PurpleLight,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GAME_ROOM_GAMES.forEach { (key, label) ->
                        val selected = key == newGameKey
                        Text(
                            text = label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 11.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) VybeDColors.Gold else VybeDColors.PurpleMid)
                                .clickable { newGameKey = key }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val created = store.createRoom(newName.trim(), newGameKey, myName)
                        newName = ""
                        showCreate = false
                        openRoom = created
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold, contentColor = Color.Black,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Create & join", fontWeight = FontWeight.ExtraBold) }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(rooms) { gameRoom ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleCard)
                        .clickable {
                            if (!gameRoom.joined) store.joinRoom(gameRoom.id)
                            openRoom = store.roomById(gameRoom.id) ?: gameRoom
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(imageVector = Icons.Default.Casino, contentDescription = null, tint = VybeDColors.Gold, modifier = Modifier.width(28.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = gameRoom.name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${gameRoomGameName(gameRoom.gameKey)} • ${gameRoom.memberCount} members • Host: ${gameRoom.hostName}",
                            color = VybeDColors.Muted, fontSize = 12.sp,
                        )
                    }
                    if (gameRoom.joined) {
                        Text(
                            text = "Leave",
                            color = VybeDColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .clickable { store.leaveRoom(gameRoom.id) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    } else {
                        Text(
                            text = "Join",
                            color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.Gold)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Local game rooms — voice, chat, gifts and games in one room. No server yet.",
            color = VybeDColors.Muted, fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
    }
}
