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
import com.vybed.app.data.api.BindInvitationResponse
import com.vybed.app.data.api.InviteSummaryResponse
import com.vybed.app.data.api.WithdrawInviteDollarsResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Invite & Share — LOCAL ONLY by default, server-wired when a client
 * is attached (Batch 1e wiring).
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
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was): opening
 * the screen loads `inviteSummary` (the server code, invite count,
 * earned coins, referral dollar balance, commissions, withdrawals,
 * invited users); the "Join with a friend's code" section binds a
 * 7-digit code via `bindInvitationCode`; Withdraw calls
 * `withdrawInviteDollars` to a coin seller / merchant (min $3, the
 * provider gets 11,000,000 coins per $1 — the provider's VybeD ID
 * is entered in the form, since a payment method is not a provider).
 * A null/not-ok answer keeps the local state and shows a generic
 * error — no withdraw is recorded, no code is bound.
 */
@Composable
fun InviteScreen(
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

    val userId by appState.userId.collectAsState()
    val localCode = remember(userId) { store.inviteCode(userId) }
    val localLink = remember(userId) { store.inviteLink(userId) }

    // Server summary (Batch 1e wiring): null = disconnected / no
    // answer — the screen shows its local placeholders.
    var serverSummary by remember { mutableStateOf<InviteSummaryResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverSummary = fetchInviteSummary(backendApi, userId)
    }

    // Server values win when present (the code, counts, dollar
    // balance and the withdraw minimum); local values are the fallback.
    val summary = serverSummary
    val code = summary?.invitationCode?.takeIf { it.isNotBlank() } ?: localCode
    val link = if (summary != null) "Join me on VybeD: vybed://invite/$code" else localLink
    // Minimum withdraw in whole dollars (server cents, default $3).
    val minWithdrawDollars = ((summary?.referralWithdrawalMinUsdCents ?: 300L) / 100L)
        .coerceAtLeast(1L).toInt()

    var withdraws by remember { mutableStateOf(store.withdrawRequests()) }
    var amountText by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("Bank transfer") }
    var providerId by remember { mutableStateOf("") }
    var joinCode by remember { mutableStateOf("") }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun refreshSummary() {
        if (backendApi == null || userId.isNullOrBlank()) return
        scope.launch { serverSummary = fetchInviteSummary(backendApi, userId) }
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
            MeSectionLabel(if (summary != null) "Summary" else "Summary (local)")
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(vertical = 12.dp),
            ) {
                InviteStatCell(
                    "Friends invited",
                    (summary?.inviteCount ?: store.invitedCount()).toString(),
                    Modifier.weight(1f),
                )
                InviteStatCell(
                    "Earned",
                    "%,d coins".format(summary?.successfulInviteRewardCoins ?: store.inviteEarnedCoins()),
                    Modifier.weight(1f),
                )
                InviteStatCell(
                    "Pending withdraws",
                    if (summary != null) {
                        summary.referralDollarWithdrawals.size.toString()
                    } else {
                        withdraws.size.toString()
                    },
                    Modifier.weight(1f),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (summary != null) {
                Text(
                    text = "Referral dollar balance: $${"%.2f".format(summary.referralDollarBalanceUsdCents / 100.0)}",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(4.dp))
            } else {
                MeLocalNote("Counts are local placeholders — no server yet, so real invites are not counted.")
            }
            MeSpacer()

            // ---- Join with a friend's code (Batch 1e wiring) ----
            MeSectionLabel("Join with a friend's code")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Enter a friend's 7-digit invite code to bind it to your account.",
                color = Color.White,
                fontSize = 13.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            MeTextField(
                value = joinCode,
                onValueChange = { joinCode = it.filter { ch -> ch.isDigit() }.take(7) },
                placeholder = "7-digit invite code",
            )
            Spacer(modifier = Modifier.height(10.dp))
            MeGoldButton(
                text = "Bind invite code",
                enabled = isValidInviteCode(joinCode),
                onClick = {
                    navGuard.tryNavigate {
                        if (!isValidInviteCode(joinCode)) {
                            notice("Enter a 7-digit invite code (first digit 1–9).")
                        } else if (backendApi != null && !userId.isNullOrBlank()) {
                            scope.launch {
                                val bound = bindInvitationCodeOnServer(backendApi, userId, joinCode.trim())
                                if (bound == null) {
                                    notice("Couldn't reach the server — code not bound.")
                                } else {
                                    val reward = bound.binding?.fixedRewardCoins
                                    joinCode = ""
                                    refreshSummary()
                                    notice(
                                        if (bound.binding?.alreadyBound == true) {
                                            "Already bound to an inviter."
                                        } else if (reward != null && reward > 0L) {
                                            "Invite code bound — +%,d coins.".format(reward)
                                        } else {
                                            "Invite code bound."
                                        },
                                    )
                                }
                            }
                        } else {
                            notice("Invite codes bind after the backend connects.")
                        }
                    }
                },
            )
            MeSpacer()

            // ---- Withdraw (local form, saved as pending) ----
            MeSectionLabel("Withdraw invite dollars")
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                if (backendApi != null) {
                    "Withdraw at least \$$minWithdrawDollars to a coin seller / merchant — they get 11,000,000 coins per \$1."
                } else {
                    "Saved locally as pending. No money moves — there is no backend yet."
                },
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
            if (backendApi != null) {
                // The server withdraws to a provider (coin seller /
                // merchant) by their VybeD ID — a payment method is
                // not a provider.
                MeTextField(
                    value = providerId,
                    onValueChange = { providerId = it.trim() },
                    placeholder = "Provider VybeD ID (coin seller / merchant)",
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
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
                        } else if (backendApi != null && !userId.isNullOrBlank()) {
                            if (dollars < minWithdrawDollars) {
                                notice("Minimum withdraw is \$$minWithdrawDollars.")
                            } else if (providerId.isBlank()) {
                                notice("Enter the provider VybeD ID.")
                            } else {
                                scope.launch {
                                    val withdrawn = withdrawInviteDollarsOnServer(
                                        backendApi, userId, providerId.trim(), dollars * 100L,
                                    )
                                    if (withdrawn == null) {
                                        notice("Couldn't reach the server — nothing withdrawn.")
                                    } else {
                                        amountText = ""
                                        providerId = ""
                                        refreshSummary()
                                        notice("Withdraw requested — \$$dollars to the provider.")
                                    }
                                }
                            }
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

            // ---- Server tables (Batch 1e wiring): commissions,
            // withdrawals, invited users from `inviteSummary`. Hidden
            // while disconnected or when the server did not answer. ----
            val server = summary
            if (server != null) {
                if (server.invitedUsers.isNotEmpty()) {
                    MeSpacer()
                    MeSectionLabel("Invited users")
                    Spacer(modifier = Modifier.height(8.dp))
                    for (invited in server.invitedUsers) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    invited.displayName.ifBlank { invited.publicId.ifBlank { invited.userId } },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "ID ${invited.publicId.ifBlank { invited.userId }}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                "+%,d coins".format(invited.fixedRewardCoins),
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                if (server.referralDollarCommissions.isNotEmpty()) {
                    MeSpacer()
                    MeSectionLabel("Dollar commissions (5% of recharges)")
                    Spacer(modifier = Modifier.height(8.dp))
                    for (commission in server.referralDollarCommissions) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    commission.displayName.ifBlank { commission.publicId.ifBlank { commission.inviteeUserId } },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Recharged $${"%.2f".format(commission.rechargeUsdCents / 100.0)}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                "+$${"%.2f".format(commission.commissionUsdCents / 100.0)}",
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                if (server.referralDollarWithdrawals.isNotEmpty()) {
                    MeSpacer()
                    MeSectionLabel("Dollar withdrawals")
                    Spacer(modifier = Modifier.height(8.dp))
                    for (withdrawal in server.referralDollarWithdrawals) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "$${"%.2f".format(withdrawal.amountUsdCents / 100.0)} — ${withdrawal.providerName.ifBlank { withdrawal.providerPublicId }}",
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    withdrawal.providerRole,
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                "+%,d coins".format(withdrawal.coinsCredited),
                                color = VybeDColors.Gold,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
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

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend + pure, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helpers return null, never throw).
// ---------------------------------------------------------------------------

/**
 * Pure rule: is [code] a usable invite code — 7 digits, first digit
 * 1–9 (same shape as the InviteReferral codes).
 */
fun isValidInviteCode(code: String): Boolean =
    Regex("^[1-9]\\d{6}$").matches(code.trim())

/** `GET /api/invite/summary` — code, counts, dollars, tables. */
suspend fun fetchInviteSummary(api: BackendApi?, userId: String?): InviteSummaryResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.inviteSummary(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * `POST /api/invite/bind` — bind a friend's 7-digit invitation code
 * (48h window, cannot invite self, one device one code — the server
 * decides; a null/not-ok answer binds nothing).
 */
suspend fun bindInvitationCodeOnServer(
    api: BackendApi?,
    userId: String?,
    invitationCode: String,
): BindInvitationResponse? {
    if (api == null || userId.isNullOrBlank() || !isValidInviteCode(invitationCode)) return null
    val response = runCatching { api.bindInvitationCode(userId, invitationCode.trim()) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * `POST /api/invite/withdraw` — withdraw referral dollars to a coin
 * seller / merchant (min $3; the provider gets 11,000,000 coins per
 * $1). Money call: a fresh idempotency key is generated per attempt
 * by the API default; a retry of the same attempt must pass the SAME
 * key. [amountUsdCents] is in cents.
 */
suspend fun withdrawInviteDollarsOnServer(
    api: BackendApi?,
    userId: String?,
    providerUserId: String,
    amountUsdCents: Long,
): WithdrawInviteDollarsResponse? {
    if (api == null || userId.isNullOrBlank() || providerUserId.isBlank() || amountUsdCents <= 0L) {
        return null
    }
    val response = runCatching {
        api.withdrawInviteDollars(userId, providerUserId, amountUsdCents)
    }.getOrNull()
    return response?.takeIf { it.ok }
}
