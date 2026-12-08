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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.compose.BackHandler

/** Unique-ID seed catalog, Worker `unique_id_store.js` (prices are 0 coins). */
data class UniqueIdItem(val publicId: String, val priceCoins: Long, val durationDays: Int) {
    val permanent: Boolean get() = durationDays <= 0
}

val UNIQUE_ID_CATALOG: List<UniqueIdItem> = listOf(
    UniqueIdItem("1111", 0L, 30),
    UniqueIdItem("2222", 0L, 30),
    UniqueIdItem("7777", 0L, 30),
    UniqueIdItem("8888", 0L, 30),
    UniqueIdItem("9999", 0L, 30),
    UniqueIdItem("131313", 0L, 0), // permanent
)

/**
 * Unique ID store — Phase 7, Part 2 (LOCAL ONLY, no backend).
 *
 * Flutter parity (`unique_id_store_screen.dart` + Worker
 * `unique_id_store.js`): the catalog IDs above (777 is the famous one
 * — 7777 here; 131313 is permanent, the rest last 30 days), all free
 * (0 coins). Buy saves the ID locally with its expiry; Use makes it
 * your shown public ID (the Me profile header shows it instead of
 * your user id). Expiry countdown is shown per owned ID.
 */
@Composable
fun UniqueIdScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val userId by appState.userId.collectAsState()

    var owned by remember { mutableStateOf(store.uniqueIdsOwned()) }
    var active by remember { mutableStateOf(store.activeUniqueId()) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    fun refresh() {
        owned = store.uniqueIdsOwned()
        active = store.activeUniqueId()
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
            MeSubHeader(title = "Unique ID", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Current public ID ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Column {
                    Text(
                        "Current public ID",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = active ?: userId ?: "",
                        color = VybeDColors.Gold,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        if (active != null) "Your Unique ID — shown on your profile." else "Your account ID — buy a Unique ID below to stand out.",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            MeSpacer()

            // ---- Catalog ----
            MeSectionLabel("Unique IDs")
            Spacer(modifier = Modifier.height(8.dp))
            MeLocalNote("All Unique IDs are free (0 coins) — buy once, use for 30 days (131313 is permanent).")
            Spacer(modifier = Modifier.height(8.dp))
            UNIQUE_ID_CATALOG.forEach { item ->
                val ownedItem = owned.firstOrNull { it.id == item.publicId }
                val expired = ownedItem?.isExpired() == true
                val isActive = active == item.publicId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(VybeDColors.PurpleLight.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("#", color = VybeDColors.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            item.publicId,
                            color = VybeDColors.Gold,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = if (item.permanent) "Free • Permanent" else "Free • 30 days",
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                        if (ownedItem != null && !expired) {
                            Text(
                                text = if (ownedItem.expiresAtMillis == 0L) {
                                    "Owned — permanent"
                                } else {
                                    "Owned — expires " + SimpleDateFormat("MMM d, yyyy", Locale.US)
                                        .format(Date(ownedItem.expiresAtMillis))
                                },
                                color = VybeDColors.OnlineGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (expired) {
                            Text(
                                "Expired — buy again to renew.",
                                color = VybeDColors.Danger,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    when {
                        isActive -> Text("In use", color = VybeDColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        ownedItem != null && !expired -> Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(VybeDColors.Gold)
                                .clickable {
                                    navGuard.tryNavigate {
                                        if (store.setActiveUniqueId(item.publicId)) {
                                            refresh()
                                            notice("Unique ID ${item.publicId} is now your public ID.")
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Use", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                        else -> Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(VybeDColors.Gold)
                                .clickable {
                                    navGuard.tryNavigate {
                                        if (store.buyUniqueId(item.publicId, item.durationDays)) {
                                            appState.addTransaction(
                                                label = "Unique ID ${item.publicId} (free, local)",
                                                coinsDelta = 0L,
                                                diamondsDelta = 0L,
                                            )
                                            refresh()
                                            notice("Unique ID ${item.publicId} bought.")
                                        } else {
                                            notice("Already owned.")
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("Buy", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
