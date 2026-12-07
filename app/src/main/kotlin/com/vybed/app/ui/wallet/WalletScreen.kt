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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Wallet detail screen — LOCAL ONLY (LOCAL PLACEHOLDER — backend later).
 *
 * Dart parity (`screens/wallet_screen.dart` + `wallet_detail_screens.dart`):
 * balance card, recharge, transaction history. This native port:
 *
 * - Coins + diamonds: live from [AppState] flows (local placeholder
 *   balances — coins 0, diamonds 120 on a fresh install).
 * - "Recharge Gift Pack" card: tap = notice "Recharge comes with Play
 *   Billing, Phase 2" (no purchase flow yet — money work is out of
 *   scope for Phase 2).
 * - Transaction history: LOCAL PLACEHOLDER — backend later: static
 *   local rows only ("Welcome bonus +1000 coins" etc.). No transaction
 *   API exists yet; real history comes with the backend.
 * - Buy / Sell rows: tap = notice "Coming soon" (wallet Buy/Sell are
 *   Coming Soon buttons in the VybeD Wallet spec too).
 */
@Composable
fun WalletScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val coins by appState.coins.collectAsState()
    val diamonds by appState.diamonds.collectAsState()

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
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Recharge Gift Pack card (Play Billing in Phase 2) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Gold)
                    .clickable {
                        navGuard.tryNavigate {
                            notice("Recharge comes with Play Billing, Phase 2.")
                        }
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
                        "Top up coins with Play Billing",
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
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Buy / Sell rows (Coming soon) ----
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
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Transaction history (local static placeholder rows) ----
            Text(
                text = "Transaction history",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            // LOCAL PLACEHOLDER — backend later: static local rows only.
            // No transaction API exists yet; real history comes with the
            // backend (Phase 2+).
            HISTORY_PLACEHOLDER.forEach { (label, amount) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = amount,
                        color = VybeDColors.Gold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * LOCAL PLACEHOLDER — backend later: static local transaction rows.
 * These are not real transactions; they only show the list layout
 * until the transaction history API lands.
 */
private val HISTORY_PLACEHOLDER: List<Pair<String, String>> = listOf(
    "Welcome bonus" to "+1,000 coins",
    "Daily check-in" to "+500 coins",
    "Gift received" to "+50 diamonds",
)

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
