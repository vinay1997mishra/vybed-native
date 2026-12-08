package com.vybed.app.ui.family

import android.content.Context
import com.vybed.app.data.api.BackendApi
import com.vybed.app.data.api.CreateFamilyResponse
import com.vybed.app.data.api.FamilyCheckInResponse
import com.vybed.app.data.api.FamilyDetailResponse
import com.vybed.app.data.api.FamilyJoinRequestResponse
import com.vybed.app.data.api.FamilyJoinRequestRow
import com.vybed.app.data.api.FamilyJoinResolveResponse
import com.vybed.app.data.api.FamilyLeaveResponse
import com.vybed.app.data.api.FamilyListResponse
import com.vybed.app.data.api.FamilyListRow
import com.vybed.app.data.api.FamilyLuckyDrawRecordsResponse
import com.vybed.app.data.api.FamilyLuckyWheelSpinResponse
import com.vybed.app.data.api.FamilyMemberRow
import com.vybed.app.data.api.FamilyMonthlyRankingResponse
import com.vybed.app.data.api.FamilySetRoleResponse
import com.vybed.app.data.api.FamilyStateFamily
import com.vybed.app.data.api.FamilyStateResponse
import com.vybed.app.data.api.FamilyTaskProgressResponse
import com.vybed.app.data.api.FamilyTasksResponse
import com.vybed.app.data.api.FamilyTrendsResponse
import com.vybed.app.data.api.FamilyVaultResponse
import com.vybed.app.data.api.FamilyWalletTransfersResponse
import com.vybed.app.data.api.FamilyWeeklyResponse
import com.vybed.app.data.api.SendFamilyCoinsResponse
import com.vybed.app.data.api.UpdateFamilyNameTagResponse
import com.vybed.app.data.state.AppState
import com.vybed.app.data.state.WalletTx
import com.vybed.app.ui.room.dedupeByUserId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Family — Phase 4, Page 2 of 4. Local-first: all family state lives
 * in the shared local prefs file "vybed_local" (same file [AppState]
 * uses), key [KEY_FAMILY_JSON], as one JSON document. The user is
 * Owner of a family they create, Member of a family they join.
 * Placeholder families (Top families / Join list) are local seed
 * data — joining one makes it your family, saved locally, with its
 * seeded members, posts and room.
 *
 * Server wiring (Batch 1d): [FamilyStore] takes an optional
 * [BackendApi]. With none attached (the default) everything below
 * behaves exactly as before — local only. With one attached, the
 * `*OnServer` / `refresh*FromServer` methods call the matching
 * `BackendApi` method first and update the local state from its
 * response; a null / not-ok response keeps the last-known local
 * state — never a crash, never raw JSON on screen. The Context-free
 * [FamilyRemote] holds the actual calls so the wiring is unit
 * testable without Android; the store is a thin save/apply wrapper
 * around it. No live connection is made here — the client is only
 * constructed (and passed in) at connect time.
 *
 * Roles: Owner > Manager > Admin > Member. Manager/Admin caps scale
 * with family level (PLAN §5 / family rules): Lv.1 = 0 Manager / 1
 * Admin, Lv.2 = 1/3, Lv.5 = 2/5, Lv.10 = 3/10, Lv.15 = 3/12,
 * Lv.20 = 4/14, Lv.30 = 5/18, Lv.40 = 5/21, Lv.50 = 10/30.
 * Levels run 1–50 on the total-EXP table [FAMILY_LEVEL_EXP]
 * (Flutter `family_rules.dart` / Worker `family_rules.js`):
 * [Family.exp] is the TOTAL cumulative EXP, and [expForNextLevel]
 * is the total EXP needed to BE at the next level — the detail
 * screen shows "`exp` / `expForNextLevel(level)` EXP to Lv.N+1",
 * exactly like Flutter's `experience / nextExp` line.
 */
@Serializable
enum class FamilyRole(val label: String, val rank: Int) {
    OWNER("Owner", 4),
    MANAGER("Manager", 3),
    ADMIN("Admin", 2),
    MEMBER("Member", 1),
}

@Serializable
data class FamilyMember(
    val id: String,
    val name: String,
    val role: FamilyRole = FamilyRole.MEMBER,
    val contribution: Long = 0L,
    val isYou: Boolean = false,
)

@Serializable
data class FamilyPost(
    val id: String,
    val author: String,
    val text: String,
    val likes: Int = 0,
    val likedByYou: Boolean = false,
    val comments: Int = 0,
    val time: String = "Just now",
)

@Serializable
data class FamilyTask(
    val id: String,
    val title: String,
    val target: Int,
    val progress: Int = 0,
    val rewardCoins: Long = 0L,
    val claimed: Boolean = false,
    /**
     * Family EXP the claim grants ([FAMILY_TASK_REWARDS]); 0 for the
     * informational rows (send / receive gift, play games), whose
     * EXP accrues per coin through [familyGiftExp]/[familyGameExp]
     * instead of a claim.
     */
    val expReward: Long = 0L,
) {
    val done: Boolean get() = progress >= target
}

@Serializable
data class WalletTransfer(
    val id: String,
    val label: String,
    val amount: Long,
    val time: String,
)

/** One family-vault ledger entry (local only). Positive = into the vault. */
@Serializable
data class VaultTx(
    val id: String,
    val label: String,
    val amount: Long,
    val time: String,
)

@Serializable
data class JoinRequest(
    val id: String,
    val name: String,
    val note: String = "",
    /**
     * The requester's server user id. Blank for the locally seeded
     * requests — those are resolved locally even when connected
     * (there is no server user to resolve).
     */
    val userId: String = "",
)

@Serializable
data class Family(
    val id: String,
    val name: String,
    val tag: String = "",
    val motto: String = "",
    val level: Int = 1,
    /**
     * TOTAL cumulative family EXP (server `experience`), NOT
     * within-level progress. The level comes from
     * [familyLevelForExp]; [expForNextLevel] is the total needed
     * to BE at the next level.
     */
    val exp: Long = 0L,
    val members: List<FamilyMember> = emptyList(),
    val roomId: String? = null,
    val roomName: String? = null,
    val walletBalance: Long = 0L,
    /**
     * Family vault — the shared pot. Coins land here from level-up
     * rewards ([familyUpgradeVaultReward]) and monthly top-10 rewards
     * ([familyMonthlyVaultReward]); the vault is at the disposal of
     * the family leader (Owner) — only the Owner can withdraw.
     */
    val vaultBalance: Long = 0L,
    val vaultHistory: List<VaultTx> = emptyList(),
    val lastCheckInDate: String = "",
    val wheelSpinsDate: String = "",
    val wheelSpinsUsed: Int = 0,
    val tasks: List<FamilyTask> = emptyList(),
    val posts: List<FamilyPost> = emptyList(),
    val transfers: List<WalletTransfer> = emptyList(),
    val joinRequests: List<JoinRequest> = emptyList(),
    val lastWheelPrize: String = "",
    /**
     * Server wheel draws left for the viewer (from
     * `familyDetail.wheel.spins_left` / a spin response). Honoured by
     * [FamilyStore.spinsLeftToday] only on the day it was seen;
     * null = the local 3-spins-a-day rule.
     */
    val serverSpinsLeft: Int? = null,
    /**
     * Member count from a server list row (`familyList` carries the
     * count but not the members). Null = count the [members] list.
     */
    val memberCountOverride: Int? = null,
) {
    val memberCount: Int get() = memberCountOverride ?: members.size
    val myRole: FamilyRole get() = members.firstOrNull { it.isYou }?.role ?: FamilyRole.MEMBER
    val myName: String get() = members.firstOrNull { it.isYou }?.name ?: "You"
}

// ---------------------------------------------------------------------------
// Family rules — pure port of Flutter `infra/family_rules.dart`
// (which mirrors Worker `apps/worker/src/family_rules.js` — keep the
// three in sync). Batch 3: the old `level*1000` formula was wrong by
// ~6 orders of magnitude; every number below is copied from those
// sources, with the file:line cited in the tests.
// ---------------------------------------------------------------------------

/** Total family EXP needed to BE at each level (index = level - 1). */
val FAMILY_LEVEL_EXP: List<Long> = listOf(
    0L, 1_783_000_000L, 2_404_000_000L, 3_240_000_000L, 4_367_000_000L, 5_887_000_000L,
    7_935_000_000L, 10_696_000_000L, 14_418_000_000L, 19_434_000_000L, 26_196_000_000L,
    35_310_000_000L, 47_596_000_000L, 64_156_000_000L, 86_478_000_000L, 116_567_000_000L,
    157_125_000_000L, 211_794_000_000L, 285_485_000_000L, 384_816_000_000L, 518_707_000_000L,
    699_184_000_000L, 942_455_000_000L, 1_270_369_000_000L, 1_712_377_000_000L, 2_308_174_000_000L,
    3_111_271_000_000L, 4_193_794_000_000L, 5_652_965_000_000L, 7_619_835_000_000L,
    10_271_050_000_000L, 13_844_717_000_000L, 18_661_791_000_000L, 25_154_899_000_000L,
    33_907_193_000_000L, 45_704_723_000_000L, 61_607_039_000_000L, 83_042_342_000_000L,
    111_935_757_000_000L, 150_882_230_000_000L, 203_379_580_000_000L, 274_142_645_000_000L,
    369_526_724_000_000L, 498_098_351_000_000L, 671_404_668_000_000L, 905_010_481_000_000L,
    1_219_896_151_000_000L, 1_644_341_862_000_000L, 2_216_467_490_000_000L, 2_987_656_185_000_000L,
)

const val FAMILY_MAX_LEVEL: Int = 50

/** Level for a TOTAL family EXP + the total EXP the next level needs (null at Lv.50). */
data class FamilyLevel(val level: Int, val nextExp: Long?)

fun familyLevelForExp(totalExp: Long): FamilyLevel {
    val exp = totalExp.coerceAtLeast(0L)
    var level = 1
    for (i in 1 until FAMILY_LEVEL_EXP.size) {
        if (exp >= FAMILY_LEVEL_EXP[i]) {
            level = i + 1
        } else {
            break
        }
    }
    return FamilyLevel(
        level = level,
        nextExp = if (level < FAMILY_MAX_LEVEL) FAMILY_LEVEL_EXP[level] else null,
    )
}

/**
 * Total EXP needed to BE at the next level (0 at Lv.50 — there is
 * no next level). This is what the detail screen shows as
 * "`exp` / `expForNextLevel(level)` EXP to Lv.N+1", matching
 * Flutter's `experience / nextExp` line.
 */
