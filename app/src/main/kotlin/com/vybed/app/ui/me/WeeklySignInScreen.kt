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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.vybed.app.data.api.WeeklySignInClaimResponse
import com.vybed.app.data.api.WeeklySignInResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler

/**
 * Weekly sign-in rewards, Worker `WEEKLY_SIGN_IN_REWARDS` (Mr. Wrong,
 * 2026-12-06: "1st day 1m, 700k, 1m, 1.2m, 1m, 1.4m, 2m" — exact,
 * including Day 2 lower than Day 1 and Days 3 and 5 equal to Day 1).
 */
val WEEKLY_SIGN_IN_REWARDS: List<Long> = listOf(
    1_000_000L,
    700_000L,
    1_000_000L,
    1_200_000L,
    1_000_000L,
    1_400_000L,
    2_000_000L,
)

private const val DAY_MILLIS: Long = 24L * 60L * 60L * 1000L

/** Epoch day number for [timeMillis] (claims reset at midnight UTC). */
fun weeklyEpochDay(timeMillis: Long): Long = timeMillis / DAY_MILLIS

/**
 * Current sign-in day (1-7) for the stored streak — pure mirror of
 * Worker `weeklySignInStatus`: claimed today -> same day (claimed);
 * claimed yesterday -> next day (or 1 after day 7); gap -> 1.
 */
fun weeklyCurrentDay(streakDay: Int, lastClaimEpochDay: Long, todayEpochDay: Long): Int {
    if (streakDay <= 0 || lastClaimEpochDay < 0L) return 1
    if (lastClaimEpochDay == todayEpochDay) return streakDay.coerceIn(1, 7)
    if (lastClaimEpochDay == todayEpochDay - 1L) {
        return if (streakDay >= 7) 1 else streakDay + 1
    }
    return 1
}

/** True when today's reward was already claimed. */
fun weeklyClaimedToday(lastClaimEpochDay: Long, todayEpochDay: Long): Boolean =
    lastClaimEpochDay == todayEpochDay

/**
 * Weekly sign-in — Phase 7, Part 4 (LOCAL ONLY by default, server-wired
 * when a client is attached — Batch 1e wiring).
 *
 * 7-day cycle, claim once a day, local persistence (streak day +
 * last-claim epoch day in MeLocalStore). Claiming credits the day's
 * coins at once via [AppState] and writes a Reward Record. Missing a
 * day restarts the cycle at Day 1; finishing Day 7 restarts at Day 1
 * the next day — same rules as the Worker.
 *
 * Batch 1e wiring (optional [backendApi], default null =
 * disconnected — everything above stays exactly as it was): opening
 * the screen loads `weeklySignInStatus` (server-authoritative day,
 * claimed-through, claimed-today, and the 7 rewards) and Claim calls
 * `claimWeeklySignIn`. The server reward is credited (a duplicate
 * claim — already claimed today — only mirrors the claimed state
 * locally, no coins). A null/not-ok answer claims nothing and shows
 * a generic error — the local streak is the last-known state.
 */
