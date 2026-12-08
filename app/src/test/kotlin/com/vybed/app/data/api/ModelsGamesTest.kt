package com.vybed.app.data.api

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Games models (Phase 9 §2.7) — decode the exact shapes the Worker
 * handlers return, and encode the exact request bodies the Dart
 * client sends. No live server involved.
 */
class ModelsGamesTest {

    @Test
    fun fruitPartyRound_decodeWorkerShape() {
        val json = """{"ok":true,"server_time":1700000000000,"settled":[{"round_id":48123,"fruit_key":"cherry","top_winners":[{"user_id":"u2","display_name":"Ravi","avatar_key":"a/u2.png","winning_coins":450000}],"payouts":[{"user_id":"u2","amount":450000}]}],"round":{"round_id":48124,"round_start":1700000000000,"round_end":1700000025000,"cycle_end":1700000035000,"remaining_ms":18000,"result_spin_remaining_ms":0,"result_remaining_ms":0,"result_spin_ms":5000,"popup_ms":5000,"phase":"betting","round_duration_ms":25000,"round_cycle_ms":35000,"betting_open":true,"total_bet":2500000,"active_players":12},"config":{"bet_amounts":[5000,25000,100000,500000,2000000,10000000,20000000],"lucky_window_ms":7200000,"lucky_rounds_min":3,"lucky_rounds_max":4,"lucky_fruit_count":4,"fruits":[{"key":"lemon","emoji":"🍋","label":"Lemon","multiplier":5},{"key":"cherry","emoji":"🍒","label":"Cherry","multiplier":45}]}}"""
        val decoded = VybeDJson.decodeFromString<FruitPartyRoundResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(1700000000000L, decoded.serverTime)
        assertEquals(1, decoded.settled.size)
        assertEquals(48123L, decoded.settled[0].roundId)
        assertEquals("cherry", decoded.settled[0].fruitKey)
        assertNull(decoded.settled[0].foodKey)
        assertEquals(450000L, decoded.settled[0].topWinners[0].winningCoins)
        assertEquals(450000L, decoded.settled[0].payouts[0].amount)
        assertEquals(48124L, decoded.round.roundId)
        assertEquals("betting", decoded.round.phase)
        assertEquals(18000L, decoded.round.remainingMs)
        assertEquals(0L, decoded.round.resultSpinRemainingMs)
        assertTrue(decoded.round.bettingOpen)
        assertEquals(2500000L, decoded.round.totalBet)
        assertEquals(12, decoded.round.activePlayers)
        assertEquals(listOf(5000L, 25000L, 100000L, 500000L, 2000000L, 10000000L, 20000000L), decoded.config.betAmounts)
        assertEquals(7200000L, decoded.config.luckyWindowMs)
        assertEquals(45, decoded.config.fruits[1].multiplier)
        assertEquals("Cherry", decoded.config.fruits[1].label)
    }

    @Test
    fun fruitPartyMyBets_decodeWorkerShape() {
        val json = """{"ok":true,"server_time":1700000001000,"round_id":"48124","my_bets":{"lemon":"5000","raspberry":0,"kiwi":100000,"plum":0,"banana":0,"strawberry":0,"watermelon":0,"cherry":0},"today_winnings":450000}"""
        val decoded = VybeDJson.decodeFromString<FruitPartyMyBetsResponse>(json)
        assertTrue(decoded.ok)
        // Numeric-string round_id + my_bets values decode via the lenient scalars.
        assertEquals(48124L, decoded.roundId)
        assertEquals(5000L, decoded.myBets["lemon"])
        assertEquals(100000L, decoded.myBets["kiwi"])
        assertEquals(0L, decoded.myBets["raspberry"])
        assertEquals(450000L, decoded.todayWinnings)
    }

