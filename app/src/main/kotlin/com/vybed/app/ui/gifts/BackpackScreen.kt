package com.vybed.app.ui.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Backpack screen — LOCAL ONLY.
 *
 * Lists the gifts owned in [BackpackStore] (gift name + emoji looked
 * up in [allGifts] by giftId, count "xN", expiry countdown from
 * `expiresAtMillis`). Expired items are greyed out with "Expired"
 * and cannot be used.
 *
 * - "Use" → [BackpackStore.useGift] + snackbar "Used <name> (local
 *   only)". Sending from the backpack costs no coins.
 * - "Remove" deletes one copy via [BackpackStore.removeGift].
 *
 * Reachable from the Wallet screen. NOT wired into GiftPanel (owned
 * by another agent).
 */
@Composable
fun BackpackScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val store = remember { BackpackStore.get(context) }
    val owned by store.owned.collectAsState()
    val catalogue = remember { allGifts().associateBy { it.id } }

    // Ticks once a minute so the "Expires in …" countdown stays fresh.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            nowMillis = System.currentTimeMillis()
        }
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
                    text = "Backpack",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (owned.isEmpty()) {
                Text(
                    text = "Your backpack is empty.",
                    color = VybeDColors.Muted,
                    fontSize = 14.sp,
                )
            } else {
                LazyColumn {
                    items(owned, key = { it.giftId }) { item ->
                        val gift = catalogue[item.giftId]
                        val expired = item.expiresAtMillis <= nowMillis
                        val name = gift?.name ?: item.giftId
                        val emoji = gift?.emoji ?: "🎁"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (expired) VybeDColors.PurpleMid.copy(alpha = 0.5f)
                                    else VybeDColors.PurpleMid,
                                )
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = emoji,
                                fontSize = 28.sp,
                                color = if (expired) Color.White.copy(alpha = 0.4f) else Color.White,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$name  ×${item.count}",
                                    color = if (expired) Color.White.copy(alpha = 0.45f) else Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = expiryText(item.expiresAtMillis, nowMillis),
                                    color = if (expired) VybeDColors.Danger else VybeDColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (store.useGift(item.giftId)) {
                                        notice("Used $name (local only).")
                                    } else {
                                        notice("Could not use $name.")
                                    }
                                },
                                enabled = !expired,
                            ) {
                                Text(
                                    "Use",
                                    color = if (expired) VybeDColors.Muted else VybeDColors.Gold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            TextButton(
                                onClick = {
                                    if (store.removeGift(item.giftId)) {
                                        notice("Removed 1 × $name (local only).")
                                    } else {
                                        notice("Could not remove $name.")
                                    }
                                },
                            ) {
                                Text("Remove", color = VybeDColors.Danger, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/**
 * Expiry countdown from [expiresAtMillis] against [nowMillis]:
 * "Expired" once past, else "Expires in Xd Xh" (minutes when under
 * an hour, "Expires in <1m" under a minute).
 */
fun expiryText(expiresAtMillis: Long, nowMillis: Long): String {
    val remaining = expiresAtMillis - nowMillis
    if (remaining <= 0L) return "Expired"
    val days = remaining / 86_400_000L
    val hours = (remaining % 86_400_000L) / 3_600_000L
    val minutes = (remaining % 3_600_000L) / 60_000L
    return when {
        days > 0L -> "Expires in ${days}d ${hours}h"
        hours > 0L -> "Expires in ${hours}h ${minutes}m"
        minutes > 0L -> "Expires in ${minutes}m"
        else -> "Expires in <1m"
    }
}
