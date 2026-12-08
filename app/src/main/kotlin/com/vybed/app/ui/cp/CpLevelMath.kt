package com.vybed.app.ui.cp

/**
 * CP level / target math — Batch 2, part 1 (pure, unit-tested).
 *
 * Dart reference (read-only): `screens/mine_social_screens.dart`
 * CP rules (`:1930`) + level display (`:1981,2022`):
 * - "Both partners must complete the current level target in both
 *   directions. Lv.1→2 needs 150M sent and 150M received; Lv.2→3
 *   needs 250M each; every next level adds 100M. After level-up both
 *   counters reset to 0."
 * - Flutter reads `next_level_target` from the server (default
 *   150,000,000) and clamps each progress bar 0..1.
 *
 * Only gifts sent directly between the two active CP partners count;
 * gifts from any third user do not increase CP level.
 */

/** CP invitation cost in coins (Flutter `_requestTo`, CP rules). */
const val CP_INVITE_COST_COINS: Long = 20_000_000L

/** Target for Lv.1→2 (Flutter default `next_level_target`). */
const val CP_LEVEL_1_TARGET: Long = 150_000_000L

/** Added to the target on every level after Lv.2→3. */
const val CP_TARGET_STEP: Long = 100_000_000L

/**
 * Coins each partner must send AND receive to go from [level] to
 * [level] + 1: 150M at Lv.1, 250M at Lv.2, then +100M per level.
 */
fun cpTargetForLevel(level: Int): Long {
    val safe = level.coerceAtLeast(1)
    return CP_LEVEL_1_TARGET + (safe - 1) * CP_TARGET_STEP
}

/** Progress 0..1 of [amount] towards [target] (Flutter clamps 0..1). */
fun cpProgress(amount: Long, target: Long): Float {
    if (target <= 0L) return 0f
    return (amount.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

/** True when BOTH directions reached the target (level-up ready). */
fun cpLevelUpReady(levelSending: Long, levelReceiving: Long, target: Long): Boolean =
    levelSending >= target && levelReceiving >= target

/** One CP rule row — Flutter `_showRules` (`mine_social_screens.dart:1930`). */
data class CpRuleSection(val title: String, val body: String)

/** The five CP rules, verbatim from Flutter `_showRules`. */
val cpRulesSections: List<CpRuleSection> = listOf(
    CpRuleSection(
        title = "Become CP",
        body = "Invite a mutual friend. The CP invitation costs 20,000,000 coins.",
    ),
    CpRuleSection(
        title = "Partner-only level progress",
        body = "Only gifts sent directly between the two active CP partners count. " +
            "Gifts from any third user do not increase CP level.",
    ),
    CpRuleSection(
        title = "Sending + receiving required",
        body = "Both partners must complete the current level target in both " +
            "directions. Lv.1→2 needs 150M sent and 150M received; Lv.2→3 " +
            "needs 250M each; every next level adds 100M. After level-up " +
            "both counters reset to 0.",
    ),
    CpRuleSection(
        title = "Ring Cabinet",
        body = "An owned ring can be selected for the active CP relationship.",
    ),
    CpRuleSection(
        title = "Memories",
        body = "Active CP users can save relationship memories inside CP Nest.",
    ),
)
