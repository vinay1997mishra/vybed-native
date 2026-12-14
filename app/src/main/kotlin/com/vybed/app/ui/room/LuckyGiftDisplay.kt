package com.vybed.app.ui.room

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.gifts.GiftImage
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lucky gift display UI — LOCAL ONLY (2026-12-08, reference video).
 *
 * The video is an EXAMPLE only (how it should look); the other app's
 * name/code is never used. Three pieces, all driven by
 * [RoomViewModel] state — this file only renders:
 *
 * 1. [LuckyTopBanner] — room-top purple-gold strip, golden wings +
 *    crown on top, winner DP + name + level left, "Win X by sending
 *    [gift]..." centre, big gold "×N" + "Times" + "Pro" badge right.
 *    Shows on a big Lucky win (multiplier >= 100x) and hides after a
 *    few seconds (the caller auto-dismisses it).
 * 2. [LuckySendStrip] — bright blue full-width strip, mid-screen,
 *    on every Lucky gift send: sender DP + name + "All mics" left,
 *    gift photo + big gold "×N" centre, red-gold "+coins" box +
 *    "receive" button right. Receive is REAL: it claims the win into
 *    the local wallet (see [RoomViewModel.claimLuckyWin]).
 * 3. [LuckyComboButton] — big pink/red circle, bottom right, "Combo":
 *    re-sends the last sent gift through the fast send path.
 * 4. [LuckyPackagesBanner] — orange/red pill at the top of the room
 *    (video UPDATE §5, crop 09): gift icon + avatar circle +
 *    "Large lucky packages!" + ">>". Shows ONLY while a Lucky
 *    event/package is active ([isLuckyPackagesActive]); tap opens
 *    the gift panel on its LUCKY tab.
 * 5. [GiftRibbonBanner] — Batch 2, part 3 (Flutter `_showGiftRibbon`
 *    + `GiftRibbonBanner`): full-width VIP ribbon for a room gift —
 *    VIP level BIG, sender → receiver, gift name. Same shared top
 *    slot as the Lucky banner (one at a time, right → 2s hold →
 *    left); published through [GiftRibbonBroadcast], which mirrors
 *    [LuckyWinBroadcast].
 * 6. [MonthTopGifterChip] + [MonthTopBanner] — Batch 2, part 3
 *    (Flutter `monthTopGifterInRoom` + `_monthTopBanner`): the
 *    month's top gifter, shown ONLY while they are in the room.
 *
 * No network here: no sockets, no API calls.
 */

/**
 * Top Lucky banner (video §1). Full width, gradient coloured by the
 * win's multiplier tier ([luckyBannerGradientHex]) with a gold
 * border, a gold "WIN" label and crown on top. One banner at a
 * time — the ViewModel keeps a single slot and the latest big win
 * replaces the one showing (there is no pre-existing top-banner queue
 * in the native room to integrate with).
 */