    @Test
    fun fruitPartyHistory_decodeWorkerShape() {
        val json = """{"ok":true,"history":[{"round_id":48123,"fruit":{"key":"cherry","emoji":"🍒","label":"Cherry","multiplier":45},"mode":"weighted_random","lucky11":false,"lucky_type":null,"bonus_fruits":[],"total_bet":2500000,"total_payout":450000,"active_players":12,"top_winners":[{"user_id":"u2","display_name":"Ravi","avatar_key":"a/u2.png","winning_coins":450000}],"settled_at":1700000000000},{"round_id":48122,"fruit":{"key":"lemon","emoji":"🍋","label":"Lemon","multiplier":5},"mode":"lucky_11_gold","lucky11":true,"lucky_type":"gold","bonus_fruits":[{"key":"banana","emoji":"🍌","label":"Banana","multiplier":10},{"key":"strawberry","emoji":"🍓","label":"Strawberry","multiplier":15},{"key":"watermelon","emoji":"🍉","label":"Watermelon","multiplier":25},{"key":"cherry","emoji":"🍒","label":"Cherry","multiplier":45}],"total_bet":8000000,"total_payout":12000000,"active_players":20,"top_winners":[],"settled_at":1699999965000}]}"""
        val decoded = VybeDJson.decodeFromString<FruitPartyHistoryResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(2, decoded.history.size)
        assertEquals("cherry", decoded.history[0].fruit?.key)
        assertEquals("weighted_random", decoded.history[0].mode)
        assertFalse(decoded.history[0].lucky11)
        assertNull(decoded.history[0].luckyType)
        assertTrue(decoded.history[0].bonusFruits.isEmpty())
        // Lucky-11 round: 4 bonus fruits pay at once.
        assertTrue(decoded.history[1].lucky11)
        assertEquals("gold", decoded.history[1].luckyType)
        assertEquals("lucky_11_gold", decoded.history[1].mode)
        assertEquals(4, decoded.history[1].bonusFruits.size)
        assertEquals("banana", decoded.history[1].bonusFruits[0].key)
    }

    @Test
    fun fruitPartyBet_decodeWorkerShape() {
        val json = """{"ok":true,"server_time":1700000001000,"round":{"round_id":48124,"round_start":1700000000000,"round_end":1700000025000,"cycle_end":1700000035000,"remaining_ms":18000,"result_spin_remaining_ms":0,"result_remaining_ms":0,"result_spin_ms":5000,"popup_ms":5000,"phase":"betting","round_duration_ms":25000,"round_cycle_ms":35000,"betting_open":true,"total_bet":2505000,"active_players":13},"config":{"bet_amounts":[5000,25000,100000,500000,2000000,10000000,20000000],"lucky_window_ms":7200000,"lucky_rounds_min":3,"lucky_rounds_max":4,"lucky_fruit_count":4,"fruits":[]},"wallet_balance":4750000,"today_winnings":450000,"my_bets":{"lemon":5000},"history":[]}"""
        val decoded = VybeDJson.decodeFromString<FruitPartyBetResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(4750000L, decoded.walletBalance)
        assertEquals(5000L, decoded.myBets["lemon"])
        assertEquals(450000L, decoded.todayWinnings)
        assertNull(decoded.state)

        // Betting closed: 409 carries the full state nested under `state`.
        val locked = VybeDJson.decodeFromString<FruitPartyBetResponse>("""{"ok":false,"error":"betting_locked","state":{"ok":true,"server_time":1700000026000,"round":{"round_id":48124,"phase":"result_spin","remaining_ms":0,"result_spin_remaining_ms":4000,"result_remaining_ms":9000,"betting_open":false},"config":{"bet_amounts":[5000],"fruits":[]},"wallet_balance":4750000,"today_winnings":0,"my_bets":{},"history":[]}}""")
        assertFalse(locked.ok)
        assertEquals("betting_locked", locked.error)
        assertEquals("result_spin", locked.state?.round?.phase)
        assertEquals(4000L, locked.state?.round?.resultSpinRemainingMs)
        assertFalse(locked.state?.round?.bettingOpen ?: true)
    }

