package com.vybed.app.ui.me

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Local-only store for the Me tab (Phase 4, page 4 of 4).
 *
 * Everything here lives in SharedPreferences "vybed_local" on this phone
 * only — no backend, no network, no money movement. Lists are stored as
 * JSON arrays; single values as plain prefs keys.
 *
 * Covers: VIP daily-reward claim date, ID level + EXP + claimed level
 * rewards, invite code + withdraw requests, feedback submissions, CP
 * partner + memories, and the reward-records history (seeded with local
 * placeholder records, labelled as local in the UI).
 */
class MeLocalStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        const val PREFS_NAME: String = "vybed_local"

        private const val KEY_VIP_DAILY_DATE = "me_vip_daily_date"
        private const val KEY_ID_EXP = "me_id_exp"
        private const val KEY_ID_CLAIMED = "me_id_claimed_levels"
        private const val KEY_INVITE_CODE = "me_invite_code"
        private const val KEY_WITHDRAWS = "me_withdraw_requests"
        private const val KEY_FEEDBACK = "me_feedback_list"
        private const val KEY_CP_PARTNER = "me_cp_partner"
        private const val KEY_CP_RING = "me_cp_ring_on"
        private const val KEY_CP_MEMORIES = "me_cp_memories"
        private const val KEY_REWARDS = "me_reward_records"
        private const val KEY_REWARDS_SEEDED = "me_reward_records_seeded"
        private const val KEY_VIP_TICKETS = "me_vip_tickets"
        private const val KEY_SAY_HI_DATE = "me_say_hi_date"
        private const val KEY_SAY_HI_USED = "me_say_hi_used"
        private const val KEY_SAY_HI_SENT = "me_say_hi_sent"
        private const val KEY_UNIQUE_IDS = "me_unique_ids"
        private const val KEY_UNIQUE_ID_ACTIVE = "me_unique_id_active"
        private const val KEY_WEEKLY_STREAK = "me_weekly_streak_day"
        private const val KEY_WEEKLY_LAST_CLAIM = "me_weekly_last_claim_day"
        private const val KEY_WELCOME_CLAIMED = "me_welcome_claimed"
        private const val KEY_WELCOME_VIP_UNTIL = "me_welcome_vip_until"

        /** Free Say Hi messages per day (Flutter `VipPolicy.freeSayHiUses`). */
        const val SAY_HI_FREE_PER_DAY: Int = 4

        /** Max words in one Say Hi message (Flutter `freeSayHiMaxWords`). */
        const val SAY_HI_MAX_WORDS: Int = 30

        /** Local ID level placeholder, matching the Me card ("LV.2"). */
        const val DEFAULT_ID_LEVEL: Int = 2

        /** Local EXP inside the current ID level (placeholder). */
        const val DEFAULT_ID_EXP: Int = 350

        /** EXP needed to finish the current ID level (local placeholder). */
        const val ID_EXP_TO_NEXT: Int = 1000

        /**
         * One VIP level's daily-reward coins — the SERVER formula
         * ([VipCatalog.dailyRewardCoinsForLevel]: (level $ value × 0.70) /
         * 30 at $1 = 8,000,000 coins; level $ value = total EXP / 150).
         * 0 below VIP5 (the server minimum) — the claim itself is gated
         * at VIP5 in [VipScreen]; the amount the server would pay is
         * still only settled at connect time.
         */
        fun vipDailyCoins(vipLevel: Int): Long =
            VipCatalog.dailyRewardCoinsForLevel(vipLevel)

        /** Coins for an ID-level reward, local only. */
        fun idLevelRewardCoins(level: Int): Long = 10_000L * level
    }

    // ---- dates ----
    private fun today(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun nowDisplay(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    // ---- VIP daily reward (once per day, persisted) ----
    fun vipDailyClaimedToday(): Boolean =
        prefs.getString(KEY_VIP_DAILY_DATE, null) == today()

    /** Returns true when the claim was recorded (false if already claimed today). */
    fun claimVipDaily(): Boolean {
        if (vipDailyClaimedToday()) return false
        prefs.edit().putString(KEY_VIP_DAILY_DATE, today()).apply()
        return true
    }

    // ---- ID level ----
    fun idLevel(): Int = DEFAULT_ID_LEVEL

    fun idExp(): Int = prefs.getInt(KEY_ID_EXP, DEFAULT_ID_EXP)

    fun idExpToNext(): Int = ID_EXP_TO_NEXT

    fun claimedIdRewardLevels(): Set<Int> =
        prefs.getStringSet(KEY_ID_CLAIMED, emptySet())
            ?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()

    /** Returns true when the level reward was newly claimed. */
    fun claimIdReward(level: Int): Boolean {
        if (level < 1 || level > idLevel()) return false
        val claimed = claimedIdRewardLevels().toMutableSet()
        if (!claimed.add(level)) return false
        prefs.edit().putStringSet(KEY_ID_CLAIMED, claimed.map { it.toString() }.toSet()).apply()
        return true
    }

    // ---- Invite ----
    /**
     * Stable local invite code: 7 digits, first digit 1-9 (same shape as
     * the InviteReferral codes). Derived once from the user id and kept.
     */
    fun inviteCode(userId: String?): String {
        prefs.getString(KEY_INVITE_CODE, null)?.let { return it }
        val seed = abs((userId ?: "vybed-local").hashCode())
        val code = (1_000_000 + (seed % 9_000_000)).toString()
        prefs.edit().putString(KEY_INVITE_CODE, code).apply()
        return code
    }

    fun inviteLink(userId: String?): String =
        "Join me on VybeD: vybed://invite/${inviteCode(userId)}"

    /** Local placeholder counts — no backend, so these stay 0 until real invites land. */
    fun invitedCount(): Int = 0
    fun inviteEarnedCoins(): Long = 0L

    data class WithdrawRequest(val amountDollars: Int, val method: String, val date: String)

    fun withdrawRequests(): List<WithdrawRequest> {
        val out = mutableListOf<WithdrawRequest>()
        val arr = JSONArray(prefs.getString(KEY_WITHDRAWS, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += WithdrawRequest(
                amountDollars = o.optInt("amount"),
                method = o.optString("method"),
                date = o.optString("date"),
            )
        }
        return out
    }

    /** Saved locally as pending — NO money movement, no backend. */
    fun addWithdrawRequest(amountDollars: Int, method: String) {
        val arr = JSONArray(prefs.getString(KEY_WITHDRAWS, "[]"))
        arr.put(
            JSONObject()
                .put("amount", amountDollars)
                .put("method", method)
                .put("date", nowDisplay()),
        )
        prefs.edit().putString(KEY_WITHDRAWS, arr.toString()).apply()
    }

    // ---- Feedback ----
    data class FeedbackItem(val category: String, val text: String, val date: String)

    fun feedbackList(): List<FeedbackItem> {
        val out = mutableListOf<FeedbackItem>()
        val arr = JSONArray(prefs.getString(KEY_FEEDBACK, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += FeedbackItem(
                category = o.optString("category"),
                text = o.optString("text"),
                date = o.optString("date"),
            )
        }
        return out
    }

    fun addFeedback(category: String, text: String) {
        val arr = JSONArray(prefs.getString(KEY_FEEDBACK, "[]"))
        arr.put(
            JSONObject()
                .put("category", category)
                .put("text", text)
                .put("date", nowDisplay()),
        )
        prefs.edit().putString(KEY_FEEDBACK, arr.toString()).apply()
    }

    // ---- CP ----
    fun cpPartner(): String? = prefs.getString(KEY_CP_PARTNER, null)

    fun setCpPartner(name: String?) {
        if (name == null) prefs.edit().remove(KEY_CP_PARTNER).apply()
        else prefs.edit().putString(KEY_CP_PARTNER, name).apply()
    }

    fun cpRingOn(): Boolean = prefs.getBoolean(KEY_CP_RING, false)

    fun setCpRing(on: Boolean) {
        prefs.edit().putBoolean(KEY_CP_RING, on).apply()
    }

    data class CpMemory(val title: String, val note: String, val date: String)

    fun cpMemories(): List<CpMemory> {
        val out = mutableListOf<CpMemory>()
        val arr = JSONArray(prefs.getString(KEY_CP_MEMORIES, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += CpMemory(
                title = o.optString("title"),
                note = o.optString("note"),
                date = o.optString("date"),
            )
        }
        return out
    }

    /**
     * Adds a CP memory locally. The server keeps ONE `text` field per
     * memory, max [CP_MEMORY_MAX_CHARS] chars (ModelsCp.kt) — at
     * connect time the local title + note join into that `text`
     * (`title + "\n" + note`, or the title alone when the note is
     * blank), so the cap is enforced here on the joined length: the
     * note is trimmed to whatever of the 500 chars the title leaves.
     */
    fun addCpMemory(title: String, note: String) {
        val cleanTitle = title.take(CP_MEMORY_MAX_CHARS)
        val remaining = (CP_MEMORY_MAX_CHARS - cleanTitle.length - 1).coerceAtLeast(0)
        val cleanNote = if (note.isBlank()) "" else note.take(remaining)
        val arr = JSONArray(prefs.getString(KEY_CP_MEMORIES, "[]"))
        arr.put(
            JSONObject()
                .put("title", cleanTitle)
                .put("note", cleanNote)
                .put("date", nowDisplay()),
        )
        prefs.edit().putString(KEY_CP_MEMORIES, arr.toString()).apply()
    }

    fun deleteCpMemory(index: Int) {
        val arr = JSONArray(prefs.getString(KEY_CP_MEMORIES, "[]"))
        if (index < 0 || index >= arr.length()) return
        val next = JSONArray()
        for (i in 0 until arr.length()) {
            if (i != index) next.put(arr.get(i))
        }
        prefs.edit().putString(KEY_CP_MEMORIES, next.toString()).apply()
    }

    // ---- VIP support tickets (local only) ----
    data class VipTicket(val subject: String, val message: String, val date: String, val status: String = "Open")

    fun vipTickets(): List<VipTicket> {
        val out = mutableListOf<VipTicket>()
        val arr = JSONArray(prefs.getString(KEY_VIP_TICKETS, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += VipTicket(
                subject = o.optString("subject"),
                message = o.optString("message"),
                date = o.optString("date"),
                status = o.optString("status", "Open"),
            )
        }
        return out
    }

    fun addVipTicket(subject: String, message: String) {
        val arr = JSONArray(prefs.getString(KEY_VIP_TICKETS, "[]"))
        arr.put(
            JSONObject()
                .put("subject", subject)
                .put("message", message)
                .put("date", nowDisplay())
                .put("status", "Open"),
        )
        prefs.edit().putString(KEY_VIP_TICKETS, arr.toString()).apply()
    }

    // ---- Say Hi (VIP5 privilege in the full app: 4 free/day, 30 words) ----
    data class SayHiSent(val to: String, val text: String, val date: String)

    /** Free Say Hi uses spent today (resets at midnight, local). */
    fun sayHiUsedToday(): Int {
        if (prefs.getString(KEY_SAY_HI_DATE, null) != today()) return 0
        return prefs.getInt(KEY_SAY_HI_USED, 0)
    }

    fun sayHiRemainingToday(): Int =
        (SAY_HI_FREE_PER_DAY - sayHiUsedToday()).coerceAtLeast(0)

    /**
     * Sends a Say Hi locally. Returns false when the text is blank,
     * over 30 words, or today's 4 free uses are spent.
     */
    fun sendSayHi(to: String, text: String, wordCount: Int): Boolean {
        if (text.isBlank() || wordCount > SAY_HI_MAX_WORDS) return false
        if (sayHiRemainingToday() <= 0) return false
        val used = sayHiUsedToday() + 1
        prefs.edit()
            .putString(KEY_SAY_HI_DATE, today())
            .putInt(KEY_SAY_HI_USED, used)
            .apply()
        val arr = JSONArray(prefs.getString(KEY_SAY_HI_SENT, "[]"))
        arr.put(
            JSONObject()
                .put("to", to)
                .put("text", text.trim())
                .put("date", nowDisplay()),
        )
        prefs.edit().putString(KEY_SAY_HI_SENT, arr.toString()).apply()
        return true
    }

    fun sayHiSentList(): List<SayHiSent> {
        val out = mutableListOf<SayHiSent>()
        val arr = JSONArray(prefs.getString(KEY_SAY_HI_SENT, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += SayHiSent(
                to = o.optString("to"),
                text = o.optString("text"),
                date = o.optString("date"),
            )
        }
        return out.reversed()
    }

    // ---- Unique ID store (Worker unique_id_store.js seed catalog) ----
    data class OwnedUniqueId(val id: String, val expiresAtMillis: Long) {
        /** True when the ID expired (never for permanent ids, 0). */
        fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
            expiresAtMillis > 0L && nowMillis >= expiresAtMillis
    }

    fun uniqueIdsOwned(): List<OwnedUniqueId> {
        val out = mutableListOf<OwnedUniqueId>()
        val arr = JSONArray(prefs.getString(KEY_UNIQUE_IDS, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isNotEmpty()) {
                out += OwnedUniqueId(id = id, expiresAtMillis = o.optLong("expiresAt"))
            }
        }
        return out
    }

    /**
     * Buys a Unique ID locally (catalog prices are 0 coins).
     * Returns false when already owned and unexpired.
     */
    fun buyUniqueId(id: String, durationDays: Int): Boolean {
        val now = System.currentTimeMillis()
        if (uniqueIdsOwned().any { it.id == id && !it.isExpired(now) }) return false
        val expiresAt = if (durationDays <= 0) 0L else now + durationDays * 24L * 60L * 60L * 1000L
        val arr = JSONArray(prefs.getString(KEY_UNIQUE_IDS, "[]"))
        arr.put(
            JSONObject().put("id", id).put("expiresAt", expiresAt),
        )
        prefs.edit().putString(KEY_UNIQUE_IDS, arr.toString()).apply()
        return true
    }

    fun activeUniqueId(): String? {
        val active = prefs.getString(KEY_UNIQUE_ID_ACTIVE, null) ?: return null
        val owned = uniqueIdsOwned().firstOrNull { it.id == active } ?: return null
        return if (owned.isExpired()) null else active
    }

    /** Sets the active Unique ID (must be owned and unexpired). */
    fun setActiveUniqueId(id: String): Boolean {
        val owned = uniqueIdsOwned().firstOrNull { it.id == id } ?: return false
        if (owned.isExpired()) return false
        prefs.edit().putString(KEY_UNIQUE_ID_ACTIVE, id).apply()
        return true
    }

    // ---- Weekly sign-in (Worker weekly-signin status logic, local) ----
    /** Streak day last claimed (1-7); 0 when never claimed. */
    fun weeklyStreakDay(): Int = prefs.getInt(KEY_WEEKLY_STREAK, 0)

    /** Epoch day (millis / 86400000) of the last weekly claim; -1 when never. */
    fun weeklyLastClaimEpochDay(): Long = prefs.getLong(KEY_WEEKLY_LAST_CLAIM, -1L)

    /**
     * Claims weekly sign-in day [day]. Returns false when already
     * claimed today. The caller credits the reward coins.
     */
    fun claimWeeklySignIn(day: Int, todayEpochDay: Long): Boolean {
        if (weeklyLastClaimEpochDay() == todayEpochDay) return false
        prefs.edit()
            .putInt(KEY_WEEKLY_STREAK, day.coerceIn(1, 7))
            .putLong(KEY_WEEKLY_LAST_CLAIM, todayEpochDay)
            .apply()
        return true
    }

    // ---- Welcome pack (500,000 coins + VIP1 free 15 days, once) ----
    fun welcomePackClaimed(): Boolean = prefs.getBoolean(KEY_WELCOME_CLAIMED, false)

    /** Epoch millis until which the welcome-pack VIP1 lasts; 0 when none. */
    fun welcomeVipUntilMillis(): Long = prefs.getLong(KEY_WELCOME_VIP_UNTIL, 0L)

    /** Records the welcome-pack claim. Returns false when already claimed. */
    fun claimWelcomePack(vipUntilMillis: Long): Boolean {
        if (welcomePackClaimed()) return false
        prefs.edit()
            .putBoolean(KEY_WELCOME_CLAIMED, true)
            .putLong(KEY_WELCOME_VIP_UNTIL, vipUntilMillis)
            .apply()
        return true
    }

    // ---- Reward records ----
    data class RewardRecord(val title: String, val amount: String, val date: String)

    fun rewardRecords(): List<RewardRecord> {
        if (!prefs.getBoolean(KEY_REWARDS_SEEDED, false)) {
            // Local placeholder records, labelled "local" in the UI.
            // Amounts match the settled specs (welcome pack 500,000;
            // weekly sign-in Day 1 1,000,000).
            val seed = JSONArray()
            seed.put(recordJson("Welcome pack", "+500,000 coins"))
            seed.put(recordJson("Weekly sign-in — Day 1", "+1,000,000 coins"))
            seed.put(recordJson("Daily reward", "+2,000 coins"))
            prefs.edit()
                .putString(KEY_REWARDS, seed.toString())
                .putBoolean(KEY_REWARDS_SEEDED, true)
                .apply()
        }
        val out = mutableListOf<RewardRecord>()
        val arr = JSONArray(prefs.getString(KEY_REWARDS, "[]"))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out += RewardRecord(
                title = o.optString("title"),
                amount = o.optString("amount"),
                date = o.optString("date"),
            )
        }
        return out
    }

    private fun recordJson(title: String, amount: String): JSONObject =
        JSONObject().put("title", title).put("amount", amount).put("date", today())

    fun addRewardRecord(title: String, amount: String) {
        val arr = JSONArray(prefs.getString(KEY_REWARDS, "[]"))
        arr.put(recordJson(title, amount).put("date", nowDisplay()))
        prefs.edit().putString(KEY_REWARDS, arr.toString()).apply()
    }
}
