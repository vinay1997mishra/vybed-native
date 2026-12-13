package com.vybed.app.ui.room

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.vybed.app.data.videoUrlForKey
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Vehicle entry effect — Phase 8 polish, NATIVE animation.
 *
 * When a user sits down in a room, they ride in on their vehicle:
 * the vehicle glyph slides in from the left with a gold trail,
 * pauses in the middle with the user's name, then fades (~2s total)
 * and auto-clears. No click handler — taps pass through, like the
 * gift overlay. Skipped entirely when entry/vehicle effects are
 * blocked (Basic Tools -> Block effects) — the ViewModel never sets
 * the effect in that case.
 *
 * Server video wired (2026-12-13): VIP5-18 ka vehicle MP4 asset
 * store se seedha chalta hai (VideoGiftView/ExoPlayer), VIP1-4 ka
 * entry banner image dikhta hai, aur emoji sirf fallback hai jab
 * video/banner load na ho. VIP16-18 full-screen, VIP5-15 neeche
 * 40% hissa, VIP1-4 banner neeche.
 */
@Composable
fun EntryEffectOverlay(effect: EntryEffect?, onClear: () -> Unit) {
    val current = effect ?: return
    val offsetX = remember(current.id) { Animatable(-400f) }
    val alpha = remember(current.id) { Animatable(1f) }

    LaunchedEffect(current.id) {
        // Video ko chalne ka time, banner/emoji chhota.
        launch { offsetX.animateTo(0f, tween(durationMillis = 700)) }
        delay(if (current.videoKey.isNotBlank()) 5000 else 1600)
        launch { alpha.animateTo(0f, tween(durationMillis = 400)) }
        delay(400)
        onClear()
    }

    // VIP16-18 full-screen (centre, bada); VIP1-15 neeche ke hisse me.
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (current.fullScreen) Alignment.Center else Alignment.BottomCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .alpha(alpha.value)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = if (current.fullScreen) 0.dp else 96.dp),
        ) {
            EntryVisual(current)
            if (current.vipLevel >= 1) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "VIP ${current.vipLevel}",
                    color = Color.Black,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(VybeDColors.GoldBright)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${current.userName} entered the room",
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.GoldBright)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}


/** Server video > entry banner > emoji fallback. */
@Composable
private fun EntryVisual(current: EntryEffect) {
    var videoFailed by remember(current.id) { mutableStateOf(false) }
    var bannerFailed by remember(current.id) { mutableStateOf(false) }
    val videoUrl = remember(current.id) { videoUrlForKey(current.videoKey) }
    val bannerUrl = remember(current.id) { videoUrlForKey(current.bannerKey) }
    when {
        current.videoKey.isNotBlank() && !videoFailed && videoUrl.isNotBlank() -> {
            androidx.compose.runtime.key(current.id) {
                VideoGiftView(
                    url = videoUrl,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (current.fullScreen) 1f else 0.4f),
                    onLoadFailed = { videoFailed = true },
                )
            }
        }
        current.bannerKey.isNotBlank() && !bannerFailed && bannerUrl.isNotBlank() -> {
            AsyncImage(
                model = bannerUrl,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth(),
                onError = { bannerFailed = true },
            )
        }
        else -> Text(
            text = current.vehicleEmoji,
            fontSize = if (current.fullScreen) 120.sp else 72.sp,
        )
    }
}
