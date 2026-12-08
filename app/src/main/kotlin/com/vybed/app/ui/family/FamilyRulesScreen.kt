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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vybed.app.ui.navigation.NavGuard
import com.vybed.app.ui.theme.VybeDColors

/**
 * Family rules screen — Batch 2, part 1 (LOCAL UI, text only).
 *
 * Dart reference (read-only): `infra/family_rules.dart:200`
 * `familyRulesSections` — the Q&A sections behind the "?" button
 * (Mr. Wrong, 2026-11-24). The audit (§5 §8) found no rules screen
 * or rules text in native at all; this is the single shared copy
 * (TopFamilies help + join screen both point here). Counted from the
 * Dart list: 11 sections.
 *
 * Numbers inside the text are Flutter's own (90M create cost, x1.5
 * levels/rewards, task rewards, vault rewards). This file carries
 * TEXT only — the EXP table / level constants stay in `FamilyData.kt`,
 * owned by Batch 3; nothing here is edited there.
 */

/** One family rule — Flutter `familyRulesSections` entry. */
data class FamilyRuleSection(val title: String, val body: String)

/** The 11 family rules, verbatim from Flutter `family_rules.dart:200`. */
val familyRulesSections: List<FamilyRuleSection> = listOf(
    FamilyRuleSection(
        title = "What is family?",
        body = "A family is an organization that connects users. After joining " +
            "a family, you will have a common identity and goal, and work " +
            "together for the family. Each user can only join one family.",
    ),
    FamilyRuleSection(
        title = "How to create a family?",
        body = "Users who do not have a family yet can click 'Create' at the " +
            "bottom of the monthly ranking to create a family. Users whose " +
            "wealth level is ≥30, or whose VIP level is VIP 6, can create it " +
            "for free. Other users need to pay 90,000,000 coins to create.",
    ),
    FamilyRuleSection(
        title = "What is family experience?",
        body = "After joining a family, users can gain experience points by " +
            "completing daily tasks, giving gifts, receiving gifts, playing " +
            "games or participating in special family events. Giving gifts " +
            "gains experience points at a 1:1 ratio (giving gifts to the " +
            "family gains experience points x2), and receiving gifts gains " +
            "experience points at a 1:1 ratio (receiving gifts to the family " +
            "gains experience points x2). If the gift giver and the gift " +
            "receiver are in the same family, the experience points will be " +
            "calculated. Please note that only 10% of the experience points " +
            "for the rebate gifts and the Lucky gifts are counted.",
    ),
    FamilyRuleSection(
        title = "What are Family Daily Tasks?",
        body = "After joining the family, users can complete designated tasks " +
            "every day to gain experience points. The task is refreshed at " +
            "0 o'clock every day (0 o'clock in the time zone of the " +
            "family's region). After completion, you can accumulate more Exp " +
            "by giving and receiving gifts.\n" +
            "• Sign in on the family homepage — 405,000 EXP + 8,100 coins\n" +
            "• Enter any family room and stay for 20 minutes — 1,215,000 EXP + 8,100 coins\n" +
            "• Enter any family room and turn on the mic for 10 minutes — 2,025,000 EXP + 8,100 coins\n" +
            "• Send gift: 1 coin = 1 EXP (family gift experience x2) — no upper limit\n" +
            "• Receive gift: 1 coin = 1 EXP (family gift experience x2) — no upper limit\n" +
            "• Play games: 100 coins = 1 EXP — no upper limit",
    ),
    FamilyRuleSection(
        title = "What is the identity of the family?",
        body = "Family Leader can: remove members, review the joining " +
            "application, edit basic family information, edit family " +
            "declaration, appoint management, edit family notice.\n" +
            "Deputy Family Leader can: remove members, review the joining " +
            "application, edit family notice.",
    ),
    FamilyRuleSection(
        title = "How many levels are there in the family?",
        body = "There are currently 50 levels of families. High-level families " +
            "have more gorgeous level logos, higher number limit of members, " +
            "and more management appointments.\n" +
            "• Lv.1: 60 members, 3 deputies\n" +
            "• Lv.5: 90 members, 3 deputies\n" +
            "• Lv.10: 128 members, 6 deputies\n" +
            "• Lv.20: 203 members, 11 deputies\n" +
            "• Lv.30: 278 members, 18 deputies\n" +
            "• Lv.50: 495 members, 18 deputies",
    ),
    FamilyRuleSection(
        title = "What is a family member ranking list?",
        body = "This month's Charm Star is ranked based on the family member's " +
            "contribution to receiving gifts this month, and this month's " +
            "Wealth Star is ranked based on the family member's contribution " +
            "to giving gifts this month. This month's Active Star is ranked " +
            "based on the number of minutes the family members are active in " +
            "the family room. On the 1st of every month, the top three " +
            "families in the Charm, Wealth, and Active Star rankings will " +
            "receive avatar frame rewards.",
    ),
    FamilyRuleSection(
        title = "What are the benefits of the family?",
        body = "1. Family tag: the family tag will be shown on the room " +
            "profile card, room comments, personal homepage and other places.\n" +
            "2. Send family gifts in the room with the family's special logo.\n" +
            "3. The monthly list will be settled on the 1st of each month, " +
            "and the monthly list will be ranked according to the family's " +
            "experience value this month. Families in the top 3 of the " +
            "monthly list will receive family vault rewards. The coins " +
            "rewarded by the family vault are at the disposal of the family " +
            "leader.\n" +
            "Monthly vault: No.1 40,500,000; No.2 24,300,000; No.3 16,200,000; " +
            "No.4-6 8,100,000; No.7-10 4,050,000.\n" +
            "4. Family upgrade rewards: the family vault receives coins when " +
            "the family levels up — Lv.2 6,075,000 up to Lv.46-50 121,500,000.",
    ),
    FamilyRuleSection(
        title = "How to quit the family?",
        body = "Click on the upper right corner of the family homepage to exit " +
            "the family. The family leader can only withdraw when there is " +
            "only one person left in the family. After leaving the family, " +
            "the family will disappear from the monthly ranking, and your " +
            "personal family EXP will be cleared.",
    ),
    FamilyRuleSection(
        title = "Family Weekly Rewards",
        body = "Send gifts and win rewards! Every week (Monday 00:00 to Sunday " +
            "23:59, UTC+3) the family's gift total unlocks tier rewards.\n" +
            "• Tier 1 (148,500,000 weekly gifts): Leader 6,750,000 coins + " +
            "Super Leader medal + Bronze Family frame + Tag-Bronze Family (7 days)\n" +
            "• Tier 2 (315,000,000): Leader 15,150,000 coins + the same items\n" +
            "• Tier 3 (765,000,000): Leader 37,875,000 coins + the same items\n" +
            "• All members get the Bronze Family frame + Tag-Bronze Family (7 days) when a tier is reached.\n" +
            "• Weekly top 1-15 (each member's weekly gifts must be over " +
            "7,200,000): Top1 2,400,000 coins, Top2 1,800,000, Top3 1,065,000, " +
            "Top4-15 390,000 down to 135,000 — plus the Super Sponsor medal " +
            "and Blue star vehicle (7 days).",
    ),
    FamilyRuleSection(
        title = "Family rules",
        body = "• Family names can only be changed once a month, please " +
            "consider carefully.\n" +
            "• Family tags can only be revised once a month, please consider " +
            "carefully.\n" +
            "• After creating a family, if you do not log in for 15 days, the " +
            "position of family leader will automatically transfer.",
    ),
)

@Composable
fun FamilyRulesScreen(navGuard: NavGuard, onBack: () -> Unit) {
    fun goBack() {
        navGuard.tryNavigate { onBack() }
    }

    BackHandler { goBack() }

    Scaffold(containerColor = Color.Transparent) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 16.dp, bottom = 24.dp,
            ),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = ::goBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = "Family Rules",
                        color = VybeDColors.Gold,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            items(familyRulesSections) { section ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VybeDColors.PurpleCard)
                        .padding(14.dp),
                ) {
                    Text(
                        text = section.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = section.body, color = VybeDColors.Muted, fontSize = 13.sp)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}
