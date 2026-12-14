package com.vybed.app.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Games models (Phase 9, group §2.7).
 *
 * Every shape was recovered from the Worker route handlers
 * (`apps/worker/src/index.js`) + the Dart call sites
 * (`lib/infra/backend_api.dart`, `lib/screens/fruit_party_screen.dart`,
 * `lib/screens/greedy_girl_screen.dart`, `lib/screens/ludo_screen.dart`,
 * `lib/screens/game_room_screen.dart`, `lib/screens/room_screen.dart`
 * lucky-game / lucky-pouch / lucky-number panels, `lib/h5/h5_page.dart`
 * game bridge). Same defensive rules as [Models.kt]: every field has a
 * default, unknown keys are ignored, numbers may arrive as JSON numbers
 * OR numeric strings, booleans as booleans OR 0/1.
 *
 * ## What is NOT here (verified, not missing)
 * - **Girls Party has no endpoints of its own.** It IS Fruit Party:
 *   the `girls-party.html` H5 page and the game bridge call the
 *   `/api/games/fruit-party/` routes (`girls ? fruitParty... :
 *   greedyGirl...` in `h5_page.dart`); the native screens do the same.
 *   The fruit models below are the Girls Party contract.
 * - **Rocket launch has no endpoint.** A launch is a server-side
 *   gift event (the `rocket_launches` table + medal grants); the app
 *   only ever reads/claims the reward — `roomRocketRewardStatus` /
 *   `claimRoomRocketReward`, already ported in §2.3 (`ModelsRooms.kt`).
 * - **Lucky Number single draw has no idempotency.** The Worker reads
 *   no `request_id` / `idempotency_key` on `POST .../lucky-number`, so
 *   a retry draws a SECOND number and cuts the price again (Dart
 *   parity — Dart sends no key either). Same for Lucky Game `start`
 *   (coins are cut at start with no dedup key on the route).
 * - **Bet `request_id` IS the dedup key.** Fruit/Greedy bets and the
 *   lucky-pouch create do not take an `idempotency_key` field — the
 *   Worker dedups on `request_id` (`fruit-party:<user>:<request_id>`,
 *   `(owner_user_id, request_id)` for pouches). The native methods
 *   default it to a fresh [ApiClient.newIdempotencyKey] (same
 *   `<millis>-<rand>-<rand>` format, and it passes the Worker's
 *   `/^[a-zA-Z0-9_-]{16,96}$/` bet rule); a retry of the same attempt
 *   MUST reuse the same key, or the retry places a second bet / a
 *   second pouch.
 */

// ---------------------------------------------------------------------------
// Shared game shapes
// ---------------------------------------------------------------------------

/**
 * One bettable choice: a fruit (`fruit-party`) or a food
 * (`greedy-girl`). Worker constants: 8 fruits (lemon/raspberry/kiwi/
 * plum ×5, banana ×10, strawberry ×15, watermelon ×25, cherry ×45),
 * 8 foods (tomato/broccoli/cucumber/carrot ×5, hotdog ×10, corn ×15,
 * lettuce ×25, skewer ×45 — the H5 bridge lists the same 8 food keys).
 * The `config` object of each round response carries the full list,
 * so the client never hard-codes it.
 */
@Serializable
data class GameChoice(
    @SerialName("key")
    val key: String = "",
    @SerialName("emoji")
    val emoji: String? = null,
    @SerialName("label")
    val label: String? = null,
    @SerialName("multiplier")
    @Serializable(with = FlexibleIntSerializer::class)
    val multiplier: Int = 0,
)

