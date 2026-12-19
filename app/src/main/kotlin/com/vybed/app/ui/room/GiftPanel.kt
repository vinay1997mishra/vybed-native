package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.gifts.BackpackStore
import com.vybed.app.ui.gifts.CustomGiftStore
import com.vybed.app.ui.gifts.GiftCategory
import com.vybed.app.ui.gifts.GiftFavorites
import com.vybed.app.ui.gifts.GiftImage
import com.vybed.app.ui.gifts.GiftItem
import com.vybed.app.ui.gifts.LOCAL_FALLBACK_NOTE
import com.vybed.app.ui.gifts.ResolvedCategoryGifts
import com.vybed.app.ui.gifts.emptyGiftsMessage
import com.vybed.app.ui.gifts.giftById
import com.vybed.app.ui.gifts.giftItemForOwned
import com.vybed.app.ui.gifts.resolveCategoryGifts
import com.vybed.app.ui.gifts.searchGifts
import com.vybed.app.data.svgaUrlForKey
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** One gift as shown in the panel grid (backpack gifts carry a count). */
private data class PanelGift(
    val item: GiftItem,
    val ownedCount: Int? = null,
)

/**
 * Gift panel — SERVER FIRST (jeevant, 2026-12-18).
 *
 * The catalog comes from the server (`GET /api/gifts/catalog`,
 * disk-cached by the ViewModel) merged over the bundled list, so
 * gifts, photos and prices are server truth; the bundled list is
 * only the offline/failure fallback, labelled with
 * [LOCAL_FALLBACK_NOTE]. 10 category tabs (CP always empty — CP
 * gifts are dropped), search, favourites, recipient picker
 * ("All in room" default), Send. Sending is optimistic on tap and
 * confirmed by the server behind it (see
 * [RoomViewModel.sendGiftToRecipients]); backpack gifts consume
 * owned copies instead of coins.
 */