fun expForNextLevel(level: Int): Long {
    val l = level.coerceIn(1, FAMILY_MAX_LEVEL)
    return if (l >= FAMILY_MAX_LEVEL) 0L else FAMILY_LEVEL_EXP[l]
}

/**
 * Adds [amount] TOTAL EXP to [family], levelling up (max Lv.50).
 * Every level gained pays its vault reward
 * ([familyUpgradeVaultReward]) into the family vault, with a
 * vault-history entry. Returns [family] unchanged for a
 * non-positive amount.
 */
fun addFamilyExp(family: Family, amount: Long): Family {
    if (amount <= 0L) return family
    var level = family.level
    val exp = family.exp + amount
    val gainedLevels = mutableListOf<Int>()
    while (level < FAMILY_MAX_LEVEL && exp >= expForNextLevel(level)) {
        level += 1
        gainedLevels += level
    }
    var vault = family.vaultBalance
    var history = family.vaultHistory
    for (gained in gainedLevels) {
        val reward = familyUpgradeVaultReward(gained)
        if (reward > 0L) {
            vault += reward
            history = listOf(
                VaultTx(
                    id = newId(),
                    label = "Level-up reward — Lv.$gained",
                    amount = reward,
                    time = nowTimeString(),
                ),
            ) + history
        }
    }
    return family.copy(level = level, exp = exp, vaultBalance = vault, vaultHistory = history)
}

/** Manager / Admin caps for a family level — (maxManager, maxAdmin). */
fun roleCapsForLevel(level: Int): Pair<Int, Int> {
    val table = listOf(
        1 to (0 to 1),
        2 to (1 to 3),
        5 to (2 to 5),
        10 to (3 to 10),
        15 to (3 to 12),
        20 to (4 to 14),
        30 to (5 to 18),
        40 to (5 to 21),
        50 to (10 to 30),
    )
    var caps = 0 to 1
    for ((minLevel, c) in table) {
        if (level >= minLevel) caps = c
    }
    return caps
}

/** Member limit per level (Lv.1 60 … Lv.50 495). */
fun familyMemberLimit(level: Int): Int {
    val l = level.coerceIn(1, FAMILY_MAX_LEVEL)
    val base = if (l <= 41) 35 + 5 * l else 240 + 10 * (l - 41)
    return floor(base * 1.5 + 0.5).toInt()
}

/** Gift EXP: 1 coin = 1 EXP; x2 when giver and receiver are in the same family; only 10% counts for Lucky / rebate gifts. */
fun familyGiftExp(coins: Long, sameFamily: Boolean, giftCategory: String): Long {
    val base = coins.coerceAtLeast(0L)
    val factor = if (giftCategory == "lucky" || giftCategory == "rebate") 0.1 else 1.0
    return (base.toDouble() * (if (sameFamily) 2 else 1) * factor).toLong()
}

/** Games: 100 coins bet = 1 EXP. */
fun familyGameExp(coins: Long): Long = coins.coerceAtLeast(0L) / 100L

/** One daily task's server reward: family EXP + coins for the user who completes it. */
data class FamilyTaskReward(val exp: Long, val coins: Long)

/** Daily task rewards (other app x1.5): signIn / stay20 / mic10. */
val FAMILY_TASK_REWARDS: Map<String, FamilyTaskReward> = mapOf(
    "signIn" to FamilyTaskReward(exp = 405_000L, coins = 8_100L),
    "stay20" to FamilyTaskReward(exp = 1_215_000L, coins = 8_100L),
    "mic10" to FamilyTaskReward(exp = 2_025_000L, coins = 8_100L),
)

// ---------------------------------------------------------------------------
// Family Rank ladder — by the family's EXP this month. Mirrors
// Flutter `family_rules.dart` `familyRankLadder` /
// `familyRankForMonthlyExp` (Worker `family_rules.js`).
// ---------------------------------------------------------------------------

/** Monthly-EXP rank ladder: (rank name, cumulative monthly-EXP threshold). */
val FAMILY_RANK_LADDER: List<Pair<String, Long>> = listOf(
    "Iron III" to 0L,
    "Iron II" to 225_000_000L,
    "Iron I" to 450_000_000L,
    "Bronze III" to 900_000_000L,
    "Bronze II" to 1_800_000_000L,
    "Bronze I" to 3_600_000_000L,
    "Silver III" to 7_200_000_000L,
    "Silver II" to 18_270_000_000L,
    "Silver I" to 29_340_000_000L,
    "Gold III" to 45_000_000_000L,
    "Gold II" to 67_500_000_000L,
    "Gold I" to 101_000_000_000L,
    "Platinum III" to 152_000_000_000L,
    "Platinum II" to 228_000_000_000L,
    "Platinum I" to 342_000_000_000L,
    "Diamond III" to 513_000_000_000L,
    "Diamond II" to 770_000_000_000L,
    "Diamond I" to 1_155_000_000_000L,
)

/** Rank for a monthly EXP: rank name, progress into the band, band width, next rank (null at Diamond I). */
data class FamilyRankResult(val rank: String, val progress: Long, val need: Long, val nextRank: String?)

fun familyRankForMonthlyExp(monthlyExp: Long): FamilyRankResult {
    val exp = monthlyExp.coerceAtLeast(0L)
    var index = 0
    for (i in 1 until FAMILY_RANK_LADDER.size) {
        if (exp >= FAMILY_RANK_LADDER[i].second) {
            index = i
        } else {
            break
        }
    }
    val current = FAMILY_RANK_LADDER[index]
    val next = FAMILY_RANK_LADDER.getOrNull(index + 1)
    return FamilyRankResult(
        rank = current.first,
        progress = exp - current.second,
        need = if (next != null) next.second - current.second else 0L,
        nextRank = next?.first,
    )
}

// ---------------------------------------------------------------------------
// Family formatters — Flutter `family_rules.dart` `formatFamilyCoins`
// + `top_families_screen.dart` `formatCountdown` / `compact`.
// ---------------------------------------------------------------------------

/** Format a big coin/EXP number like the other app: 58876.59M, 185.85M, 9.09M, 710.00K, 1.60M. */
fun formatFamilyCoins(value: Long): String {
    val v = value.toDouble()
    if (v >= 1_000_000) return String.format(Locale.US, "%.2fM", v / 1_000_000)
    if (v >= 1_000) return String.format(Locale.US, "%.2fK", v / 1_000)
    return value.toString()
}

/** Monthly countdown (UTC+3), "07 Day 03:20:49"; a non-positive remainder shows all zeroes. */
fun formatCountdown(remainingMillis: Long): String {
    val remaining = remainingMillis.coerceAtLeast(0L)
    val days = remaining / 86_400_000L
    val hours = (remaining / 3_600_000L) % 24
    val minutes = (remaining / 60_000L) % 60
    val seconds = (remaining / 1_000L) % 60
    fun two(n: Long) = n.toString().padStart(2, '0')
    return "${two(days)} Day ${two(hours)}:${two(minutes)}:${two(seconds)}"
}

/** Compact a count: 999, 1.0K, 1.5K, 1.0M, 2.5M, 1.0B. */
fun compact(value: Long): String {
    val v = value.toDouble()
    if (v >= 1_000_000_000) return String.format(Locale.US, "%.1fB", v / 1_000_000_000)
    if (v >= 1_000_000) return String.format(Locale.US, "%.1fM", v / 1_000_000)
    if (v >= 1_000) return String.format(Locale.US, "%.1fK", v / 1_000)
    return value.toString()
}

// ---------------------------------------------------------------------------
// Daily Lucky Wheel — Worker `family_rules.js` (`FAMILY_LUCKY_WHEEL_
// SEGMENTS`, `familyWheelLevelFactor`, `familyLuckyWheelSegmentsFor-
// Level`, `familyLuckyWheelDrawsForRank`). Every spin wins coins;
// smaller prizes are likelier. The old local 5-prize
// `wheelPrizesForLevel` (invented, level-banded) is gone: the wheel
// has 8 server segments, scaled by the level factor.
// ---------------------------------------------------------------------------

/** One wheel segment: the coin prize + its roll weight (weights total 100). */
data class FamilyWheelSegment(val coins: Long, val weight: Double)

/** The 8 base wheel segments (before the level factor). */
val FAMILY_LUCKY_WHEEL_BASE_SEGMENTS: List<FamilyWheelSegment> = listOf(
    FamilyWheelSegment(34_830L, 30.0),
    FamilyWheelSegment(43_538L, 25.0),
    FamilyWheelSegment(58_050L, 18.0),
    FamilyWheelSegment(72_563L, 12.0),
    FamilyWheelSegment(87_075L, 7.0),
    FamilyWheelSegment(108_845L, 4.0),
    FamilyWheelSegment(145_125L, 2.5),
    FamilyWheelSegment(217_688L, 1.5),
)

/** Wheel prize multiplier by family level: Lv.1–9 x3, Lv.10–19 x4.5, Lv.20–29 x6, Lv.30–39 x7.5, Lv.40–49 x9, Lv.50 x12. */
fun familyWheelLevelFactor(level: Int): Double {
    val l = level.coerceIn(1, FAMILY_MAX_LEVEL)
    return when {
        l <= 9 -> 3.0
        l <= 19 -> 4.5
        l <= 29 -> 6.0
        l <= 39 -> 7.5
        l <= 49 -> 9.0
        else -> 12.0
    }
}

/** The 8 wheel segments for a family level: base amounts x the level factor, rounded to whole coins. */
fun familyLuckyWheelSegmentsForLevel(level: Int): List<FamilyWheelSegment> {
    val factor = familyWheelLevelFactor(level)
    return FAMILY_LUCKY_WHEEL_BASE_SEGMENTS.map {
        it.copy(coins = (it.coins * factor).roundToLong())
    }
}

/** Top wheel prize for a family level (the biggest segment). */
fun familyLuckyWheelTopPrize(level: Int): Long =
    familyLuckyWheelSegmentsForLevel(level).maxOf { it.coins }

/** Weighted roll: returns one segment (`random` in [0, 1); injectable for tests). */
fun familyLuckyWheelRoll(level: Int, random: () -> Double = { Math.random() }): FamilyWheelSegment {
    val segments = familyLuckyWheelSegmentsForLevel(level)
    val total = segments.sumOf { it.weight }
    var roll = random() * total
    for (segment in segments) {
        roll -= segment.weight
        if (roll < 0) return segment
    }
    return segments.last()
}

