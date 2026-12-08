package com.vybed.app.ui.me

import androidx.compose.foundation.background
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.vybed.app.data.api.VisitorsResponse
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import androidx.activity.compose.BackHandler

/**
 * Visitors screen — Phase 8 follow-up (Social gaps).
 *
 * Flutter parity (`infra/backend_api.dart`, `GET /api/users/{userId}/visitors`):
 * the last 50 visitors to my profile + a cumulative total count, newest
 * first. Rows show the avatar initial, display name, public ID and how
 * long ago they visited. Visits from other people can only arrive from
 * the server, so until the backend connects this shows its empty state —
 * nothing is seeded, nothing is faked. Rows are keyed by user id.
 *
 * Batch 1e wiring (optional [backendApi] + [userId], default null =
 * disconnected — everything above stays exactly as it was): opening
 * the screen loads `profileVisitorsSummary` and shows the server
 * visitors + total (rows show the visit count — the server's
 * last-visited value is a string, not epoch millis, so no time-ago
 * is computed from it). A null/not-ok answer keeps the local store
 * list.
 */
@Composable
fun VisitorsScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    userId: String? = null,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { VisitorStore.get(context) }
    val entries by store.entries.collectAsState()
    val total by store.total.collectAsState()
    val nowMillis = System.currentTimeMillis()

    // Server visitors (Batch 1e wiring): null = disconnected / no
    // answer — the local store list stays.
    var serverVisitors by remember { mutableStateOf<VisitorsResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverVisitors = fetchVisitorsSummary(backendApi, userId)
    }

    val server = serverVisitors
    val shownTotal = server?.total ?: total

    Scaffold(containerColor = Color.Transparent) { padding ->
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
                    text = "Visitors",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$shownTotal visitor${if (shownTotal == 1L) "" else "s"} in total · showing the last $MAX_VISITORS",
                color = VybeDColors.Gold,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (server != null) {
                    "Visitors from the server."
                } else {
                    "Visits from other people appear here after the backend connects."
                },
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(16.dp))
            if (server != null) {
                if (server.visitors.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "No visitors yet",
                            color = VybeDColors.Muted,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(server.visitors, key = { it.effectiveId }) { visitor ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VybeDColors.PurpleMid)
                                    .padding(vertical = 10.dp, horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                UserAvatar(
                                    imageUrl = null,
                                    displayName = visitor.displayName,
                                    modifier = Modifier.size(44.dp),
                                    background = VybeDColors.PurpleFallback,
                                    textColor = Color(0xFFB1A6FF),
                                    fontSize = 18.sp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = visitor.displayName
                                            ?: visitor.publicId
                                            ?: visitor.effectiveId,
                                        color = Color.White,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "ID ${visitor.publicId ?: visitor.effectiveId}",
                                        color = VybeDColors.Muted,
                                        fontSize = 12.sp,
                                    )
                                }
                                Text(
                                    text = if (visitor.visitCount > 0L) {
                                        "${visitor.visitCount} visit${if (visitor.visitCount == 1L) "" else "s"}"
                                    } else {
                                        "visited"
                                    },
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            } else if (entries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No visitors yet",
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
                                .clip(RoundedCornerShape(12.dp))
                                .background(VybeDColors.PurpleMid)
                                .padding(vertical = 10.dp, horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // GIF DP: visitor avatar (animated .gif when
                            // the backend delivers an avatar URL).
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
                                    text = "ID ${entry.userId}",
                                    color = VybeDColors.Muted,
                                    fontSize = 12.sp,
                                )
                            }
                            Text(
                                text = timeAgo(entry.visitedAtMillis, nowMillis),
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/users/:id/visitors` — last 50 visitors + cumulative total. */
suspend fun fetchVisitorsSummary(api: BackendApi?, userId: String?): VisitorsResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.profileVisitorsSummary(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}
