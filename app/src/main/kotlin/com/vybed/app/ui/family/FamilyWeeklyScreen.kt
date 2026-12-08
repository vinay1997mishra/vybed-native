package com.vybed.app.ui.family

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.vybed.app.data.state.AppState
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Family weekly rewards — Phase 7, Part 1 (LOCAL ONLY, no backend).
 *
 * Flutter parity (`family_rules.dart`, mirrors Worker `family_rules.js`):
 * "Send gifts and win rewards!" Week = Monday 00:00 to Sunday 23:59,
 * UTC+3. The family's gift total unlocks tier rewards; each member's
 * weekly gifts must be over 7,200,000 coins to receive a top reward.
 * My weekly gift total is REAL local data: the negative gift
 * transactions in the local wallet ledger inside the current week
 * (see [weeklyGiftsTotal]).
 *
 * NEVER EMPTY: every state renders content — no family shows the
 * tiers + a "Join a family" hint, no gifts shows progress to Tier 1,
 * no ranked members shows a top-15 hint, and a reached tier shows a
 * Claim button (or "Claimed" after claiming). No state renders a
 * blank page, and no state ever shows raw JSON.
 *
 * CLAIM (2026-12-08): a reached tier has a Claim button; tap records
 * the claim locally ([WeeklyClaimStore], per week) and the row shows
 * "Claimed" — the same tier can never be claimed twice. Unreached
 * tiers show how much is left, never Claim. Without a family the
 * tiers still show, but claiming needs a family ("Join a family to
 * claim"). Backend connect will replace the local claim with the
 * server claim.
 *
 * POPUP MODE ([isPopup]): used by [WeeklyRewardsPopup] for the
 * launch popup — the header shows a close (X) button instead of
 * the back arrow; [onBack] dismisses the popup.
 */
@Composable
fun FamilyWeeklyScreen(
    family: Family?,
    appState: AppState,
    navGuard: NavGuard,
    onBack: () -> Unit,
    isPopup: Boolean = false,
    /** Ranked member names this week (empty locally — no live ranking yet). */
    topMemberNames: List<String> = emptyList(),
) {
    val transactions by appState.transactions.collectAsState()
    val now = System.currentTimeMillis()
    val (weekStart, weekEnd) = familyWeekWindowMillis(now)
    val myWeeklyGifts = weeklyGiftsTotal(transactions, now)
    val tier = familyWeeklyTierFor(myWeeklyGifts)
    val nextTier = FAMILY_WEEKLY_TIERS.getOrNull(tier)

    // ---- Tier claims (local only, per week) ----
    val context = LocalContext.current
    val claimStore = remember { WeeklyClaimStore(context) }
    val weekKey = weeklyClaimWeekKey(weekStart)
    var claimedTiers by remember(weekKey) {
        mutableStateOf(claimStore.claimedTiersForWeek(weekKey))
    }

    val dayFormat = SimpleDateFormat("MMM d", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("GMT+03:00")
    }
    val weekLabel = "${dayFormat.format(Date(weekStart))} – ${dayFormat.format(Date(weekEnd - 1))}"

    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = ::goBack) {
                Icon(
                    imageVector = if (isPopup) Icons.Default.Close else Icons.Default.ArrowBack,
                    contentDescription = if (isPopup) "Close" else "Back",
                    tint = Color.White,
                )
            }
            Text(
                text = "Weekly rewards",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                "Send gifts and win rewards! Week: $weekLabel (UTC+3).",
                color = VybeDColors.Muted,
                fontSize = 13.sp,
            )
            if (family == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Join a family to take part — the tiers below are what your family can win.",
                    color = VybeDColors.Gold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- My weekly gifts + progress to next tier ----
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VybeDColors.PurpleCard)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = VybeDColors.Gold,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                    Text(
                        "My gifts this week",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (tier > 0) "Tier $tier reached" else "No tier yet",
                        color = VybeDColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "%,d coins".format(myWeeklyGifts),
                    color = VybeDColors.Gold,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Black,
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (nextTier != null) {
                    val fraction = (myWeeklyGifts.toFloat() / nextTier.first.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = VybeDColors.Gold,
                        trackColor = VybeDColors.PurpleMid,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "%,d more to Tier ${tier + 1} (%,d)".format(nextTier.first - myWeeklyGifts, nextTier.first),
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                } else {
                    Text(
                        "Top tier reached — the highest weekly tier!",
                        color = VybeDColors.Gold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Counted from your gift sends this week (room gifts + Gift Festival). " +
                        "Top rewards need over %,d weekly gift coins.".format(FAMILY_WEEKLY_ELIGIBILITY_COINS),
                    color = VybeDColors.Muted,
                    fontSize = 12.sp,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))

            // ---- Tiers ----
            Text(
                "Weekly tiers",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FAMILY_WEEKLY_TIERS.forEachIndexed { index, (threshold, leaderCoins) ->
                val tierNumber = index + 1
                val reached = tier >= tierNumber
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (reached) VybeDColors.Gold.copy(alpha = 0.16f) else VybeDColors.PurpleCard)
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Tier $tierNumber — %,d weekly gifts".format(threshold),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (reached) "Reached" else "Locked",
                            color = if (reached) VybeDColors.Gold else VybeDColors.Muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Leader: %,d coins".format(leaderCoins),
                        color = VybeDColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = FAMILY_WEEKLY_TIER_ITEMS,
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    Text(
                        "All members get the Bronze Family frame + Tag-Bronze Family (7 days) when a tier is reached.",
                        color = VybeDColors.Muted,
                        fontSize = 12.sp,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    when {
                        // Reached + in a family + not claimed -> Claim.
                        reached && family != null && tierNumber !in claimedTiers -> {
                            Button(
                                onClick = {
                                    if (claimStore.claimTier(weekKey, tierNumber)) {
                                        claimedTiers = claimedTiers + tierNumber
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VybeDColors.Gold,
                                    contentColor = Color.Black,
                                ),
                            ) {
                                Text("Claim Tier $tierNumber reward", fontWeight = FontWeight.Bold)
                            }
                        }
                        // Reached + claimed -> claimed state, never Claim again.
                        reached && tierNumber in claimedTiers -> {
                            Text(
                                "Claimed ✓ — reward added for this week",
                                color = VybeDColors.Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // Reached but no family yet -> hint, never a blank row.
                        reached && family == null -> {
                            Text(
                                "Tier reached! Join a family to claim this reward.",
                                color = VybeDColors.Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        // Unreached -> progress, never Claim.
                        else -> {
                            Text(
                                "%,d more weekly gifts to unlock Tier $tierNumber".format(threshold - myWeeklyGifts),
                                color = VybeDColors.Muted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))

            // ---- Top 15 ----
            Text(
                "Weekly top 15 (members)",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Top 1–15 also get the Super Sponsor medal and Blue star vehicle (7 days).",
                color = VybeDColors.Muted,
                fontSize = 12.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Empty top-15 is never blank: with no ranked members yet
            // (always true locally — no live ranking data), show the
            // hint above the prize table.
            if (weeklyTop15HintVisible(topMemberNames.size)) {
                Text(
                    "No members ranked yet this week — send gifts to climb the top 15!",
                    color = VybeDColors.Gold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            for (rank in 1..15) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "#$rank",
                        color = VybeDColors.Gold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "%,d coins".format(familyWeeklyTopCoins(rank)),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