@Composable
fun LuckyTopBanner(banner: LuckyBanner) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Golden wings + crown above the strip (video: wings + crown
        // sit on top of the purple-gold banner).
        Text(
            text = "\uD83D\uDC51",
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.verticalGradient(
                        // Tier colours (video: the banner changes
                        // colour with the multiplier/win) — one
                        // mapping, see [luckyBannerGradientHex].
                        colors = luckyBannerGradientHex(banner.multiplier)
                            .map { Color(it) },
                    ),
                )
                .border(2.dp, VybeDColors.Gold, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Column {
                Text(
                    text = "WIN",
                    color = VybeDColors.GoldBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Winner DP + name + level (left).
                    UserAvatar(
                        imageUrl = null,
                        displayName = banner.winnerName,
                        modifier = Modifier.size(34.dp),
                        background = VybeDColors.PurpleDeep,
                        textColor = VybeDColors.Gold,
                        fontSize = 14.sp,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = banner.winnerName,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Level ${banner.winnerLevel}",
                            color = VybeDColors.Cream,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Win ${banner.winCoins} by sending ${banner.giftName}...",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    // Big gold multiplier + "Times" + "Pro" badge (right).
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatLuckyMultiplier(banner.multiplier),
                            color = VybeDColors.GoldBright,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            text = "Times",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Pro",
                            color = Color.Black,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VybeDColors.GoldBright)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Gift-send strip (video §2): bright blue, full width, mid-screen,
 * appears the moment a Lucky gift is sent. Left: sender DP + name +
 * "All mics". Centre: gift photo + big gold "×N" (combo count).
 * Right: red-gold "+coins" box + the "receive" button — tapping it
 * claims the win into the local wallet, exactly once.
 */
@Composable
fun LuckySendStrip(
    win: LuckyWin,
    onReceive: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFF1565C0),
                        Color(0xFF1E88E5),
                        Color(0xFF0D47A1),
                    ),
                ),
            )
            .border(1.dp, Color(0xFF90CAF9), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Sender DP + name + "All mics" (left).
            UserAvatar(
                imageUrl = null,
                displayName = win.senderName,
                modifier = Modifier.size(36.dp),
                background = VybeDColors.PurpleDeep,
                textColor = VybeDColors.Gold,
                fontSize = 15.sp,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Column {
                Text(
                    text = win.senderName,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "\uD83C\uDF81 All mics",
                    color = VybeDColors.Cream,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            // Gift photo + big gold combo count (centre).
            GiftImage(gift = win.gift, size = 40.dp)
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "×${win.count}",
                color = VybeDColors.GoldBright,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.weight(1f))
            // Red-gold "+coins" box + "receive" button (right).
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "+${win.winCoins}",
                    color = VybeDColors.GoldBright,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFD32F2F), Color(0xFFFF8F00)),
                            ),
                        )
                        .border(1.dp, VybeDColors.Gold, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onReceive,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VybeDColors.Gold,
                        contentColor = Color.Black,
                    ),
                    modifier = Modifier.height(30.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 12.dp,
                        vertical = 0.dp,
                    ),
                ) {
                    Text("receive", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

/**
 * Combo button (video §5): big pink/red circle, bottom right, "Combo"
 * written on it. Tap = re-send the last sent gift through the fast
 * send path (no waiting for the send effect — the fast-combo rule).
 */
@Composable
fun LuckyComboButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFFF5A7A), Color(0xFFD81B60)),
                ),
            )
            .border(2.dp, VybeDColors.GoldBright, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Combo",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * "Large lucky packages!" banner (video UPDATE §5, crop 09):
 * orange/red pill at the top of the room — gift icon + avatar
 * circle + "Large lucky packages!" + ">>" chevron.
 *
 * Shows ONLY while a Lucky event/package is active (see
 * [isLuckyPackagesActive] — the caller passes the ViewModel's
 * `luckyPackagesActive` state and hides the banner otherwise, so
 * this composable also no-ops when [packagesActive] is false).
 * Tap = open the gift panel on its LUCKY tab (the caller wires
 * [onClick] to the same open path as the bottom-bar gift button —
 * `sheet = RoomSheet.GIFT` — plus the LUCKY tab, see the wiring
 * snippet in the Part B report).
 *
 * The avatar circle is a generic Lucky avatar (no winner is passed
 * in — the signature stays minimal); the wiring may later pass the
 * latest winner's name through an optional `winnerName` param.
 */
@Composable
fun LuckyPackagesBanner(
    packagesActive: Boolean,
    onClick: () -> Unit,
) {
    if (!packagesActive) return
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFFA726),
                        Color(0xFFFF7043),
                        Color(0xFFE64A19),
                    ),
                ),
            )
            .border(2.dp, VybeDColors.GoldBright, RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Gift icon (left): the red lucky pouch from the crop.
            Text(text = "\uD83C\uDF81", fontSize = 26.sp)
            Spacer(modifier = Modifier.width(8.dp))
            // Avatar circle (centre-left): generic Lucky avatar.
            UserAvatar(
                imageUrl = null,
                displayName = "Lucky",
                modifier = Modifier.size(36.dp),
                background = VybeDColors.PurpleDeep,
                textColor = VybeDColors.Gold,
                fontSize = 15.sp,
                border = BorderStroke(2.dp, Color.White),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Large lucky packages!",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            // ">>" chevron (right): tap to open the Lucky panel.
            Text(
                text = ">>",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

/**
 * Shared gift-ribbon broadcast — Batch 2, part 3. Mirrors
 * [LuckyWinBroadcast]: ONE shared flow, single source, no per-room
 * copy. The ribbon goes through the SAME shared top slot as the
 * Lucky banner — one banner at a time, never stacked; a new ribbon
 * replaces the showing banner (and vice versa — the room renders
 * whichever was published last). The caller auto-dismisses after
 * [GIFT_RIBBON_VISIBLE_MS] (slide-in + 2s hold).
 */
object GiftRibbonBroadcast {

    private val _ribbon = MutableStateFlow<GiftRibbon?>(null)

    /** The latest gift ribbon, app-wide, or null. */
    val ribbon: StateFlow<GiftRibbon?> = _ribbon.asStateFlow()

    /** Publishes a ribbon to every room (sender's room included). */
    fun publish(ribbon: GiftRibbon) {
        _ribbon.value = ribbon
    }

    /** Clears the ribbon everywhere (auto-dismiss after a few seconds). */
    fun dismiss() {
        _ribbon.value = null
    }
}

/**
 * Gift ribbon banner (Flutter `GiftRibbonBanner`,
 * `widgets/gift_ribbon_banner.dart:41`): full-width VIP ribbon for
 * a room gift — aspect 3.0, tier gradient background, centre panel
 * (Flutter fractions x 0.315–0.685, y 0.40–0.72) in the tier's panel
 * colours, with the VIP level written BIG and bold (the most
 * prominent text), sender → receiver on one line, gift name below.
 *
 * The R2 ribbon image is NOT loaded (Flutter builds its URL from a
 * hidden asset-base URL the native app does not carry) — the tier
 * gradient + panel carry the design; see [GiftRibbon.kt]. The
 * banner is an ADDITION to the gift display, never a replacement.
 */
@Composable
fun GiftRibbonBanner(ribbon: GiftRibbon) {
    val colors = giftRibbonPanelColorsForVipLevel(ribbon.vipLevel)
    val tier = giftRibbonTierForVipLevel(ribbon.vipLevel) ?: GiftRibbonTier.BASIC
    val gradient = when (tier) {
        GiftRibbonTier.BASIC -> listOf(Color(0xFF8C641E), Color(0xFFD09E48), Color(0xFF8C641E))
        GiftRibbonTier.PREMIUM -> listOf(Color(0xFF1E0B33), Color(0xFF7B1FA2), Color(0xFF050508))
        GiftRibbonTier.ROYAL -> listOf(Color(0xFF300873), Color(0xFF7B1FA2), Color(0xFF300873))
        GiftRibbonTier.SUPER_PREMIUM -> listOf(Color(0xFF050508), Color(0xFFB71C1C), Color(0xFF050508))
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 4.dp)
            .aspectRatio(GIFT_RIBBON_ASPECT_RATIO)
            .clip(RoundedCornerShape(10.dp))
            .background(Brush.horizontalGradient(colors = gradient))
            .border(2.dp, VybeDColors.Gold, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        // Centre panel (Flutter fractions: x 0.315–0.685 → 37% wide,
        // y 0.40–0.72 → 32% tall), opaque so the names stay readable.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth(GIFT_RIBBON_PANEL_RIGHT - GIFT_RIBBON_PANEL_LEFT)
                .fillMaxHeight(GIFT_RIBBON_PANEL_BOTTOM - GIFT_RIBBON_PANEL_TOP)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(colors.panel))
                .border(1.dp, Color(colors.border), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "VIP ${ribbon.vipLevel}",
                color = Color(colors.vipText),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
            )
            Text(
                text = "${ribbon.senderName} → ${ribbon.receiverName}",
                color = Color(colors.nameText),
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ribbon.giftName,
                color = Color(colors.giftText),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Month top-gifter chip (Flutter `monthTopGifterInRoom`): a small
 * gold-bordered pill for the shared top slot — avatar + "Top
 * gifter" + name + compact sent total. Shows ONLY while the top
 * gifter is in the room (the caller filters with
 * [monthTopGifterInRoom] and hides the chip otherwise). Tap opens
 * the gift ranking (the caller wires [onClick]).
 */
@Composable
fun MonthTopGifterChip(
    top: MonthTopGifter,
    onClick: () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(VybeDColors.PurpleDeep.copy(alpha = 0.9f))
            .border(1.dp, VybeDColors.Gold, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        UserAvatar(
            imageUrl = top.avatarUrl,
            displayName = top.displayName,
            modifier = Modifier.size(28.dp),
            background = VybeDColors.PurpleMid,
            textColor = VybeDColors.Gold,
            fontSize = 12.sp,
            border = BorderStroke(1.dp, VybeDColors.Gold),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = "Top gifter",
                color = VybeDColors.GoldBright,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "${top.displayName} · ${compactCoinCount(top.sentCoins)}",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Month top-gifter banner (Flutter `_monthTopBanner`,
 * `room_gift_ranking_screen.dart:132`): the ranking-screen card —
 * avatar with a gold trophy badge, name, public ID, sent total.
 * Tap opens the ranking (the caller wires [onClick]).
 */
@Composable
fun MonthTopBanner(
    top: MonthTopGifter,
    onClick: () -> Unit = {},
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE60A0804))
            .border(1.dp, VybeDColors.Gold, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            UserAvatar(
                imageUrl = top.avatarUrl,
                displayName = top.displayName,
                modifier = Modifier.size(56.dp),
                background = VybeDColors.PurpleDeep,
                textColor = VybeDColors.Gold,
                fontSize = 20.sp,
            )
            // Gold trophy badge (Flutter: gold_trophy.png overlay).
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(VybeDColors.GoldBright)
                    .border(1.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "1",
                    color = Color.Black,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Monthly top gifter",
                color = VybeDColors.GoldBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = top.displayName,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "ID ${top.publicId} · ${compactCoinCount(top.sentCoins)} sent",
                color = VybeDColors.Cream,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
