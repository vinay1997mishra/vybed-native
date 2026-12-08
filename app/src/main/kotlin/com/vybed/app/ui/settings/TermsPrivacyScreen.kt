package com.vybed.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Terms & Privacy — Phase 8 (was a dead "comes in Phase 2" notice on
 * the login screen, and missing from Settings entirely).
 *
 * A local in-app summary, not the full server legal text: this build
 * has no backend, so nothing leaves the phone and there are no
 * purchases. The full terms + privacy policy ship with the
 * server-backed app. The room rules it mirrors are the ones from the
 * Flutter room-rules dialog (be respectful, no harassment, no
 * illegal content — action may be taken against your account).
 */
@Composable
fun TermsPrivacyScreen(navGuard: NavGuard, onBack: () -> Unit) {
    BackHandler { onBack() }
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { navGuard.tryNavigate { onBack() } }) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Terms & Privacy",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            LegalSection(
                title = "Terms of Use (local summary)",
                body = "VybeD is a voice-chat app for meeting new friends. Be " +
                    "respectful to everyone in a room: no harassment, hate, " +
                    "or threats; no illegal content; no spam or scams. If you " +
                    "do any of this, action may be taken against your account. " +
                    "Room owners and admins may mute, kick, or ban people from " +
                    "their rooms. You must be old enough to use the app in your " +
                    "country. The full terms of use ship with the server-backed app.",
            )
            LegalSection(
                title = "Privacy (local summary)",
                body = "This build has no backend and no server: your profile, " +
                    "coins, gifts, and chats are stored only on this phone " +
                    "(local storage) and are never sent anywhere. Room chat is " +
                    "not saved on any server — messages disappear when you " +
                    "leave. Direct messages are saved on your phone only. " +
                    "Signing out clears the local profile. The full privacy " +
                    "policy ships with the server-backed app.",
            )
            LegalSection(
                title = "Refunds",
                body = "There are no purchases in this build — recharge and " +
                    "coin packs are Coming Soon, and no money is taken. The " +
                    "refunds policy ships with the server-backed app, when " +
                    "purchases exist.",
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun LegalSection(title: String, body: String) {
    Text(
        text = title,
        color = VybeDColors.Gold,
        fontSize = 16.sp,
        fontWeight = FontWeight.Black,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = body,
        color = Color.White,
        fontSize = 14.sp,
    )
    Spacer(modifier = Modifier.height(18.dp))
}