@Composable
fun WeeklySignInScreen(
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    backendApi: BackendApi? = null,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val store = remember { MeLocalStore(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val userId by appState.userId.collectAsState()

    var streak by remember { mutableStateOf(store.weeklyStreakDay()) }
    var lastClaim by remember { mutableStateOf(store.weeklyLastClaimEpochDay()) }
    val today = weeklyEpochDay(System.currentTimeMillis())

    // Server status (Batch 1e wiring): null = disconnected / no
    // answer — the screen runs on its local streak calculation.
    var serverStatus by remember { mutableStateOf<WeeklySignInResponse?>(null) }

    LaunchedEffect(backendApi, userId) {
        if (backendApi == null || userId.isNullOrBlank()) return@LaunchedEffect
        serverStatus = fetchWeeklySignInStatus(backendApi, userId)
    }

    // Server values win when present (the rewards list is
    // server-authoritative when it holds all 7 days).
    val status = serverStatus
    val rewards = status?.rewards?.takeIf { it.size == 7 } ?: WEEKLY_SIGN_IN_REWARDS
    val currentDay = status?.currentDay?.coerceIn(1, 7)
        ?: weeklyCurrentDay(streak, lastClaim, today)
    val claimedToday = status?.claimedToday ?: weeklyClaimedToday(lastClaim, today)
    // Days before the current day in this cycle are already claimed.
    val claimedThrough = status?.claimedThrough
        ?: if (claimedToday) currentDay else (currentDay - 1).coerceAtLeast(0)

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
            MeSubHeader(title = "Weekly sign-in", navGuard = navGuard, onBack = onBack)
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                if (claimedToday) "Day $currentDay claimed — come back tomorrow." else "Day $currentDay is ready to claim.",
                color = VybeDColors.Gold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            MeLocalNote("Sign in once a day for 7 days. Missing a day restarts the cycle at Day 1; after Day 7 it restarts too.")
            Spacer(modifier = Modifier.height(16.dp))

            rewards.forEachIndexed { index, reward ->
                val day = index + 1
                val isCurrent = day == currentDay && !claimedToday
                val isClaimed = day <= claimedThrough
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                isCurrent -> VybeDColors.Gold.copy(alpha = 0.18f)
                                isClaimed -> VybeDColors.PurpleMid
                                else -> VybeDColors.PurpleMid
                            },
                        )
                        .padding(vertical = 12.dp, horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isClaimed) VybeDColors.OnlineGreen.copy(alpha = 0.2f) else VybeDColors.PurpleLight.copy(alpha = 0.4f))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Day $day",
                            color = if (isClaimed) VybeDColors.OnlineGreen else Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "🪙 %,d coins".format(reward),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = when {
                            isClaimed -> "Claimed ✓"
                            isCurrent -> "Today"
                            else -> ""
                        },
                        color = if (isClaimed) VybeDColors.OnlineGreen else VybeDColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
            MeGoldButton(
                text = if (claimedToday) "Already claimed today" else "Claim Day $currentDay — %,d coins".format(
                    rewards[currentDay - 1],
                ),
                enabled = !claimedToday,
                onClick = {
                    navGuard.tryNavigate {
                        val reward = rewards[currentDay - 1]
                        if (backendApi != null && !userId.isNullOrBlank()) {
                            scope.launch {
                                val claimed = claimWeeklySignInOnServer(backendApi, userId)
                                when {
                                    claimed == null -> {
                                        notice("Couldn't reach the server — nothing claimed.")
                                    }
                                    claimed.duplicate -> {
                                        // Server already counted today:
                                        // mirror the claimed state
                                        // locally, credit no coins.
                                        store.claimWeeklySignIn(currentDay, today)
                                        streak = store.weeklyStreakDay()
                                        lastClaim = store.weeklyLastClaimEpochDay()
                                        serverStatus = WeeklySignInResponse(
                                            ok = true,
                                            currentDay = claimed.currentDay,
                                            claimedThrough = claimed.claimedThrough,
                                            claimedToday = true,
                                            canClaim = false,
                                            rewards = claimed.rewards.ifEmpty { rewards },
                                        )
                                        notice("Already claimed today.")
                                    }
                                    else -> {
                                        val serverReward =
                                            claimed.reward.takeIf { it > 0L } ?: reward
                                        val claimedDay =
                                            claimed.claimedDay.takeIf { it in 1..7 } ?: currentDay
                                        store.claimWeeklySignIn(claimedDay, today)
                                        appState.adjustCoins(serverReward)
                                        appState.addTransaction(
                                            label = "Weekly sign-in — Day $claimedDay",
                                            coinsDelta = serverReward,
                                            diamondsDelta = 0L,
                                        )
                                        store.addRewardRecord(
                                            "Weekly sign-in — Day $claimedDay",
                                            "+%,d coins".format(serverReward),
                                        )
                                        streak = store.weeklyStreakDay()
                                        lastClaim = store.weeklyLastClaimEpochDay()
                                        serverStatus = WeeklySignInResponse(
                                            ok = true,
                                            currentDay = claimed.currentDay,
                                            claimedThrough = claimed.claimedThrough,
                                            claimedToday = claimed.claimedToday,
                                            canClaim = claimed.canClaim,
                                            rewards = claimed.rewards.ifEmpty { rewards },
                                        )
                                        notice("Claimed %,d coins for Day $claimedDay!".format(serverReward))
                                    }
                                }
                            }
                        } else if (store.claimWeeklySignIn(currentDay, today)) {
                            appState.adjustCoins(reward)
                            appState.addTransaction(
                                label = "Weekly sign-in — Day $currentDay",
                                coinsDelta = reward,
                                diamondsDelta = 0L,
                            )
                            store.addRewardRecord(
                                "Weekly sign-in — Day $currentDay",
                                "+%,d coins".format(reward),
                            )
                            streak = store.weeklyStreakDay()
                            lastClaim = store.weeklyLastClaimEpochDay()
                            notice("Claimed %,d coins for Day $currentDay!".format(reward))
                        } else {
                            notice("Already claimed today.")
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Batch 1e wiring helpers — suspend, JVM-testable (MeWiringTest).
// Null client = disconnected; null / not-ok / thrown = keep last-known
// state (the helper returns null, never throws).
// ---------------------------------------------------------------------------

/** `GET /api/rewards/weekly-signin` — 7-day sign-in status. */
suspend fun fetchWeeklySignInStatus(api: BackendApi?, userId: String?): WeeklySignInResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.weeklySignInStatus(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}

/**
 * `POST /api/rewards/weekly-signin` — claim today's sign-in reward.
 * A claim made twice in one day returns `ok: true, duplicate: true,
 * reward: 0` — never an error — so callers must check [WeeklySignInClaimResponse.duplicate]
 * before crediting anything.
 */
suspend fun claimWeeklySignInOnServer(
    api: BackendApi?,
    userId: String?,
): WeeklySignInClaimResponse? {
    if (api == null || userId.isNullOrBlank()) return null
    val response = runCatching { api.claimWeeklySignIn(userId) }.getOrNull()
    return response?.takeIf { it.ok }
}