/**
 * Daily draws for the whole family, by monthly rank: Iron III gets
 * 5 draws a day, each higher rank one more, Diamond I gets 22.
 * An unknown rank name gets 5. (The caller's own spins are still
 * one a day — `spins_left` — the draws are the family pool.)
 */
fun familyWheelDrawsForRank(rankName: String): Int {
    val index = FAMILY_RANK_LADDER.indexOfFirst { it.first == rankName }
    if (index < 0) return 5
    return 5 + index
}

// ---------------------------------------------------------------------------
// Family vault rewards — pure port of Flutter `family_rules.dart`
// (`familyUpgradeVaultReward` / `familyMonthlyVaultReward`), which
// mirrors Worker `family_rules.js`. Level-up coins go into the vault
// (see [FamilyStore.addExp]); monthly top-10 coins are the vault's
// other income (server-settled in the full app; seeded locally here).
// ---------------------------------------------------------------------------

/** Vault coins the family vault receives on reaching [level]. */
fun familyUpgradeVaultReward(level: Int): Long = when {
    level <= 1 -> 0L
    level == 2 -> 6_075_000L
    level == 3 -> 8_100_000L
    level == 4 -> 10_125_000L
    level == 5 -> 12_150_000L
    level <= 10 -> 13_500_000L
    level <= 15 -> 16_875_000L
    level <= 20 -> 20_250_000L
    level <= 25 -> 28_350_000L
    level <= 30 -> 40_500_000L
    level <= 35 -> 56_700_000L
    level <= 40 -> 81_000_000L
    level <= 45 -> 101_250_000L
    else -> 121_500_000L
}

/** Monthly vault coins for the top-10 families of the month. */
fun familyMonthlyVaultReward(rank: Int): Long = when {
    rank == 1 -> 40_500_000L
    rank == 2 -> 24_300_000L
    rank == 3 -> 16_200_000L
    rank in 4..6 -> 8_100_000L
    rank in 7..10 -> 4_050_000L
    else -> 0L
}

/** Level-up vault reward table, for the vault screen (band -> coins). */
fun familyUpgradeVaultRewardTable(): List<Pair<String, Long>> = listOf(
    "Lv.2" to 6_075_000L,
    "Lv.3" to 8_100_000L,
    "Lv.4" to 10_125_000L,
    "Lv.5" to 12_150_000L,
    "Lv.6–10" to 13_500_000L,
    "Lv.11–15" to 16_875_000L,
    "Lv.16–20" to 20_250_000L,
    "Lv.21–25" to 28_350_000L,
    "Lv.26–30" to 40_500_000L,
    "Lv.31–35" to 56_700_000L,
    "Lv.36–40" to 81_000_000L,
    "Lv.41–45" to 101_250_000L,
    "Lv.46–50" to 121_500_000L,
)

// ---------------------------------------------------------------------------
// Family Weekly Rewards — pure port of Flutter `family_rules.dart`
// (mirrors Worker `family_rules.js`). Week = Monday 00:00 to Sunday
// 23:59, UTC+3. A member's weekly gifts must be over
// [FAMILY_WEEKLY_ELIGIBILITY_COINS] to receive a top reward.
// ---------------------------------------------------------------------------

/** A member's weekly gifts must be over this to receive a top reward. */
const val FAMILY_WEEKLY_ELIGIBILITY_COINS: Long = 7_200_000L

/** Weekly tiers: (weekly-gift threshold, leader coins). */
val FAMILY_WEEKLY_TIERS: List<Pair<Long, Long>> = listOf(
    148_500_000L to 6_750_000L,
    315_000_000L to 15_150_000L,
    765_000_000L to 37_875_000L,
)

/** Highest weekly tier reached by [weeklyGifts] coins (0 = none). */
fun familyWeeklyTierFor(weeklyGifts: Long): Int {
    var tier = 0
    for ((index, tierDef) in FAMILY_WEEKLY_TIERS.withIndex()) {
        if (weeklyGifts >= tierDef.first) tier = index + 1
    }
    return tier
}

/** Weekly top-15 coins for [rank] (1-15); 0 outside the top 15. */
fun familyWeeklyTopCoins(rank: Int): Long {
    if (rank == 1) return 2_400_000L
    if (rank == 2) return 1_800_000L
    if (rank == 3) return 1_065_000L
    if (rank in 4..15) {
        return ((390_000 - (rank - 4) * (255_000.0 / 11)) / 1000)
            .roundToLong() * 1000L
    }
    return 0L
}

/** Items every tier grants (leader + all members), per the rules. */
const val FAMILY_WEEKLY_TIER_ITEMS: String =
    "Super Leader medal + Bronze Family frame + Tag-Bronze Family (7 days)"

/** UTC+3 zone for the family week (Monday 00:00 – Sunday 23:59). */
private val FAMILY_WEEK_TZ: TimeZone = TimeZone.getTimeZone("GMT+03:00")

