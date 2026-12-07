package com.vybed.app.ui.room

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.theme.VybeDColors

/** One gift in the local demo catalogue (placeholder — backend later). */
data class LocalGift(
    val name: String,
    val cost: Int,
    val glyph: String,
)

/** The 10 gift categories (Dart parity). */
enum class GiftCategory(val label: String) {
    POPULAR("Popular"),
    NORMAL("Normal"),
    GIFT_BOX("Gift Box"),
    LUCKY("Lucky"),
    CP("CP"),
    COUNTRY("Country"),
    LUXURY("Luxury"),
    BACKPACK("Backpack"),
    EXCLUSIVE("Exclusive"),
    CUSTOM("Custom"),
}

/** Local demo gift catalogue — clearly local, no server involved. */
fun localGiftsFor(category: GiftCategory): List<LocalGift> = when (category) {
    GiftCategory.POPULAR -> listOf(
        LocalGift("Rose", 100, "\uD83C\uDF39"),
        LocalGift("Heart", 200, "\u2764\uFE0F"),
        LocalGift("Coffee", 300, "\u2615"),
        LocalGift("Crown", 1000, "\uD83D\uDC51"),
        LocalGift("Diamond Ring", 5000, "\uD83D\uDC8D"),
        LocalGift("Rocket", 9999, "\uD83D\uDE80"),
        LocalGift("Golden Car", 30000, "\uD83D\uDE97"),
        LocalGift("Castle", 100000, "\uD83C\uDFF0"),
    )
    GiftCategory.NORMAL -> listOf(
        LocalGift("Rose", 100, "\uD83C\uDF39"),
        LocalGift("Candy", 150, "\uD83C\uDF6C"),
        LocalGift("Beer", 500, "\uD83C\uDF7A"),
        LocalGift("Cake", 1000, "\uD83C\uDF82"),
        LocalGift("Perfume", 2000, "\uD83D\uDC84"),
        LocalGift("Watch", 5000, "\u231A"),
        LocalGift("Necklace", 10000, "\uD83D\uDC8E"),
        LocalGift("Diamond Ring", 5000, "\uD83D\uDC8D"),
    )
    GiftCategory.GIFT_BOX -> listOf(
        LocalGift("Small Box", 500, "\uD83C\uDF81"),
        LocalGift("Mystery Box", 2000, "\uD83C\uDF81"),
        LocalGift("Golden Box", 10000, "\uD83C\uDF81"),
        LocalGift("Treasure Chest", 30000, "\uD83D\uDC8E"),
    )
    GiftCategory.LUCKY -> listOf(
        LocalGift("Lucky Coin", 777, "\uD83E\uDE99"),
        LocalGift("Four-Leaf Clover", 1000, "\uD83C\uDF40"),
        LocalGift("Lucky Cat", 5000, "\uD83D\uDC31"),
        LocalGift("Golden 777", 7777, "\uD83C\uDFB0"),
        LocalGift("Fortune Bag", 20000, "\uD83D\uDCB0"),
    )
    GiftCategory.CP -> listOf(
        LocalGift("Couple Ring", 5200, "\uD83D\uDC8D"),
        LocalGift("Love Balloon", 1314, "\uD83C\uDF88"),
        LocalGift("Twin Hearts", 9999, "\uD83D\uDC95"),
        LocalGift("Wedding Bells", 52000, "\uD83D\uDD14"),
    )
    GiftCategory.COUNTRY -> listOf(
        LocalGift("Flag", 100, "\uD83C\uDFC1"),
        LocalGift("Landmark", 5000, "\uD83D\uDDFC"),
        LocalGift("Festival", 10000, "\uD83C\uDF86"),
    )
    GiftCategory.LUXURY -> listOf(
        LocalGift("Sports Car", 100000, "\uD83C\uDFCE\uFE0F"),
        LocalGift("Yacht", 300000, "\uD83D\uDEE5\uFE0F"),
        LocalGift("Private Jet", 500000, "\u2708\uFE0F"),
        LocalGift("Island", 1000000, "\uD83C\uDFDD\uFE0F"),
    )
    GiftCategory.BACKPACK -> listOf(
        LocalGift("Backpack Gift", 100, "\uD83C\uDF92"),
        LocalGift("Stored Rose", 100, "\uD83C\uDF39"),
        LocalGift("Stored Crown", 1000, "\uD83D\uDC51"),
    )
    GiftCategory.EXCLUSIVE -> listOf(
        LocalGift("Dragon", 50000, "\uD83D\uDC09"),
        LocalGift("Phoenix", 100000, "\uD83D\uDC26"),
        LocalGift("Unicorn", 200000, "\uD83E\uDD84"),
    )
    GiftCategory.CUSTOM -> listOf(
        LocalGift("Custom Gift", 100, "\u2728"),
        LocalGift("Custom Deluxe", 1000, "\uD83C\uDF1F"),
    )
}

/**
 * Gift panel — Phase 3 part B, LOCAL ONLY.
 *
 * 10 category tabs, a gift grid (name + coin cost), tap a gift to
 * select it, Send sends it locally: the ViewModel bumps the combo
 * counter and adds a gift event line to the room chat. Nothing is
 * sent anywhere — the catalogue is a local demo catalogue.
 */
@Composable
fun GiftPanel(
    viewModel: RoomViewModel,
    onNotice: (String) -> Unit,
    onClose: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsState()
    var category by remember { mutableStateOf(GiftCategory.POPULAR) }
    var selected by remember { mutableStateOf<LocalGift?>(null) }
    val gifts = remember(category) { localGiftsFor(category) }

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
            if (uiState.giftCombo > 0) {
                Text(
                    text = "Combo x${uiState.giftCombo}",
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
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Local demo catalogue — gifts are sent locally only.",
            color = VybeDColors.Muted,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.height(12.dp))

        // ---- 10 category tabs ----
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(GiftCategory.entries) { cat ->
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

        // ---- Gift grid ----
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp),
        ) {
            items(gifts) { gift ->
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
                        .padding(vertical = 10.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = gift.glyph, fontSize = 30.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = gift.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "${gift.cost} coins",
                        color = VybeDColors.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        // ---- Send row ----
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = selected?.let { "${it.glyph} ${it.name} — ${it.cost} coins" }
                    ?: "Pick a gift first",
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
                    viewModel.sendGift(gift.name, gift.cost)
                    onNotice("${gift.name} sent (local only) — Combo x${uiState.giftCombo + 1}")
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