    @Test
    fun greedyGirlRound_decodeWorkerShape() {
        val json = """{"ok":true,"server_time":1700000000000,"settled":[{"round_id":771,"food_key":"corn","top_winners":[],"payouts":[]}],"round":{"round_id":772,"round_start":1700000000000,"round_end":1700000030000,"cycle_end":1700000040000,"remaining_ms":22000,"result_spin_remaining_ms":0,"result_remaining_ms":0,"result_spin_ms":5000,"popup_ms":5000,"phase":"betting","round_duration_ms":30000,"round_cycle_ms":40000,"betting_open":true,"total_bet":900000,"active_players":9},"config":{"bet_amounts":[100,1000,10000,50000,100000,200000,500000,1000000,5000000],"foods":[{"key":"tomato","emoji":"🍅","label":"Tomato","multiplier":5},{"key":"corn","emoji":"🌽","label":"Corn","multiplier":15}]}}"""
        val decoded = VybeDJson.decodeFromString<GreedyGirlRoundResponse>(json)
        assertTrue(decoded.ok)
        assertEquals(772L, decoded.round.roundId)
        // Greedy Girl bets 30 s (not 25 s like Fruit Party).
        assertEquals(30000L, decoded.round.roundDurationMs)
        assertEquals(40000L, decoded.round.roundCycleMs)
        assertEquals("corn", decoded.settled[0].foodKey)
        assertNull(decoded.settled[0].fruitKey)
        assertEquals(15, decoded.config.foods[1].multiplier)
    }