/** One top-winner row of a settled round (`top_winners_json`). */
@Serializable
data class GameTopWinner(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("winning_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val winningCoins: Long = 0L,
)

/** One payout of a round settled by a `/round` read (`payouts`). */
@Serializable
data class GameSettledPayout(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0L,
)

/**
 * One round settled by a `/round` read, so the caller can broadcast
 * it live. Only one of [fruitKey] / [foodKey] is set, per game.
 */
@Serializable
data class GameSettledRound(
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("fruit_key")
    val fruitKey: String? = null,
    @SerialName("food_key")
    val foodKey: String? = null,
    @SerialName("top_winners")
    val topWinners: List<GameTopWinner> = emptyList(),
    @SerialName("payouts")
    val payouts: List<GameSettledPayout> = emptyList(),
)

/**
 * The live round, identical for Fruit Party and Greedy Girl (the two
 * handlers build the same object). Timing: betting 25 s (fruit) /
 * 30 s (greedy) + 5 s result spin + 5 s popup = 35 s / 40 s cycle;
 * during the result the betting timer stays frozen at 0
 * (`remaining_ms` 0, `result_spin_remaining_ms` 5→0, then 0 in the
 * popup gap). Round numbering restarts at Round 1 at midnight.
 */
@Serializable
data class GameRound(
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("round_start")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundStart: Long = 0L,
    @SerialName("round_end")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundEnd: Long = 0L,
    @SerialName("cycle_end")
    @Serializable(with = FlexibleLongSerializer::class)
    val cycleEnd: Long = 0L,
    @SerialName("remaining_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val remainingMs: Long = 0L,
    @SerialName("result_spin_remaining_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val resultSpinRemainingMs: Long = 0L,
    @SerialName("result_remaining_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val resultRemainingMs: Long = 0L,
    @SerialName("result_spin_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val resultSpinMs: Long = 0L,
    @SerialName("popup_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val popupMs: Long = 0L,
    /** `"betting"` or `"result_spin"`. */
    @SerialName("phase")
    val phase: String = "",
    @SerialName("round_duration_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundDurationMs: Long = 0L,
    @SerialName("round_cycle_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundCycleMs: Long = 0L,
    @SerialName("betting_open")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val bettingOpen: Boolean = false,
    @SerialName("total_bet")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalBet: Long = 0L,
    @SerialName("active_players")
    @Serializable(with = FlexibleIntSerializer::class)
    val activePlayers: Int = 0,
)

// ---------------------------------------------------------------------------
// Fruit Party (= Girls Party)
// ---------------------------------------------------------------------------

/**
 * `GET /api/games/fruit-party/round` config. Bet amounts are fixed:
 * 5,000 / 25,000 / 100,000 / 500,000 / 2,000,000 / 10,000,000 /
 * 20,000,000 — the Worker rejects any other amount (`invalid_bet`).
 * A "lucky 11" window (2 h) holds 3–4 lucky rounds; a lucky round
 * pays 4 bonus fruits at once instead of one weighted winner.
 */
@Serializable
data class FruitPartyConfig(
    @SerialName("bet_amounts")
    val betAmounts: List<Long> = emptyList(),
    @SerialName("lucky_window_ms")
    @Serializable(with = FlexibleLongSerializer::class)
    val luckyWindowMs: Long = 0L,
    @SerialName("lucky_rounds_min")
    @Serializable(with = FlexibleIntSerializer::class)
    val luckyRoundsMin: Int = 0,
    @SerialName("lucky_rounds_max")
    @Serializable(with = FlexibleIntSerializer::class)
    val luckyRoundsMax: Int = 0,
    @SerialName("lucky_fruit_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val luckyFruitCount: Int = 0,
    @SerialName("fruits")
    val fruits: List<GameChoice> = emptyList(),
)

/** `GET /api/games/fruit-party/round` response. */
@Serializable
data class FruitPartyRoundResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("settled")
    val settled: List<GameSettledRound> = emptyList(),
    @SerialName("round")
    val round: GameRound = GameRound(),
    @SerialName("config")
    val config: FruitPartyConfig = FruitPartyConfig(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `GET /api/games/fruit-party/my-bets` response. `my_bets` maps every
 * fruit key to the caller's total bet on it this round (0 when none);
 * `today_winnings` sums today's `fruit_party_win` ledger rows.
 */
@Serializable
data class FruitPartyMyBetsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("my_bets")
    val myBets: Map<String, @Serializable(with = FlexibleLongSerializer::class) Long> = emptyMap(),
    @SerialName("today_winnings")
    @Serializable(with = FlexibleLongSerializer::class)
    val todayWinnings: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** One row of `GET /api/games/fruit-party/history` (last 7 results). */
@Serializable
data class FruitPartyHistoryRow(
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("fruit")
    val fruit: GameChoice? = null,
    /** `"weighted_random"` or `"lucky_11_silver"` / `"lucky_11_gold"`. */
    @SerialName("mode")
    val mode: String = "",
    @SerialName("lucky11")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val lucky11: Boolean = false,
    /** `"silver"` / `"gold"` on a lucky round, else null. */
    @SerialName("lucky_type")
    val luckyType: String? = null,
    @SerialName("bonus_fruits")
    val bonusFruits: List<GameChoice> = emptyList(),
    @SerialName("total_bet")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalBet: Long = 0L,
    @SerialName("total_payout")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalPayout: Long = 0L,
    @SerialName("active_players")
    @Serializable(with = FlexibleIntSerializer::class)
    val activePlayers: Int = 0,
    @SerialName("top_winners")
    val topWinners: List<GameTopWinner> = emptyList(),
    @SerialName("settled_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val settledAt: Long = 0L,
)

/** `GET /api/games/fruit-party/history` response. */
@Serializable
data class FruitPartyHistoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("history")
    val history: List<FruitPartyHistoryRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/games/fruit-party/bet` request. Verified (Dart + Worker). */
@Serializable
data class FruitPartyBetRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("fruit_key")
    val fruitKey: String,
    @SerialName("amount")
    val amount: Long,
    /**
     * The Worker's dedup key (`fruit-party:<user>:<request_id>`) — a
     * retry with the SAME key returns the accepted bet even after the
     * round closed; a fresh key places a second bet. Defaults to a
     * fresh [ApiClient.newIdempotencyKey]; callers retrying one attempt
     * must pass the same key back. Must match
     * `/^[a-zA-Z0-9_-]{16,96}$/` or the Worker answers `invalid_bet`.
     */
    @SerialName("request_id")
    val requestId: String,
)

/**
 * `POST /api/games/fruit-party/bet` response. Success (201) IS the
 * full bet state at the top level (`round`, `config`,
 * `wallet_balance`, `today_winnings`, `my_bets`, `history`); a
 * duplicate retry returns the same shape. Errors (`invalid_bet` 400,
 * `betting_locked` / `insufficient_coins` 409) carry the same state
 * nested under [state] — the Dart screen applies it the same way.
 * A bet also earns Family EXP (100 coins bet = 1 EXP) and counts
 * toward the Wishing Well game-consumption task, server-side.
 */
@Serializable
data class FruitPartyBetResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("round")
    val round: GameRound = GameRound(),
    @SerialName("config")
    val config: FruitPartyConfig = FruitPartyConfig(),
    @SerialName("wallet_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletBalance: Long = 0L,
    @SerialName("today_winnings")
    @Serializable(with = FlexibleLongSerializer::class)
    val todayWinnings: Long = 0L,
    @SerialName("my_bets")
    val myBets: Map<String, @Serializable(with = FlexibleLongSerializer::class) Long> = emptyMap(),
    @SerialName("history")
    val history: List<FruitPartyHistoryRow> = emptyList(),
    /** The full state again, on error responses only. */
    @SerialName("state")
    val state: FruitPartyBetResponse? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Greedy Girl
// ---------------------------------------------------------------------------

/** `GET /api/games/greedy-girl/round` config. Bet amounts are fixed: 100 / 1,000 / 10,000 / 50,000 / 100,000 / 200,000 / 500,000 / 1,000,000 / 5,000,000. */
@Serializable
data class GreedyGirlConfig(
    @SerialName("bet_amounts")
    val betAmounts: List<Long> = emptyList(),
    @SerialName("foods")
    val foods: List<GameChoice> = emptyList(),
)

/** `GET /api/games/greedy-girl/round` response. */
@Serializable
data class GreedyGirlRoundResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("settled")
    val settled: List<GameSettledRound> = emptyList(),
    @SerialName("round")
    val round: GameRound = GameRound(),
    @SerialName("config")
    val config: GreedyGirlConfig = GreedyGirlConfig(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `GET /api/games/greedy-girl/my-bets` response. `my_bets` maps every
 * food key to the caller's total bet on it this round;
 * `today_winnings` sums today's `greedy_girl_win` ledger rows.
 */
@Serializable
data class GreedyGirlMyBetsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("my_bets")
    val myBets: Map<String, @Serializable(with = FlexibleLongSerializer::class) Long> = emptyMap(),
    @SerialName("today_winnings")
    @Serializable(with = FlexibleLongSerializer::class)
    val todayWinnings: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/**
 * One row of `GET /api/games/greedy-girl/history` (last 7 results).
 * Unlike Fruit Party there is no lucky mode here — no `mode`,
 * `lucky11` or `bonus_fruits`, just the winning food.
 */
@Serializable
data class GreedyGirlHistoryRow(
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("food")
    val food: GameChoice? = null,
    @SerialName("total_bet")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalBet: Long = 0L,
    @SerialName("total_payout")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalPayout: Long = 0L,
    @SerialName("active_players")
    @Serializable(with = FlexibleIntSerializer::class)
    val activePlayers: Int = 0,
    @SerialName("top_winners")
    val topWinners: List<GameTopWinner> = emptyList(),
    @SerialName("settled_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val settledAt: Long = 0L,
)

/** `GET /api/games/greedy-girl/history` response. */
@Serializable
data class GreedyGirlHistoryResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("history")
    val history: List<GreedyGirlHistoryRow> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/games/greedy-girl/bet` request. Verified (Dart + Worker). */
@Serializable
data class GreedyGirlBetRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("food_key")
    val foodKey: String,
    @SerialName("amount")
    val amount: Long,
    /**
     * Same dedup rule as [FruitPartyBetRequest.requestId] (Worker key
     * `greedy-girl:<user>:<request_id>`).
     */
    @SerialName("request_id")
    val requestId: String,
    /**
     * Dart always sends `true`: the success reply is then the COMPACT
     * shape (`wallet_balance` + `accepted_bet`) instead of the full
     * state — older APKs keep the full shape by omitting it. This
     * field is REQUIRED (no default) on purpose: [VybeDJson] omits
     * default-valued fields, and omitting it here would silently
     * change the response shape. Callers always pass `true`.
     */
    @SerialName("compact_response")
    val compactResponse: Boolean,
)

/** The accepted bet inside a compact Greedy Girl bet response. */
@Serializable
data class GreedyGirlAcceptedBet(
    @SerialName("round_id")
    @Serializable(with = FlexibleLongSerializer::class)
    val roundId: Long = 0L,
    @SerialName("food_key")
    val foodKey: String = "",
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0L,
)

/**
 * The full Greedy Girl bet state — the shape the `state` field of an
 * error response carries (and the non-compact success shape).
 */
@Serializable
data class GreedyGirlBetState(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("round")
    val round: GameRound = GameRound(),
    @SerialName("config")
    val config: GreedyGirlConfig = GreedyGirlConfig(),
    @SerialName("wallet_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletBalance: Long = 0L,
    @SerialName("today_winnings")
    @Serializable(with = FlexibleLongSerializer::class)
    val todayWinnings: Long = 0L,
    @SerialName("my_bets")
    val myBets: Map<String, @Serializable(with = FlexibleLongSerializer::class) Long> = emptyMap(),
    @SerialName("history")
    val history: List<GreedyGirlHistoryRow> = emptyList(),
)

/**
 * `POST /api/games/greedy-girl/bet` response (Dart sends
 * `compact_response: true`). Success (201) is compact:
 * `wallet_balance` + `accepted_bet`; a duplicate retry returns the
 * same compact shape. Errors (`invalid_bet` 400, `betting_locked` /
 * `insufficient_coins` 409) carry the full state under [state].
 */
@Serializable
data class GreedyGirlBetResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("server_time")
    @Serializable(with = FlexibleLongSerializer::class)
    val serverTime: Long = 0L,
    @SerialName("wallet_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val walletBalance: Long = 0L,
    @SerialName("accepted_bet")
    val acceptedBet: GreedyGirlAcceptedBet? = null,
    /** The full state, on error responses only. */
    @SerialName("state")
    val state: GreedyGirlBetState? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Ludo (server state machine)
// ---------------------------------------------------------------------------

/**
 * Token progress per colour: 4 tokens each, -1 = at home, 0–51 on the
 * shared track, 52–57 in the home stretch, 57 = finished. The Worker
 * stores the whole state as one `state_json` row (`ludo_room_sessions`).
 */
@Serializable
data class LudoTokens(
    @SerialName("red")
    val red: List<@Serializable(with = FlexibleIntSerializer::class) Int> = listOf(-1, -1, -1, -1),
    @SerialName("green")
    val green: List<@Serializable(with = FlexibleIntSerializer::class) Int> = listOf(-1, -1, -1, -1),
    @SerialName("yellow")
    val yellow: List<@Serializable(with = FlexibleIntSerializer::class) Int> = listOf(-1, -1, -1, -1),
    @SerialName("blue")
    val blue: List<@Serializable(with = FlexibleIntSerializer::class) Int> = listOf(-1, -1, -1, -1),
)

/** One Ludo player row (`ludo_room_players` + user row). */
@Serializable
data class LudoPlayer(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("color")
    val color: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("joined_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val joinedAt: Long = 0L,
    /** The room seat the player sits on, if any (voice or game room). */
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int? = null,
    @SerialName("mic_muted")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val micMuted: Boolean = false,
)

/** `POST /api/rooms/:id/ludo/move` request. Verified (Dart + Worker). */
@Serializable
data class LudoMoveRequest(
    @SerialName("token_index")
    val tokenIndex: Int,
)

/**
 * Ludo state — the response of GET state, roll, move and reset, and
 * the nested `state` of their 409 errors (`not_your_turn`,
 * `roll_dice_first`, `token_cannot_move`). `leave` returns only
 * `{ok: true}` (same model, everything else default).
 *
 * Quirks (Worker): the GET also JOINS the table — the first joiner
 * sets the mode (`?player_count=2|4`, `?color_pair=red-yellow|
 * blue-green`; later joiners cannot change it). A 3rd player on a
 * 2-player table gets no colour (`player_color` null, `spectator`
 * true, `ludo_table_full` on roll). `reset` is room-owner only
 * (`room_owner_required`) and keeps the table's mode. Captures send
 * the victim's token home (-1) unless the landing square is safe;
 * rolling a 6 keeps the turn. The state carries an optimistic-lock
 * `version` — a stale read (lower version) is ignored by the Dart
 * screen. A Ludo `room_id` is a voice-room id OR a game-room id.
 */
@Serializable
data class LudoStateResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("room_id")
    val roomId: String = "",
    /** The caller's colour, null when spectating / table full. */
    @SerialName("player_color")
    val playerColor: String? = null,
    @SerialName("spectator")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val spectator: Boolean = false,
    @SerialName("players")
    val players: List<LudoPlayer> = emptyList(),
    @SerialName("version")
    @Serializable(with = FlexibleLongSerializer::class)
    val version: Long = 0L,
    @SerialName("updated_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val updatedAt: Long = 0L,
    @SerialName("player_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val playerCount: Int = 4,
    /** `"red-yellow"` / `"blue-green"` on a 2-player table, else null. */
    @SerialName("color_pair")
    val colorPair: String? = null,
    @SerialName("current_player")
    val currentPlayer: String = "",
    /** The last die roll (1–6), null before a roll / after a move. */
    @SerialName("rolled")
    @Serializable(with = FlexibleIntSerializer::class)
    val rolled: Int? = null,
    /** The winning colour, null while the game runs. */
    @SerialName("winner")
    val winner: String? = null,
    @SerialName("status")
    val status: String = "",
    @SerialName("tokens")
    val tokens: LudoTokens = LudoTokens(),
    @SerialName("movable_indexes")
    val movableIndexes: List<@Serializable(with = FlexibleIntSerializer::class) Int> = emptyList(),
    /** The full state again, on 409 error responses only. */
    @SerialName("state")
    val state: LudoStateResponse? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Lucky Number multiplayer (room game)
// ---------------------------------------------------------------------------

/**
 * One Lucky Game player. `status`: `joined` / `drawn` / `removed`
 * (wallet re-check at start dropped them) / `out` (lost a tie
 * re-draw) / `no_draw` (drew nothing before the deadline).
 */
@Serializable
data class LuckyGamePlayer(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int = 0,
    @SerialName("status")
    val status: String = "",
    @SerialName("drawn_number")
    @Serializable(with = FlexibleIntSerializer::class)
    val drawnNumber: Int? = null,
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String = "",
    @SerialName("joined_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val joinedAt: Long = 0L,
)

/**
 * One Lucky Number multiplayer game (`room_lucky_games`). Prices:
 * Free / 10,000 / 200,000 (2lc) / 300,000 (3lc) / 500,000 (5lc);
 * ranges `1-9` / `10-99` / `100-999`. 10 seats, 60 s to join, Start
 * needs 2+ players, 120 s to draw. Pot split on a win: winner 90%,
 * room owner 5%, company 5% — NOTE the Worker pays the 5% owner
 * share to `creator_user_id`, so when an admin (not the room owner)
 * created the game, the admin gets it. Nobody drawing at all refunds
 * each joined player 90% of the price (company keeps 10%), no winner.
 */
@Serializable
data class LuckyGameState(
    @SerialName("id")
    val id: String = "",
    @SerialName("room_id")
    val roomId: String = "",
    @SerialName("creator_user_id")
    val creatorUserId: String = "",
    @SerialName("price")
    @Serializable(with = FlexibleLongSerializer::class)
    val price: Long = 0L,
    @SerialName("range_min")
    @Serializable(with = FlexibleIntSerializer::class)
    val rangeMin: Int = 0,
    @SerialName("range_max")
    @Serializable(with = FlexibleIntSerializer::class)
    val rangeMax: Int = 0,
    /** `"1-9"` / `"10-99"` / `"100-999"` (derived from min–max). */
    @SerialName("range")
    val range: String = "",
    /** `joining` / `drawing` / `finished` / `cancelled`. */
    @SerialName("status")
    val status: String = "",
    /** Increments on every tie re-draw round. */
    @SerialName("round")
    @Serializable(with = FlexibleIntSerializer::class)
    val round: Int = 0,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("join_deadline_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val joinDeadlineAt: Long = 0L,
    @SerialName("draw_deadline_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val drawDeadlineAt: Long? = null,
    @SerialName("winner_user_id")
    val winnerUserId: String? = null,
    @SerialName("pot")
    @Serializable(with = FlexibleLongSerializer::class)
    val pot: Long = 0L,
    @SerialName("players")
    val players: List<LuckyGamePlayer> = emptyList(),
)

/** `POST /api/rooms/:id/lucky-game` request (owner/admin only). */
@Serializable
data class CreateLuckyGameRequest(
    @SerialName("price")
    val price: Long,
    @SerialName("range")
    val range: String,
)

/** `POST .../lucky-game/:gameId/join` request. Seat 0–9. */
@Serializable
data class JoinLuckyGameRequest(
    @SerialName("seat_index")
    val seatIndex: Int,
)

/**
 * Lucky Game response — create / get / join / start / draw / cancel.
 * `game` is null when no game is active (GET) or after a cancel.
 * `draw` also returns [number] (the caller's own drawn number).
 * Errors: `room_admin_required` (create, non-admin), `lucky_game_active`
 * (a game already runs), `lucky_game_not_joining` / `lucky_game_join_closed`
 * / `seat_taken` / `already_joined` / `lucky_game_full` /
 * `insufficient_coins` (join, 402), `lucky_game_creator_only`,
 * `lucky_game_needs_two` (start — also when the wallet re-check
 * leaves fewer than 2, and then NOBODY pays), `lucky_game_not_drawing`
 * / `lucky_game_not_joined` / `lucky_game_draw_closed` (draw).
 */
@Serializable
data class LuckyGameResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("game")
    val game: LuckyGameState? = null,
    @SerialName("number")
    @Serializable(with = FlexibleIntSerializer::class)
    val number: Int? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Lucky Number single draw (room)
// ---------------------------------------------------------------------------

/** One single-draw event (`room_lucky_numbers`, latest 50 kept). */
@Serializable
data class LuckyNumberEvent(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("number")
    @Serializable(with = FlexibleIntSerializer::class)
    val number: Int = 0,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/**
 * `GET /api/rooms/:id/lucky-number` response. NOTE: the Flutter app
 * never calls this GET — the draw POST returns the same `events`
 * list, so the screen reads it from there. Ported for completeness
 * (same group, same Worker handler).
 */
@Serializable
data class LuckyNumberEventsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("events")
    val events: List<LuckyNumberEvent> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/rooms/:id/lucky-number` request. Verified (Dart + Worker).
 * Both fields are REQUIRED (no defaults) on purpose: [VybeDJson]
 * omits default-valued fields, so defaults here would send `{}` —
 * the Worker would fill the same values (`price ?? 0`, `range ??
 * "10-99"`), but the body would no longer match Dart's exact body.
 * Callers pass the Dart defaults (0 / "10-99") when unset.
 */
@Serializable
data class DrawLuckyNumberRequest(
    @SerialName("price")
    val price: Long,
    @SerialName("range")
    val range: String,
)

/**
 * `POST /api/rooms/:id/lucky-number` response (201). The price is cut
 * BEFORE the draw (Free costs nothing); the draw is one secure random
 * number in range. No idempotency — see the file header.
 */
@Serializable
data class LuckyNumberDrawResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("event")
    val event: LuckyNumberEvent? = null,
    @SerialName("events")
    val events: List<LuckyNumberEvent> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Lucky Pouch (room red pocket)
// ---------------------------------------------------------------------------

/**
 * One open lucky pouch (`room_lucky_pouches`). `claimed` is whether
 * the CALLER already claimed from it (D1 `EXISTS` → 0/1). Slots and
 * totals must be one of the Worker's allowed pairs: 5/20 slots →
 * 100k–10M; 50 → 500k–10M; 100/200 → 1M–10M; 500 → 2M–10M. One open
 * pouch per room at a time; expires after 24 h.
 */
@Serializable
data class LuckyPouch(
    @SerialName("id")
    val id: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("total_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val totalCoins: Long = 0L,
    @SerialName("total_slots")
    @Serializable(with = FlexibleIntSerializer::class)
    val totalSlots: Int = 0,
    @SerialName("remaining_coins")
    @Serializable(with = FlexibleLongSerializer::class)
    val remainingCoins: Long = 0L,
    @SerialName("remaining_slots")
    @Serializable(with = FlexibleIntSerializer::class)
    val remainingSlots: Int = 0,
    @SerialName("expires_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val expiresAt: Long = 0L,
    @SerialName("claimed")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val claimed: Boolean = false,
)

/** `GET /api/rooms/:id/lucky-pouch` response (`pouch` null = none open). */
@Serializable
data class LuckyPouchResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("pouch")
    val pouch: LuckyPouch? = null,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/lucky-pouch` request. Verified (Dart + Worker). */
@Serializable
data class CreateLuckyPouchRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("total_coins")
    val totalCoins: Long,
    @SerialName("slots")
    val slots: Int,
    /**
     * The Worker's dedup key (`(owner_user_id, request_id)` — a retry
     * with the same key returns `{ok, pouch_id, duplicate: true}`).
     * Same rule as [FruitPartyBetRequest.requestId].
     */
    @SerialName("request_id")
    val requestId: String,
)

/**
 * `POST /api/rooms/:id/lucky-pouch` response. Coins are cut at
 * create; `coin_balance` is the creator's balance after the cut.
 * Errors: `invalid_pouch` (400, bad slots/total pair), `pouch_already_active`
 * (409), `insufficient_coins` (409).
 */
@Serializable
data class CreateLuckyPouchResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("pouch_id")
    val pouchId: String? = null,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long? = null,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/rooms/:id/lucky-pouch/claim` request. */
@Serializable
data class ClaimLuckyPouchRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/rooms/:id/lucky-pouch/claim` response. The claim is a
 * random split of the remaining coins (last slot takes the
 * remainder); a re-claim returns the same `amount` with
 * `duplicate: true` — safe to retry. Errors: `no_active_pouch`
 * (404), `pouch_empty` (409), `claim_race_retry` (409, retry).
 */
@Serializable
data class ClaimLuckyPouchResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("amount")
    @Serializable(with = FlexibleLongSerializer::class)
    val amount: Long = 0L,
    @SerialName("coin_balance")
    @Serializable(with = FlexibleLongSerializer::class)
    val coinBalance: Long? = null,
    @SerialName("duplicate")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val duplicate: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Game rooms (standalone tap-game rooms)
// ---------------------------------------------------------------------------

/** One game-room list row (`GET /api/game-rooms`, max 100). */
@Serializable
data class GameRoomSummary(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("owner_name")
    val ownerName: String = "",
    @SerialName("shared_score")
    @Serializable(with = FlexibleLongSerializer::class)
    val sharedScore: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("member_count")
    @Serializable(with = FlexibleIntSerializer::class)
    val memberCount: Int = 0,
)

/** `GET /api/game-rooms?user_id=` response. */
@Serializable
data class GameRoomsResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("rooms")
    val rooms: List<GameRoomSummary> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/game-rooms` request. Verified (Dart + Worker). */
@Serializable
data class CreateGameRoomRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("name")
    val name: String,
)

/** `POST /api/game-rooms` response (201). The creator takes seat 0. */
@Serializable
data class CreateGameRoomResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("room_id")
    val roomId: String? = null,
    @SerialName("error")
    val error: String? = null,
)

/** One game-room row (`GET /api/game-rooms/:id`, no member count). */
@Serializable
data class GameRoomDetail(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("owner_user_id")
    val ownerUserId: String = "",
    @SerialName("owner_name")
    val ownerName: String = "",
    @SerialName("shared_score")
    @Serializable(with = FlexibleLongSerializer::class)
    val sharedScore: Long = 0L,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
)

/** One game-room member (seat order). */
@Serializable
data class GameRoomMember(
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int = 0,
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
    @SerialName("vip_level")
    @Serializable(with = FlexibleIntSerializer::class)
    val vipLevel: Int = 0,
)

/** `GET /api/game-rooms/:id?user_id=` response. */
@Serializable
data class GameRoomResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("room")
    val room: GameRoomDetail? = null,
    @SerialName("members")
    val members: List<GameRoomMember> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/game-rooms/:id/join` + `/tap` + `/leave` request. */
@Serializable
data class GameRoomMemberRequest(
    @SerialName("user_id")
    val userId: String,
)

/**
 * `POST /api/game-rooms/:id/join` response. Max 15 members
 * (`game_room_full` 409); joining twice returns
 * `{ok, already_joined: true}` with no seat.
 */
@Serializable
data class JoinGameRoomResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("seat_index")
    @Serializable(with = FlexibleIntSerializer::class)
    val seatIndex: Int? = null,
    @SerialName("already_joined")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val alreadyJoined: Boolean = false,
    @SerialName("error")
    val error: String? = null,
)

/**
 * `POST /api/game-rooms/:id/tap` response. One tap = +1 shared
 * score; non-members get 403 `join_room_first`.
 */
@Serializable
data class TapGameRoomResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("shared_score")
    @Serializable(with = FlexibleLongSerializer::class)
    val sharedScore: Long = 0L,
    @SerialName("error")
    val error: String? = null,
)

/** One game-room chat message (latest 100, oldest first). */
@Serializable
data class GameRoomMessage(
    @SerialName("id")
    val id: String = "",
    @SerialName("user_id")
    val userId: String = "",
    @SerialName("text")
    val text: String = "",
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("display_name")
    val displayName: String = "",
    @SerialName("avatar_key")
    val avatarKey: String? = null,
)

/** `GET /api/game-rooms/:id/messages?user_id=` response. */
@Serializable
data class GameRoomMessagesResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("messages")
    val messages: List<GameRoomMessage> = emptyList(),
    @SerialName("error")
    val error: String? = null,
)

/** `POST /api/game-rooms/:id/messages` request. Verified (Dart + Worker). */
@Serializable
data class SendGameRoomMessageRequest(
    @SerialName("user_id")
    val userId: String,
    @SerialName("text")
    val text: String,
)

/**
 * `POST /api/game-rooms/:id/messages` response (201). Returns the
 * error body too: `content_blocked` (+ `category`) on a filter hit,
 * `message_required` on empty text. Null = no response reached the
 * app (offline / transport).
 */
@Serializable
data class SendGameRoomMessageResponse(
    @SerialName("ok")
    @Serializable(with = FlexibleBooleanSerializer::class)
    val ok: Boolean = false,
    @SerialName("id")
    val id: String? = null,
    @SerialName("created_at")
    @Serializable(with = FlexibleLongSerializer::class)
    val createdAt: Long = 0L,
    @SerialName("category")
    val category: String? = null,
    @SerialName("error")
    val error: String? = null,
)

// ---------------------------------------------------------------------------
// Aviator (2026-12-13) — crash game, coins, bet from 5,000 (amounts are
// server config in the round response; the client never hard-codes them).
// Responses are passed through to the H5 page as raw JSON (see
// BackendApi.aviatorRound etc.), so only the request shapes live here.
// ---------------------------------------------------------------------------

/** `POST /api/games/aviator/bet` request: `{amount, request_id, auto_cashout}`. */
@Serializable
data class AviatorBetRequest(
    @SerialName("amount")
    val amount: Long,
    /** Dedup key: a retry of the same attempt MUST reuse the same id. */
    @SerialName("request_id")
    val requestId: String,
    /**
     * Auto cash-out multiplier (e.g. 2.0), or null for manual only.
     * Required (no default) so a set value is always sent; null is
     * omitted by [VybeDJson] (`explicitNulls = false`).
     */
    @SerialName("auto_cashout")
    val autoCashout: Double?,
)

/** `POST /api/games/aviator/cashout` request: `{request_id}`. */
@Serializable
data class AviatorCashoutRequest(
    /** The bet's request_id — cashes out exactly that bet. */
    @SerialName("request_id")
    val requestId: String,
)

// ---------------------------------------------------------------------------
// Lucky 777 (2026-12-14) — slot game, coins. Responses are passed
// through to the H5 page as raw JSON (see BackendApi.lucky777State
// etc.), so only the request shape lives here.
// ---------------------------------------------------------------------------

/** `POST /api/games/lucky777/spin` request: `{amount, request_id}`. */
@Serializable
data class Lucky777SpinRequest(
    @SerialName("amount")
    val amount: Long,
    /** Dedup key: a retry of the same attempt MUST reuse the same id. */
    @SerialName("request_id")
    val requestId: String,
)

// ---------------------------------------------------------------------------
// Mega Wheel (2026-12-14) — wheel game, coins from 5,000. Responses
// are passed through to the H5 page as raw JSON (see
// BackendApi.megawheelState etc.), so only the request shape lives here.
// ---------------------------------------------------------------------------

/** `POST /api/games/megawheel/spin` request: `{amount, request_id}`. */
@Serializable
data class MegaWheelSpinRequest(
    @SerialName("amount")
    val amount: Long,
    /** Dedup key: a retry of the same attempt MUST reuse the same id. */
    @SerialName("request_id")
    val requestId: String,
)

// ---------------------------------------------------------------------------
// Dragon Tiger (2026-12-14) — card game, coins from 5,000. Responses
// are passed through to the H5 page as raw JSON (see
// BackendApi.dragontigerState etc.), so only the request shape lives here.
// ---------------------------------------------------------------------------

/** `POST /api/games/dragontiger/deal` request: `{amount, choice, request_id}`. */
@Serializable
data class DragonTigerDealRequest(
    @SerialName("amount")
    val amount: Long,
    /** `dragon` / `tiger` / `tie`. */
    @SerialName("choice")
    val choice: String,
    /** Dedup key: a retry of the same attempt MUST reuse the same id. */
    @SerialName("request_id")
    val requestId: String,
)
