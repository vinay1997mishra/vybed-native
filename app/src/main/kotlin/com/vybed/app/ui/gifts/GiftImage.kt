package com.vybed.app.ui.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vybed.app.data.assetBaseUrl
import com.vybed.app.data.buildAssetUrl
import com.vybed.app.ui.theme.VybeDColors

/**
 * A gift's real photo — ONE shared composable for the gift-box tiles
 * and the sent-gift show, never duplicated per screen.
 *
 * Loads the small thumb first ([giftThumbKey], 256px webp, ~30KB)
 * so the photo is on screen fast and Coil's disk cache makes every
 * repeat / continuous combo send instant; if the thumb is missing
 * (new upload) it falls back to the full photo ([giftImageKey] —
 * the server `asset_key` when the server sent one).
 *
 * A gift whose photo is missing or fails to load renders the
 * designed [GiftFallbackArt] — never a blank box, never an emoji
 * (jeevant rule: a sent gift is always visible). The real fix for a
 * missing photo is server media for that gift; the fallback only
 * keeps the show alive until that media lands.
 *
 * [onReady] fires once the photo is actually on screen (or the
 * fallback is), so the sent-gift overlay never eats its display
 * time waiting on a download.
 */
@Composable
fun GiftImage(
    gift: GiftItem,
    size: Dp,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
    // The sent-gift show passes false: no background / yellow
    // curtain behind a flying gift, ever (2026-12-19). The gift
    // box keeps its designed tile look.
    showBackground: Boolean = true,
) {
    // Keyed on the media keys too: a server catalog refresh that
    // gives this gift a real photo replaces the fallback at once.
    val mediaKey = gift.id + "|" + gift.assetKey + "|" + gift.svgaKey
    val thumbUrl = remember(mediaKey) {
        buildAssetUrl(assetBaseUrl, giftThumbKey(gift))
    }
    val fullUrl = remember(mediaKey) {
        buildAssetUrl(assetBaseUrl, giftImageKey(gift))
    }
    var useFull by remember(mediaKey) { mutableStateOf(thumbUrl.isBlank()) }
    var failed by remember(mediaKey) { mutableStateOf(false) }
    val url = if (useFull) fullUrl else thumbUrl
    if (failed || url.isBlank()) {
        LaunchedEffect(mediaKey) { onReady() }
        GiftFallbackArt(
            giftName = gift.name,
            size = size,
            modifier = modifier,
            showBackground = showBackground,
        )
        return
    }
    AsyncImage(
        model = url,
        contentDescription = gift.name,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size),
        onSuccess = { onReady() },
        onError = {
            if (!useFull && fullUrl.isNotBlank() && fullUrl != thumbUrl) {
                useFull = true
            } else {
                failed = true
            }
        },
    )
}

/**
 * Designed fallback art for a gift with no loadable photo: a
 * crystal-gradient orb with a gift glyph and the gift's name.
 * Never blank, never an emoji, no gold circle border trapping the
 * gift. Shared by the gift box, the big jeevant show and anywhere
 * else a gift photo can be missing.
 */
@Composable
fun GiftFallbackArt(
    giftName: String,
    size: Dp,
    modifier: Modifier = Modifier,
    showBackground: Boolean = true,
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                if (showBackground) {
                    Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFF3C4),
                                    Color(0xFFFF8FC7),
                                    Color(0xFF7B2FF7),
                                ),
                            ),
                        )
                        .border(2.dp, VybeDColors.GoldBright, CircleShape)
                } else {
                    // Flying sent gift: transparent behind it —
                    // no yellow curtain, no border, no shadow.
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.CardGiftcard,
                contentDescription = giftName,
                tint = Color.White,
                modifier = Modifier.size(size * 0.34f),
            )
            if (size >= 56.dp) {
                Text(
                    text = giftName,
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = (size.value * 0.09f).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
    }
}
