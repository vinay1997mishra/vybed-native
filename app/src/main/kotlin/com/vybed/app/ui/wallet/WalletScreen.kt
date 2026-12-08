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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
 * Wallet detail screen — LOCAL ONLY.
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
 */
@Composable
fun WalletScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val coins by appState.coins.collectAsState()
    val diamonds by appState.diamonds.collectAsState()
    val transactions by appState.transactions.collectAsState()

    var subScreen by remember { mutableStateOf<String?>(null) }
    var showRecharge by remember { mutableStateOf(false) }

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
            DiamondScreen(appState, navGuard) { subScreen = null }
            return
        }
        "role-merchant" -> {
            RoleWalletScreen(RoleWalletType.MERCHANT, navGuard) { subScreen = null }
            return
        }
        "role-seller" -> {
            RoleWalletScreen(RoleWalletType.COIN_SELLER, navGuard) { subScreen = null }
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
                text = "\$1 = 8,000,000 coins",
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
                    navGuard.tryNavigate { notice("Buy — Coming soon.") }
                },
            )
            WalletRow(
                title = "Sell",
                subtitle = "Sell coins",
                onClick = {
                    navGuard.tryNavigate { notice("Sell — Coming soon.") }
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
            // ---- Role wallets (Phase 8 follow-up): credential/PIN is local,
            // balances + transfers need the backend. Flutter gates these
            // rows by the user's server role; no local role exists yet, so
            // both rows show. ----
            WalletRow(
                title = "Merchant Wallet",
                subtitle = "Separate merchant coins, USD and permanent ledger",
                onClick = {
                    navGuard.tryNavigate { subScreen = "role-merchant" }
                },
            )
            WalletRow(
                title = "Coin Seller Wallet",
                subtitle = "Separate seller coins, USD, PIN and permanent ledger",
                onClick = {
                    navGuard.tryNavigate { subScreen = "role-seller" }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))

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

/** The 4 recharge packs (Dart parity: $1 = 8,000,000 coins). */
private val RECHARGE_PACKS: List<Pair<String, String>> = listOf(
    "\$1" to "8,000,000 coins",
    "\$2" to "16,000,000 coins",
    "\$5" to "40,000,000 coins",
    "\$10" to "80,000,000 coins",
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
        text = {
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
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
            }
        },
    )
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