/** Start (Mon 00:00) and end (next Mon 00:00, exclusive) of the family week containing [nowMillis]. */
fun familyWeekWindowMillis(nowMillis: Long): Pair<Long, Long> {
    val cal = Calendar.getInstance(FAMILY_WEEK_TZ).apply {
        timeInMillis = nowMillis
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    cal.add(Calendar.DAY_OF_YEAR, 7)
    return start to cal.timeInMillis
}

/**
 * My gift coins sent in the current family week, from the local wallet
 * ledger: negative gift transactions only ("Sent …" from room sends,
 * "Gift sent: …" from the Gift Festival). Backpack sends cost 0 coins
 * and Lucky Number entries are game bets, not gifts — neither counts.
 */
fun weeklyGiftsTotal(transactions: List<WalletTx>, nowMillis: Long): Long {
    val (start, end) = familyWeekWindowMillis(nowMillis)
    var total = 0L
    for (tx in transactions) {
        if (tx.timeMillis < start || tx.timeMillis >= end) continue
        if (tx.coinsDelta >= 0L) continue
        if (tx.label.startsWith("Sent ") || tx.label.startsWith("Gift sent:")) {
            total += -tx.coinsDelta
        }
    }
    return total
}

fun todayString(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun nowTimeString(): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date())

fun newId(): String = UUID.randomUUID().toString().take(8)

/**
 * The 6 server daily-task rows (Flutter `family_detail_screen.dart`
 * `_buildTasksCard`, Worker `FAMILY_TASK_REWARDS`): sign-in, stay
 * 20 min, mic 10 min, send gift, receive gift, play games. The
 * first three are claimable (EXP + coins); the last three are
 * informational — their EXP accrues per coin with no upper limit
 * ([familyGiftExp] / [familyGameExp]), so they carry no coin
 * reward and never complete. The old 4 invented rows (check-in /
 * wheel / post / room, 50–100 coins) are gone.
 */
fun defaultFamilyTasks(): List<FamilyTask> {
    val rewards = FAMILY_TASK_REWARDS
    return listOf(
        FamilyTask(
            id = "signIn", title = "Sign in", target = 1,
            rewardCoins = rewards.getValue("signIn").coins,
            expReward = rewards.getValue("signIn").exp,
        ),
        FamilyTask(
            id = "stay20", title = "Stay in family room 20 min", target = 20,
            rewardCoins = rewards.getValue("stay20").coins,
            expReward = rewards.getValue("stay20").exp,
        ),
        FamilyTask(
            id = "mic10", title = "Mic on 10 min", target = 10,
            rewardCoins = rewards.getValue("mic10").coins,
            expReward = rewards.getValue("mic10").exp,
        ),
        FamilyTask(id = "sendGift", title = "Send gift — 1 coin = 1 EXP (own family ×2)", target = 1),
        FamilyTask(id = "receiveGift", title = "Receive gift — 1 coin = 1 EXP (own family ×2)", target = 1),
        FamilyTask(id = "playGames", title = "Play games — 100 coins = 1 EXP", target = 1),
    )
}

/** Sets one task's progress (clamped to its target); optionally marks it claimed (never un-claims). */
fun setTaskProgress(tasks: List<FamilyTask>, taskId: String, progress: Int, markClaimed: Boolean = false): List<FamilyTask> =
    tasks.map { task ->
        if (task.id == taskId) {
            task.copy(
                progress = progress.coerceIn(0, task.target),
                claimed = task.claimed || markClaimed,
            )
        } else {
            task
        }
    }

/** Current progress of one task (0 when the task is absent). */
fun taskProgress(tasks: List<FamilyTask>, taskId: String): Int =
    tasks.firstOrNull { it.id == taskId }?.progress ?: 0

/**
 * Local placeholder families — the Join list and the Top families list.
 * Each has seeded members, posts, a linked room (a placeholder Party
 * room id) and a wallet history, so every detail screen works.
 */
fun placeholderFamilies(): List<Family> = listOf(
    Family(
        id = "fam-royal",
        name = "Royal Darbar",
        tag = "ROYAL",
        motto = "Where every voice is royal.",
        level = 42,
        exp = 18_500L,
        members = listOf(
            FamilyMember("m1", "King Khan", FamilyRole.OWNER, 95_000L),
            FamilyMember("m2", "Rani", FamilyRole.MANAGER, 61_000L),
            FamilyMember("m3", "Zara", FamilyRole.ADMIN, 44_000L),
            FamilyMember("m4", "Aarav", FamilyRole.MEMBER, 21_000L),
            FamilyMember("m5", "Meera", FamilyRole.MEMBER, 18_500L),
        ),
        roomId = "10000004",
        roomName = "Royal Darbar",
        walletBalance = 128_000L,
        vaultBalance = 40_500_000L,
        vaultHistory = listOf(
            VaultTx("v1", "Monthly reward — Rank #1", 40_500_000L, "Dec 1"),
        ),
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "King Khan", "Welcome to Royal Darbar! Sing, chat, enjoy.", likes = 214, comments = 38, time = "2h ago"),
            FamilyPost("p2", "Zara", "Tonight 9 PM — singing night in the family room!", likes = 96, comments = 21, time = "5h ago"),
            FamilyPost("p3", "Rani", "New members, say hello in the room!", likes = 57, comments = 12, time = "Yesterday"),
        ),
        transfers = listOf(
            WalletTransfer("t1", "Weekly reward to Zara", 5_000L, "Yesterday"),
            WalletTransfer("t2", "Room event prize", -2_000L, "2 days ago"),
        ),
    ),
    Family(
        id = "fam-golden",
        name = "Golden Voice",
        tag = "GOLD",
        motto = "Golden voices, golden hearts.",
        level = 38,
        exp = 9_200L,
        members = listOf(
            FamilyMember("m1", "Anita", FamilyRole.OWNER, 88_000L),
            FamilyMember("m2", "Rohan", FamilyRole.MANAGER, 52_000L),
            FamilyMember("m3", "Simran", FamilyRole.ADMIN, 39_000L),
            FamilyMember("m4", "Vicky", FamilyRole.MEMBER, 17_000L),
        ),
        roomId = "10000003",
        roomName = "Singing Stars",
        walletBalance = 96_500L,
        vaultBalance = 24_300_000L,
        vaultHistory = listOf(
            VaultTx("v1", "Monthly reward — Rank #2", 24_300_000L, "Dec 1"),
        ),
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "Anita", "Golden Voice family — auditions open every Sunday!", likes = 143, comments = 26, time = "3h ago"),
            FamilyPost("p2", "Rohan", "Best singer of the week gets 5,000 coins.", likes = 88, comments = 19, time = "Yesterday"),
        ),
        transfers = listOf(
            WalletTransfer("t1", "Singer of the week prize", 5_000L, "Yesterday"),
        ),
    ),
    Family(
        id = "fam-midnight",
        name = "Midnight Stars",
        tag = "STAR",
        motto = "We shine after midnight.",
        level = 35,
        exp = 21_000L,
        members = listOf(
            FamilyMember("m1", "Kabir", FamilyRole.OWNER, 74_000L),
            FamilyMember("m2", "Meera", FamilyRole.ADMIN, 41_000L),
            FamilyMember("m3", "Imran", FamilyRole.MEMBER, 19_000L),
        ),
        roomId = "10000002",
        roomName = "Midnight Chai Talks",
        walletBalance = 74_200L,
        vaultBalance = 16_200_000L,
        vaultHistory = listOf(
            VaultTx("v1", "Monthly reward — Rank #3", 16_200_000L, "Dec 1"),
        ),
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "Kabir", "Midnight talks start at 12 — bring your chai.", likes = 121, comments = 30, time = "1h ago"),
        ),
        transfers = emptyList(),
    ),
    Family(
        id = "fam-dilse",
        name = "Dil Se Family",
        tag = "DIL",
        motto = "Dil se, dil tak.",
        level = 31,
        exp = 4_800L,
        members = listOf(
            FamilyMember("m1", "Simran", FamilyRole.OWNER, 66_000L),
            FamilyMember("m2", "Aarav", FamilyRole.MANAGER, 38_000L),
            FamilyMember("m3", "Zara", FamilyRole.MEMBER, 12_000L),
        ),
        roomId = "10000001",
        roomName = "Dil Se Dosti",
        walletBalance = 58_000L,
        vaultBalance = 8_100_000L,
        vaultHistory = listOf(
            VaultTx("v1", "Monthly reward — Rank #4–6", 8_100_000L, "Dec 1"),
        ),
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "Simran", "Dil Se Family welcomes everyone with an open heart.", likes = 79, comments = 14, time = "4h ago"),
        ),
        transfers = emptyList(),
    ),
    Family(
        id = "fam-singing",
        name = "Singing Souls",
        tag = "SOUL",
        motto = "Every soul has a song.",
        level = 27,
        exp = 12_300L,
        members = listOf(
            FamilyMember("m1", "Rohan", FamilyRole.OWNER, 54_000L),
            FamilyMember("m2", "Anita", FamilyRole.MEMBER, 15_000L),
        ),
        roomId = "10000009",
        roomName = "Morning Melodies",
        walletBalance = 41_000L,
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "Rohan", "Morning melodies every day at 7 AM.", likes = 64, comments = 9, time = "6h ago"),
        ),
        transfers = emptyList(),
    ),
    Family(
        id = "fam-chai",
        name = "Chai Talks",
        tag = "CHAI",
        motto = "Chai, baatein, dosti.",
        level = 22,
        exp = 7_100L,
        members = listOf(
            FamilyMember("m1", "Meera", FamilyRole.OWNER, 43_000L),
            FamilyMember("m2", "Kabir", FamilyRole.MEMBER, 11_000L),
        ),
        roomId = "10000002",
        roomName = "Midnight Chai Talks",
        walletBalance = 22_500L,
        tasks = defaultFamilyTasks(),
        posts = emptyList(),
        transfers = emptyList(),
    ),
    Family(
        id = "fam-comedy",
        name = "Comedy Club",
        tag = "LOL",
        motto = "Hasna mana hai? Nahi — zaroori hai!",
        level = 18,
        exp = 3_400L,
        members = listOf(
            FamilyMember("m1", "Vicky", FamilyRole.OWNER, 31_000L),
            FamilyMember("m2", "Simran", FamilyRole.MEMBER, 9_000L),
        ),
        roomId = "10000005",
        roomName = "Comedy Nights",
        walletBalance = 18_000L,
        tasks = defaultFamilyTasks(),
        posts = listOf(
            FamilyPost("p1", "Vicky", "Joke of the day — winner gets featured!", likes = 45, comments = 11, time = "8h ago"),
        ),
        transfers = emptyList(),
    ),
    Family(
        id = "fam-melody",
        name = "Melody Makers",
        tag = "MEL",
        motto = "Making melodies together.",
        level = 12,
        exp = 5_900L,
        members = listOf(
            FamilyMember("m1", "Imran", FamilyRole.OWNER, 22_000L),
            FamilyMember("m2", "Zara", FamilyRole.MEMBER, 7_500L),
        ),
        roomId = "10000009",
        roomName = "Morning Melodies",
        walletBalance = 9_800L,
        tasks = defaultFamilyTasks(),
        posts = emptyList(),
        transfers = emptyList(),
    ),
)

/** Monthly ranking points for a family (local, deterministic). */
fun Family.monthlyPoints(): Long = level * 1_000L + memberCount * 50L + exp / 10

/** Progress +1 on one task (never past its target). Shared by the local store and the server mappers below. */
fun bumpTaskProgress(tasks: List<FamilyTask>, taskId: String): List<FamilyTask> =
    tasks.map { task ->
        if (task.id == taskId && task.progress < task.target) {
            task.copy(progress = task.progress + 1)
        } else {
            task
        }
    }

// ---------------------------------------------------------------------------
// Server wiring (Batch 1d) — pure mappings + the Context-free [FamilyRemote].
//
// Rule for every mapper: a null / not-ok response returns null (or the
// input unchanged where noted) so the caller keeps its last-known
// local state. Nothing here throws, touches prefs, or shows UI.
// ---------------------------------------------------------------------------

/** Server role string ("leader" / "manager" / "admin" / "member") -> local [FamilyRole]. */
fun familyRoleFromServer(role: String?): FamilyRole = when (role?.lowercase()) {
    "leader", "owner" -> FamilyRole.OWNER
    "manager" -> FamilyRole.MANAGER
    "admin" -> FamilyRole.ADMIN
    else -> FamilyRole.MEMBER
}

/** Local [FamilyRole] -> the Worker role string for `POST /api/family/admin`. */
fun familyRoleToServer(role: FamilyRole): String = when (role) {
    FamilyRole.OWNER -> "leader"
    FamilyRole.MANAGER -> "manager"
    FamilyRole.ADMIN -> "admin"
    FamilyRole.MEMBER -> "member"
}

/** Server millis -> the "MMM d, HH:mm" label local post / transfer rows show. */
fun formatFamilyServerTime(millis: Long): String =
    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(millis))

fun familyMemberFromRow(row: FamilyMemberRow, userId: String, existingContribution: Long = 0L): FamilyMember =
    FamilyMember(
        id = row.userId,
        name = row.displayName.ifBlank { "User" },
        role = familyRoleFromServer(row.role),
        // The server member rows carry no EXP (given_exp lives only
        // in the monthly-ranking rows), so the caller passes the
        // local contribution through — a refresh must not zero the
        // Top-members display.
        contribution = existingContribution,
        isYou = row.userId == userId,
    )

fun joinRequestFromRow(row: FamilyJoinRequestRow): JoinRequest =
    JoinRequest(
        id = row.userId,
        name = row.displayName.ifBlank { "User" },
        userId = row.userId,
    )

/**
 * Merges a `GET /api/family` state response into a local [Family].
 * Server fields win (id / name / tag / level / EXP / wallet /
 * members / join requests); local-only state (tasks, posts,
 * transfers, vault, wheel day-counters, room link) is preserved
 * when the server family is the same one as [current], and reset
 * when it is a different family.
 */
fun familyFromStateFamily(
    state: FamilyStateFamily,
    members: List<FamilyMemberRow>,
    requests: List<FamilyJoinRequestRow>,
    current: Family?,
    userId: String,
): Family {
    val sameFamily = current?.id == state.id
    val contributions = current?.members?.associate { it.id to it.contribution } ?: emptyMap()
    return Family(
        id = state.id,
        name = state.name,
        tag = state.tag,
        motto = if (sameFamily) current.motto else "",
        level = state.level,
        exp = state.experience,
        members = members.map { familyMemberFromRow(it, userId, contributions[it.userId] ?: 0L) },
        roomId = if (sameFamily) current.roomId else null,
        roomName = if (sameFamily) current.roomName else null,
        walletBalance = state.walletCoins,
        vaultBalance = if (sameFamily) current.vaultBalance else 0L,
        vaultHistory = if (sameFamily) current.vaultHistory else emptyList(),
        lastCheckInDate = if (sameFamily) current.lastCheckInDate else "",
        wheelSpinsDate = if (sameFamily) current.wheelSpinsDate else "",
        wheelSpinsUsed = if (sameFamily) current.wheelSpinsUsed else 0,
        tasks = if (sameFamily) current.tasks else defaultFamilyTasks(),
        posts = if (sameFamily) current.posts else emptyList(),
        transfers = if (sameFamily) current.transfers else emptyList(),
        joinRequests = requests.map(::joinRequestFromRow),
        lastWheelPrize = if (sameFamily) current.lastWheelPrize else "",
        serverSpinsLeft = if (sameFamily) current.serverSpinsLeft else null,
    )
}

/**
 * One `GET /api/family/list` row -> a local [Family] for the join /
 * top lists. The list carries no members, so the row's leader is the
 * only member and the row's `member_count` is kept in
 * [Family.memberCountOverride] until a full state/detail refresh
 * replaces it with real members.
 */
