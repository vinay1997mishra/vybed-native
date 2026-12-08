package com.vybed.app.ui.family

import android.content.Context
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
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * Family — Phase 4, Page 2 of 4 (LOCAL ONLY, no backend, no network).
 *
 * All family state lives in the shared local prefs file "vybed_local"
 * (same file [AppState] uses), key [KEY_FAMILY_JSON], as one JSON
 * document. The user is Owner of a family they create, Member of a
 * family they join. Placeholder families (Top families / Join list)
 * are local seed data — joining one makes it your family, saved
 * locally, with its seeded members, posts and room.
 *
 * Roles: Owner > Manager > Admin > Member. Manager/Admin caps scale
 * with family level (PLAN §5 / family rules): Lv.1 = 0 Manager / 1
 * Admin, Lv.2 = 1/3, Lv.5 = 2/5, Lv.10 = 3/10, Lv.15 = 3/12,
 * Lv.20 = 4/14, Lv.30 = 5/18, Lv.40 = 5/21, Lv.50 = 10/30.
 * Levels run 1–50; EXP to next level = level * 1000.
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
)

@Serializable
data class Family(
    val id: String,
    val name: String,
    val tag: String = "",
    val motto: String = "",
    val level: Int = 1,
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
) {
    val memberCount: Int get() = members.size
    val myRole: FamilyRole get() = members.firstOrNull { it.isYou }?.role ?: FamilyRole.MEMBER
    val myName: String get() = members.firstOrNull { it.isYou }?.name ?: "You"
}

/** EXP needed to go from [level] to the next level (levels 1–50). */
fun expForNextLevel(level: Int): Long = (level.coerceIn(1, 50) * 1000).toLong()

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

/** Lucky-wheel prize pool, scaled by family level. */
fun wheelPrizesForLevel(level: Int): List<Long> = when {
    level >= 30 -> listOf(1_000L, 2_000L, 5_000L, 10_000L, 20_000L)
    level >= 10 -> listOf(500L, 1_000L, 2_000L, 5_000L, 10_000L)
    else -> listOf(100L, 200L, 500L, 1_000L, 2_000L)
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

/** Default local tasks — progress moves only through real local actions. */
fun defaultFamilyTasks(): List<FamilyTask> = listOf(
    FamilyTask(id = "checkin", title = "Daily check-in", target = 1, rewardCoins = 100L),
    FamilyTask(id = "wheel", title = "Spin the lucky wheel", target = 1, rewardCoins = 50L),
    FamilyTask(id = "post", title = "Post in Trends", target = 1, rewardCoins = 50L),
    FamilyTask(id = "room", title = "Visit the family room", target = 1, rewardCoins = 100L),
)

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

/**
 * Local family store — one JSON document in "vybed_local".
 * Every mutation saves immediately and updates the flow.
 */
class FamilyStore(context: Context) {
    companion object {
        private const val KEY_FAMILY_JSON = "family_state_v1"
        private const val WHEEL_SPINS_PER_DAY = 3
    }

    private val prefs = context.applicationContext
        .getSharedPreferences(AppState.PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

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
        val joined = template.copy(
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
     */
    fun addExp(amount: Long): Int {
        var newLevel = 1
        update { family ->
            var level = family.level
            var exp = family.exp + amount
            val gainedLevels = mutableListOf<Int>()
            while (level < 50 && exp >= expForNextLevel(level)) {
                exp -= expForNextLevel(level)
                level += 1
                gainedLevels += level
            }
            newLevel = level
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
            family.copy(level = level, exp = exp, vaultBalance = vault, vaultHistory = history)
        }
        return newLevel
    }

    /** Daily check-in — once per day. Returns false when already done today. */
    fun checkIn(): Boolean {
        val today = todayString()
        val current = _family.value ?: return false
        if (current.lastCheckInDate == today) return false
        update { family ->
            family.copy(
                lastCheckInDate = today,
                walletBalance = family.walletBalance + 100L,
                tasks = bumpTask(family.tasks, "checkin"),
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Daily check-in reward", amount = 100L, time = nowTimeString(),
                ),
            )
        }
        addExp(50L)
        return true
    }

    /** Lucky wheel — up to 3 spins per day. Returns the prize, or null when out of spins. */
    fun spinWheel(): Long? {
        val today = todayString()
        val current = _family.value ?: return null
        val usedToday = if (current.wheelSpinsDate == today) current.wheelSpinsUsed else 0
        if (usedToday >= WHEEL_SPINS_PER_DAY) return null
        val prize = wheelPrizesForLevel(current.level).random(Random(System.currentTimeMillis()))
        update { family ->
            family.copy(
                wheelSpinsDate = today,
                wheelSpinsUsed = usedToday + 1,
                walletBalance = family.walletBalance + prize,
                lastWheelPrize = "+$prize coins",
                tasks = bumpTask(family.tasks, "wheel"),
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Lucky wheel win", amount = prize, time = nowTimeString(),
                ),
            )
        }
        addExp(20L)
        return prize
    }

    fun spinsLeftToday(): Int {
        val current = _family.value ?: return 0
        val used = if (current.wheelSpinsDate == todayString()) current.wheelSpinsUsed else 0
        return (WHEEL_SPINS_PER_DAY - used).coerceAtLeast(0)
    }

    fun checkedInToday(): Boolean {
        val current = _family.value ?: return false
        return current.lastCheckInDate == todayString()
    }

    /** Claims a finished task's reward. Returns false when not done / already claimed. */
    fun claimTask(taskId: String): Boolean {
        val current = _family.value ?: return false
        val task = current.tasks.firstOrNull { it.id == taskId } ?: return false
        if (!task.done || task.claimed) return false
        update { family ->
            family.copy(
                walletBalance = family.walletBalance + task.rewardCoins,
                tasks = family.tasks.map {
                    if (it.id == taskId) it.copy(claimed = true) else it
                },
                transfers = family.transfers + WalletTransfer(
                    id = newId(), label = "Task reward: ${task.title}", amount = task.rewardCoins, time = nowTimeString(),
                ),
            )
        }
        return true
    }

    /** Records a room visit (marks the "Visit the family room" task). */
    fun recordRoomVisit() {
        update { family -> family.copy(tasks = bumpTask(family.tasks, "room")) }
    }

    /** Adds a Trends post. Returns false when the text is blank. */
    fun addPost(author: String, text: String): Boolean {
        if (text.isBlank()) return false
        update { family ->
            family.copy(
                posts = listOf(
                    FamilyPost(id = newId(), author = author, text = text.trim(), time = "Just now"),
                ) + family.posts,
                tasks = bumpTask(family.tasks, "post"),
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
        tasks.map { task ->
            if (task.id == taskId && task.progress < task.target) {
                task.copy(progress = task.progress + 1)
            } else {
                task
            }
        }
}
