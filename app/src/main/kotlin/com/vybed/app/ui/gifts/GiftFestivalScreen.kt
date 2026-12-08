package com.vybed.app.ui.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.party.RoomItem
import com.vybed.app.ui.party.placeholderRooms
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Gift Festival screen — LOCAL ONLY.
 *
 * Flutter parity (`screens/gifts_screen.dart`): title "Gift Festival",
 * the same 10 category chips (Popular, Normal, Gift Box, Lucky, CP,
 * Country, Luxury, Backpack, Exclusive, Custom), a gift grid, search,
 * and a send flow.
 *
 * Catalogue comes from [GiftCatalogKt] ([allGifts] / [giftsForCategory]).
 * Tap a gift → pick a room (local placeholder rooms from
 * [placeholderRooms]) → pick a recipient (placeholder seated users:
 * the room owner + Ara, Rio, Mia, Zed) → Send. Send cuts coins via
 * [AppState.adjustCoins] and records a [WalletTx]; nothing is sent
 * anywhere. Refresh re-loads the catalogue (local, instant).
 */
@Composable
fun GiftFestivalScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val coins by appState.coins.collectAsState()

    var category by remember { mutableStateOf(GiftCategory.POPULAR) }
    var query by remember { mutableStateOf("") }
    var catalogueVersion by remember { mutableStateOf(0) }
    var sendTarget by remember { mutableStateOf<GiftItem?>(null) }

    // Recomputed on category change, search change, or Refresh tap.
    val gifts = remember(category, query, catalogueVersion) {
        val base = if (query.isBlank()) {
            giftsForCategory(category)
        } else {
            allGifts().filter { it.name.contains(query, ignoreCase = true) }
        }
        base
    }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    text = "Gift Festival",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "🪙 ${"%,d".format(coins)}",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = {
                    catalogueVersion++
                    notice("Catalogue refreshed (local only).")
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh catalogue",
                        tint = Color.White,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ---- Search ----
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search gifts") },
                placeholder = { Text("Rose, Crown, Rocket…") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))

            // ---- 10 category chips ----
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(GiftCategory.entries) { cat ->
                    val selected = cat == category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleMid,
                            )
                            .clickable { category = cat }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = cat.label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            // ---- 3-column gift grid ----
            if (gifts.isEmpty()) {
                Text(
                    text = if (query.isBlank()) "No gifts in this category."
                    else "No gifts match \"$query\".",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 16.dp),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(gifts) { gift ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .clickable { sendTarget = gift }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.size(58.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = gift.emoji,
                                    fontSize = 38.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            // R4 F10: names wrap instead of cutting off —
                            // the longest catalogue names are 23 chars
                            // ("Ultimate Royal Universe",
                            // "Diamond Universe Throne"); the 3-column
                            // tiles are wide enough for 2 lines at 11 sp
                            // even on a 360 dp phone.
                            Text(
                                text = gift.name,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp,
                            )
                            Text(
                                text = "${"%,d".format(gift.coinCost)} coins",
                                color = VybeDColors.Gold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            )
                            if (gift.vipLevel > 0) {
                                Text(
                                    text = "VIP ${gift.vipLevel}",
                                    color = VybeDColors.GoldBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Send dialog: room → recipient → Send ----
    sendTarget?.let { gift ->
        SendGiftDialog(
            gift = gift,
            coins = coins,
            onSend = { room, recipient ->
                if (appState.adjustCoins(-gift.coinCost)) {
                    appState.addTransaction(
                        label = "Gift sent: ${gift.name} to $recipient in ${room.name}",
                        coinsDelta = -gift.coinCost,
                        diamondsDelta = 0L,
                    )
                    sendTarget = null
                    notice("Gift sent (local only).")
                } else {
                    notice("Not enough coins.")
                }
            },
            onDismiss = { sendTarget = null },
        )
    }
}

/**
 * Placeholder seated users for a room (local only): the room owner
 * plus the placeholder guests used across the app (Ara, Rio, Mia,
 * Zed). No backend — these are the same placeholder names the room
 * screens seat locally.
 */
private fun placeholderSeatedUsers(room: RoomItem): List<String> =
    listOf(room.ownerName, "Ara", "Rio", "Mia", "Zed").distinct()

@Composable
private fun SendGiftDialog(
    gift: GiftItem,
    coins: Long,
    onSend: (RoomItem, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var room by remember { mutableStateOf<RoomItem?>(null) }
    var recipient by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "${gift.emoji} ${gift.name}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column {
                Text(
                    text = "${"%,d".format(gift.coinCost)} coins  ·  Your balance: ${"%,d".format(coins)} coins",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                if (coins < gift.coinCost) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Not enough coins for this gift.",
                        color = VybeDColors.Danger,
                        fontSize = 13.sp,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text("Choose a room", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(6.dp))
                placeholderRooms().forEach { candidate ->
                    val selected = candidate == room
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (selected) VybeDColors.Gold.copy(alpha = 0.25f)
                                else VybeDColors.PurpleMid,
                            )
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) VybeDColors.Gold else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable {
                                room = candidate
                                recipient = null
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(candidate.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                "${candidate.ownerName} · ${candidate.online} online",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
                room?.let { chosen ->
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Choose a recipient", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(6.dp))
                    placeholderSeatedUsers(chosen).forEach { name ->
                        val selected = name == recipient
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) VybeDColors.Gold.copy(alpha = 0.25f)
                                    else VybeDColors.PurpleMid,
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) VybeDColors.Gold else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .clickable { recipient = name }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val chosenRoom = room
                    val chosenRecipient = recipient
                    if (chosenRoom != null && chosenRecipient != null) {
                        onSend(chosenRoom, chosenRecipient)
                    }
                },
                enabled = room != null && recipient != null && coins >= gift.coinCost,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                    disabledContainerColor = VybeDColors.PurpleMid,
                    disabledContentColor = VybeDColors.Muted,
                ),
            ) {
                Text("Send", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
    )
}
