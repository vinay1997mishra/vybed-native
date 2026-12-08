package com.vybed.app.ui.wallet

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Diamonds screen — LOCAL ONLY.
 *
 * Dart parity (`screens/wallet_detail_screens.dart`, diamond-exchange
 * panel) + `utils/diamond_exchange.dart`:
 *
 * - Rate: **100 Diamonds = 60 Coins (60%)** — i.e. 5 diamonds = 3
 *   coins (`diamondsPerExactStep = 5`, `coinsPerExactStep = 3`).
 *   Only multiples of 5 diamonds give an exact exchange.
 * - Conversion is LOCAL ONLY: the Convert button cuts diamonds and
 *   adds coins in [AppState] and records a [WalletTx]. Nothing is
 *   sent anywhere; there is no backend call.
 *
 * NOTE: diamonds move through [AppState.adjustDiamonds] — the
 * convert below cuts diamonds first, then adds the coins, then
 * records the [WalletTx]. Nothing is sent anywhere.
 *
 * Diamonds are NOT live (Flutter: 6s poll, never the live socket) —
 * this page shows the local balance as it stands when opened.
 */
@Composable
fun DiamondScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val diamonds by appState.diamonds.collectAsState()
    val coins by appState.coins.collectAsState()

    var amountText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val amount = amountText.toLongOrNull() ?: 0L
    val previewCoins = DiamondExchange.coinsForDiamonds(amount)
    val amountValid = amount > 0L &&
        DiamondExchange.isExactAmount(amount) &&
        amount <= diamonds

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun convert() {
        when {
            amount <= 0L -> error = "Enter an amount of diamonds to exchange."
            !DiamondExchange.isExactAmount(amount) ->
                error = "Enter a multiple of 5 diamonds for an exact 60% exchange."
            amount > diamonds -> error = "Not enough diamonds."
            else -> {
                error = null
                val gained = DiamondExchange.coinsForDiamonds(amount)
                if (appState.adjustDiamonds(-amount) && appState.adjustCoins(gained)) {
                    appState.addTransaction(
                        label = "Diamond exchange: $amount diamonds → $gained coins",
                        coinsDelta = gained,
                        diamondsDelta = -amount,
                    )
                    amountText = ""
                    notice("Exchanged $amount diamonds for $gained coins (local only).")
                } else {
                    error = "Exchange failed — try again."
                }
            }
        }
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
                    text = "Diamonds",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Balance card ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Text(
                    "Diamonds",
                    color = VybeDColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    "💎 ${"%,d".format(diamonds)}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Coins",
                    color = VybeDColors.Gold,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
                Text(
                    "🪙 ${"%,d".format(coins)}",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Diamonds are earned from gifts.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Text(
                text = "Diamonds update when you open this page (local only).",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))

            // ---- Exchange panel (Flutter parity) ----
            Text(
                text = "Exchange Diamonds to Coins",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Rate: 100 Diamonds = 60 Coins (60%)",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { text ->
                    amountText = text.filter { it.isDigit() }
                    error = null
                },
                label = { Text("Diamonds to exchange") },
                placeholder = { Text("Multiple of 5") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (amount > 0L && DiamondExchange.isExactAmount(amount)) {
                Text(
                    text = "You get ${"%,d".format(previewCoins)} coins",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            } else if (amount > 0L) {
                Text(
                    text = "Enter a multiple of 5 diamonds for an exact 60% exchange.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            }
            error?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = it, color = VybeDColors.Danger, fontSize = 13.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { convert() },
                enabled = amountValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                    disabledContainerColor = VybeDColors.PurpleMid,
                    disabledContentColor = VybeDColors.Muted,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Convert", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
            Text(
                text = "Local only — no backend call.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Diamond → coin exchange math, ported 1:1 from the Flutter
 * `utils/diamond_exchange.dart`:
 * `diamondsPerExactStep = 5`, `coinsPerExactStep = 3`,
 * `coinsForDiamonds = (diamonds * 3) ~/ 5`,
 * `isExactAmount = diamonds > 0 && diamonds % 5 == 0`.
 */
object DiamondExchange {
    const val DIAMONDS_PER_EXACT_STEP: Long = 5L
    const val COINS_PER_EXACT_STEP: Long = 3L

    fun coinsForDiamonds(diamonds: Long): Long {
        if (diamonds <= 0L) return 0L
        return diamonds * COINS_PER_EXACT_STEP / DIAMONDS_PER_EXACT_STEP
    }

    fun isExactAmount(diamonds: Long): Boolean =
        diamonds > 0L && diamonds % DIAMONDS_PER_EXACT_STEP == 0L
}
