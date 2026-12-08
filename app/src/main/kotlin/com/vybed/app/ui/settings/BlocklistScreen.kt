package com.vybed.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import com.vybed.app.data.api.BackendApi
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.profile.PublicProfileHost
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Blocklist screen — Phase 8 follow-up (Settings gaps).
 *
 * Flutter parity (`screens/settings_function_screens.dart`, BlocklistScreen):
 * blocked users as rows (avatar initial, display name, public ID) with an
 * Unblock button each; empty state "No blocked users". Blocking happens
 * from the room admin sheet or a profile; this screen only lists +
 * unblocks. Unblocking removes the local row AND syncs to the server
 * (`POST /api/social/block`) when [backendApi] is attached; opening
 * the screen pulls the server list in ([BlocklistStore.refreshFromServer]).
 * Rows are keyed by user id so unblocking never reuses the wrong row.
 */
@Composable
fun BlocklistScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
    myUserId: String? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { BlocklistStore.get(context) }
    val entries by store.entries.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Server load (gap b): the list on screen is the server's, not
    // just what this device remembers. Disconnected: local only.
    LaunchedEffect(backendApi, myUserId) {
        if (backendApi != null && !myUserId.isNullOrBlank()) {
            runCatching { store.refreshFromServer(backendApi, myUserId) }
        }
    }

    // Batch 2: tapping a row opens the user's public profile.
    var openProfile by remember { mutableStateOf<BlockedUser?>(null) }

    fun notice(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                    text = "Blocklist",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Users you blocked in rooms. Blocked users cannot interact with you. The list syncs to the server after the backend connects.",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No blocked users",
                        color = VybeDColors.Muted,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(entries, key = { it.userId }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    navGuard.tryNavigate { openProfile = entry }
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // GIF DP: blocked-user avatar (animated .gif
                            // when the backend delivers an avatar URL).
                            UserAvatar(
                                imageUrl = null,
                                displayName = entry.displayName,
                                modifier = Modifier.size(44.dp),
                                background = VybeDColors.PurpleFallback,
                                textColor = Color(0xFFB1A6FF),
                                fontSize = 18.sp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.displayName,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "ID ${entry.publicId}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Button(
                                onClick = {
                                    navGuard.tryNavigate {
                                        store.unblock(entry.userId)
                                        // Server sync (gap c): the
                                        // unblock must reach the server
                                        // too, or the next load brings
                                        // the user back.
                                        val api = backendApi
                                        val uid = myUserId
                                        if (api != null && !uid.isNullOrBlank()) {
                                            scope.launch {
                                                runCatching {
                                                    api.setUserBlocked(uid, entry.userId, false)
                                                }
                                            }
                                        }
                                        notice("${entry.displayName} unblocked.")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VybeDColors.Gold,
                                    contentColor = Color.Black,
                                ),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Unblock", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
        // Batch 2: public profile overlay for the tapped row.
        openProfile?.let { entry ->
            PublicProfileHost(
                userId = entry.userId,
                displayName = entry.displayName,
                publicId = entry.publicId,
                navGuard = navGuard,
                backendApi = backendApi,
                myUserId = myUserId,
                onBack = { openProfile = null },
            )
        }
    }
}
