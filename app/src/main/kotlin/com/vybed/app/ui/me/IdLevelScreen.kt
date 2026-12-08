package com.vybed.app.ui.me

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.vybed.app.data.api.IdLevelResponse
import com.vybed.app.data.api.OkResponse
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * ID level screen — LOCAL ONLY by default, server-wired when a client
 * is attached (Batch 1e wiring).
 *
 * Dart parity (`id_level_screen.dart`): level + EXP bar + rewards list.
 * - Level is the local placeholder LV.2 (MeLocalStore.DEFAULT_ID_LEVEL);
 *   EXP is a local placeholder (350 / 1000) with the Flutter EXP sources
 *   listed (400 gift coins = 1 EXP, enter a room 70 EXP/day, share a room
 *   75 EXP/day).
 * - Each level 1..current has a coin reward; claiming is local and
 *   persisted, and the claim is also written to Reward Records.
 * No backend, no money movement.
 *
 * Batch 1e wiring (optional [backendApi] + [userId], default null =
 * disconnected — everything above stays exactly as it was): opening
 * the screen loads `idLevelStatus` (server level, EXP, EXP-to-next,
 * claimed levels) and each Claim calls `claimIdLevelReward`. A
 * null/not-ok answer keeps the local placeholders and claims
 * nothing; the reward-coin amounts shown stay the local ones (the
 * server rewards carry items, not coin amounts).
 */
@Composable
fun IdLevelScreen(
    navGuard: NavGuard,
    onBack: () -> Unit,
    userId: String? = null,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // Server status (Batch 1e wiring): null = disconnected / no
    // answer — the screen shows its local placeholders.
    var serverStatus by remember { mutableStateOf<IdLevelResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverStatus = fetchIdLevelStatus(backendApi, userId)
    }

    val serverLevel = serverStatus?.level
    val level = serverLevel?.level?.takeIf { it > 0 } ?: store.idLevel()
    val exp = serverLevel?.exp ?: store.idExp().toLong()
    val toNext = serverLevel?.expToNext?.takeIf { it > 0L } ?: store.idExpToNext().toLong()
    var claimed by remember { mutableStateOf(store.claimedIdRewardLevels()) }
    // Server claimed levels win when present.
    val claimedLevels = serverLevel?.claimedLevels?.toSet() ?: claimed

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            MeSubHeader(title = "ID level", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))

            // ---- Level card + EXP bar ----
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleMid)
                    .padding(16.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "LV. $level",
                            color = Color.White,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "$exp / $toNext EXP",
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (exp.toFloat() / toNext).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VybeDColors.Gold,
                        trackColor = VybeDColors.PurpleLight,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "${toNext - exp} EXP to next level",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            MeSpacer()

            // ---- How EXP is earned (Flutter parity) ----
            MeSectionLabel("How to earn EXP")
            Spacer(modifier = Modifier.height(8.dp))
            for ((title, detail) in listOf(
                "Gift coins consumed" to "400 coins = 1 EXP",
                "Enter a room" to "70 EXP per day",
                "Share a room" to "75 EXP per day",
            )) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(detail, color = VybeDColors.Muted, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            MeSpacer()
            if (serverStatus == null) {
                MeLocalNote("Level and EXP are local placeholders — no server yet.")
                MeSpacer()
            }

            // ---- Level rewards ----
            MeSectionLabel("Level rewards")
            Spacer(modifier = Modifier.height(8.dp))
            for (rewardLevel in 1..10) {
                val unlocked = rewardLevel <= level
                val isClaimed = claimedLevels.contains(rewardLevel)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VybeDColors.PurpleMid)
                        .padding(vertical = 10.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Level $rewardLevel",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "%,d coins".format(MeLocalStore.idLevelRewardCoins(rewardLevel)),
                            color = VybeDColors.Muted,
                            fontSize = 12.sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    isClaimed -> VybeDColors.PurpleLight
                                    unlocked -> VybeDColors.Gold
                                    else -> VybeDColors.PurpleLight
                                },
                            )
                            .clickable {
                                navGuard.tryNavigate {
                                    when {
                                        isClaimed -> notice("Already claimed.")
                                        !unlocked -> notice("Reach LV. $rewardLevel to claim.")
                                        backendApi != null && !userId.isNullOrBlank() -> {
                                            scope.launch {
                                                val claimedOnServer = claimIdLevelRewardOnServer(
                                                    backendApi, userId, rewardLevel,
                                                )
                                                if (claimedOnServer == null) {
                                                    notice("Couldn't reach the server — nothing claimed.")
                                                } else {
                                                    // Mirror the server
                                                    // claim locally and
                                                    // re-read the status.
                                                    store.claimIdReward(rewardLevel)
                                                    claimed = store.claimedIdRewardLevels()
                                                    store.addRewardRecord(
                                                        "ID level $rewardLevel reward",
                                                        "+%,d coins".format(MeLocalStore.idLevelRewardCoins(rewardLevel)),
                                                    )
                                                    serverStatus = fetchIdLevelStatus(backendApi, userId)
                                                    notice("Level $rewardLevel reward claimed.")
                                                }
                                            }
                                        }
                                        store.claimIdReward(rewardLevel) -> {
                                            claimed = store.claimedIdRewardLevels()
                                            store.addRewardRecord(
                                                "ID level $rewardLevel reward",
                                                "+%,d coins".format(MeLocalStore.idLevelRewardCoins(rewardLevel)),
                                            )
                                            notice("Level $rewardLevel reward claimed.")
                                        }
                                        else -> notice("Already claimed.")
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            when {
                                isClaimed -> "Claimed"
                                unlocked -> "Claim"
                                else -> "Locked"
                            },
                            color = if (unlocked && !isClaimed) Color.Black else Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/id-level` — server level, EXP, claimed levels, rewards. */
suspend fun fetchIdLevelStatus(api: BackendApi?, userId: String?): IdLevelResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.idLevelStatus(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/** `POST /api/id-level/rewards/claim` — claim one level reward. */
suspend fun claimIdLevelRewardOnServer(
    api: BackendApi?,
    userId: String?,
    level: Int,
): OkResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.claimIdLevelReward(userId, level) }.getOrNull()
    return response?.takeIf { it.ok }
}
