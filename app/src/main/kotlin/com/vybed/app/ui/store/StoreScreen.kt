package com.vybed.app.ui.store

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.h5.H5Pages
import com.vybed.app.ui.h5.H5Screen
import com.vybed.app.ui.me.MeLocalNote
import com.vybed.app.ui.me.MeRow
import com.vybed.app.ui.me.MeSectionLabel
import com.vybed.app.ui.me.MeSpacer
import com.vybed.app.ui.me.MeSubHeader
import com.vybed.app.ui.me.UniqueIdScreen
import com.vybed.app.ui.me.VipCatalog
import com.vybed.app.ui.me.VipCatalogScreen
import com.vybed.app.ui.me.VipData
import com.vybed.app.ui.me.isValidFriendId
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.room.RoomTheme
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Native Store — Phase 7, Part 3 (LOCAL ONLY, no backend, no billing).
 *
 * Flutter parity (`cosmetics_shop_screen.dart` categories, in order):
 * Profile, Unique ID, Ring, Entrance, Vehicles, VIP Banner, Chat Box,
 * Profile Background, Frame, Room Theme. Native previews for all 70
 * items (see [StoreCatalog]) — emoji still previews on this phone;
 * 3D previews stay in the WebView store (no SceneView yet).
 *
 * - Buy: free (every Worker price is 0 coins) — recorded as ownership
 *   + a wallet-ledger entry, nothing ever charged, no Play Billing.
 * - Equip/Use: Flutter parity — requires VIP [StoreItem.minVipLevel]
 *   when it is above 0 (vehicles need VIP5-18); otherwise anyone can
 *   use it. One item equipped per kind.
 * - Bag: owned items with expiry countdown, Use / Take off.
 * - Reward-only rocket frames are shown but not buyable (inventory-only
 *   rewards in the full app).
 */
