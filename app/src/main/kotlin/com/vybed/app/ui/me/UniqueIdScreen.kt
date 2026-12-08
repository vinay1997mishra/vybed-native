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
import com.vybed.app.data.api.PurchaseUniqueIdResponse
import com.vybed.app.data.api.UniqueIdCatalogResponse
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
 * Unique ID store — Phase 7, Part 2 (LOCAL ONLY by default,
 * server-wired when a client is attached — Batch 1e wiring).
 *
 * Flutter parity (`unique_id_store_screen.dart` + Worker
 * `unique_id_store.js`): the catalog IDs above (777 is the famous one
 * — 7777 here; 131313 is permanent, the rest last 30 days), all free
 * (0 coins). Buy saves the ID locally with its expiry; Use makes it
 * your shown public ID (the Me profile header shows it instead of
 * your user id). Expiry countdown is shown per owned ID.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was): opening
 * the screen loads the server catalog (`uniqueIdCatalog` — server
 * prices and durations replace the local seed list when they
 * answer) and Buy calls `purchaseUniqueId`. No Play Billing call is
 * made anywhere — the server spends coins, like the diamond
 * exchange. On success the wallet re-syncs from `wallet()` and the
 * catalog reloads (the server owns availability and expiry). A
 * null/not-ok answer buys nothing and shows a generic error.
 */
@Composable
fun UniqueIdScreen(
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
    val coins by appState.coins.collectAsState()

    var owned by remember { mutableStateOf(store.uniqueIdsOwned()) }
    var active by remember { mutableStateOf(store.activeUniqueId()) }

    // Server catalog (Batch 1e wiring): null = disconnected / no
    // answer — the local seed catalog stays.
    var serverCatalog by remember { mutableStateOf<UniqueIdCatalogResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverCatalog = fetchUniqueIdCatalog(backendApi, userId)
    }

    // Server entries win when they answer; the local seed list is
    // the fallback.
    val catalog = uniqueIdItemsFromCatalog(serverCatalog) ?: UNIQUE_ID_CATALOG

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
            MeLocalNote(
                if (serverCatalog != null) {
                    "Prices from the server — buying spends coins, no billing."
                } else {
                    "All Unique IDs are free (0 coins) — buy once, use for 30 days (131313 is permanent)."
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            catalog.forEach { item ->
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
                            text = if (item.permanent) {
                                if (item.priceCoins > 0L) "%,d coins • Permanent".format(item.priceCoins) else "Free • Permanent"
                            } else {
                                val days = if (item.durationDays > 0) item.durationDays else 30
                                if (item.priceCoins > 0L) "%,d coins • $days days".format(item.priceCoins) else "Free • $days days"
                            },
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
                                        if (backendApi != null && !userId.isNullOrBlank()) {
                                            if (item.priceCoins > coins) {
                                                notice("Not enough coins.")
                                                return@tryNavigate
                                            }
                                            scope.launch {
                                                val result = purchaseUniqueIdOnServer(
                                                    backendApi, userId, item.publicId,
                                                )
                                                if (result == null) {
                                                    notice("Couldn't reach the server — nothing bought.")
                                                } else {
                                                    // Flutter parity:
                                                    // apply the returned
                                                    // wallet, then reload
                                                    // the catalog (the
                                                    // server owns
                                                    // availability/expiry).
                                                    appState.refreshWallet()
                                                    val duration = result.durationDays
                                                        ?: item.durationDays
                                                    store.buyUniqueId(item.publicId, duration)
                                                    serverCatalog = fetchUniqueIdCatalog(backendApi, userId)
                                                    refresh()
                                                    notice("Unique ID ${item.publicId} bought.")
                                                }
                                            }
                                        } else if (store.buyUniqueId(item.publicId, item.durationDays)) {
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

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend + pure, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helpers return null, never throw).
// ---------------------------------------------------------------------------

/** `GET /api/unique-ids/catalog` — server catalog (priced). */
suspend fun fetchUniqueIdCatalog(api: BackendApi?, userId: String?): UniqueIdCatalogResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.uniqueIdCatalog(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * Pure mapping: server catalog entries → [UniqueIdItem]s, or null
 * when the answer is missing, not-ok, or empty (the caller keeps the
 * local seed catalog then). A missing duration means 30 days unless
 * the entry is permanent (0 = permanent).
 */
fun uniqueIdItemsFromCatalog(response: UniqueIdCatalogResponse?): List<UniqueIdItem>? {
    if (response?.ok != true) return null
    if (response.uniqueIds.isEmpty()) return null
    return response.uniqueIds
        .filter { it.publicId.isNotBlank() }
        .map { entry ->
            UniqueIdItem(
                publicId = entry.publicId,
                priceCoins = entry.priceCoins.coerceAtLeast(0L),
                durationDays = if (entry.permanent) 0 else (entry.durationDays ?: 30),
            )
        }
        .takeIf { it.isNotEmpty() }
}

/**
 * `POST /api/unique-ids/purchase` — buy a unique ID. The server
 * spends the coins (no billing call anywhere); the caller re-syncs
 * the wallet and reloads the catalog on success.
 */
suspend fun purchaseUniqueIdOnServer(
    api: BackendApi?,
    userId: String?,
    publicId: String,
): PurchaseUniqueIdResponse? {
    if (api == null || userId.isNullOrBlank() || publicId.isBlank()) return null
    val response = runCatching { api.purchaseUniqueId(userId, publicId) }.getOrNull()
    return response?.takeIf { it.ok }
}
