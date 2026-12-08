package com.vybed.app.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.components.UserAvatar
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.delay

/**
 * Top Families extras — Batch 2, part 1 (LOCAL UI).
 *
 * Dart reference (read-only): `screens/top_families_screen.dart`.
 * The existing native `ui/party/TopFamiliesScreen.kt` has the podium
 * + rows only (audit §5 §7). This screen adds what it lacks:
 * - `_scopeButton` Local/Global (`:232`): Local loads `familyList`
 *   with the user's country, Global loads all.
 * - `_visibleRows` search filter (`:133`): name or tag contains the
 *   query (case-insensitive).
 * - `_showFamilyDialog` (`:178`): row → dialog with tag, leader,
 *   member count, EXP, LV badge + Join (only when the viewer has no
 *   family yet).
 * - `_showHelp` (`:260`): "Top Families of the Month" help text.
 * - `_create` (`:143`): create-family entry point.
 * - Countdown (`:49`): month-end UTC+3, "07 Day 03:20:49".
 *
 * Rows arrive through [families]; the coordinator loads them from
 * `BackendApi.familyList` at connect time. No live call is made here.
 */

/** Scope — Flutter `scope` (`top_families_screen.dart:117`). */
enum class TopFamilyScope(val label: String) {
    LOCAL("Local"),
    GLOBAL("Global"),
}

/** One top-family row (the fields the Flutter dialog + rows read). */
data class TopFamilyRow(
    val id: String,
    val name: String,
    val tag: String,
    val leaderName: String,
    val memberCount: Int,
    val exp: Long,
    val level: Int,
)

/** Flutter `_visibleRows` (`:133`): name or tag contains the query. */
fun filterTopFamilies(rows: List<TopFamilyRow>, query: String): List<TopFamilyRow> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return rows
    return rows.filter { row ->
        row.name.lowercase().contains(q) || row.tag.lowercase().contains(q)
    }
}

/** Flutter `_showHelp` (`:260`) help text, verbatim. */
const val TOP_FAMILIES_HELP_TEXT: String =
    "Families are ranked by total family EXP. EXP grows when members " +
        "check in daily and take part in family activities. The countdown " +
        "shows the time left in this month (UTC+3). Use Local to see " +
        "families from your country, or Global for all."

@Composable
fun TopFamiliesBrowserScreen(
    families: List<TopFamilyRow>,
    hasFamily: Boolean,
    navGuard: NavGuard,
    onBack: () -> Unit,
    onScopeChanged: (TopFamilyScope) -> Unit = {},
    onJoin: (TopFamilyRow) -> Unit = {},
    onCreate: () -> Unit = {},
    onOpenRules: () -> Unit = {},
) {
    var scope by remember { mutableStateOf(TopFamilyScope.LOCAL) }
    var query by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf(monthRemainingMillis(System.currentTimeMillis())) }
    var dialogRow by remember { mutableStateOf<TopFamilyRow?>(null) }
    var helpOpen by remember { mutableStateOf(false) }

    val visible = remember(families, query) { filterTopFamilies(families, query) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            remaining = monthRemainingMillis(System.currentTimeMillis())
        }
    }

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = ::goBack) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                    )
                }
                Text(
                    text = "Top Families",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "Help",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { helpOpen = true },
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Rules",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { navGuard.tryNavigate { onOpenRules() } },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = formatMonthCountdown(remaining),
                    color = VybeDColors.Gold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TopFamilyScope.entries.forEach { item ->
                    val selected = item == scope
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (selected) VybeDColors.Gold else VybeDColors.PurpleCard,
                            )
                            .clickable {
                                if (scope != item) {
                                    scope = item
                                    onScopeChanged(item)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = item.label,
                            color = if (selected) Color.Black else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search family name or tag", color = VybeDColors.Muted) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = VybeDColors.Muted,
                    )
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = VybeDColors.Gold,
                    unfocusedBorderColor = VybeDColors.Muted,
                    cursorColor = VybeDColors.Gold,
                ),
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (visible.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("No families found.", color = VybeDColors.Muted, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 12.dp, end = 12.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = { it.id }) { row ->
                        TopFamilyBrowserRow(
                            row = row,
                            onTap = { dialogRow = row },
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(VybeDColors.Gold)
                                .clickable { navGuard.tryNavigate { onCreate() } }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Create family",
                                color = Color.Black,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        dialogRow?.let { row ->
            AlertDialog(
                onDismissRequest = { dialogRow = null },
                title = { Text(row.name, color = Color.White) },
                text = {
                    Column {
                        Text("Tag: ${row.tag}", color = Color.White, fontSize = 14.sp)
                        Text("Leader: ${row.leaderName}", color = Color.White, fontSize = 14.sp)
                        Text(
                            "${row.memberCount} members • EXP ${formatCompactNumber(row.exp)}",
                            color = Color.White,
                            fontSize = 14.sp,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VybeDColors.Gold)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "LV.${row.level}",
                                color = Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (!hasFamily) {
                        TextButton(onClick = {
                            dialogRow = null
                            navGuard.tryNavigate { onJoin(row) }
                        }) {
                            Text("Join", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialogRow = null }) {
                        Text("Close", color = Color.White)
                    }
                },
                containerColor = VybeDColors.PurpleMid,
            )
        }

        if (helpOpen) {
            AlertDialog(
                onDismissRequest = { helpOpen = false },
                title = { Text("Top Families of the Month", color = Color.White) },
                text = { Text(TOP_FAMILIES_HELP_TEXT, color = Color.White, fontSize = 14.sp) },
                confirmButton = {
                    TextButton(onClick = { helpOpen = false }) {
                        Text("OK", color = VybeDColors.Gold, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = VybeDColors.PurpleMid,
            )
        }
    }
}

@Composable
private fun TopFamilyBrowserRow(row: TopFamilyRow, onTap: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VybeDColors.PurpleCard)
            .clickable(onClick = onTap)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatar(
            imageUrl = null,
            displayName = row.name,
            modifier = Modifier.size(48.dp),
            background = VybeDColors.PurpleFallback,
            textColor = Color(0xFFB1A6FF),
            fontSize = 20.sp,
            shape = CircleShape,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.name,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${row.tag} • ${row.memberCount} members",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = "LV.${row.level}",
            color = VybeDColors.Gold,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}