fun familyFromListRow(row: FamilyListRow): Family = Family(
    id = row.id,
    name = row.name,
    tag = row.tag,
    level = row.level.level,
    exp = row.experience,
    members = listOf(
        FamilyMember(
            id = row.leaderUserId,
            name = row.leaderName.ifBlank { "User" },
            role = FamilyRole.OWNER,
        ),
    ),
    walletBalance = row.walletCoins,
    tasks = defaultFamilyTasks(),
    memberCountOverride = row.memberCount,
)

/**
 * Merges a `GET /api/family/detail` response into [current]. Returns
 * null (keep last-known) when there is no current family, the
 * response is not ok / has no family, or the detail is for a
 * DIFFERENT family than [current] — the detail screen also shows
 * placeholder families the user has not joined, and those must never
 * overwrite the stored family. The vault balance is NOT in this
 * response (it comes from `familyVault`); the local balance is kept.
 */
fun applyFamilyDetail(current: Family?, detail: FamilyDetailResponse, userId: String): Family? {
    if (current == null) return null
    val family = detail.family ?: return null
    if (!detail.ok || family.id != current.id) return null
    val myRole = family.myRole?.let(::familyRoleFromServer)
    val contributions = current.members.associate { it.id to it.contribution }
    val members = detail.members.map { familyMemberFromRow(it, userId, contributions[it.userId] ?: 0L) }.map { member ->
        if (member.isYou && myRole != null) member.copy(role = myRole) else member
    }
    return current.copy(
        name = family.name,
        tag = family.tag,
        level = family.level,
        exp = family.experience,
        walletBalance = family.walletCoins ?: current.walletBalance,
        members = members,
        memberCountOverride = null,
        roomId = detail.room?.id ?: current.roomId,
        roomName = detail.room?.name ?: current.roomName,
        joinRequests = detail.joinRequests.map(::joinRequestFromRow),
        wheelSpinsDate = if (detail.wheel != null) todayString() else current.wheelSpinsDate,
        serverSpinsLeft = detail.wheel?.spinsLeft ?: current.serverSpinsLeft,
    )
}

/**
 * Merges a `GET /api/family/tasks` response into [current]. The
 * server is authoritative for today's sign-in / stay / mic status:
 * a sign-in marks today and completes the sign-in task (the server
 * already awarded its +405,000 EXP + 8,100 coins, so the task is
 * marked claimed — never payable twice); stay/mic minutes sync to
 * the server count (never backwards — local minutes already
 * reported are kept when higher) and an awarded row marks its
 * task claimed. Returns [current] unchanged when nothing changed,
 * null on a null / not-ok response.
 */
fun applyFamilyTasks(current: Family?, tasks: FamilyTasksResponse?): Family? {
    if (current == null || tasks == null || !tasks.ok) return null
    val stayMinutes = tasks.stay.minutes.coerceAtLeast(0)
    val micMinutes = tasks.mic.minutes.coerceAtLeast(0)
    if (!tasks.signedIn && stayMinutes == 0 && !tasks.stay.awarded &&
        micMinutes == 0 && !tasks.mic.awarded
    ) {
        return current
    }
    var merged = current
    if (tasks.signedIn) {
        merged = merged.copy(
            lastCheckInDate = todayString(),
            tasks = setTaskProgress(merged.tasks, "signIn", 1, markClaimed = true),
        )
    }
    merged = merged.copy(
        tasks = setTaskProgress(
            merged.tasks, "stay20",
            maxOf(taskProgress(merged.tasks, "stay20"), stayMinutes),
            markClaimed = tasks.stay.awarded,
        ),
    )
    merged = merged.copy(
        tasks = setTaskProgress(
            merged.tasks, "mic10",
            maxOf(taskProgress(merged.tasks, "mic10"), micMinutes),
            markClaimed = tasks.mic.awarded,
        ),
    )
    return merged
}

/**
 * Merges a `GET /api/family/vault` response into [current] — the
 * reward history only. The vault BALANCE is not in this response
 * (per the model doc it comes with `familyDetail`), so the local
 * balance is kept. Returns null on a null / not-ok response.
 */
fun applyFamilyVault(current: Family?, vault: FamilyVaultResponse?): Family? {
    if (current == null || vault == null || !vault.ok) return null
    return current.copy(
        vaultHistory = vault.history.map {
            VaultTx(
                id = it.id,
                label = it.detail,
                amount = it.coins,
                time = formatFamilyServerTime(it.createdAt),
            )
        },
    )
}

/** Result of a server check-in: the merged family (null = no change) + coins awarded (null = none). */
data class FamilyCheckInResult(val family: Family?, val coinsAwarded: Long?)

/**
 * Merges a `POST /api/family/check-in` response into [current].
 * A fresh check-in marks today, adds the server coins to the family
 * wallet, adds the server EXP (+405,000, via [addFamilyExp] — the
 * level-up loop now runs on the real total-EXP table) and completes
 * the sign-in task as claimed (the award already landed — the
 * task must not pay a second time through [FamilyStore.claimTask]).
 * A repeat (`already_checked_in`) still marks today and completes
 * the task, but awards nothing twice: the original `exp_awarded`
 * is NOT added again and no coins move. Returns nulls on a null /
 * not-ok response.
 */
fun applyFamilyCheckIn(current: Family?, response: FamilyCheckInResponse?): FamilyCheckInResult {
    if (current == null || response == null || !response.ok) {
        return FamilyCheckInResult(null, null)
    }
    val withExp = if (response.alreadyCheckedIn) {
        current
    } else {
        addFamilyExp(current, response.expAwarded)
    }
    val merged = withExp.copy(
        lastCheckInDate = todayString(),
        walletBalance = withExp.walletBalance + response.coinsAwarded,
        tasks = setTaskProgress(withExp.tasks, "signIn", 1, markClaimed = true),
        transfers = if (response.coinsAwarded > 0L) {
            withExp.transfers + WalletTransfer(
                id = newId(),
                label = "Daily check-in reward",
                amount = response.coinsAwarded,
                time = nowTimeString(),
            )
        } else {
            withExp.transfers
        },
    )
    return FamilyCheckInResult(merged, response.coinsAwarded.takeIf { !response.alreadyCheckedIn })
}

/** Result of a server wheel spin: the merged family (null = no change) + coins won (null = no win). */
data class FamilyWheelSpin(val family: Family?, val coins: Long?)

/**
 * Merges a `POST /api/family/lucky-wheel/spin` response into
 * [current]. A win adds the coins, records the prize and marks the
 * server spins as used (one spin per user per day server-side).
 * A wheel spin completes no daily task — the 6 server rows have
 * no wheel row. An `already_spun` error still tells the truth —
 * this user has spun today — so the spins-left is remembered as 0
 * without touching the wallet. Any other null / error response
 * returns nulls (keep last-known). The local spins-per-day counter
 * is untouched: the server regime is tracked in
 * [Family.serverSpinsLeft].
 */
fun applyWheelSpin(current: Family?, response: FamilyLuckyWheelSpinResponse?): FamilyWheelSpin {
    if (current == null || response == null) return FamilyWheelSpin(null, null)
    if (response.ok) {
        val merged = current.copy(
            wheelSpinsDate = todayString(),
            walletBalance = current.walletBalance + response.coins,
            lastWheelPrize = "+${response.coins} coins",
            serverSpinsLeft = 0,
            transfers = current.transfers + WalletTransfer(
                id = newId(),
                label = "Lucky wheel win",
                amount = response.coins,
                time = nowTimeString(),
            ),
        )
        return FamilyWheelSpin(merged, response.coins)
    }
    if (response.error == "already_spun") {
        // The date matters: spinsLeftToday() only honours a server
        // spins-left on the day it was seen.
        return FamilyWheelSpin(current.copy(wheelSpinsDate = todayString(), serverSpinsLeft = 0), null)
    }
    return FamilyWheelSpin(null, null)
}

/**
 * Merges a `GET /api/family/trends` response into [current] —
 * replaces the local posts with the server feed. Returns null on a
 * null / not-ok response, or when the trends are for a different
 * family than [current].
 */
fun applyFamilyTrends(current: Family?, familyId: String, trends: FamilyTrendsResponse?): Family? {
    if (current == null || trends == null || !trends.ok) return null
    if (current.id != familyId) return null
    return current.copy(
        posts = trends.posts.map {
            FamilyPost(
                id = it.id,
                author = it.displayName.ifBlank { "User" },
                text = it.text,
                likes = it.likeCount,
                likedByYou = it.likedByMe,
                comments = it.commentCount,
                time = formatFamilyServerTime(it.createdAt),
            )
        },
    )
}

/**
 * Maps a `GET /api/family/wallet/transfers` response to local
 * transfer rows. Amounts are signed from the viewer's side (sent =
 * negative, received = positive). Returns null on a null / not-ok
 * response.
 */
fun transfersFromServer(response: FamilyWalletTransfersResponse?, userId: String): List<WalletTransfer>? {
    if (response == null || !response.ok) return null
    return response.transfers.map { row ->
        val sentByMe = row.senderUserId == userId
        val receivedByMe = row.receiverUserId == userId
        val label = when {
            sentByMe -> "Sent to ${row.receiverName.ifBlank { "User" }}"
            receivedByMe -> "Received from ${row.senderName.ifBlank { "User" }}"
            else -> "${row.senderName.ifBlank { "User" }} → ${row.receiverName.ifBlank { "User" }}"
        }
        WalletTransfer(
            id = row.id.ifBlank { newId() },
            label = label,
            amount = if (sentByMe) -row.coins else row.coins,
            time = formatFamilyServerTime(row.createdAt),
        )
    }
}

/** What a server join attempt came back with. */
enum class FamilyJoinOutcome {
    /** Direct join (open family): the user is now a member. */
    JOINED,
    /** Approval family: the request is pending, the user is not a member yet. */
    APPLIED,
    /** No answer / not ok: nothing changed locally. */
    FAILED,
}

/** `GET /api/family` sync: my family (null = in none) + the join list. */
data class FamilyStateSync(val family: Family?, val available: List<Family>)

/**
 * Context-free family wiring: every method takes the current local
 * state and returns the next state (or null = no change), so the
 * wiring is unit-testable without Android. A null [BackendApi]
 * (disconnected) returns the input unchanged and makes no call;
 * a null / not-ok response also keeps the last-known state.
 * [FamilyStore] wraps this with prefs persistence.
 */
