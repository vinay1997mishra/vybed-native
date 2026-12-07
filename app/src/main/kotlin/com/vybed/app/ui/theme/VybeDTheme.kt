package com.vybed.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme

/**
 * VybeD purple-gold theme (Phase 1).
 *
 * Colours come from the Phase 0 `res/values/colors.xml` — the official app
 * colours: deep purple 1E0B33, mid purple 37275C, light purple 8B5D82,
 * gold D4AF37. App text is English (product rule).
 *
 * There is no light theme: the Flutter app is dark purple-gold everywhere
 * except the room main background and the Family background.
 */
object VybeDColors {
    val PurpleDeep = Color(0xFF1E0B33)
    val PurpleMid = Color(0xFF37275C)
    val PurpleLight = Color(0xFF8B5D82)
    val PurpleCard = Color(0xFF171E3D)
    val PurpleFallback = Color(0xFF202A52)
    val Gold = Color(0xFFD4AF37)
    val GoldBright = Color(0xFFFFD54A)
    val GoldDark = Color(0xFFB8860B)
    val GoldDeep = Color(0xFFD09A0A)
    val Cream = Color(0xFFF5EFE0)
    val Muted = Color(0xFFB8A6D9)
    val MutedDark = Color(0xFF8ECFFF)
    val Danger = Color(0xFFFF8D8D)
    val OnlineGreen = Color(0xFF55F0B5)
    val DarkText = Color(0xFF2A2140)
}

private val VybeDDarkScheme = darkColorScheme(
    primary = VybeDColors.Gold,
    onPrimary = Color.Black,
    primaryContainer = VybeDColors.GoldDark,
    onPrimaryContainer = Color.Black,
    secondary = VybeDColors.PurpleLight,
    onSecondary = Color.White,
    background = VybeDColors.PurpleDeep,
    onBackground = Color.White,
    surface = VybeDColors.PurpleMid,
    onSurface = Color.White,
    surfaceVariant = VybeDColors.PurpleLight,
    onSurfaceVariant = VybeDColors.Cream,
    error = VybeDColors.Danger,
    onError = Color.Black,
    outline = VybeDColors.Gold.copy(alpha = 0.42f),
)

@Composable
fun VybeDTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VybeDDarkScheme,
        typography = Typography(),
        content = content,
    )
}
