package com.vybed.app.ui.me

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Invite & Share — LOCAL ONLY (Phase 4, page 4 of 4).
 *
 * Dart parity (`invite_share_screen.dart`): your invite code, copy +
 * Android share sheet, invite summary, withdraw entry.
 * - Code: stable 7-digit local code from MeLocalStore (same shape as the
 *   InviteReferral codes — 7 digits, first digit 1-9), persisted in
 *   "vybed_local". Link is `vybed://invite/<code>`.
 * - Rewards (Flutter): 800,000 coins per successful invite, plus 5% of
 *   the invited friend's recharges for 3 months, in dollars.
 * - Summary counts are local placeholders (0) — labelled local, since
 *   there is no backend to count real invites yet.
 * - Withdraw: local form with validation; a request is saved locally as
 *   pending — NO money movement, no backend.
 */
@Composable
fun InviteScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val userId by appState.userId.collectAsState()
    val code = remember(userId) { store.inviteCode(userId) }
    val link = remember(userId) { store.inviteLink(userId) }
    var withdraws by remember { mutableStateOf(store.withdrawRequests()) }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("Bank transfer") }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun copyLink() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("VybeD invite link", link))
        notice("Invite link copied.")
    }

    fun shareLink() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$link\nEvery successful invite earns 800,000 coins once, plus 5% of every recharge the invited friend makes in the next 3 months, in dollars.")
        }
        context.startActivity(Intent.createChooser(intent, "Share invite link"))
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
            MeSubHeader(title = "Invite & Share", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Your code ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Your invite code", color = VybeDColors.Muted, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        code,
                        color = VybeDColors.Gold,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(link, color = Color.White, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f)) {
                    MePurpleButton("Copy link") { navGuard.tryNavigate { copyLink() } }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f)) {
                    MeGoldButton("Share") { navGuard.tryNavigate { shareLink() } }
                }
            }
            MeSpacer()

            // ---- What you earn ----
            MeSectionLabel("Invite Get Gold")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Invite friends and earn 800,000 coins per successful invite, plus 5% of every recharge they make in the next 3 months, in dollars.",
                color = Color.White,
                fontSize = 13.sp,
            )
            MeSpacer()

            // ---- Summary (local placeholders, labelled) ----
            MeSectionLabel("Summary (local)")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(vertical = 12.dp),
            ) {
                InviteStatCell("Friends invited", store.invitedCount().toString(), Modifier.weight(1f))
                InviteStatCell("Earned", "%,d coins".format(store.inviteEarnedCoins()), Modifier.weight(1f))
                InviteStatCell("Pending withdraws", withdraws.size.toString(), Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(4.dp))
            MeLocalNote("Counts are local placeholders — no server yet, so real invites are not counted.")
            MeSpacer()

            // ---- Withdraw (local form, saved as pending) ----
            MeSectionLabel("Withdraw invite dollars")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Saved locally as pending. No money moves — there is no backend yet.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            MeTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() }.take(6) },
                placeholder = "Amount in dollars (whole dollars)",
            )
            Spacer(modifier = Modifier.height(10.dp))
            for (option in listOf("Bank transfer", "UPI", "PayPal")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { method = option } }
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (method == option) "●  $option" else "○  $option",
                        color = if (method == option) VybeDColors.Gold else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            val amount = amountText.toIntOrNull()
            MeGoldButton(
                text = "Request withdraw",
                enabled = amount != null && amount > 0,
                onClick = {
                    navGuard.tryNavigate {
                        val dollars = amountText.toIntOrNull()
                        if (dollars == null || dollars <= 0) {
                            notice("Enter an amount above 0.")
                        } else {
                            store.addWithdrawRequest(dollars, method)
                            withdraws = store.withdrawRequests()
                            amountText = ""
                            notice("Withdraw request saved locally as pending.")
                        }
                    }
                },
            )
            if (withdraws.isNotEmpty()) {
                MeSpacer()
                MeSectionLabel("Your withdraw requests (local)")
                Spacer(modifier = Modifier.height(8.dp))
                for (request in withdraws) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(vertical = 10.dp, horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("\$${request.amountDollars} — ${request.method}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(request.date, color = VybeDColors.Muted, fontSize = 12.sp)
                        }
                        Text("Pending", color = VybeDColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun InviteStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(label, color = VybeDColors.Muted, fontSize = 11.sp)
    }
}
