package com.vybed.app.ui.gifts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.vybed.app.data.assetBaseUrl
import com.vybed.app.data.buildAssetUrl

/**
 * A gift's real photo — ONE shared composable for the gift-box tiles
 * and the sent-gift effect, never duplicated per screen.
 *
 * Loads the small thumb first ([giftThumbKey], 256px webp, ~30KB)
 * so the photo is on screen fast and Coil's disk cache makes every
 * repeat / continuous combo send instant; if the thumb is missing
 * (new upload) it falls back to the full photo ([giftImageKey]).
 * A gift with no photo key renders blank — emoji is never a
 * fallback (Mr. Wrong: gift image ya blank).
 *
 * [onReady] fires once the photo is actually on screen (or when
 * there is nothing to load / both loads failed), so the sent-gift
 * overlay never eats its display time waiting on a download.
 */
@Composable
fun GiftImage(
    gift: GiftItem,
    size: Dp,
    modifier: Modifier = Modifier,
    onReady: () -> Unit = {},
) {
    val thumbUrl = remember(gift.id) {
        buildAssetUrl(assetBaseUrl, giftThumbKey(gift))
    }
    val fullUrl = remember(gift.id) {
        buildAssetUrl(assetBaseUrl, giftImageKey(gift))
    }
    var useFull by remember(gift.id) { mutableStateOf(false) }
    val url = if (useFull) fullUrl else thumbUrl
    if (url.isBlank()) {
        LaunchedEffect(gift.id) { onReady() }
        Box(modifier = modifier.size(size))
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
                onReady()
            }
        },
    )
}