@Composable
fun GiftPanel(
    viewModel: RoomViewModel,
    initialCategory: GiftCategory = GiftCategory.POPULAR,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val backpackStore = remember { BackpackStore.get(context) }
    val customStore = remember { CustomGiftStore.get(context) }
    val favorites = remember { GiftFavorites.get(context) }

    // Perf: collect only the combo slice — the whole room uiState
    // used to recompose the entire panel on every room change.
    val giftCombo by remember(viewModel) {
        viewModel.uiState.map { it.giftCombo }.distinctUntilChanged()
    }.collectAsState(initial = 0)
    val coins by viewModel.coins.collectAsState()
    // Real-time Lucky prize pool (local only, grows 10% per Lucky send).
    val luckyPrizePool by viewModel.luckyPrizePool.collectAsState()
    val ownedBackpack by backpackStore.owned.collectAsState()
    // Server catalog (merged, disk-cached) + load-failed flag.
    val serverGifts by viewModel.serverGifts.collectAsState()
    val catalogLoadFailed by viewModel.giftCatalogLoadFailed.collectAsState()
    LaunchedEffect(viewModel) { viewModel.loadServerGiftCatalog() }
    val customGifts by customStore.gifts.collectAsState()
    val favoriteIds by favorites.ids.collectAsState()

    var category by remember(initialCategory) { mutableStateOf(initialCategory) }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<GiftItem?>(null) }
    // Combo count (Flutter room_screen.dart:4416): how many copies go
    // to EACH selected user in one send (4 users x combo 7 = 28 sends).
    var selectedCount by remember { mutableStateOf(1) }
    // Combo timer (Flutter _startGiftComboTimer, 5s ring): the
    // deadline the ring drains towards, the millis left on it, and
    // the coins spent in this combo run (shown in the combo chip).
    var comboDeadlineMs by remember { mutableLongStateOf(0L) }
    var comboRunTotal by remember { mutableLongStateOf(0L) }
    // null = "All in room" (every seated user). Tapping a person
    // switches to just that person; tapping more adds them.
    var selectedRecipientIds by remember { mutableStateOf<Set<String>?>(null) }

    // One user, one row in the "To:" picker: the seated list is
    // deduped by user id (first occurrence wins, order kept, nobody
    // dropped) so the same person can never appear twice.
    val recipients = dedupeRecipients(viewModel.seatedRecipients)
    val allRecipientIds = recipients.map { it.id }
    val effectiveRecipients = remember(selectedRecipientIds, recipients) {
        val wanted = selectedRecipientIds ?: allRecipientIds
        dedupeRecipients(recipients.filter { it.id in wanted })
    }

    val backpackItems = remember(ownedBackpack) {
        ownedBackpack.map { giftItemForOwned(it) }
    }
    val customItems = remember(customGifts) {
        customGifts.map { it.toGiftItem() }
    }

    // Gifts for the current tab (backpack gifts carry their owned
    // count). Server catalog first (remoteGifts); a failed/empty
    // server list falls back to the saved bundled gifts with the
    // note — never a bare empty grid.
    val resolvedGifts = remember(
        category, backpackItems, customItems, ownedBackpack, serverGifts,
    ) {
        if (category == GiftCategory.BACKPACK) {
            ResolvedCategoryGifts(
                gifts = ownedBackpack.map { giftItemForOwned(it) },
                usedLocalFallback = false,
            )
        } else {
            resolveCategoryGifts(
                category, backpackItems, customItems,
                remoteGifts = serverGifts,
            )
        }
    }
    val usedLocalFallback = resolvedGifts.usedLocalFallback || catalogLoadFailed
    val displayGifts: List<PanelGift> = remember(resolvedGifts, ownedBackpack) {
        if (category == GiftCategory.BACKPACK) {
            ownedBackpack.map { PanelGift(giftItemForOwned(it), it.count) }
        } else {
            resolvedGifts.gifts.map { PanelGift(it) }
        }
    }
    val visibleGifts = remember(displayGifts, search) {
        if (search.isBlank()) displayGifts
        else {
            val filtered = searchGifts(displayGifts.map { it.item }, search).toSet()
            displayGifts.filter { it.item in filtered }
        }
    }

    val favoriteGifts = remember(favoriteIds, serverGifts) {
        favoriteIds.mapNotNull { id ->
            serverGifts?.firstOrNull { it.id == id } ?: giftById(id)
        }
    }

    val totalCost = selected?.let {
        giftSendTotal(it.coinCost, selectedCount, effectiveRecipients.size)
    } ?: 0L
    // Batch 2 integration: the whole count goes out in ONE call
    // (`sendGiftToRecipients(..., count = selectedCount)` charges
    // price x count x recipients once) — no per-copy loop, no cap.
    val tapCost = totalCost

    // Prefetch visible SVGA gifts into permanent disk + memory
    // cache while the panel is open, so the first send shows
    // instantly instead of downloading + parsing on tap.
    LaunchedEffect(visibleGifts) {
        prefetchSvgaGifts(
            context,
            visibleGifts.map { it.item }
                .filter { shouldPlaySvga(it.svgaKey, it.coinCost) }
                .take(24)
                .map { svgaUrlForKey(it.svgaKey) },
        )
        // Thumb prefetch: send dabate hi gift dikhe, download ka
        // wait nahi (Coil disk cache; repeat instant).
        val imageLoader = coil.Coil.imageLoader(context)
        visibleGifts.map { it.item }.take(48).forEach { gift ->
            val thumbKey = com.vybed.app.ui.gifts.giftThumbKey(gift)
                .ifBlank { com.vybed.app.ui.gifts.giftImageKey(gift) }
            val url = com.vybed.app.data.buildAssetUrl(
                com.vybed.app.data.assetBaseUrl, thumbKey,
            )
            if (url.isNotBlank()) {
                imageLoader.enqueue(
                    coil.request.ImageRequest.Builder(context).data(url).build(),
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Gifts",
                color = VybeDColors.Gold,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "$coins coins",
                color = VybeDColors.GoldBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            if (giftCombo > 0) {
                Spacer(modifier = Modifier.width(8.dp))
                // Combo chip: count + seconds left on the 5s ring +
                // the run's coin total (Flutter: count + total state).
                Text(
                    text = comboChipLabel(giftCombo, comboDeadlineMs, comboRunTotal),
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.GoldBright)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        // 5s combo ring (Flutter _startGiftComboTimer): drains while
        // the combo is alive; expiry hides the combo (effect above).
        if (giftCombo > 0 && comboDeadlineMs > 0L) {
            Spacer(modifier = Modifier.height(6.dp))
            ComboRing(
                deadlineMs = comboDeadlineMs,
                onExpire = {
                    viewModel.resetGiftCombo()
                    comboRunTotal = 0L
                    comboDeadlineMs = 0L
                },
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (serverGifts != null) {
                "Gifts load from the server — receiver gets the real gift."
            } else {
                LOCAL_FALLBACK_NOTE
            },
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Search ----
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search gifts") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- 10 category tabs ----
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(GiftCategory.entries, key = { it.name }) { cat ->
                val isSelected = cat == category
                Text(
                    text = cat.label,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard,
                        )
                        .clickable { category = cat; selected = null }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Lucky prize pool + rebate strip (LUCKY tab only) ----
        // Video §3/§6: "Real-time prize pool" in gold, growing with
        // every Lucky send, and "You can get up to 1000 times the
        // coin rebate". Local only — no server pool exists.
        if (category == GiftCategory.LUCKY) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VybeDColors.Gold.copy(alpha = 0.15f))
                    .border(1.dp, VybeDColors.Gold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Real-time prize pool $luckyPrizePool",
                    color = VybeDColors.GoldBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = LUCKY_REBATE_TEXT,
                    color = VybeDColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---- Favorites row (top of Popular only) ----
        if (category == GiftCategory.POPULAR && favoriteGifts.isNotEmpty()) {
            Text(
                text = "\u2605 Favorites",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(favoriteGifts, key = { it.id }) { gift ->
                    val isSelected = gift == selected
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) VybeDColors.Gold.copy(alpha = 0.25f)
                                else VybeDColors.PurpleCard,
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) VybeDColors.Gold
                                else VybeDColors.Gold.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { selected = gift }
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        GiftImage(gift = gift, size = 40.dp)
                        Text(
                            text = gift.name,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---- Recipient picker ----
        Text(
            text = "Send to",
            color = VybeDColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item {
                val isAll = selectedRecipientIds == null
                Text(
                    text = "All in room (${recipients.size})",
                    color = if (isAll) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isAll) VybeDColors.Gold else VybeDColors.PurpleCard,
                        )
                        .clickable { selectedRecipientIds = null }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
            items(recipients, key = { it.id }) { recipient ->
                val isSelected = recipient.id in (selectedRecipientIds ?: emptySet())
                Text(
                    text = recipient.displayName,
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard,
                        )
                        .clickable {
                            selectedRecipientIds = when (val current = selectedRecipientIds) {
                                null -> setOf(recipient.id)
                                else -> if (recipient.id in current) {
                                    current - recipient.id
                                } else {
                                    current + recipient.id
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Custom-gift creator (Custom tab only) ----
        if (category == GiftCategory.CUSTOM) {
            CustomGiftCreator(
                onCreate = { name, cost, emoji ->
                    val created = customStore.create(name, cost, emoji)
                    if (created == null) {
                        onNotice("Enter a name and a valid cost first.")
                    } else {
                        onNotice("Custom gift \"${created.name}\" created.")
                    }
                },
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // ---- Gift grid ----
        // Local-fallback note: when the saved catalogue stood in for a
        // failed / empty server fetch, say so — the gifts are still here.
        if (usedLocalFallback && visibleGifts.isNotEmpty()) {
            Text(
                text = LOCAL_FALLBACK_NOTE,
                color = VybeDColors.GoldBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                textAlign = TextAlign.Center,
            )
        }
        if (visibleGifts.isEmpty()) {
            Text(
                text = emptyGiftsMessage(category, search, usedLocalFallback),
                color = VybeDColors.Muted,
                fontSize = 13.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                textAlign = TextAlign.Center,
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp),
            ) {
                items(visibleGifts, key = { it.item.id }) { panelGift ->
                    val gift = panelGift.item
                    val isSelected = gift == selected
                    val isFavorite = gift.id in favoriteIds
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) VybeDColors.Gold.copy(alpha = 0.25f)
                                else VybeDColors.PurpleCard,
                            )
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) VybeDColors.Gold
                                else VybeDColors.Gold.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(12.dp),
                            )
                            .clickable { selected = gift },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            GiftImage(gift = gift, size = 48.dp)
                            Spacer(modifier = Modifier.height(4.dp))
                            // R4 F10: names wrap instead of cutting off —
                            // the longest catalogue names are 23 chars
                            // ("Ultimate Royal Universe",
                            // "Diamond Universe Throne"); at 10 sp they
                            // fit in 3 lines even on a 360 dp phone, so
                            // no name ever ellipsizes here.
                            Text(
                                text = gift.name,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                lineHeight = 12.sp,
                            )
                            Text(
                                text = "${gift.coinCost} coins",
                                color = VybeDColors.Gold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (gift.vipLevel > 0) {
                                Text(
                                    text = "VIP ${gift.vipLevel}",
                                    color = VybeDColors.GoldBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            panelGift.ownedCount?.let { count ->
                                Text(
                                    text = "Owned x$count",
                                    color = VybeDColors.OnlineGreen,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Text(
                            text = if (isFavorite) "\u2605" else "\u2606",
                            color = if (isFavorite) VybeDColors.GoldBright else VybeDColors.Muted,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable { favorites.toggle(gift.id) }
                                .padding(6.dp),
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Combo count selector (Flutter room_screen.dart:4416) ----
        // Chips 1 / 7 / 77 / 177 / 777 / 7777: that many copies go to
        // EACH selected user. 77 always runs the top Lucky banner
        // (settled strip rule — see GiftCountStore.kt).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Combo",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(modifier = Modifier.weight(1f))
            GIFT_COUNT_OPTIONS.forEach { count ->
                val isSelected = count == selectedCount
                Text(
                    text = count.toString(),
                    color = if (isSelected) Color.Black else Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) VybeDColors.Gold else VybeDColors.PurpleCard,
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) VybeDColors.Gold
                            else VybeDColors.Gold.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .clickable { selectedCount = count }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Send row ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selected?.let {
                    "${it.name} — ${it.coinCost} coins x $selectedCount x ${effectiveRecipients.size} = $totalCost coins"
                } ?: "Pick a gift first",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val gift = selected
                    if (gift == null) {
                        onNotice("Pick a gift first.")
                        return@Button
                    }
                    if (effectiveRecipients.isEmpty()) {
                        onNotice("Pick at least one recipient.")
                        return@Button
                    }
                    val ids = effectiveRecipients.map { it.id }
                    // One call, whole count (fire-and-forget — no
                    // waiting for the gift effect, per the combo rule).
                    val people = if (ids.size == 1) "person" else "people"
                    if (category == GiftCategory.BACKPACK) {
                        // Backpack gifts consume owned copies, not coins.
                        val needed = backpackCopiesNeeded(selectedCount, ids.size)
                        val owned = backpackStore.countOf(gift.id)
                        if (owned < needed) {
                            onNotice("Not enough ${gift.name} in backpack (have $owned, need $needed).")
                            return@Button
                        }
                        if (!viewModel.sendGiftToRecipients(gift, ids, fromBackpack = true, count = selectedCount)) {
                            onNotice("Could not send ${gift.name}.")
                            return@Button
                        }
                        repeat(selectedCount * ids.size) { backpackStore.useGift(gift.id) }
                        comboDeadlineMs = System.currentTimeMillis() + GIFT_COMBO_WINDOW_MS
                        onNotice("${gift.name} x$selectedCount sent from backpack to ${ids.size} $people")
                        selectedCount = 1
                    } else {
                        if (coins < tapCost) {
                            onNotice(
                                "Not enough coins — ${gift.name} x$selectedCount x${ids.size} " +
                                    "costs $tapCost coins (balance $coins).",
                            )
                            return@Button
                        }
                        if (!viewModel.sendGiftToRecipients(gift, ids, count = selectedCount)) {
                            onNotice("Could not send ${gift.name}.")
                            return@Button
                        }
                        comboRunTotal += tapCost
                        comboDeadlineMs = System.currentTimeMillis() + GIFT_COMBO_WINDOW_MS
                        onNotice("${gift.name} x$selectedCount sent to ${ids.size} $people ($tapCost coins)")
                        selectedCount = 1
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VybeDColors.Gold,
                    contentColor = Color.Black,
                ),
            ) {
                Text("Send", fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Done",
            color = VybeDColors.Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.End)
                .clickable { onClose() }
                .padding(6.dp),
        )
    }
}

/** Name + cost + emoji fields for creating a local custom gift. */
@Composable
private fun CustomGiftCreator(
    onCreate: (name: String, cost: Long, emoji: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("\u2728") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VybeDColors.PurpleCard)
            .padding(12.dp),
    ) {
        Text(
            text = "Create a custom gift (local only)",
            color = VybeDColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Gift name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = costText,
                onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Cost (coins)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedTextField(
                value = emoji,
                onValueChange = { emoji = it },
                label = { Text("Emoji") },
                singleLine = true,
                modifier = Modifier.width(96.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = {
                onCreate(name, costText.toLongOrNull() ?: -1L, emoji)
                if (name.isNotBlank() && (costText.toLongOrNull() ?: -1L) >= 0) {
                    name = ""
                    costText = ""
                    emoji = "\u2728"
                }
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = VybeDColors.Gold,
                contentColor = Color.Black,
            ),
            modifier = Modifier.align(Alignment.End),
        ) {
            Text("Create gift", fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * Combo chip label with its own 100ms tick — only this text
 * recomposes while the ring drains, never the whole panel/grid.
 */
@Composable
private fun comboChipLabel(combo: Int, deadlineMs: Long, runTotal: Long): String {
    var remainingMs by remember(deadlineMs) { mutableLongStateOf(0L) }
    LaunchedEffect(deadlineMs) {
        if (deadlineMs <= 0L) return@LaunchedEffect
        while (true) {
            val remaining = deadlineMs - System.currentTimeMillis()
            remainingMs = remaining.coerceAtLeast(0L)
            if (remaining <= 0L) break
            delay(100L)
        }
    }
    return buildString {
        append("Combo x$combo")
        if (deadlineMs > 0L) {
            append(" \u00B7 ${comboSecondsRemaining(GIFT_COMBO_WINDOW_MS - remainingMs)}s")
        }
        if (runTotal > 0L) append(" \u00B7 $runTotal coins")
    }
}

/**
 * 5s combo ring with its own 100ms tick; on expiry hides the combo
 * (Flutter _hideGiftCombo) via [onExpire]. Only the ring recomposes.
 */
@Composable
private fun ComboRing(deadlineMs: Long, onExpire: () -> Unit) {
    var remainingMs by remember(deadlineMs) { mutableLongStateOf(GIFT_COMBO_WINDOW_MS) }
    LaunchedEffect(deadlineMs) {
        if (deadlineMs <= 0L) return@LaunchedEffect
        while (true) {
            val remaining = deadlineMs - System.currentTimeMillis()
            if (remaining <= 0L) {
                onExpire()
                break
            }
            remainingMs = remaining
            delay(100L)
        }
    }
    LinearProgressIndicator(
        progress = { comboRingFraction(GIFT_COMBO_WINDOW_MS - remainingMs) },
        color = VybeDColors.Gold,
        trackColor = VybeDColors.PurpleCard,
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp)),
    )
}