    @Test
    fun greedyGirlMyBets_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<GreedyGirlMyBetsResponse>("""{"ok":true,"server_time":1700000001000,"round_id":772,"my_bets":{"tomato":10000,"broccoli":0,"cucumber":0,"carrot":0,"hotdog":0,"corn":50000,"lettuce":0,"skewer":0},"today_winnings":150000}""")
        assertTrue(decoded.ok)
        assertEquals(10000L, decoded.myBets["tomato"])
        assertEquals(50000L, decoded.myBets["corn"])
        assertEquals(150000L, decoded.todayWinnings)
    }

    @Test
    fun greedyGirlHistory_decodeWorkerShape() {
        // Greedy history has NO mode / lucky11 / bonus_fruits — just the food.
        val decoded = VybeDJson.decodeFromString<GreedyGirlHistoryResponse>("""{"ok":true,"history":[{"round_id":771,"food":{"key":"corn","emoji":"🌽","label":"Corn","multiplier":15},"total_bet":900000,"total_payout":750000,"active_players":9,"top_winners":[{"user_id":"u3","display_name":"Asha","avatar_key":"","winning_coins":750000}],"settled_at":1700000000000}]}""")
        assertTrue(decoded.ok)
        assertEquals(1, decoded.history.size)
        assertEquals("corn", decoded.history[0].food?.key)
        assertEquals(15, decoded.history[0].food?.multiplier)
        assertEquals(750000L, decoded.history[0].topWinners[0].winningCoins)
    }

    @Test
    fun greedyGirlBet_decodeWorkerShape() {
        // Dart sends compact_response=true: success is wallet + accepted bet only.
        val decoded = VybeDJson.decodeFromString<GreedyGirlBetResponse>("""{"ok":true,"server_time":1700000001000,"wallet_balance":4900000,"accepted_bet":{"round_id":772,"food_key":"tomato","amount":10000}}""")
        assertTrue(decoded.ok)
        assertEquals(4900000L, decoded.walletBalance)
        assertEquals(772L, decoded.acceptedBet?.roundId)
        assertEquals("tomato", decoded.acceptedBet?.foodKey)
        assertEquals(10000L, decoded.acceptedBet?.amount)
        assertNull(decoded.state)

        // Duplicate retry returns the same compact shape.
        val dup = VybeDJson.decodeFromString<GreedyGirlBetResponse>("""{"ok":true,"server_time":1700000002000,"wallet_balance":4900000,"accepted_bet":{"round_id":772,"food_key":"tomato","amount":10000}}""")
        assertEquals(10000L, dup.acceptedBet?.amount)

        // Insufficient coins: 409 carries the FULL state under `state`.
        val poor = VybeDJson.decodeFromString<GreedyGirlBetResponse>("""{"ok":false,"error":"insufficient_coins","state":{"ok":true,"server_time":1700000001000,"round":{"round_id":772,"phase":"betting","betting_open":true},"config":{"bet_amounts":[100],"foods":[]},"wallet_balance":500,"today_winnings":0,"my_bets":{},"history":[]}}""")
        assertFalse(poor.ok)
        assertEquals("insufficient_coins", poor.error)
        assertEquals(500L, poor.state?.walletBalance)
        assertTrue(poor.state?.round?.bettingOpen ?: false)
    }

    @Test
    fun ludoState_decodeWorkerShape() {
        val json = """{"ok":true,"room_id":"1234567","player_color":"red","spectator":false,"players":[{"user_id":"u1","color":"red","display_name":"Ravi","avatar_key":"a/u1.png","joined_at":1700000000000,"seat_index":0,"mic_muted":0},{"user_id":"u2","color":"yellow","display_name":"Asha","avatar_key":"","joined_at":1700000001000,"seat_index":1,"mic_muted":1}],"version":7,"updated_at":1700000002000,"player_count":4,"color_pair":null,"current_player":"red","rolled":6,"winner":null,"status":"RED rolled 6.","tokens":{"red":[0,-1,-1,-1],"green":[-1,-1,-1,-1],"yellow":[-1,-1,-1,-1],"blue":[-1,-1,-1,-1]},"movable_indexes":[0]}"""
        val decoded = VybeDJson.decodeFromString<LudoStateResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("1234567", decoded.roomId)
        assertEquals("red", decoded.playerColor)
        assertFalse(decoded.spectator)
        assertEquals(2, decoded.players.size)
        assertEquals("yellow", decoded.players[1].color)
        assertEquals(1, decoded.players[1].seatIndex)
        // mic_muted arrives as 0/1 in D1.
        assertFalse(decoded.players[0].micMuted)
        assertTrue(decoded.players[1].micMuted)
        assertEquals(7L, decoded.version)
        assertEquals(4, decoded.playerCount)
        assertNull(decoded.colorPair)
        assertEquals("red", decoded.currentPlayer)
        assertEquals(6, decoded.rolled)
        assertNull(decoded.winner)
        assertEquals("RED rolled 6.", decoded.status)
        assertEquals(listOf(0, -1, -1, -1), decoded.tokens.red)
        assertEquals(listOf(0), decoded.movableIndexes)
    }

    @Test
    fun ludoErrors_decodeWorkerShape() {
        // Not your turn: 409 carries the full state nested under `state`.
        val notYours = VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":false,"error":"not_your_turn","state":{"ok":true,"room_id":"1234567","player_color":"red","spectator":false,"players":[],"version":7,"updated_at":1700000002000,"player_count":4,"current_player":"yellow","rolled":null,"winner":null,"status":"YELLOW starts. Roll the dice.","tokens":{"red":[-1,-1,-1,-1],"green":[-1,-1,-1,-1],"yellow":[-1,-1,-1,-1],"blue":[-1,-1,-1,-1]},"movable_indexes":[]}}""")
        assertFalse(notYours.ok)
        assertEquals("not_your_turn", notYours.error)
        assertEquals("yellow", notYours.state?.currentPlayer)
        assertNull(notYours.state?.rolled)

        // 3rd player on a 2-player table: no colour, spectating.
        val full = VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":true,"room_id":"1234567","player_color":null,"spectator":true,"players":[],"version":3,"updated_at":1700000002000,"player_count":2,"color_pair":"red-yellow","current_player":"red","rolled":null,"winner":null,"status":"RED starts. Roll the dice.","tokens":{"red":[-1,-1,-1,-1],"green":[-1,-1,-1,-1],"yellow":[-1,-1,-1,-1],"blue":[-1,-1,-1,-1]},"movable_indexes":[]}""")
        assertTrue(full.spectator)
        assertNull(full.playerColor)
        assertEquals(2, full.playerCount)
        assertEquals("red-yellow", full.colorPair)

        // Leave returns ok only — everything else defaults.
        val left = VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":true}""")
        assertTrue(left.ok)
        assertEquals("", left.roomId)
        assertTrue(left.players.isEmpty())

        // Reset is owner-only; roll on a full table is its own error.
        assertEquals("room_owner_required", VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":false,"error":"room_owner_required"}""").error)
        assertEquals("ludo_table_full", VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":false,"error":"ludo_table_full"}""").error)
    }

    @Test
    fun luckyGame_decodeWorkerShape() {
        val json = """{"ok":true,"game":{"id":"luckygame-abc123","room_id":"1234567","creator_user_id":"u1","price":200000,"range_min":10,"range_max":99,"range":"10-99","status":"joining","round":1,"created_at":1700000000000,"join_deadline_at":1700000060000,"draw_deadline_at":null,"winner_user_id":null,"pot":0,"players":[{"user_id":"u1","seat_index":0,"status":"joined","drawn_number":null,"display_name":"Ravi","avatar_key":"a/u1.png","joined_at":1700000000000},{"user_id":"u2","seat_index":3,"status":"joined","drawn_number":null,"display_name":"Asha","avatar_key":"","joined_at":1700000001000}]}}"""
        val decoded = VybeDJson.decodeFromString<LuckyGameResponse>(json)
        assertTrue(decoded.ok)
        assertEquals("luckygame-abc123", decoded.game?.id)
        assertEquals(200000L, decoded.game?.price)
        assertEquals("10-99", decoded.game?.range)
        assertEquals("joining", decoded.game?.status)
        assertEquals(1, decoded.game?.round)
        assertNull(decoded.game?.drawDeadlineAt)
        assertEquals(2, decoded.game?.players?.size)
        assertEquals(3, decoded.game?.players?.get(1)?.seatIndex)
        assertNull(decoded.game?.players?.get(1)?.drawnNumber)

        // Finished game: winner + pot (winner 90%, owner 5%, company 5%).
        val done = VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":true,"game":{"id":"luckygame-abc123","room_id":"1234567","creator_user_id":"u1","price":200000,"range_min":10,"range_max":99,"range":"10-99","status":"finished","round":1,"created_at":1700000000000,"join_deadline_at":1700000060000,"draw_deadline_at":1700000180000,"winner_user_id":"u2","pot":400000,"players":[{"user_id":"u1","seat_index":0,"status":"drawn","drawn_number":42,"display_name":"Ravi","avatar_key":"","joined_at":1700000000000},{"user_id":"u2","seat_index":3,"status":"drawn","drawn_number":87,"display_name":"Asha","avatar_key":"","joined_at":1700000001000}]}}""")
        assertEquals("finished", done.game?.status)
        assertEquals("u2", done.game?.winnerUserId)
        assertEquals(400000L, done.game?.pot)
        assertEquals(87, done.game?.players?.get(1)?.drawnNumber)

        // No active game + cancel both return game null.
        assertNull(VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":true,"game":null}""").game)
    }

    @Test
    fun luckyGameDraw_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":true,"number":87,"game":{"id":"luckygame-abc123","room_id":"1234567","creator_user_id":"u1","price":200000,"range_min":10,"range_max":99,"range":"10-99","status":"drawing","round":1,"created_at":1700000000000,"join_deadline_at":1700000060000,"draw_deadline_at":1700000180000,"winner_user_id":null,"pot":0,"players":[{"user_id":"u2","seat_index":3,"status":"drawn","drawn_number":87,"display_name":"Asha","avatar_key":"","joined_at":1700000001000}]}}""")
        assertTrue(decoded.ok)
        assertEquals(87, decoded.number)
        assertEquals("drawing", decoded.game?.status)
        assertEquals("drawn", decoded.game?.players?.get(0)?.status)
    }

    @Test
    fun luckyGameErrors_decodeWorkerShape() {
        assertEquals("lucky_game_active", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"lucky_game_active"}""").error)
        assertEquals("room_admin_required", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"room_admin_required"}""").error)
        assertEquals("seat_taken", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"seat_taken"}""").error)
        assertEquals("already_joined", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"already_joined"}""").error)
        assertEquals("lucky_game_full", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"lucky_game_full"}""").error)
        assertEquals("insufficient_coins", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"insufficient_coins"}""").error)
        assertEquals("lucky_game_needs_two", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"lucky_game_needs_two"}""").error)
        assertEquals("lucky_game_creator_only", VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"lucky_game_creator_only"}""").error)
        // Draw after the 120 s deadline resolves the game and returns it.
        val closed = VybeDJson.decodeFromString<LuckyGameResponse>("""{"ok":false,"error":"lucky_game_draw_closed","game":{"id":"luckygame-abc123","room_id":"1234567","creator_user_id":"u1","price":200000,"range_min":10,"range_max":99,"range":"10-99","status":"finished","round":1,"created_at":1700000000000,"join_deadline_at":1700000060000,"draw_deadline_at":1700000180000,"winner_user_id":"u1","pot":400000,"players":[]}}""")
        assertEquals("lucky_game_draw_closed", closed.error)
        assertEquals("finished", closed.game?.status)
    }

    @Test
    fun luckyNumber_decodeWorkerShape() {
        val decoded = VybeDJson.decodeFromString<LuckyNumberDrawResponse>("""{"ok":true,"event":{"id":"lucky-xyz","user_id":"u1","display_name":"Ravi","number":42,"created_at":1700000000000},"events":[{"id":"lucky-xyz","user_id":"u1","display_name":"Ravi","number":42,"created_at":1700000000000},{"id":"lucky-old","user_id":"u2","display_name":"Asha","number":7,"created_at":1699999900000}]}""")
        assertTrue(decoded.ok)
        assertEquals("lucky-xyz", decoded.event?.id)
        assertEquals(42, decoded.event?.number)
        assertEquals(2, decoded.events.size)
        assertEquals(7, decoded.events[1].number)

        val events = VybeDJson.decodeFromString<LuckyNumberEventsResponse>("""{"ok":true,"events":[{"id":"lucky-xyz","user_id":"u1","display_name":"Ravi","number":42,"created_at":1700000000000}]}""")
        assertEquals(1, events.events.size)

        assertEquals("invalid_lucky_price", VybeDJson.decodeFromString<LuckyNumberDrawResponse>("""{"ok":false,"error":"invalid_lucky_price"}""").error)
        assertEquals("insufficient_coins", VybeDJson.decodeFromString<LuckyNumberDrawResponse>("""{"ok":false,"error":"insufficient_coins"}""").error)
    }

    @Test
    fun luckyPouch_decodeWorkerShape() {
        // Open pouch; `claimed` arrives as 0/1 from D1 EXISTS.
        val open = VybeDJson.decodeFromString<LuckyPouchResponse>("""{"ok":true,"pouch":{"id":"p1","owner_user_id":"u1","total_coins":1000000,"total_slots":20,"remaining_coins":750000,"remaining_slots":15,"expires_at":1700086400000,"claimed":0}}""")
        assertTrue(open.ok)
        assertEquals(1000000L, open.pouch?.totalCoins)
        assertEquals(15, open.pouch?.remainingSlots)
        assertFalse(open.pouch?.claimed ?: true)

        val claimed = VybeDJson.decodeFromString<LuckyPouchResponse>("""{"ok":true,"pouch":{"id":"p1","owner_user_id":"u1","total_coins":1000000,"total_slots":20,"remaining_coins":750000,"remaining_slots":15,"expires_at":1700086400000,"claimed":1}}""")
        assertTrue(claimed.pouch?.claimed ?: false)

        assertNull(VybeDJson.decodeFromString<LuckyPouchResponse>("""{"ok":true,"pouch":null}""").pouch)

        // Create: coins cut at once; duplicate request_id returns the pouch.
        val created = VybeDJson.decodeFromString<CreateLuckyPouchResponse>("""{"ok":true,"pouch_id":"p1","coin_balance":4000000}""")
        assertEquals("p1", created.pouchId)
        assertEquals(4000000L, created.coinBalance)
        assertFalse(created.duplicate)
        val dup = VybeDJson.decodeFromString<CreateLuckyPouchResponse>("""{"ok":true,"pouch_id":"p1","duplicate":true}""")
        assertTrue(dup.duplicate)
        assertEquals("pouch_already_active", VybeDJson.decodeFromString<CreateLuckyPouchResponse>("""{"ok":false,"error":"pouch_already_active"}""").error)
        assertEquals("invalid_pouch", VybeDJson.decodeFromString<CreateLuckyPouchResponse>("""{"ok":false,"error":"invalid_pouch"}""").error)

        // Claim: random share; re-claim returns the same amount, duplicate.
        val claim = VybeDJson.decodeFromString<ClaimLuckyPouchResponse>("""{"ok":true,"amount":62341,"coin_balance":5062341}""")
        assertEquals(62341L, claim.amount)
        assertEquals(5062341L, claim.coinBalance)
        val reclaim = VybeDJson.decodeFromString<ClaimLuckyPouchResponse>("""{"ok":true,"amount":62341,"duplicate":true}""")
        assertTrue(reclaim.duplicate)
        assertEquals(62341L, reclaim.amount)
        assertEquals("no_active_pouch", VybeDJson.decodeFromString<ClaimLuckyPouchResponse>("""{"ok":false,"error":"no_active_pouch"}""").error)
        assertEquals("pouch_empty", VybeDJson.decodeFromString<ClaimLuckyPouchResponse>("""{"ok":false,"error":"pouch_empty"}""").error)
    }

    @Test
    fun gameRooms_decodeWorkerShape() {
        val list = VybeDJson.decodeFromString<GameRoomsResponse>("""{"ok":true,"rooms":[{"id":"gr1","name":"Party Game Room","owner_user_id":"u1","owner_name":"Ravi","shared_score":42,"created_at":1700000000000,"member_count":3},{"id":"gr2","name":"Tap Battle","owner_user_id":"u2","owner_name":"Asha","shared_score":7,"created_at":1699999900000,"member_count":1}]}""")
        assertTrue(list.ok)
        assertEquals(2, list.rooms.size)
        assertEquals("Party Game Room", list.rooms[0].name)
        assertEquals(42L, list.rooms[0].sharedScore)
        assertEquals(3, list.rooms[0].memberCount)

        val detail = VybeDJson.decodeFromString<GameRoomResponse>("""{"ok":true,"room":{"id":"gr1","name":"Party Game Room","owner_user_id":"u1","owner_name":"Ravi","shared_score":42,"created_at":1700000000000},"members":[{"user_id":"u1","seat_index":0,"display_name":"Ravi","avatar_key":"a/u1.png","vip_level":5},{"user_id":"u2","seat_index":1,"display_name":"Asha","avatar_key":null,"vip_level":0}]}""")
        assertEquals("gr1", detail.room?.id)
        assertEquals(2, detail.members.size)
        assertEquals(5, detail.members[0].vipLevel)
        assertNull(detail.members[1].avatarKey)
        assertEquals("game_room_not_found", VybeDJson.decodeFromString<GameRoomResponse>("""{"ok":false,"error":"game_room_not_found"}""").error)
        assertEquals("gr1", VybeDJson.decodeFromString<CreateGameRoomResponse>("""{"ok":true,"room_id":"gr1"}""").roomId)
    }

    @Test
    fun gameRoomActions_decodeWorkerShape() {
        val joined = VybeDJson.decodeFromString<JoinGameRoomResponse>("""{"ok":true,"seat_index":2}""")
        assertEquals(2, joined.seatIndex)
        assertFalse(joined.alreadyJoined)
        val again = VybeDJson.decodeFromString<JoinGameRoomResponse>("""{"ok":true,"already_joined":true}""")
        assertTrue(again.alreadyJoined)
        assertNull(again.seatIndex)
        assertEquals("game_room_full", VybeDJson.decodeFromString<JoinGameRoomResponse>("""{"ok":false,"error":"game_room_full"}""").error)

        val tap = VybeDJson.decodeFromString<TapGameRoomResponse>("""{"ok":true,"shared_score":43}""")
        assertEquals(43L, tap.sharedScore)
        assertEquals("join_room_first", VybeDJson.decodeFromString<TapGameRoomResponse>("""{"ok":false,"error":"join_room_first"}""").error)

        assertTrue(VybeDJson.decodeFromString<OkResponse>("""{"ok":true}""").ok)

        val messages = VybeDJson.decodeFromString<GameRoomMessagesResponse>("""{"ok":true,"messages":[{"id":"m1","user_id":"u1","text":"Hello","created_at":1700000000000,"display_name":"Ravi","avatar_key":"a/u1.png"}]}""")
        assertEquals(1, messages.messages.size)
        assertEquals("Hello", messages.messages[0].text)

        val sent = VybeDJson.decodeFromString<SendGameRoomMessageResponse>("""{"ok":true,"id":"m2","created_at":1700000001000}""")
        assertEquals("m2", sent.id)
        val blocked = VybeDJson.decodeFromString<SendGameRoomMessageResponse>("""{"ok":false,"error":"content_blocked","category":"profanity"}""")
        assertEquals("content_blocked", blocked.error)
        assertEquals("profanity", blocked.category)
    }

    @Test
    fun gamesDisabled_decodeWorkerShape() {
        // The owner can switch games off: every game route answers 403 games_disabled.
        assertEquals("games_disabled", VybeDJson.decodeFromString<FruitPartyRoundResponse>("""{"ok":false,"error":"games_disabled"}""").error)
        assertEquals("games_disabled", VybeDJson.decodeFromString<GreedyGirlRoundResponse>("""{"ok":false,"error":"games_disabled"}""").error)
        assertEquals("games_disabled", VybeDJson.decodeFromString<LudoStateResponse>("""{"ok":false,"error":"games_disabled"}""").error)
        assertEquals("games_disabled", VybeDJson.decodeFromString<GameRoomsResponse>("""{"ok":false,"error":"games_disabled"}""").error)
    }

    @Test
    fun defaults_decodeEmpty() {
        // An empty object never crashes: every field falls back to its default.
        val round = VybeDJson.decodeFromString<FruitPartyRoundResponse>("""{}""")
        assertFalse(round.ok)
        assertEquals(0L, round.round.roundId)
        assertEquals("", round.round.phase)
        assertTrue(round.config.fruits.isEmpty())
        val ludo = VybeDJson.decodeFromString<LudoStateResponse>("""{}""")
        assertEquals(4, ludo.playerCount)
        assertEquals(listOf(-1, -1, -1, -1), ludo.tokens.red)
        assertTrue(ludo.movableIndexes.isEmpty())
        val game = VybeDJson.decodeFromString<LuckyGameResponse>("""{}""")
        assertNull(game.game)
        assertNull(game.number)
        val pouch = VybeDJson.decodeFromString<LuckyPouchResponse>("""{}""")
        assertNull(pouch.pouch)
    }

    @Test
    fun requestModels_encodeExactDartBodies() {
        // Fruit Party bet: exact Dart body (request_id is the dedup key).
        assertEquals(
            """{"user_id":"u1","fruit_key":"lemon","amount":5000,"request_id":"fp-u1-1700000000000000"}""",
            VybeDJson.encodeToString(FruitPartyBetRequest("u1", "lemon", 5000, "fp-u1-1700000000000000")),
        )
        // Greedy Girl bet: Dart always sends compact_response=true.
        // compact_response is a required field (no default) so it is
        // always encoded — VybeDJson omits default-valued fields.
        assertEquals(
            """{"user_id":"u1","food_key":"tomato","amount":1000,"request_id":"gg-u1-1700000000000000","compact_response":true}""",
            VybeDJson.encodeToString(GreedyGirlBetRequest("u1", "tomato", 1000, "gg-u1-1700000000000000", true)),
        )
        // Ludo move: exact Dart body.
        assertEquals(
            """{"token_index":2}""",
            VybeDJson.encodeToString(LudoMoveRequest(2)),
        )
        // Lucky Game create / join.
        assertEquals(
            """{"price":200000,"range":"10-99"}""",
            VybeDJson.encodeToString(CreateLuckyGameRequest(200000, "10-99")),
        )
        assertEquals(
            """{"seat_index":3}""",
            VybeDJson.encodeToString(JoinLuckyGameRequest(3)),
        )
        // Lucky Number single draw: Dart defaults price 0, range '10-99'
        // (required fields here, so they are always encoded).
        assertEquals(
            """{"price":0,"range":"10-99"}""",
            VybeDJson.encodeToString(DrawLuckyNumberRequest(0, "10-99")),
        )
        assertEquals(
            """{"price":200000,"range":"1-9"}""",
            VybeDJson.encodeToString(DrawLuckyNumberRequest(200000, "1-9")),
        )
        // Lucky Pouch create / claim.
        assertEquals(
            """{"user_id":"u1","total_coins":1000000,"slots":20,"request_id":"u1-1700000000000000"}""",
            VybeDJson.encodeToString(CreateLuckyPouchRequest("u1", 1000000, 20, "u1-1700000000000000")),
        )
        assertEquals(
            """{"user_id":"u1"}""",
            VybeDJson.encodeToString(ClaimLuckyPouchRequest("u1")),
        )
        // Game rooms: create / member actions / send message.
        assertEquals(
            """{"user_id":"u1","name":"Party Game Room"}""",
            VybeDJson.encodeToString(CreateGameRoomRequest("u1", "Party Game Room")),
        )
        assertEquals(
            """{"user_id":"u1"}""",
            VybeDJson.encodeToString(GameRoomMemberRequest("u1")),
        )
        assertEquals(
            """{"user_id":"u1","text":"Hello"}""",
            VybeDJson.encodeToString(SendGameRoomMessageRequest("u1", "Hello")),
        )
    }
}
