package com.vybed.app.ui.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CoinsHistoryResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.WalletTx
import com.vybed.app.ui.gifts.BackpackScreen
import com.vybed.app.ui.gifts.GiftFestivalScreen
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Wallet detail screen — LOCAL ONLY by default, server-wired when a
 * client is attached (Batch 1e wiring).
 *
 * Dart parity (`screens/wallet_screen.dart` + `wallet_detail_screens.dart`):
 * balance card, recharge, transaction history.
 *
 * - Coins + diamonds: live from [AppState] flows (local only).
 * - "Recharge Gift Pack": opens a sheet with the 4 packs
 *   ($1/$2/$5/$10 = 8M/16M/40M/80M coins). NO purchase flow — every
 *   pack tap only shows "Coming soon"; Play Billing comes later.
 *   No money moves anywhere in this screen.
 * - Buy / Sell rows: "Coming soon" (same as the VybeD Wallet spec).
 * - "Gift Festival" row: opens [GiftFestivalScreen].
 * - "Backpack" row: opens [BackpackScreen].
 * - "Diamonds" row: opens [DiamondScreen].
 * - Transaction history: REAL rows from [AppState.transactions]
 *   (newest first). Empty state: "No transactions yet."
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was):
 * opening the screen refreshes balances from `wallet()` (via
 * [AppState.refreshWallet]) and loads the server coins history
 * (`coinsHistory`: sent gifts + seller receipts, shown as a
 * "Server history" section above the local list). The role-wallet
 * rows are gated by the server role (`userProfile`: "merchant"
 * shows only the Merchant row, "coin_seller"/"coinseller" only
 * the Coin Seller row); a normal user, an unknown role, or a
 * failed fetch shows NEITHER row — a role wallet appears only
 * when that position was actually given. A null/not-ok answer
 * keeps the local state — the server
 * section simply stays hidden.
 */