class FamilyRemote(private val api: BackendApi?) {

    /** True once a [BackendApi] is attached (connect-time). */
    val isConnected: Boolean get() = api != null

    /** `GET /api/family?user_id=` — my family + the join list when in none. */
    suspend fun refreshState(userId: String, current: Family?): FamilyStateSync? {
        val response = api?.familyState(userId) ?: return null
        if (!response.ok) return null
        val family = response.family?.let {
            familyFromStateFamily(it, response.members, response.joinRequests, current, userId)
        }
        return FamilyStateSync(family, response.availableFamilies.map(::familyFromListRow))
    }

    /** `GET /api/family/list` — the join / top lists, experience first. */
    suspend fun refreshList(country: String? = null): List<Family>? {
        val response = api?.familyList(country) ?: return null
        if (!response.ok) return null
        return response.families.map(::familyFromListRow)
    }

    /** `GET /api/family/detail?family_id=` — HOME tab data for my family. */
    suspend fun refreshDetail(familyId: String, current: Family?, userId: String): Family? {
        val response = api?.familyDetail(familyId) ?: return null
        return applyFamilyDetail(current, response, userId)
    }

    /** `GET /api/family/tasks` — today's sign-in / stay / mic status. */
    suspend fun refreshTasks(current: Family?): Family? {
        val response = api?.familyTasks() ?: return null
        return applyFamilyTasks(current, response)
    }

    /** `GET /api/family/vault?family_id=` — vault reward history. */
    suspend fun refreshVault(familyId: String, current: Family?): Family? {
        val response = api?.familyVault(familyId) ?: return null
        return applyFamilyVault(current, response)
    }

    /** `GET /api/family/trends?family_id=` — the Trends feed. */
    suspend fun refreshTrends(familyId: String, current: Family?): Family? {
        val response = api?.familyTrends(familyId) ?: return null
        return applyFamilyTrends(current, familyId, response)
    }

    /** `GET /api/family/wallet/transfers` — family wallet transfer history. */
    suspend fun refreshTransfers(userId: String): List<WalletTransfer>? {
        val response = api?.familyWalletTransfers() ?: return null
        return transfersFromServer(response, userId)
    }

    /** `POST /api/family/create` — money call (90,000,000 coins, or free); logo is mandatory server-side. */
    suspend fun createFamily(
        userId: String,
        name: String,
        tag: String,
        approvalRequired: Boolean,
        logoKey: String?,
    ): CreateFamilyResponse? = api?.createFamily(userId, name, tag, approvalRequired, logoKey)

    /** `POST /api/family/join-request` — direct join (open) or a pending request (approval). */
    suspend fun requestJoin(userId: String, familyId: String): FamilyJoinRequestResponse? =
        api?.requestFamilyJoin(userId, familyId)

    /** `POST /api/family/join-request/resolve` — approve / reject a join request. */
    suspend fun resolveJoin(userId: String, targetUserId: String, approve: Boolean): FamilyJoinResolveResponse? =
        api?.resolveFamilyJoin(userId, targetUserId, approve)

    /** `POST /api/family/admin` (role form) — appoint manager / admin / member. */
    suspend fun setRole(userId: String, targetUserId: String, role: FamilyRole): FamilySetRoleResponse? =
        api?.setFamilyRole(userId, targetUserId, familyRoleToServer(role))

    /** `POST /api/family/member/remove` — remove a member. */
    suspend fun removeMember(userId: String, targetUserId: String): Boolean =
        api?.removeFamilyMember(userId, targetUserId)?.ok == true

    /** `POST /api/family/leave` — leave; a leader leaving alone disbands the family. */
    suspend fun leave(userId: String): FamilyLeaveResponse? = api?.leaveFamily(userId)

    /** `POST /api/family/wallet/send` — money call: send coins to a member of the same family. */
    suspend fun sendCoins(receiverUserId: String, coins: Long): SendFamilyCoinsResponse? =
        api?.sendFamilyCoins(receiverUserId, coins)

    /** `POST /api/family/check-in` — daily sign-in. */
    suspend fun checkIn(userId: String, current: Family?): FamilyCheckInResult =
        applyFamilyCheckIn(current, api?.familyCheckIn(userId))

    /** `POST /api/family/lucky-wheel/spin` — daily wheel spin (one per user per day). */
    suspend fun spinWheel(userId: String, familyId: String, current: Family?): FamilyWheelSpin =
        applyWheelSpin(current, api?.familyLuckyWheelSpin(userId, familyId))

    /** `POST /api/family/task/progress` — report minutes in a family room (stay / mic). */
    suspend fun reportTaskProgress(userId: String, kind: String, minutes: Int): FamilyTaskProgressResponse? =
        api?.familyTaskProgress(userId, kind, minutes)

    /** `POST /api/family/trends/post` — post to the Trends feed; returns the server post id on success. */
    suspend fun postTrend(userId: String, text: String): String? {
        val response = api?.createFamilyTrendPost(userId, text) ?: return null
        if (!response.ok) return null
        return response.postId
    }

    /** `POST /api/family/trends/like` — like / unlike toggle; returns the liked state on success. */
    suspend fun likeTrend(userId: String, postId: String): Boolean? {
        val response = api?.likeFamilyTrendPost(userId, postId) ?: return null
        if (!response.ok) return null
        return response.liked
    }

    /** `POST /api/family/notice` — set the family notice (leader / manager / admin). No UI yet. */
    suspend fun updateNotice(userId: String, notice: String): Boolean =
        api?.updateFamilyNotice(userId, notice)?.ok == true

    /** `POST /api/family/update` — rename / re-tag (leader only, once per 30 days each). No UI yet. */
    suspend fun updateNameTag(userId: String, name: String?, tag: String?): UpdateFamilyNameTagResponse? =
        api?.updateFamilyNameTag(userId, name, tag)

    /** `GET /api/family/monthly-ranking?family_id=&kind=` — Charm / Wealth / Active Star members. No UI yet. */
    suspend fun monthlyRanking(familyId: String, kind: String): FamilyMonthlyRankingResponse? =
        api?.familyMonthlyRanking(familyId, kind)

    /** `GET /api/family/weekly?family_id=` — this week's gifting, tiers, rankings. No UI yet. */
    suspend fun weekly(familyId: String): FamilyWeeklyResponse? = api?.familyWeekly(familyId)

    /** `GET /api/family/lucky-draw-records?family_id=` — today's lucky-draw records. No UI yet. */
    suspend fun drawRecords(familyId: String): FamilyLuckyDrawRecordsResponse? =
        api?.familyLuckyDrawRecords(familyId)
}

/**
 * Local family store — one JSON document in "vybed_local".
 * Every mutation saves immediately and updates the flow.
 */
class FamilyStore(context: Context, api: BackendApi? = null) {
    companion object {
        private const val KEY_FAMILY_JSON = "family_state_v1"
        /** Mirrors AppState.KEY_USER_ID (private there) in the same prefs file. */
        private const val KEY_USER_ID = "user_id"
        private const val WHEEL_SPINS_PER_DAY = 1
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    /** Server wiring (null api = disconnected = local-only, the default). */
    private val remote = FamilyRemote(api)

    /** True once a [BackendApi] is attached (connect-time); false = local-only. */
    val hasApi: Boolean get() = remote.isConnected

    private val _availableFamilies = MutableStateFlow<List<Family>>(emptyList())
    /**
     * Server family list (join / top lists) when connected; empty
     * when local-only — screens fall back to [placeholderFamilies].
     */
    val availableFamilies: StateFlow<List<Family>> = _availableFamilies.asStateFlow()

    /** The logged-in user id from the shared prefs, or null when logged out. */
    private fun currentUserId(): String? =
        prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() }

    private val _family = MutableStateFlow<Family?>(load())
    val family: StateFlow<Family?> = _family.asStateFlow()

    private fun load(): Family? {
        val raw = prefs.getString(KEY_FAMILY_JSON, null) ?: return null
        return runCatching { json.decodeFromString<Family>(raw) }.getOrNull()
            // One member, one row: a persisted list from an older
            // build may hold the same member id twice.
            ?.let { it.copy(members = dedupeByUserId(it.members) { member -> member.id }) }
    }

    private fun save(family: Family?) {
        if (family == null) {
            prefs.edit().remove(KEY_FAMILY_JSON).apply()
        } else {
            prefs.edit().putString(KEY_FAMILY_JSON, json.encodeToString(Family.serializer(), family)).apply()
        }
        _family.value = family
    }

    private fun update(transform: (Family) -> Family): Family? {
        val current = _family.value ?: return null
        val next = transform(current)
        save(next)
        return next
    }

    /** Creates a family — the user becomes Owner. Seeds 2 join requests. */
    fun createFamily(name: String, tag: String, motto: String, yourName: String): Family {
        val family = Family(
            id = "fam-mine-" + newId(),
            name = name.trim(),
            tag = tag.trim().uppercase().take(8),
            motto = motto.trim(),
            level = 1,
            exp = 0L,
            members = listOf(
                FamilyMember(id = "you", name = yourName, role = FamilyRole.OWNER, isYou = true),
            ),
            walletBalance = 0L,
            tasks = defaultFamilyTasks(),
            posts = emptyList(),
            transfers = emptyList(),
            joinRequests = listOf(
                JoinRequest(id = "jr1", name = "Rohan", note = "I love singing!"),
                JoinRequest(id = "jr2", name = "Simran", note = "Please add me."),
            ),
        )
        save(family)
        return family
    }

    /** Joins a placeholder family — the user becomes a Member of it. */
    fun joinFamily(template: Family, yourName: String): Family {
        // One member, one row: re-joining a family that already lists
        // "you" must not add a second "you" — the first row wins.
        // A server list row counts its members in memberCountOverride;
        // joining adds one to that count (a full refresh replaces it
        // with real members).
        val joined = template.copy(
            memberCountOverride = template.memberCount + 1,
            members = dedupeByUserId(
                template.members + FamilyMember(
                    id = "you", name = yourName, role = FamilyRole.MEMBER, isYou = true,
                ),
            ) { it.id },
        )
        save(joined)
        return joined
    }

    /** Leaves / disbands the current family (local only). */
    fun leaveFamily() {
        save(null)
    }

