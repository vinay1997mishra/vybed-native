package com.vybed.app.ui.me

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.net.URLEncoder
import kotlinx.coroutines.launch

/**
 * Sharing screen (Batch 2 part 4, NEW file, LOCAL ONLY).
 *
 * Flutter parity (`screens/sharing_screen.dart`, verified read-only):
 * - Share text: `"Join my VybeD room: $title\nRoom ID: <id>"`.
 * - Actions, in order: Android Share (system share sheet), Copy Room
 *   ID, WhatsApp (`https://wa.me/?text=<encoded>`), Telegram
 *   (`https://t.me/share/url?url=&text=<encoded>`), Facebook,
 *   Instagram, Snapchat (last three fall back to the system share
 *   sheet, exactly like Flutter's `_systemShare`).
 * - Copy shows "Room ID copied."; every share records the platform
 *   via `onShared` — locally that is just a notice, no server call.
 *
 * The "Share with friends" row opens the local friends list.
 */

/** Share text for a room (Flutter `shareText`). */
fun shareTextForRoom(title: String, roomId: String): String =
    "Join my VybeD room: $title\nRoom ID: $roomId"

/** WhatsApp share link for [text] (Flutter `wa.me/?text=`). */
fun whatsappShareUrl(text: String): String =
    "https://wa.me/?text=" + URLEncoder.encode(text, "UTF-8")

/** Telegram share link for [text] (Flutter `t.me/share/url`). */
fun telegramShareUrl(text: String): String =
    "https://t.me/share/url?url=&text=" + URLEncoder.encode(text, "UTF-8")

/** The seven Flutter share actions, in Flutter order. */
enum class SharePlatform { SYSTEM, COPY, WHATSAPP, TELEGRAM, FACEBOOK, INSTAGRAM, SNAPCHAT }

/** Display label per share action. */
fun sharePlatformLabel(platform: SharePlatform): String = when (platform) {
    SharePlatform.SYSTEM -> "Android Share"
    SharePlatform.COPY -> "Copy Room ID"
    SharePlatform.WHATSAPP -> "WhatsApp"
    SharePlatform.TELEGRAM -> "Telegram"
    SharePlatform.FACEBOOK -> "Facebook"
    SharePlatform.INSTAGRAM -> "Instagram"
    SharePlatform.SNAPCHAT -> "Snapchat"
}

@Composable
fun SharingScreen(
    title: String,
    roomId: String,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onOpenFriends: () -> Unit = {},
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var friendsOpen by remember { mutableStateOf(false) }
    if (friendsOpen) {
        FriendsListScreen(navGuard = navGuard, onBack = { friendsOpen = false })
        return
    }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    val shareText = shareTextForRoom(title, roomId)

    fun systemShare() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        context.startActivity(Intent.createChooser(intent, "Share room"))
    }

    fun openUrl(url: String, fallback: () -> Unit) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure { fallback() }
    }

    fun onPlatform(platform: SharePlatform) {
        navGuard.tryNavigate {
            when (platform) {
                SharePlatform.SYSTEM -> systemShare()
                SharePlatform.COPY -> {
                    val clipboard =
                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("VybeD room ID", roomId))
                    notice("Room ID copied.")
                }
                SharePlatform.WHATSAPP -> openUrl(whatsappShareUrl(shareText)) { systemShare() }
                SharePlatform.TELEGRAM -> openUrl(telegramShareUrl(shareText)) { systemShare() }
                SharePlatform.FACEBOOK, SharePlatform.INSTAGRAM, SharePlatform.SNAPCHAT ->
                    systemShare()
            }
        }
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
            MeSubHeader(title = "Share", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = shareText,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            MeSpacer()
            for (platform in SharePlatform.entries) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .clickable { onPlatform(platform) }
                        .padding(vertical = 14.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = sharePlatformLabel(platform),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Share", color = VybeDColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            MeSpacer()
            MeRow(
                title = "Share with friends",
                subtitle = "Pick a friend from your local friends list",
                onClick = { navGuard.tryNavigate { friendsOpen = true } },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
