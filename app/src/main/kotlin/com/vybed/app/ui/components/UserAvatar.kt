package com.vybed.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.vybed.app.ui.theme.VybeDColors

/**
 * Shared animated avatar (GIF DP) — Phase 8 follow-up.
 *
 * Flutter parity: the Flutter app shows the user's DP everywhere
 * (`BackendApi.fileUrl(avatarKey)` — `/api/files?key=...`, or
 * `/api/user-files?key=...` for a private `users/<id>/dp/...` key),
 * and a DP can be an animated GIF. Native had no image loading at
 * all here — every DP was an initial-letter tile, `AsyncImage` was
 * unused, and `coil-gif` was not a dependency.
 *
 * This one component is now used at EVERY DP site (profile, room
 * seat, chat, Me tab, Discover/Party room rows, Message list, Visitors,
 * Party room cards, Blocklist, CP partner, Family rows): pass the
 * resolved image URL and the GIF animates (the global [ImageLoader]
 * in [com.vybed.app.VybeDApplication] registers
 * `ImageDecoderDecoder` on API 28+ / `GifDecoder` below); pass null
 * and the caller gets the exact initial-letter tile as before.
 *
 * Fallback rule (Mr. Wrong): on load failure the initial-letter tile
 * shows — NEVER an emoji fallback, and a DP never shows a blank box.
 * No crossfade: Coil's crossfade transition can swallow the animation
 * of an animated drawable, so images appear directly instead.
 *
 * `imageUrl` is null everywhere in the local-only build (no avatar
 * source until the backend connects — the backend file URL feeds it
 * at connect; the native client has no `fileUrl` helper yet, cf.
 * Flutter `BackendApi.fileUrl`),
 * so behaviour today is pixel-identical to the old tiles; the GIF
 * path is wired and unit-tested, not faked.
 */

/** Decoder the global loader uses for this SDK level (pure, tested). */
fun gifDecoderKind(sdkInt: Int): String =
    if (sdkInt >= 28) "imageDecoder" else "gif"

/** First letter of the display name, upper-cased; "?" when there is none. */
fun avatarInitial(displayName: String?): String {
    val first = displayName?.trim()?.firstOrNull() ?: return "?"
    return first.uppercase()
}

/** True when the URL points at a `.gif` (query/fragment ignored). */
fun isGifUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val path = url.substringBefore('?').substringBefore('#')
    return path.endsWith(".gif", ignoreCase = true)
}

@Composable
private fun AvatarInitial(
    initial: String,
    background: Color,
    textColor: Color,
    fontSize: TextUnit,
    shape: Shape,
    border: BorderStroke?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .then(if (border != null) Modifier.border(border, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initial,
            color = textColor,
            fontSize = fontSize,
            fontWeight = FontWeight.Black,
        )
    }
}

/**
 * Animated avatar: GIF / static image when [imageUrl] is set,
 * initial-letter tile otherwise (and while loading, and on error).
 *
 * [modifier] carries the size (e.g. `Modifier.size(48.dp)`); [shape]
 * is a circle for user DPs and a rounded rect for room/family tiles.
 */
@Composable
fun UserAvatar(
    imageUrl: String?,
    displayName: String?,
    modifier: Modifier = Modifier,
    background: Color = VybeDColors.PurpleMid,
    textColor: Color = VybeDColors.Gold,
    fontSize: TextUnit = 20.sp,
    shape: Shape = CircleShape,
    border: BorderStroke? = null,
    contentDescription: String? = null,
) {
    val initial = avatarInitial(displayName)
    if (imageUrl.isNullOrBlank()) {
        AvatarInitial(
            initial = initial,
            background = background,
            textColor = textColor,
            fontSize = fontSize,
            shape = shape,
            border = border,
            modifier = modifier,
        )
        return
    }
    // DP cache se turant: memory + disk dono hamesha on, crossfade
    // band (fade DP ko der se dikhata tha, GIF animation bhi rukta).
    val request = ImageRequest.Builder(LocalContext.current)
        .data(imageUrl)
        .memoryCachePolicy(CachePolicy.ENABLED)
        .diskCachePolicy(CachePolicy.ENABLED)
        .crossfade(false)
        .build()
    SubcomposeAsyncImage(
        model = request,
        contentDescription = contentDescription ?: displayName,
        modifier = modifier.clip(shape),
        contentScale = ContentScale.Crop,
        loading = {
            AvatarInitial(
                initial = initial,
                background = background,
                textColor = textColor,
                fontSize = fontSize,
                shape = shape,
                border = border,
                modifier = Modifier.fillMaxSize(),
            )
        },
        error = {
            AvatarInitial(
                initial = initial,
                background = background,
                textColor = textColor,
                fontSize = fontSize,
                shape = shape,
                border = border,
                modifier = Modifier.fillMaxSize(),
            )
        },
    )
}
