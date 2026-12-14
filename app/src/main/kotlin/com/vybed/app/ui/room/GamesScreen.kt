package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.games.FruitPartyScreen
import com.vybed.app.ui.games.GameRoomsScreen
import com.vybed.app.ui.games.GirlsPartyScreen
import com.vybed.app.ui.games.GreedyGirlScreen
import com.vybed.app.ui.games.LocalLudoScreen
import com.vybed.app.ui.games.LudoPlayerChooser
import com.vybed.app.ui.h5.AviatorGameBridge
import com.vybed.app.ui.h5.Lucky777GameBridge
import com.vybed.app.ui.h5.MegaWheelGameBridge
import com.vybed.app.ui.h5.DragonTigerGameBridge
import com.vybed.app.ui.wallet.RechargeBottomSheet
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.h5.H5WebViewWarmUp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/** One game on the room games list. */
private data class RoomGame(
    val name: String,
    val detail: String,
    val glyph: String,
    /** Which opener this game uses. */
    val open: GameOpen,
)

private enum class GameOpen {
    LUDO_LOCAL, GIRLS_PARTY, GREEDY_GIRL, FRUIT_PARTY,
    LUCKY_NUMBER, LUCKY_POUCH, ROCKET, GAME_ROOMS,
    H5_GIRLS_PARTY, H5_GREEDY_GIRL,
    /** GCloud live games (2026-12-11) — shared H5 + live API. */
    H5_CHESS, H5_LUDO, H5_UNO,
    /** Aviator (2026-12-13) — shared H5 + window.a game bridge. */
    H5_AVIATOR,
    /** Lucky 777 (2026-12-14) — shared H5 + window.a game bridge. */
    H5_LUCKY777,
    /** Mega Wheel (2026-12-14) — shared H5 + window.a game bridge. */
    H5_MEGAWHEEL,
    /** Dragon Tiger (2026-12-14) — shared H5 + window.a game bridge. */
    H5_DRAGONTIGER,
}

private val RoomGames: List<RoomGame> = listOf(
    RoomGame("Ludo", "Classic board game", "\uD83C\uDFB2", GameOpen.LUDO_LOCAL),
    RoomGame("Chess", "Live — 6 variants, real server game", "\u265E", GameOpen.H5_CHESS),
    RoomGame("Ludo (live)", "Live board — bets 10k–2m", "\uD83C\uDFB2", GameOpen.H5_LUDO),
    RoomGame("Uno", "Live — 2–4 players", "\uD83C\uDCCF", GameOpen.H5_UNO),
    RoomGame("Girls Party", "Pick the winning girl — 35s rounds", "\uD83D\uDC83", GameOpen.GIRLS_PARTY),
    RoomGame("Greedy Girl", "Greedy girl rounds — 35s rounds", "\uD83D\uDC83", GameOpen.GREEDY_GIRL),
    RoomGame("Aviator", "Crash game — bet from 5,000 coins", "\u2708\uFE0F", GameOpen.H5_AVIATOR),
    RoomGame("Lucky 777", "Slot game — spin and win coins", "\uD83C\uDFA0", GameOpen.H5_LUCKY777),
    RoomGame("Mega Wheel", "Wheel game — bet from 5,000 coins", "\uD83C\uDFA1", GameOpen.H5_MEGAWHEEL),
    RoomGame("Dragon Tiger", "Card game — bet from 5,000 coins", "\uD83D\uDC09", GameOpen.H5_DRAGONTIGER),
    RoomGame("Fruit Party", "Spin the fruits — 30s rounds", "\uD83C\uDF52", GameOpen.FRUIT_PARTY),
    RoomGame("Lucky Number", "777 — 10 seats, 60s to join", "7\uFE0F\u20E3", GameOpen.LUCKY_NUMBER),
    RoomGame("Lucky Pouch", "Red pocket for the room", "\uD83E\uDDE7", GameOpen.LUCKY_POUCH),
    RoomGame("Rocket Launch", "Launch a rocket — reward chest", "\uD83D\uDE80", GameOpen.ROCKET),
    RoomGame("Game Rooms", "Voice + chat + gifts + games, one room", "\uD83C\uDFAE", GameOpen.GAME_ROOMS),
    RoomGame("Girls Party (web)", "H5 web version — 75% overlay over the room", "\uD83C\uDF10", GameOpen.H5_GIRLS_PARTY),
    RoomGame("Greedy Girl (web)", "H5 web version — 75% overlay over the room", "\uD83C\uDF10", GameOpen.H5_GREEDY_GIRL),
)

