package com.vybed.app.ui.me

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.VipStatusResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.compose.BackHandler

/** Welcome-pack coins (Flutter `welcome_pack_dialog.dart`). */
const val WELCOME_PACK_COINS: Long = 500_000L

/** Welcome-pack VIP1 lasts 15 days (Flutter `welcome_pack_dialog.dart`). */
const val WELCOME_PACK_VIP_DAYS: Int = 15

private const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

/**
 * Welcome pack — Phase 7, Part 4 (LOCAL ONLY by default, server-wired
 * when a client is attached — Batch 1e wiring).
 *
 * Flutter parity (`welcome_pack_dialog.dart`): a new user gets
 * 500,000 coins + VIP1 free for 15 days, once, at signup. Claiming
 * credits the coins at once, sets the local VIP level to 1, and
 * records the VIP expiry; the pack can never be claimed twice.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — the claim above stays exactly as it was): there is
 * NO welcome-pack claim endpoint — the pack is derived from the VIP
 * status (`vip.grant_source == "welcome_pack"`, see ModelsWallet.kt).
 * Opening the screen loads `vipStatus`; when the server says the
 * VIP grant came from the welcome pack, the pack is marked claimed
 * locally with the server expiry, so a pack granted on another
 * device (or at signup) never shows as claimable here. A
 * null/not-ok answer keeps the local state.
 */
@Composable
fun WelcomePackScreen(
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val vipLevel by appState.vipLevel.collectAsState()
    val userId by appState.userId.collectAsState()

    var claimed by remember { mutableStateOf(store.welcomePackClaimed()) }
    var vipUntil by remember { mutableStateOf(store.welcomeVipUntilMillis()) }

    // Server grant check (Batch 1e wiring): a welcome-pack grant on
    // the server marks the pack claimed here too.
    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        val vip = fetchVipStatus(backendApi, userId)?.vip ?: return@LaunchedEffect
        if (vip.grantSource == "welcome_pack") {
            val until = vip.grantExpiresAt?.takeIf { it > 0L }
                ?: (System.currentTimeMillis() + WELCOME_PACK_VIP_DAYS * DAY_MILLIS)
            if (store.claimWelcomePack(until)) {
                claimed = true
                vipUntil = until
            } else {
                // Already claimed locally — still prefer the server
                // expiry when the local one is missing.
                if (vipUntil <= 0L) vipUntil = until
                claimed = true
            }
        }
    }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = VybeDColors.PurpleDeep,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "Welcome pack", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.Gold.copy(alpha = 0.18f))
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center,
            ) {
                Text("🎁", fontSize = 44.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Welcome to VybeD!",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Your new-user pack — claim it once.",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            MeSpacer()

            // ---- Contents ----
            MeSectionLabel("Inside the pack")
            Spacer(modifier = Modifier.height(8.dp))
            listOf(
                "🪙" to "+%,d coins".format(WELCOME_PACK_COINS),
                "👑" to "VIP1 free for $WELCOME_PACK_VIP_DAYS days",
            ).forEach { (emoji, text) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(emoji, fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()

            if (claimed) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(16.dp),
                ) {
                    Column {
                        Text(
                            "Already claimed",
                            color = VybeDColors.Gold,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (vipUntil > 0L) {
                                "VIP1 free until " + SimpleDateFormat("MMM d, yyyy", Locale.US)
                                    .format(Date(vipUntil)) +
                                    " (current VIP level: " + (if (vipLevel > 0) "VIP $vipLevel" else "none") + ")."
                            } else {
                                "The pack was already claimed on this phone."
                            },
                            color = VybeDColors.Muted,
                            fontSize = 13.sp,
                        )
                    }
                }
            } else {
                MeGoldButton(
                    text = "Claim welcome pack",
                    onClick = {
                        navGuard.tryNavigate {
                            val until = System.currentTimeMillis() + WELCOME_PACK_VIP_DAYS * DAY_MILLIS
                            if (store.claimWelcomePack(until)) {
                                appState.adjustCoins(WELCOME_PACK_COINS)
                                appState.setVipLevel(1)
                                appState.addTransaction(
                                    label = "Welcome pack",
                                    coinsDelta = WELCOME_PACK_COINS,
                                    diamondsDelta = 0L,
                                )
                                store.addRewardRecord(
                                    "Welcome pack",
                                    "+%,d coins".format(WELCOME_PACK_COINS),
                                )
                                claimed = true
                                vipUntil = until
                                notice("Welcome pack claimed — +%,d coins and VIP1 for $WELCOME_PACK_VIP_DAYS days!".format(WELCOME_PACK_COINS))
                            } else {
                                notice("Already claimed.")
                            }
                        }
                    },
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/vip/:userId` — VIP status incl. the welcome-pack grant. */
suspend fun fetchVipStatus(api: BackendApi?, userId: String?): VipStatusResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.vipStatus(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}