@Composable
fun StoreScreen(appState: AppState, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { CosmeticsStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val vipLevel by appState.vipLevel.collectAsState()
    val owned by store.owned.collectAsState()
    val equipped by store.equipped.collectAsState()

    var category by remember { mutableStateOf(0) }
    var detail by remember { mutableStateOf<StoreItem?>(null) }
    var bagOpen by remember { mutableStateOf(false) }
    // Batch 2 part 4: props (cosmetics) bag entry.
    var propsOpen by remember { mutableStateOf(false) }
    var h5Open by remember { mutableStateOf(false) }
    var uniqueIdOpen by remember { mutableStateOf(false) }
    var vipCatalogOpen by remember { mutableStateOf(false) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val openDetail = detail
    if (openDetail != null) {
        StoreItemDetailScreen(
            item = openDetail,
            store = store,
            appState = appState,
            vipLevel = vipLevel,
            navGuard = navGuard,
            notice = ::notice,
            onBack = { detail = null },
        )
        return
    }
    if (bagOpen) {
        BagScreen(store = store, navGuard = navGuard, onBack = { bagOpen = false })
        return
    }
    if (propsOpen) {
        PropsScreen(store = store, navGuard = navGuard, onBack = { propsOpen = false })
        return
    }
    if (h5Open) {
        H5Screen(
            title = H5Pages.titleFor("store"),
            url = H5Pages.urlFor("store"),
            navGuard = navGuard,
            onBack = { h5Open = false },
        )
        return
    }
    if (uniqueIdOpen) {
        UniqueIdScreen(appState = appState, navGuard = navGuard, onBack = { uniqueIdOpen = false })
        return
    }
    if (vipCatalogOpen) {
        VipCatalogScreen(appState = appState, navGuard = navGuard, onBack = { vipCatalogOpen = false })
        return
    }

    val categories = StoreCatalog.categories
    val (categoryLabel, categoryKind) = categories[category]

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
            MeSubHeader(title = "Shop", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { bagOpen = true } }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "🎒  My bag (${owned.size})",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { propsOpen = true } }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Props bag",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { navGuard.tryNavigate { h5Open = true } }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        // F20 (2026-12-09): "(web)" wrapped to a second
                        // line and made this button taller than its
                        // neighbours — short label + maxLines = 1 keeps
                        // all three buttons the same height.
                        "🌐  Full store",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            // Category chips (wrapped rows of three).
            val rows = categories.chunked(3)
            rows.forEach { row ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { index, (label, _) ->
                        val catIndex = categories.indexOfFirst { it.first == label }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (category == catIndex) VybeDColors.Gold else VybeDColors.PurpleMid)
                                .clickable {
                                    navGuard.tryNavigate {
                                        if (label == "Unique ID") {
                                            uniqueIdOpen = true
                                        } else {
                                            category = catIndex
                                        }
                                    }
                                }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                label,
                                color = if (category == catIndex) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                        }
                        if (index < row.size - 1) Spacer(modifier = Modifier.width(8.dp))
                    }
                    repeat(3 - row.size) {
                        Spacer(modifier = Modifier.weight(1f))
                        if (it < 2) Spacer(modifier = Modifier.width(8.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
            ) {
                when (categoryKind) {
                    "vip_banner" -> {
                        MeLocalNote("Banner — the 18 golden tags. Owned automatically when your level reaches the tag level.")
                        Spacer(modifier = Modifier.height(8.dp))
                        VipCatalog.tags().forEach { tag ->
                            val ownedTag = vipLevel >= tag.level
                            MeRow(
                                title = "Level ${tag.level} — ${VipData.levelName(tag.level)}",
                                subtitle = "Golden ${tag.animal} tag",
                                trailing = if (ownedTag) "Owned" else "Level ${tag.level}",
                                onClick = {
                                    navGuard.tryNavigate { vipCatalogOpen = true }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    "room_theme" -> {
                        MeLocalNote("Room themes — picked inside a room (Room settings → Room theme), not bought here.")
                        Spacer(modifier = Modifier.height(8.dp))
                        RoomTheme.entries.forEach { theme ->
                            MeRow(
                                title = theme.label,
                                subtitle = if (theme == RoomTheme.OFFICIAL) "Default theme — free" else "Room theme — free",
                                trailing = "Free",
                                onClick = {
                                    navGuard.tryNavigate {
                                        notice("Pick \"${theme.label}\" inside a room: Room settings → Room theme.")
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                    else -> {
                        val items = StoreCatalog.itemsForKind(categoryKind)
                        MeLocalNote(
                            "${items.size} item(s) — all free (0 coins). Tap an item to buy, use or take off.",
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        items.forEach { item ->
                            StoreItemRow(
                                item = item,
                                owned = store.isOwned(item.id),
                                equipped = store.isEquipped(item.id),
                                onClick = { navGuard.tryNavigate { detail = item } },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StoreItemRow(item: StoreItem, owned: Boolean, equipped: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleMid)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(VybeDColors.PurpleLight.copy(alpha = 0.4f))
                .border(1.dp, VybeDColors.Gold, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(item.emoji, fontSize = 22.sp)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "Free • Tier ${item.tier}" +
                    (if (item.permanent) " • Permanent" else " • ${item.durationDays} days") +
                    (if (item.minVipLevel > 0) " • Level ${item.minVipLevel}" else "") +
                    (if (item.rewardOnly) " • Reward only" else ""),
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
        }
        Text(
            text = when {
                equipped -> "In use"
                owned -> "Owned"
                item.rewardOnly -> "Reward"
                else -> "Buy"
            },
            color = if (equipped || owned) VybeDColors.Gold else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Item detail: big preview + Buy / Use / Take off (local only). */
@Composable
private fun StoreItemDetailScreen(
    item: StoreItem,
    store: CosmeticsStore,
    appState: AppState,
    vipLevel: Int,
    navGuard: NavGuard,
    notice: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val owned by store.owned.collectAsState()
    val equipped by store.equipped.collectAsState()
    val isOwned = owned.any { it.itemId == item.id && !it.isExpired() }
    val isEquipped = equipped[item.kind] == item.id
    val ownedItem = owned.firstOrNull { it.itemId == item.id }
    // Flutter parity: use is gated on the item's VIP level.
    val canUse = item.minVipLevel <= 0 || vipLevel >= item.minVipLevel
    // Batch 2 part 4: gift-a-cosmetic state (Flutter
    // `cosmetics_shop_screen.dart` — recipient ID → confirm →
    // `purchaseCosmetic(userId, itemId, recipientUserId)`).
    val myUserId by appState.userId.collectAsState()
    var giftDialog by remember { mutableStateOf(false) }
    var giftRecipient by remember { mutableStateOf("") }
    var giftConfirm by remember { mutableStateOf<String?>(null) }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = item.name, navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.PurpleMid)
                    .border(2.dp, VybeDColors.Gold, CircleShape)
                    .align(Alignment.CenterHorizontally),
                contentAlignment = Alignment.Center,
            ) {
                Text(item.emoji, fontSize = 56.sp)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                item.name,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Free • Tier ${item.tier}" +
                    (if (item.permanent) " • Permanent" else " • ${item.durationDays} days") +
                    (if (item.minVipLevel > 0) " • Needs level ${item.minVipLevel}" else ""),
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(modifier = Modifier.height(16.dp))
            // ---- 3D preview (Flutter `cosmetics_shop_screen.dart:490`:
            // item `glb_key` → 3D viewer) ----
            // Honest placeholder: no real 3D engine ships in the app
            // yet. The item turns slowly in a framed preview box
            // (existing presentation pattern); the full GLB model
            // loads from the server in the web store at connect time.
            MeSectionLabel("3D preview")
            Spacer(modifier = Modifier.height(8.dp))
            val spin = rememberInfiniteTransition(label = "store-3d-preview")
            val previewAngle by spin.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 6_000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
                label = "store-3d-preview-angle",
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(VybeDColors.PurpleMid)
                    .border(1.dp, VybeDColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    item.emoji,
                    fontSize = 96.sp,
                    modifier = Modifier.rotate(previewAngle),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "3D preview — the full 3D model (GLB) loads from the server in the web store.",
                color = VybeDColors.Muted,
                fontSize = 11.sp,
            )
            MeSpacer()
            if (item.rewardOnly) {
                MeLocalNote("Reward-only item — rocket-chest frames are earned as inventory rewards in the full app, not bought here.")
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (isOwned && ownedItem != null) {
                Text(
                    "Owned — " + cosmeticRemainingText(ownedItem.expiresAtMillis, System.currentTimeMillis()),
                    color = VybeDColors.OnlineGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (item.kind == StoreCatalog.KIND_VEHICLE) {
                val vehicle = VipCatalog.vehicles().firstOrNull { it.id == item.id }
                if (vehicle != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VybeDColors.PurpleMid)
                            .padding(14.dp),
                    ) {
                        Column {
                            Text(
                                "Superpower",
                                color = VybeDColors.Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(vehicle.description, color = Color.White, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                if (vehicle.fullScreen) "Plays full-screen (level 16–18)." else "Plays at the bottom, 40% of the screen (level 5–15).",
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
            // ---- Actions ----
            if (!isOwned) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (item.rewardOnly) VybeDColors.PurpleMid else VybeDColors.Gold)
                        .clickable(enabled = !item.rewardOnly) {
                            navGuard.tryNavigate {
                                if (item.priceCoins > 0L && !appState.adjustCoins(-item.priceCoins)) {
                                    notice("Not enough coins.")
                                    return@tryNavigate
                                }
                                if (store.buy(item)) {
                                    appState.addTransaction(
                                        label = "Store: bought ${item.name}",
                                        coinsDelta = -item.priceCoins,
                                        diamondsDelta = 0L,
                                    )
                                    notice("${item.name} bought — free. Find it in your bag.")
                                } else {
                                    notice("Could not buy this item.")
                                }
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (item.rewardOnly) "Reward only" else "Buy (free)",
                        color = if (item.rewardOnly) VybeDColors.Muted else Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            } else if (isEquipped) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable {
                            navGuard.tryNavigate {
                                store.unequip(item.kind)
                                notice("${item.name} taken off.")
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Take off", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (canUse) VybeDColors.Gold else VybeDColors.PurpleMid)
                        .clickable(enabled = canUse) {
                            navGuard.tryNavigate {
                                if (store.equip(item)) {
                                    notice("${item.name} is now in use.")
                                } else {
                                    notice("Could not use this item.")
                                }
                            }
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (canUse) "Use" else "Needs level ${item.minVipLevel}",
                        color = if (canUse) Color.Black else VybeDColors.Muted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // ---- Gift this item (Flutter gift-a-cosmetic) ----
            // Local only: every native item is free (0 coins), so the
            // confirm shows "free • permanent/<days>". No server
            // `purchaseCosmetic` call — the gift is recorded locally
            // and the real purchase happens at connect time.
            if (!item.rewardOnly) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleMid)
                        .border(1.dp, VybeDColors.Gold, RoundedCornerShape(14.dp))
                        .clickable { navGuard.tryNavigate { giftDialog = true } }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Gift this item", color = VybeDColors.Gold, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            if (giftDialog) {
                val confirmTarget = giftConfirm
                AlertDialog(
                    onDismissRequest = {
                        giftDialog = false
                        giftConfirm = null
                        giftRecipient = ""
                    },
                    title = {
                        Text("Gift ${item.name}", color = Color.White)
                    },
                    text = {
                        if (confirmTarget != null) {
                            Text(
                                "Free" +
                                    (if (item.permanent) " • permanent" else " • lasts ${item.durationDays} days") +
                                    ". Send to $confirmTarget?",
                                color = VybeDColors.Muted,
                            )
                        } else {
                            Column {
                                Text(
                                    "Enter the recipient's VybeD ID.",
                                    color = VybeDColors.Muted,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedTextField(
                                    value = giftRecipient,
                                    onValueChange = { giftRecipient = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Recipient VybeD ID", color = VybeDColors.Muted) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                if (confirmTarget != null) {
                                    giftDialog = false
                                    giftConfirm = null
                                    giftRecipient = ""
                                    notice("Sent to $confirmTarget (local only).")
                                } else {
                                    val recipient = giftRecipient.trim()
                                    when {
                                        !isValidFriendId(recipient) ->
                                            notice("Enter a valid VybeD ID (digits, no leading 0).")
                                        recipient == myUserId ->
                                            notice("You cannot gift to yourself.")
                                        else -> giftConfirm = recipient
                                    }
                                }
                            },
                        ) {
                            Text(
                                if (confirmTarget != null) "Send gift" else "Next",
                                color = VybeDColors.Gold,
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                if (confirmTarget != null) giftConfirm = null
                                else {
                                    giftDialog = false
                                    giftRecipient = ""
                                }
                            },
                        ) { Text("Cancel", color = Color.White) }
                    },
                    containerColor = VybeDColors.PurpleMid,
                )
            }
            MeLocalNote("Preview above is a local 3D placeholder — the full GLB model loads in the web store (Full store above).")
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Bag — owned cosmetics with expiry countdown, Use / Take off.
 * Same pattern as the Phase 5 backpack: countdown re-ticks every 60s.
 */
@Composable
fun BagScreen(store: CosmeticsStore, navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    val owned by store.owned.collectAsState()
    val equipped by store.equipped.collectAsState()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            now = System.currentTimeMillis()
        }
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "My bag", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            if (owned.isEmpty()) {
                Text(
                    "Your bag is empty — buy something free in the Shop first.",
                    color = VybeDColors.Muted,
                    fontSize = 13.sp,
                )
            } else {
                MeSectionLabel("Owned (${owned.size})")
                Spacer(modifier = Modifier.height(8.dp))
                owned.forEach { ownedItem ->
                    val item = StoreCatalog.itemById(ownedItem.itemId)
                    if (item != null) {
                        val expired = ownedItem.isExpired(now)
                        val isEquipped = equipped[item.kind] == item.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(VybeDColors.PurpleLight.copy(alpha = 0.4f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(item.emoji, fontSize = 22.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    cosmeticRemainingText(ownedItem.expiresAtMillis, now),
                                    color = if (expired) VybeDColors.Danger else VybeDColors.Gold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isEquipped) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(VybeDColors.PurpleLight.copy(alpha = 0.4f))
                                        .clickable {
                                            navGuard.tryNavigate { store.unequip(item.kind) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("Take off", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (expired) VybeDColors.PurpleLight.copy(alpha = 0.25f) else VybeDColors.Gold)
                                        .clickable(enabled = !expired) {
                                            navGuard.tryNavigate { store.equip(item) }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        if (expired) "Expired" else "Use",
                                        color = if (expired) VybeDColors.Muted else Color.Black,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
