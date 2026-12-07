package com.vybed.app.ui.me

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
 * Me tab — profile hub (Dart `ProfileScreen` in `profile_screen.dart`).
 *
 * Real in Phase 1 (all driven by the [AppState] contract):
 * - Header: avatar initial, display name, user ID, VIP badge
 *   ("VIP N" or "Not Obtained" — Dart parity).
 * - Wallet row: coins + diamonds from [AppState], with a refresh button
 *   that calls `AppState.refreshWallet()` (contract; it reads the wallet
 *   via `wallet()` inside the data layer).
 * - Sign out: calls `AppState.signOut()` (contract) — returns to Login.
 *
 * TODO (rows exist and navigate nowhere yet — they say which phase):
 * - Wallet detail, VIP home, Level, Tasks, Family, Invite & Share,
 *   Report a Problem, Settings (Phase 2+ screens).
 * - Follow / Fans / Wealth / Charm / Visitors stats row: the Dart Mine
 *   page deliberately has NO stats row (only Wallet) — so none is shown
 *   here either. Visitors (last 50) live on the public profile (Phase 2).
 * - Edit profile / avatar upload: rides the profile-save API
 *   (TODO_PROFILE_SAVE in LoginViewModel).
 */
@Composable
fun MeScreen(appState: AppState, navGuard: NavGuard) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val displayName by appState.displayName.collectAsState()
    val userId by appState.userId.collectAsState()
    val coins by appState.coins.collectAsState()
    val diamonds by appState.diamonds.collectAsState()
    val vipLevel by appState.vipLevel.collectAsState()

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    LaunchedEffect(Unit) {
        runCatching { appState.refreshWallet() }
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
            Text(
                text = "Me",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Profile header ----
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(VybeDColors.PurpleMid),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = displayName?.firstOrNull()?.uppercase() ?: "?",
                        color = VybeDColors.Gold,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName ?: "",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "ID ${userId ?: ""}",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (vipLevel > 0) "VIP $vipLevel" else "Not Obtained",
                        color = if (vipLevel > 0) VybeDColors.Gold else VybeDColors.Muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Wallet card (coins / diamonds, live from AppState) ----
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Wallet", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "🪙 ${formatBalance(coins)} coins",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                    Text(
                        "💎 ${formatBalance(diamonds)} diamonds",
                        color = Color.White,
                        fontSize = 14.sp,
                    )
                }
                IconButton(onClick = {
                    scope.launch { runCatching { appState.refreshWallet() } }
                }) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh wallet",
                        tint = VybeDColors.Gold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Hub sections (Dart Mine rows) ----
            SectionRow(
                title = "Wallet",
                subtitle = "Coins, diamonds and history",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Wallet detail comes in Phase 2.")
                    }
                },
            )
            SectionRow(
                title = "VIP",
                subtitle = if (vipLevel > 0) "VIP $vipLevel" else "Become VIP",
                onClick = {
                    navGuard.tryNavigate {
                        notice("VIP home comes in Phase 7.")
                    }
                },
            )
            SectionRow(
                title = "Level",
                subtitle = "ID level and rewards",
                onClick = {
                    navGuard.tryNavigate {
                        notice("ID level comes in Phase 2.")
                    }
                },
            )
            SectionRow(
                title = "Tasks",
                subtitle = "Daily tasks and rewards",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Tasks come in Phase 2.")
                    }
                },
            )
            SectionRow(
                title = "Family",
                subtitle = "Your family",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Family comes in Phase 7.")
                    }
                },
            )
            SectionRow(
                title = "Invite & Share",
                subtitle = "Invite friends and earn",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Invite & Share comes in Phase 2.")
                    }
                },
            )
            SectionRow(
                title = "Report a Problem",
                subtitle = "Tell us what went wrong — with a screenshot",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Report a Problem comes in Phase 2.")
                    }
                },
            )
            SectionRow(
                title = "Settings",
                subtitle = "Notifications, language, account",
                onClick = {
                    navGuard.tryNavigate {
                        notice("Settings come in Phase 2.")
                    }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            // ---- Sign out (real — AppState.signOut is in the contract) ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.Danger.copy(alpha = 0.14f))
                    .clickable {
                        navGuard.tryNavigate { appState.signOut() }
                    }
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Sign out",
                    color = VybeDColors.Danger,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionRow(title: String, subtitle: String, onClick: () -> Unit) {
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