@Composable
fun WalletScreen(
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val coins by appState.coins.collectAsState()
    val diamonds by appState.diamonds.collectAsState()
    val transactions by appState.transactions.collectAsState()
    val userId by appState.userId.collectAsState()

    // Server state (Batch 1e wiring): null = disconnected / no
    // answer yet — the screen shows its local content unchanged.
    var serverHistory by remember { mutableStateOf<CoinsHistoryResponse?>(null) }
    var serverRole by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        appState.refreshWallet()
        serverHistory = fetchCoinsHistory(backendApi, userId)
        serverRole = fetchProfileRole(backendApi, userId)
    }

    var subScreen by remember { mutableStateOf<String?>(null) }
    var showRecharge by remember { mutableStateOf(false) }
    // "Coming soon" dialog for Buy / Sell (2026-12-10): the rows used
    // to show only a transient snackbar via notice(), and no snackbar
    // ever appeared in the emulator dumps — the rows looked dead. A
    // dialog (same pattern as the working Recharge sheet) responds
    // unmistakably. Null = no dialog.
    var comingSoonTitle by remember { mutableStateOf<String?>(null) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    // Sub-screen open — Wallet content is replaced, back returns here.
    when (subScreen) {
        "festival" -> {
            GiftFestivalScreen(appState, navGuard) { subScreen = null }
            return
        }
        "backpack" -> {
            BackpackScreen(navGuard) { subScreen = null }
            return
        }
        "diamonds" -> {
            DiamondScreen(appState, navGuard, onBack = { subScreen = null }, backendApi = backendApi)
            return
        }
        "role-merchant" -> {
            RoleWalletScreen(
                type = RoleWalletType.MERCHANT,
                navGuard = navGuard,
                onBack = { subScreen = null },
                userId = userId,
                backendApi = backendApi,
            )
            return
        }
        "role-seller" -> {
            RoleWalletScreen(
                type = RoleWalletType.COIN_SELLER,
                navGuard = navGuard,
                onBack = { subScreen = null },
                userId = userId,
                backendApi = backendApi,
            )
            return
        }
    }

    if (showRecharge) {
        RechargeSheet(
            onPackTap = {
                notice("Coming soon — Play Billing comes later.")
            },
            onDismiss = { showRecharge = false },
        )
    }

    // Buy / Sell "Coming soon" dialog — a dialog, not a snackbar, so
    // the tap always has a visible response.
    comingSoonTitle?.let { title ->
        AlertDialog(
            onDismissRequest = { comingSoonTitle = null },
            title = {
                Text(
                    title,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Coming Soon — this feature is not available yet.",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { comingSoonTitle = null }) {
                    Text("Close", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    text = "Wallet",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Balance card: coins + diamonds, live from AppState ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Text(
                    "Coins",
                    color = VybeDColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    "🪙 ${formatBalance(coins)}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Diamonds",
                    color = VybeDColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    "💎 ${formatBalance(diamonds)}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "\$1 = 9,000,000 coins",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Recharge Gift Pack card (packs + Coming Soon, no billing) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate { showRecharge = true }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = "Recharge Gift Pack",
                    tint = Color.Black,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Recharge Gift Pack",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                    Text(
                        "Top up coins — Coming Soon",
                        color = Color.Black.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Color.Black,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            // ---- Wallet rows ----
            WalletRow(
                title = "Buy",
                subtitle = "Buy coins",
                onClick = {
                    navGuard.tryNavigate { comingSoonTitle = "Buy" }
                },
            )
            WalletRow(
                title = "Sell",
                subtitle = "Sell coins",
                onClick = {
                    navGuard.tryNavigate { comingSoonTitle = "Sell" }
                },
            )
            WalletRow(
                title = "Gift Festival",
                subtitle = "Browse gifts and send them to a room",
                onClick = {
                    navGuard.tryNavigate { subScreen = "festival" }
                },
            )
            WalletRow(
                title = "Backpack",
                subtitle = "Gifts you own, with expiry",
                onClick = {
                    navGuard.tryNavigate { subScreen = "backpack" }
                },
            )
            WalletRow(
                title = "Diamonds",
                subtitle = "Earned from gifts — exchange to coins",
                onClick = {
                    navGuard.tryNavigate { subScreen = "diamonds" }
                },
            )
            // ---- Role wallets: a row shows ONLY when the server
            // role proves that position was given. Normal user /
            // unknown role / failed fetch = neither row. ----
            if (showMerchantWalletRow(serverRole)) {
                WalletRow(
                    title = "Merchant Wallet",
                    subtitle = "Separate merchant coins, USD and permanent ledger",
                    onClick = {
                        navGuard.tryNavigate { subScreen = "role-merchant" }
                    },
                )
            }
            if (showCoinSellerWalletRow(serverRole)) {
                WalletRow(
                    title = "Coin Seller Wallet",
                    subtitle = "Separate seller coins, USD, PIN and permanent ledger",
                    onClick = {
                        navGuard.tryNavigate { subScreen = "role-seller" }
                    },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Server history (Batch 1e wiring): sent gifts +
            // seller receipts from `coinsHistory`. Hidden while
            // disconnected or when the server did not answer — the
            // local list below is unchanged either way. ----
            val history = serverHistory
            if (history != null) {
                Text(
                    text = "Server history",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (history.gifts.isEmpty() && history.sellerReceived.isEmpty()) {
                    Text(
                        text = "No server history yet.",
                        color = VybeDColors.Muted,
                        fontSize = 14.sp,
                    )
                } else {
                    history.gifts.forEach { row ->
                        ServerHistoryRow(
                            label = "Gift to ${row.receiverName ?: row.receiverPublicId ?: "user"}",
                            detail = formatTxDate(row.createdAt),
                            amount = "−${formatBalance(row.coins)} coins",
                        )
                    }
                    history.sellerReceived.forEach { row ->
                        ServerHistoryRow(
                            label = when (row.walletType) {
                                "merchant" -> "Merchant received"
                                else -> "Seller received"
                            },
                            detail = formatTxDate(row.createdAt),
                            amount = "+${formatBalance(row.coins)} coins",
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ---- Transaction history (real rows from AppState) ----
            Text(
                text = "Transaction history",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (transactions.isEmpty()) {
                Text(
                    text = "No transactions yet.",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                )
            } else {
                transactions.forEach { tx ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tx.label,
                                color = Color.White,
                                fontSize = 14.sp,
                            )
                            Text(
                                text = formatTxDate(tx.timeMillis),
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Text(
                            text = formatTxAmount(tx),
                            color = if (tx.coinsDelta < 0 || tx.diamondsDelta < 0) {
                                VybeDColors.Danger
                            } else {
                                VybeDColors.Gold
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/** The 4 recharge packs ($1 = 9,000,000 coins FINAL for this app). */
private val RECHARGE_PACKS: List<Pair<String, String>> = listOf(
    "\$1" to "9,000,000 coins",
    "\$2" to "18,000,000 coins",
    "\$5" to "45,000,000 coins",
    "\$10" to "90,000,000 coins",
)

/**
 * Recharge sheet — packs + a clear "Coming Soon" notice. There is NO
 * purchase button and NO billing call anywhere here: tapping a pack
 * only shows the "Coming soon" notice. Play Billing comes later.
 */
@Composable
private fun RechargeSheet(onPackTap: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Recharge Gift Pack",
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        },
        text = { RechargePacksContent(onPackTap) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
    )
}

/** The recharge packs list shared by the dialog and the bottom sheet. */
@Composable
private fun RechargePacksContent(onPackTap: () -> Unit) {
    Column {
        Text(
            text = "Coming Soon — Play Billing comes later. No purchase is possible yet.",
            color = VybeDColors.Gold,
            fontSize = 13.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))
        RECHARGE_PACKS.forEach { (price, coins) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VybeDColors.PurpleMid)
                    .clickable(onClick = onPackTap)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = price,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = coins,
                    color = VybeDColors.Gold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Recharge as a bottom sheet (2026-12-14, Lucky 777 `open_recharge`):
 * the recharge page slides up DIRECTLY from the bottom over the game
 * — no full page, no popup/confirm in between. Swipe-down, scrim tap
 * and system back close just the sheet. Same packs + Coming Soon
 * notice as the wallet dialog; no billing call anywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RechargeBottomSheet(onDismiss: () -> Unit) {
    var notice by remember { mutableStateOf<String?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = VybeDColors.PurpleMid,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            Text(
                "Recharge Gift Pack",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            RechargePacksContent(
                onPackTap = { notice = "Coming soon — Play Billing comes later." },
            )
            notice?.let { text ->
                Text(
                    text = text,
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun WalletRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = VybeDColors.Muted, fontSize = 12.sp)
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = VybeDColors.Muted,
        )
    }
}

/** Dart parity: large balances print as plain integers (no K/M shortening). */
private fun formatBalance(value: Long): String = "%,d".format(value)

/** Signed amount for one transaction: coins first, diamonds when present. */
private fun formatTxAmount(tx: WalletTx): String {
    val parts = mutableListOf<String>()
    if (tx.coinsDelta != 0L) {
        val sign = if (tx.coinsDelta > 0) "+" else "−"
        parts += "$sign${formatBalance(kotlin.math.abs(tx.coinsDelta))} coins"
    }
    if (tx.diamondsDelta != 0L) {
        val sign = if (tx.diamondsDelta > 0) "+" else "−"
        parts += "$sign${formatBalance(kotlin.math.abs(tx.diamondsDelta))} diamonds"
    }
    return parts.joinToString(" · ").ifEmpty { "—" }
}

private val TX_DATE_FORMAT = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())

private fun formatTxDate(timeMillis: Long): String =
    TX_DATE_FORMAT.format(Date(timeMillis))

/** One server-history row (sent gift / seller receipt). */
@Composable
private fun ServerHistoryRow(label: String, detail: String, amount: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleMid)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 14.sp,
            )
            Text(
                text = detail,
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Text(
            text = amount,
            color = if (amount.startsWith("−")) VybeDColors.Danger else VybeDColors.Gold,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (WalletWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/wallet/coins/history` — sent gifts + seller receipts. */
suspend fun fetchCoinsHistory(api: BackendApi?, userId: String?): CoinsHistoryResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.coinsHistory(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * The user's server role (`GET /api/users/{id}`, no visit recorded),
 * or null when there is no client, no answer, or no role on the row.
 * Used to gate the role-wallet rows; null shows neither row.
 */
suspend fun fetchProfileRole(api: BackendApi?, userId: String?): String? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.userProfile(userId, recordVisit = false) }.getOrNull()
    if (response?.ok != true) return null
    return response.user?.role?.trim()?.takeIf { it.isNotEmpty() }
}

/** Merchant row only for a user actually given the merchant position. */
fun showMerchantWalletRow(serverRole: String?): Boolean =
    serverRole?.trim()?.lowercase() == "merchant"

/** Coin Seller row only for a user actually given that position. */
fun showCoinSellerWalletRow(serverRole: String?): Boolean =
    serverRole?.trim()?.lowercase() in setOf("coin_seller", "coinseller")