/**
 * Games hub — Phase 6, LOCAL ONLY.
 *
 * Every game is reachable from the floating Games button (and the
 * room tools): Ludo is the native local board (2 or 4 players,
 * pass-and-play, Phase 8 follow-up — the server Ludo board still lives
 * on the H5 page in Game Rooms); Girls Party, Greedy Girl and
 * Fruit Party are native local games with the exact settled round
 * rules (35s / 35s / 30s, light spin, 5s popup, last-7 always
 * shown, midnight round restart); Lucky Number, Lucky Pouch and
 * Rocket open as bottom sheets on this hub; Game Rooms opens the
 * lobby. Every entry opens a real screen — no dead taps, no
 * "comes later" notice anywhere.
 *
 * GCloud live games (2026-12-11): Chess, Ludo (live) and Uno open
 * the shared H5 pages on the live GCloud API, full-screen over the
 * room — Chess via its lobby (room + user), Ludo board directly
 * (room ke andar sirf board), Uno via its lobby (user). The local
 * Ludo / Girls Party / Greedy Girl / Fruit Party games above are
 * NOT replaced — the live entries sit beside them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
    navGuard: NavGuard,
    appState: AppState,
    viewModel: RoomViewModel,
    onBack: () -> Unit,
    onNotice: (String) -> Unit = {},
    /** Room id for the live H5 boards (internal id, e.g. "10000001"). */
    roomId: String = "",
    /**
     * Ludo banner room-open: the H5 banner popup's Confirm sends
     * `{action:'open',target:'room',roomId}` through `DvxBanners`;
     * the caller leaves this room and enters that one (already
     * confirmed in H5 — no second dialog).
     */
    onOpenRoomById: ((String) -> Unit)? = null,
) {
    var open by remember { mutableStateOf<GameOpen?>(null) }
    // Warm the WebView engine now (games list), so tapping an H5
    // game does not pay first-WebView Chromium init on open.
    val warmContext = LocalContext.current
    LaunchedEffect(Unit) { H5WebViewWarmUp.warm(warmContext) }
    var ludoPlayers by remember { mutableStateOf<Int?>(null) }
    // H5 game overlay (Batch 2 part 4): the web version of a game
    // plays in the 75% bottom overlay over the room (Flutter
    // `room_screen.dart:13617`), not as a full screen.
    var h5Overlay by remember { mutableStateOf<String?>(null) }
    // GCloud live game (2026-12-11): full-screen H5 page — (page
    // key + URL params). Chess opens its lobby (room + user, the
    // lobby routes to the board); Ludo opens the board directly
    // (room ke andar sirf board); Uno opens its lobby (user, the
    // lobby creates / joins the table code).
    var h5Full by remember { mutableStateOf<Pair<String, Map<String, String>>?>(null) }
    // Local user id for the live game URLs (null = page without user).
    val userId by appState.userId.collectAsState()

    // Aviator bridge (window.a): one per hub, rides AppState's
    // backend client + wallet. Only handed to the aviator page.
    val aviatorBridge = remember(appState) { AviatorGameBridge(appState) }

    // Lucky 777 bridge (window.a): same pattern. `open_recharge`
    // flips this state and the recharge bottom sheet slides up
    // DIRECTLY over the game — no full page, no confirm popup
    // in between (Mr. Wrong, 2026-12-14).
    val showRechargeSheet = remember { mutableStateOf(false) }
    val lucky777Bridge = remember(appState) {
        Lucky777GameBridge(appState) { showRechargeSheet.value = true }
    }

    // Mega Wheel bridge (window.a): same pattern, same direct
    // recharge bottom sheet over the game.
    val megawheelBridge = remember(appState) {
        MegaWheelGameBridge(appState) { showRechargeSheet.value = true }
    }

    // Dragon Tiger bridge (window.a): same pattern, same direct
    // recharge bottom sheet over the game.
    val dragontigerBridge = remember(appState) {
        DragonTigerGameBridge(appState) { showRechargeSheet.value = true }
    }

    val fullGame = h5Full
    if (fullGame != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            H5Screen(
            title = H5Pages.titleFor(fullGame.first),
            url = H5Pages.urlFor(fullGame.first, fullGame.second),
            navGuard = navGuard,
            onBack = {
                showRechargeSheet.value = false
                h5Full = null
            },
            // Banner bridge only on the Ludo pages (board + lobby).
            onOpenRoomById = if (fullGame.first.startsWith("ludo")) {
                onOpenRoomById
            } else {
                null
            },
            aviatorBridge = if (fullGame.first == "aviator") {
                aviatorBridge
            } else {
                null
            },
            lucky777Bridge = if (fullGame.first == "lucky777") {
                lucky777Bridge
            } else {
                null
            },
            megawheelBridge = if (fullGame.first == "megawheel") {
                megawheelBridge
            } else {
                null
            },
            dragontigerBridge = if (fullGame.first == "dragontiger") {
                dragontigerBridge
            } else {
                null
            },
        )
        // Recharge bottom sheet over the game (open_recharge):
        // slides up from the bottom, swipe/scrim/back closes just
        // the sheet and the game stays right there.
        if (showRechargeSheet.value) {
            RechargeBottomSheet(
                onDismiss = { showRechargeSheet.value = false },
            )
        }
        }
        return
    }

    BackHandler(enabled = open == GameOpen.LUCKY_NUMBER || open == GameOpen.LUCKY_POUCH || open == GameOpen.ROCKET) { open = null }

    when (open) {
        GameOpen.LUDO_LOCAL -> {
            val players = ludoPlayers
            if (players == null) {
                LudoPlayerChooser(
                    navGuard = navGuard,
                    onPick = { count -> ludoPlayers = count },
                    onBack = { open = null },
                )
            } else {
                LocalLudoScreen(
                    playerCount = players,
                    navGuard = navGuard,
                    onBack = {
                        ludoPlayers = null
                        open = null
                    },
                )
            }
            return
        }
        GameOpen.GIRLS_PARTY -> {
            GirlsPartyScreen(appState = appState, onBack = { open = null })
            return
        }
        GameOpen.GREEDY_GIRL -> {
            GreedyGirlScreen(appState = appState, onBack = { open = null })
            return
        }
        GameOpen.FRUIT_PARTY -> {
            FruitPartyScreen(appState = appState, onBack = { open = null })
            return
        }
        GameOpen.GAME_ROOMS -> {
            GameRoomsScreen(appState = appState, onBack = { open = null })
            return
        }
        else -> {}
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                                    when (game.open) {
                                        GameOpen.H5_GIRLS_PARTY -> h5Overlay = "girls-party"
                                        GameOpen.H5_GREEDY_GIRL -> h5Overlay = "greedy-girl"
                                        // GCloud live games (2026-12-11):
                                        // full-screen H5 over the room.
                                        // No token — app-only (the pages
                                        // run on built-ins + the public
                                        // GCloud API; bets / gift-send /
                                        // wallet stay 503-gated server-side
                                        // until the backend connects).
                                        GameOpen.H5_CHESS -> h5Full = "chess-lobby" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        GameOpen.H5_LUDO -> h5Full = "ludo" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        GameOpen.H5_UNO -> h5Full = "uno-lobby" to mapOf(
                                            "user" to (userId ?: ""),
                                        )
                                        // Aviator (2026-12-13): full-screen
                                        // H5 over the room, same hub as
                                        // Greedy Girl / Girls Party; bets
                                        // ride the window.a bridge (app
                                        // auth), never a page token.
                                        GameOpen.H5_AVIATOR -> h5Full = "aviator" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        // Lucky 777 (2026-12-14): same
                                        // full-screen H5 + bridge as
                                        // Aviator, right after it.
                                        GameOpen.H5_LUCKY777 -> h5Full = "lucky777" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        // Mega Wheel (2026-12-14): same
                                        // full-screen H5 + bridge as
                                        // Lucky 777, right after it.
                                        GameOpen.H5_MEGAWHEEL -> h5Full = "megawheel" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        // Dragon Tiger (2026-12-14): same
                                        // full-screen H5 + bridge as
                                        // Mega Wheel, right after it.
                                        GameOpen.H5_DRAGONTIGER -> h5Full = "dragontiger" to mapOf(
                                            "room" to roomId,
                                            "user" to (userId ?: ""),
                                        )
                                        else -> open = game.open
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

        // ---- Bottom-sheet games (Lucky Number / Lucky Pouch / Rocket) ----
        // Part C, G10: a real ModalBottomSheet, not the old custom
        // overlay — swipe-down + scrim-tap + system-back all close
        // just the sheet (onDismissRequest), never the whole hub.
        // The BackHandler above is the same close, belt-and-braces.
        val sheetOpen = open
        if (sheetOpen == GameOpen.LUCKY_NUMBER ||
            sheetOpen == GameOpen.LUCKY_POUCH ||
            sheetOpen == GameOpen.ROCKET
        ) {
            ModalBottomSheet(
                onDismissRequest = { open = null },
                containerColor = VybeDColors.PurpleMid,
            ) {
                when (sheetOpen) {
                    GameOpen.LUCKY_NUMBER -> LuckyNumberSheet(
                        viewModel = viewModel,
                        onNotice = onNotice,
                        onClose = { open = null },
                    )
                    GameOpen.LUCKY_POUCH -> LuckyPouchSheet(
                        viewModel = viewModel,
                        onNotice = onNotice,
                        onClose = { open = null },
                    )
                    else -> RocketSheet(
                        viewModel = viewModel,
                        onNotice = onNotice,
                        onClose = { open = null },
                    )
                }
            }
        }

        // ---- H5 game overlay (75% bottom overlay over the room) ----
        // The web version of a party game plays here, over the room,
        // with the room still visible above it (Flutter
        // `room_screen.dart:13617`). The X in the H5 header closes
        // just the overlay, never the room.
        val overlayKey = h5Overlay
        if (overlayKey != null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                H5GameOverlay(
                    pageKey = overlayKey,
                    navGuard = navGuard,
                    onClose = { h5Overlay = null },
                )
            }
        }
    }
}
