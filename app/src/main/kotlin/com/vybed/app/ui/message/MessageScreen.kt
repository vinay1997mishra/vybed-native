package com.vybed.app.ui.message

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch

/**
 * Message tab — DM inbox (Dart `MessagesScreen` in `messages_screen.dart`).
 *
 * Phase 1 state: the inbox list itself is an empty state. The inbox data
 * comes from `GET /api/messages/inbox`, which is NOT among the 9 calls in
 * the Phase 1 data contract, so there is no real conversation to show yet
 * — and (per the Dart rule) no demo/fake conversations are shown either.
 * The Dart empty-state text is kept verbatim: "No conversations yet".
 *
 * TODO Phase 2: inbox API + conversation screen (text/pic/gift DM,
 * unread badges, mute/delete actions — Dart `MessagesScreen`).
 */
@Composable
fun MessageScreen(navGuard: NavGuard) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp),
            ) {
                Text(
                    text = "Messages",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                IconButton(
                    onClick = {
                        navGuard.tryNavigate {
                            // TODO Phase 2: new-message / user-picker flow.
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    "Starting a chat comes in Phase 2.",
                                )
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New message (TODO Phase 2)",
                        tint = VybeDColors.Gold,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Mail,
                        contentDescription = null,
                        tint = VybeDColors.PurpleLight,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    Text(
                        text = "No conversations yet",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Your direct messages will appear here.",
                        color = VybeDColors.Muted,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