    /**
     * Adds EXP, levelling up (max Lv.50). Returns the new level.
     * Every level gained pays its vault reward
     * ([familyUpgradeVaultReward]) into the family vault, with a
     * vault-history entry — the vault's level-up income.
     * (Pure work lives in [addFamilyExp]; this is the save wrapper.)
     */
    fun addExp(amount: Long): Int {
        var newLevel = 1
        update { family ->
            val next = addFamilyExp(family, amount)
            newLevel = next.level
            next
        }
        return newLevel
    }

    /** Daily check-in — once per day. Returns false when already done today. */
    fun checkIn(): Boolean {
        val today = todayString()
        val current = _family.value ?: return false
        if (current.lastCheckInDate == today) return false
        // Server values (Worker FAMILY_TASK_REWARDS.signIn): +405,000
        // family EXP + 8,100 coins, once a day. The sign-in task is
        // marked claimed at once — the award already landed here,
        // so it must not pay a second time through claimTask().
        update { family ->
            family.copy(
                lastCheckInDate = today,
                walletBalance = family.walletBalance + 8_100L,
                tasks = setTaskProgress(family.tasks, "signIn", 1, markClaimed = true),
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Daily check-in reward", amount = 8_100L, time = nowTimeString(),
                ),
            )
        }
        addExp(405_000L)
        return true
    }

    /**
     * Lucky wheel — one spin per user per day (server rule). The
     * prize is a weighted roll over the 8 level-scaled segments
     * ([familyLuckyWheelRoll]); a spin wins coins only, no family
     * EXP, and completes no daily task. Returns the prize, or null
     * when out of spins.
     */
    fun spinWheel(): Long? {
        val today = todayString()
        val current = _family.value ?: return null
        val usedToday = if (current.wheelSpinsDate == today) current.wheelSpinsUsed else 0
        if (usedToday >= WHEEL_SPINS_PER_DAY) return null
        val prize = familyLuckyWheelRoll(current.level) { Random.nextDouble() }.coins
        update { family ->
            family.copy(
                wheelSpinsDate = today,
                wheelSpinsUsed = usedToday + 1,
                walletBalance = family.walletBalance + prize,
                lastWheelPrize = "+$prize coins",
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Lucky wheel win", amount = prize, time = nowTimeString(),
                ),
            )
        }
        return prize
    }

    fun spinsLeftToday(): Int {
        val current = _family.value ?: return 0
        // A server spins-left value only applies on the day it was
        // seen; a new day falls back to the local 1-spin-a-day rule.
        if (current.serverSpinsLeft != null && current.wheelSpinsDate == todayString()) {
            return current.serverSpinsLeft.coerceAtLeast(0)
        }
        val used = if (current.wheelSpinsDate == todayString()) current.wheelSpinsUsed else 0
        return (WHEEL_SPINS_PER_DAY - used).coerceAtLeast(0)
    }

    fun checkedInToday(): Boolean {
        val current = _family.value ?: return false
        return current.lastCheckInDate == todayString()
    }

    /**
     * Claims a finished task's reward. Returns false when not done /
     * already claimed. The claim pays the task's coins AND its family
     * EXP ([FamilyTask.expReward], level-ups included) — the local
     * stand-in for the server's once-only award at the threshold.
     * (Sign-in is never claimable this way: check-in awards it at
     * once and marks the task claimed.)
     */
    fun claimTask(taskId: String): Boolean {
        val current = _family.value ?: return false
        val task = current.tasks.firstOrNull { it.id == taskId } ?: return false
        if (!task.done || task.claimed) return false
        update { family ->
            val claimed = family.copy(
                walletBalance = family.walletBalance + task.rewardCoins,
                tasks = family.tasks.map {
                    if (it.id == taskId) it.copy(claimed = true) else it
                },
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Task reward: ${task.title}", amount = task.rewardCoins, time = nowTimeString(),
                ),
            )
            addFamilyExp(claimed, task.expReward)
        }
        return true
    }

    /**
     * Records a room visit: +1 minute on the stay-20-minutes task.
     * (The detail screen already reports that same 1 minute to the
     * server with `reportTaskProgressOnServer("stay", 1)`; this is
     * the local mirror of it. Mic minutes come from the server.)
     */
    fun recordRoomVisit() {
        update { family -> family.copy(tasks = bumpTask(family.tasks, "stay20")) }
    }

    /** Adds a Trends post. Returns false when the text is blank. */
    fun addPost(author: String, text: String, postId: String? = null): Boolean {
        if (text.isBlank()) return false
        update { family ->
            family.copy(
                posts = listOf(
                    FamilyPost(id = postId ?: newId(), author = author, text = text.trim(), time = "Just now"),
                ) + family.posts,
            )
        }
        return true
    }

    /** Toggles a like on a Trends post. */
    fun toggleLike(postId: String) {
        update { family ->
            family.copy(
                posts = family.posts.map { post ->
                    if (post.id != postId) post
                    else if (post.likedByYou) post.copy(likedByYou = false, likes = (post.likes - 1).coerceAtLeast(0))
                    else post.copy(likedByYou = true, likes = post.likes + 1)
                },
            )
        }
    }

    /** Adds a comment (count only, local) to a Trends post. */
    fun addComment(postId: String) {
        update { family ->
            family.copy(
                posts = family.posts.map { post ->
                    if (post.id == postId) post.copy(comments = post.comments + 1) else post
                },
            )
        }
    }

    /** Accepts a join request — the requester becomes a Member. */
    fun acceptRequest(requestId: String): Boolean {
        val current = _family.value ?: return false
        val request = current.joinRequests.firstOrNull { it.id == requestId } ?: return false
        update { family ->
            family.copy(
                members = family.members + FamilyMember(
                    id = newId(), name = request.name, role = FamilyRole.MEMBER,
                ),
                joinRequests = family.joinRequests.filterNot { it.id == requestId },
            )
        }
        return true
    }

    /** Deletes a join request. */
    fun deleteRequest(requestId: String) {
        update { family ->
            family.copy(joinRequests = family.joinRequests.filterNot { it.id == requestId })
        }
    }

    /** Changes a member's role. Returns false when the cap blocks it. */
    fun changeRole(memberId: String, newRole: FamilyRole): Boolean {
        val current = _family.value ?: return false
        if (newRole == FamilyRole.MANAGER || newRole == FamilyRole.ADMIN) {
            val (maxManager, maxAdmin) = roleCapsForLevel(current.level)
            val count = current.members.count { it.role == newRole && it.id != memberId }
            val cap = if (newRole == FamilyRole.MANAGER) maxManager else maxAdmin
            if (count >= cap) return false
        }
        update { family ->
            family.copy(
                members = family.members.map { member ->
                    if (member.id == memberId) member.copy(role = newRole) else member
                },
            )
        }
        return true
    }

    /** Removes a member (not yourself). */
    fun removeMember(memberId: String) {
        update { family ->
            family.copy(members = family.members.filterNot { it.id == memberId && !it.isYou })
        }
    }

    /**
     * Contributes [amount] of the user's own coins to the family vault.
     * The caller cuts the coins from the user's wallet first (via
     * AppState) and only calls this on success. Any member can
     * contribute. Returns false when the amount is invalid.
     */
    fun contributeToVault(amount: Long): Boolean {
        if (amount <= 0L) return false
        update { family ->
            family.copy(
                vaultBalance = family.vaultBalance + amount,
                vaultHistory = listOf(
                    VaultTx(
                        id = newId(),
                        label = "Contribution from ${family.myName}",
                        amount = amount,
                        time = nowTimeString(),
                    ),
                ) + family.vaultHistory,
            )
        }
        return true
    }

    /**
     * Withdraws [amount] from the family vault to the user's wallet.
     * OWNER ONLY — the vault is at the disposal of the family leader
     * (Flutter family rules). The caller credits the user's wallet
     * (via AppState) only on a true return. Returns false when the
     * caller is not the Owner, the amount is invalid, or the vault
     * is short.
     */
    fun withdrawFromVault(amount: Long): Boolean {
        val current = _family.value ?: return false
        if (current.myRole != FamilyRole.OWNER) return false
        if (amount <= 0L || amount > current.vaultBalance) return false
        update { family ->
            family.copy(
                vaultBalance = family.vaultBalance - amount,
                vaultHistory = listOf(
                    VaultTx(
                        id = newId(),
                        label = "Withdrawn by the Owner",
                        amount = -amount,
                        time = nowTimeString(),
                    ),
                ) + family.vaultHistory,
            )
        }
        return true
    }

    /**
     * Sends coins from the family wallet to a member.
     * Returns false when the amount is invalid or exceeds the balance.
     */
    fun sendCoins(recipientName: String, amount: Long): Boolean {
        val current = _family.value ?: return false
        if (amount <= 0L || amount > current.walletBalance) return false
        update { family ->
            family.copy(
                walletBalance = family.walletBalance - amount,
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Sent to $recipientName", amount = -amount, time = nowTimeString(),
                ),
            )
        }
        return true
    }

    /** Links a Party room as this family's room. */
    fun linkRoom(roomId: String, roomName: String) {
        update { family -> family.copy(roomId = roomId, roomName = roomName) }
    }

    private fun bumpTask(tasks: List<FamilyTask>, taskId: String): List<FamilyTask> =
        bumpTaskProgress(tasks, taskId)

    // ---- Server wiring (Batch 1d) ----
    //
    // Every method below is a local fallback when no BackendApi is
    // attached: the existing sync methods above run exactly as
    // before. When connected, the matching BackendApi method runs
    // first (via [FamilyRemote]) and the local state is updated
    // from its response; a null / not-ok response keeps the
    // last-known local state — never a crash, never raw JSON.

    /** Pulls my family state from the server (or the join list when in none). */
    suspend fun refreshFromServer(): Boolean {
        val userId = currentUserId() ?: return false
        val sync = remote.refreshState(userId, _family.value) ?: return false
        if (sync.family != null) save(sync.family)
        _availableFamilies.value = sync.available
        return true
    }

    /** Pulls the server family list (join / top lists). */
    suspend fun refreshAvailableFamilies(country: String? = null): Boolean {
        val list = remote.refreshList(country) ?: return false
        _availableFamilies.value = list
        return true
    }

    /** Pulls HOME-tab detail for my family (no-op for other families). */
    suspend fun refreshDetailFromServer(familyId: String): Boolean {
        val userId = currentUserId() ?: return false
        val merged = remote.refreshDetail(familyId, _family.value, userId) ?: return false
        save(merged)
        return true
    }

    /** Pulls today's sign-in / stay / mic status for my family. */
    suspend fun refreshTasksFromServer(): Boolean {
        val merged = remote.refreshTasks(_family.value) ?: return false
        save(merged)
        return true
    }

    /** Pulls the vault reward history for my family. */
    suspend fun refreshVaultFromServer(): Boolean {
        val familyId = _family.value?.id ?: return false
        val merged = remote.refreshVault(familyId, _family.value) ?: return false
        save(merged)
        return true
    }

    /** Pulls the Trends feed for my family (no-op for other families). */
    suspend fun refreshTrendsFromServer(familyId: String): Boolean {
        val merged = remote.refreshTrends(familyId, _family.value) ?: return false
        save(merged)
        return true
    }

    /** Pulls the family wallet transfer history. */
    suspend fun refreshTransfersFromServer(): Boolean {
        val userId = currentUserId() ?: return false
        _family.value ?: return false
        val transfers = remote.refreshTransfers(userId) ?: return false
        update { it.copy(transfers = transfers) }
        return true
    }

    /**
     * Creates a family. Local-only when disconnected (existing
     * behaviour). When connected the server creates it first: on
     * success the local family takes the server id; on any failure
     * (including `logo_required` — the create screen has no logo
     * picker yet — and `insufficient_coins`) nothing is created
     * locally and null is returned. The server charges the
     * 90,000,000 coins (or nothing when free); no coins move locally.
     */
    suspend fun createFamilyOnServer(
        name: String,
        tag: String,
        motto: String,
        yourName: String,
        approvalRequired: Boolean = true,
        logoKey: String? = null,
    ): Family? {
        if (!hasApi) return createFamily(name, tag, motto, yourName)
        val userId = currentUserId() ?: return null
        val response = remote.createFamily(userId, name, tag, approvalRequired, logoKey) ?: return null
        if (!response.ok || response.familyId == null) return null
        val local = createFamily(name, tag, motto, yourName)
        val withId = local.copy(id = response.familyId)
        save(withId)
        return withId
    }

    /**
     * Joins a family. Local-only when disconnected (existing
     * behaviour). When connected the server decides: a direct join
     * joins locally, an approval family returns [FamilyJoinOutcome.APPLIED]
     * (request pending — NOT a member yet), any failure returns
     * [FamilyJoinOutcome.FAILED] with nothing changed locally.
     */
    suspend fun joinFamilyOnServer(template: Family, yourName: String): FamilyJoinOutcome {
        if (!hasApi) {
            joinFamily(template, yourName)
            return FamilyJoinOutcome.JOINED
        }
        val userId = currentUserId() ?: return FamilyJoinOutcome.FAILED
        val response = remote.requestJoin(userId, template.id) ?: return FamilyJoinOutcome.FAILED
        if (!response.ok) return FamilyJoinOutcome.FAILED
        if (!response.joined) return FamilyJoinOutcome.APPLIED
        joinFamily(template, yourName)
        return FamilyJoinOutcome.JOINED
    }

    /**
     * Resolves a join request. Local-only when disconnected, and for
     * requests with no server user id (the seeded local requests).
     * When connected the server resolves first; only on success is
     * the request accepted / deleted locally.
     */
    suspend fun resolveJoinRequestOnServer(requestId: String, approve: Boolean): Boolean {
        val current = _family.value ?: return false
        val request = current.joinRequests.firstOrNull { it.id == requestId } ?: return false
        if (!hasApi || request.userId.isBlank()) {
            return if (approve) {
                acceptRequest(requestId)
            } else {
                deleteRequest(requestId)
                true
            }
        }
        val userId = currentUserId() ?: return false
        val response = remote.resolveJoin(userId, request.userId, approve) ?: return false
        if (!response.ok) return false
        return if (approve) {
            acceptRequest(requestId)
        } else {
            deleteRequest(requestId)
            true
        }
    }

    /**
     * Changes a member's role. Local-only when disconnected (caps
     * enforced by [changeRole]). When connected the server is
     * authoritative for the role and its caps — the role it returns
     * is applied without re-checking the local caps table.
     */
    suspend fun changeRoleOnServer(memberId: String, newRole: FamilyRole): Boolean {
        if (!hasApi) return changeRole(memberId, newRole)
        val userId = currentUserId() ?: return false
        val response = remote.setRole(userId, memberId, newRole) ?: return false
        if (!response.ok) return false
        val serverRole = familyRoleFromServer(response.role ?: familyRoleToServer(newRole))
        update { family ->
            family.copy(
                members = family.members.map { member ->
                    if (member.id == memberId) member.copy(role = serverRole) else member
                },
            )
        }
        return true
    }

    /** Removes a member (not yourself). Server first when connected. */
    suspend fun removeMemberOnServer(memberId: String): Boolean {
        if (!hasApi) {
            removeMember(memberId)
            return true
        }
        val userId = currentUserId() ?: return false
        if (!remote.removeMember(userId, memberId)) return false
        removeMember(memberId)
        return true
    }

    /** Leaves / disbands the current family. Server first when connected. */
    suspend fun leaveFamilyOnServer(): Boolean {
        if (!hasApi) {
            leaveFamily()
            return true
        }
        val userId = currentUserId() ?: return false
        val response = remote.leave(userId) ?: return false
        if (!response.ok) return false
        leaveFamily()
        return true
    }

    /**
     * Sends coins from the family wallet to a member, by display
     * name. Local-only when disconnected. When connected the name
     * must match a member (the server needs their user id); on
     * success the local wallet is cut the same way.
     */
    suspend fun sendCoinsOnServer(recipientName: String, amount: Long): Boolean {
        val current = _family.value ?: return false
        if (!hasApi) return sendCoins(recipientName, amount)
        if (amount <= 0L || amount > current.walletBalance) return false
        val receiverId = current.members.firstOrNull { it.name == recipientName }?.id ?: return false
        val response = remote.sendCoins(receiverId, amount) ?: return false
        if (!response.ok) return false
        return sendCoins(recipientName, amount)
    }

    /**
     * Daily check-in. Returns the coins awarded, or null when no
     * check-in was applied (already done today, or no server
     * answer — local state kept). Local-only when disconnected
     * (8,100 coins + 405,000 EXP, the server values); server coins
     * + server EXP when connected (see [applyFamilyCheckIn]).
     */
    suspend fun checkInOnServer(): Long? {
        if (!hasApi) return if (checkIn()) 8_100L else null
        val userId = currentUserId() ?: return null
        val result = remote.checkIn(userId, _family.value)
        if (result.family != null) save(result.family)
        return result.coinsAwarded
    }

    /**
     * Lucky wheel spin. Returns the prize coins, or null when no
     * spin happened (no spins left, or no server answer — local
     * state kept). Local-only when disconnected (1 spin/day, the 8
     * level-scaled segments); one server spin per day when
     * connected.
     */
    suspend fun spinWheelOnServer(): Long? {
        if (!hasApi) return spinWheel()
        val userId = currentUserId() ?: return null
        val current = _family.value ?: return null
        val result = remote.spinWheel(userId, current.id, current)
        if (result.family != null) save(result.family)
        return result.coins
    }

    /**
     * Reports minutes in a family room (stay / mic) to the server.
     * Local-only when disconnected (the local task bump already
     * happened in [recordRoomVisit]); returns false then, and on
     * any server failure.
     */
    suspend fun reportTaskProgressOnServer(kind: String, minutes: Int): Boolean {
        if (!hasApi) return false
        val userId = currentUserId() ?: return false
        return remote.reportTaskProgress(userId, kind, minutes)?.ok == true
    }

    /**
     * Adds a Trends post. Local-only when disconnected. When
     * connected the server post is created first and the local post
     * takes the server id (so a later like targets the real post).
     */
    suspend fun addPostOnServer(text: String): Boolean {
        if (text.isBlank()) return false
        val current = _family.value ?: return false
        if (!hasApi) return addPost(current.myName, text)
        val userId = currentUserId() ?: return false
        val postId = remote.postTrend(userId, text) ?: return false
        return addPost(current.myName, text, postId)
    }

    /**
     * Toggles a like on a Trends post. Local-only when disconnected.
     * When connected the server toggle runs first and the local
     * like is only flipped to match the server's `liked` answer.
     */
    suspend fun toggleLikeOnServer(postId: String): Boolean {
        val current = _family.value ?: return false
        val post = current.posts.firstOrNull { it.id == postId } ?: return false
        if (!hasApi) {
            toggleLike(postId)
            return true
        }
        val userId = currentUserId() ?: return false
        val liked = remote.likeTrend(userId, postId) ?: return false
        if (liked != post.likedByYou) toggleLike(postId)
        return true
    }

    /** `GET /api/family/weekly` — raw response for the weekly screen (no UI yet). */
    suspend fun weeklyFromServer(familyId: String): FamilyWeeklyResponse? = remote.weekly(familyId)

    /** `GET /api/family/monthly-ranking` — raw response (no UI yet: the native monthly screen ranks families, the endpoint ranks members of one family). */
    suspend fun monthlyRankingFromServer(familyId: String, kind: String): FamilyMonthlyRankingResponse? =
        remote.monthlyRanking(familyId, kind)

    /** `GET /api/family/lucky-draw-records` — raw response (no UI yet: no draw-records card exists). */
    suspend fun drawRecordsFromServer(familyId: String): FamilyLuckyDrawRecordsResponse? =
        remote.drawRecords(familyId)

    /** `POST /api/family/notice` — no UI yet (no edit-notice screen exists). */
    suspend fun updateNoticeOnServer(notice: String): Boolean {
        if (!hasApi) return false
        val userId = currentUserId() ?: return false
        return remote.updateNotice(userId, notice)
    }

    /** `POST /api/family/update` (rename / re-tag) — no UI yet (no rename screen exists). */
    suspend fun renameOnServer(name: String?, tag: String?): Boolean {
        if (!hasApi) return false
        val userId = currentUserId() ?: return false
        val response = remote.updateNameTag(userId, name, tag) ?: return false
        if (!response.ok) return false
        update { it.copy(name = response.name.ifBlank { it.name }, tag = response.tag.ifBlank { it.tag }) }
        return true
    }

    /**
     * Rename / re-tag (Batch 2): server when connected, local rename
     * otherwise — the name/tag apply immediately either way, so the
     * rename screen always works.
     */
    suspend fun renameFamily(name: String, tag: String): Boolean {
        if (hasApi && renameOnServer(name, tag)) return true
        if (family.value == null) return false
        update { it.copy(name = name.ifBlank { it.name }, tag = tag) }
        return true
    }
}
