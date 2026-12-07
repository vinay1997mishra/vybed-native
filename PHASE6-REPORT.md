# VybeD Native Kotlin — PHASE 6 REPORT (Games, A to Z)

**Date:** 2026-12-07 (IST)
**Status:** ⏳ PR #7 — see §6 for CI/merge status (updated as it happens)
**Repo:** https://github.com/vinay1997mishra/vybed-native (public, main)
**Base:** main `7c4bfa9` (PR #6 merged, main CI green)
**Branch:** `phase6`

## 0. Scope (Mr. Wrong's settled game rules)

Games A to Z, app-only (no backend/server). Games hub complete from the floating Games button + room tools; game rooms (lobby + shared room); exact round rules — 25s betting + 5s result + 5s popup = 35s round (Girls Party + Greedy Girl), 30s rounds for Fruit Party; light spins and stops on the winner BEFORE the popup; popup auto-dismisses after 5s; last 7 results ALWAYS show; rounds restart at Round 1 at midnight; results saved locally; 75% overlay with transparent top; Girls Party shows NO girl names; centre girl shows in Greedy Girl; NO demo anywhere — everything real local logic with real local coins. Lucky Number FINAL design completed. Fruit Party native with betting. Rocket + reward chest verified + wired (coins + records). Rules PLAN.md §0: allow request band, ek baar me ek pull, merge pehle pull baad me, merge turant CI green par, direct kaam pura karke tab batao.

Note: this phase was done by the coordinator directly — no subagents could be spawned at this depth (runtime `can_spawn=no`, depth 2/2), so the parts were built sequentially instead of in parallel.

## 1. What was built

### Part 1 — Round engine + last-7 store (pure logic + tests)
| Work | Detail |
|---|---|
| `ui/games/GameRound.kt` (NEW) | Pure rules: `GamePhase` (BETTING/RESULT/POPUP), 35s rounds (25/5/5) + 30s Fruit Party rounds (20/5/5), `roundNumberFor` (Round 1 at 00:00, restarts at midnight), `phaseFor`, `spinningLightIndex` (spins first 3s of RESULT, stops on winner for last 2s — before the popup), `luckyRangeBounds`, `luckySplit` (winner 90% / owner 5% / company 5%, remainder to winner), `highestWinner` + `resolveDraw` (tie re-draws until one winner), `GameResult` encode/decode, `keepLastSeven`, `isNewDay`. Zero Android imports — unit-testable. |
| `ui/games/GameResultsStore.kt` (NEW) | Last-7 persistence (the localStorage equivalent): SharedPreferences `vybed_local`, key `game_results_v1_<gameKey>`, newest first, max 7, same-round dedupe so re-opening mid-result cannot double-record. |
| `ui/games/GameRoundTest.kt` (NEW) | 10 pure-logic JUnit tests: midnight round restart (Round 1 at 00:00, round 2469 at 23:59:59), 25/5/5 phase boundaries, Fruit Party 30s phases, light stops on winner, 90/5/5 split adds up (incl. odd-pot remainder to winner, free game = 0), range bounds, tie = null winner, tie re-draw resolves, encode/decode round-trip, keep-last-7, midnight detection. Written, NOT executed locally (no JDK on this VM — PLAN §6 Q1); CI runs them. |

### Part 2 — Betting games (one shared engine, three games)
| Work | Detail |
|---|---|
| `ui/games/BettingGame.kt` (NEW) | Shared engine: `BetChoice` (key/emoji/label/multiplier), `BettingGameConfig`, `BettingGameScreen` (full screen) + `BettingGameContent` (reusable — also the 75% overlay). 250ms clock (Flutter parity); round + timer header; last-7 strip ALWAYS on top (green = won); choices grid with light highlight (gold border, spins in RESULT, stops on winner, winner cell highlighted in POPUP); bet-amount chips; tap a choice to bet (coins cut at tap, insufficient = notice, betting closed outside BETTING phase); settle the moment RESULT starts (win credits at once, one wallet transaction per settled round, result recorded); winner popup ONLY during the 5s POPUP phase (auto-dismisses when the next round starts); balance row; "Local game — real local coins" footnote. |
| `ui/games/GirlsPartyScreen.kt` (NEW) | Native local version (H5 key `girls-party` stays in `H5Pages` for when the real R2 page lands with the backend). 6 girls, NO names — "#1" to "#6" only, distinct glyphs. Local payout rule (no server config yet): winning girl pays 5x. 35s rounds. |
| `ui/games/GreedyGirlScreen.kt` (NEW) | Foods + multipliers + bet amounts ported 1:1 from Flutter `greedy_girl_screen.dart`: Tomato/Broccoli/Cucumber/Carrot ×5, Hot dog ×10, Corn ×15, Lettuce ×25, Skewer ×45; bets 100–5,000,000. Centre girl 👧 shows in the middle of the board. 35s rounds. |
| `ui/games/FruitPartyScreen.kt` (NEW) | Replaces the Phase 3 free-spin mini-game with the real betting game, ported from Flutter `fruit_party_screen.dart`: Lemon/Raspberry/Kiwi/Plum ×5, Banana ×10, Strawberry ×15, Watermelon ×25, Cherry ×45; bets 5,000–20,000,000. 30s rounds (20s bet + 5s result + 5s popup). |

### Part 3 — Game rooms
| Work | Detail |
|---|---|
| `ui/games/GameRoomStore.kt` (NEW) | Lobby store, persisted in `vybed_local` key `game_rooms_v1`: `GameRoom` (id/name/gameKey/host/memberCount/seatCount/joined), 4 seeded rooms (one per game), create (joined at once), join (+1 member), leave (−1, min 1). |
| `ui/games/GameRoomsScreen.kt` (NEW) | Lobby: room list (Join / Leave per row, tap to enter), create sheet (name + game picker: Ludo / Girls Party / Greedy Girl / Fruit Party), "Create & join" opens the room at once. |
| `ui/games/GameRoomScreen.kt` (NEW) | Shared game room: header (name, game, members, host, Leave), 8 seats (tap to sit/stand, mic indicator), mic mute toggle, local chat (not saved) + input, quick gift picker (12 gifts, real local coins, chat line on send), Play button opens the room's game as a 75% overlay — bottom 75%, area above transparent so the room shows through. Ludo rooms open the Ludo H5 page (no native board yet). |

### Part 4 — Lucky Number FINAL design (completed)
| Work | Detail |
|---|---|
| `RoomViewModel.kt` (EDIT) | New state: `luckyNumbers` (each player's number, assigned at join), `luckyPhase` (IDLE/JOINING/DRAWING/DONE), `luckyJoinOpen`, `luckyJoinEndsAt` (60s), `luckyDrawEndsAt` (120s), `luckyPot`, `luckyPayout`, `luckyRecords` (last 5), `luckyError`. `isLuckyStarter` (owner/admin; local placeholder rooms: local user acts as owner — backend decides for real rooms). `luckyPanelOpened()` starts the 60s window once per game; `luckyTick()` closes the join window (fizzles + resets when <2 joined) and resolves the draw at 120s; `luckyJoin()` checks the wallet BEFORE joining (refused when short) and cuts NOTHING on join; `luckyAutoFill()` = Participate AUTO 10 (fills seats to 10 with local guests); `luckyStart()` owner/admin only, 2+ joined, wallet re-checked, coins cut IMMEDIATELY after start (pot = price × players), 120s draw starts; `resolveLuckyDraw()` highest wins, tie re-draws, 90/5/5 split, winner credited at once, record + chat line; `luckyDrawNow()` owner/admin skip; `luckyReset()` (records stay). |
| `ui/room/LuckyNumberSheet.kt` (REWRITE) | FINAL design UI: price/range chips (locked once the game leaves IDLE), live 60s join countdown + 120s draw countdown, pot + split preview, 10 small seats showing each player's NUMBER (winner's seat gold-ringed), Join + Participate AUTO 10, Start GRAY until 2 join and GREEN at 2+ (disabled with "owner/admin only" when not the starter), Draw now, winner banner with the 90/5/5 breakdown, recent-games records, New game after a fizzle. A fizzled game does NOT auto-reopen (stays IDLE with its error until New game). |

### Part 5 — Lucky Pouch + Rocket wired (coins + records)
| Work | Detail |
|---|---|
| `RoomViewModel.kt` (EDIT) | `createPouch()` now cuts the total from my coins at once (returns false when short, nothing changes) + wallet transaction; `claimPouch()` credits my share at once + transaction. `launchRocket()` appends a `RocketRecord` (level + time, last 5); `claimRocketChest()` credits 1,000 coins at once + transaction (was flag-only). |
| `ui/room/LuckyPouchSheet.kt` (EDIT) | Create button handles the false case ("Not enough coins…"). |
| `ui/room/RocketSheet.kt` (EDIT) | "Recent launches" list (last 5, time + level reached). |

### Part 6 — Games hub
| Work | Detail |
|---|---|
| `ui/room/GamesScreen.kt` (REWRITE) | 8 entries, every one opens a real screen: Ludo (H5), Girls Party / Greedy Girl / Fruit Party (native), Lucky Number / Lucky Pouch / Rocket (bottom sheets on the hub), Game Rooms (lobby). No dead taps, no "comes later" notice. Takes `appState` + `viewModel` now. |
| `ui/room/RoomScreen.kt` (EDIT) | Games call passes `appState`, `viewModel`, `onNotice`; header comment updated. |

## 2. Files (phase6 branch, main 7c4bfa9 se)

- Created (11): `ui/games/{GameRound, GameResultsStore, GameRoomStore, BettingGame, GirlsPartyScreen, GreedyGirlScreen, FruitPartyScreen, GameRoomScreen, GameRoomsScreen}.kt`, `src/test/.../ui/games/GameRoundTest.kt`, `PHASE6-REPORT.md`
- Edited (6): `ui/room/{GamesScreen, LuckyNumberSheet, LuckyPouchSheet, RocketSheet, RoomViewModel, RoomScreen}.kt`, `PHASE5-REPORT.md` (§6 update — was uncommitted)
- NOT committed: `gh_api.py` (untracked helper, never committed), `/tmp/push_phase6.py` (push script, kept out of the repo)

## 3. PHASE 6 CHECK — har part ke baad check (Mr. Wrong ka rule)

| Check | Result |
|---|---|
| Round rules exact: 25+5+5=35 (Girls/Greedy), 20+5+5=30 (Fruit) | ✅ `GameRoundTest` covers phase boundaries + midnight restart (Round 1 at 00:00) |
| Light spins, stops on winner BEFORE popup | ✅ `spinningLightIndex` — spins 3s, stops last 2s of RESULT; popup is the next phase; test covers it |
| Popup auto-dismisses after 5s | ✅ popup renders only during POPUP phase (5s), then the next round's BETTING replaces it |
| Last 7 ALWAYS show | ✅ strip is always rendered above the board; persisted per game; dedupe guard |
| Results saved locally | ✅ `GameResultsStore` in `vybed_local` |
| 75% overlay, transparent top | ✅ `GameRoomScreen` game overlay = bottom 75% (`fillMaxHeight(0.75f)`), no background above it |
| Girls Party NO names | ✅ labels "#1"–"#6" only, code comment + check |
| Centre girl in Greedy Girl | ✅ 👧 centre piece above the board |
| NO demo anywhere | ✅ every round uses real local coins; no demo flags; "Local game — real local coins" labels |
| Lucky Number: owner/admin start, AUTO 10, wallet check ×2, 60s join, Start gray→green, coins after start, 120s draw, tie re-draw, 90/5/5 | ✅ all in `RoomViewModel` + sheet; split math unit-tested |
| Fruit Party: betting + results + last-7 + round timer | ✅ native betting game on the shared engine |
| Game rooms: lobby + create/join/leave + shared room (voice/chat/gifts/games) | ✅ `GameRoomsScreen` + `GameRoomScreen` + store |
| Rocket: launch, levels 1–18, chest claim, records | ✅ chest credits 1,000 coins; records list (last 5) |
| Lucky Pouch: create cuts, claim credits | ✅ `createPouch`/`claimPouch` coin-wired + transactions |
| Every hub entry opens a real screen | ✅ 8/8 entries wired (Ludo = H5 key, per spec) |
| Braces/parens/brackets balance, all touched files | ✅ 0 imbalance (script check, 16 files) |
| "Saaky" poore `app/src` me | ✅ 0 hits |
| Backend refs (Retrofit/OkHttp/HttpURLConnection) poore `app/src/main/kotlin` me | ✅ 0 hits (check before PR) |
| "comes in Phase" notices in Games flow | ✅ 0 hits (only the doc line saying there is none) |
| Compile (local) / unit tests run (local) | ⚠️ BLOCKED — environment, not code (no JDK on this VM; sandbox `other_tcp` band). **CI (PR build) is the check.** |

## 4. Phase 6 checklist (task scope — final)

- [x] GAMES HUB complete: all games reachable from floating Games button + room tools
- [x] GAME ROOMS: lobby + shared game room (voice + chat + gifts + games), create/join/leave
- [x] ROUND RULES exact (35s Girls/Greedy, 30s Fruit; spin → stop → popup 5s; last-7 always; midnight restart; local persistence; 75% overlay; no names in Girls Party; centre girl in Greedy Girl; no demo)
- [x] LUCKY NUMBER multiplayer FINAL design complete (owner/admin start, prices/ranges, AUTO 10, 10 seats, wallet checks, 60s join, Start gray/green, coins after start, 120s draw, tie re-draw, 90/5/5)
- [x] FRUIT PARTY native (betting + results + last-7 + round timer, local logic)
- [x] ROCKET + REWARD CHEST verified + wired (launch, levels 1–18, chest claim credits coins, records)

## 5. Khule blockers (pehle se — abhi bhi khule)

1. VybeD ki `google-services.json` nahi mili (FCM bina config ke device par nahi chalega; naya Firebase project BINA approval NAHI banana).
2. Local Gradle build nahi chal sakta (no JDK on this VM + sandbox `other_tcp` band) — verification GitHub CI se hi.
3. Debug APK ~145 MB; debug-suffix decision; platform android-37 unavailable (SDK 35).
4. Ludo is H5-only (placeholder URL until the backend lands) — no native Ludo board in this phase; Girls Party / Greedy Girl went native because their round rules had to be playable now, Ludo follows the H5 path per spec.
5. Girls Party payout (5x) is a local rule — no server config for it yet; backend will set it later.
6. No on-device check for game timing / overlay layout — CI build + phone verify pending.

## 6. PR #7 — CI / merge status

- Branch: `phase6` (main `7c4bfa9` se)
- PR: [#7](https://github.com/vinay1997mishra/vybed-native/pull/7) — "update", 18 files, +2603 / −273
- CI runs:
  - Run 47857504276 — **FAILURE**: 1 test failed (`phaseFor_fruitParty_30s` — test expected 2881 rounds/day, correct is 2880; test-only error, build passed). Fix: 1 line, push `4ce31959` (tree MATCH).
  - Run 47858821051 — **SUCCESS** (pull_request, full suite 24 tests incl. 10 new)
- Merge: **PR #7 merged 2026-12-07 ~21:30 IST**, merge commit `0e1e555`
- Main CI after merge: Run 47860012840 (head `0e1e555`) — **SUCCESS** (push) — Build debug APK ✅, unit tests ✅, Upload debug APK ✅ — debug-apk **145 MB** ready
- Remote + local `phase6` branch deleted; local main `0e1e555` par synced.
- §6 ka ye update abhi uncommitted hai — agle phase ki PR me jayega (Phase 3/4/5 pattern).
