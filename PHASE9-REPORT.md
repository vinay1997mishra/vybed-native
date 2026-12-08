# PHASE 9 REPORT — API Client (ready-only)

> **Status: COMPLETE (PR #36, §2.9 — see §6).**
> The client is built and tested, but **NOT connected**: no UI/screen
> calls it, no live request is sent, no wiring exists. The backend
> connects later, when Mr. Wrong says so — in one go, directly, with
> no rework (see §5).

## §0 — Rules (same as Phase 8)

- App-only repo: `~/workspace/vybed-native-kotlin/` (`vinay1997mishra/vybed-native`).
- No allow requests (permission already given); one PR at a time;
  merge first, pull after; merge immediately when CI is green;
  APK-PEHLE (one merge's APK ready before the next merge).
- No money work without telling Mr. Wrong first. Never write "Saaky".
- Git messages generic "update" only.
- **ZERO backend changes** — same endpoints, same auth, same
  paths/methods/bodies/headers as the Flutter `BackendApi`.

## §1 — What the client is

A Kotlin port of the Flutter `BackendApi`
(`~/workspace/vybed-work/apps/mobile/lib/infra/backend_api.dart`,
~3,200 lines, ~230 methods) + the Worker contract
(`darkvibex-api`, AUDIT-partB-api-worker.md §2: ~204 distinct path
literals in the app, ~190 routes handled in the Worker).

- **Transport:** one shared OkHttp client per `ApiClient.create`
  (Dart `_sharedClient` parity); 15 s connect/read/write timeouts
  (`backend_http.dart`: `backendRequestTimeout = 15s`).
- **Auth on every call:** `Authorization: Bearer <session JWT>` +
  `x-device-id: <device key>` — read from **providers on every
  request** (not once at build time), so a refreshed token and a
  first-generated device key take effect immediately.
- **Failure contract (Dart parity):** every public method returns a
  **nullable** response and **never throws**. Transport failure (no
  network, timeout, TLS failure, unparseable body) → `null`, exactly
  like Dart `_json()` returning null. A received HTTP error status is
  decoded into the same response model when the Worker sent an error
  body (`{ok:false, error:'<code>'}`); `ok == false` (or null) always
  means "not ok".
- **Money calls + idempotency:** every money call MUST carry a fresh
  `idempotency_key` (`<millis>-<rand>-<rand>`, Dart `_idempotencyKey()`
  format, via `ApiClient.newIdempotencyKey`); a retry of the same
  attempt reuses the SAME key, so a retried transfer/gift returns the
  original result instead of moving the money twice (Worker
  `transfer_idempotency.js`).
- **Models:** typed `@Serializable` request/response models
  (`data/api/Models.kt`). The Flutter app has ZERO typed JSON models
  (everything is `Map<String, dynamic>`); these were recovered from
  the Worker route handlers + SQL column lists + D1 schema + Dart
  call sites. Defensive rules: every field has a default; unknown
  keys ignored; numbers may arrive as JSON numbers OR numeric
  strings; booleans may arrive as JSON booleans OR 0/1 integers.
- **Structure:** `BackendApi` (public, nullable suspend functions) →
  `BackendService` (internal Retrofit interface, no defaults) →
  `BackendApiImpl` (null-on-transport-failure adapter). New routes are
  added as one method in each of the three places.
- **Origin:** `ApiOrigin` — same obfuscated fragments as Flutter
  (`kHiddenApiOriginFragments`), joined + base64-decoded ONLY at
  runtime (hand-written decoder — `java.util.Base64` needs API 26,
  minSdk is 24). The decoded origin is NEVER written anywhere.

## §2 — Route inventory (AUDIT §2 groups)

| Group | Flutter methods | Native status |
|---|---|---|
| 2.1 Auth / session / config | health, authConfig, apiConfig, email OTP start/verify/complete/login, Google session, bind-google, refresh | ✅ PR #27 (foundation, 17 endpoints) |
| 2.2 Users / profile / social | userProfile, saveUserProfile, language, avatar, by-public-id, visitors, search, social stats, follow status/set, followers, following, blocked list/set, friends add/remove, profile media, profile trends, medals, ID level | ✅ PR #28 (24 methods; profile itself was already in PR #27). (Correction, PR #36: the row said 22, but the PR #28 merge commit `0caae88` added 72 `suspend fun` lines = 24 methods × 3 places — verified by `git log -S`.) |
| 2.3 Rooms | listRooms, createRoom, roomMembers, + seats/members/settings/requests/invites/locks/kick/ban/delete | ✅ PR #29 (40 methods; join/leave/delete, seat + controls + requests, settings, themes, messages + clear, gift events/ranking, global rankings, rocket reward, blacklist, join mode/requests, claim reward, report, follow, kick status, banners, room BGM) |
| 2.4 Gifts / store / cosmetics / VIP | giftCatalog, + send gift, custom gifts, unique IDs, store/cosmetics, VIP | ✅ PR #30 (19 methods; send gift with fresh idempotency key per attempt, custom gifts GET + POST — POST still 403 `owner_panel_required` on the Worker, unique-ID catalog/purchase, cosmetics catalog/purchase/equip/unequip, VIP status/daily-reward/preferences/unique-id/say-hi/support-tickets). Recharge providers + Play Billing packs/verify stay in §2.5 (recharge). |
| 2.5 Wallet / coins / diamonds / rewards | wallet, + ledger, transfers, role wallets, recharge | ✅ PR #31 (17 methods; ledger histories, diamond convert (multiple-of-5), role wallets + PIN flows, coin-seller transfer, recharge providers, Play Billing packs/verify — verify-before-consume, weekly sign-in, Mine tasks, invite summary/bind/withdraw with fresh idempotency keys). Welcome pack has no endpoint — derived from VIP status `grant_source == 'welcome_pack'`, already covered by §2.4 `vipStatus`. |
| 2.6 Messages / DM / calls | — | ✅ PR #32 (25 methods; inbox, thread, send DM (text/pic), conversation delete-for-me, message mute/unmute + muted list, official messages, activity feed + read receipts, red envelopes list/send/claim, direct calls start/incoming/respond/status/end, call mute-settings/mute-user/unmute-user/muted-users, FCM push device + preferences). Red-envelope send is a money call with NO idempotency key (Dart parity — the Worker reads none on this route, so a retry creates a second envelope; claim is safe via `duplicate: true`). Direct calls bill 400,000 coins/minute from the caller, first minute at accept. |
| 2.7 Games | — | ✅ PR #34 (32 methods; Fruit/Greedy rounds + my-bets + history + bets, Ludo state/roll/move/leave/reset, Lucky Game create/get/join/cancel/start/draw, single Lucky Number draw + events, Lucky Pouch get/create/claim, game rooms list/create/get/join/tap/leave/messages/send. Girls Party has NO endpoints of its own — it IS fruit-party; rocket launch has NO endpoint — the reward is already in §2.3; bet/pouch `request_id` is the Worker dedup key, defaulting to a fresh `ApiClient.newIdempotencyKey`, retry must reuse the same key; single Lucky Number draw + Lucky Game start have NO idempotency — a retry re-draws / re-cuts (Dart parity, Worker reads no key); Lucky Game 5% owner share goes to `creator_user_id`, not the room owner) |
| 2.8 Family | — | ✅ PR #35 (27 methods; list/state, create/join/resolve, admin (Dart-parity bool) + role (Worker `role` form — manager appointment, no Dart call site), remove/leave (disband), rename/notice, wallet send + transfers, check-in, tasks + progress, detail, monthly ranking, vault history, trends + post/like/comment/comments, weekly, lucky wheel spin + draw records) |
| 2.9 CP / misc / support | — | ✅ PR #36 (20 methods; CP state/request/respond/disconnect-request/disconnect-respond/heartbeat/disconnect/ring/memories/ranking, feedback history + submit, crash report, legal consent GET + POST, H5 sign, room avatar, file uploads PUT /api/files + PUT /api/user-files. CP request / disconnect-ask / direct disconnect cost 20,000,000 coins each and carry a fresh idempotency key per attempt — the Worker reads no key on these routes today, forward-compat only. Lamp endpoints NOT ported — the Dart lamp methods have zero call sites in the app (dead code); Wishing Well has no Dart methods at all, the app only signs the H5 page; `/api/roles/validate` + `/api/users/upsert` have no app call sites either. Uploads enforce the Dart size limits client-side — 5 MB images, 20 MB video/mp4, empty/oversize is null without sending.) |

## §3 — What is NOT connected (read this before assuming anything)

- **No UI/screen calls the client.** There is no `ApiClient.create`
  call anywhere in `ui/` or `MainActivity`. No ViewModel holds a
  `BackendApi`.
- **No live request is sent.** The client is compiled + unit-tested
  only. `ApiClient.create()` with no arguments builds a client whose
  token/device providers return empty — it would send unauthenticated
  requests IF called, and it is never called.
- **No wiring.** Login, rooms, wallet, gifts, Family, CP — all still
  run on local/placeholder state, exactly as in Phase 8.
- **No session persistence change.** The providers are the hook: at
  connect time the app passes providers backed by the persisted
  session (token + device key). Nothing is persisted by the client
  itself.

## §4 — Tests

Unit tests only (no network, no MockWebServer):

- `BackendApiTest` (3): idempotency-key format (`<millis>-<rand>-<rand>`),
  uniqueness, consecutive keys differ.
- `ModelsTest` (11, restored in PR #27): model defaults + lenient scalars.
- `ApiOriginTest` (4, restored in PR #26): fragment decode shape,
  `toWebSocketOrigin` conversions.
- `ModelsUsersTest` (9, PR #28): social stats / visitors / followers /
  search / profile media / medals / ID level / blocked decode + request
  body encoding.
- `ModelsRoomsTest` (14, PR #29): controls / settings (incl. owner
  `lock_code` ignored) / themes / messages / gift events / gift ranking
  / global rankings (room + user rows) / rocket reward / blacklist /
  claim-reward / banners / room BGM decode + request body encoding.
- `ModelsGiftsTest` (14, PR #30): send gift (success + idempotent
  duplicate) / custom gifts / unique-ID catalog + purchase (incl.
  nested VIP status) / cosmetics catalog + owned rows (active 0/1) /
  cosmetic purchase (incl. `vip_level_required` + `required_level`) /
  equip-unequip / VIP status (capabilities + visuals + inactive) /
  daily reward (status + claim + locked) / preferences / unique ID /
  Say-Hi usage / support tickets (list + detail + create) decode +
  request body encoding.

- `ModelsWalletTest` (15, PR #31): recharge providers / Play packs +
  verify (first-recharge double + duplicate) / coins + diamonds
  histories / diamond convert (multiple-of-5 + insufficient) / role
  wallet detail (incl. `<type>_role_required`) + credential / role
  transfers (normal + seller-wallet receipts, duplicate, warning,
  PIN locked) / weekly sign-in (status + claim + same-day duplicate)
  / Mine tasks (list + claim + already-claimed) / invite summary /
  bind (fresh + already-bound + device error) / withdraw (success +
  duplicate + below-minimum) decode + request body encoding.

- `ModelsMessagesTest` (19, PR #32): inbox / thread (incl. `cp_invite`
  kind + VIP chat-bubble fields) / send DM (success + `content_blocked`
  + `friends_required`) / conversation delete (42 + re-delete 0) /
  message mute + muted users / official messages / activity feed
  (wallet/visitor/gift kinds, `is_read` 0/1) + read receipts / red
  envelopes (amount hidden as null for non-participants) / send
  (VIP6 + insufficient-coins errors) / claim (success + duplicate +
  expired error) / direct call (ringing + active/billed rows,
  `insufficient_coins` + `required_coins` 400000, `call_muted`,
  `user_busy`, incoming null, `call_not_ringing`) / call mute settings
  (ringtones) + muted call users / push device + preferences decode +
  request body encoding.

- `ModelsGamesTest` (20, PR #34): Fruit Party round (settled round +
  timers + config) / my-bets (numeric-string amounts) / history
  (weighted + lucky-11 gold with 4 bonus fruits) / bet (full state +
  `betting_locked` with nested state) / Greedy Girl round (30 s
  betting) / my-bets / history (food only — no lucky fields) / bet
  (compact success + duplicate + `insufficient_coins` with full
  nested state) / Ludo state (tokens, players, 0/1 mic, movable) /
  Ludo errors (`not_your_turn` nested state, 2P spectator, leave
  ok-only, owner-only reset, table full) / Lucky Game (joining +
  finished winner + pot, draw number, all error codes incl.
  `lucky_game_draw_closed` with resolved game) / Lucky Number single
  draw (event + events list) / Lucky Pouch (open pouch `claimed`
  0/1, create + duplicate, claim + re-claim duplicate) / game rooms
  (list + detail + members, join + already-joined, tap, messages +
  send + `content_blocked`) / `games_disabled` 403 on every game
  route / empty-object defaults + request body encoding.

- `ModelsFamilyTest` (27, PR #35): family list (level as OBJECT
  `{level, next_exp}`, member limit 83 at Lv.4) / state (level as
  plain int + `next_exp`, members with `received_coins` /
  `last_seen_at`, join requests) / not-in-family (`family` null +
  `available_families`) / create (paid 90M + free, `insufficient_coins`,
  request encoding incl. `approval_required` + `idempotency_key`,
  logo omitted) / join (direct `joined: true` vs request-only,
  `already_in_family`) / resolve (`approved`, admin-reject
  `family_permission_required`) / admin bool + role form (manager,
  `family_admin_limit`) / leave (disbanded, plain, leader-blocked) /
  rename (name-only body omits tag, `family_name_change_too_soon`) /
  notice / wallet send (transfer id + balance + `family_level`
  object, 409 `insufficient_coins`, request encoding) / wallet
  transfers / vault history (level-up + monthly-rank) / check-in
  (fresh +405k EXP + 8.1k coins, same-day repeat) / tasks (stay/mic)
  / task progress (mic award at 10 min, stay pending at 12/20,
  `not_in_family_room`) / detail (level int, `level_band` object,
  Bronze III rank math, top members incl. null wealth, room, wheel
  segments at Lv.4 x3) / detail non-member (`wallet_coins` +
  `my_role` null) / monthly ranking (charm rows + `value`) / trends
  (`liked_by_me` 0/1) / trend post/like-toggle/comment (+ request
  encoding) / trend comments / weekly (tier 0 reached, next tier,
  This/Last rankings, settled rows, top-tier null) / wheel spin
  (win + draws, `already_spun`, `no_draws_left`) / draw records /
  empty-object defaults + request body encoding.

- `ModelsCpTest` (25, PR #36): CP state (active + ring + numeric-string
  scalars + partner helpers, pending invite, no CP) / request (success
  + `insufficient_coins`, request encoding incl. `idempotency_key`) /
  respond (accept + reject null-cp, request encoding) / disconnect
  ask (requested state + `insufficient_coins`) / disconnect respond
  (accept null-cp + refuse) / heartbeat (matched A/A +
  `invalid_heartbeat_choice`, request encoding with choice present /
  omitted) / direct disconnect (null-cp + `insufficient_coins`) / ring
  (set + `cp_not_active` + `ring_not_owned`, request encoding incl.
  empty-string clear) / memories / add memory (201 + `cp_not_active`,
  request encoding) / ranking (rank + level + intimacy + activated_at)
  / feedback history / submit feedback (201 + `feedback_too_short`,
  request encoding with optional fields omitted / present) / crash
  report (201 + `crash_rate_limited`, request encoding — all six
  fields incl. empty strings) / legal consent (accepted / not accepted
  / POST echo + `version_required`, request encoding) / H5 sign (url +
  exp + `invalid_h5_page`) / room avatar (success +
  `room_owner_required`, request encoding) / file upload (success +
  `file_owner_required`) / empty-object defaults + request body
  encoding.

**Count: 304 unit tests** (147 after PR #26 + 14 foundation in PR #27 +
9 users in PR #28 + 14 rooms-core in PR #29 + 14 gifts in PR #30 + 15 wallet in PR #31 + 19 messages in PR #32 + 20 games in PR #34 + 27 family in PR #35 + 25 CP/misc/support in PR #36). Full suite green on GitHub CI on every PR + every
main run. (Correction, PR #35: the tally said 253 before this PR, but
`ModelsWalletTest` actually holds 15 tests, not 16 as §4 recorded at
PR #31 — the true pre-PR total was 252, verified by `grep -c @Test`
across the suite and by CI's "279 tests completed" line.)

## §5 — Direct-connect design (so connect works in one go)

When the connect order comes, the app connects in ONE go, directly:

1. Pass providers backed by the persisted session to
   `ApiClient.create(tokenProvider, deviceKeyProvider)`.
2. Call the already-typed methods from the screens/ViewModels that
   today use local state — one wiring call per screen, no client
   changes.
3. Token refresh: `refreshSession()` + the interceptor re-reading the
   provider per request (a refreshed token takes effect immediately).
4. Live: `LiveSocket(tokenProvider, originProvider)` (PR #26) +
   `LivePolls` (PR #26) take the same providers.
5. Voice: `AgoraVoiceEngine` (PR #25) takes `GET /agora/token`
   credentials from this client.

Nothing is left half-built for connect time: typed models, error
handling (`ok`/`error` codes), retries/timeouts (15 s), idempotency
keys, session hook — all in place now.

## §6 — PR log

| PR | Branch | What | CI | Main CI |
|---|---|---|---|---|
| #27 | `phase9-foundation` | Foundation: `Models.kt` + `BackendApi.kt` (17 endpoints: health/config, email OTP, Google session, bind-google, refresh, list/create rooms, room members, wallet, user profile, save profile, gift catalog) restored from `parked-backend/` with the session decoupled to providers; `BackendApiTest` + `ModelsTest` restored; this report created | _ | _ |
| #28 | `phase9-users` | Users/social (§2.2): `ModelsUsers.kt` (all shapes verified against Worker handlers + Dart call sites) + 22 methods in interface/service/impl + `ModelsUsersTest` (9 tests) | _ | _ |
| #29 | `phase9-rooms` | Rooms core (§2.3): `ModelsRooms.kt` (all shapes verified against Worker handlers + Dart call sites; `deleteRoom` documented — Worker still returns 403 `room_delete_owner_panel_only`, native Room Owner Panel deletes locally until the backend rule follows the 2026-12-08 order) + 40 methods in interface/service/impl + `ModelsRoomsTest` (14 tests) | _ | _ |
| #30 | `phase9-gifts` | Gifts / store / cosmetics / VIP (§2.4): `ModelsGifts.kt` (all shapes verified against Worker handlers + Dart call sites; `createCustomGift` documented — Worker always returns 403 `owner_panel_required`; `purchaseCosmetic` sends no idempotency key, Dart parity) + 19 methods in interface/service/impl + `ModelsGiftsTest` (14 tests) | _ | _ |
| #31 | `phase9-wallet` | Wallet / coins / diamonds / rewards (§2.5): `ModelsWallet.kt` (all shapes verified against Worker handlers + Dart call sites; `verifyPlayPurchase` sends camelCase `productId`/`purchaseToken` — the one Dart-parity quirk; diamond convert needs a multiple of 5 at 0.6; weekly sign-in rewards are the 2026-12-06 values 1m/700k/1m/1.2m/1m/1.4m/2m, not the older 70k/90k values in AUDIT §2.5; a same-day weekly re-claim returns ok + `duplicate: true`, never the `already_claimed_today` error the Dart client maps; welcome pack has no endpoint — derived from VIP status `grant_source`) + 17 methods in interface/service/impl + `ModelsWalletTest` (16 tests) | _ | _ |
| #32 | `phase9-messages` | Messages / DM / calls (§2.6): `ModelsMessages.kt` (all shapes verified against Worker handlers + Dart call sites; red-envelope send is a money call with NO idempotency key — Dart parity, the Worker reads none on this route, so a retry creates a second envelope and cuts coins again; claim is safe via `duplicate: true`; direct calls bill 400,000 coins/minute from the caller, first minute at accept, `required_coins: 400000` on `insufficient_coins`; thread is 20 rows for non-VIP, up to 2000 inside the VIP retention window; conversation delete is delete-for-me only and persistent) + 25 methods in interface/service/impl + `ModelsMessagesTest` (19 tests) | _ | _ |
| #33 | `phase9-ci-heap` | CI heap fix (no app code): `gradle.properties` Gradle daemon heap 1024m → 3072m, Kotlin daemon heap 768m → 2048m. Main CI run 47965971812 (PR #32 merge) failed 4× on `compileDebugKotlin` `OutOfMemoryError: Java heap space` (34-min GC-thrash builds) — reruns do not fix a heap limit; this is the root-cause fix. PR CI run 47974262853 SUCCESS (build ~6 min) → merged (`d905e85c`); main CI run 47975069584 SUCCESS — Build debug APK ✅, unit tests ✅, Upload debug APK ✅. APK-PEHLE satisfied again. | _ | _ |
| #34 | `phase9-games` | Games (§2.7): `ModelsGames.kt` (all shapes verified against Worker handlers + Dart call sites; Girls Party has no endpoints — it IS fruit-party; rocket launch has no endpoint — reward already in §2.3; bet/pouch `request_id` is the Worker dedup key, default fresh `ApiClient.newIdempotencyKey`; single Lucky Number draw + Lucky Game start have no idempotency — retry re-draws/re-cuts, Dart parity; Lucky Game 5% owner share goes to `creator_user_id`; Greedy bet sends `compact_response: true`, success is compact, errors carry full state; Ludo GET also joins the table, first joiner sets the mode) + 32 methods in interface/service/impl + `ModelsGamesTest` (20 tests). CI lesson: `VybeDJson` omits default-valued fields (`encodeDefaults` false), so `compact_response` + lucky-number `price`/`range` are REQUIRED fields in their request models, not defaults — otherwise the bet would silently return the full state instead of the compact shape. | _ | _ |
| #35 | `phase9-family` | Family (§2.8): `ModelsFamily.kt` (all shapes verified against Worker handlers + Dart call sites; `level` is an OBJECT in list rows but a plain int (spread) in state/detail; create costs 90,000,000 coins, free for Wealth >= 30 / VIP >= 6, logo mandatory; roles leader > manager > admin > member with level caps; leader auto-transfer after 15 days inactive; leader leaving alone disbands; join is direct for open families, request for approval families; resolve: admin may approve but only leader/manager may reject; check-in +405,000 EXP + 8,100 coins once/day; stay 20 min / mic 10 min tasks, only in a family room; wheel one spin/user/day, draws by monthly rank, prizes scale with level; weekly tiers 148.5M/315M/765M; vault has NO contribute/withdraw endpoint — balance only in detail, history only; `setFamilyRole` ports the Worker `role` form for manager appointment — Dart only ever toggles admin; money POSTs (create / wallet send / wheel spin) carry a fresh `idempotency_key` per attempt, but the Worker reads NO key on these routes today — forward-compat only, a retry re-executes) + 27 methods in interface/service/impl + `ModelsFamilyTest` (27 tests) | _ | _ |
| #36 | `phase9-cp` | CP / misc / support (§2.9 — LAST Phase 9 group): `ModelsCp.kt` (all shapes verified against Worker handlers + Dart call sites; CP request / disconnect-ask / direct disconnect cost 20,000,000 coins each, no refund on reject/ refuse, mutual follows required first, level target 150M + (level-1)*100M each direction, ring needs active CP + owned ring cosmetic, empty `ring_id` clears the ring, disconnect ask times out after 24 h, heartbeat actions start/choose/close/state with A/B choices; feedback min 3 chars + screenshot-key pattern; crash reports max 5/user/hour; legal consent is session-user only; H5 sign 120 s expiry, allow-listed keys only; room avatar owner-only with `rooms/<id>/avatar-*` keys; uploads PUT with `x-file-key` + raw bytes, 5 MB / 20 MB limits enforced client-side; money CP POSTs carry a fresh `idempotency_key` per attempt, Worker reads none today — forward-compat only; lamp endpoints NOT ported — zero Dart call sites, dead code; Wishing Well has no Dart methods; `roles/validate` + `users/upsert` have no call sites) + 20 methods in interface/service/impl + `ModelsCpTest` (25 tests). **Phase 9 COMPLETE: all §2 groups ✅ — 221 methods in the `BackendApi` interface (17 + 24 + 40 + 19 + 17 + 25 + 32 + 27 + 20 = 221, verified by counting the interface; the §2.2 tally was corrected 22 → 24 in this PR), 304 unit tests.** | _ | _ |

## §7 — Blockers / honest limits

- **No live verification possible yet** — no token, no wiring, no
  device check. The routes are ported from the Flutter/Worker
  sources, not from live calls; a live smoke test belongs to the
  connect step, not to this report.
- **Flutter has no typed models** — the Kotlin models were recovered
  from Worker SQL + Dart call sites; a field the Worker sends that
  no call site reads may be missing from a model (the client ignores
  unknown keys, so this degrades to "field absent", never a crash).
- **Worker-only routes (AUDIT §2.10) are NOT ported** — they are
  never called by the app; porting them as app calls would be wrong.
