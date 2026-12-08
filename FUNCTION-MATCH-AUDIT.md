# FUNCTION-MATCH-AUDIT.md — VybeD Flutter vs VybeD Native Kotlin (function-by-function)

**Order:** Mr. Wrong, 2026-12-08 ~14:59 IST — "Bol diyo har funtions ko vybed se mila lega ki sab hain ya nhi"
**Date:** 2026-12-08 (audit completed ~15:20 IST)
**Coordinator:** subagent `6b98836f` — 7 read-only child agents, one per area. No files changed by the audit itself, no git, no builds, no live connection.
**Flutter reference (read-only):** `~/workspace/vybed-work/apps/mobile/lib/` (+ base audits `AUDIT-partA/B/C`)
**Native:** `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/`
**Status key:** PRESENT = native equivalent exists and behaves the same · PARTIAL = exists but a material part is missing (most often: UI exists local-only, matching `BackendApi` endpoint never called) · MISSING = no equivalent found by grep.

## Grand totals — 886 rows (regex recount, Batch 3, 2026-12-08 ~18:45 IST)

**Batch 3 recount (2026-12-08 ~18:45 IST):** 15 rows flipped MISSING/PARTIAL → PRESENT (11 MISSING, 4 PARTIAL — each verified against Flutter `family_rules.dart` / `vip_policy.dart` / `vip_visual_assets.dart` or Worker `family_rules.js`, values compared, not eyeballed). Counts here are a regex recount of `| STATUS |` cells in this file, excluding 2 header lines: **886 data rows — PRESENT 299 (33.7%) · PARTIAL 355 (40.1%) · MISSING 231 (26.1%) · NOT IN APP 1** (the Treasury row; §7). Per-section deltas vs Batch 2: §5 +13 PRESENT (45→58), §6 +2 PRESENT (25→27). **Batch 2 recount (2026-12-08 ~18:30 IST):** 60 rows flipped MISSING/PARTIAL → PRESENT (git diff shows exactly 60 added `PRESENT` lines). Counts here are a regex recount of `| STATUS |` cells in this file, excluding 2 header lines: **886 data rows — PRESENT 284 (32.0%) · PARTIAL 359 (40.5%) · MISSING 242 (27.3%) · NOT IN APP 1** (the Treasury row; §7). The audit-time recorded total was 889 (226/370/293); the regex recount of HEAD already found 886 data rows (224/369/292 + 1 NOT IN APP) — a pre-existing 3-row method gap, mostly in §4 (its own subtotal table says 209 rows, the grand table said 215, regex finds 212) and §5/§6/§7 baselines (recorded PRESENT counts there are 1–3 higher than the regex recount of HEAD). The 60 flips are exact; the gap is in the original counting, not in the flips. Per-section deltas vs audit time: §1 +8 PRESENT (13→21), §2 +1 (14→15), §3 +16 (20→36), §4 +5 (73→78 regex baseline), §5 +10 (35→45 regex baseline), §6 +7 (18→25 regex baseline), §7 +13 (51→64 regex baseline).

| Area | Rows | PRESENT | PARTIAL | MISSING |
|---|---|---|---|---|
| §1 Party / Discover / Search | 78 | 21 | 32 | 25 |
| §2 Room core — seats / chat / voice / lifecycle / entry | 100 | 15 | 49 | 36 |
| §3 Message / DM / Calls / Notifications | 84 | 36 | 24 | 24 |
| §4 Gifts catalogue / Games / VIP / Store / Rankings / Rocket / shared widgets | 212 | 78 | 70 | 64 |
| §5 Family / CP / Social | 171 | 58 | 78 | 35 |
| §6 Login / Me / Profile / Settings / Wallet / Economy | 103 | 27 | 45 | 31 |
| §7 Room gifts / BGM / KTV / Room tools / owner / admin / in-room games | 138 | 64 | 57 | 16 |
| **TOTAL** | **886** | **299 (33.7%)** | **355 (40.1%)** | **231 (26.1%)** |

**Totals correction (coordinator recount):** the 7 child agents' own subtotal lines summed to 878 (218/373/287), but a recount of the status cells actually present in this file's tables gives **889 (226/370/293)** — §4's table holds 215 rows (not 209), §5's holds 171 (not 168), §7's holds 138 (not 136), §6's holds 103 rows with one row's status as MISSING where its subtotal line said PARTIAL (21/47/35, not 21/48/34). The recount above is authoritative; the children's per-section subtotal lines are left as written and the difference is recorded here, not hidden.

## The one pattern behind almost every PARTIAL

Native UI exists but runs **local-only**: `BackendApi.kt` (ready-only client) has the endpoints, but the UI never calls them. Verified by grep in every area — e.g. `RoomViewModel.kt`/`RoomScreen.kt` contain **zero** `BackendApi` references; Family/CP/Social screens contain **zero** `BackendApi.` calls; Message UI has **zero** call sites outside `BackendApi.kt` itself; `AgoraVoiceEngine`/`VoiceSession`/`LiveSocket`/`LivePolls` have **zero** call sites outside their own files. Wiring the UI to the ready-only client (a connect-time step, NOT done here) is what moves most PARTIAL rows to PRESENT. No live connection is claimed anywhere in this audit.

## API-client dimension (coordinator-verified directly)

Flutter `infra/backend_api.dart` = **230 methods** vs native `data/api/BackendApi.kt` = **221 `suspend fun`s** — **215 exact-name matches**. (Correction, Batch 1, 2026-12-08: audit likhta tha 222 — parse se 221 nikla; dono `FakeBackendApi` copies me exactly 221 overrides hain, jo interface se match karte hain.) The other 15 are fully accounted for: `googleAuthConfig`→`authConfig`, `profileVisitors`→`profileVisitorsSummary`, `roomMessages`→`RoomMessagesResponse`, `*Result` wrappers intentionally dropped (native calls endpoints directly, documented in `ModelsCp.kt`), Aladdin lamp methods have ZERO Dart call sites (dead code, intentionally absent), `_json` is a private helper. **Effectively 230/230 covered — the API client is the strongest asset of the native app.**

## What is NOT in this audit (build status)

- **BUILD has not started.** Per sequencing: audit first (this file), build only after the consolidated-check PR merges (PR #43 was still OPEN at audit time, head `b28bb1df`, CI run 48030301532 in progress; follow-up agent `a409e8cd` handling it). One PR at a time; do not collide.
- **Phone verification** is still the biggest gap overall (no screen has run on a phone); backend connect, release signing, `google-services.json`, UI tests compile-only — all still pending per `FINAL-100-CHECK.md`.
- **Do NOT tell Mr. Wrong the app is 100% ready** until phone verification + his own check happen.

---

# §1 — Party / Discover / Search (child `d69ebec0`)

**Scope verified read-only, by grep + file reads. Flutter:** `~/workspace/vybed-work/apps/mobile/lib/screens/home_shell.dart` (3,381 lines), `global_search_screen.dart` (225 lines), plus `ranking_screen.dart` and `widgets/top_front_pill.dart` where referenced. **Native:** `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/ui/{home,party,discover}/` + `data/api/BackendApi.kt` + `ModelsUsers.kt`. Login skipped per task. Base audit Part A §4–5 reused, not redone.

**Headline:** the Party/Discover *shell* exists in native, but almost everything underneath is local placeholder data. The API client is ready (listRooms, search, followedRooms, activeBanners, familyList, createRoom, uploadImage, cpState/cpRespond, inviteSummary, signH5Page all exist in `BackendApi.kt`), but **PartyViewModel / PartyScreen / DiscoverScreen never call it** — rooms come from hardcoded `placeholderRooms()` (`RoomItem.kt:71`), recents/followings from seeded id lists, banners from a hardcoded 5-item list. Native `AppState` has no `refreshRooms`/`refreshInbox`/`rooms`/`messages` at all (only `refreshWallet()`).

**Two corrections to the brief:** (1) Flutter Discover has **no chips** — the "chips" in the brief are the Popular/New chips on the Party page; native Discover's All/Live/Voice/Music/Games chips are a native-only extra. (2) Flutter global search returns **rooms + users only** — there is no families section in `global_search_screen.dart` either.

## Full table

Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note
---|---|---|---|---|---
`HomeShell` widget + build (Scaffold, 4 tabs) | home_shell.dart:30 | `HomeShell` | ui/home/HomeShell.kt:97 | PARTIAL | 5 tabs (Family added, deliberate correction) + no PageView swipe; shell/nav present
PageView left-right swipe between tabs | home_shell.dart:575 | — | HomeShell.kt:90 (doc: "NOT reproduced") | MISSING | Tabs switch by tap only
`_selectMainTab` | home_shell.dart:145 | tab `onClick` → `navGuard.tryNavigate { selectedTab = index }` | HomeShell.kt:190 | PARTIAL | Tap path works; swipe path absent; no per-tab refresh call
`_refreshMainTab` (tab 0/1 refreshRooms, 2 refreshInbox, 3 wallet+VIP+ID+cosmetics) | home_shell.dart:120 | `LaunchedEffect { appState.refreshWallet() }` only | HomeShell.kt:149 | PARTIAL | No per-tab refresh; native AppState has no refreshRooms/refreshInbox
`initState` post-frame scheduling (weekly/VIP/welcome/invite/CP) | home_shell.dart:70 | — | — | MISSING | No scheduling in native HomeShell at all
`_weeklyStateChanged` | home_shell.dart:164 | — | — | MISSING | No listener / re-schedule hook
`_scheduleWeeklySignIn` + `_showWeeklySignInDialog` (H5 weekly-signin + Flutter fallback) | home_shell.dart:171,194 | `WeeklySignInScreen` standalone only | ui/me/WeeklySignInScreen.kt:88 | MISSING | Never auto-shown; `BackendApi.signH5Page` (BackendApi.kt:1107) ready-only, unused here
`_scheduleInviteCodePrompt` + `_showInviteCodePrompt` (7-digit code, 48h window) | home_shell.dart:250,291 | — | — | MISSING | `BackendApi.inviteSummary` (571) / `bindInvitationCode` (577) ready-only, unused
`_scheduleVipDailyReward` + `_showVipDailyRewardDialog` (VIP5+) | home_shell.dart:393,417 | — | — | MISSING | No daily-reward trigger anywhere in shell
`_scheduleWelcomePack` + `_showWelcomePackDialog` (500k coins + VIP1 trial) | home_shell.dart:431,454 | `WeeklyRewardsPopup` (Family weekly — different feature) | HomeShell.kt:121 | MISSING | Welcome pack never shown
`_checkCpInvite` (30s poll, Accept/Reject dialog, `cpRespond`) | home_shell.dart:470 | — | — | MISSING | `BackendApi.cpState` (994) / `cpRespond` (1010) ready-only, unused in shell
`didChangeAppLifecycleState` resumed → CP check | home_shell.dart:91 | — | — | MISSING | No lifecycle observer in native HomeShell
`didUpdateWidget` re-subscribe + reschedule | home_shell.dart:98 | — | — | MISSING | Single AppState instance, no equivalent
`dispose` (cancel timer/controller, remove observer/listener) | home_shell.dart:112 | — | — | PARTIAL | Nothing to dispose (no timer/controller/observer exists natively)
Bottom nav: 4 tabs, 50% gradient bar, gold top border, glow icons | home_shell.dart:600 | `NavigationBar`, 5 tabs, exact gradient colours | HomeShell.kt:150 | PARTIAL | 5th Family tab added; glow icon replaced by gold-tint on select
`_anyDialogOpen` anti-stack guard | home_shell.dart:64 | — | — | MISSING | No dialog-stacking guard (no dialogs to stack)
`MinimizedRoomBubble` widget (82px circle) | home_shell.dart:688 | `MinimizedRoomBubble` (pill row) | ui/home/MinimizedRoomBubble.kt:47 | PARTIAL | Pill with name+online text, not an 82px circle
Bubble tap → resume room | home_shell.dart:760 | `onResume` → `openRoom = minimized` | HomeShell.kt:367 | PRESENT | —
Bubble drag reposition + `_clampPosition` | home_shell.dart:712 | — (fixed `BottomEnd`, 16dp/96dp) | HomeShell.kt:361 | MISSING | Not draggable
`_closeRoom` + closing spinner | home_shell.dart:719 | X → `onLeave` (local clear) | MinimizedRoomBubble.kt:47 | PARTIAL | Leaves locally; no server close, no spinner/closing state
Bubble avatar image (network, auth headers) | home_shell.dart:790 | `UserAvatar(imageUrl = null)` initial tile | MinimizedRoomBubble.kt:47 | PARTIAL | Initial-letter tile only, no avatar URL wired
Bubble gold ring (3px) + name/online | home_shell.dart:760 | 2dp gold border pill, name + "N online" | MinimizedRoomBubble.kt:47 | PARTIAL | Border present, shape/content layout differs
`_topTabs` Mine/Party/Events + gold underline (22px) | home_shell.dart:1575 | `PartyInnerTabs` | ui/party/PartyScreen.kt:313 | PRESENT | Labels, order, 22dp gold underline match
Top-row leaderboard button → rankings | home_shell.dart:1610 | — | — | MISSING | No leaderboard button in Party top row; rankings only via banner/pill
Top-row notifications bell | home_shell.dart:1620 | Bell in HomeShell slim top bar | HomeShell.kt:272 | PARTIAL | Moved out of Party top row to shell-wide bar (bell only; leaderboard/search not moved)
Top-row search button → Discover tab | home_shell.dart:1630 | `onSelectTab` param exists, no button | PartyScreen.kt:142 | MISSING | Discover reachable only via bottom tab / Navigator banner
`_refreshPartyTab` per-tab (Mine: rooms+followed; Party: +banners+topFamilies; Events: VIP+cosmetics) | home_shell.dart:934 | `PartyViewModel.refresh()` single path | PartyViewModel.kt:107 | PARTIAL | One local refresh; no per-tab branches, no server calls
`_buildHomeMinePage` My room 190px card / "Create my room" | home_shell.dart:1665 | `MineTab` | PartyScreen.kt:482 | PRESENT | 190dp card, "Create my room" + "Your own room will appear here."
My room shows `owned.first` only | home_shell.dart:1700 | Shows ALL `myRooms` in LazyRow | PartyScreen.kt:482 | PARTIAL | Multiple owned rooms shown; Flutter shows first only
Recents 120px cards + rank + "Clear recents" | home_shell.dart:1720 | `MineTab` Recents, 120dp, "#n" text rank, Clear button | PartyScreen.kt:482 | PARTIAL | Rank is "#n" text, not a rank-badge circle; cards are RoomCard, not TopRoomCard
`_openRoom` records recent (cap 4, online-only) | home_shell.dart:1219 | No record-on-open | PartyViewModel.kt:69 | MISSING | Recents are 3 seeded ids (`10000002/03/05`), never updated by visiting a room
My followings 190px cards, one below other | home_shell.dart:1780 | `MineTab` followings, 190dp | PartyScreen.kt:482 | PARTIAL | Layout matches; source is a local toggle set, not server `followedRooms`
`visibleFollowedRooms` (offline followed rooms kept) | home_shell.dart:1100 | Local list, no offline concept | PartyViewModel.kt:77 | PARTIAL | No offline-room handling; placeholder rooms are all online
`_buildPartyPage` banner carousel (15% height, min 160, 5s auto-slide, dots) | home_shell.dart:1258 | `BannerCarousel` (fixed 160dp, dots, no auto-slide) | PartyScreen.kt:937 | PARTIAL | Dots + tap work; height fixed 160dp not 15%; no 5s auto-slide; no owner banners
`_hasConfiguredWelcomeBanner` / `_hasConfiguredOfficialBanner` suppression | home_shell.dart:880 | — | — | MISSING | Built-in WELCOME/OFFICIAL always shown
`_loadBanners` / `activeBanners` + `_OwnerBannerCard` | home_shell.dart:1031,2720 | — | — | MISSING | `BackendApi.activeBanners` (379) ready-only, unused; no owner-banner UI
`_openOwnerBanner` routing (welcome/official/`room:`/rankings/discover/https) | home_shell.dart:1060 | Fixed 5-page map only | PartyScreen.kt:937 | MISSING | No `room:`/https/external-link handling
`_BuiltInBannerCard` WELCOME / OFFICIAL (badge/title/subtitle/icon) | home_shell.dart:2344 | `BannerItem` WELCOME/OFFICIAL in carousel | PartyScreen.kt:896 | PARTIAL | Text/icon present; no 90px logo circle or accent ring
`_PromoCard` ROYAL PARTY / WEEKLY STAR / THE GREAT NAVIGATOR | home_shell.dart:2815 | Same 3 as `BannerItem`s | PartyScreen.kt:896 | PRESENT | Titles, subtitles, taps (rankings ×2, Discover) match
Top Rooms pill (gold, top-3 room avatars) | home_shell.dart:1400 | `TopFrontPills` gold pill, icon only | PartyScreen.kt:1044 | PARTIAL | Gradient/label/tap→Rankings present; no avatar URLs shown
Top Family pill (purple, top-3 leader avatars) | home_shell.dart:1420 | `TopFrontPills` purple pill, icon only | PartyScreen.kt:1044 | PARTIAL | Gradient/label/tap→TopFamilies present; no leader avatars
`_loadTopFamilies` (`familyList`, EXP DESC) | home_shell.dart:961 | — | — | MISSING | Never called; `BackendApi.familyList` (868) ready-only, unused
`_topRoomAvatarKeys` (online DESC, id DESC, top 3) | home_shell.dart:984 | — | — | MISSING | No such computation; placeholder list unsorted in ViewModel
Popular/New ChoiceChips + "N rooms" count | home_shell.dart:1432 | FilterChips + "N rooms" | PartyScreen.kt:452 | PRESENT | Sort online DESC / id DESC matches
`_RoomCard` (avatar, name, online badge, VIP badge, owner) | home_shell.dart:2877 | `RoomCard` | PartyScreen.kt:1123 | PARTIAL | Name/online-dot/VIP+/owner all present; avatar is initial tile, no network image
`_roomFallback` initial-letter tile | home_shell.dart:3010 | `UserAvatar` initial tile | PartyScreen.kt:1123 | PRESENT | —
`_TopRoomCard` (60px gradient-ring avatar + rank badge) | home_shell.dart:2232 | Not used (recents use `RoomCard` + "#n" text) | PartyScreen.kt:482 | PARTIAL | Rank display exists as text; gradient-ring avatar card absent
`_PartyPanel` / `_PartyGlowIcon` shared styling | home_shell.dart:2140,2188 | `VybeDColors.PurpleCard` + plain icons | PartyScreen.kt | PARTIAL | Dark panels present; no gradient panel / glow-icon component
`_openRankings` (`RankingScreen`, initialTab 0/1, returns picked room) | home_shell.dart:1104 | `RankingsScreen` (Room ranking only) | ui/party/RankingsScreen.kt:97 | PARTIAL | Room ranking + Daily/Weekly/Monthly periods exist, but scores are invented local formulas and Send-gifts/Charm/Game tabs (ranking_screen.dart:23) + server rows are absent
`_openRoom` + banner-result chaining (pop with room id → open it) | home_shell.dart:1219 | `onOpenRoom` only | HomeShell.kt:310 | PARTIAL | Opening works; no pop-with-target-room-id chaining
`_createRoom` (refresh first, reopen owned room, else sheet) | home_shell.dart:1120 | `createRoomLocal` only | PartyViewModel.kt:143 | PARTIAL | No refresh-before-decide, no owned-room reopen; `BackendApi.createRoom` (132) ready-only, unused
`_CreateRoomSheet` title field + `_submit` empty-name validation | home_shell.dart:3062,3155 | `CreateRoomSheet` + empty-name notice | PartyScreen.kt:1297 | PRESENT | —
`_pickPhoto` Gallery/Camera, JPG/PNG/WebP, 70%, 768px | home_shell.dart:3098 | "Add room photo" button → notice only | PartyScreen.kt:1297 | MISSING | Photo picker not implemented (TODO in code)
Room-type chips voice/game/live | home_shell.dart:3255 | Hardcoded `"voice"`, label "Room mode: Voice room" | PartyScreen.kt:1297 | MISSING | No room-type selector
Party-mode chips Friends-making / Event hosting | home_shell.dart:3285 | Free-text field, default "Friends-making Party" | PartyScreen.kt:1297 | PARTIAL | Value storable, but not the 2-chip picker
Seat-count chips 8..maxSeats (VIP-capped) | home_shell.dart:3315 | Stepper 8–42 | PartyScreen.kt:1297 | PARTIAL | Range 8–42 present; max hardcoded 42, no VIP-based `maxRoomSeats` cap
VIP-only chips Everyone/VIP1+/VIP5+, gated VIP10+ (`canMakeVipOnly`) | home_shell.dart:3345 | Same 3 chips, `vipLevel >= 10` gate + hint | PartyScreen.kt:1297 | PRESENT | —
Avatar upload on create (`uploadImage` + `setRoomAvatar`) | home_shell.dart:1160 | — | — | MISSING | `BackendApi.uploadImage` (1123) / `setRoomAvatar` (1114) ready-only, unused
`_showHomeNotifications` sheet (62% height, title, empty state) | home_shell.dart:1503 | `NotificationSheet` (0.62f, title, empty state) | ui/home/NotificationSheet.kt:66 | PRESENT | Height, title, "No notifications yet" match
Notification rows from `state.messages` + unread badge + tap → Message tab | home_shell.dart:1503 | Rows from seeded local `NotificationStore`, badge + tap → Message | NotificationSheet.kt:66,135; NotificationStore.kt:133,180 | PARTIAL | UI matches; source is local seed data, not the live DM inbox
Bell unread badge on top bar | home_shell.dart:1620 | Badge ("9+") on bell | HomeShell.kt:272 | PRESENT | —
`_DiscoverHome` title + light-glass background | home_shell.dart:1981 | `DiscoverScreen`, title present | ui/discover/DiscoverScreen.kt:85 | PARTIAL | Title present; background is dark purple, not light-glass FamilyBackground
Discover inline search (name / room-number / owner, online DESC) | home_shell.dart:1995 | Local filter, name/owner only | DiscoverScreen.kt:85 | PARTIAL | No room-number/ID match; no online-desc sort in Discover (list keeps ViewModel order)
Discover search icon button → `GlobalSearchScreen` | home_shell.dart:2035 | `IconButton(Search)` opens overlay | ui/discover/DiscoverScreen.kt | PRESENT | Batch 2: search button opens the global search overlay.
"Trending now" top-5 strip (158h, 150w cards) | home_shell.dart:2080 | — | — | MISSING | No trending strip in native Discover
"Rooms for you" 190h room cards | home_shell.dart:2115 | Compact `DiscoverRoomRow` list rows | DiscoverScreen.kt:385 | PARTIAL | Same rooms, different presentation (rows, not 190dp cards)
Discover pull-to-refresh | home_shell.dart:2030 | `PullToRefreshBox` → `PartyViewModel.refresh()` | DiscoverScreen.kt:85 | PRESENT | —
`GlobalSearchScreen` (scaffold + autofocus field) | global_search_screen.dart:11 | `GlobalSearchScreen` | ui/search/GlobalSearchScreen.kt | PRESENT | Batch 2: screen built (b2-search) + wired from Discover (batch2-local).
`_onQueryChanged` 350ms debounce, min 2 chars | global_search_screen.dart:40 | `GlobalSearchScreen` debounce | ui/search/GlobalSearchScreen.kt | PRESENT | Batch 2: 350ms debounce, min 2 chars.
`_runSearch` via `backend.search` | global_search_screen.dart:58 | `PartyViewModel.searchGlobal` | ui/party/PartyViewModel.kt | PRESENT | Batch 2: server `search` when connected, local room filter when disconnected.
Rooms results (avatar, name, "ID n · N online", VIP lock) | global_search_screen.dart:165 | `GlobalSearchScreen` rooms section | ui/search/GlobalSearchScreen.kt | PRESENT | Batch 2: room rows from `SearchResponse.rooms` (server) or local filter.
Users results (avatar, name, public ID, VIP level) | global_search_screen.dart:195 | `GlobalSearchScreen` users section | ui/search/GlobalSearchScreen.kt | PRESENT | Batch 2: user rows from `SearchResponse.users`.
Families results | — | — | — | MISSING | Note: Flutter itself has no families section (rooms + users only); brief overstated this
`_openRoom` from search result | global_search_screen.dart:92 | `onOpenRoom` → `toRoomItem()` | ui/discover/DiscoverScreen.kt | PRESENT | Batch 2: opens the room via HomeShell.
`_openUser` → `PublicProfileScreen` | global_search_screen.dart:100 | `PublicProfileHost` | ui/profile/PublicProfileScreen.kt | PRESENT | Batch 2: opens the public profile (server fetch when connected, local row data otherwise).
`_WelcomeInfoPage` | home_shell.dart:2494 | `WelcomeScreen` | ui/party/WelcomeScreen.kt:58 | PRESENT | Logo (launcher icon), "WELCOME TO VYBED", "Voice • Chat • Vibe", intro panel
`_OfficialInfoPage` + `_OfficialDetailPlaceholder` ×2 | home_shell.dart:2567,2637 | `OfficialInfoScreen` + `OfficialDetailRow` | ui/party/OfficialInfoScreen.kt:59,167 | PRESENT | Both rows (Contact Number / ID Number, "Coming soon") + note match
`_VybeDLogo` (logo in ring) | home_shell.dart:2687 | Launcher-icon image in gold ring (Welcome/Official only) | WelcomeScreen.kt:97 | PARTIAL | Logo shown on info pages; no shared component, banner cards don't use it

**Totals (78 rows): PRESENT 13 · PARTIAL 32 · MISSING 33**

**Native-only extras (not counted):** Discover category chips All/Live/Voice/Music/Games (`DiscoverScreen.kt:349`) — Flutter Discover has no chips. Discover search history, last 5 persisted in SharedPreferences (`DiscoverScreen.kt:112,116`). Events tab has a 4th card, "Royal Events" (Flutter has 3); all 4 native event taps open H5 placeholder URLs (`example.com/vybed-h5/...`) instead of Flutter's real targets (CpRankingScreen / H5 VIP / TopFamiliesScreen).

**Key gaps (priority order):** 1. No server wiring in Party/Discover at all — UI runs on `placeholderRooms()` + seeded ids. 2. Global search screen entirely absent. 3. HomeShell launch-time behaviours absent (weekly sign-in, VIP daily reward, welcome pack, invite-code prompt, 30s CP-invite poll). 4. Banner system absent (no owner banners, no `room:`/https routing, no 5s auto-slide, no 15% height rule). 5. Create-room sheet incomplete (no photo picker, no voice/game/live type, free-text party mode, seat max not VIP-capped, no server create). 6. Recents never recorded. 7. Minimized bubble not draggable, not circular.

---

# §2 — Room core: seats / chat / voice / lifecycle / entry (child `cd658726`)

**Scope:** read-only audit, no files changed, no git/build. Flutter: `~/workspace/vybed-work/apps/mobile/lib/screens/room_screen.dart` (17,009 lines) + `room/seat_layout.dart`, `core/seat_policy.dart`, `room/room_models.dart`, `utils/room_kick_tracker.dart`, `infra/agora_rtc.dart`, `infra/local_message_cache.dart`, `widgets/mention_autocomplete.dart`, `widgets/top_room_banner.dart`. Native: `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/` (RoomScreen.kt 1,216 lines, RoomViewModel.kt 1,759 lines, SeatManageSheet.kt, RoomAdminSheet.kt, RoomOwnerPanel.kt, RoomSettingsSheet.kt, ServerErrorMap.kt, GhostRoomGuard.kt, UserDedup.kt, data/voice/, data/live/, data/api/BackendApi.kt). Base audit reused: `AUDIT-partA-flutter-ui.md` §6.

**Headline finding (verified by grep):** `RoomViewModel.kt` and `RoomScreen.kt` contain **zero** references to `BackendApi` — every server-side seat/chat/voice/lifecycle function below that is marked PRESENT is present **only as a ready-only API-client method**, never called from room code. Likewise `AgoraVoiceEngine`/`VoiceSession`/`LiveSocket`/`LivePolls` have **zero** call sites outside their own files. `GhostRoomGuard.kt` and `ServerErrorMap.kt` exist as pure functions whose own headers state they are **not wired** into any ViewModel. Native room behaviour today is therefore local-placeholder state; the table marks that explicitly in each gap note.

## 1. Seats

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 1 | `seatSizeTierForCount` (57/48/40px) | `room/seat_layout.dart:7` | `seatSizeDp` | `ui/room/RoomScreen.kt:1076` | PRESENT | Exact tiers reproduced: ≤12→57dp, ≤24→48dp, else 40dp. |
| 2 | `SeatLayoutSpec.forCount` / `rows` / `columns` / `rowLengths` / `rangeForRow` / `seatDiameter` / `preferredHeight` | `room/seat_layout.dart:13` | `SeatGrid` (`LazyVerticalGrid`, `GridCells.Adaptive`) | `ui/room/RoomScreen.kt:942` | PARTIAL | Sizes present; 2–7-row math, `rowLengths`/`rangeForRow` distribution and width-derived diameter/height not ported — adaptive grid only approximates layout. |
| 3 | `normalizeSeatCount` / `rowsForSeatCount` / `isSupportedSeatCount` (8–42, 1-by-1) | `core/seat_policy.dart:1` | `setSeatCount` + stepper (8–42) | `ui/room/RoomViewModel.kt:1082`, `ui/room/RoomSettingsSheet.kt:172` | PARTIAL | 1-by-1 stepper clamped 8–42 present; no supported-count list, no nearest-count normalisation, no `rowsForSeatCount`. |
| 4 | `MicState` enum (offSeat/muted/live/banned) | `room/room_models.dart:1` | `mutedUserIds` / `bannedUserIds` + mic badge | `ui/room/RoomViewModel.kt:124`, `ui/room/RoomScreen.kt:1153` | PARTIAL | No single seat-state enum; offSeat/muted/live/banned not modelled as one state and live/speaking state is absent. |
| 5 | `RoomSeat` model (index/user/locked/roomMuted) | `room/room_models.dart:6` | `seatedUserIds: Set<String>` + `SeatTile` | `ui/room/RoomViewModel.kt:90`, `ui/room/RoomScreen.kt:1083` | PARTIAL | No per-seat model; seats are a positional sorted id list, so locked/room-muted are separate sets, not seat attributes. |
| 6 | `_loadRoomMembers` | `screens/room_screen.dart:515` | `BackendApi.roomMembers` | `data/api/BackendApi.kt:143` | PRESENT | API-client method present; RoomViewModel never calls it — members are local placeholders only. |
| 7 | `_applyRoomMembers` (map rows→seats, arrivals, token refresh on seat change) | `screens/room_screen.dart:541` | — (none) | — | MISSING | No member-list→seat apply, no arrival detection, no token refresh on seat change. |
| 8 | `_seatMemberIsAdmin` | `screens/room_screen.dart:3362` | `adminUserIds` set | `ui/room/RoomViewModel.kt:125` | PARTIAL | Admin set exists, but no per-member admin check and no admin tag rendered on any seat tile. |
| 9 | `_canModerateSeatMember` | `screens/room_screen.dart:3367` | `canManageRoom` (owner \|\| admin) | `ui/room/RoomViewModel.kt:1744` | PRESENT | Same owner-or-admin moderation gate. |
| 10 | `_takeSeatDirect` (server join, 409 `seat_locked` → "This seat is locked.") | `screens/room_screen.dart:5711` | `tryTakeSeat` + `seatJoinResult` | `ui/room/RoomViewModel.kt:666`, `ui/room/UserDedup.kt:95` | PARTIAL | Local checked join only; no `setSeat` server call and no 409 handling in the VM (`ServerErrorMap.kt` exists but is unwired). |
| 11 | `_handleUserSeatTap` | `screens/room_screen.dart:5755` | `onSeatTap` | `ui/room/RoomScreen.kt:253` | PARTIAL | Local tap routing only; no server join and no password/blocked/VIP-only error branches. |
| 12 | `_tapSeat` | `screens/room_screen.dart:5801` | `onSeatTap` | `ui/room/RoomScreen.kt:253` | PARTIAL | Own-seat stand-up / occupied→admin-sheet / locked-notice routing present locally; no server call. |
| 13 | `_leaveMySeat` | `screens/room_screen.dart:3376` | `standUp` | `ui/room/RoomViewModel.kt:684` | PARTIAL | Local-only removal from seated set; no `setSeat(null)` server call and no mic unpublish. |
| 14 | `_showMySeatLeavePanel` | `screens/room_screen.dart:3429` | — (none) | — | MISSING | No leave-seat panel/sheet; standing up is only via tapping one's own seat. |
| 15 | `_showSeatControls` (seat_lock action, kick/mute/ban/admin) | `screens/room_screen.dart:7994` | `SeatManageSheet` + `RoomAdminSheet` | `ui/room/RoomScreen.kt:825`, `ui/room/RoomAdminSheet.kt:52` | PARTIAL | Lock/requests/invite UI present, moderation split into AdminSheet; no `setRoomControl` `seat_lock` server action. |
| 16 | `_showMicRequests` (seat-request list) | `screens/room_screen.dart:7867` | `SeatManageSheet` requests list | `ui/room/SeatManageSheet.kt:74` | PARTIAL | Approve/decline exist locally; no server seat-request list load and no listener-side request flow. |
| 17 | `_maybeShowSeatInvite` (incoming seat invite) | `screens/room_screen.dart:2491` | `inviteToSeat` | `ui/room/RoomViewModel.kt:1296` | PARTIAL | Local invite-list add only; no `setRoomControl` `seat_invite` server call and no incoming-invite dialog for the invitee. |
| 18 | `_inviteMemberToMic` (free-seat picker + invite) | `screens/room_screen.dart:6245` | `inviteToSeat` | `ui/room/RoomViewModel.kt:1296` | PARTIAL | No free-seat picker and no server invite; local list add only. |
| 19 | `_inviteOffSeatMemberToSeat` | `screens/room_screen.dart:6319` | `inviteToSeat` | `ui/room/RoomViewModel.kt:1296` | PARTIAL | No seat picker or occupied/locked server-side checks; local list add only. |
| 20 | `_removeRoomMember` (kick / ban flag) | `screens/room_screen.dart:5918` | `kickUser` / `banUser` + `BackendApi.removeRoomMember` | `ui/room/RoomViewModel.kt:1146,1163`, `data/api/BackendApi.kt:259` | PARTIAL | Local kick/ban plus API method present; VM never calls the API. |
| 21 | `_setRoomAdmin` | `screens/room_screen.dart:5939` | `toggleAdmin` + `BackendApi.setRoomAdmin` | `ui/room/RoomViewModel.kt:1257`, `data/api/BackendApi.kt:256` | PARTIAL | Local admin toggle plus API method present; VM never calls the API. |
| 22 | `_setChatBan` | `screens/room_screen.dart:8190` | `BackendApi.setRoomControl` (`banned` param) | `data/api/BackendApi.kt:265` | PARTIAL | Only the API `banned` parameter exists; no VM function and no chat-ban UI anywhere in native. |
| 23 | Seat lock via controls (`seat_lock`, `lockedSeats` set) | `screens/room_screen.dart:8041` | `toggleSeatLock` | `ui/room/RoomViewModel.kt:1270`, `ui/room/SeatManageSheet.kt:191` | PARTIAL | Local lock toggle + locked rendering present; no `setRoomControl` server call and no 409 lock handling. |
| 24 | `_showSeatCountSelector` | `screens/room_screen.dart:9005` | `stepperRow` seat-count stepper | `ui/room/RoomSettingsSheet.kt:172` | PARTIAL | 1-by-1 stepper (8–42) present; no dedicated seat-count selector dialog and no server save. |
| 25 | `_saveRoomConfiguration` | `screens/room_screen.dart:8984` | `setSeatCount` / `setRoomName` / `setRoomMode` / `setJoinMode` / `setTheme` | `ui/room/RoomViewModel.kt:1078–1094` | PARTIAL | Local setters only; no server save call for any configuration field. |
| 26 | `_showSeatReaction` / `_showSeatPandaEmote` / `_syncSeatReactions` | `screens/room_screen.dart:1046,1074,1116` | — (none) | — | MISSING | No seat reactions or panda emotes in native. |
| 27 | `RoomKickTracker.noteFetch` + `decideRoomRemoval` (2 consecutive failures, kick-marker confirm) | `utils/room_kick_tracker.dart:1` | — (none; API `roomKickStatus` only) | `data/api/BackendApi.kt:376` | MISSING | No failure-count tracker and no removal-decision logic; only the raw kick-status API method exists, unwired. |
| 28 | `_handleFailedRoomFetch` / `_handleKickedFromRoom` | `screens/room_screen.dart:6969,7015` | — (none) | — | MISSING | No failed-fetch confirmation flow and no "Removed from room" kick dialog. |
| 29 | `_showSeatMemberProfile` / `_openRoomUserProfile` | `screens/room_screen.dart:4693,4721` | `RoomAdminSheet` profile block | `ui/room/RoomAdminSheet.kt:128` | PARTIAL | Local name/UID/mic block only; no full profile card (DP, level, badges, VIP box). |
| 30 | Owner red home + admin blue person tag (seat grid, chat, profile) | `screens/room_screen.dart:3595,5134` | House emoji in AdminSheet only | `ui/room/RoomAdminSheet.kt:91` | PARTIAL | Seat grid (`SeatTile`) and chat lines render no owner/admin icon at all; only the admin sheet shows a house glyph. |

Seats subtotal: PRESENT 3, PARTIAL 22, MISSING 5 (30 rows).

## 2. Chat

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 31 | `_loadRoomMessages` | `screens/room_screen.dart:1188` | `BackendApi.roomMessagesState` | `data/api/BackendApi.kt:319` | PRESENT | API-client method present; RoomViewModel never calls it. |
| 32 | `_applyRoomMessages` (merge + cache save) | `screens/room_screen.dart:1247` | `messages: List<LocalChatMessage>` | `ui/room/RoomViewModel.kt:92` | PARTIAL | Local in-memory list only; no server-row apply and no cache merge. |
| 33 | `_sendInlineMessage` | `screens/room_screen.dart:11580` | `sendMessageLocal` + `BackendApi.sendRoomMessage` | `ui/room/RoomViewModel.kt:692`, `data/api/BackendApi.kt:322` | PARTIAL | Local-only send; API method (incl. `imageKey`) present but never called, and no `content_blocked` handling. |
| 34 | `_onRoomChatTextChanged` (@mention parsing) | `screens/room_screen.dart:11508` | — (none) | `ui/room/RoomScreen.kt:279` | MISSING | Draft is a plain string; no `@` detection or mention-query state. |
| 35 | `_mentionCandidates` / `MentionCandidate` / `MentionSuggestionList` | `screens/room_screen.dart:11534`, `widgets/mention_autocomplete.dart:62,85` | — (none) | — | MISSING | No mention-candidate computation and no suggestion list UI. |
| 36 | `_insertMention` | `screens/room_screen.dart:11570` | — (none) | — | MISSING | No mention insertion (no candidates exist to insert). |
| 37 | `_onRoomChatFocusChanged` (close mention list on focus loss) | `screens/room_screen.dart:11522` | — (none) | — | MISSING | No chat-input focus-change listener at all. |
| 38 | Typing mode (`MediaQuery.viewInsets.bottom > 0`) | `screens/room_screen.dart:12045` | Comment: keyboard opens on touching typing box | `ui/room/RoomScreen.kt:115` | PARTIAL | Default Compose focus behaviour only; no typing-mode layout branch. |
| 39 | `_scrollChatToLatest` | `screens/room_screen.dart:1030` | `RoomChatList` (`LazyColumn`) | `ui/room/RoomScreen.kt:981` | MISSING | List exists but has no auto-scroll-to-latest on new messages. |
| 40 | `_clearRoomChat` (owner instant / admin, server clear) | `screens/room_screen.dart:398` | `clearChat` + `BackendApi.clearRoomChat` | `ui/room/RoomViewModel.kt:1311`, `data/api/BackendApi.kt:325` | PARTIAL | Local clear with owner-or-admin gate plus API present (unwired); admin-visibility nuance (owner still sees) not modelled — one shared list. |
| 41 | `_showChatClearedNote` ("Room chat clear" note at top) | `screens/room_screen.dart:370` | `clearChat` inserts "Room chat cleared." system message | `ui/room/RoomViewModel.kt:1317` | PRESENT | Same cleared-note as a system message. |
| 42 | `LocalMessageCache.load` / `save` / `merge` / `clear` | `infra/local_message_cache.dart:29,61,77,85` | — (none) | — | MISSING | No persistent room-message cache; messages live only in an in-memory StateFlow. |
| 43 | `_roomMessageEventKey` (dedup key) | `screens/room_screen.dart:1172` | `RoomMessageIds` / `LocalChatMessage.id` | `ui/room/RoomViewModel.kt:29,62` | PARTIAL | Stable local ids prevent slot reuse; no server event-key dedup. |
| 44 | `_isRoomGiftAnnouncement` (gift lines in chat) | `screens/room_screen.dart:1183` | — (none) | — | MISSING | Gift events go to the overlay only; no gift-announcement chat lines. |
| 45 | `_showChatMessageOptions` (long-press message options) | `screens/room_screen.dart:5956` | — (none) | `ui/room/RoomScreen.kt:981` | MISSING | Chat list has no long-press/message-options handling. |
| 46 | `_sendRoomImage` | `screens/room_screen.dart:11887` | — (none; API `sendRoomMessage` has `imageKey`) | `data/api/BackendApi.kt:322` | MISSING | No image picker/upload/send in the room; only the API parameter exists. |
| 47 | `_showEmojiPicker` | `screens/room_screen.dart:11680` | `EmojiPanel` (tap appends to draft) | `ui/room/EmojiPanel.kt:47`, `ui/room/RoomScreen.kt:655` | PRESENT | Emoji panel opens from the bottom bar and appends the emoji to the draft. |
| 48 | `_openRoomInbox` | `screens/room_screen.dart:11874` | `RoomMessagesSheet` | `ui/room/RoomScreen.kt:845` | PARTIAL | Sheet exists; inbox/DM wiring behind it not verified in room code. |
| 49 | Chat seen / delivered receipts | — (no such feature in Flutter; grep finds no `delivered`/`read_by`/`seen_by`) | — (none) | — | MISSING | No seen/delivered concept on either side — nothing to match; do not treat as a native gap alone. |
| 50 | `RoomChatSenderHeader` (sender avatar, tag/medal chips) | `widgets/room_chat_sender_header.dart:13` | `ChatBubble` (name + text) | `ui/room/RoomScreen.kt:1018` | PARTIAL | Plain name+text bubble only; no sender avatar, tag chips or medal chips. |

Chat subtotal: PRESENT 3, PARTIAL 7, MISSING 10 (20 rows).

## 3. Voice

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 51 | `AgoraRtcAdapter.join` | `infra/agora_rtc.dart:74` | `AgoraVoiceEngine.join` | `data/voice/AgoraVoiceEngine.kt:185` | PRESENT | Ready-only engine join (create engine + join channel) exists; not wired to any room UI. |
| 52 | `_connectVoice` (joinRoom + password loop + Agora/Local fallback) | `screens/room_screen.dart:3042` | — (none) | — | MISSING | No voice-connect flow in RoomViewModel/RoomScreen; `BackendApi.joinRoom` exists (`BackendApi.kt:239`) but is never called from room code. |
| 53 | `_bindAgoraEvents` | `screens/room_screen.dart:3237` | `AgoraVoiceEngine.eventHandler` | `data/voice/AgoraVoiceEngine.kt:103` | PARTIAL | Engine handlers exist (join/user-joined/user-offline/volume/leave/error/token-expiry/request-token); nothing binds them to room UI state. |
| 54 | `_unbindAgoraEvents` | `screens/room_screen.dart:3253` | `AgoraVoiceEngine.destroy` | `data/voice/AgoraVoiceEngine.kt:267` | PARTIAL | Destroy exists; no unbind call site in room code. |
| 55 | `_toggleMic` (seat gate, permission, server `setSeatResult` mic check, `setMicPublished`) | `screens/room_screen.dart:5827` | `toggleMute` | `ui/room/RoomViewModel.kt:642` | PARTIAL | Local boolean flip only; no seat-required gate, no permission check, no server mic check, no engine publish call. |
| 56 | `_toggleSpeaker` | `screens/room_screen.dart:3265` | `AgoraVoiceEngine.setSpeakerphoneOn` | `data/voice/AgoraVoiceEngine.kt:242` | PRESENT | Ready-only engine function exists; no speaker-toggle button or wiring in RoomScreen. |
| 57 | `_toggleCamera` / `setCameraPublished` | `screens/room_screen.dart:3275`, `infra/agora_rtc.dart:350` | — (none) | — | MISSING | No camera-publish function in the native engine and no camera UI. |
| 58 | `_ensureRoomVoicePermission` (mic permission + foreground-service start) | `screens/room_screen.dart:3024` | — (none) | — | MISSING | No voice-permission request in RoomScreen/ViewModel. |
| 59 | `refreshToken` / `_renewToken` / `_scheduleRenewal` (re-mint per seat) | `infra/agora_rtc.dart:260,280,282` | `renewToken` + `onTokenPrivilegeWillExpire` + `renewalDelaySeconds` | `data/voice/AgoraVoiceEngine.kt:147,260`, `data/voice/VoiceSession.kt:81` | PRESENT | Ready-only renewal path exists; never invoked on seat change (no caller). |
| 60 | `_fetchCredentials` (server-minted voice token) | `infra/agora_rtc.dart:297` | `AgoraVoiceCredentials` + `canJoinVoice` | `data/voice/VoiceSession.kt:47,55` | PARTIAL | Credentials model and join gate exist; no server token fetch/mint call in native (no voice-token endpoint in BackendApi). |
| 61 | Speaking levels (`speakingLevelsListenable`, `onAudioVolumeIndication`) | `screens/room_screen.dart:12730`, `infra/agora_rtc.dart:128` | `speakingLevels` / `speakingUids` + `onAudioVolumeIndication` | `data/voice/VoiceSession.kt:65,71`, `data/voice/AgoraVoiceEngine.kt:128` | PARTIAL | Pure volume→uid mapping exists; no listenable wired to seats and no speaking UI. |
| 62 | `_LiveMicWaves` / `_LiveMicWavePainter` (pulsing gold speaking rings) | `screens/room_screen.dart:16788,16907` | — (none) | `ui/room/RoomScreen.kt:1153` | MISSING | SeatTile has only a static mic on/off badge; no pulsing rings or wave painter. |
| 63 | `_videoStage` | `screens/room_screen.dart:11978` | — (none) | — | MISSING | No video stage in native room. |
| 64 | `setMicPublished` | `infra/agora_rtc.dart:332` | `AgoraVoiceEngine.setPublishingMic` | `data/voice/AgoraVoiceEngine.kt:252` | PARTIAL | Engine function exists; never called from RoomViewModel — mic toggle does not publish/unpublish. |
| 65 | `setRemoteAudioEnabled` | `infra/agora_rtc.dart:341` | — (none) | — | MISSING | No remote-audio enable/disable in the native engine. |
| 66 | `publishGiftEvent` (Agora data stream) | `infra/agora_rtc.dart:373` | — (none) | — | MISSING | No data-stream gift publish in the native engine. |
| 67 | `LocalRtcAdapter` fallback (voice setup fails → local mode) | `screens/room_screen.dart:3042` (catch branch) | — (none) | — | MISSING | No local/offline voice fallback anywhere in native. |
| 68 | `_setMicMode` / `_showMicModeControl` | `screens/room_screen.dart:7706,7734` | — (none) | — | MISSING | No mic-mode control in native. |
| 69 | `_ensureLegalAgreement` (gate before voice join) | `screens/room_screen.dart:1408` | — (none) | — | MISSING | No legal-agreement gate before joining voice. |

Voice subtotal: PRESENT 3, PARTIAL 6, MISSING 10 (19 rows).

## 4. Lifecycle

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 70 | `initState` (load members/messages/controls/settings/gift-ranking, connect live + voice) | `screens/room_screen.dart:445` | — (none) | `ui/room/RoomViewModel.kt:319` | MISSING | ViewModel only builds placeholder state; no initial fetch of members, messages, controls, settings, or voice/live connect. |
| 71 | `_loadRoomSeparate` (6s poll fan-out: members/messages/controls/gift-events/settings/ranking/banners) | `screens/room_screen.dart:694` | `LivePolls` (`LivePollKind.ROOM`, 6s) | `data/live/LivePolls.kt:37` | PARTIAL | Scheduler + 6s ROOM kind exist ready-only; no fetch lambda registered and no fan-out to the five loaders. |
| 72 | `_connectLive` (Durable Objects WebSocket, 25s ping, 1s→30s backoff) | `screens/room_screen.dart:710` | `LiveSocket.connect` | `data/live/LiveSocket.kt:126` | PRESENT | Ready-only socket exists with 25s ping (`PING_INTERVAL_SECONDS`) and 1s→30s backoff (`MIN/MAX_BACKOFF_MS`); never connected from room code. |
| 73 | `_onLiveEvent` (room/user/game event dispatcher) | `screens/room_screen.dart:747` | — (none) | — | MISSING | No live-event dispatcher in RoomViewModel/Screen; `LiveSocket.setHandler` has no registered handler. |
| 74 | `_connectGameLive` / `_disconnectGameLive` | `screens/room_screen.dart:727,738` | `LiveSocket.connect` / `disconnect` (generic channel) | `data/live/LiveSocket.kt:126,153` | PARTIAL | Generic channel connect/disconnect exist; no game-channel (`game:<key>`) wiring. |
| 75 | `didChangeAppLifecycleState` (resume hook) | `screens/room_screen.dart:872` | — (none) | — | MISSING | No app-lifecycle observer in RoomScreen. |
| 76 | `_reconcileMembershipAfterResume` (kick-marker check → silent re-join) | `screens/room_screen.dart:891` | — (none; APIs `roomMembersOrNull`, `roomKickStatus` only) | `data/api/BackendApi.kt:376,401` | MISSING | No resume reconcile; the two confirming API methods exist but are never called from room code. |
| 77 | `_leaveRoom` (clear minimized + leave membership + disconnect runtime + pop) | `screens/room_screen.dart:7152` | `onClose` callback | `ui/room/RoomScreen.kt:135` | PARTIAL | Close callback exists; no server-leave call and no runtime/voice teardown behind it. |
| 78 | `_leaveServerMembership` | `screens/room_screen.dart:7041` | `BackendApi.leaveRoom` | `data/api/BackendApi.kt:242` | PRESENT | API-client method present; never called from room code. |
| 79 | `_disconnectRoomRuntime` (stop BGM, mic/camera unpublish, Agora leave/dispose, foreground-service stop) | `screens/room_screen.dart:6922` | — (none) | — | MISSING | No runtime teardown in room code; `VybeDRoomForegroundService` exists standalone but is never stopped from the room. |
| 80 | `_minimizeRoom` (room keeps running, bubble with resume/close) | `screens/room_screen.dart:7063` | `minimizedRoom` state + `MinimizedRoomBubble` | `ui/home/HomeShell.kt:108,236,361`, `ui/home/MinimizedRoomBubble.kt:47` | PARTIAL | Bubble with tap-to-resume and leave-X exists; no foreground-service start and no room-route preservation — local state only, room does not keep running. |
| 81 | `_cleanupMinimizedRoom` (leave membership + disconnect runtime on bubble close) | `screens/room_screen.dart:7058` | `onLeave = { minimizedRoom = null }` | `ui/home/HomeShell.kt:371` | MISSING | Bubble close only nulls local state; no server leave and no runtime disconnect. |
| 82 | `dispose` (cancel timers, unbind Agora, remove lifecycle observer) | `screens/room_screen.dart:3300` | — (none) | — | MISSING | No `DisposableEffect`/`onCleared` teardown verified in RoomScreen/ViewModel. |
| 83 | `_loadRoomFollow` / `_toggleRoomFollow` | `screens/room_screen.dart:5887,5897` | `BackendApi.roomFollowStatus` / `setRoomFollow` | `data/api/BackendApi.kt:370,373` | PRESENT | API-client methods present; no follow UI or call in room code. |
| 84 | Room delete (owner panel only, confirm step) | `screens/room_screen.dart:7058` (via owner panel) | `deleteRoom` + `RoomOwnerPanel` confirm + `onRoomDeleted` ghost-guard callback | `ui/room/RoomViewModel.kt:1200`, `ui/room/RoomOwnerPanel.kt:345`, `ui/room/RoomScreen.kt:681` | PARTIAL | Local delete with confirm and ghost-guard callback present; `BackendApi.deleteRoom` (`BackendApi.kt:250`) exists but is never called. |
| 85 | `_showRoomBlacklist` (room ban/unban list) | `screens/room_screen.dart:6510` | `BlocklistStore` + `BackendApi.roomBlacklist` / `unblockRoomMember` | `ui/settings/BlocklistStore.kt`, `data/api/BackendApi.kt:343,346` | PARTIAL | APIs present; native blocklist is the social block store, not a room-blacklist sheet wired to the room APIs. |
| 86 | Room create (create-room sheet) | `screens/home_shell.dart` create sheet (via `AUDIT-partA` §6) | `createRoomLocal` + `BackendApi.createRoom` | `ui/party/PartyViewModel.kt:143`, `data/api/BackendApi.kt:132` | PARTIAL | Local-only create kept in memory; API method present but never called. |

Lifecycle subtotal: PRESENT 3, PARTIAL 7, MISSING 7 (17 rows).

## 5. Entry effects, top banner, room DP/name, room info

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 87 | `_showArrivalEffect` (VIP≥5 banner + vehicle/entry video, 2–10s) | `screens/room_screen.dart:983` | `showEntryEffect` + `EntryEffectOverlay` | `ui/room/RoomViewModel.kt:366`, `ui/room/EntryEffectOverlay.kt:41` | PARTIAL | Local emoji slide-in on sit-down only; no server arrival detection, no VIP≥5 gate, no video/GLB media, ~2s fixed duration. |
| 88 | `_prefetchArrivalVehicleVideos` | `screens/room_screen.dart:974` | — (none) | — | MISSING | No vehicle-video prefetch. |
| 89 | `_applyWelcomeOwner` ("Welcome to the room" owner row) | `screens/room_screen.dart:647` | — (none) | — | MISSING | No welcome-owner chat row; placeholder messages exist but never include it. |
| 90 | `_enqueueTopBanner` (dedup keys, queue cap 10, one at a time) | `screens/room_screen.dart:8685` | `LuckyWinBroadcast.publish` + `LaunchedEffect` slot | `ui/room/LuckyWinBroadcast.kt:42`, `ui/room/RoomScreen.kt:343` | PARTIAL | Single shared banner slot with right→hold-2s→left exists, but only for Lucky wins; no generic queue, no cap-10, no dedup keys, no gift/rocket/game/VIP kinds. |
| 91 | `_showNextTopBanner` (4s rotation through queue) | `screens/room_screen.dart:8706` | `LuckyWinBroadcast.dismiss` after slide+hold delay | `ui/room/RoomScreen.kt:343` | PARTIAL | One-banner slide/hold/dismiss exists; no 4s queue rotation through pending banners. |
| 92 | `TopRoomBanner` (kinds gift/lucky/game/rocket/vip/event, per-kind gradients, `rocketGradientForLevel`, kind labels, avatarUrl) | `widgets/top_room_banner.dart:30` | `LuckyTopBanner` | `ui/room/LuckyGiftDisplay.kt:72` | PARTIAL | Lucky kind only; no gift/game/rocket/vip/event designs, no per-level rocket gradient, no entering-user avatar. |
| 93 | `_onTopBannerTap` (confirm "Enter this room?", leave current, pop target id) | `screens/room_screen.dart:7124` | — (none) | `ui/room/LuckyGiftDisplay.kt:72` | MISSING | `LuckyTopBanner` has no tap handler, no confirm dialog, no cross-room navigation. |
| 94 | `_applyGlobalBanners` (cross-room banner feed) | `screens/room_screen.dart:833` | `BackendApi.activeBanners` / `globalBanners` | `data/api/BackendApi.kt:379,382` | PRESENT | API-client methods present; no caller in room code. |
| 95 | `_showRoomInformation` / `_roomInfoRow` | `screens/room_screen.dart:1999,2096` | — (none) | — | MISSING | No room-information dialog; header shows name/ID/online only. |
| 96 | `_pickRoomAvatar` (room DP picker) | `screens/room_screen.dart:2934` | `BackendApi.setRoomAvatar` | `data/api/BackendApi.kt:1114` | PRESENT | API-client method present; no avatar-picker UI in the room. |
| 97 | Room DP + name in header (tap DP → room menu) | `screens/room_screen.dart:12043` | Header name + ID + online | `ui/room/RoomScreen.kt:363` | PARTIAL | Name/ID/online rendered; no room DP image in the header and no tap-to-room-menu. |
| 98 | `_loadRoomEffectPreferences` / `_setRoomEffectPreference` | `screens/room_screen.dart:8290,8316` | `toggleBlockEffect` | `ui/room/RoomViewModel.kt:1059` | PARTIAL | Block toggles exist locally; no persisted effect-preference load/save. |
| 99 | `_showRoomEffects` (Block effects sheet) | `screens/room_screen.dart:8321` | `BlockEffectsSheet` | `ui/room/RoomScreen.kt:836` | PARTIAL | Sheet exists; toggles are local-only, not persisted or server-synced. |
| 100 | `_showGiftRibbon` (4s VIP gift ribbon) / `_showLuckyWinAnnouncement` | `screens/room_screen.dart:8720,8751` | `LuckyTopBanner` + `GiftRibbon` in shared top slot | `ui/room/LuckyGiftDisplay.kt:72`; `ui/room/GiftRibbon.kt` | PRESENT | Batch 2: VIP gift ribbon added (published from `applyGiftSend`, shared slot right → 2s hold → left); Lucky-win banner already present. |

Entry/banner subtotal: PRESENT 2, PARTIAL 8, MISSING 4 (14 rows).

**§2 totals: 100 rows — PRESENT 14 · PARTIAL 50 · MISSING 36**

**Key conclusions:** 1. Native room is structurally present but behaviourally local-only. 2. API client is the strongest asset — connect step is wiring `BackendApi` into `RoomViewModel`; no new endpoints needed except a voice-token mint (no such endpoint) and a chat-ban call (only a `banned` param on `setRoomControl`). 3. Voice is ready-only, unwired, incomplete (camera publish, remote-audio enable, data-stream gift publish, permission request, legal-agreement gate, mic-mode control, local-voice fallback, speaking rings, video stage all missing). 4. Biggest missing logic: member-list apply + arrivals, kick tracker + failed-fetch/kicked flows, resume/reconcile, runtime teardown, mention autocomplete, local message cache, auto-scroll to latest, chat message options, image send, seat reactions, room-info dialog, cross-room banner tap, generic top-banner queue, welcome-owner row, owner/admin tags on seats and chat. 5. Caveat: row 49 (seen/delivered) is MISSING on both sides — Flutter has no such feature, not a native-only gap.

---

# §3 — Message / DM / Calls / Notifications (child `5697dd3c`)

**Method:** every row checked by `grep`/read in code; no files changed, no git, no builds. Line numbers verified in this session.

**Global caveat (applies to the whole table):** the native UI in these areas runs on **LOCAL-ONLY seed data** (`MessageStore`, `NotificationStore` — SharedPreferences JSON, seeded placeholder conversations/messages/notifications). `BackendApi.kt` + `ModelsMessages.kt` are a **ready-only API client** — the wrappers exist, but **no message/call UI file calls them** (zero call sites outside `BackendApi.kt` itself; `LivePolls.kt` defines `INBOX(5)`/`CALL(2)` poll kinds with zero consumers). So "API PRESENT" below means the client method exists, **not** a live connection. The one exception is push: native `VybeDMessagingService.kt` is **byte-identical** to the Flutter original (`diff` empty).

**Scope notes:** Login skipped. Settings notification toggle belongs to another agent — only the DM-touching bit is noted (row 82). `VipPriorityMessageBanner` is room-chat-only (`room_screen.dart:12872`, VIP9+ room pin) — out of scope, not counted. Flutter `messages_screen.dart` has **no inbox search and no new-message picker** (verified: no `TextField`/search/Add in the file); the native picker is a native-only extra (row 21). Flutter `conversation_screen.dart` has **no Seen/delivered tick UI at all** (no `read_at`/tick rendering); the server only sets `read_at` on thread read — the native ticks are a local simulation (row 42).

## §3.1 — messages_screen.dart (771 lines) → MessageScreen.kt / MessageData.kt

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 1 | `MessagesScreen` widget (+ `standalone` Scaffold/AppBar mode) | `screens/messages_screen.dart:11,670` | `MessageScreen(navGuard)` | `ui/message/MessageScreen.kt:104` | PARTIAL | Embedded tab only; no standalone Scaffold/AppBar mode. |
| 2 | `initState` 5s poll — incoming-call check on any tab (foreground) + inbox refresh when active | `screens/messages_screen.dart:45` | — (none) | `data/live/LivePolls.kt:22,41` | MISSING | `INBOX(5)` poll kind defined but zero call sites; no timer in `MessageScreen`. |
| 3 | `didUpdateWidget` / `_refreshOpenedTab` (`refreshToken`) | `screens/messages_screen.dart:67,74` | — (none) | `ui/message/MessageScreen.kt:104` | MISSING | No `refreshToken` prop or refresh-on-open. |
| 4 | `_refreshInbox` → `AppState.refreshInbox` | `screens/messages_screen.dart:88` / `app/app_state.dart:800` | `BackendApi.inbox` only | `data/api/BackendApi.kt:594` | PARTIAL | Client wrapper present (ready-only); UI never calls it, inbox is seed data. |
| 5 | `_openConversation` → `ConversationScreen` | `screens/messages_screen.dart:98` | `ChatScreen` via `openChatId` | `ui/message/MessageScreen.kt:116,143,672` | PRESENT | Local view switch; opens chat for the tapped conversation. |
| 6 | `_incomingCallOrNull` + `_checkIncomingCall` (5s incoming-call poll) | `screens/messages_screen.dart:112,122` | `MessageScreen` 5s poll + `IncomingCallHost` | `ui/message/MessageScreen.kt` / `ui/call/IncomingCallDialog.kt` | PRESENT | Batch 1 poll + Batch 2 dialog host; ringing call from `MessageStore.incomingCall`. |
| 7 | Incoming-call dialog Accept/Refuse + 45s ring deadline auto-refuse | `screens/messages_screen.dart:122-210` | `IncomingCallDialog` + `IncomingCallStore` | `ui/call/IncomingCallDialog.kt` / `ui/call/CallStore.kt` | PRESENT | Batch 2: accept/refuse + 45s expire; ringtone plays while open. |
| 8 | `respondDirectCall` + push `DirectCallScreen` on accept | `screens/messages_screen.dart:203,214` | `IncomingCallHost.onAccepted` → `DirectCallScreen` | `ui/message/MessageScreen.kt` | PRESENT | Batch 2: `respondDirectCall(accept=true)` on accept, then the call screen opens. |
| 9 | `_ringtonePlayer.start(state.callRingtoneId)` ringing in dialog | `screens/messages_screen.dart:142` | `CallRingtonePlayer` in `IncomingCallHost` | `ui/call/CallRingtone.kt` / `ui/call/IncomingCallDialog.kt` | PRESENT | Batch 2: selected ringtone loops while the dialog is open. |
| 10 | `_loadFeeds` (official + activity in parallel) | `screens/messages_screen.dart:225` | Official only | `ui/message/MessageScreen.kt:582` / `BackendApi.kt:629,632` | PARTIAL | Official feed present; Activity feed UI missing (API wrapper present). |
| 11 | `_preview` (first-row body/title fallback) | `screens/messages_screen.dart:238` | `OfficialRow` preview | `ui/message/MessageScreen.kt:350` | PRESENT | Official row shows title/body preview. |
| 12 | `_openOfficial` → `_SystemFeedScreen` ("VybeD Official") | `screens/messages_screen.dart:246` | `OfficialFeedScreen` | `ui/message/MessageScreen.kt:582` | PRESENT | Official feed screen present. |
| 13 | `_unreadActivityCount` + `_openActivity` + `markActivityMessagesRead` | `screens/messages_screen.dart:259,262,270` | — (none) | `data/api/BackendApi.kt:632,639` | MISSING | No Activity row/badge/read-marking in native inbox; APIs present. |
| 14 | `_systemFeedPanel` (Official + Activity rows, unread badge) | `screens/messages_screen.dart:301` | Official row only | `ui/message/MessageScreen.kt:190,350` | PARTIAL | Official row present; Activity row absent. |
| 15 | `_showConversationActions` long-press sheet (Mute/Unmute, Delete) | `screens/messages_screen.dart:403` | Long-press action sheet | `ui/message/MessageScreen.kt:247-318` | PRESENT | Mute + Delete sheet present. |
| 16 | `_toggleMuteMessages` → `mute/unmuteMessageUser` | `screens/messages_screen.dart:446` / `app_state.dart:902,912` | `MessageStore.toggleMute` | `ui/message/MessageData.kt:440` | PARTIAL | Local-only toggle; `BackendApi.mute/unmuteMessageUser` (`:620,623`) never called. |
| 17 | `_confirmDeleteConversation` dialog + `deleteConversation` | `screens/messages_screen.dart:461` / `app_state.dart:922` | Confirm dialog + `MessageStore.deleteConversation` | `ui/message/MessageScreen.kt:319` / `MessageData.kt:451` | PARTIAL | Dialog + local delete present; `BackendApi.deleteConversation` (`:617`) never called. |
| 18 | `_conversationTile` (avatar, name, preview, unread 99+ badge, muted icon, tap/long-press) | `screens/messages_screen.dart:498` | `ConversationRow` | `ui/message/MessageScreen.kt:393` | PRESENT | Same layout incl. 99+→"9+" badge (native caps at 9+); avatar is initial-only (`imageUrl = null`). |
| 19 | `_messageList` pull-to-refresh (`RefreshIndicator` → inbox + feeds) | `screens/messages_screen.dart:583,588` | — (none) | — | MISSING | No pull-to-refresh in native inbox. |
| 20 | `_SystemFeedScreen` + `_date` per-row date | `screens/messages_screen.dart:698,711` | `OfficialFeedScreen` | `ui/message/MessageScreen.kt:582` | PARTIAL | List/detail present; rows use stored time strings, no `_date` formatting equivalent. |
| 21 | New-message picker + search | — absent in Flutter — | `UserPickerScreen` (search filters local list) | `ui/message/MessageScreen.kt:490,496` | PRESENT | Native-only extra: Flutter has no picker; native adds one (search over seeded users only). |

§3.1 subtotal: **PRESENT 6 / PARTIAL 7 / MISSING 8** (21 rows)

## §3.2 — conversation_screen.dart (1,201 lines) → native ChatScreen / MessageData.kt / MessageStore

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 22 | `ConversationScreen` AppBar (name, call button, mute-calls menu, envelope button) | `screens/conversation_screen.dart:16,670` | `ChatScreen` header | `ui/message/MessageScreen.kt:672,718` | PARTIAL | Header has back + name + muted icon only; no call button, no popup menu, no AppBar envelope button. |
| 23 | `initState` LiveSocket `user:<id>` connect + `_onLiveEvent` DM live | `screens/conversation_screen.dart:55,68` | — (none) | `data/live/LiveSocket.kt:42` | MISSING | LiveSocket exists with DM scope, but message UI never connects; no live DM handler. |
| 24 | `_onLiveEvent` `wallet_updated` → `applyWalletUpdate` | `screens/conversation_screen.dart:68-86` | — (none) | — | MISSING | No live wallet-update handling in chat. |
| 25 | `_load`: cache-first + `messageThread` + `LocalMessageCache.merge` (server wins, no age prune) | `screens/conversation_screen.dart:127` | `MessageStore.load` (local JSON only) | `ui/message/MessageData.kt:266` | PARTIAL | Local persistence present; `BackendApi.messageThread` (`:597`) never called, no server merge. |
| 26 | `_load`: `inboxRedEnvelopes` load | `screens/conversation_screen.dart:127` / `backend_api.dart:1283` | Local seed envelopes only | `ui/message/MessageData.kt:159` | PARTIAL | Envelope bubbles render from seed; `BackendApi.inboxRedEnvelopes` (`:642`) never called. |
| 27 | `_load`: `friends()` check → `isFriend` gate | `screens/conversation_screen.dart:127` / `backend_api.dart:1490` | — (none) | `data/api/BackendApi.kt:201` | MISSING | No friends gate in native chat; `friends` wrapper exists unused. |
| 28 | `_load`: `refreshCallSettings` → `callsMutedForPeer` | `screens/conversation_screen.dart:127` / `app_state.dart:838` | — (none) | `data/api/BackendApi.kt:681` | MISSING | No per-peer call-mute state in native chat; API present. |
| 29 | `_respondToCpInvite` + `_cpInviteCard` (Accept/Reject) | `screens/conversation_screen.dart:172,200` | — (none) | `data/api/BackendApi.kt:1010` | MISSING | `DmKind` has no CP-invite kind; no invite card; `cpRespond` wrapper exists unused. |
| 30 | `_sendEnvelope` (VIP6 `hasVipPrivilege` gate, amount dialog, `sendInboxRedEnvelope`) | `screens/conversation_screen.dart:276` | `EnvelopeCreateSheet` + `MessageStore.sendEnvelope` | `ui/message/MessageScreen.kt:1209` / `MessageData.kt:400` | PARTIAL | Create sheet + local send present, but VIP6 explicitly ungated ("comes with the backend"); `BackendApi.sendInboxRedEnvelope` (`:651`) never called. |
| 31 | `_claimEnvelope` + expired/claimed states + coins snackbar | `screens/conversation_screen.dart:329` | `EnvelopeClaimSheet` + `MessageStore.claimEnvelope` | `ui/message/MessageScreen.kt:1297` / `MessageData.kt:417` | PARTIAL | Local claim with per-slot split present; no expiry/refund state; `BackendApi.claimInboxRedEnvelope` (`:658`) never called. |
| 32 | `_send` text (friends gate, offline guard, `content_blocked` error, clear + reload + `refreshInbox`) | `screens/conversation_screen.dart:351` | `ChatScreen.sendText` + `MessageStore.sendText` | `ui/message/MessageScreen.kt:713` / `MessageData.kt:368` | PARTIAL | Local send present; no friends/offline/content gates, no server send; `BackendApi.sendDirectMessage` (`:605`) never called. |
| 33 | `_sendImage` (gallery/camera picker, quality 85, ext→content-type, `messages/<uid>/…` key, `uploadImage`, `sendDirectMessage(imageKey)`) | `screens/conversation_screen.dart:407` | — (none) | `data/api/BackendApi.kt:1123,605` | MISSING | `DmKind` has no IMAGE kind; no picker/upload in chat; both API wrappers exist unused. |
| 34 | `_sendGift` (friends gate, `_DmGiftPicker` 6 categories, confirm dialog, `sendGift` kind='gift' row) | `screens/conversation_screen.dart:502,1004,1022` | `DmGiftPicker` + `MessageStore.sendGift` | `ui/message/MessageScreen.kt:1065` / `MessageData.kt:381` | PARTIAL | Picker + local gift message present, categories match (Normal/Lucky/CP/Luxury + Popular extra); no friends gate, no confirm, no server send. |
| 35 | `_startCall` (guards, error map `friends_required`/`call_muted`/`user_busy`, push `DirectCallScreen`) | `screens/conversation_screen.dart:615` | Chat header call button → `startDirectCall` | `ui/message/MessageScreen.kt` | PRESENT | Batch 2: header call button; server start when connected (error → plain-words notice), local call id when disconnected. |
| 36 | `_toggleMuteCalls` popup menu (Mute/Unmute calls) | `screens/conversation_screen.dart:654` | — (none) | `data/api/BackendApi.kt:687,690` | MISSING | No per-peer call-mute UI; API wrappers present. |
| 37 | Message list: text bubbles + image bubble (`Image.network(fileUrl(image_key))`) | `screens/conversation_screen.dart:670` | `TextBubble` only | `ui/message/MessageScreen.kt:913` | PARTIAL | Text bubble present; image bubble missing entirely. |
| 38 | VIP/store chat bubble (`VipChatBubble` / `StretchableCosmeticBubble`, `active_bubble_id`) | `screens/conversation_screen.dart:670` | Plain `TextBubble` (gold/purple) | `ui/message/MessageScreen.kt:913` | MISSING | No bubble styling; `DirectMessage.activeBubbleId` fields exist in `ModelsMessages.kt:114` but UI never uses them. |
| 39 | Envelope card in timeline (sent/claim/Open/Expired·sender refunded) + `_expiry` | `screens/conversation_screen.dart:670,993` | `EnvelopeBubble` | `ui/message/MessageScreen.kt:1011` | PARTIAL | Envelope bubble + claim present; no expiry countdown/refund display. |
| 40 | Composer (image btn, gift btn, `TextField` send-on-submit, send btn gated by `isFriend`) | `screens/conversation_screen.dart:670` | Composer (gift + envelope + send) | `ui/message/MessageScreen.kt:786-826` | PARTIAL | Gift/envelope/send present; image button missing; no friends gating. |
| 41 | `_timeline` merge messages+envelopes sorted by `created_at` | `screens/conversation_screen.dart:44` | Single local message list by kind | `ui/message/MessageScreen.kt:758-778` | PARTIAL | Envelopes render inline as `DmKind.ENVELOPE` messages, but from local seed, not server rows. |
| 42 | Seen/delivered status (blue tick) | — absent in Flutter UI — (server sets `read_at` on thread read; `ModelsMessages.kt:102`) | `MessageTicks` + `DmStatus` SENT→DELIVERED→SEEN (blue) + `deliveryStatus`/`isSeen`/`withOutgoingDelivered`/`withOutgoingSeen` | `ui/message/MessageScreen.kt:892` / `MessageData.kt:76-116` | PARTIAL | Native UI exceeds Flutter (Flutter shows no ticks), but it is a LOCAL simulation only — never fed by server `read_at` (`DirectMessage.readAt`, `ModelsMessages.kt:114`). |

§3.2 subtotal: **PRESENT 0 / PARTIAL 12 / MISSING 9** (21 rows)

## §3.3 — direct_call_screen.dart + call/call_ringtone.dart + call_settings_screen.dart → native call code

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 43 | `DirectCallScreen` widget (`callId`/`peerName`/`initialState`) | `screens/direct_call_screen.dart:10` | `DirectCallScreen` | `ui/call/DirectCallScreen.kt:66` | PRESENT | Batch 2: built (b2-calls) + opened from chat header and incoming-call accept. |
| 44 | `initState`: active→join at once, 2s `pollTimer` | `screens/direct_call_screen.dart:39` | — (none) | `data/live/LivePolls.kt:21,41` | MISSING | `CALL(2)` poll kind defined, zero consumers. |
| 45 | `_refreshStatus` (`directCallStatus`, state→text map incl. declined/missed/No answer/ended) | `screens/direct_call_screen.dart:52` | — (none) | `data/api/BackendApi.kt:675` | MISSING | API present; no status polling or state text. |
| 46 | `_joinVoice` (Agora join channel `call-<id>`, `setMicPublished`, token/origin guard) | `screens/direct_call_screen.dart:87` | `AgoraVoiceEngine.join` (generic) | `data/voice/AgoraVoiceEngine.kt:185` | PARTIAL | Generic voice engine exists (room use); no call-channel join, no call token fetch. |
| 47 | `_toggleMic` (`setMicPublished`) | `screens/direct_call_screen.dart:129` | `toggleMic` button | `ui/call/DirectCallScreen.kt:162` | PRESENT | Batch 2: mic toggle in the call screen. |
| 48 | `_toggleSpeaker` (`setSpeakerphoneOn`) | `screens/direct_call_screen.dart:139` | `toggleSpeaker` button | `ui/call/DirectCallScreen.kt:174` | PRESENT | Batch 2: speaker toggle in the call screen. |
| 49 | `_endCall` (best-effort `endDirectCall` + leave + pop) | `screens/direct_call_screen.dart:149` | `onClose` → `endDirectCall` | `ui/message/MessageScreen.kt` | PRESENT | Batch 2: closing the call screen ends the call server-side when connected. |
| 50 | `_closeSoon` (leave + 700ms delay + pop on declined/missed/ended) | `screens/direct_call_screen.dart:168` | 700ms close delay | `ui/call/DirectCallScreen.kt:94` | PRESENT | Batch 2: 700ms terminal-state close delay. |
| 51 | `_leaveVoice` / `dispose` (leave + dispose, poll cancel) | `screens/direct_call_screen.dart:175,187` | — (none) | — | MISSING | No call-screen lifecycle. |
| 52 | `build` `PopScope(canPop: false)` + back→`_endCall` | `screens/direct_call_screen.dart:198` | — (none) | — | MISSING | No back-button end-call guard. |
| 53 | Call UI (peer glow avatar, peerName, statusText, mic/speaker/end buttons) | `screens/direct_call_screen.dart:198` | — (none) | — | MISSING | No call UI of any kind. |
| 54 | `CallRingtone` 4 tones + asset paths, `defaultCallRingtoneId='classic'` | `call/call_ringtone.dart:13,25` | `CALL_RINGTONES` set + 4 `res/raw/*.wav` | `VybeDMessagingService.kt:25` / `app/src/main/res/raw/` | PRESENT | Same 4 tones (classic/chime/melody/gentle) + files present. |
| 55 | `callRingtoneForId` (unknown→classic fallback) | `call/call_ringtone.dart:60` | `callChannelId` fallback | `VybeDMessagingService.kt:48` | PRESENT | Same unknown→classic fallback. |
| 56 | `CallAudioBackend` (`playLoop`/`playOnce`/`stop`/`dispose`) + `JustAudioCallBackend` | `call/call_ringtone.dart:60,67` | `CallAudioBackend` + `Media3CallAudioBackend` | `ui/call/CallRingtone.kt` | PRESENT | Batch 2: Media3 ExoPlayer backend, loop + once + stop + release. |
| 57 | `CallRingtonePlayer` (`start`/`preview`/`stop`/`dispose`/`isPlaying`) | `call/call_ringtone.dart:117,124,126,132,138,143` | `CallRingtonePlayer` | `ui/call/CallRingtone.kt:135` | PRESENT | Batch 2: start/preview/stop/release; 4 tones with measured durations. |
| 58 | `CallSettingsScreen._load` (muted users + call mute settings) | `screens/call_settings_screen.dart:12,41` | `CallSettingsScreen` | `ui/call/CallSettingsScreen.kt:72` | PRESENT | Batch 2: built (b2-calls) + opened from Settings 'Call settings' row. |
| 59 | `_setMuteAll` (mute-all switch) | `screens/call_settings_screen.dart:51` | mute-all switch | `ui/call/CallSettingsScreen.kt:133` | PRESENT | Batch 2: mute-all switch in call settings. |
| 60 | `_selectRingtone` (tap tone → save + preview) | `screens/call_settings_screen.dart:65` | ringtone picker | `ui/call/CallSettingsScreen.kt:202` | PRESENT | Batch 2: tap tone → save + preview playback. |
| 61 | `_unmuteUser` + muted-users list UI | `screens/call_settings_screen.dart:78,93` | muted-users list + Unmute | `ui/call/CallSettingsScreen.kt:143` | PRESENT | Batch 2: muted-callers list with Unmute buttons. |
| 62 | Missed-call state (`missed` → "No answer") | `screens/direct_call_screen.dart:52` | FCM post only | `VybeDMessagingService.kt:209` | MISSING | Missed-call push posts, but no in-app missed handling/state text. |

§3.3 subtotal: **PRESENT 2 / PARTIAL 1 / MISSING 17** (20 rows)

## §3.4 — Push/FCM + notification panel → VybeDMessagingService.kt / MainActivity.kt / NotificationSheet.kt / NotificationStore.kt / HomeShell.kt

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 63 | `MessagePushService.sync` (build gate, auth/connect guards, `_syncing` dedup, `_registered*` cache) | `background/message_push_service.dart:7,21` | — (none) | — | MISSING | No push-sync orchestrator in native; nothing calls `registerPushDevice`/`setMessagePushEnabled` outside `BackendApi`. |
| 64 | `sync`: `dvx.notifications.messages=false` → `setMessagePushEnabled(false)` | `background/message_push_service.dart:21` | — (none) | `VybeDMessagingService.kt:22,132` | MISSING | No caller; the service only reads the pref at notify time. |
| 65 | `sync`: `requestPermission` via `vybed/push` → denied → disable server-side | `background/message_push_service.dart:21` | `MainActivity.requestNotificationPermission` / `hasNotificationPermission` | `MainActivity.kt:210,222` | PARTIAL | Permission APIs present as direct methods; no orchestration tying the result to the server flag. |
| 66 | `sync`: `getToken` via `vybed/push` → `registerPushDevice` (android, enabled) | `background/message_push_service.dart:21` | `MainActivity.getPushToken` + `BackendApi.registerPushDevice` | `MainActivity.kt:199` / `BackendApi.kt:700` | PARTIAL | Both halves present but never wired together; no token registration call. |
| 67 | `AppState.setMessagePushNotificationsEnabled` | `app/app_state.dart:813` | — (none) | `data/api/BackendApi.kt:703` | MISSING | Native `AppState` is local-only, no such function; API wrapper present. |
| 68 | `VybeDMessagingService.ensureChannel` (`vybed_messages`, HIGH, vibration) | `android/.../VybeDMessagingService.kt:27` | `ensureChannel` — byte-identical file | `VybeDMessagingService.kt:27` | PRESENT | `diff` vs Flutter original is empty. |
| 69 | `callChannelId` + `ensureCallChannel` (one channel per ringtone, `raw/<tone>` sound) | `android/.../VybeDMessagingService.kt:48,53` | Same — byte-identical file | `VybeDMessagingService.kt:48,53` | PRESENT | Per-ringtone channel + raw sound identical. |
| 70 | `onNewToken` stores `vybed_fcm_token` in `FlutterSharedPreferences` | `android/.../VybeDMessagingService.kt:78` | Same — byte-identical file | `VybeDMessagingService.kt:78` | PRESENT | Identical. |
| 71 | `onMessageReceived` type filter (`direct_message`/`incoming_call`/`missed_call`, drop rest) | `android/.../VybeDMessagingService.kt:86` | Same — byte-identical file | `VybeDMessagingService.kt:86` | PRESENT | Identical. |
| 72 | `showDirectMessage` (enabled-pref gate, sender/preview, `BigTextStyle`, stable id) | `android/.../VybeDMessagingService.kt:130` | Same — byte-identical file | `VybeDMessagingService.kt:130` | PRESENT | Identical. |
| 73 | `showIncomingCall` (ringtone pref, call channel, `CATEGORY_CALL`, caller/call extras) | `android/.../VybeDMessagingService.kt:170` | Same — byte-identical file | `VybeDMessagingService.kt:170` | PRESENT | Identical. |
| 74 | `showMissedCall` ("Missed call", `missed+callId` stable id) | `android/.../VybeDMessagingService.kt:209` | Same — byte-identical file | `VybeDMessagingService.kt:209` | PRESENT | Identical. |
| 75 | `launchIntent` (`vybed_notification_type` + extras, `CLEAR_TOP\|SINGLE_TOP`) | `android/.../VybeDMessagingService.kt:103` | Same — byte-identical file | `VybeDMessagingService.kt:103` | PRESENT | Intent construction identical. |
| 76 | Notification-tap routing → Message tab / open chat / open call | — absent in Flutter too — (no `FirebaseMessaging` listener in `lib/`, no `vybed_notification_type` read in Flutter `MainActivity.kt`) | — (none) | `MainActivity.kt` / `ui/VybeDApp.kt` | MISSING | Extra is written but nothing reads it in either codebase — parity gap: tap only relaunches the app. |
| 77 | `_showHomeNotifications` bottom sheet, 62% height | `screens/home_shell.dart:1503` | `NotificationSheet` (`fillMaxHeight(0.62f)`) | `ui/home/NotificationSheet.kt:66` | PRESENT | Same sheet height, header, empty text. |
| 78 | Bell `IconButton` top bar + unread badge | `screens/home_shell.dart:1627` | Bell + `bell_unread_badge` | `ui/home/HomeShell.kt:252-297` | PRESENT | Bell + unread count badge present. |
| 79 | Panel rows: inbox rows (name/preview/unread `Badge`) from `state.messages` | `screens/home_shell.dart:1503` | `NotificationRow` (same layout) | `ui/home/NotificationSheet.kt:135` | PARTIAL | Row layout matches, but data is seeded local `NotificationStore` items, not the inbox. |
| 80 | Panel row tap → pop + `onSelect(2)` Message tab | `screens/home_shell.dart:1503` | `onRowTap` → `markRead` + `selectedTab = 3` | `ui/home/HomeShell.kt:346-355` | PRESENT | Same behaviour (index 3 = native 5-tab Message tab). |
| 81 | Panel unread counts / mark-read | `screens/home_shell.dart:1503` (badge only) | `NotificationStore.unreadCount`/`markRead`/`markAllRead` | `ui/home/NotificationStore.kt:217,220,225` | PRESENT | Native exceeds Flutter here (Flutter panel never marks read). |
| 82 | `MessageNotificationScreen._load` (5 prefs) + `_set` messages→`setMessagePushNotificationsEnabled` — *other agent's area, noted only* | `screens/settings_function_screens.dart:14,37,53` | Single local-only Notifications toggle | `ui/settings/SettingsScreen.kt:112,148-153` | MISSING | No per-type toggles (messages/rooms/voice/vibration/floating-room), no server sync. |

§3.4 subtotal: **PRESENT 12 / PARTIAL 3 / MISSING 5** (20 rows)

## Supporting — local_message_cache.dart

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 83 | `LocalMessageCache` (`dmKey`/`merge`/`messageKey`/`load`/`save`/`persistable`) | `infra/local_message_cache.dart:19,20,29,61,77` | `MessageStore` load/save (SharedPreferences JSON `message_state_v1`) | `ui/message/MessageData.kt:266,285` | PARTIAL | DM persistence present; no merge-by-id with server rows, no room/game keys. |
| 84 | `LocalMessageCache.clear` | `infra/local_message_cache.dart:85` | — (none) | — | MISSING | No cache-clear function; only per-conversation delete. |

Supporting subtotal: **PRESENT 0 / PARTIAL 1 / MISSING 1** (2 rows)

**§3 totals: 84 rows — PRESENT 20 · PARTIAL 24 · MISSING 40**

**Headline findings:** 1. Push/FCM is the only fully-present area — byte-identical service; missing is the Dart-side sync orchestrator (`MessagePushService.sync`): token never registered with the server from native code. 2. Tap routing missing in both codebases. 3. No 1-to-1 call exists in native at all (no `DirectCallScreen`, no incoming-call poll/dialog, no 2s status poll, no mic/speaker/end, no call-settings screen, no in-app ringtone player/preview). 4. DM thread is local-only simulation (no server thread/send, no friends gate, no CP-invite card, no image messages, no VIP/store bubbles; Seen ticks locally simulated). 5. Activity feed has no native UI; inbox has no 5s poll, no pull-to-refresh, no server refresh — seed data only.

---

# §4 — Gifts catalogue / Games / VIP / Store / Rankings / Rocket / shared widgets (child `7d3d1190`)

# VybeD Flutter vs Native Kotlin — Function-by-Function Audit
## Areas: Gifts catalogue, Games, VIP, Store, Rankings, Rocket, shared widgets

**Scope / method:** Read-only. Every Flutter item was located by grep in `~/workspace/vybed-work/apps/mobile/lib/`; every native equivalent was checked by grep in `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/`. No files changed, no git, no builds. **Rule applied:** a server-call function counts as PRESENT only in the API client (`BackendApi.kt` / `Models*.kt`); where the UI never calls it, the UI row is PARTIAL/MISSING with the API noted. Native games/store/VIP are largely **LOCAL ONLY** (no live connection claimed). Base audit reused: `AUDIT-partA-flutter-ui.md` §5/§7/§9.

**Headline counts (verified in GiftCatalog.kt):** native static catalogue = 121 items: Normal **33**, Lucky **65**, CP **19**, Exclusive 4 — exactly the Flutter server counts for Normal/Lucky/CP. Gift Box = 0 and Country = 0 local entries (empty by design, server-only).

## §1 — Gifts catalogue (`screens/gifts_screen.dart` 414 lines)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 1 | `categories` 10 labels | gifts_screen.dart:23 | `GiftCategory` enum, 10 labels | ui/gifts/GiftCatalog.kt:51 | PRESENT | Labels identical incl. Gift Box / Backpack / Exclusive / Custom. |
| 2 | `initState` + `initialCategory` | gifts_screen.dart:44 | `GiftPanel(initialCategory)` | ui/room/GiftPanel.kt:76 | PRESENT | Initial-category preselect exists in panel, not as standalone screen. |
| 3 | `_load()` via `giftCatalog` | gifts_screen.dart:56 | `BackendApi.giftCatalog` | data/api/BackendApi.kt:160 | PARTIAL | API client present; UI passes `remoteGifts=null`, so panel always uses local catalogue. |
| 4 | `_category()` inference (cp-/vs-/backpack-/exclusive-/custom- prefix, luxury ≥1M) | gifts_screen.dart:75 | `giftsForCategory` + `remoteGiftMatchesCategory` | ui/gifts/GiftCatalog.kt:211,270 | PRESENT | Same rules incl. luxury ≥1,000,000. |
| 5 | `visibleGifts` Popular = all | gifts_screen.dart:89 | `POPULAR -> allGifts()` | ui/gifts/GiftCatalog.kt:211 | PRESENT | Exact. |
| 6 | `visibleGifts` Luxury filter | gifts_screen.dart:95 | `LUXURY` filter | ui/gifts/GiftCatalog.kt:211 | PRESENT | Same ≥1M rule. |
| 7 | `visibleGifts` per-category filter | gifts_screen.dart:99 | `giftsForCategory` | ui/gifts/GiftCatalog.kt:211 | PARTIAL | Gift Box and Country resolve to empty locally (0 static entries); panel shows explanatory message only. |
| 8 | `_chooseRoom()` room picker sheet | gifts_screen.dart:104 | — none | — | MISSING | No standalone gifts screen; GiftPanel is in-room only, never picks a room. |
| 9 | `_chooseRecipient(room)` | gifts_screen.dart:154 | Recipient picker (All-in-room default, multi-select) | ui/room/GiftPanel.kt:105,326 | PRESENT | Multi-recipient picker is a superset of Flutter's single recipient. |
| 10 | `_send(gift)` single send + balance update | gifts_screen.dart:225 | `sendGiftToRecipients` (local coins cut) | ui/room/RoomViewModel.kt:752 | PARTIAL | Local coins cut + effect; never calls server `sendGift` (BackendApi.kt:413 exists, unused by UI). |
| 11 | `BackendApi.sendGift` | infra/backend_api.dart:sendGift | `BackendApi.sendGift` | data/api/BackendApi.kt:413 | PRESENT | Ready-only API client, same signature incl. room/sender/receiver/gift/cost. |
| 12 | `BackendApi.giftCatalog` | infra/backend_api.dart:1505 | `BackendApi.giftCatalog` | data/api/BackendApi.kt:160 | PRESENT | Ready-only API client. |
| 13 | Gift combo (room send + combo count) | room gift combo | `giftCombo`, `Combo xN`, `comboSendLastGift()`, `resetGiftCombo()` | ui/room/RoomViewModel.kt:104,510,934; GiftPanel.kt:179 | PRESENT | Combo counter + re-send-last-gift present; parallel multi-recipient send per panel header. |
| 14 | Backpack tab / owned gifts | gifts_screen.dart:31 | `BackpackScreen`, `BackpackStore` (countOf/useGift/removeGift/addGift, expiry) | ui/gifts/BackpackScreen.kt:62; BackpackStore.kt:59,128,135,155,173 | PRESENT | Full local backpack incl. expiry text. |
| 15 | Custom tab / create custom gift | gifts_screen.dart:31 | `CustomGiftStore.create/delete`, `CustomGiftCreator` in panel | ui/gifts/CustomGiftStore.kt:99,116; GiftPanel.kt:570 | PRESENT | Local create/delete; `BackendApi.customGifts/createCustomGift` (BackendApi.kt:424,433) also present, unused by UI. |
| 16 | Gift search | — (not in gifts_screen) | `searchGifts()` | ui/gifts/GiftCatalog.kt:315 | PRESENT | Extra in native; no Flutter counterpart in this screen. |
| 17 | Gift favourites | — (not in gifts_screen) | `GiftFavorites` | ui/gifts/GiftCatalog.kt:330 | PRESENT | Extra in native (star toggle, persisted). |
| 18 | `totalGiftCost(gift, recipientCount)` | — (implicit in send) | `totalGiftCost()` | ui/gifts/GiftCatalog.kt:322 | PRESENT | Explicit multi-recipient total. |
| 19 | Gift media preview (SVGA/video/GLB) | widgets/gift_media_preview.dart | `SvgaGiftView`, `VideoGiftView`, `svgaKey`/`videoKey` on GiftItem | ui/room/SvgaGiftView.kt:52; VideoGiftView.kt:44; GiftCatalog.kt:20 | PARTIAL | SVGA (≥20,000 rule in `shouldPlaySvga`) + video players exist; no GLB/3D preview; all static `videoKey` are "" (server-only). |

§1 subtotal: 19 rows — PRESENT 14, PARTIAL 4, MISSING 1.

## §2 — Games

### 2a. Game list (`screens/games_screen.dart` 260 lines) → native `ui/room/GamesScreen.kt:90`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 20 | `GamesScreen` list (4 tiles) | games_screen.dart:177 | `GamesScreen` (Ludo / Girls / Greedy / Fruit / Game Rooms) | ui/room/GamesScreen.kt:64,90 | PRESENT | Same tiles plus Game Rooms entry. |
| 21 | `_openOnlineLudo()` server Ludo | games_screen.dart:39 | — none (no server Ludo screen) | — | MISSING | `BackendApi.ludoState/ludoRoll/ludoMove/ludoLeave/ludoReset` (BackendApi.kt:758–770) present but no UI calls them. |
| 22 | `_openLocalLudo(playerCount)` | games_screen.dart:51 | `LocalLudoScreen` via `LudoPlayerChooser` | ui/room/GamesScreen.kt:106; ui/games/LocalLudoScreen.kt:71,338 | PRESENT | 2/4-player local Ludo. |
| 23 | `_pickOnlinePair()` red-yellow / blue-green | games_screen.dart:61 | — none | — | MISSING | Local chooser picks only player count (2/4), never a colour pair. |
| 24 | `_openLudo()` room-vs-local branch | games_screen.dart:105 | Local branch only | ui/room/GamesScreen.kt:104 | PARTIAL | No-room → local works; in-room → online Ludo branch missing. |
| 25 | Girls Party tile (label "21s rounds") | games_screen.dart:192 | `GirlsPartyScreen` local 35s | ui/games/GirlsPartyScreen.kt:41 | PARTIAL | Native uses settled 35s rule, not the stale 21s label; H5 page is only a placeholder URL (H5Screen.kt:73). |
| 26 | Greedy Girl tile ("30s rounds • server-settled") | games_screen.dart:210 | `GreedyGirlScreen` local 35s | ui/games/GreedyGirlScreen.kt:43 | PARTIAL | Native uses settled 35s rule; no server settling (API present, UI never calls it). |
| 27 | "Use this room as Game Room" tile (`onGameRoom`) | games_screen.dart:232 | `GameRoomsScreen` entry | ui/room/GamesScreen.kt:136 | PARTIAL | Opens local game-rooms list; does not convert the current room in place. |
| 28 | Ludo tile | games_screen.dart:239 | Ludo tile → local only | ui/room/GamesScreen.kt:64 | PARTIAL | Local Ludo only; server Ludo missing (see #21). |

### 2b. Game rooms (`screens/game_room_screen.dart` 1,173 lines)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 29 | `GameRoomLobbyScreen` | game_room_screen.dart:17 | `GameRoomsScreen` | ui/games/GameRoomsScreen.kt:56 | PARTIAL | Local-only lobby (seeded rooms, SharedPreferences); no server list. |
| 30 | Lobby `_refresh()` | game_room_screen.dart:36 | `GameRoomStore` load | ui/games/GameRoomStore.kt:79 | PARTIAL | Local load only; `BackendApi.gameRooms` (BackendApi.kt:838) present, unused by UI. |
| 31 | Lobby `_create()` | game_room_screen.dart:55 | `GameRoomStore.createRoom()` | ui/games/GameRoomStore.kt:110 | PARTIAL | Local create only; `BackendApi.createGameRoom` (BackendApi.kt:841) present, unused by UI. |
| 32 | Lobby `_open(roomId, join)` | game_room_screen.dart:126 | `joinRoom()` + `GameRoomScreen` | ui/games/GameRoomStore.kt:126; GameRoomScreen.kt:73 | PARTIAL | Local join (+1 member); `BackendApi.gameRoom/joinGameRoom` (BackendApi.kt:844,847) present, unused by UI. |
| 33 | `SharedGameRoomScreen` (voice+chat+gifts+games) | game_room_screen.dart:214 | `GameRoomScreen` | ui/games/GameRoomScreen.kt:73 | PARTIAL | Same four pillars but all local-only; no Agora, no server members/chat/gifts. |
| 34 | `_connectVoice()` Agora | game_room_screen.dart:289 | — none | — | MISSING | Native room has only a local seated/mic flag; no Agora join. |
| 35 | `_toggleSpeaker()` | game_room_screen.dart:323 | — none | — | MISSING | No speakerphone toggle in native game room (only `micMuted`). |
| 36 | `_toggleMic()` | game_room_screen.dart:333 | `micMuted` toggle | ui/games/GameRoomScreen.kt:82 | PRESENT | Local mic mute toggle (no real audio path). |
| 37 | Shared `_refresh()` | game_room_screen.dart:373 | Local state only | ui/games/GameRoomScreen.kt:73 | PARTIAL | No server refresh; `BackendApi.gameRoom` (BackendApi.kt:844) present, unused. |
| 38 | `_sendChat()` | game_room_screen.dart:412 | Local chat append | ui/games/GameRoomScreen.kt:268 | PARTIAL | Local-only messages; `BackendApi.sendGameRoomMessage/gameRoomMessages` (BackendApi.kt:856,863) present, unused. |
| 39 | `_tapTogether()` | game_room_screen.dart:443 | — none | — | MISSING | No tap-together; `BackendApi.tapGameRoom` (BackendApi.kt:850) present, unused. |
| 40 | `_shareRoom()` | game_room_screen.dart:461 | — none | — | MISSING | No share action in native game room. |
| 41 | `_openInbox()` | game_room_screen.dart:469 | — none | — | MISSING | No inbox entry from game room. |
| 42 | `_showMembers()` | game_room_screen.dart:482 | Member count + host line only | ui/games/GameRoomScreen.kt:150 | PARTIAL | Count/host shown; no member list sheet. |
| 43 | `_sendGift()` in game room | game_room_screen.dart:526 | Quick gift picker (12 gifts, 100–100,000 coins, local coins) | ui/games/GameRoomScreen.kt:319,335 | PARTIAL | Local-only gift; no server send, no full catalogue, no combo. |
| 44 | `_openGames()` H5 Girls Party in room | game_room_screen.dart:647 | `showGame`/`showLudo` local games | ui/games/GameRoomScreen.kt:93 | PARTIAL | Local games only; H5 Girls Party URL is a placeholder (H5Screen.kt:73). |
| 45 | `_showRoomTools()` | game_room_screen.dart:720 | — none | — | MISSING | No room-tools panel in native game room. |
| 46 | `_showPowerMenu()` | game_room_screen.dart:773 | — none | — | MISSING | No owner power menu in native game room. |
| 47 | `_chatList()` | game_room_screen.dart:802 | Local chat list | ui/games/GameRoomScreen.kt:268 | PRESENT | Local chat list renders. |
| 48 | `_roomActions()` | game_room_screen.dart:842 | Voice + games row (Gift button, sit/mic) | ui/games/GameRoomScreen.kt:213 | PRESENT | Local action row present. |
| 49 | `_GameRoomTool` (TinniPanel tool) | game_room_screen.dart:1140 | — none | — | MISSING | No tool-tile widget in native game room. |

### 2c. Fruit Party (`screens/fruit_party_screen.dart` 1,743 lines) → native `ui/games/FruitPartyScreen.kt:42` + `BettingGame.kt:100` + `GameRound.kt`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 50 | `showFruitParty()` / `FruitPartyScreen` | fruit_party_screen.dart:11,27 | `FruitPartyScreen` → `BettingGameScreen` | ui/games/FruitPartyScreen.kt:42 | PRESENT | Entry + screen exist. |
| 51 | `_load()` round + myBets + history, 3s poll | fruit_party_screen.dart:105,251 | — UI: none (local clock only) | ui/games/BettingGame.kt:160 | PARTIAL | `BackendApi.fruitPartyRound/MyBets/History` (BackendApi.kt:708–714) present; `BettingGame` never calls them, no 3s poll. |
| 52 | `_applyState()` server state sync | fruit_party_screen.dart:309 | — none | — | MISSING | No server state applied; phase derived from local clock (`phaseFor`). |
| 53 | `_placeBet()` server bet | fruit_party_screen.dart:331 | Local `placeBet()` (cuts local coins) | ui/games/BettingGame.kt:219 | PARTIAL | Local bet works; `BackendApi.fruitPartyBet` (BackendApi.kt:724) present, unused by UI. |
| 54 | Queued bets: `_removeQueuedBet`, `_drainBetQueue`, `queuedDebit`, `_applyBetAck` | fruit_party_screen.dart:365,380,416 | — none | — | MISSING | No bet queue, no ack/drain; bets apply immediately. |
| 55 | Server-time sync `_estimatedServerNow`, `serverTimeAtSync` | fruit_party_screen.dart:133 | — none | — | MISSING | Local device clock only (`secondsSinceMidnight`). |
| 56 | 250ms clock (`clockTimer`) | fruit_party_screen.dart:117 | 250ms `delay(250)` loop | ui/games/BettingGame.kt:160 | PRESENT | Same 250ms tick. |
| 57 | `_mergeBetAmounts` / approved amounts; 8 fruits + multipliers | fruit_party_screen.dart:82,92 | `FRUIT_PARTY_CHOICES` (5/5/5/5/10/15/25/45), amounts 5,000–20,000,000 | ui/games/FruitPartyScreen.kt:20,37 | PRESENT | Fruits, multipliers and amounts match 1:1. |
| 58 | Light spins, stops on winner before popup (`_lightsSpinning`) | fruit_party_screen.dart:202 | `spinningLightIndex()` (fast 3s, stops last 2s) | ui/games/GameRound.kt:78 | PRESENT | Same spin-then-stop rule. |
| 59 | `_winningFruitKey` / `_winningGirlKey` | fruit_party_screen.dart:205,222 | `winnerIndexFor(round, choiceCount)` | ui/games/BettingGame.kt:79; GameRound.kt | PRESENT | Deterministic winner per round. |
| 60 | Last 7 results (`_history`, `_detailPanel`, `_historyThumb`) | fruit_party_screen.dart:184,1295,1324 | `GameResultsStore` + `keepLastSeven()` | ui/games/GameResultsStore.kt:17; GameRound.kt:175 | PRESENT | Last 7 kept, locally persisted (localStorage equivalent). |
| 61 | Result popup, 5s auto-dismiss (`_resultPopup`, `_phaseTab`) | fruit_party_screen.dart:907,1063 | `GamePhase.POPUP` 5s | ui/games/GameRound.kt:27,62 | PRESENT | 5s popup phase. |
| 62 | `_topWinners` strip | fruit_party_screen.dart:233 | — none | — | MISSING | No top-winners strip; only own last win shown. |
| 63 | `_girlTile`, `_gridPanel`, `_betTray`, `_betChip`, `_timerCell` UI | fruit_party_screen.dart:595,643,678,696,751 | `BettingGameContent` grid / chips / timer | ui/games/BettingGame.kt:142,306,381,461 | PARTIAL | Grid, chips and timer present; no girl tiles / fruit images (emoji only). |
| 64 | `_KissVideo`, `_MarqueeFrame` bulbs, `_lucky` strip | fruit_party_screen.dart:531,1539,1628 | — none | — | MISSING | No kiss video, marquee bulbs, or lucky strip in native betting game. |
| 65 | `_compact`, `_fruitEmoji`, `_resultLabel`, `_fruitWon`, `_winningGlyph` helpers | fruit_party_screen.dart:485,501,510,518,811 | Local equivalents in `BettingGameContent` | ui/games/BettingGame.kt:142 | PRESENT | Same formatting/label logic, local. |
| 66 | 30s round (20s bet + 5s result + 5s popup) | fruit_party_screen.dart:105 | `ROUND_SECONDS_30=30`, `BET_SECONDS_30=20` | ui/games/GameRound.kt:38 | PRESENT | Exact. |
| 67 | Round 1 restarts at midnight, 00:00–00:00 | fruit_party_screen.dart:105 | `roundNumberFor()` via `secondsSinceMidnight()` | ui/games/GameRound.kt:40,55 | PRESENT | Exact. |

### 2d. Greedy Girl (`screens/greedy_girl_screen.dart` 1,193 lines) → native `ui/games/GreedyGirlScreen.kt:43`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 68 | `showGreedyGirl()` / `GreedyGirlScreen` | greedy_girl_screen.dart:11,28 | `GreedyGirlScreen` → `BettingGameScreen` | ui/games/GreedyGirlScreen.kt:43 | PRESENT | Entry + screen exist. |
| 69 | `_load()` round/myBets/history, 3s poll + 250ms clock | greedy_girl_screen.dart:135,207 | Local clock only | ui/games/BettingGame.kt:160 | PARTIAL | `BackendApi.greedyGirlRound/MyBets/History` (BackendApi.kt:732–738) present; UI never calls them, no 3s poll. |
| 70 | `foods` 8 + multipliers; `betAmounts` 100–5,000,000 | greedy_girl_screen.dart:38,102 | `GREEDY_GIRL_CHOICES` (5/5/5/5/10/15/25/45), same amounts | ui/games/GreedyGirlScreen.kt:20,37 | PRESENT | Foods, multipliers, amounts match 1:1. |
| 71 | 25s bet + 5s result + 5s popup = 35s | greedy_girl_screen.dart:133 | `ROUND_SECONDS_35=35`, `BET_SECONDS_35=25` | ui/games/GameRound.kt:27,62 | PRESENT | Exact settled rule. |
| 72 | Centre girl in middle of board | greedy_girl_screen.dart:622 | `centreEmoji`/`centreLabel` = Greedy Girl | ui/games/GreedyGirlScreen.kt:37; BettingGame.kt:70 | PRESENT | Centre girl present in config. |
| 73 | `_playResultVideoOnce` / `_maybePlayCurrentResult` kiss video | greedy_girl_screen.dart:161,191 | — none | — | MISSING | No kiss/result video in native betting game. |
| 74 | Queued bets `_removeQueuedBet`, `_drainBetQueue`, `_applyBetAck` | greedy_girl_screen.dart:345,360,397 | — none | — | MISSING | No bet queue/ack, same as Fruit Party. |
| 75 | `_resultOverlay`, `_SparklePainter`, `_detailPanel`, `_positionedFood`, `_foodBubble` | greedy_girl_screen.dart:849,872,940,1059,1156 | Popup phase + emoji food grid | ui/games/BettingGame.kt:142; GameRound.kt:27 | PARTIAL | Result popup + food grid present; no sparkle painter, no positioned-food layout, no detail panel. |

### 2e. Girls Party (H5) → native `ui/games/GirlsPartyScreen.kt:41`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 76 | Girls Party H5 page (`H5Page.girlsParty`, `girls-party.html`) | h5/h5_page.dart:44; game_room_screen.dart:696 | Local `GirlsPartyScreen` + H5 placeholder URL | ui/games/GirlsPartyScreen.kt:41; ui/h5/H5Screen.kt:73 | PARTIAL | Real H5 page not wired (URL is `https://example.com/...`); local game substitutes. |
| 77 | No girl names (girls "#1"–"#6" only) | GirlsPartyScreen.kt doc | `BetChoice` "#1"–"#6" | ui/games/GirlsPartyScreen.kt:20 | PRESENT | Exact. |
| 78 | 35s round, last 7, midnight restart | (settled rule) | `ROUND_SECONDS_35`, `keepLastSeven`, `roundNumberFor` | ui/games/GameRound.kt:27,55,175 | PRESENT | Settled rule implemented locally. |

### 2f. Server Ludo (`screens/ludo_screen.dart` 989 + `games/ludo_game.dart` 179) — no native server screen

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 79 | `LudoScreen` server board + voice | ludo_screen.dart:10,39 | — none | — | MISSING | No server Ludo screen at all; only local Ludo + H5 placeholder (H5Screen.kt:72). |
| 80 | `LudoGame.applyServerState()` (player_count, color_pair, tokens, winner) | games/ludo_game.dart:102 | — none | — | MISSING | No server-state application; `BackendApi.ludoState` (BackendApi.kt:758) present, unused. |
| 81 | `_refresh()` / `_act()` roll & move via server | ludo_screen.dart:97,135 | — none (API only) | data/api/BackendApi.kt:758–770 | PARTIAL | `ludoState/ludoRoll/ludoMove/ludoLeave/ludoReset` present in API client; no UI. |
| 82 | `_toggleVoice()` in Ludo | ludo_screen.dart:167 | — none | — | MISSING | No voice in any native Ludo. |
| 83 | `_boardTurns` / `boardTurnsFor()` / `_rotatedCorner` / `_corners` (own colour bottom-left) | ludo_game.dart:71; ludo_screen.dart:205,217,222 | — none | — | MISSING | Local board has no per-player rotation. |
| 84 | `_TokenButton`, `_LudoBoardPainter.paint`, `_LudoGeometry.track/positionFor` | ludo_screen.dart:635,721,724,785,848 | `DrawScope.drawLudoBoard()` (52 track cells, port of `_BoardPainter`) | ui/games/LocalLudoScreen.kt:412,441 | PARTIAL | Local board painter exists; server screen's token buttons + geometry helpers have no equivalent. |

### 2g. Local Ludo (`screens/local_ludo_screen.dart` 302 + `games/local_ludo_game.dart` 120) → native `ui/games/LocalLudoScreen.kt` + `LocalLudoGame.kt`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 85 | `LocalLudoScreen` | local_ludo_screen.dart:7 | `LocalLudoScreen` | ui/games/LocalLudoScreen.kt:71 | PRESENT | Pass-and-play screen present. |
| 86 | `LocalLudoGame.roll()` (1–6, no-move → next turn) | local_ludo_game.dart:41 | `LocalLudoGame.roll()` | ui/games/LocalLudoGame.kt:94 | PRESENT | Same, dice injectable for tests. |
| 87 | `movableIndexes` | local_ludo_game.dart:50 | `movableIndexes` | ui/games/LocalLudoGame.kt:103 | PRESENT | Same rule (home needs 6, progress+ dice ≤57). |
| 88 | `move(index)` + win check (all 4 finished) | local_ludo_game.dart:59 | `move(index)` | ui/games/LocalLudoGame.kt:114 | PRESENT | Same. |
| 89 | `_capture()` safe squares {0,8,13,21,26,34,39,47} | local_ludo_game.dart:80 | `capture()`, `SAFE_SQUARES` same set | ui/games/LocalLudoGame.kt:75,135 | PRESENT | Exact set. |
| 90 | `_finishTurn(keepTurn)` (6 = roll again) | local_ludo_game.dart:98 | `finishTurn(keepTurn)` | ui/games/LocalLudoGame.kt:153 | PRESENT | Same. |
| 91 | `reset()` / `offsets` 0/13/26/39 | local_ludo_game.dart:34,109 | `reset()`, `OFFSETS` 0/13/26/39 | ui/games/LocalLudoGame.kt:68,164 | PRESENT | Same. |
| 92 | `_BoardPainter.paint` + `_cells` | local_ludo_screen.dart:187,192,204 | `drawLudoBoard()` | ui/games/LocalLudoScreen.kt:412,441 | PRESENT | Direct port noted in code. |
| 93 | `_PlayerChip` / `_label` / `_roll` / `_move` screen wiring | local_ludo_screen.dart:26,30,34,166 | Inline dice/status/move buttons; `LudoPlayerChooser` | ui/games/LocalLudoScreen.kt:180,338 | PARTIAL | Wiring present; no dedicated `_PlayerChip` composable. |

§2 subtotal: 71 rows (20–93, minus §1) — PRESENT 25, PARTIAL 26, MISSING 20. Recheck: 25+26+20=71 ✓

## §3 — VIP

### 3a. VIP home (`screens/vip_screen.dart` 1,244 lines) → native `ui/me/VipScreen.kt:54`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 94 | `VipScreen` home | vip_screen.dart:12 | `VipScreen` | ui/me/VipScreen.kt:54 | PRESENT | Home screen present. |
| 95 | `_HeroCard` (level hero) | vip_screen.dart:500 | Header text (level + name) inline | ui/me/VipScreen.kt:79 | PARTIAL | Level/name shown; no hero-card composable. |
| 96 | `_DailyRewardCard` claim card | vip_screen.dart:637 | Daily-reward section + Claim button (local) | ui/me/VipScreen.kt:100,184 | PRESENT | Claim flow present, local only. |
| 97 | `_showExp()` EXP dialog | vip_screen.dart:261 | — none | — | MISSING | No EXP-breakdown dialog. |
| 98 | `_changeId()` change unique ID | vip_screen.dart:313 | `UniqueIdScreen` (opened from VipScreen) | ui/me/VipScreen.kt:66,104,243 | PRESENT | Unique-ID screen wired; `BackendApi.changeVipUniqueId` (BackendApi.kt:474) also present. |
| 99 | `_showPrivilege()` privilege dialog | vip_screen.dart:354 | Privilege rows in level detail (no dialog) | ui/me/VipScreen.kt:269 | PARTIAL | Privilege text shown per level; no pop-up detail. |
| 100 | `_iconFor()` privilege icons | vip_screen.dart:426 | — none | — | MISSING | No per-privilege icon mapping. |
| 101 | `_compact()` / `_date()` formatting | vip_screen.dart:482,496 | Inline `"%,d".format(...)` | ui/me/VipScreen.kt:111 | PRESENT | Same formatting inline. |
| 102 | `_IdentificationSection` + `_showFramePreview` / `_showEntryPreview` | vip_screen.dart:774,839,863 | `VipCatalogScreen` detail (frame/entry text + `AnimatedVipFrame`) | ui/me/VipCatalogScreen.kt:54; AnimatedVipFrame.kt:53 | PARTIAL | Previews are emoji + Canvas animation, not R2 video/still previews. |
| 103 | `_MembershipPreview` | vip_screen.dart:934 | — none | — | MISSING | No membership-preview section. |
| 104 | `_FramePreview` | vip_screen.dart:1010 | `AnimatedVipFrame` (Canvas petal ring) | ui/components/AnimatedVipFrame.kt:53 | PARTIAL | Canvas approximation only; no WebM/VAP frame video. |
| 105 | `_EntryPreview` | vip_screen.dart:1048 | `EntryEffectOverlay` | ui/room/EntryEffectOverlay.kt:49 | PARTIAL | Entry overlay exists; preview is text/emoji, not the per-level entry video. |
| 106 | `_PrivilegeTile` | vip_screen.dart:1070 | Privilege rows in `VipLevelDetailScreen` | ui/me/VipScreen.kt:303 | PRESENT | Same title + description rows. |
| 107 | `_TogglePrivilege` (VIP preference toggles) | vip_screen.dart:1135 | — none (UI) | — | PARTIAL | No toggle UI; `BackendApi.updateVipPreference` (BackendApi.kt:471) present, unused by UI. |
| 108 | `VipRulesScreen` | vip_screen.dart:1165 | — (rules text inside VipScreen/catalogue detail) | ui/me/VipScreen.kt:54 | PARTIAL | No dedicated rules screen found; rules surface as detail text only. |

### 3b. Per-level section (`screens/vip_section_screen.dart` 1,175 lines) → native `VipLevelDetailScreen` + `VipCatalogScreen`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 109 | `VipSectionScreen` per-level page | vip_section_screen.dart:182 | `VipLevelDetailScreen` | ui/me/VipScreen.kt:269 | PARTIAL | Per-level page exists but covers only rewards + privileges (no animal/emblem/progress/identity/recharge). |
| 110 | `VipAnimal` 1–18 (Crown×4, Deer, Wolf, Eagle, Panther, Cobra, Lion, Tiger, Mammoth, Gorilla, Bear, Kraken, Leviathan, Phoenix, Dragon) | vip_section_screen.dart:38,55 | `VipCatalog.animalForLevel()` (cat/swan/dolphin/fox/deer/wolf/eagle/panther/cobra/lion/tiger/mammoth/gorilla/bear/kraken/leviathan/phoenix/dragon) | ui/me/VipCatalog.kt:31 | PRESENT | All 18 animals present (Flutter L1–4 display "Crown" emblem; native uses cat/swan/dolphin/fox from `vipFrameAnimals`). |
| 111 | `VipSectionColors` + `emblemGradient`/`emblemGlow`/`progressGradient`/`dragonFrameBlur`/`dragonFrameSpread` | vip_section_screen.dart:98,125,137,145,154,160 | — none | — | MISSING | No per-level colour/gradient/blur system in native. |
| 112 | `VipWinBanner` | vip_section_screen.dart:169 | — none | — | MISSING | No win banner. |
| 113 | `_TopBar` (back/help/settings) | vip_section_screen.dart:289 | `MeSubHeader` | ui/me/VipScreen.kt:269 | PARTIAL | Back header only; no help/settings actions. |
| 114 | `_LevelTabs` (1–18 tab strip) | vip_section_screen.dart:393 | — none | — | MISSING | Levels reached by tapping list rows; no 1–18 tab strip. |
| 115 | `_Emblem` (animal emblem) | vip_section_screen.dart:461 | Emoji + `AnimatedVipFrame` in catalogue detail | ui/me/VipCatalogScreen.kt:66 | PARTIAL | Emoji emblem only; no emblem artwork. |
| 116 | `_ProgressBar` (EXP progress to next level) | vip_section_screen.dart:567 | — none | — | MISSING | No EXP progress bar (no EXP totals shown per level in detail). |
| 117 | `_IdentityGrid` / `_IdentityItem` | vip_section_screen.dart:715,790 | — none | — | MISSING | No identity grid. |
| 118 | `_RewardCard` | vip_section_screen.dart:826 | `VipData.rewardsFor(level)` rows | ui/me/VipData.kt:rewardsFor; VipScreen.kt:269 | PARTIAL | Rewards listed as text rows, not reward cards. |
| 119 | `_PrivilegesGrid` / `_PrivilegeItem` list | vip_section_screen.dart:913,972 | `VipData.privilegesFor(level)` rows | ui/me/VipData.kt:privilegesFor; VipScreen.kt:303 | PRESENT | Same per-level privilege filtering. |
| 120 | `_RechargeBanner` | vip_section_screen.dart:1069 | — none | — | MISSING | No recharge banner. |
| 121 | `_GoldDivider` / `_SectionTitle` | vip_section_screen.dart:653,683 | `MeSectionLabel` | ui/me/VipScreen.kt:269 | PARTIAL | Section labels exist; no gold divider styling. |

### 3c. VIP support (`screens/vip_support_screen.dart` 217 lines) → native `VipSupportScreen` inside `VipScreen.kt:330`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 122 | `VipSupportScreen` tickets list | vip_support_screen.dart:5 | `VipSupportScreen` (local tickets) | ui/me/VipScreen.kt:330 | PARTIAL | List + form present but local-only; `BackendApi.vipSupportTickets` (BackendApi.kt:480) present, unused. |
| 123 | `_reload()` | vip_support_screen.dart:22 | Local load from `MeLocalStore` | ui/me/VipScreen.kt:330 | PARTIAL | Local reload only, no server fetch. |
| 124 | `_newTicket()` create | vip_support_screen.dart:24 | Local submit (`onSubmit`) | ui/me/VipScreen.kt:330 | PARTIAL | Saved locally; `BackendApi.createVipSupportTicket` (BackendApi.kt:483) present, unused. |
| 125 | `_VipTicketThread` + `_send()` reply | vip_support_screen.dart:101,124 | — none | — | MISSING | No thread/reply UI; `BackendApi.vipSupportTicket/replyVipSupportTicket` (BackendApi.kt:486,489) present, unused. |

### 3d. Daily reward dialog (`screens/vip_daily_reward_dialog.dart` 208 lines)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 126 | `showVipDailyRewardDialog()` | vip_daily_reward_dialog.dart:9 | Inline daily-reward card in `VipScreen` (no dialog) | ui/me/VipScreen.kt:100 | PARTIAL | Claim exists inline; no dialog; `BackendApi.vipDailyRewardStatus/claimVipDailyReward` (BackendApi.kt:465,468) present, unused by UI (local `MeLocalStore.claimVipDaily()` used). |
| 127 | Claimed-amount display (`dailyRewardClaimedCoins`) | vip_daily_reward_dialog.dart:104 | Claimed state text | ui/me/VipScreen.kt:184 | PRESENT | Claimed/Claim state shown. |
| 128 | VIP5 gate ("Unlocks at VIP 5") | vip_daily_reward_dialog.dart:128 | VIP5 gate notice | ui/me/VipScreen.kt:188 | PRESENT | Same gate. |

### 3e. VIP policy (`vip/vip_policy.dart` 260 lines) → native `ui/me/VipData.kt` + `VipCatalog.kt` + `ModelsGifts.kt` (`VipStatus` fields)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 129 | `maxLevel = 18` | vip_policy.dart:41 | `VipData.MAX_LEVEL = 18` | ui/me/VipData.kt:11 | PRESENT | Exact. |
| 130 | `levels` EXP ladder (450 … 1,500,000; $×150) | vip_policy.dart:57 | `VipCatalog.totalExpForLevel()` | ui/me/VipCatalog.kt:186 | PRESENT | Same cumulative EXP values. |
| 131 | `privileges` list (51 items) | vip_policy.dart:78 | `VipData.privileges` (51 items) | ui/me/VipData.kt:44 | PRESENT | 51/51 — all present incl. the 6 L1–2 items (Batch 3, verified vs Flutter). |
| 132 | `ruleFor()` / `unlockedAt()` | vip_policy.dart:143,148 | `privilegesFor()` / `appliesTo()` | ui/me/VipData.kt:privilegesFor | PRESENT | Same filtering incl. maxLevel. |
| 133 | `freeSayHiUses = 4`, `freeSayHiMaxWords = 30` | vip_policy.dart:42 | `MeLocalStore.SAY_HI_FREE_PER_DAY`, word-count check; `SayHiScreen` | ui/me/MeLocalStore.kt:54,291; SayHiScreen.kt:41,57 | PRESENT | 4/day, 30 words enforced locally; `BackendApi.sendVipSayHi` (BackendApi.kt:477) also present. |
| 134 | `friendLimit()` / `friendBonus()` | vip_policy.dart:151,153 | `VipStatus.friendLimit` field only | data/api/ModelsGifts.kt:670 | PARTIAL | Server field exists; no local function. |
| 135 | `maxRoomSeats() = 42` | vip_policy.dart:156 | — none | — | MISSING | No local function or field found. |
| 136 | `messageRetentionDays()` (30/45) | vip_policy.dart:161 | `VipStatus.messageRetentionDays` field only | data/api/ModelsGifts.kt:709 | PARTIAL | Server field exists; no local function. |
| 137 | `showIdStyleLevel()` (cap 14) | vip_policy.dart:167 | `VipStatus.showIdStyleLevel` field only | data/api/ModelsGifts.kt:712 | PARTIAL | Server field exists; no local function. |
| 138 | `expMultiplier()` / `coinsBonusRate()` / `giftDiscountRate()` (1.1x/1.2x/1.4x/1.5x; +5/+10/+20%; 10/20/30%) | vip_policy.dart:178,191,202 | `VipStatus.expMultiplier/coinsBonusPct/giftDiscountPct` fields only | data/api/ModelsGifts.kt:658,661,664 | PARTIAL | Server fields exist; no local computation functions. |
| 139 | `nameColours` (VIP5–17) + `nameColourForLevel()` / `nameGradientForLevel()` (VIP18 gold→red) | vip_policy.dart:214,232,239 | — none | — | MISSING | No name-colour/gradient function or mapping anywhere in native (grep: zero hits). |
| 140 | `hasAntiMute()` (VIP13+) / `canEnterVipOnlyRoom()` | vip_policy.dart:246,251 | — none (only `vipOnlyLevel` room fields) | data/api/Models.kt:522,550 | MISSING | No local anti-mute or VIP-room-entry check. |
| 141 | `validityDays()` (30 / 60 for VIP16–18) | vip_policy.dart:258 | `VipCatalog.validityDaysForLevel()` | ui/me/VipCatalog.kt:221 | PRESENT | Same 30/60 rule. |

### 3f. VIP visual assets (`vip/vip_visual_assets.dart` 1,332 lines) → native `ui/me/VipCatalog.kt` + `VipData.kt`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 142 | `vipFrameAnimals` 1–18 | vip_visual_assets.dart:159 | `VipCatalog.animalForLevel()` | ui/me/VipCatalog.kt:31 | PRESENT | Same 18 animals. |
| 143 | `vipAnimatedFrameAnimals` + `vipFrameVideoKeys`/`vipFrameStillKeys`/`vipFrameVapKeys` (WebM/VAP, VIP5–18) | vip_visual_assets.dart:182,200,207,254 | `animated = level >= 5` flag only | ui/me/VipCatalog.kt:84 | PARTIAL | Animated-vs-still split kept; no per-level WebM/PNG/VAP R2 keys. |
| 144 | `vip13SecondFrameStillKey/VapKey/VideoKey` | vip_visual_assets.dart:218,220,222 | — none | — | MISSING | No second-frame variant for VIP13. |
| 145 | `vipEntryEffectAnimals` + `vipEntryEffectKeys` | vip_visual_assets.dart:308,333 | `VipCatalog.entryEffects()` | ui/me/VipCatalog.kt:166 | PRESENT | Per-level entry effects listed (name/animal only, no R2 keys). |
| 146 | `EntryEffectCircle` + `vipEntryEffectAspectRatios`/`vipEntryEffectCircles` | vip_visual_assets.dart:360,380,404 | — none | — | MISSING | No entry-effect circle geometry/aspect data. |
| 147 | `vipTagAnimals` + `vipTagKeys` | vip_visual_assets.dart:436,458 | `VipCatalog.tags()` | ui/me/VipCatalog.kt:97 | PRESENT | 18 tags present (name/animal only, no R2 keys). |
| 148 | `vipMedalAnimals` + `vipMedalKeys` (shield 1–4) | vip_visual_assets.dart:485,493 | `VipCatalog.vipMedals()` (shield ≤4) | ui/me/VipCatalog.kt:106 | PRESENT | 18 medals, shield rule kept. |
| 149 | `rocketMedalKeyForLevel()` / `rocketMedalUrlForLevel()` | vip_visual_assets.dart:534,540 | `VipCatalog.rocketMedals()` + `VipData.rocketTier()` (tier names only) | ui/me/VipCatalog.kt:112; VipData.kt:rocketTier | PARTIAL | Tier names present; no R2 medal keys/URLs. |
| 150 | `kMedalTypeLevels` / `kAchievementMedalSlugs` (6 achievement medals × Lv.1–10) | vip_visual_assets.dart:555,567 | `MEDAL_TYPE_LEVELS` + `ACHIEVEMENT_MEDALS` / `ACHIEVEMENT_MEDAL_SLUGS` | ui/me/MedalScreen.kt:125+ | PRESENT | Exact port (Batch 3, values verified vs Flutter). |
| 151 | `GiftRibbonTier` / `GiftRibbonStyle` / `giftRibbonStyles` / `GiftRibbonPanelColors` | vip_visual_assets.dart:813,815,830,937 | `GiftRibbon` model + banner | data/api/ModelsGifts.kt:102; ui/room/GiftRibbon.kt | PRESENT | Batch 2: ribbon banner built + published from `RoomViewModel.applyGiftSend`. |
| 152 | `vipProfileCardAnimAnimals` / `StillAnimals` / `FrameAnimAnimals` | vip_visual_assets.dart:1030,1051,1155 | `VipCatalog.profileCards()` (animated flag only) | ui/me/VipCatalog.kt:174 | PARTIAL | 18 profile cards listed; no anim/still/frame-anim animal maps or video keys. |
| 153 | `vipBadgeAnimals` / `vipBadgeAnimationMs` | vip_visual_assets.dart:1247,1278 | — none | — | MISSING | No badge animal/animation table. |
| 154 | R2 resolvers: `kVipVisualR2PublicBaseUrl`, `storePngUrl`, `resolveVipVisualAssetUrl`, `isDirectR2AssetKey` | vip_visual_assets.dart:54,115,119,136 | `AssetUrls.kt` (R2 key → URL, private bucket) | data/AssetUrls.kt:9,81 | PARTIAL | R2 URL helper exists; VIP frame/tag/medal keys are not wired to it. |
| 155 | `fruitPartyGirlByFruitKey` / `fruitPartyGirlKissKey/Url` / `fruitPartyGirlStillKey/Url` | vip_visual_assets.dart:741,753,759,764,768,771 | — none | — | MISSING | No girl image/kiss keys; Fruit Party uses emoji only. |
| 156 | `greedyGirlKissEmoteKey/Url`, `greedyGirlBackgroundKey/Url` | vip_visual_assets.dart:712,716,722,726 | — none | — | MISSING | No kiss-emote/background keys; Greedy Girl uses emoji only. |
| 157 | `kPandaEmoteNames` / `kPandaEmoteLabels` / `isPandaEmoteName()` | vip_visual_assets.dart:623,647,671 | — none | — | MISSING | No panda-emote table in native. |

§3 subtotal: 64 rows (#94–157) — PRESENT 19, PARTIAL 25, MISSING 20. (Count: 3a 5/6/3; 3b 2/4/6 — incl. #121; 3c 0/3/1; 3d 2/1/0; 3e 5/5/3; 3f 5/6/5 = P19, PART25, M20; 19+25+20=64 ✓)

## §4 — Store (`screens/cosmetics_shop_screen.dart` 806 lines) → native `ui/store/StoreScreen.kt:78` + `StoreCatalog.kt` + `CosmeticsStore.kt`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 158 | `CosmeticsShopScreen` | cosmetics_shop_screen.dart:12 | `StoreScreen` | ui/store/StoreScreen.kt:78 | PRESENT | Store screen present. |
| 159 | `_categories` 10 (Profile, Unique ID, Ring, Entrance, Vehicles, VIP Banner, Chat Box, Profile Background, Frame, Room Theme) | cosmetics_shop_screen.dart:34 | `StoreCatalog.categories` (same 10, same order) | ui/store/StoreCatalog.kt:150 | PRESENT | Identical order/labels. |
| 160 | `_load()` via `backend.cosmetics()` | cosmetics_shop_screen.dart:78 | Local catalogue load | ui/store/StoreScreen.kt:78 | PARTIAL | `BackendApi.cosmetics` (BackendApi.kt:446) present; UI loads local `StoreCatalog` only. |
| 161 | `_buy()` via `purchaseCosmetic()` | cosmetics_shop_screen.dart:163 | `CosmeticsStore.buy()` (local, free) | ui/store/CosmeticsStore.kt:119 | PARTIAL | Buy/own works locally, always free; `BackendApi.purchaseCosmetic` (BackendApi.kt:453) present, unused by UI. |
| 162 | `_send()` gift a cosmetic (confirm dialog + `purchaseCosmetic` with recipient) | cosmetics_shop_screen.dart:190 | — none | — | MISSING | No send-as-gift flow; API supports `recipientUserId` (BackendApi.kt:453) but UI never uses it. |
| 163 | `_equip()` via `equipCosmetic()` | cosmetics_shop_screen.dart:276 | `CosmeticsStore.equip()` | ui/store/CosmeticsStore.kt:131 | PRESENT | Equip works locally (one per kind). |
| 164 | Unequip (via equip flow / bag Take off) | cosmetics_shop_screen.dart:276 | `CosmeticsStore.unequip(kind)` + BagScreen "Take off" | ui/store/CosmeticsStore.kt:140; StoreScreen.kt:525 | PRESENT | Unequip present. |
| 165 | `_selectCategory()` / `initialKind` | cosmetics_shop_screen.dart:299,70 | Category state + initial handling | ui/store/StoreScreen.kt:88 | PRESENT | Category switching present. |
| 166 | `_preview()` 3D ModelViewer preview | cosmetics_shop_screen.dart:486 | — none (note in code: "3D previews stay in the WebView store (no SceneView yet)") | ui/store/StoreScreen.kt:66,515 | MISSING | No 3D preview; emoji stills only, WebView store deferred. |
| 167 | `_productCard()` | cosmetics_shop_screen.dart:620 | `StoreItemRow` + `StoreItemDetailScreen` | ui/store/StoreScreen.kt:288,336 | PRESENT | Card + detail present. |
| 168 | Bag + expiry countdown (owned items, Use / Take off) | cosmetics_shop_screen.dart:442 | `BagScreen` + `cosmeticRemainingText()` + `OwnedCosmetic.isExpired()` | ui/store/StoreScreen.kt:525; CosmeticsStore.kt:16,26 | PRESENT | Bag + expiry present. |
| 169 | `_zeroCoinBuyFrameIds` (5 free frames) | cosmetics_shop_screen.dart:47 | All items free locally (no per-ID set) | ui/store/CosmeticsStore.kt:46 | PARTIAL | Free-buy behaviour matches in effect; the specific 5-frame ID set is not modelled. |
| 170 | Unique ID category (opens buy flow) | cosmetics_shop_screen.dart:34,117 | Category opens `UniqueIdScreen` | ui/store/StoreScreen.kt:126 | PARTIAL | Tab routes to UniqueIdScreen; not a store buy flow. |
| 171 | VIP Banner / Room Theme kinds | cosmetics_shop_screen.dart:34 | Tabs exist (`vip_banner` note; `room_theme` lists themes as free, pick-in-room) | ui/store/StoreScreen.kt:231,247 | PARTIAL | Tabs render; no buyable banner items, themes not bought here. |

§4 subtotal: 14 rows — PRESENT 7, PARTIAL 5, MISSING 2.

## §5 — Rankings + Rocket

### 5a. Global ranking (`screens/ranking_screen.dart` 315 lines) → native `ui/party/RankingsScreen.kt:97`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 172 | `RankingScreen` tabs Room / Send gifts / Charm / Game | ranking_screen.dart:23 | `GlobalRankingsScreen` (all 4 tabs) | ui/rankings/GlobalRankingsScreen.kt:127 | PRESENT | Batch 2: all 4 tabs exist with local rows; server rows at connect time. |
| 173 | `_load()` via `globalRanking(kind, period)` | ranking_screen.dart:39 | Local `rankedRooms()` (deterministic, same rooms reordered) | ui/party/RankingsScreen.kt:74 | PARTIAL | `BackendApi.globalRanking` (BackendApi.kt:334) present; UI uses local placeholder rooms. |
| 174 | `_periods` day/week/month | ranking_screen.dart:25 | `RankingPeriod` Daily/Weekly/Monthly | ui/party/RankingsScreen.kt:103,141 | PRESENT | Same three periods. |
| 175 | `_periodLabel()` / `_compact()` (B/M/K) | ranking_screen.dart:77 | Period labels + room ordering | ui/party/RankingsScreen.kt:141 | PRESENT | Period labels present (compact formatting inline in rows). |
| 176 | `_openRow()` room → open room | ranking_screen.dart:77 | `onOpenRoom(room)` | ui/party/RankingsScreen.kt:101,196 | PRESENT | Room row opens room. |
| 177 | `_openRow()` user → public profile + anonymous guard (VIP11+/VIP18) | ranking_screen.dart:77 | — none | — | MISSING | No user-profile open from ranking; no anonymous-row guard. |

### 5b. Room gift ranking (`screens/room_gift_ranking_screen.dart` 403 lines) → native `ui/room/GiftRankingScreen.kt:78`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 178 | `RoomGiftRankingScreen` | room_gift_ranking_screen.dart:17 | `GiftRankingScreen` | ui/room/GiftRankingScreen.kt:78 | PARTIAL | Screen exists but rows are labelled sample data; only the "You" row is real (local sent total). |
| 179 | `_load()` via `roomGiftRanking(period)` | room_gift_ranking_screen.dart:68 | Local rows, no load | ui/room/GiftRankingScreen.kt:78 | PARTIAL | `BackendApi.roomGiftRanking` (BackendApi.kt:331) present; UI never calls it. |
| 180 | 3s poll (`_pollTimer`) | room_gift_ranking_screen.dart:63 | — none | — | MISSING | No polling. |
| 181 | `_avatar()` (R2 avatar images) | room_gift_ranking_screen.dart:116 | — none (names only) | ui/room/GiftRankingScreen.kt:78 | MISSING | No avatars in rows. |
| 182 | `_monthTopBanner()` (month top gifter) | room_gift_ranking_screen.dart:132 | `MonthTopBanner` on Monthly tab | ui/rankings/RoomMonthTopBanner.kt; ui/room/GiftRankingScreen.kt | PRESENT | Batch 2: month-top banner on the Monthly tab + chip in the room header. |
| 183 | Period tabs day/week/month | room_gift_ranking_screen.dart:36 | Daily/Weekly/Monthly tabs (same rows) | ui/room/GiftRankingScreen.kt:78 | PRESENT | Tabs present; all periods show identical rows (no backend split). |

### 5c. Rocket (`screens/rocket_room_screen.dart` 1,209 lines + `utils/rocket_progress.dart` + `utils/rocket_top_rewards.dart`) → native `ui/room/RocketSheet.kt:41`

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 184 | `RocketRoomPage` full page (header, seats, ladder, centre rocket, bottom panel) | rocket_room_screen.dart:34,342 | `RocketLevelScreen` | ui/room/RocketLevelScreen.kt | PRESENT | Batch 2: full rocket level page built (b2-roomgifts) + wired as RoomSheet.ROCKET_LEVEL. |
| 185 | `_loadRewardStatus()` / `_claimPool()` via `roomRocketRewardStatus` / `claimRoomRocketReward` | rocket_room_screen.dart:173,194 | Local chest claim (1,000 coins, local) | ui/room/RocketSheet.kt:133; RoomViewModel.kt:1659 | PARTIAL | `BackendApi.roomRocketRewardStatus/claimRoomRocketReward` (BackendApi.kt:337,340) present; UI uses local claimed state. |
| 186 | `_tickCountdown()` (deadline countdown) | rocket_room_screen.dart:156 | — none | — | MISSING | No countdown (Flutter itself notes no backend deadline exists). |
| 187 | `_showHelp()` / `_showRecords()` | rocket_room_screen.dart:239,269 | Recent-launches list only (last 5, local) | ui/room/RocketSheet.kt:198 | PARTIAL | Records list present locally; no help dialog, no per-level record dialog. |
| 188 | `_buildHeader()` / `_buildTotalRow()` (today's room gift total drives level) | rocket_room_screen.dart:387,438 | — none | — | MISSING | No gift-total-driven level; native level rises only on local launches. |
| 189 | `_buildSeatsRow()` / `_buildMiddleRow()` | rocket_room_screen.dart:493,568 | — none | — | MISSING | No seats/middle row in sheet. |
| 190 | `_buildLadder()` Lv.1–18 | rocket_room_screen.dart:585 | Level 1..18 progress bar | ui/room/RocketSheet.kt:41 | PARTIAL | Level/progress shown; no 18-rung ladder. |
| 191 | `_buildRocketCentre()` + `_StarfieldPainter` / `_LaunchPadPainter` | rocket_room_screen.dart:665,1153,1170 | — none | — | MISSING | No rocket artwork or starfield/launch-pad painters. |
| 192 | `_buildProgressBar()` | rocket_room_screen.dart:727 | `LinearProgressIndicator` | ui/room/RocketSheet.kt:41 | PRESENT | Progress bar present. |
| 193 | `_buildTopThreeRow()` / `_buildRewardCards()` / `_rewardCards()` / `_poolCard()` / `_rewardCard()` (top-3 rewards) | rocket_room_screen.dart:790,977,1048,1081,1109 | Reward chest only | ui/room/RocketSheet.kt:133 | MISSING | No top-3 row, no reward/pool cards. |
| 194 | `rocketStageTargets` / `calculateRocketProgress()` | utils/rocket_progress.dart:1,26 | — none | — | MISSING | No stage-target table or progress calculation. |
| 195 | `rocketTopRewardsForLevel()` / `rocketTopRewardForRank()` / `RocketTopReward` | utils/rocket_top_rewards.dart:35,87,98 | `VipCatalog.rocketMedals()` tier names only | ui/me/VipCatalog.kt:112 | MISSING | No top-reward table (VIP days / launch coins per rank). |
| 196 | `_openGiftRanking()` from rocket page | rocket_room_screen.dart:481 | — none (sheet has no link) | — | MISSING | No gift-ranking entry from rocket sheet. |

§5 subtotal: 25 rows (#172–196) — PRESENT 5, PARTIAL 7, MISSING 13. (5a 3/2/1; 5b 1/2/3; 5c 1/3/9 = P5, PART7, M13; 5+7+13=25 ✓)

## §6 — Shared widgets used by these areas

| # | Flutter widget | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 197 | `VipAnimatedFrame` (+ `_VipAnimatedFrameAuto`, `_PremiumVectorFramePainter`, `_ButterflyFrameBasePainter`, `_FrameTheme`, `_VipRingPainter`) | widgets/vip_animated_frame.dart:98,169,708,1648,1923,2026 | `AnimatedVipFrame` (Compose Canvas: 12 rotating gold petals + shimmer + glow) | ui/components/AnimatedVipFrame.kt:44,53 | PARTIAL | Canvas approximation only; no VAP/WebM-alpha video, no butterfly/vector frame painters. |
| 198 | `_VipAnimatedFrameAuto` (auto variant) | widgets/vip_animated_frame.dart:169 | — none | — | MISSING | No auto variant. |
| 199 | `VehicleEntryEffect` / `VehicleShowcase` (+ `_EntryVehiclePainter`, `_EntryBackdropPainter`) | widgets/vehicle_entry_effect.dart:7,72,249,287 | `vehicleEmojiForVipLevel()` + `EntryEffectOverlay` | ui/me/VipCatalog.kt:155; ui/room/EntryEffectOverlay.kt:49 | PARTIAL | Vehicle emoji + entry overlay exist; no vehicle video/painter/showcase. |
| 200 | `VipChatBubble` / `VipBubbleTheme` / `VipBubbleBadge` / `VipBubbleText` (+ `_VipBubblePainter`, edge effect) | widgets/vip_chat_bubble.dart:53,69,313,369,402,478,565 | Generic `ChatBubble(isMine, senderName, text)` in RoomScreen (no VIP tiers) | ui/room/RoomScreen.kt:1000,1019 | PARTIAL | Plain chat bubble exists; no VIP tier theming, badge, or bubble painter. |
| 201 | `GiftRibbonBanner` | widgets/gift_ribbon_banner.dart:41 | `GiftRibbon` banner in shared top slot | ui/room/GiftRibbon.kt; ui/room/RoomScreen.kt | PRESENT | Batch 2: ribbon banner built + wired (VIP gift publish in `applyGiftSend`). |
| 202 | `TopRoomBanner` / `TopBannerKind` (gift/lucky/game/rocket/vip/event) | widgets/top_room_banner.dart:28,30 | — none | — | MISSING | No top-room banner widget. |
| 203 | `LevelMedal` / `ProfileMedalChip` (+ `MedalSeries`) | widgets/level_medal.dart:8,31,259 | `VipCatalog.vipMedals()/rocketMedals()` data + `MedalScreen` | ui/me/VipCatalog.kt:106,112; MedalScreen.kt:50 | PARTIAL | Medal data + medal screen exist; no `LevelMedal` widget rendering the R2 medal art. |
| 204 | `IdLevelTag` / `WealthTag` / `_TagPill` | widgets/level_tag.dart:53,138,162 | `VipCatalog.tags()` data only | ui/me/VipCatalog.kt:97 | MISSING | Tag data exists; no tag-pill widget. |
| 205 | `RankingShield` / `RankingShieldEntry` / `_ShieldColumn` | widgets/ranking_shield.dart:23,56,173 | — none | — | MISSING | No ranking-shield widget. |
| 206 | `VipNameText` / `vip_tag_image` / `vip_show_id_text` (name colours, Show-ID) | widgets/vip_name_text.dart; vip_tag_image.dart; vip_show_id_text.dart | — none | — | MISSING | No name-colour text widget (see #139); tag data only in `VipCatalog`. |
| 207 | `vip_entry_effect_banner` | widgets/vip_entry_effect_banner.dart | `EntryEffectOverlay` | ui/room/EntryEffectOverlay.kt:49 | PARTIAL | Entry overlay exists; banner variant not reproduced. |
| 208 | `vip_badge_video` / `vip_frame_alpha_video` (VAP/WebM-alpha) | widgets/vip_badge_video.dart; vip_frame_alpha_video.dart | — none | — | MISSING | No VAP/WebM-alpha player (deferred per AnimatedVipFrame.kt header). |
| 209 | `gift_media_preview` (SVGA/video/GLB gift preview) | widgets/gift_media_preview.dart | `SvgaGiftView` + `VideoGiftView` | ui/room/SvgaGiftView.kt:52; VideoGiftView.kt:44 | PARTIAL | SVGA + video players exist; no GLB preview. |
| 210 | `rocket_reward_frame_preview` | widgets/rocket_reward_frame_preview.dart | — none | — | MISSING | No rocket reward-frame preview. |
| 211 | `profile_card_anim_background` | widgets/profile_card_anim_background.dart | — none | — | MISSING | No animated profile-card background widget. |
| 212 | `transparent_artwork_image` / `frame_artwork_data` (transparent PNG/WebP art loader) | widgets/transparent_artwork_image.dart; frame_artwork_data.dart | — none (emoji stills only) | — | MISSING | No transparent-artwork loader; VIP/store previews use emoji. |

§6 subtotal: 16 rows — PRESENT 0, PARTIAL 7, MISSING 9. (PART: #197,199,200,201,203,207,209 = 7; MISSING: 9 ✓)

## Totals

| Section | Rows | PRESENT | PARTIAL | MISSING |
|---|---|---|---|---|
| §1 Gifts catalogue | 19 | 14 | 4 | 1 |
| §2 Games | 71 | 25 | 26 | 20 |
| §3 VIP | 64 | 19 | 25 | 20 |
| §4 Store | 14 | 7 | 5 | 2 |
| §5 Rankings + Rocket | 25 | 5 | 7 | 13 |
| §6 Shared widgets | 16 | 0 | 7 | 9 |
| **Total** | **209** | **70** | **74** | **65** |

209 = 70 + 74 + 65 ✓ (note: §3 is 64 rows, §5 is 25 rows — earlier draft subtotal for §3 said 64 and §5 25, so grand total is 209, not 204).

## Key findings for the parent

1. **Gifts are the strongest area.** Catalogue counts match exactly (Normal 33 / Lucky 65 / CP 19 / Exclusive 4, 121 total); 10 categories, recipient picker, combo, backpack, custom gifts all present. Gaps: no standalone gifts screen / room picker, Gift Box + Country tabs are empty locally, and the panel never calls the ready server `giftCatalog`/`sendGift` — everything is local-only.
2. **Games are local-only simulations.** Round rules are faithfully ported (Fruit 30s 20+5+5, Girls/Greedy 35s 25+5+5, 250ms clock, light stops on winner, last-7, midnight restart, exact multipliers/amounts, local Ludo engine 1:1 incl. safe squares). But **no server betting at all**: Fruit/Greedy `_load`/`_placeBet`/queues/server-time are missing in UI while `BackendApi` fruit/greedy/ludo/game-room functions all exist unused; server Ludo has no screen; game rooms have no Agora voice, no tap-together/share/inbox/tools/power menu; Girls Party H5 is a placeholder URL.
3. **VIP is data-rich, UI-thin.** EXP ladder, 18 animals, 18 frames/tags/medals/vehicles/entry effects/profile cards, daily-reward formula, validity 30/60, Say Hi 4/day × 30 words all present. Gaps: 6 of 51 privileges missing (all L1–2: VIP Logo, Headframe, Display at the front, View Visitors, EXP Boost 1.1x, Chat Bubble); no name-colour/gradient function at all; no EXP progress bar, level tabs, identity grid, recharge banner, win banner; support is local-only with no ticket thread/reply; daily reward is an inline card, not the dialog, and never calls the server claim.
4. **Store is local-free.** All 10 categories in Flutter order, buy/equip/unequip/bag + expiry present. Gaps: no 3D ModelViewer preview (no SceneView), no gift-a-cosmetic flow, server `cosmetics/purchase/equip/unequip` never called by UI.
5. **Rankings + Rocket are the weakest.** Global ranking is Room-only with local placeholder rooms; room gift ranking is sample data (only "You" real) with no 3s poll, avatars, or month-top banner; Rocket is a small sheet (level + launch + 1,000-coin chest) vs the full Flutter page — no gift-total-driven level, ladder, seats, top-3 rewards, stage targets, or reward tables.
6. **Shared widgets:** only `AnimatedVipFrame` has a real native Canvas equivalent (petal ring, no VAP/WebM/butterfly painters). No native equivalents for TopRoomBanner, RankingShield, IdLevelTag/WealthTag, VipNameText (name colours), VAP/alpha-video players, rocket reward-frame preview, or transparent-artwork loading; chat bubble, gift ribbon, level medal, entry banner and gift preview are partial (data/model or generic version only).
---

# §5 — Family / CP / Social (child `0a4fd1fe`)

**Method:** every row checked by grep in code. Flutter: `~/workspace/vybed-work/apps/mobile/lib/`. Native: `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/`.

**Headline finding — the single biggest gap, affecting almost every row:** **native UI screens make ZERO `BackendApi` calls** (verified: `grep -c 'BackendApi\.|api\.'` = 0 in `FamilyScreen.kt`, `FamilyDetailScreen.kt`, `FamilyManageScreens.kt`, `FamilyVaultScreen.kt`, `FamilyWeeklyScreen.kt`, `CpScreen.kt`, `CpRankingScreen.kt`, `FeedbackScreen.kt`, `MedalScreen.kt`). All native family/CP/social screens are LOCAL-ONLY (`FamilyStore`/`CpStore`/`MeLocalStore` in SharedPreferences + `placeholderFamilies()`), with file headers saying so. The API client itself is essentially complete — `BackendApi.kt` has `familyList/State/Detail`, `createFamily`, `requestFamilyJoin`, `resolveFamilyJoin`, `setFamilyAdmin`, `setFamilyRole`, `removeFamilyMember`, `leaveFamily`, `updateFamilyNameTag/Notice`, `familyWalletTransfers`, `sendFamilyCoins`, `familyCheckIn`, `familyMonthlyRanking`, `familyTasks`, `familyTaskProgress`, `familyVault`, `familyTrends` + post/like/comment, `familyWeekly`, `familyLuckyWheelSpin`, `familyLuckyDrawRecords` (`BackendApi.kt:868-989`), all CP calls (`:994-1064`), `feedbackHistory/submitFeedback/submitCrashReport` (`:1067-1094`), `socialStats` (`:180`), `medals` (`:225`), `mineTasks/claimMineTask` (`:565-568`), `profileTrends/addProfileTrend` (`:219-222`). So "server-call" rows are marked **PARTIAL = API client ready, no UI call site, screen local-only** — not live-connected. Second-biggest gap: native `expForNextLevel` is `level*1000` (`FamilyData.kt:136`) vs Flutter's 50-entry geometric EXP table (Lv1→2 = 1,783,000,000) — level progression is numerically wrong.

Status key: **PRESENT** = UI + behaviour match (local-only where noted) · **PARTIAL** = exists but local-only / wrong numbers / subset · **MISSING** = no equivalent in native.

## 1. Family detail (`family_detail_screen.dart` → `ui/family/FamilyDetailScreen.kt`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyDetailScreen` | `family_detail_screen.dart:26` | `FamilyDetailScreen` | `FamilyDetailScreen.kt:71` | PARTIAL | Exists, local-only placeholder family, no server load |
| `_load` (familyDetail+familyTasks+drawRecords) | `:112` | — (API only) | `BackendApi.kt:940,946,989` | PARTIAL | Client ready; no UI call site, screen never loads from server |
| `_family` / `_isMember` getters | `:136` / `:141` | `Family` param + `isMember` check | `FamilyDetailScreen.kt:71` | PRESENT | Local equivalent |
| `_wheel` getters (spins/draws/topPrize/has_spun) | `:143-152` | `FamilyWheelState` + `spinsLeftToday()` | `ModelsFamily.kt:231`, `FamilyData.kt:679` | PARTIAL | Spins now 1/day (store rule) + rank-scaled draws via `familyWheelDrawsForRank` (Batch 3); server `has_spun` still absent |
| `_wheelSegments` (8 server segments) | `:158` | `familyLuckyWheelSegmentsForLevel()` + `FAMILY_LUCKY_WHEEL_BASE_SEGMENTS` | `FamilyData.kt:440+` | PRESENT | 8 server segments + level factor, values verified vs Worker family_rules.js (Batch 3); invented `wheelPrizesForLevel` removed. |
| `_asInt` | `:164` | inline parsing | — | PARTIAL | No shared helper, parsing done inline |
| `_formatNumber` (B/M/K) | `:166` | — | — | MISSING | Native shows raw numbers; no B/M/K formatter anywhere |
| `_lastSeenLabel` (Today/1 day ago/Never) | `:174` | — | — | MISSING | `FamilyMember` has no `lastSeenAt` field (`FamilyData.kt:46`) |
| `_showMessage` | `:182` | `notice()` lambdas | `FamilyDetailScreen.kt:76` | PRESENT | Local snackbar equivalent |
| `_join` | `:187` | `FamilyStore.joinFamily()` | `FamilyData.kt:579` | PARTIAL | Instant local join; no `requestFamilyJoin` call, no joined-vs-applied distinction |
| `_checkIn` | `:204` | `FamilyStore.checkIn()` | `FamilyData.kt:1525` | PRESENT | Server values now: +405,000 EXP + 8,100 coins, once a day (Batch 3, verified). |
| `_spin` | `:215` | `FamilyStore.spinWheel()` | `FamilyData.kt:657` | PARTIAL | Local random prize; no 5-turn landing animation, no `already_spun`/`no_draws_left` errors, no records refresh |
| `_scrollToWheel` | `:290` | — | — | MISSING | Wheel is inline in native, no scroll-to-wheel action |
| `_openMonthlyRanking` | `:301` | `FamilyRoute.Monthly` | `FamilyScreen.kt:79` | PRESENT | Local route exists |
| `_openRoom` | `:314` | `FamilyRoomCard` + `linkRoom`/`recordRoomVisit` | `FamilyDetailScreen.kt:845`, `FamilyData.kt:871,710` | PARTIAL | Local link only; does not open a real room |
| `_openMembers` | `:342` | `FamilyRoute.Members` | `FamilyScreen.kt:77` | PRESENT | Local route exists |
| `_buildPage` | `:396` | `FamilyDetailScreen` body | `FamilyDetailScreen.kt:71` | PRESENT | Local layout equivalent |
| `_buildCover` | `:501` | header/cover block | `FamilyDetailScreen.kt:108-155` | PARTIAL | No cover shine sweep, no server cover image |
| `_buildHead` (rank/member/tag pills + notice) | `:685` | header pills | `FamilyDetailScreen.kt:206-270` | PARTIAL | Rank is placeholder `Rank #n`; family notice text not displayed |
| `_pill` | `:743` | inline chips | `FamilyDetailScreen.kt:149-162` | PRESENT | Local equivalent |
| `_buildLevelCard` | `:764` | Level + EXP section | `FamilyDetailScreen.kt:206-270` | PARTIAL | EXP bar now uses the 50-entry table (Batch 3); rank name from server still absent |
| `_buildStats` (Rank/Members/EXP row) | `:878` | — | — | MISSING | No stats row in native detail screen |
| `_buildActions` (Check-in/Wheel/Members/Room) | `:924` | check-in + wheel + shortcuts + room card inline | `FamilyDetailScreen.kt:333,599,270` | PARTIAL | Same actions, different layout, all local-only |
| `_buildTasksCard` | `:991` | Tasks section | `FamilyDetailScreen.kt:518-599` | PARTIAL | 4 invented local tasks vs 6 server rows (signIn/stay20/mic10/gift/game) |
| `_taskRow` | `:1090` | task row | `FamilyDetailScreen.kt:518-599` | PRESENT | Local row UI with progress/claim |
| `_buildWheelCard` | `:1146` | wheel section | `FamilyDetailScreen.kt:333-433` | PARTIAL | Spins 1/day + 8 server segments (Batch 3); segment values not listed under wheel, no win animation |
| `_buildRecordsCard` (Lucky Draw Records) | `:1344` | `FamilyRecordsScreen` + `LuckyDrawRecordsCard` | `ui/family/FamilyScreen.kt` / `ui/family/LuckyDrawRecordsCard.kt:47` | PRESENT | Batch 2: records screen wired from detail; server rows when connected, empty state until then. |
| `_buildMembersCard` (+ search filter) | `:1402` | Top members section | `FamilyDetailScreen.kt:433-518` | PARTIAL | Top members present; no member search filter |
| `_buildRoomCard` | `:1510` | `FamilyRoomCard` | `FamilyDetailScreen.kt:845` | PARTIAL | Local link room; no live member count, no real enter |
| `_TopMemberCard` | `:1558` | top member rows | `FamilyDetailScreen.kt:433-518` | PRESENT | Local equivalent with contribution EXP |

## 2. Family members (`family_members_screen.dart` → `ui/family/FamilyManageScreens.kt:319`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyMembersScreen` | `family_members_screen.dart:14` | `FamilyMembersScreen` | `FamilyManageScreens.kt:319` | PARTIAL | Exists, local-only |
| `_canManage` (leader/admin) | `:65` | `canManage` (rank comparison) | `FamilyManageScreens.kt:327` | PRESENT | Local; native extends to Manager (beyond Flutter UI) |
| `_lastLoginText` | `:71` | — | — | MISSING | No last-login field or text in native (`FamilyMember`, `FamilyData.kt:46`) |
| `_roleLabel` | `:81` | `FamilyRole.label` | `FamilyData.kt:38` | PRESENT | Exact |
| `_openMemberProfile` (tap member) | `:101` | — | — | MISSING | No profile tap on native member rows |
| `_reload` | `:115` | — | — | MISSING | No server reload; local flow only |
| `_resolveRequest` (inline accept/delete) | `:138` | `FamilyJoinRequestsScreen` accept/delete | `FamilyManageScreens.kt:512` | PARTIAL | Requests moved to a separate screen; not inline in members screen |
| `_setAdmin` (Make/Remove admin) | `:155` | `changeRole(ADMIN)` + buttons | `FamilyData.kt:775`, `FamilyManageScreens.kt:398-430` | PARTIAL | Local; native additionally supports Manager promotion, which Flutter UI lacks |
| `_removeMember` | `:169` | `removeMember` + confirm dialog | `FamilyData.kt:794`, `FamilyManageScreens.kt:483` | PRESENT | Local, with confirm dialog |
| `_leave` | `:182` | leave/disband confirm | `FamilyScreen.kt:279-316` | PRESENT | Local |
| Member row received-coins (`Coins: …`) | `:301` | — | — | MISSING | Native member rows show role only, no received-coins |
| Leave Family button (non-leader) | `:158-164` | `onLeave` | `FamilyScreen.kt:273` | PRESENT | Local |

## 3. Family join (`family_join_screen.dart` → `FamilyManageScreens.kt:196`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyJoinScreen` | `family_join_screen.dart:19` | `JoinFamilyScreen` | `FamilyManageScreens.kt:196` | PARTIAL | Exists, local-only |
| `_load` (familyList) | `:44` | `placeholderFamilies()` | `FamilyData.kt:319` | PARTIAL | Local placeholders; `familyList` client ready (`BackendApi.kt:868`), no UI call |
| `_apply` (request; joined vs applied) | `:55` | `store.joinFamily()` | `FamilyData.kt:579` | PARTIAL | Instant local join; no request/approval flow |
| `_openDetail` | `:84` | — | — | MISSING | Native join list has Join button only, no tap-to-detail |
| `_create` | `:97` | `FamilyRoute.Create` | `FamilyScreen.kt:74` | PARTIAL | Create reachable from Family home, not from join screen |
| Rules "?" button (`openFamilyRules`) | `:117` | — | — | MISSING | No rules button in native join screen |

## 4. Monthly ranking (`family_monthly_ranking_screen.dart` → `FamilyManageScreens.kt:635`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyMonthlyRankingScreen` | `family_monthly_ranking_screen.dart:14` | `FamilyMonthlyRankingScreen` | `FamilyManageScreens.kt:635` | PARTIAL | Local `placeholderFamilies()` sorted by invented `monthlyPoints()` |
| `_kind` Charm/Wealth + `_selectKind` | `:37` / `:112` | `FamilyMonthlyScreen` kind tabs | `ui/family/FamilyMonthlyScreen.kt:94` | PRESENT | Batch 2: Charm/Wealth kind tabs in the member monthly screen. |
| `_updateCountdown` / `_countdownText` (month-end UTC+3, 1s timer) | `:66` / `:77` | `FamilyMonthlyScreen` countdown | `ui/family/FamilyMonthlyScreen.kt:105` | PRESENT | Batch 2: month-end countdown with 1s tick. |
| `_load` (familyMonthlyRanking) | `:88` | — (API only) | `BackendApi.kt:943` | PARTIAL | Client ready; no UI call site |
| `_valueText` (per-kind value) | `:120` | — | — | MISSING | No per-kind values |
| `_Podium` | `:255` | `PodiumPlace` | `ui/party/TopFamiliesScreen.kt:214` | PRESENT | Local podium reused |
| `_RankingRow` | `:348` | `FamilyRankRow` | `ui/party/TopFamiliesScreen.kt:279` | PRESENT | Local |

## 5. Family wallet (`family_wallet_screen.dart` → `FamilyManageScreens.kt:741`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyWalletScreen` | `family_wallet_screen.dart:7` | `FamilyWalletScreen` | `FamilyManageScreens.kt:741` | PARTIAL | Exists, local-only |
| `_load` (transfers + family bonus wallet) | `:56` | — (API only) | `BackendApi.kt:922` | PARTIAL | Client ready; native shows local `walletBalance` only |
| `_sendCoins` + amount dialog | `:95` | inline send form | `FamilyManageScreens.kt:164-218` | PARTIAL | Inline form, not a dialog; local `sendCoins`; no "Receiver gives Family EXP +amount" note |
| `_compact` | `:34` | — | — | MISSING | Raw coin numbers shown |
| `_date` | `:47` | `WalletTransfer.time` string | `FamilyData.kt:78` | PARTIAL | Local time string, no date formatting |
| Transfer history list | `:176` | Transfers section | `FamilyManageScreens.kt:226` | PARTIAL | Local rows only |

## 6. Create family (`create_family_screen.dart` → `FamilyManageScreens.kt:98`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `CreateFamilyScreen` | `create_family_screen.dart:27` | `CreateFamilyScreen` | `FamilyManageScreens.kt:98` | PARTIAL | Exists, local-only |
| `_formatCoins` | `:21` | — | — | MISSING | No coin formatter |
| `_loadWealthLevel` | `:66` | — | — | MISSING | No wealth-level load (client `socialStats` ready, `BackendApi.kt:180`) |
| `_isFree` (VIP≥6 / Wealth≥30) | `:78` | — | — | MISSING | No free-creation rule in native create |
| `_canCreate` (name+tag+logo+application setting+coins) | `:89` | name/tag/motto non-blank only | `FamilyManageScreens.kt:98-71` | PARTIAL | No logo requirement, no 90M cost, no application-setting (open/approval) choice |
| `_previewName` / `_previewTag` | `:98` / `:100` | — | — | MISSING | No live emblem preview in native create |
| `_pickLogo` (upload `family-logos/…`) | `:110` | — | — | MISSING | No logo picker/upload; native only notes GIF DP "when the backend delivers" |
| `_create` (90,000,000 cost / free) | `:152` | `FamilyStore.createFamily()` | `FamilyData.kt:554` | PARTIAL | Local free create, no coins charged, no server call (client `createFamily` ready, `BackendApi.kt:881`) |
| `_onPreviewChanged` | `:62` | — | — | MISSING | No preview to update |
| Cost constants (`kFamilyCreateCostCoins`=90,000,000, free Wealth 30 / VIP 6) | `:14`,`:18-19` | — (docs only) | `ModelsFamily.kt:25,402` | MISSING | Constants exist only in API-model docs, not in native UI |

## 7. Top families (`top_families_screen.dart` → `ui/party/TopFamiliesScreen.kt:80`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `TopFamiliesScreen` | `top_families_screen.dart:27` | `TopFamiliesScreen` | `TopFamiliesScreen.kt:80` | PARTIAL | Exists, local placeholder ranks only |
| `formatCountdown` | `:49` | `formatCountdown()` | `FamilyData.kt:410` | PRESENT | Ported (Batch 3). |
| `familyLevelOf` | `:60` | placeholder `level` directly | `TopFamiliesScreen.kt:65` | PARTIAL | Level shown as stored; no EXP→level mapping |
| `compact` | `:69` | `compact()` | `FamilyData.kt:421` | PRESENT | Ported (Batch 3). |
| `_load` (familyList local/global + hasFamily) | `:117` | `placeholderFamilyRanks()` | `TopFamiliesScreen.kt:65` | PARTIAL | Local; no country scope, no server load |
| `_visibleRows` (search filter) | `:133` | — | — | MISSING | No search in native top families |
| `_create` | `:143` | — | — | MISSING | No create button in native TopFamiliesScreen |
| `_join` | `:158` | — | — | MISSING | No join from native top-families list |
| `_showFamilyDialog` (row → dialog → join) | `:178` | `onFamilyClick` callback only | `TopFamiliesScreen.kt:80,214` | PARTIAL | Tap callback exists; no family dialog with Join |
| `_scopeButton` (Local/Global) | `:232` | — | — | MISSING | No scope toggle |
| `_showHelp` (rules) | `:260` | — | — | MISSING | No help/rules in native top families |
| `_CreateFamilyDialog` | `:788` | — | — | MISSING | No create dialog here; separate local CreateFamilyScreen exists |
| Winged Top 1/2/3 frames (golden palace) | `:282-787` | `PodiumPlace` | `TopFamiliesScreen.kt:214` | PARTIAL | Podium exists; no winged frames / golden-palace art verified |

## 8. Family shared UI (`family_common.dart` → native `MeCommon`/inline)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyBackground` | `family_common.dart:14` | — (per-screen bg) | — | PARTIAL | No shared family background widget; backgrounds handled per screen |
| `FamilyCard` | `:59` | inline Cards | `FamilyDetailScreen.kt`, `FamilyManageScreens.kt` | PRESENT | Local equivalent styling |
| `FamilyGoldButton` | `:85` | `MeGoldButton` | `ui/me/MeCommon.kt` | PRESENT | Equivalent gold button |
| `FamilyAvatar` | `:133` | avatar placeholders | `FamilyDetailScreen.kt:483,698` | PARTIAL | Initials/placeholder; no avatar-key loading (comments defer to backend) |
| `FamilySectionTitle` | `:166` | `MeSectionLabel` | `ui/me/MeCommon.kt` | PRESENT | Equivalent |
| `FamilyProgressBar` | `:186` | `LinearProgressIndicator` inline | `FamilyDetailScreen.kt:248` | PRESENT | Local equivalent |
| `openFamilyRules` / `FamilyRulesScreen` (12 sections) | `:215` / `:222` | `FamilyRulesScreen` | `ui/family/FamilyRulesScreen.kt:174` | PRESENT | Batch 2: 11 sections verbatim (Flutter has 11, not 12 — the audit's '12' was wrong); wired from the detail screen. |

## 9. Family rules (`infra/family_rules.dart` → `ui/family/FamilyData.kt` + `ModelsFamily.kt`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `familyLevelExp` table + `familyLevelForExp` (Lv1→2 = 1,783,000,000; Lv17 = 157,125,000,000) | `family_rules.dart:14` / `:31` | `FAMILY_LEVEL_EXP` (50 entries) + `familyLevelForExp()` | `FamilyData.kt:217+` | PRESENT | 50-entry table verified 50/50 vs Flutter family_rules.dart (Batch 3). |
| `familyMemberLimit` (Lv1 60 … Lv50 495) | `:48` | `familyMemberLimit()` | `FamilyData.kt` | PRESENT | Exact port incl. ×1.5 rule (Lv1 60 … Lv50 495, verified vs Flutter). |
| `familyDeputyLimit` | `:55` | `roleCapsForLevel()` | `FamilyData.kt:139` | PARTIAL | Caps table present (Manager/Admin), deputy concept replaced by Manager/Admin caps |
| `familyUpgradeVaultReward` | `:63` | `familyUpgradeVaultReward()` | `FamilyData.kt:174` | PRESENT | Exact port, values match |
| `familyMonthlyVaultReward` | `:81` | `familyMonthlyVaultReward()` | `FamilyData.kt:192` | PRESENT | Exact port |
| `familyGiftExp` (1 coin = 1 EXP, same-family ×2, Lucky 10%) | `:100` | `familyGiftExp()` | `FamilyData.kt` | PRESENT | Exact port (1 coin = 1 EXP, same-family ×2, Lucky/rebate 10%). |
| `familyGameExp` (100 coins = 1 EXP) | `:108` | `familyGameExp()` | `FamilyData.kt` | PRESENT | Exact port (100 coins = 1 EXP). |
| `familyTaskRewards` (signIn 405k EXP/8.1k coins; stay20; mic10) | `:92` | `FAMILY_TASK_REWARDS` + `defaultFamilyTasks()` uses it | `FamilyData.kt:339,653` | PRESENT | Server rewards now (signIn 405k/8.1k, stay20 1215k/8.1k, mic10 2025k/8.1k, verified vs Flutter). |
| `familyWeeklyEligibilityCoins` (7,200,000) | `:116` | `FAMILY_WEEKLY_ELIGIBILITY_COINS` | `FamilyData.kt:236` | PRESENT | Exact |
| `familyWeeklyTiers` (148.5M/315M/765M) | `:119` | `FAMILY_WEEKLY_TIERS` | `FamilyData.kt:236` | PRESENT | Exact, incl. 37,875,000 leader coins |
| `familyWeeklyTopCoins` (top 15) | `:127` | `familyWeeklyTopCoins()` | `FamilyData.kt:245` | PRESENT | Exact, incl. interpolation |
| `familyRankLadder` + `familyRankForMonthlyExp` (Iron III…Diamond I) | `:140` / `:163` | `FAMILY_RANK_LADDER` + `familyRankForMonthlyExp()` | `FamilyData.kt:352` | PRESENT | Exact port, ladder verified vs Worker family_rules.js. |
| `formatFamilyCoins` (58876.59M / 710.00K) | `:186` | `formatFamilyCoins()` | `FamilyData.kt` | PRESENT | Exact port (%.2fM / %.2fK). |
| `familyRulesSections` (12 Q&A) | `:200` | `familyRulesSections` (11 entries) | `ui/family/FamilyRulesScreen.kt` | PRESENT | Batch 2: rules text ported verbatim; Flutter has 11 entries, not 12. |

## 10. Family vault (Flutter: `familyVault` API + vault line in tasks card → `ui/family/FamilyVaultScreen.kt`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Family vault balance line (tasks card) | `family_detail_screen.dart:1016` | `FamilyVaultScreen` balance card | `FamilyVaultScreen.kt:106` | PARTIAL | Native has a full vault screen (beyond Flutter UI) but local-only; `familyVault` client ready (`BackendApi.kt:955`), no UI call |
| Vault contribute / withdraw (native-only addition) | — (no Flutter UI) | Contribute (any member) / Withdraw (Owner only) | `FamilyVaultScreen.kt:146` / `:200` | PRESENT | Native-only addition, local-only |
| Vault history + level-up/monthly reward tables | — (no Flutter UI) | History + `familyUpgradeVaultRewardTable()` | `FamilyVaultScreen.kt:264` / `:315`, `FamilyData.kt:202` | PRESENT | Native-only addition, local-only, tables match Flutter rules |

## 11. Weekly rewards (Flutter rules + `familyWeekly` → `FamilyWeeklyScreen.kt` / `FamilyWeeklyClaim.kt` / `FamilyWeeklyPopup.kt`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Weekly load (`familyWeekly`) | `family_rules.dart:119` + API | `FamilyWeeklyScreen` | `FamilyWeeklyScreen.kt:77` | PARTIAL | Local only; `familyWeekly` client ready (`BackendApi.kt:973`), no UI call |
| Tier claims (3 tiers + leader coins + items) | `family_rules.dart:119-125` | `claimTier()` + tiers section | `FamilyWeeklyClaim.kt:47`, `FamilyWeeklyScreen.kt:228-284` | PARTIAL | Local SharedPreferences claim; tier items string present; no server claim |
| Top-15 ranking + coins | `family_rules.dart:127` | Top 15 section | `FamilyWeeklyScreen.kt:328` | PARTIAL | Local placeholder ranking |
| Weekly popup on launch | — (Flutter weekly popup) | `WeeklyRewardsPopup` | `FamilyWeeklyPopup.kt:64` | PARTIAL | Popup composable exists; launch wiring not verified in any caller |
| Week window Mon 00:00–Sun 23:59 UTC+3 | `family_rules.dart:116` | `familyWeekWindowMillis()` | `FamilyData.kt:264` | PRESENT | Exact |
| Progress to next tier (my weekly gifts) | `family_rules.dart:119` | progress section | `FamilyWeeklyScreen.kt:156` | PARTIAL | Local progress from local transactions only |
| Draws left by monthly rank (Iron III 5 draws, +1/rank) | `ModelsFamily.kt:45` (doc) | `familyWheelDrawsForRank()` | `FamilyData.kt:496` | PRESENT | 5 + rank index, verified vs Worker (Iron III 5 draws, +1/rank). |

## 12. Family check-in / tasks / trends (detail screen)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Task progress (`familyTaskProgress`: stay/mic minutes) | API `familyTaskProgress` | `FamilyTask.progress` / `bumpTask()` | `FamilyData.kt:875`, `BackendApi.kt:952` | PARTIAL | Local progress only (room visit); no stay20/mic10 server progress |
| TRENDS tab + create post | `family_detail_screen.dart:396` (tab) | TRENDS tab + `addPost()` | `FamilyDetailScreen.kt:637-688`, `FamilyData.kt:715` | PARTIAL | Local posts only; `createFamilyTrendPost` client ready (`BackendApi.kt:961`), no UI call |
| Like post | (trends) | `toggleLike()` | `FamilyData.kt:729`, `FamilyDetailScreen.kt:734-750` | PARTIAL | Local toggle; `likeFamilyTrendPost` client ready (`BackendApi.kt:964`), no UI call |
| Comment post (count + add) | (trends) | `addComment()` (count+1) | `FamilyData.kt:742`, `FamilyDetailScreen.kt:760-777` | PARTIAL | Local count only, no comment text/thread UI; `commentFamilyTrendPost` + `familyTrendComments` ready (`BackendApi.kt:967,970`), unused |
| Post author/time display | (trends) | post rows | `FamilyDetailScreen.kt:688-724` | PRESENT | Local equivalent |

## 13. Family home (`mine_social_screens.dart:878` → `ui/family/FamilyScreen.kt:87`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `FamilyScreen` | `mine_social_screens.dart:878` | `FamilyScreen` | `FamilyScreen.kt:87` | PARTIAL | Exists, local-only |
| `_load` (familyState) | `:918` | `FamilyStore` flow | `FamilyData.kt:516` | PARTIAL | Local; `familyState` client ready (`BackendApi.kt:871`), no UI call |
| `_create` | `:946` | Create route | `FamilyScreen.kt:74` | PARTIAL | Local create |
| `_join` | `:985` | `joinFamily` | `FamilyData.kt:579` | PARTIAL | Instant local join |
| `_notice` (edit notice, leader/manager/admin) | `:1004` | — | — | MISSING | No edit-notice anywhere in native Family screens |
| `_nextChangeText` (rename cooldown hint) | `:1028` | `nextChangeText` | `ui/family/FamilyRenameScreen.kt:68` | PRESENT | Batch 2: rename cooldown hint (unit-tested in `FamilyRenameTest`). |
| `_rename` + `_RenameFamilyDialog` | `:1037` / `:1393` | `FamilyRenameScreen` + `FamilyStore.renameFamily` | `ui/family/FamilyRenameScreen.kt:98` | PRESENT | Batch 2: rename screen wired from detail; server when connected, local otherwise. |
| `_noFamily` (browse/create) | `:1111` | `FamilyHomeContent` no-family state | `FamilyScreen.kt:331-419` | PARTIAL | Local create/join/top-families shortcuts |
| `_familyHome` (notice, rename, members, wallet, vault, weekly, ranking) | `:1168` | `FamilyHomeContent` | `FamilyScreen.kt:331` | PARTIAL | Shortcuts to Monthly/Weekly/TopFamilies/Wallet/Vault present; notice + rename missing |
| Inline member admin/remove in home | `:1291-1356` | separate Members screen | `FamilyManageScreens.kt:319` | PARTIAL | Same actions, separate screen, local-only |
| Management page (members + last login) | `:899` (comment) | `FamilyMembersScreen` | `FamilyManageScreens.kt:319` | PARTIAL | Members screen exists; last-login column missing |
| `updateFamilyNameTag` (rename/tag API) | API | `FamilyStore.renameFamily` → `renameOnServer` | `ui/family/FamilyData.kt` | PRESENT | Batch 2: rename screen calls it when connected; local rename otherwise. |

## 14. Family rooms H5 page

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Family Rooms H5 page (Enter + live member count) | (H5 page; opened via `_openRoom`) | — | — | MISSING | No family-rooms H5 page found in either tree |
| H5 family routes | `lib/h5/h5_page.dart` | `H5Screen` `family-home`/`family-top` | `ui/h5/H5Screen.kt:76-77,92-93` | MISSING | Native maps both to `https://example.com/vybed-h5/…` placeholders, not real H5 URLs |

## 15. CP (`mine_social_screens.dart:1466` → `ui/me/CpScreen.kt:83`, `CpState.kt`, `CpStore.kt`, `CpRankingScreen.kt:57`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `CpScreen` | `mine_social_screens.dart:1466` | `CpScreen` | `CpScreen.kt:83` | PARTIAL | Exists, local-only; no `cpState` call |
| `_load` (cpState + memories + friends) | `:1507` | `CpStore` flows | `CpStore.kt:22` | PARTIAL | Local; `cpState`/`cpMemories` ready (`BackendApi.kt:994,1058`), no UI call |
| `_partnerPublicId` / `_partnerName` / `_partnerAvatarKey` | `:1538-1588` | local partner name | `CpScreen.kt:94-100` | PARTIAL | Name only; no public-ID / avatar-key |
| `_requestTo` (mutual friend, 20M confirm) | `:1560` | request picker | `CpScreen.kt:239-293` | PARTIAL | Hardcoded `LOCAL_CP_CONTACTS` (`:609`); no mutual-follow server check; 20M shown, no coins move |
| `_respond` (accept/decline) | `:1611` | incoming request Accept/Decline | `CpScreen.kt:177-224` | PARTIAL | Local; `cpRespond` ready (`BackendApi.kt:1010`), no UI call |
| `_disconnect` (direct, 20M) | `:1631` | — (ask-flow only) | `CpScreen.kt:502` | PARTIAL | Direct disconnect missing; only disconnect-ask flow exists locally |
| `_respondDisconnect` | `:1673` | Accept/Decline disconnect | `CpScreen.kt:320-363` | PARTIAL | Local; `cpDisconnectRespond` ready (`BackendApi.kt:1029`), no UI call |
| `_heartbeatCp` (start/choose/close) | `:1700` | `HeartbeatPanel` + `CpStore` | `CpScreen.kt:527`, `CpStore.kt:171-185` | PARTIAL | Local phases match (IDLE→SELECTING→WAITING→MATCHED/MISMATCHED→close); `cpHeartbeat` ready (`BackendApi.kt:1036`), no UI call |
| `_addMemory` | `:1722` | `addCpMemory` (title+note) | `CpScreen.kt:453-457` | PARTIAL | Local; `addCpMemory` ready (`BackendApi.kt:1061`), no UI call |
| `_showMemories` | `:1764` | Memories section | `CpScreen.kt:421-491` | PARTIAL | Local list (+ delete, a native extra) |
| `_showRingCabinet` (owned rings, preview, set ring) | `:1818` | ring on/off toggle | `CpScreen.kt:393-404` | PARTIAL | Boolean toggle + `ownsAnyRing()` only; no cabinet list, no ring preview/choice; `cpSetRing` ready (`BackendApi.kt:1055`), no UI call |
| `_showRules` (20M cost, level targets, partner-only, ring, memories) | `:1930` | — | — | MISSING | No rules dialog in native CP; cost text only on request rows |
| CP level / intimacy / love-days display + progress bars | `:2017-2047` | `CpLevelScreen` | `ui/cp/CpLevelScreen.kt:56` | PRESENT | Batch 2: opened by tapping the CP partner in `CpScreen`; level/intimacy/love-days from server `CpState` when connected. |
| CP level target (150M→250M→+100M both directions, reset on level-up) | `:1981` / `:2022` | `cpTargetForLevel` | `ui/cp/CpLevelScreen.kt:69` | PRESENT | Batch 2: target math in `CpLevelScreen` via `cpTargetForLevel`. |
| Mutual-friends list (only mutuals can receive) | `:2090-2101` | `LOCAL_CP_CONTACTS` | `CpScreen.kt:609` | PARTIAL | Hardcoded local contacts, no mutual-follow data |
| Disconnect 24h expiry (`timedOut`) | (server) | `disconnectAskExpired()` + `clearExpiredDisconnectAsk()` | `CpState.kt:161`, `CpStore.kt:156` | PRESENT | Local 24h expiry implemented, notice shown |
| `CpRankingScreen` (tabs Ranking/Square) | `:2700` | `CpRankingScreen` | `CpRankingScreen.kt:57` | PARTIAL | Tabs + sort + Lv/Intimacy/Love Days rows present; entries always `emptyList()`, no `cpRanking` call |
| `_rankingList` / `_square` | `:2758` / `:2789` | tab 0 / tab 1 lists | `CpRankingScreen.kt:62-132` | PARTIAL | Same as above; `sortCpRanking()`/`loveDays()` wired to empty data |
| Ring buy requirement ("Buy a ring from Shop first") | `:1916` | `ownsAnyRing()` + Store note | `CpScreen.kt:116,399` | PRESENT | Local check equivalent |

## 16. Social — Trends / Wealth / Medal / Task / Feedback (`mine_social_screens.dart` → native `ui/me/`)

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `TrendsScreen` (profile trends, post text) | `mine_social_screens.dart:16` | `TrendsScreen` | `ui/me/TrendsScreen.kt` | PRESENT | Batch 2: built (b2-search) + opened from the Me menu; server `profileTrends` when connected. |
| Trends `_load` / `_post` | `:36` / `:56` | — | — | MISSING | No UI; client `profileTrends`/`addProfileTrend` ready (`BackendApi.kt:219,222`) |
| `WealthLevelScreen` (coin level + dollar level, next-level) | `:217` | `WealthLevelScreen` | `ui/me/WealthLevelScreen.kt` | PRESENT | Batch 2: built (b2-search) + opened from the Me menu; uses already-fetched `serverStats`. |
| Wealth `_load` / `_compact` / `_dollars` / next-level | `:235` / `:246` / `:253` | — | — | MISSING | No UI at all |
| `MedalOfHonorScreen` | `:382` | `MedalScreen` | `MedalScreen.kt:50` | PARTIAL | Local VIP 1–18 + Rocket 1–18 lists with owned-by-level; Flutter loads server medal list (name/color) |
| Medal `_load` (medals API) | `:400` | — (API only) | `BackendApi.kt:225` | PARTIAL | Client ready; native is local-only |
| `TaskScreen` | `:467` | `TaskScreen` | `ui/me/TaskScreen.kt` | PRESENT | Batch 2: built (b2-search) + opened from the Me menu; server `mineTasks` when connected. |
| Task `_load` / `_claim` | `:486` / `:495` | — | — | MISSING | No UI; client `mineTasks`/`claimMineTask` ready (`BackendApi.kt:565,568`) |
| `FeedbackScreen` | `:592` | `FeedbackScreen` | `FeedbackScreen.kt:47` | PARTIAL | Local form + local history; categories present (General/Bug/Feature/Room/Payment/Other, `:157`); nothing is sent |
| Feedback `_load` (history) | `:628` | local `feedbackList()` | `FeedbackScreen.kt:13` | PARTIAL | Local; `feedbackHistory` ready (`BackendApi.kt:1067`), no UI call |
| Feedback `_pickScreenshot` (+ upload) | `:639` | — | — | MISSING | No screenshot attach in native feedback |
| Feedback `_submit` (+ device info) | `:696` | — | — | MISSING | No send; `submitFeedback` ready (`BackendApi.kt:1073`); no device info collected |
| Feedback `_date` | `:724` | local item date | `FeedbackScreen.kt:85` | PARTIAL | Local timestamp only |
| Crash reports (device model + app version, max 5/hr) | `backend_api.dart` `submitCrashReport` | — (API only) | `BackendApi.kt:1087`, `ModelsCp.kt:683` | PARTIAL | Client ready (`POST /api/crash-report`); no call site found in audited native screens |

## 17. Roles / caps / levels

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Roles Owner > Manager > Admin > Member | `infra/family_rules.dart` + `ModelsFamily.kt:29` | `FamilyRole` (OWNER 4 / MANAGER 3 / ADMIN 2 / MEMBER 1) | `FamilyData.kt:38` | PRESENT | All 4 roles; native UI supports Manager promotion, Flutter UI only leader/admin |
| Caps per level (L1 0/1 … L50 10/30) | `family_rules.dart:55` + memory | `roleCapsForLevel()` table (1→0/1, 2→1/3, 5→2/5, 10→3/10, 15→3/12, 20→4/14, 30→5/18, 40→5/21, 50→10/30) | `FamilyData.kt:139` | PRESENT | Exact table, enforced in `changeRole` (`FamilyData.kt:778`) |
| Levels 1–50 EXP table | `family_rules.dart:14-50` | `FAMILY_LEVEL_EXP` | `FamilyData.kt:217` | PRESENT | Fixed by Batch 3 — see §9 row 1. |
| Member limit per level | `family_rules.dart:48` | — | — | MISSING | See §9 row 2 |

**§5 totals: 168 rows — PRESENT 32 · PARTIAL 83 · MISSING 53**

**Top gaps to fix first (Batch 3 done 2026-12-08 — items 2 and 5 fixed):** 1. Wire the UI to `BackendApi` — every family/CP/social screen is local-only; the client is complete, but no screen calls it (~30 PARTIAL rows → PRESENT). 2. ~~EXP table is wrong~~ **FIXED (Batch 3, PR #49):** 50-entry `FAMILY_LEVEL_EXP` table (verified 50/50 vs Flutter), `familyLevelForExp`, `familyRankLadder`, `familyMemberLimit`, `familyGiftExp`, `familyGameExp`, `familyTaskRewards`, `formatFamilyCoins`, `formatCountdown`, `compact` — all ported + verified. 3. Whole screens missing: profile `TrendsScreen`, `WealthLevelScreen`, `TaskScreen`, family rules screen, family rename + edit-notice, Lucky Draw Records card, monthly countdown + Charm/Wealth kinds, Top Families scope/search/dialog/help, create-family logo/cost/free-rule, feedback screenshot + submit + device info. 4. CP level system missing in UI (no level/intimacy/love-days display, no 150M→250M→+100M target math). 5. ~~Wheel/check-in/tasks numbers wrong~~ **FIXED (Batch 3, PR #49):** check-in +405,000 EXP +8,100 coins; wheel 1 spin/day, 8 server segments + level factor, rank-scaled draws; 6 tasks with server rewards. 6. H5 family pages are placeholders (`example.com`). 7. Native extras beyond Flutter (local-only): full `FamilyVaultScreen`, Manager promote/demote, CP memory delete, weekly claim persistence.

---

# §6 — Login / Me / Profile / Settings / Wallet / Economy (child `912b7e8f`)

**Scope audited read-only via grep + targeted reads (no files changed, no git, no builds). Flutter source: `~/workspace/vybed-work/apps/mobile/lib/`; Native: `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/`. Base audit reused: `AUDIT-partA-flutter-ui.md` §3/§5. Rule applied throughout: a server call counts as PRESENT only in the ready-only API client (`BackendApi.kt`); a UI screen that never calls it is PARTIAL/MISSING at UI level. No live connection is claimed anywhere.**

**Totals: 103 rows — PRESENT 21 · PARTIAL 48 · MISSING 34**

## 1. Login (`login_screen.dart`, 964 lines)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 1 | `LoginScreen` widget | `screens/login_screen.dart:13` | `LoginScreen` | `ui/login/LoginScreen.kt:108` | PRESENT | Full login + profile-setup screen exists natively. |
| 2 | `_hydrateProfileFields()` (restore saved name/DOB/country/gender/language) | `login_screen.dart:47` | Login initial state | `ui/login/LoginScreen.kt:108` | PARTIAL | Name restored from AppState only; DOB/country/gender are not exposed by native AppState, so no restore. |
| 3 | `_pickAvatar()` (Gallery/Camera sheet, 768px, q72, jpg/png/webp) | `login_screen.dart:100` | `AvatarPicker` | `ui/login/LoginScreen.kt:763` | PARTIAL | Avatar pick exists; Gallery/Camera choice sheet and 768px/q72 resize not confirmed. |
| 4 | `_pickDateOfBirth()` (date picker 1900–today, 21+ default) | `login_screen.dart:152` | DOB text field + `defaultDobMillis()` | `ui/login/LoginScreen.kt:1153` | PARTIAL | No date-picker dialog; DOB is manual YYYY-MM-DD text entry. |
| 5 | `_pickCountry()` + `_CountryPickerSheet` | `login_screen.dart:174,893` | `CountryPickerSheet` | `ui/login/LoginScreen.kt:1089` | PRESENT | 243-country list in `ui/login/Countries.kt`; sheet parity. |
| 6 | `_validateProfile()` (name/DOB/country/gender/language required) | `login_screen.dart:198` | `validateProfile()` | `ui/login/LoginScreen.kt:91` | PRESENT | Same five required-field checks with matching notices. |
| 7 | `_finishProfile()` → `completeLoginProfile()` | `login_screen.dart:232` / `app/app_state.dart:1381` | `LoginViewModel.saveProfile()` → `AppState.applyLocalProfile()` | `ui/login/LoginViewModel.kt:84` / `data/state/AppState.kt:348` | PARTIAL | UI + local save present; no server profile-completion call from UI (no `completeLoginProfile` in `BackendApi.kt`). |
| 8 | `_googleLogin()` → `signInWithGoogle()` | `login_screen.dart:259` / `app_state.dart:479` | `signInWithGoogle()` (local placeholder) + `BackendApi.startGoogleSession()` | `ui/login/LoginViewModel.kt:142` / `data/api/BackendApi.kt:108` | PARTIAL | Button exists but shows "Google Login is not available here"; no real Google sign-in; API client ready-only. |
| 9 | `_emailLogin()` → `signInWithEmail()` | `login_screen.dart:275` / `app_state.dart:409` | `EmailLoginDialog` + `signInWithEmail()` (local) | `ui/login/LoginScreen.kt:832` / `LoginViewModel.kt:166` | PARTIAL | Dialog present; any ≥8-char password accepted locally, no server check. |
| 10 | `_createEmailAccount()` (start OTP → 6-digit dialog → verify → complete signup) | `login_screen.dart:361` / `infra/backend_api.dart:328,342,356` | `CreateEmailDialog` + `OtpDialog` + `startEmailSignup()/verifyEmailOtp()/completeEmailSignup()` (all local) | `ui/login/LoginScreen.kt:889,923` / `LoginViewModel.kt:205,230,257` | PARTIAL | Full flow mirrored locally; no OTP is ever sent/verified; `BackendApi.startEmailOtp:88`/`verifyEmailOtp:91`/`completeEmailPassword:97` ready-only. |
| 11 | OTP 6-digit validation (`^\d{6}$`) | `login_screen.dart:437` / `reset_password_screen.dart:99` | `OTP_LENGTH = 6` + OTP validation | `ui/login/LoginViewModel.kt:358,383` | PRESENT | 6-digit rule identical. |
| 12 | Reset-password flow from login (`_sendOtp` purpose=reset → `_verifyOtp` → `_savePassword`, ≥8 + confirm) | `screens/reset_password_screen.dart:55,90,125` | `ResetPasswordDialog` + `resetPasswordLocal()` + `validateResetPassword()` | `ui/login/LoginScreen.kt:1011` / `LoginViewModel.kt:321,383` | PARTIAL | Dialog + validation present; local placeholder only, server calls not wired from UI. |
| 13 | Terms agreement checkbox (`create-id-agree-terms`) + "Read Terms & Privacy" | `login_screen.dart:723` | `agreedToTerms` + `showTerms` → `TermsPrivacyScreen` | `ui/login/LoginScreen.kt:36,54` | PRESENT | Checkbox gates submit in both. |
| 14 | Language selector on login (`login-language-selector`, 8 languages) | `login_screen.dart:778` | `LanguageSelector` + `SupportedLanguages` | `ui/login/LoginScreen.kt:723` / `ui/login/Countries.kt:281` | PARTIAL | Selector present with same 8 languages; server sync (`saveLoginLanguagePreference`, `app_state.dart:1512`) not wired. |
| 15 | `InviteReferralService.initialize()` (deep link + pending code, `_capture`, `_tryBindPending`) | `infra/invite_referral_service.dart:9,20,44,56` | `InviteReferral.resolveInitialInviteCode()` / `handleNewIntent()` | `InviteReferral.kt:62,132` / `MainActivity.kt:68,83` | PRESENT | Deep link `vybed://invite/<code>` + saved code + late-code flow all present. |
| 16 | Install Referrer capture | `infra/invite_referral_service.dart:20` | `InstallReferrerClient` query in `resolveInitialInviteCode()` | `InviteReferral.kt:88` | PRESENT | Referrer path present. |
| 17 | 7-digit invite code validation + `saveLoginLanguagePreference` | `screens/invite_share_screen.dart:325` / `app_state.dart:1512` | `validInviteCode()` (7 digits, first 1–9) | `InviteReferral.kt:143` | PARTIAL | 7-digit rule present; no invite-code entry field on the login screen in either app (deep link only). |

## 2. Me/Profile (`profile_screen.dart` 3,552 lines + `personal_profile_screen.dart` 779 lines)

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 18 | `ProfileScreen` (Mine hub) | `screens/profile_screen.dart:47` | `MeScreen` | `ui/me/MeScreen.kt:93` | PRESENT | Mine hub exists; menu order/content differs (see rows 24–31). |
| 19 | Mine header card (DP, name+flag, UID, ID-level pill, VIP tag, role tag) | `profile_screen.dart:231,406,409,413` | Me header (avatar, name, UID, LV) | `ui/me/MeScreen.kt:220` | PARTIAL | No flag/country display, no role tag, no VAP video frame; VIP5+ Canvas animated frame present. |
| 20 | Wallet banner card ("Wallet" + "First Recharge" → `RechargeScreen`) | `profile_screen.dart:434,444` | Wallet banner → `WalletScreen` + Recharge sheet | `ui/me/MeScreen.kt:300` | PARTIAL | Banner present; First Recharge opens Coming-Soon sheet, not real Play Billing. |
| 21 | VIP card (crown + "VIP N" / "Not Obtained") | `profile_screen.dart:519` | VIP card | `ui/me/MeScreen.kt:341,362` | PRESENT | Identical "VIP Not obtained" state. |
| 22 | User level card ("LV.2") | `profile_screen.dart:519` | User level card | `ui/me/MeScreen.kt:382` | PRESENT | Present; tap target to ID Level not verified. |
| 23 | Shop menu row → Shop | `profile_screen.dart:754` | "Shop" row → store | `ui/me/MeScreen.kt:429` | PRESENT | — |
| 24 | Level menu row → `IdLevelScreen` | `profile_screen.dart:766` | No Level menu row | `ui/me/MeScreen.kt:401` | PARTIAL | No Level row in Me menu; ID Level reachable only via User level card (unverified tap). |
| 25 | Task menu row → `TaskScreen` | `profile_screen.dart:782` | No Task UI | — | MISSING | No TaskScreen; `BackendApi.mineTasks:565`/`claimMineTask:568` + `ModelsWallet.kt:696` ready-only. |
| 26 | Family menu row → `TopFamiliesScreen` | `profile_screen.dart:796` | "Family" row → Family screen | `ui/me/MeScreen.kt:436` | PRESENT | — |
| 27 | "Report a Problem" row → `FeedbackScreen` | `profile_screen.dart:815` | "Feedback" row | `ui/me/MeScreen.kt:478` | PRESENT | — |
| 28 | "Invite & Share" row → `InviteShareScreen` | `profile_screen.dart:828` | "Invite new users to earn coins" row | `ui/me/MeScreen.kt:401` | PRESENT | — |
| 29 | Settings row → `AppSettingsScreen` | `profile_screen.dart:837` | "Settings" row | `ui/me/MeScreen.kt:485` | PRESENT | — |
| 30 | `_showFriends()` (friends list + "Remove friend") | `profile_screen.dart:91,215` | None | — | MISSING | No friends list anywhere in native. |
| 31 | `_applyPrivacyProtection()` (VIP15 FLAG_SECURE on own profile) | `profile_screen.dart:67` | "Privacy screen" toggle in Settings | `ui/settings/SettingsScreen.kt:158` | PARTIAL | Toggle exists but is a generic local setting, not tied to VIP15 or to opening the profile. |
| 32 | `PublicProfileScreen` (whole public profile) | `profile_screen.dart:1071` | `PublicProfileScreen` + `PublicProfileHost` | `ui/profile/PublicProfileScreen.kt` | PRESENT | Batch 2: built (b2-search) + opened from global search and blocklist rows; follow/block/chat wired. |
| 33 | `_publicId()` / `_copyPublicId()` | `profile_screen.dart:1213,1221,3133` | None | — | MISSING | No copy-public-ID action (own UID shown in Me header only). |
| 34 | Cover photo fetch + display | `profile_screen.dart:1092,1161` | None | — | MISSING | No cover photo in Me header or ProfileEdit. |
| 35 | `_toggleFollow()` + Follow/Followed button → `setUserFollow` | `profile_screen.dart:1378,3210,3225` / `infra/backend_api.dart:2375` | None (UI) | `data/api/BackendApi.kt:186` | MISSING | No follow UI; API client ready-only. |
| 36 | `_openChat()` ("Chat" button) | `profile_screen.dart:1423,3248` | None (from profile) | — | MISSING | DM exists in Message tab, but no Chat entry from any profile. |
| 37 | `_profileMoreMenu()` (Report user / Block this user) | `profile_screen.dart:1452,1535,1598` | None | — | MISSING | Block exists only via room admin sheet / local BlocklistStore, not from a profile menu. |
| 38 | `_roomOnlineChip()` / `_openCurrentRoom()` | `profile_screen.dart:1690,1704` | None | — | MISSING | No "in room now" chip or jump-to-room. |
| 39 | `_avatarCircle()` (DP GIF + frame) | `profile_screen.dart:1746` | None (public) | — | MISSING | Own avatar only (`UserAvatar` initial tile in Me header). |
| 40 | `_medalStrip()` | `profile_screen.dart:1784` | None (public) | — | MISSING | Medals shown only on own MedalScreen. |
| 41 | `_profileTab()` (incl. "`$followers` Followers") | `profile_screen.dart:1817,3152` | None | — | MISSING | No public profile tab/stats. |
| 42 | `_intimacyTab()` + relation/intimacy widgets (`_relationRequestStatus`, `_intimacyHeading`, `_intimacyRelationCircle`, `_intimacyIdentityLabel`, `_loveStoreStrip`, `_coupleCard`) | `profile_screen.dart:2382–2877` | None (tab) | — | MISSING | No Intimacy tab on any profile. |
| 43 | CP functions (request/respond/disconnect/memories/ring cabinet/heartbeat) | `screens/mine_social_screens.dart:1466–1818` | `CpScreen` (accept/decline, disconnect, memories, heartbeat) | `ui/me/CpScreen.kt:83,527` | PARTIAL | CP Nest exists locally (incl. ring cabinet + heartbeat panel); server CP calls not wired; no love-store strip. |
| 44 | `_openPartner()` + partner id/name/avatar/publicId helpers | `profile_screen.dart:1331–1365,3095` | `CpScreen` partner state | `ui/me/CpScreen.kt:83` | PARTIAL | Partner shown inside CP Nest; no tap-to-open-partner-profile (no public profile exists). |
| 45 | `_CpRuleScreen` (CP rules) | `profile_screen.dart:3340` | None | — | MISSING | No CP rules screen in native. |
| 46 | `_hero()` (cover + avatar hero) | `profile_screen.dart:2934` | None | — | MISSING | Follows from row 32. |
| 47 | `PersonalProfileScreen` (edit profile) | `screens/personal_profile_screen.dart:12` | `ProfileEditScreen` | `ui/me/ProfileEditScreen.kt:75` | PARTIAL | Name/DOB/country/gender/language/save present; avatar/cover/bio/media tiles/change limits all missing. |
| 48 | `pickCountry()` (edit) | `personal_profile_screen.dart:92` | Local country option-picker dialog | `ui/me/ProfileEditScreen.kt:98,340` | PARTIAL | Small hardcoded option list, not the full 243-country list. |
| 49 | `_uploadMedia(slot)` (cover, life_1, travel, life_2, life_3) | `personal_profile_screen.dart:222` | None | — | MISSING | No media upload; avatar tap shows "Avatar photos are not available yet" (`ProfileEditScreen.kt:199`). |
| 50 | `_mediaTile(slot, label)` | `personal_profile_screen.dart:326` | None | — | MISSING | No life/travel photo tiles. |
| 51 | `save()` → `completeLoginProfile(..., bioValue, avatarBytes)` | `personal_profile_screen.dart:397` | Save → `AppState.applyLocalProfile()` | `ui/me/ProfileEditScreen.kt:286` | PARTIAL | Local save only; no bio field, no avatar bytes, no server call. |
| 52 | Bio field (`bioController`) | `personal_profile_screen.dart:23,629` | None | — | MISSING | No bio field in native ProfileEdit (AppState has no bio). |
| 53 | Avatar change in edit (`currentAvatar()`, avatarBytes) | `personal_profile_screen.dart:100,450` | Avatar circle display only | `ui/me/ProfileEditScreen.kt:190` | MISSING | Display only; upload missing. |
| 54 | 3-change limits (`ageChangesRemaining` / `countryChangesRemaining` / `genderChangesRemaining`) | `personal_profile_screen.dart:644,662,680` / `app_state.dart:141–143` | None | — | MISSING | No change counters anywhere in native. |
| 55 | DOB row with "`$dobLabel` • N changes left" | `personal_profile_screen.dart:644` | DOB text field only | `ui/me/ProfileEditScreen.kt:242` | MISSING | No changes-left label. |
| 56 | Gender chips disabled at 0 changes left | `personal_profile_screen.dart:680–707` | Gender picker (no limit) | `ui/me/ProfileEditScreen.kt:258` | PARTIAL | Picker exists; limit enforcement missing. |
| 57 | Visitors list (`profileVisitors` / `profileVisitorsSummary`, last 50 + total) | `infra/backend_api.dart:291,298` | `VisitorsScreen` + `VisitorStore` (last-50 cap, cumulative total, `recordVisit`) | `ui/me/VisitorsScreen.kt:52` / `ui/me/VisitorStore.kt:86,140` | PARTIAL | UI present but local-only (records visits on this phone); no server fetch; `BackendApi.profileVisitorsSummary:174` ready-only. |
| 58 | VIP gate `view_visitors` (min LV1) / `hide_visitors` (min LV11) | `vip/vip_policy.dart:82,111` / `screens/vip_screen.dart:188,430` | None | — | MISSING | No VIP gate and no 95% blur on native VisitorsScreen; all local entries fully visible. |
| 59 | Follow/Fans/Wealth/Charm/Visitors stats row | `profile_screen.dart:430` (explicitly NOT on Mine; lives on main ID page) | Follow/Fans/Charm placeholder cells | `ui/me/MeScreen.kt:280–282` | PARTIAL | Placeholders (0) only; Wealth and Visitors counts absent; no server values. |

## 3. Settings

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 60 | `AppSettingsScreen` (8 rows + sign-out) | `screens/app_settings_screen.dart:11` | `SettingsScreen` | `ui/settings/SettingsScreen.kt:72` | PARTIAL | Row set differs: native has Notifications toggle + Privacy toggle + Clear cache, but no Call settings row and no Feedback row. |
| 61 | `MessageNotificationScreen` (5 toggles: messages, rooms, voice, vibration, floating-room-only; server-persisted `_set`) | `screens/settings_function_screens.dart:14` | Single local "Notifications" toggle | `ui/settings/SettingsScreen.kt:150` | PARTIAL | One on/off toggle, local state only; five granular server-persisted toggles missing. |
| 62 | `BindAccountScreen` + `_bindGoogle()` → `bindGoogleAccount()` | `settings_function_screens.dart:136` / `app_state.dart:514` | `BindAccountScreen` + `AppState.bindGoogle()` (local) | `ui/settings/BindAccountScreen.kt:56` / `data/state/AppState.kt:377` | PARTIAL | UI parity (ID shown, button disabled once linked); link is local-only; `BackendApi.bindGoogleIdentity:111` ready-only. |
| 63 | `LanguageSettingsScreen` (8 languages radio list, `saveLanguagePreference`) | `settings_function_screens.dart:229` / `i18n/vybed_localization.dart:1` | `LanguageSettingsScreen` + `AppLanguages` (8 langs, Arabic RTL) | `ui/settings/LanguageSettingsScreen.kt:72,52` | PRESENT | Same 8 languages (English, Hindi, Arabic, Bengali, Malayalam, Baluchi, Chinese Simplified/Traditional); save is local. |
| 64 | `AboutVybeDScreen` (description + modules note) | `settings_function_screens.dart:330` | About screen (name + local version `1.0.0`) | `ui/settings/SettingsScreen.kt:217,304` | PARTIAL | Name + version only; description and modules note missing. |
| 65 | `BlocklistScreen` (`_load` blockedUsers, `_unblock` setUserBlocked, refresh btn, tap row → public profile) | `settings_function_screens.dart:379` / `infra/backend_api.dart:2393,2408` | `BlocklistScreen` + `BlocklistStore` (local list + unblock) | `ui/settings/BlocklistScreen.kt:58` / `BlocklistStore.kt:119,135` | PARTIAL | List + unblock present local-only; row-tap-to-profile impossible (no public profile); `BackendApi.blockedUsers:195`/`setUserBlocked:198` ready-only. |
| 66 | `PropsScreen` (bag: cosmetics load, `_equip`, Use/Using chip, expiry, shop link → H5 store) | `settings_function_screens.dart:488` / `infra/backend_api.dart:1598,1612` | `BackpackScreen` (gift backpack: Use/Remove, expiry) | `ui/gifts/BackpackScreen.kt:62` | PARTIAL | Bag UI exists but for owned gifts, not cosmetics/frames/vehicles; no equip action, no store link; `BackendApi.purchaseCosmetic:453` ready-only, no `equipCosmetic` in `BackendApi.kt`. |
| 67 | `CallSettingsScreen` (whole screen) | `screens/call_settings_screen.dart:12` | None | — | MISSING | No call-settings UI anywhere in native. |
| 68 | `_setMuteAll()` (mute all calls, server) | `call_settings_screen.dart:52` / `app_state.dart:857` | None (UI) | `data/api/BackendApi.kt:684` | MISSING | API client ready-only; no UI. |
| 69 | Muted people list + `_unmuteUser()` | `call_settings_screen.dart:93,124` | None (UI) | `data/api/BackendApi.kt:693` | MISSING | API client ready-only; no UI. |
| 70 | Ringtone pick, 4 tones (classic/chime/melody/gentle) + `CallRingtonePlayer.preview()` | `call_settings_screen.dart:93,176` / `call/call_ringtone.dart:25,117` | `CallSettingsScreen` ringtone picker | `ui/call/CallSettingsScreen.kt:202` | PRESENT | Batch 2: 4-tone picker + preview playback. |
| 71 | `LegalPolicyScreen` (Terms 7 sections + Privacy 6 sections, 2 tabs) | `screens/legal_policy_screen.dart:5,30` | `TermsPrivacyScreen` (2 short local summaries) | `ui/settings/TermsPrivacyScreen.kt:41,70,80` | PARTIAL | Title + Terms/Privacy split kept; full 13 sections replaced by 2 summaries. |
| 72 | `ResetPasswordScreen` (`_sendOtp` purpose=reset, `_verifyOtp`, `_savePassword` ≥8 + confirm) | `screens/reset_password_screen.dart:55,90,125` | `ResetPasswordDialog` + `validateResetPassword()` | `ui/login/LoginScreen.kt:1011` / `LoginViewModel.kt:383` | PARTIAL | Same validation (6-digit OTP, ≥8-char, confirm match); local placeholder, server calls not wired. |
| 73 | `SharingScreen` (Android Share, Copy Room ID, WhatsApp, Telegram, Facebook, Instagram, Snapchat, `_record`) | `screens/sharing_screen.dart:9,61–103` | None | — | MISSING | No share sheet screen; only invite-link share inside InviteScreen. |
| 74 | `UniqueIdStoreScreen` (catalog load, `_price`, buy → `purchaseUniqueId`, current ID, availability) | `screens/unique_id_store_screen.dart:6,98` / `infra/backend_api.dart:1572,1584` | `UniqueIdScreen` (local free IDs, Buy/Use, 30-day expiry, 131313 permanent) | `ui/me/UniqueIdScreen.kt:72` | PARTIAL | UI present but catalog is free/local, not server catalog/prices; `BackendApi.uniqueIdCatalog:440`/`purchaseUniqueId:443` ready-only. |
| 75 | `showWeeklySignInDialog` (7-day panel, day light colors, claim → `claimWeeklySignIn`, receipt dialog with day images, claimed markers) | `screens/weekly_sign_in_dialog.dart:27,129` / `app_state.dart:1084` | `WeeklySignInScreen` (7-day cycle, local claim, coins credited, reward record) | `ui/me/WeeklySignInScreen.kt:88` | PARTIAL | Claim flow present local-only; day-specific artwork/light colors/receipt dialog missing; `BackendApi.weeklySignInStatus:559`/`claimWeeklySignIn:562` ready-only. |
| 76 | `showWelcomePackDialog` (500,000 coins + VIP1 free 15 days, expiry, "Start Exploring" → `markWelcomePackSeen`) | `screens/welcome_pack_dialog.dart:11,141` / `app_state.dart:1217` | `WelcomePackScreen` (claim once, VIP1 days, local) | `ui/me/WelcomePackScreen.kt:63` | PARTIAL | Local claim present; server grant/mark-seen not wired; VIP-day count constant not verified against 15. |
| 77 | `IdLevelScreen` (`_load` idLevelStatus, `_levelCard`, `_upgradeCard`, `_rewardCard`, `_claim` claimIdLevelReward, `_SourceRow` EXP sources) | `screens/id_level_screen.dart:6,22,68,112,143,161` / `infra/backend_api.dart:1618,1630` | `IdLevelScreen` (level card + EXP bar, earn-EXP sources, rewards 1–10 local claim) | `ui/me/IdLevelScreen.kt:53` | PARTIAL | UI parity local-only; server status/claim not wired; `BackendApi.idLevelStatus:228`/`claimIdLevelReward:234` ready-only. |
| 78 | `MedalGalleryScreen` (tabs: VIP 1–18, Rocket 1–18, Wealth 1–18, Fan Club 1–18, Active Star, Wealth Medal, Live Stream, Live Star, Top Gifter, Fan Power, Family 1–10, Charm 1–18, Noble 1–10, Room Top 3, Event) | `screens/medal_gallery_screen.dart:7,56–164` | `MedalScreen` (VIP medals + Rocket medals sections) | `ui/me/MedalScreen.kt:49` | PARTIAL | Only 2 of ~15 tab groups; Wealth/Fanclub/Family/Charm/Noble/Room/Event/Achievement tabs missing. |
| 79 | `_showVipBadge()` + tier-name helpers (`_vipTier`, `_rocketTier`, `_wealthTier`, `_fanclubTier`, `_familyTier`, `_charmTier`, `_nobleTier`) | `medal_gallery_screen.dart:258,391–509` | `MedalDetailScreen` + `VipData.levelName()/rocketTier()` | `ui/me/MedalScreen.kt:142` / `ui/me/VipData.kt` | PARTIAL | VIP + Rocket tiers only; other five tier-name sets missing. |
| 80 | `FeedbackScreen` (`_load`, `_pickScreenshot`, `_submit` with device info + file upload) | `screens/mine_social_screens.dart:592,639,696` / `infra/backend_api.dart:170,2534` | `FeedbackScreen` + `FeedbackScreenshotPicker` | `ui/me/FeedbackScreen.kt:47` / `ui/me/FeedbackScreenshot.kt:140` | PRESENT | Batch 2: screenshot attach + device info + server submit wired. |
| 81 | `WealthLevelScreen` (`_load`) | `screens/mine_social_screens.dart:217,235` | `WealthLevelScreen` | `ui/me/WealthLevelScreen.kt` | PRESENT | Batch 2: wealth screen wired from the Me menu. |
| 82 | `MedalOfHonorScreen` (`_load`) | `screens/mine_social_screens.dart:382,400` | `MedalScreen` (partial cover) | `ui/me/MedalScreen.kt:49` | PARTIAL | Medal list exists in MedalScreen, but the separate Medal-of-Honor screen (owned-medal view) is not replicated. |
| 83 | `TaskScreen` (`_load`, `_claim`) | `screens/mine_social_screens.dart:467,486,495` | None | — | MISSING | No tasks UI; `BackendApi.mineTasks:565`/`claimMineTask:568` ready-only. |
| 84 | Sign out row (provider subtitle, `popUntil` first route) | `screens/app_settings_screen.dart:150` / `app_state.dart:938` | Sign out → `AppState.signOut()` | `ui/settings/SettingsScreen.kt:239` / `data/state/AppState.kt:404` | PRESENT | Works; provider subtitle ("Google account"/"Email account") not shown. |

## 4. Wallet / Economy

| # | Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|---|
| 85 | `WalletScreen` (refreshWallet on open, coins card → Coins History, diamonds card → Diamonds, role-wallet card gated by `userRole`, recent transactions top 20, refresh button) | `screens/wallet_screen.dart:10,23,43,60,73,87,144` / `app_state.dart:1028` | `WalletScreen` (balance cards, Recharge sheet, Gift Festival, Backpack, Diamonds, role rows, inline local tx list) | `ui/wallet/WalletScreen.kt:73` | PARTIAL | Structure present; no separate Coins History screen; transactions are local-only; role rows shown ungated with 0 balance (no local role). |
| 86 | `CoinsHistoryScreen` (`load`, `_pollHistory`, "Seller Received" button) | `screens/wallet_detail_screens.dart:60,93,104,180` | None | — | MISSING | No coins-history screen; only inline local tx list; `BackendApi.coinsHistory:507` ready-only. |
| 87 | `SellerReceivedCoinsScreen` (`load`, `_pollHistory`) | `wallet_detail_screens.dart:241,274,285` | None | — | MISSING | No seller-received screen; row model exists (`ModelsWallet.kt:266`). |
| 88 | `DiamondsWalletScreen` (load, poll, exchange panel, gift history, conversions list) | `wallet_detail_screens.dart:353,406,434,524,695,730` | `DiamondScreen` (exchange panel only) | `ui/wallet/DiamondScreen.kt:69` | PARTIAL | Exchange present; diamond gift-history and conversions lists missing; `BackendApi.diamondsHistory:510` ready-only. |
| 89 | `DiamondExchange` (5 diamonds = 3 coins; 100 = 60; multiples of 5 exact) | `utils/diamond_exchange.dart:3` | `DiamondExchange` object (identical math) | `ui/wallet/DiamondScreen.kt:262` | PRESENT | 1:1 port (`coinsForDiamonds`, `isExactAmount`). |
| 90 | `convert()` (multiple-of-5 + balance check → backend `convertDiamonds`) | `wallet_detail_screens.dart:461` / `infra/backend_api.dart:1314` | `DiamondScreen.convert()` (local validation + local credit) | `ui/wallet/DiamondScreen.kt:90` | PARTIAL | Same validation/messages, but labelled "Local only — no backend call"; `BackendApi.convertDiamonds:517` ready-only. |
| 91 | `RoleWalletDetailScreen` (role detail, USD balance, PIN `setupCredential`, `sendCoins`, permanent ledger) | `wallet_detail_screens.dart:764,876,909,1042` | `RoleWalletScreen` + `RoleWalletStore` (4-digit PIN / merchant 6–32 credential, 5-fail → 15-min lockout, Send Coins dialog) | `ui/wallet/RoleWalletScreen.kt:66,248,329` | PARTIAL | UI parity local-only; balances 0 until backend syncs; permanent ledger view not present; `BackendApi.roleWalletDetail:520`/`roleWalletCoinTransfer:535` ready-only. |
| 92 | `setupCredential()` (set/change PIN, dialog Cancel/Continue) | `wallet_detail_screens.dart:876` / `infra/backend_api.dart:1339` | `CredentialDialog` (current/new/confirm) | `ui/wallet/RoleWalletScreen.kt:248` | PRESENT | Local credential set/change works with same shape. |
| 93 | `sendCoins()` (receiver ID, amount, credential, receiver wallet Normal/Seller) | `wallet_detail_screens.dart:909,941` | `SendCoinsDialog` (receiver ID, amount, credential, receiver wallet) | `ui/wallet/RoleWalletScreen.kt:329` | PARTIAL | Same form + local validation; no server transfer executed. |
| 94 | `CoinSellerScreen` (thin wrapper → `RoleWalletDetailScreen` coin_seller) | `screens/coin_seller_screen.dart:6` | `RoleWalletScreen(COIN_SELLER)` | `ui/wallet/RoleWalletScreen.kt:66` / `WalletScreen.kt:107` | PRESENT | Same wrapper shape. |
| 95 | `RechargeScreen` (packs, first-recharge badge, `_buyPack`, `_onPurchases`, `_ProviderTile` coin sellers/merchants, `_openProvider`) | `screens/recharge_screen.dart:14,129,152,244,481,583` | `RechargeSheet` inside `WalletScreen` | `ui/wallet/WalletScreen.kt:357` | PARTIAL | **Verified: NO money work — packs only show "Coming Soon — Play Billing comes later. No purchase is possible yet."** No purchase call anywhere; first-recharge badge and provider tiles/message missing. |
| 96 | `PlayBillingService.packs` (coins_8000000 $1, coins_16000000 $2, coins_40000000 $5, coins_80000000 $10) | `infra/play_billing.dart:48–52` | 4 packs $1/$2/$5/$10 = 8M/16M/40M/80M coins | `ui/wallet/WalletScreen.kt:343` | PRESENT | Pack data parity; purchase disabled (row 95). |
| 97 | First-recharge DOUBLE coins + VIP1 for 10 days badge | `screens/recharge_screen.dart:185,199,439` | None | — | MISSING | No first-recharge badge, no DOUBLE grant, no VIP1 grant in native. |
| 98 | `_onPurchases()` → `verifyPlayPurchase` (coins credited + first-recharge bonus) | `recharge_screen.dart:152,208` / `infra/backend_api.dart:1166` | None | `data/api/BackendApi.kt:504` | MISSING | No billing listener/verify; API client ready-only. |
| 99 | `rechargeProviders()` (coin sellers / merchants + message) | `recharge_screen.dart:67,88,244` / `infra/backend_api.dart:1140` | None | `data/api/BackendApi.kt:494` | MISSING | No provider tiles; API client ready-only. |
| 100 | `InviteShareScreen` (`_load` inviteSummary, `_copyCode`, `_copyLink`, `_share`, `_join` 7-digit bind, `_showWithdrawDialog`, dollar commissions/withdrawals tables, invited-users table, "800,000 coins + 5% of recharges for 3 months" text) | `screens/invite_share_screen.dart:10,39,104,300,308,317,321,763,826` / `infra/backend_api.dart:3151,3160,3182` | `InviteScreen` (7-digit local code, copy link, Android share, withdraw form saved locally as pending, invited count) | `ui/me/InviteScreen.kt:62` | PARTIAL | Code/link/share/withdraw-entry present local-only; join-code entry, commissions/withdrawals/invited-users tables, and server data missing; `BackendApi.inviteSummary:571`/`withdrawInviteDollars:584`/`bindInvitationCode:577` ready-only. |
| 101 | `_join()` (bind invitation code; 48h window, cannot-invite-self, device-already-used errors) | `invite_share_screen.dart:321` | None | `data/api/BackendApi.kt:577` | MISSING | No join-code entry in native InviteScreen; API client ready-only. |
| 102 | `_showWithdrawDialog()` (min $3, seller/merchant picker, "$1 → 11,000,000 seller coins") | `invite_share_screen.dart:99,104,166,249` | Withdraw form (amount + method, saved pending locally) | `ui/me/InviteScreen.kt:171,215` | PARTIAL | Form present but local-pending only; no seller/merchant picker, no 11M-coins rule, no minimum enforcement verified. |
| 103 | Wallet ledger (recent transactions top 20, `refreshWallet`) | `screens/wallet_screen.dart:144` / `app_state.dart:1028` | Inline local transaction list in `WalletScreen` | `ui/wallet/WalletScreen.kt:289` | PARTIAL | Local tx list only; server `wallet()` (`BackendApi.kt:148`) not called by UI. |

**Notes / caveats:** Biggest missing cluster: the entire `PublicProfileScreen` (rows 32–46: follow, chat, report/block, cover, medal strip, stats, intimacy/CP tab, room chip) — nothing of it exists natively, and it blocks Blocklist row-tap-to-profile and CP partner-profile navigation too. Settings gaps are UI-only, API-ready: call settings (mute-all, muted users, 4 ringtones) have full `BackendApi` coverage but zero native UI; same for Tasks (`mineTasks`/`claimMineTask`) and Coins/Seller-Received history. Recharge verified safe: `WalletScreen.kt:352–370` states "NO purchase button and NO billing call anywhere here" — packs tap only shows "Coming soon". First-recharge DOUBLE + VIP1 10 days is entirely absent (not even as Coming Soon text). Local-only pattern: Login (Google/email/OTP/reset), ProfileEdit save, Bind Google, Weekly sign-in claim, Welcome-pack claim, ID-level rewards, Unique-ID buy, Diamond convert, Role-wallet PIN/send, Invite withdraw — all exist as UI but run on local placeholders; the matching `BackendApi` methods exist ready-only and are not called from these screens. Native extras with no Flutter counterpart: "Clear cache" row in Settings, "Sell — Coming soon" and "Gift Festival" rows in Wallet, and "Customization Center" in Me opens ProfileEdit (not the Props/bag screen — Flutter's PropsScreen is cosmetics, native Backpack is gifts). Visitors nuance: Flutter has no Visitors list UI screen either — only `profileVisitors` API + the VIP `view_visitors` privilege. Native actually goes further with a local-only `VisitorsScreen` (last 50 + cumulative total), but with no server data, no VIP gate, and no blur.

---

# §7 — Room gifts / BGM / KTV / Room tools / owner / admin / in-room games (child `13d3009c`)

**Scope:** Read-only. Every row below was checked with `grep` in code — no guessing from memory. Flutter: `~/workspace/vybed-work/apps/mobile/lib/`. Native: `~/workspace/vybed-native-kotlin/app/src/main/kotlin/com/vybed/app/`. Reused: `AUDIT-partA-flutter-ui.md` §6 + `~/workspace/vybed-lucky-video-analysis.md`.

**Headline pattern:** the native UI for gifts / BGM / tools / games / rocket is largely **present as local-only UI**, but the **server calls are almost never wired** — `BackendApi.kt` has the endpoints (sendGift, broadcast/stopRoomBgm, create/join/start/drawLuckyGame, pouch, rocket rewards, ranking, blacklist, join requests, room settings…), yet `RoomViewModel.kt` calls **none** of them for these areas (verified by grep: zero matches). Biggest true gaps: gift count selector, gift ribbon banner, month top-gifter chip, room gift-events poll, 3D GLB gifts, room broadcast BGM, BGM song search/import/remove, seat-down pause, join-request review UI, score list, rocket level page + per-rank rewards, H5 games overlay.

## 1. Gifts in room

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `_sendGiftByDefinition` | `screens/room_screen.dart:11157` | `sendGiftToRecipients` | `ui/room/RoomViewModel.kt:752` | PARTIAL | Native sends 1 copy per recipient, local-only; never calls `BackendApi.sendGift` (`data/api/BackendApi.kt:413`). |
| `_sendGiftToSeatUser` | `screens/room_screen.dart:3813` | "Send gift" button (`onSendGift`) | `ui/room/RoomAdminSheet.kt:142` | PARTIAL | Opens gift flow for that user; send itself is local-only. |
| Gift count selector chips (1, 7, 77, 177, 777, 7777) | `screens/room_screen.dart:4416` | `GiftCountStore` + `GiftPanel` selector | `ui/room/GiftCountStore.kt` / `ui/room/GiftPanel.kt` | PRESENT | Batch 2: count selector built (b2-roomgifts); `sendGiftToRecipients(..., count)` charges once. |
| `_giftComboCount` / `_giftComboTotal` state | `screens/room_screen.dart:315-316` | `uiState.giftCombo` | `ui/room/RoomViewModel.kt` + `ui/room/GiftPanel.kt:179` | PARTIAL | Combo count tracked and shown ("Combo xN"); running total coins not surfaced. |
| `_startGiftComboTimer` | `screens/room_screen.dart:11345` | — none — | — | MISSING | No combo countdown timer in native; combo button stays while `lastSentGift != null`. |
| `_hideGiftCombo` | `screens/room_screen.dart:11353` | — none — | — | MISSING | Same — no timed combo hide. |
| `_sendGiftCombo` | `screens/room_screen.dart:11373` | `comboSendLastGift()` | `ui/room/RoomViewModel.kt:510` | PARTIAL | Re-sends last gift to same recipients; no count multiplier, no server call. |
| `_showGiftRibbon` (combo ribbon/banner, 4s timer) | `screens/room_screen.dart:8720` | `GiftRibbon` in shared top slot | `ui/room/GiftRibbon.kt`; `ui/room/RoomScreen.kt` | PRESENT | Batch 2: ribbon published from `applyGiftSend`, shared slot (right → 2s hold → left). |
| `GiftRibbonBanner` widget (VIP level, sender/receiver/gift) | `widgets/gift_ribbon_banner.dart:41` | `GiftRibbon` banner | `ui/room/GiftRibbon.kt` | PRESENT | Batch 2: ribbon banner widget built + wired. |
| Big live sent-count number | `screens/room_screen.dart:8782` (`_buildSeatGiftImpactEffect`) | `BigSentCount` / `bigSentCountText` | `ui/room/GiftEffectOverlay.kt:224` / `:213` | PRESENT | Big centre number driven by `giftCombo`. |
| 2.0x sent-gift size rule | `screens/room_screen.dart:8604` (`_playGiftEffect`) | `giftDisplayScale` | `ui/room/GiftEffectOverlay.kt:97` | PRESENT | Exact 2.0x ratio: SVGA big 1.488 / small 0.744; static big 1.24 / small 0.62. |
| Big-gift threshold | `screens/room_screen.dart:11012` (`_bigGiftCoinThreshold = 500000`) | `isBigGift` / `BIG_GIFT_COIN_THRESHOLD = 200000` | `ui/room/GiftEffectOverlay.kt:127` | PARTIAL | Thresholds differ: Flutter 500,000 vs native 200,000 for big display. |
| Gift queue | `screens/room_screen.dart` (claimed in AUDIT-partA §6) | — none — | — | PARTIAL | No queue code found in Flutter either (only 600 ms dedup guard in `_playGiftEffect`, `:8637`); native is a single-effect slot. |
| `_playGiftSvga` | `screens/room_screen.dart:11040` | `SvgaGiftView` / `shouldPlaySvga` | `ui/room/SvgaGiftView.kt:52` / `:48` | PRESENT | Same 20,000 unit-cost threshold (`SVGA_MIN_UNIT_COST = 20_000`). |
| `_playGiftVideo` | `screens/room_screen.dart:10869` | `VideoGiftView` / `shouldPlayVideo` | `ui/room/VideoGiftView.kt:44` / `:41` | PRESENT | Non-looping playback, volume 1.0. |
| `_playGiftGlb` (3D gifts) | `screens/room_screen.dart:10735` | — none — | — | MISSING | No GLB/SceneView renderer in native; GLB appears only in comments; `StoreScreen.kt:66` notes "no SceneView yet". |
| `_isDragonGift` (dragon gifts skip SVGA) | `screens/room_screen.dart:11030` | — none — | — | MISSING | Native plays dragon SVGA like any gift (`fire-dragon` has `svgaKey`, `GiftCatalog.kt:82`). |
| Gift ranking `_load` | `screens/room_gift_ranking_screen.dart:68` | `GiftRankingScreen` | `ui/room/GiftRankingScreen.kt:78` | PARTIAL | Native has Daily/Weekly/Monthly tabs + "You" row but local placeholder rows; never calls `roomGiftRanking` (`BackendApi.kt:331`). |
| Month top-gifter chip in room header | `screens/room_screen.dart:2391` (`_monthTopGifterInRoom`) | `MonthTopGifterChip` in shared top slot | `ui/room/MonthTopGifter.kt`; `ui/room/RoomScreen.kt` | PRESENT | Batch 2: chip renders in the shared top slot; tap opens ranking. |
| `monthTopGifterInRoom` (shows only while top gifter is in room) | `room/month_top_gifter.dart:7` | `MonthTopGifterChip` + `monthTopGifter` flow | `ui/room/MonthTopGifter.kt`; `ui/room/RoomViewModel.kt` | PRESENT | Batch 2: flow null until connect-time; chip shows when set. |
| `_monthTopBanner` (ranking screen) | `screens/room_gift_ranking_screen.dart:132` | — none — | — | MISSING | Same — no month-top banner in native ranking. |
| DM gifts `_sendGift` + `_DmGiftPicker` | `screens/conversation_screen.dart:502` | Gift picker in `MessageScreen` | `ui/message/MessageScreen.kt:667` | PARTIAL | Native DM gift picker exists but local-only; no mutual-friends gate, no server `kind='gift'` DM row. |
| Gift panel categories (Flutter room panel: Normal, Lucky, CP, Country, Luxury, Backpack) | `screens/room_screen.dart:4013` | `GiftCategory` (10 entries) | `ui/gifts/GiftCatalog.kt:51` | PRESENT | Native is a superset (adds Popular, Gift Box, Exclusive, Custom); panel renders all 10 (`GiftPanel.kt:216`). |
| Gift search in panel | — none in Flutter room panel — | `searchGifts` | `ui/gifts/GiftCatalog.kt:315` + `ui/room/GiftPanel.kt:201` | PRESENT | Native extra — Flutter room panel has no gift search. |
| Gift favorites | — none in Flutter room panel — | `GiftFavorites` | `ui/gifts/GiftCatalog.kt:330` + `ui/room/GiftPanel.kt:265` | PRESENT | Native extra — star toggle, persisted, shown on Popular tab. |
| Backpack tab (owned gifts, consume copies not coins) | `screens/room_screen.dart:3922` | `GiftCategory.BACKPACK` + `BackpackStore` | `ui/room/GiftPanel.kt:112` | PRESENT | Owned counts shown; backpack sends consume owned copies. |
| Instant coin cut on send | `screens/room_screen.dart:11157` | `sendGiftToRecipients` | `ui/room/RoomViewModel.kt:752` | PARTIAL | Native cuts local wallet instantly; no server send. |
| Parallel multi-recipient send | `screens/room_screen.dart:4400` | `sendGiftToRecipients` (dedupe + parallel) | `ui/room/RoomViewModel.kt:752` | PARTIAL | Parallel multi-recipient, local-only; no server batch. |
| `_applyRoomGiftEvents` (poll gift events → effects) | `screens/room_screen.dart:1304` | — none — | — | MISSING | Native never calls `roomGiftEvents` (`BackendApi.kt:328`); no incoming-gift poll path. |
| `_isRoomGiftAnnouncement` (gift chat announcement) | `screens/room_screen.dart:1183` | System chat line in `applyGiftSend` | `ui/room/RoomViewModel.kt:218` | PARTIAL | Native announces own sends locally only; no incoming-gift announcement path. |
| `_recordCharm` (per-receiver coin totals + throttled toast) | `screens/room_screen.dart:1904` | Charm counter +1 per gift | `ui/room/RoomViewModel.kt:748`, `:1070` | PARTIAL | Native increments one local counter value; no per-user totals, no toast. |
| `_showLuckyWinAnnouncement` (top Lucky banner + chat line) | `screens/room_screen.dart:8751` | `LuckyTopBanner` + `LuckyWinBroadcast` | `ui/room/LuckyGiftDisplay.kt:72` + `ui/room/LuckyWinBroadcast.kt:34` | PRESENT | Purple-gold banner, winner DP+name+level, "Win X by sending [gift]", big ×N Times + "Pro" badge (`LuckyGiftDisplay.kt:145-161`). |
| Lucky banner multipliers ×100–×1000 + tier colours | `screens/room_screen.dart:8751` | `luckyBannerGradientHex`, `LUCKY_MAX_MULTIPLIER=1000`, `LUCKY_BIG_WIN_MULTIPLIER=100` | `ui/room/LuckyGift.kt:142`, `:36`, `:40` | PRESENT | Tier-colour gradient by multiplier. |
| Win orb popup (centre, "Win X, N Times") | — none in Flutter (video UPDATE says add) — | `WinOrbPopup` / `shouldShowWinOrb` | `ui/room/LuckyWinEffects.kt:290` / `ui/room/LuckyGift.kt:295` | PRESENT | Native extra — Flutter has no orb. |
| Gold coin rain (big win) | — none in Flutter (video UPDATE says add) — | `GoldCoinRain` / `shouldShowCoinRain` | `ui/room/LuckyWinEffects.kt:137` / `ui/room/LuckyGift.kt:291` | PRESENT | Native extra — 2,800 ms rain + rays + confetti. |
| "Large lucky packages!" orange banner | — none in Flutter (video UPDATE says add) — | `LuckyPackagesBanner` / `isLuckyPackagesActive` | `ui/room/LuckyGiftDisplay.kt:330` / `ui/room/LuckyGift.kt:272` | PRESENT | Native extra. |
| Blue send strip (sender DP + "All mics" + gift + ×N + +coins + receive) | — none in Flutter as a widget — | `LuckySendStrip` | `ui/room/LuckyGiftDisplay.kt:185` | PRESENT | Native extra; live count/coins via `accumulateLuckyWin` (`LuckyGift.kt:319`). |
| Real-time prize pool | — none in Flutter room code — | `poolContributionFor` (`LUCKY_POOL_SHARE_DIVISOR=10`) | `ui/room/LuckyGift.kt:150` | PARTIAL | Native pool grows 10% per Lucky send, local-only; no server pool. |
| Rebate text ("up to 1000 times the coin rebate") | — video spec — | `LUCKY_REBATE_TEXT` | `ui/room/LuckyGift.kt:47` + `ui/room/GiftPanel.kt:237` | PRESENT | Shown on the Lucky tab. |
| Chat win lines ("to All mics [gift] N in total, Win X coins") | `screens/room_screen.dart:8751` | `luckyChatLine` / `totalWonChatLine` | `ui/room/LuckyGift.kt:235` / `:346` | PRESENT | Includes "Total won X by sending NxY coins" line. |
| 77-combo + total ≥400k banner triggers | — no such gate in Flutter (banner on every Lucky win) — | `shouldShowLuckyBanner` (`LUCKY_BANNER_MIN_TOTAL_VALUE=400_000`, `LUCKY_BANNER_COMBO_TRIGGER=77`) | `ui/room/LuckyGift.kt:220`, `:199`, `:207` | PRESENT | Native rule present; behaviour differs — native gates the banner, Flutter shows it on every Lucky win. |
| Shared top slot (one 2-line banner at a time) | `screens/room_screen.dart:8685` (`_enqueueTopBanner`, queue max 10, 4 s each) | `LuckyWinBroadcast` single `StateFlow` + `lastTopBanner` | `ui/room/LuckyWinBroadcast.kt:34` + `ui/room/RoomScreen.kt:340` | PARTIAL | One shared slot app-wide, but no queue and no 4 s rotation; rocket/game/VIP-entry banners don't exist yet (`RoomScreen.kt:457-460`). |
| Combo button (big pink/red circle, bottom right) | `screens/room_screen.dart:11345` | `LuckyComboButton` | `ui/room/LuckyGiftDisplay.kt:287` + `ui/room/RoomScreen.kt:901` | PRESENT | Wired to `comboSendLastGift()`. |
| Gifts store page `_send` / `_chooseRoom` / `_load` | `screens/gifts_screen.dart:225` / `:104` / `:56` | `GiftFestivalScreen` + `SendGiftDialog` | `ui/gifts/GiftFestivalScreen.kt:77` / `:285` | PARTIAL | Native has search + room chooser + send dialog, local-only. |
| `GiftMediaPreview` (video / emoji fallback) | `widgets/gift_media_preview.dart:9` | `VideoGiftView` + `GiftEmojiCircle` | `ui/room/VideoGiftView.kt:44` + `ui/room/GiftEffectOverlay.kt:184` | PRESENT | — |

## 2. BGM / KTV

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| `loadLocalSongs` (MediaStore) | `room/ktv_service.dart:247` | `queryLocalSongs` | `ui/room/BgmLibrary.kt:48` | PRESENT | All local phone songs via MediaStore. |
| `search` (song search) | `room/ktv_service.dart:235` | BGM song search | `ui/room/BgmPanel.kt` | PRESENT | Batch 2: song search built (b2-roomgifts). |
| `importLocalSong` | `room/ktv_service.dart:297` | import + persist | `ui/room/BgmPanel.kt` | PRESENT | Batch 2: import persists into the library. |
| `_persistLocalSongs` | `room/ktv_service.dart:277` | — none — | — | MISSING | No local-song persistence. |
| `removeLocalSongAndFile` / `removeLocalSong` | `room/ktv_service.dart:355` / `:377` | remove song | `ui/room/BgmPanel.kt` | PRESENT | Batch 2: remove-song built (b2-roomgifts). |
| `localSongCount` / `canAddLocalSong` (max cap) | `room/ktv_service.dart:232` | — none — | — | MISSING | No song-count cap. |
| `addToQueue` (queue) | `room/ktv_service.dart:394` | `ensurePlaylist` | `ui/room/BgmPlayer.kt:60` | PARTIAL | Playlist replace only; no add-one-to-queue. |
| `giveUp` | `room/ktv_service.dart:417` | — none — | — | MISSING | No give-up/leave-queue. |
| `setVolume` | `room/ktv_service.dart:101` | `setVolume` + slider + gold % | `ui/room/BgmPlayer.kt:89` + `ui/room/BgmPanel.kt:326`, `:343` | PRESENT | Volume % shown. |
| `cycleRepeatMode` (off/all/one) | `room/ktv_service.dart:111` | `cycleBgmRepeat` | `ui/room/RoomViewModel.kt:993` + `ui/room/BgmPanel.kt:147` | PRESENT | Repeat off/all/one with matching icons. |
| `setOutputMuted` + mute memory | `room/ktv_service.dart:122` | `toggleBgmMute` (volume 0 when muted) | `ui/room/RoomViewModel.kt:1005` + `ui/room/BgmPanel.kt:139` | PRESENT | Mute state held in ViewModel; disk persistence not verified. |
| `playCurrent` | `room/ktv_service.dart:130` | `selectBgmTrack` (tap song plays) | `ui/room/RoomViewModel.kt:1015` + `ui/room/BgmPanel.kt:415` | PARTIAL | Tap-to-play present; no separate play-current call. |
| `pause` / `resume` / `togglePlayPause` | `room/ktv_service.dart:149` / `:156` / `:172` | `pause` / `resume` / `toggleBgmPlay` | `ui/room/BgmPlayer.kt:85` / `:80` + `ui/room/RoomViewModel.kt:964` | PRESENT | — |
| `stopPlayback` | `room/ktv_service.dart:181` | `stopBgm` (permission-gated) | `ui/room/RoomViewModel.kt:1043` | PARTIAL | Local stop only; never calls `stopRoomBgm` API. |
| `stopForSeatDown` (pause on seat-down) | `room/ktv_service.dart:187` | — none — | — | MISSING | No seat-down pause wiring anywhere in native. |
| `playNext` / `playPrevious` | `room/ktv_service.dart:206` / `:213` | `bgmNext` / `bgmPrevious` | `ui/room/RoomViewModel.kt:969` / `:977` | PRESENT | Index wrap-around. |
| `_playNextAfterCompletion` (auto-advance) | `room/ktv_service.dart:74` | `onEnded` → `bgmEnded` | `ui/room/BgmPlayer.kt:49` + `ui/room/RoomViewModel.kt:1032` | PARTIAL | `bgmEnded` only sets playing=false; advance relies on ExoPlayer repeat mode, no explicit next-track logic. |
| `_refreshRoomBgm` (`getRoomBgm` poll) | `screens/room_screen.dart:211` | — none — | — | MISSING | Native never calls `getRoomBgm` (`BackendApi.kt:385` exists, unused). |
| `broadcastRoomBgm` (playlist-page broadcast button) | `screens/room_screen.dart:15324` | `toggleBgmBroadcast` + broadcast row | `ui/room/RoomViewModel.kt:1011` + `ui/room/BgmPanel.kt:351` | PARTIAL | Local-only flag + "Broadcasting: … (local only)" metadata row; never calls `broadcastRoomBgm` API. |
| `stopRoomBgm` + stop permission (broadcaster/owner/admin only) | `screens/room_screen.dart:12403` | `stopBgm` + `canStopBgm` | `ui/room/RoomViewModel.kt:1043` | PARTIAL | Same permission rule enforced locally; no `stopRoomBgm` API call. |
| "Playing:" strip (small white STOP button, right end) | `screens/room_screen.dart:12372` | "Playing:" text + stop button | `ui/room/BgmPanel.kt:245`, `:267` | PARTIAL | Strip exists only inside the BGM sheet, not as a persistent room-screen strip. |
| `_RoomMusicPlayerBar` (song, volume slider gold %, speaker mute, Repeat/Prev/Pause/Next/Playlist) | `screens/room_screen.dart:14967` | `BgmPanel` | `ui/room/BgmPanel.kt:85` | PARTIAL | Same controls in one panel; no separate persistent music bar on the room screen. |
| `_BgmPlaylistPage` (tap song = play/pause, equalizer icon, broadcast) | `screens/room_screen.dart:15158` | Song list `LazyColumn` + tap-to-play | `ui/room/BgmPanel.kt:400`, `:415` | PARTIAL | Tap-to-play present; no equalizer icon for the playing song; broadcast is a toggle row, not per-song. |
| `_BgmLocalMusicPage` (local music list + search) | `screens/room_screen.dart:15373` | Local songs list | `ui/room/BgmPanel.kt:400` | PARTIAL | List present; no search, no import/remove. |
| BGM tile in Basic Tools | `screens/room_screen.dart:9908` | — no `BGM` entry in `RoomTool` enum — | `ui/room/RoomToolsPanel.kt:63` | PARTIAL | BGM opens from the room bottom bar instead (`RoomScreen.kt:584`). |

## 3. Room tools / owner / admin

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| Red Pocket (LP) tool | `screens/room_screen.dart:9898` | `RED_POCKET` → `LuckyPouchSheet` | `ui/room/RoomToolsPanel.kt:63` | PRESENT | — |
| Sound tool | `screens/room_screen.dart:9902` | `SOUND` → `toggleSound` | `ui/room/RoomToolsPanel.kt:63` | PRESENT | Mute toggle with subtext. |
| BGM tool | `screens/room_screen.dart:9908` | — not in tools grid — | `ui/room/RoomScreen.kt:584` | PARTIAL | Reachable from bottom bar only. |
| Room mode tool | `screens/room_screen.dart:9912` | `ROOM_MODE` → settings MODE section | `ui/room/RoomToolsPanel.kt:63` | PRESENT | 4 modes: Friends-making / Music / Game / KTV (`RoomSettingsSheet.kt:52`). |
| Block effects tool | `screens/room_screen.dart:9916` | `BLOCK_EFFECTS` → `BlockEffectsSheet` | `ui/room/RoomToolsPanel.kt:235` | PRESENT | 4 toggles: gift / frame / entry / vehicle (`RoomViewModel.kt:toggleBlockEffect`). |
| Room theme tool | `screens/room_screen.dart:9920` | `ROOM_THEME` → theme section | `ui/room/RoomToolsPanel.kt:63` | PRESENT | — |
| Seat tool | `screens/room_screen.dart:9924` | `SEAT` → `SeatManageSheet` | `ui/room/RoomToolsPanel.kt:63` | PARTIAL | Sheet file exists; per-seat actions not line-verified here; `toggleSeatLock` exists (`RoomViewModel.kt:1270`). |
| Private room tool | `screens/room_screen.dart:9928` | `PRIVATE_ROOM` → private section | `ui/room/RoomSettingsSheet.kt:291` | PRESENT | — |
| Counter tool | `screens/room_screen.dart:9933` | `COUNTER` → `toggleCounter` | `ui/room/RoomViewModel.kt:1072` | PRESENT | Charm counter on/off + value. |
| Public Screen tool | `screens/room_screen.dart:9940` | `PUBLIC_SCREEN` → `PublicScreenSheet` | `ui/room/RoomToolsPanel.kt:498` | PRESENT | On / admins-only toggle. |
| Setting tool | `screens/room_screen.dart:9944` | `SETTING` → `RoomSettingsSheet` | `ui/room/RoomToolsPanel.kt:63` | PRESENT | — |
| Report tool | `screens/room_screen.dart:9948` | `REPORT` → `ReportSheet` | `ui/room/RoomToolsPanel.kt:327` | PARTIAL | Tile present; report flow is reason-only local (see next row). |
| Launch event tool | `screens/room_screen.dart:9952` | `LAUNCH_EVENT` → `RocketSheet` | `ui/room/RoomScreen.kt:316` | PRESENT | Routes to rocket sheet. |
| Lucky number tool (+ settings gear) | `screens/room_screen.dart:9956` | `LUCKY_NUMBER` → `LuckyNumberSheet` | `ui/room/RoomToolsPanel.kt:63` | PRESENT | Price/range settings are chips inside the sheet. |
| Lucky Number Game tool | `screens/room_screen.dart:9963` | `LUCKY_NUMBER_GAME` → same sheet | `ui/room/RoomToolsPanel.kt:63` | PRESENT | Same destination as Lucky number. |
| VIP-only Room tool | — not in Flutter tools lists — | `VIP_ONLY_ROOM` → VIP section (level 0–18) | `ui/room/RoomSettingsSheet.kt:318` | PRESENT | Native extra. |
| Chat clear tool | — room function in Flutter, not a tools tile — | `CHAT_CLEAR` tile | `ui/room/RoomToolsPanel.kt:63` | PRESENT | Native exposes it as a tile. |
| Messages tool | bottom-bar envelope in Flutter | `MESSAGES` → `RoomMessagesSheet` | `ui/room/RoomToolsPanel.kt:404` | PRESENT | — |
| Owner panel tile | — no owner-panel tile in Flutter — | `OWNER_PANEL` (owner-only filtered) | `ui/room/RoomToolsPanel.kt:61` | PRESENT | Native extra grouping. |
| `_openRoomSettings` (name, announcement, seat count, password, theme, welcome image) | `screens/room_screen.dart:2590` | `RoomSettingsSheet` (GENERAL/MODE/THEME/PRIVATE/VIP/PUBLIC) | `ui/room/RoomSettingsSheet.kt:70` | PARTIAL | Native has name/announcement/seats 8–42/mode/join mode/theme/VIP-only/private/public; no room password field, no welcome image, no seat theme. |
| `_applyRoomSettings` | `screens/room_screen.dart:2553` | `setRoomName` / `setSeatCount` / `setTheme` | `ui/room/RoomViewModel.kt:1078` / `:1082` / `:1094` | PARTIAL | Native applies locally; never calls `saveRoomSettings`/`roomSettings` API. |
| `_applyRoomControls` (seat lock/mute, seat requests/invites, mic mode, chat banned) | `screens/room_screen.dart:2420` | `toggleSeatLock` | `ui/room/RoomViewModel.kt:1270` | PARTIAL | Seat lock local only; seat request/invite resolve, mic mode and chat-ban controls not found in native. |
| Themes: official black-dragon default, free | `screens/room_screen.dart:14133` (`id: 'official'`, `price: 0`) | `RoomTheme.OFFICIAL` ("Free") + `roomThemeBackground` | `ui/room/RoomSettingsSheet.kt:239`, `:422` | PRESENT | Official default black-dragon, free; native has official + 3 local themes (Flutter store themes are server-driven). |
| Room DP / name editing | `screens/room_screen.dart:2096` (`_roomInfoRow`) | General section (name + DP placeholder) | `ui/room/RoomSettingsSheet.kt:150` | PARTIAL | Name editable; DP is a placeholder ("upload comes later"). |
| Join mode picker (Direct / Approval / Prohibit) | `screens/room_screen.dart:16034` | Join-mode picker in MODE section | `ui/room/RoomSettingsSheet.kt:211` | PARTIAL | Picker present; local only, never calls `setRoomJoinMode` API. |
| Join requests review (`_ReviewApplicationTab`, approve/reject) | `screens/room_screen.dart:16217` | `JoinRequestReviewSheet` | `ui/room/JoinRequestReviewSheet.kt` | PRESENT | Batch 2: review sheet built (b2-roomgifts) + wired as RoomSheet.JOIN_REQUESTS; approve/decline via `RoomViewModel`. |
| Blacklist page (`_showRoomBlacklist`: list, unblock, chat-ban toggle) | `screens/room_screen.dart:6510` | `RoomBlacklistScreen` | `ui/room/RoomBlacklistScreen.kt` | PRESENT | Batch 2: blacklist page built (b2-roomgifts) + wired as RoomSheet.ROOM_BLACKLIST; unblock + chat-ban toggle. |
| `_reportRoom` (7 feedback types + pic upload, max 8, mandatory for Other) | `screens/room_screen.dart:6002` | `reportRoom(reason)` | `ui/room/RoomViewModel.kt:1690` | PARTIAL | Native report is reason-only and local; no types, no screenshot upload, no `reportRoom` API call. |
| Make admin (`setRoomAdmin`) | `infra/backend_api.dart:958` | `toggleAdmin` | `ui/room/RoomViewModel.kt:1257` + `ui/room/RoomAdminSheet.kt:203` | PARTIAL | Local only; never calls `setRoomAdmin` API. |
| Kick user (`removeRoomMember`) | `infra/backend_api.dart:976` | `kickUser` | `ui/room/RoomViewModel.kt:1146` | PARTIAL | Local only. |
| Mute user (mic mute) | `screens/room_screen.dart:3367` | `toggleMuteUser` | `ui/room/RoomViewModel.kt:1240` | PARTIAL | Local only. |
| Owner: delete room | — no delete UI in `room_screen.dart` (API only) — | Delete + confirm in `RoomOwnerPanel` | `ui/room/RoomOwnerPanel.kt:83` | PARTIAL | Native has the UI (local-only); Flutter has no room delete UI in this file. |
| Owner: ban user | `infra/backend_api.dart:976` (`removeRoomMember(ban: true)`) | `banUser` / `unbanUser` | `ui/room/RoomViewModel.kt:1163` / `:1176` | PARTIAL | Local only; banned user cannot re-sit (`sitDown` refuses). |
| Owner: change ID (room ID = owner ID) | — lives in Flutter Unique ID store, not room owner panel — | `changeOwnerId` | `ui/room/RoomViewModel.kt:1222` | PARTIAL | Native moves room ID with owner ID (1-digit allowed, confirm step); local only. |
| Owner: Treasury | — no treasury found in Flutter — | — removed from app — | NOT IN APP | Treasury/Dashboard/Manage live in the Owner Panel (web) only (Mr. Wrong, 2026-12-08 ~15:51 IST) — removed from the native app. In-room Room Owner Panel (ban/delete/close) stays in the app. |
| `_RoomScoreListSheet` (Score List) | `screens/room_screen.dart:15649` | `ScoreListSheet` | `ui/room/ScoreListSheet.kt` | PRESENT | Batch 2: score list built (b2-roomgifts) + wired as RoomSheet.SCORE_LIST. |
| `_RoomActivitiesSheet` (launch event / activities) | `screens/room_screen.dart:14642` | `LAUNCH_EVENT` → `RocketSheet` | `ui/room/RoomScreen.kt:316` | PARTIAL | Native routes launch event to the rocket sheet; Flutter activities-sheet content not matched. |
| `_partyModeCard` | `screens/room_screen.dart:9562` | — none found — | — | MISSING | No verified native equivalent in `RoomScreen.kt` / `RoomToolsPanel.kt` greps. |
| `_showRoomToast` | `screens/room_screen.dart:10297` | `notice()` lambdas in sheets | e.g. `ui/room/BgmPanel.kt:158` | PRESENT | Same local toast/notice pattern. |

## 4. Games in-room

| Flutter name | Flutter file:line | Native equivalent | Native file:line | Status | Gap note |
|---|---|---|---|---|---|
| H5 games overlay (75%, transparent top) | `screens/room_screen.dart:13632` (height × 0.75) | H5 games overlay (75%) | `ui/room/GamesScreen.kt` | PRESENT | Batch 2: 75% H5 overlay built (b2-roommisc) + wired as the room games overlay. |
| Game live channel (push result into game WebView) | `screens/room_screen.dart:725` | `LiveSocket` `game:<key>` channel | `data/live/LiveSocket.kt:35`, `:92` | PARTIAL | Native has the game WebSocket channel; no WebView `pushLiveEvent` (no H5 game to push to). |
| Lucky Number: create (`_showLuckyNumberSettings` → `createLuckyGame`) | `screens/room_screen.dart:10432` | `luckyPanelOpened` / `setLuckyPrice` / `setLuckyRange` | `ui/room/RoomViewModel.kt:1374` / `:1352` / `:1361` | PARTIAL | Local only; `BackendApi.createLuckyGame` (`:777`) never called. |
| Lucky Number: join (`_joinSeat` → `joinLuckyGame`) | `screens/room_screen.dart:16418` | `luckyJoin` (wallet checked before join) | `ui/room/RoomViewModel.kt:1421` | PARTIAL | Local only. |
| Lucky Number: start (`_startGame` → `startLuckyGame`) | `screens/room_screen.dart:16446` | `luckyStart` (wallet re-checked, coins cut after start) | `ui/room/RoomViewModel.kt:1482` | PARTIAL | Local only; only owner/admin starts (`isLuckyStarter`). |
| Lucky Number: draw (`_drawNumber` → `drawLuckyGame`, 120 s) | `screens/room_screen.dart:16482` | `luckyDrawNow` + `resolveLuckyDraw` (90/5/5 split) | `ui/room/RoomViewModel.kt:1521` | PARTIAL | Local only; tie re-draw present (highest strictly wins). |
| Lucky Number: cancel (`_cancelGame` → `cancelLuckyGame`) | `screens/room_screen.dart:16467` | `luckyReset` | `ui/room/RoomViewModel.kt:1581` | PARTIAL | Local reset; no `cancelLuckyGame` API call. |
| 60 s join window | `screens/room_screen.dart:16397` (clamp 60) | Join countdown + `luckyTick` | `ui/room/LuckyNumberSheet.kt:102` + `ui/room/RoomViewModel.kt:1386` | PRESENT | 1 s ticker, 60 s window. |
| 120 s draw window | `screens/room_screen.dart:16397` (clamp 120) | Draw countdown | `ui/room/LuckyNumberSheet.kt:107` | PRESENT | 1 s ticker, 120 s draw. |
| Price Free/10k/2lc/3lc/5lc + Range 1-9/10-99/100-999 | `screens/room_screen.dart:10432` | `LuckyPrices` / `LuckyRanges` | `ui/room/LuckyNumberSheet.kt:51` / `:54` | PRESENT | Exact same values. |
| Participate AUTO 10 | `screens/room_screen.dart:10432` | `luckyAutoFill` | `ui/room/RoomViewModel.kt:1468` | PRESENT | Fills seats to 10. |
| Start GRAY until 2 join, GREEN at 2+ | `screens/room_screen.dart:16750` | `canStart = joinedCount >= 2` | `ui/room/LuckyNumberSheet.kt:79` | PRESENT | — |
| 10 seats | `screens/room_screen.dart:16515` (`_onSeatTap`) | "N / 10 joined" | `ui/room/LuckyNumberSheet.kt:216` | PRESENT | — |
| Winner 90% / room owner 5% / company 5% | server-side in Flutter (`drawLuckyGame`) | `resolveLuckyDraw` | `ui/room/RoomViewModel.kt:193` | PRESENT | Same split, applied locally. |
| Lucky Pouch: create (`createRoomLuckyPouch`) | `screens/room_screen.dart:7559` | `createPouch` | `ui/room/RoomViewModel.kt:1603` + `ui/room/LuckyPouchSheet.kt:141` | PARTIAL | Local only. |
| Lucky Pouch: claim (`claimRoomLuckyPouch`) | `screens/room_screen.dart:7580` | `claimPouch` | `ui/room/RoomViewModel.kt:1623` | PARTIAL | Local only. |
| Lucky Pouch: fetch (`roomLuckyPouch`) | `screens/room_screen.dart:7447` | — none — | — | MISSING | Native pouch state starts empty/local; no fetch call. |
| Rocket launch banner (`_showRocketLaunch`: top-banner queue + H5 rocket-fly) | `screens/room_screen.dart:1507` | `launchRocket` + chat event line | `ui/room/RoomViewModel.kt:1641` + `ui/room/RocketSheet.kt:99` | PARTIAL | Launch + chat line + level-up present; no top-banner queue entry, no H5 rocket-fly overlay. |
| rocket-fly H5 (42 px, level colour, 2.5 s, 720° spin) | `screens/room_screen.dart:1518` | — none — | — | MISSING | No H5 rocket-fly in native. |
| Reward chest claim (`_claimPool` / `claimRoomRocketReward`) | `screens/rocket_room_screen.dart:194` | `claimRocketChest` + chest UI | `ui/room/RoomViewModel.kt:1659` + `ui/room/RocketSheet.kt:112` | PARTIAL | Local claim, fixed 1,000 coins; no API call, no pool amounts. |
| Rocket level progress (`calculateRocketProgress`, `_buildProgressBar`) | `utils/rocket_progress.dart:26` + `screens/rocket_room_screen.dart:727` | Level progress (level−1)/17, "Level N of 18" | `ui/room/RocketSheet.kt:47`, `:91` | PARTIAL | Local session launches only; no server totals or stage targets. |
| `RocketRoomPage` (full level page: header, ladder, rocket centre, top-3, reward cards, pool card) | `screens/rocket_room_screen.dart:34` | `RocketLevelScreen` | `ui/room/RocketLevelScreen.kt` | PRESENT | Batch 2: full rocket level page built (b2-roomgifts) + wired as RoomSheet.ROCKET_LEVEL. |
| `rocketTopRewardsForLevel` / `_rewardForRank` (VIP days + launch coins per rank) | `utils/rocket_top_rewards.dart:140` | — none — | — | MISSING | Native chest is a fixed 1,000 coins; no per-level/per-rank rewards. |
| `_showHelp` / `_showRecords` (rocket page) | `screens/rocket_room_screen.dart:239` / `:269` | — none — | — | MISSING | No help or records in native rocket sheet (only "Recent launches", last 5). |
| `_openGiftRanking` (from rocket page) | `screens/rocket_room_screen.dart:481` | `GiftRankingScreen` (separate entry) | `ui/room/GiftRankingScreen.kt:78` | PARTIAL | Ranking reachable elsewhere, not linked from the rocket sheet. |
| `GamesScreen` hub (`_openOnlineLudo`, `_openLocalLudo`, `_pickOnlinePair`, `_openLudo`) | `screens/games_screen.dart:39` / `:51` / `:61` / `:105` | `GamesScreen` (8 games) | `ui/room/GamesScreen.kt:90` | PARTIAL | Native hub lists Ludo/Girls Party/Greedy Girl/Fruit Party/Lucky Number/Lucky Pouch/Rocket/Game Rooms; online-Ludo pair-pick has no native equivalent (native Ludo is local pass-and-play). |
| Game Rooms (create/join/tap/leave/chat/voice/gifts) | `screens/game_room_screen.dart:55` / `:126` / `:443` / `:526` | `GameRoomsScreen` + `GameRoomScreen` | `ui/games/GameRoomsScreen.kt` + `ui/games/GameRoomScreen.kt` | PARTIAL | Screens exist; API client present (`BackendApi.kt:838-863`); UI-to-API wiring not line-verified here. |
| `_openLuckyGamePanel` | `screens/room_screen.dart:7643` | `LuckyNumberSheet` via `RoomSheet.LUCKY_NUMBER` | `ui/room/RoomScreen.kt:815` | PRESENT | Sheet opens from tools/games hub. |
| `_refreshLuckyGame` (2 s server poll) | `screens/room_screen.dart:7658` | `luckyTick` (1 s local ticker) | `ui/room/RoomViewModel.kt:1386` | PARTIAL | Native ticks locally; no `getLuckyGame` server poll. |

**§7 totals: 136 rows — PRESENT 47 · PARTIAL 62 · MISSING 26 · NOT IN APP 1** (Treasury row moved to NOT IN APP, 2026-12-08 — Owner Panel (web) only; see §20 in `FINAL-100-CHECK.md`.)

**Reading the totals:** 47/136 fully present; 62/136 partial — and nearly every PARTIAL is the same single cause: **the native UI exists but is local-only, with the matching `BackendApi.kt` endpoint never called** (sendGift, broadcast/stop/getRoomBgm, Lucky game create/join/start/draw/cancel, pouch create/claim, rocket reward status/claim, gift ranking, gift events, blacklist, join mode/requests, room settings save, setRoomAdmin, removeRoomMember). 26/136 are truly missing with no native equivalent at all. Notable MISSING list: gift count selector (1/7/77/177/777/7777), combo timer, gift ribbon banner, month top-gifter chip + banner, 3D GLB gifts, dragon-gift SVGA exception, room gift-events poll, BGM song search/import/remove/persist, seat-down pause, room BGM fetch/broadcast, join-request review UI, score list, rocket-fly H5 animation, per-rank rocket rewards, rocket help/records, full rocket level page, pouch fetch.

**Native extras with no Flutter counterpart in these areas (verified):** gift search + favorites in panel, 10th-category tabs (Popular/Gift Box/Exclusive/Custom), win orb popup, gold coin rain, "Large lucky packages!" banner, blue Lucky send strip, VIP-only Room tool, Chat-clear tile, Owner-panel tile.

**Caveats:** (1) "Gift queue" is claimed in AUDIT-partA §6 but no queue code exists in Flutter `room_screen.dart` — only a 600 ms dedup guard — so it is scored PARTIAL on both sides, not as a native gap. (2) Flutter owner-panel delete/ID-change UI was not found in `room_screen.dart` (only backend APIs); the ID-change flow lives in Flutter's Unique ID store screen, which was outside this audit's line-checks. (3) Game Rooms UI-to-API wiring was not line-verified — screens and API client both exist. (4) No files were changed, no git commands, no builds — read-only as instructed.

---

# Build order (after the audit — NOT started yet)

**Sequencing rule (standing):** build only after the consolidated-check PR merges (PR #43 was still OPEN at audit time — head `b28bb1df`, CI run 48030301532 in progress; follow-up agent `a409e8cd` owns it). Then one PR at a time: PR → CI green → merge immediately → APK ready → next PR. App-only + ready-only; **no live connection, no backend changes**.

**Batch 1 — wire UI to the ready-only `BackendApi` (biggest single win, no new screens):** RoomViewModel/RoomScreen (roomMembers, setSeat, seat requests/invites, setRoomAdmin, removeRoomMember, setRoomControl, roomSettings, roomMessagesState, sendRoomMessage, clearRoomChat, gift ranking/events, banners, join mode/requests, BGM broadcast/stop/get), Party/Discover (listRooms, search, followedRooms, activeBanners, familyList, createRoom, uploadImage), Message (inbox, messageThread, sendDirectMessage, mute/delete, envelopes, push-sync orchestrator `registerPushDevice`), Family/CP/Social (all family + CP + feedback calls), Wallet (coins/diamonds history, convert, role wallet, invite summary/withdraw/bind), Login/Me (Google/email/OTP/reset, profile completion, bind, weekly/welcome/ID-level claims, unique-ID purchase). Moves most of the 370 PARTIAL rows to PRESENT. New endpoints needed: voice-token mint only; chat-ban is a `banned` param on `setRoomControl`.

**Batch 2 — pure-local builds (no server needed):** Global Search screen (rooms + users, 350ms debounce, min 2 chars); `PublicProfileScreen` (follow, chat, report/block, cover, medal strip, stats, intimacy tab, room chip — unblocks Blocklist row-tap + CP partner profile); 1-to-1 `DirectCallScreen` + incoming-call dialog/poll + call-settings screen + in-app ringtone player/preview; gift count selector (1/7/77/177/777/7777) + combo timer + gift ribbon banner + month top-gifter chip/banner; BGM song search/import/remove/persist + song-count cap + queue add + give-up + seat-down pause + persistent music bar + equalizer icon; join-request review UI; room blacklist page (unblock + chat-ban toggle); Score List sheet; full Rocket level page + per-rank rewards + help/records + rocket-fly H5; Lucky pouch fetch; H5 games overlay (75%); mention autocomplete + local message cache + auto-scroll + chat message options + image send + seat reactions + room-info dialog + generic top-banner queue (gift/rocket/game/VIP kinds) + welcome-owner row + owner red-home / admin blue-person tags on seats + chat; HomeShell launch behaviours (weekly sign-in, VIP daily reward, welcome pack, invite-code prompt, 30s CP poll); banner system (owner banners, `room:`/https routing, 5s auto-slide); create-room photo picker + room-type chips + VIP seat cap; recents recording; draggable circular minimized bubble; Tasks / Trends / Wealth screens; family rules screen + rename + edit-notice + Lucky Draw Records card + monthly countdown + Charm/Wealth kinds + Top Families scope/search/dialog/help + create-family logo/cost/free-rule; CP level/intimacy/love-days UI + 150M→250M→+100M target math + CP rules; feedback screenshot + submit; Sharing screen; friends list; cover photo + bio + media tiles + 3-change limits in ProfileEdit; 5 granular notification toggles; Props (cosmetics) bag with equip; Medal gallery remaining ~13 tab groups; VIP 6 missing privileges (VIP Logo, Headframe, Display at the front, View Visitors, EXP Boost 1.1x, Chat Bubble) + name-colour/gradient + EXP bar + level tabs + identity grid; Store 3D preview + gift-a-cosmetic; global ranking tabs (Send-gifts/Charm/Game) + room ranking 3s poll/avatars/month-top banner.

**Batch 3 — DONE (PR #49, branch `batch3-numbers`, base `f50e108` — merge hote hi FINAL-100-CHECK.md §23 dekho):** Family EXP table — 50-entry `FAMILY_LEVEL_EXP` (verified 50/50 vs Flutter); family check-in (+405,000 EXP +8,100 coins), wheel (1 spin/day, 8 server segments + level factor, rank-scaled draws), 6 tasks with server rewards; `familyLevelExp`, `familyRankLadder`, `familyMemberLimit`, `familyGiftExp`, `familyGameExp`, `familyTaskRewards`, `formatFamilyCoins`, `formatCountdown`, `compact` formatters — all ported + verified. 15 rows flipped → PRESENT (11 MISSING, 4 PARTIAL). Remaining gaps in this area: `has_spun` absent, wheel segment values not listed under wheel, no win animation, rank name from server absent. Keep as-is (Mr. Wrong's orders, not bugs): big-gift threshold 200,000 (not Flutter's 500,000); Lucky banner gating (77 combo / ≥400k total); weekly sign-in values Day order 1M/700k/1M/1.2M/1M/1.4M/2M.

**Batch 4 — connect-time only (do NOT build now):** real H5 URLs (native maps `family-home`/`family-top`/games/events to `example.com` placeholders); notification-tap routing (missing in Flutter too); FCM token registration (needs the sync orchestrator + server flag).

# Batch 1 — DONE (wiring UI to the ready-only `BackendApi`, PR — 2026-12-08 ~16:33 IST, main HEAD `28c380e` se)

**Wiring contract (sabhi 5 areas me ek jaisa):** har ViewModel/Store ek optional `BackendApi?` param leta hai, default `null` = disconnected. Null ho to pehle wala local-only behavior byte-for-byte same rehta hai. Client attach ho to matching `BackendApi` method call hoti hai; null / `ok=false` / throw → last-known state kept + chhota plain-words error, kabhi raw JSON nahi. **Koi live connection nahi** — UI code me `BackendApiImpl` construct nahi hota, koi live token/socket/server call nahi; `HomeShell` aur construction sites abhi bhi default `null` pass karte hain. Connect-time par ek hi client sab jagah pass karna hoga (AppState + screens ke alag-alag optional params — Batch 4/connect step).

**Wired (126 wirings, 124 distinct methods of 221; `familyList` + `activeBanners` do areas me):**
- **Room (~31):** full `refreshRoom()` fan-out (15 endpoints: roomMembers, roomControls, roomSettings, roomMessagesState, roomGiftRanking, roomGiftEvents, activeBanners, globalBanners, roomJoinMode, roomJoinRequests, getRoomBgm, roomBlacklist, getLuckyGame, roomLuckyPouch, roomRocketRewardStatus) + setSeat, sendRoomMessage, clearRoomChat, removeRoomMember, unblockRoomMember, setRoomAdmin, setRoomControl (seat_mute/seat_lock/seat_invite/seat_invite_respond/chat_ban/vip_only/public_screen), resolveRoomSeatRequest, requestRoomSeat, resolveJoinRequest, setRoomJoinMode, saveRoomSettings, broadcast/stop/getRoomBgm, Lucky create/join/start/draw/cancel, pouch create/claim, rocket claim/status. Local-first phir server; server 409/lock optimistic sit-down revert karta hai.
- **Party/Discover (8):** listRooms, followedRooms, activeBanners, familyList, search, createRoom, uploadImage, setRoomAvatar. Null client → purana local path byte-for-byte (600ms simulated load, placeholders).
- **Message (21):** inbox, messageThread, officialMessages, inboxRedEnvelopes, sendDirectMessage, sendGift, sendInboxRedEnvelope, claimInboxRedEnvelope, mute/unmuteMessageUser, deleteConversation, incomingDirectCall + call pass-throughs (start/respond/status/end, callMuteSettings, setCallMuteSettings, mute/unmuteCallUser), registerPushDevice, setMessagePushEnabled. Push dedup: token ek hi baar register hota hai (in-memory + persisted `userId|token` row).
- **Family/CP/Feedback (36):** familyState/List/Detail/Tasks/Vault/Trends/WalletTransfers, createFamily, requestFamilyJoin, resolveFamilyJoin, setFamilyRole, removeFamilyMember, leaveFamily, sendFamilyCoins, familyCheckIn, familyLuckyWheelSpin, familyTaskProgress, createFamilyTrendPost, likeFamilyTrendPost, updateFamilyNotice, updateFamilyNameTag, familyMonthlyRanking, familyWeekly, familyLuckyDrawRecords; cpState/Request/Respond/DisconnectRequest/DisconnectRespond/Heartbeat/SetRing/Memories/AddCpMemory/Ranking; submitFeedback, feedbackHistory.
- **Wallet/Login/Me (30):** wallet, saveUserProfile, setUserLanguage, bindGoogleIdentity, startGoogleSession, startEmailSession, startEmailOtp, verifyEmailOtp, completeEmailPassword, coinsHistory, userProfile, diamondsHistory, convertDiamonds, roleWalletDetail, setRoleWalletCredential, roleWalletCoinTransfer, weeklySignInStatus, claimWeeklySignIn, vipStatus, vipDailyRewardStatus, claimVipDailyReward, idLevelStatus, claimIdLevelReward, uniqueIdCatalog, purchaseUniqueId, inviteSummary, bindInvitationCode, withdrawInviteDollars, profileVisitorsSummary, socialStats. **No billing call** — Recharge "Coming Soon" hi rehta hai.

**Tests: 199 naye `@Test` (grep se verify: Room 50, Party 20, Discover 6, Message 27, Family 24, CP 17, Feedback 7, Wallet 21, Login 10, Me 17). Repo total ab 737 `@Test` (Batch 1 se pehle ~526+).** Har test (a) null client → local unchanged, (b) fake client → sahi method + exact args, (c) null/not-ok/throw → last-known state kept, prove karta hai.

**NOT wired (chhupaya nahi):** voice-token mint endpoint add nahi hua — koi call site nahi hai (voice join poora unwired hai; voice/connect batch ka kaam). `sendGift` wire nahi hua — per-recipient money call, connect-time idempotency review chahiye. `joinRoom`/`leaveRoom`/`deleteRoom`/`setRoomAvatar`(room)/`roomFollowStatus`/`roomKickStatus`/`reportRoom` — in files me owning call site nahi hai. Reset-password complete ka endpoint Flutter me bhi nahi hai. Welcome-pack claim ka endpoint nahi hai (vipStatus se derive hota hai). CP request send — picker me display names hain, server ko mutual-follow user id chahiye. Top Families server list ka UI nahi hai (TopFamiliesScreen is batch ke files me nahi tha). FamilyScreen join/leave abhi bhi sync hain (file allowed list me nahi thi).

**Tech debt (agle batch me):** do `FakeBackendApi` copies hain — `data/api/FakeBackendApi.kt` (Room/Message/Family/CP tests use karte hain) aur `ui/wallet/FakeBackendApi.kt` (Wallet/Login/Me tests) — alag packages, koi clash nahi, lekin duplicate hain; consolidate karna hai.

**Row-level status flips is PR me NAHI kiye:** audit rows PARTIAL se PRESENT tabhi flip hongi jab CI green ho aur per-row mapping verify ho (ek method kai rows cover karta hai; kuch rows ko Batch 2 UI bhi chahiye). Is section me wired methods + counts likhe hain; row-level re-tally CI green ke baad verification pass me hogi.


# Batch 2 — DONE (pure-local builds + integration wiring, branch `batch2-local`, 2026-12-08 ~18:30 IST)

**Kya hua:** 4 Batch 2 workers (b2-search, b2-calls, b2-roomgifts, b2-roommisc) ne pure-local builds banaye (apni branches, apne files); coordinator ne sabko `batch2-local` branch par merge karke app me wire kiya (entry points, ViewModel/Store wiring, gift-count fix). **60 rows flipped MISSING/PARTIAL → PRESENT** (per-row mapping ke saath, isi file me — git diff me exactly 60 added `PRESENT` lines). Totals ab: **886 rows — PRESENT 284 (32.0%) · PARTIAL 359 (40.5%) · MISSING 242 (27.3%) · NOT IN APP 1** (regex recount; header dekho).

**Flips by area (row-level, isi file me verify karo):**
- **§1 (+8):** Discover search-icon button → `GlobalSearchScreen`; `GlobalSearchScreen` (scaffold + autofocus); 350ms debounce, min 2 chars; `_runSearch` via `PartyViewModel.searchGlobal` (server `search` when connected, local filter when disconnected); rooms results; users results; `_openRoom`; `_openUser` → `PublicProfileHost`.
- **§2 (+1):** `_showGiftRibbon` (VIP gift ribbon ab shared top slot me hai; Lucky-win banner pehle se tha).
- **§3 (+16):** incoming-call poll (Batch 1) + `IncomingCallHost` dialog; Accept/Refuse + 45s auto-refuse; `respondDirectCall` + push `DirectCallScreen` on accept; ringtone in dialog; `_startCall` (chat header call button); `DirectCallScreen`; mic/speaker toggles; `_endCall`; `_closeSoon` (700ms); `CallAudioBackend` (Media3 ExoPlayer) + `CallRingtonePlayer`; `CallSettingsScreen._load`; mute-all; ringtone pick + preview; muted-users list + Unmute. **Nahi flip hue (honest):** 2s `directCallStatus` poll (rows 44–45) — `CallStore.onServerState` hook hai par koi consumer 2s par poll nahi karta; Batch 4/connect-time ka kaam hai. Per-peer call-mute popup (row 36) bhi nahi.
- **§4 (+5):** `GiftRibbonTier`/styles + `GiftRibbonBanner`; `RankingScreen` tabs (Room/Send/Charm/Game — `GlobalRankingsScreen`); `_monthTopBanner`; `RocketRoomPage` full page (`RocketLevelScreen`).
- **§5 (+10):** Lucky Draw Records card + screen; `FamilyRulesScreen` + `familyRulesSections` (11 verbatim — Flutter me 11 hain, audit ka '12' galat tha); monthly Charm/Wealth kinds + countdown; rename cooldown hint + rename dialog + `updateFamilyNameTag` call site; CP level/intimacy/love-days display + target math (`CpLevelScreen`).
- **§6 (+7):** `TrendsScreen`, `WealthLevelScreen` (×2 rows), `TaskScreen`, `PublicProfileScreen` (whole), ringtone pick, `FeedbackScreen` (screenshot + device info + server submit).
- **§7 (+13):** gift count selector (1/7/77/177/777/7777); ribbon banner (×2 rows); month top-gifter chip + `monthTopGifterInRoom`; BGM song search/import/remove; join-request review; blacklist page; Score List; H5 games overlay (75%); `RocketRoomPage` full level page.

**Integration fixes (coordinator, `batch2-local`):** gift count — `sendGiftToRecipients(..., count)` ek baar charge karta hai (pehle 77-cap loop tha); `PublicProfileHost` (server fetch when connected, local row data otherwise); `PartyViewModel.searchGlobal` (rooms + users, server/local); `FamilyStore.renameFamily` (server when connected, local otherwise); `FamilyRecordsScreen` (server rows when connected); `monthlyRowsFor` + `globalRankingRows` pure helpers; `CallSettingsStore` hoisted (remember() conditional branch me nahi). **Naye tests:** `Batch2IntegrationTest` (5 tests: searchGlobal local/server, toRoomSummary round-trip, monthly rows, ranking rows).

**Nahi hua (Batch 4 ke liye):** 2s call-status poll + voice-token mint + sendGift idempotency + join/leave/deleteRoom/follow/kick-status/report call sites + reset-password + welcome-pack + CP request send + Top Families UI + FamilyScreen join/leave (Batch 4, connect-time only). Phone verification abhi bhi pending.

## Caveats

- Line numbers are as grepped in the working trees at audit time (2026-12-08 ~15:00–15:20 IST). Flutter local snapshot may be stale vs GitHub live state — re-verify line numbers before building a row.
- Counts reconcile (recount, Batch 2): 284 + 359 + 242 + 1 NOT IN APP (Treasury, §20 in `FINAL-100-CHECK.md`) = 886 rows (regex recount; audit-time recorded 889 — 3-row method gap, header dekho). Per-area totals were counted independently by each child agent from its own table; the coordinator's recount (see header "Totals correction") found +11 rows vs the children's summed subtotals — the header table is authoritative.
- "MISSING on both sides" rows (e.g. §2 row 49 chat seen/delivered, §3 row 76 notification-tap routing) are parity gaps, not native-only gaps.
- Native extras (not counted as Flutter functions): gift search/favorites, Discover chips + search history, win orb, gold coin rain, "Large lucky packages!" banner, blue Lucky send strip, VIP-only Room tool, Chat-clear tile, Owner-panel tile, Family Vault screen, Manager promotion, CP memory delete, weekly claim persistence, new-message picker, Seen ticks (local simulation), notification mark-read.

# §19 — Regression rule (Mr. Wrong, 2026-12-08 ~15:10 IST) — "Ek cheez ko thik kar ke dusra kuch kharab mat kiya kar"

**Rule (FINAL, saved in `~/AGENTS.md` line 32, verified on disk):** ek cheez fix karte hue dusri cheez kharab mat karo. Har fix ke baad check karo ki pehle se kaam kar rahi cheezein abhi bhi kaam kar rahi hain. **Regression nahi hona chahiye** — fix ek jagah, break dusri jagah, ye nahi chalega. Sirf wahi functions/lines edit karo jo chahiye — extra files ya functions mat chhedo ("Dubara saare code mat likha kar" — sirf targeted edit). Har PR ke baad **full test suite GitHub CI par chalega** — isse regression pakda jayega. Jab test fail ho to fix karke **FULL suite starting se dobara** chalao.

**Ye rule is audit ke har missing/partial fix par lagta hai.** Neeche har fix-group ke saath likha hai: us fix se **kya kya chhooega** (touch surface) aur **regression kaise check hoga**. Build agent ko har PR se pehle `git diff --stat` se prove karna hai ki sirf intended files change hui hain — extra file dikhe to PR mat banao, pehle wapas lo.

## Fix group → Touches → Regression check

| Fix group (audit §) | Touches (files / functions) | Regression check (har PR par) |
|---|---|---|
| Batch 1 — Room wiring (§2 seats/chat/voice/lifecycle + §7 gifts/BGM/tools/games): `BackendApi` calls into `RoomViewModel` | `ui/room/RoomViewModel.kt`, `RoomScreen.kt` only + call sites; `BackendApi.kt` UNCHANGED (client ready hai) | Full CI suite green; phir haath se: seat sizes 57/48/40, 8–42 stepper, local seat join, chat send/clear (owner/admin gate), mic toggle, kick/ban/admin/lock, gift 2.0x sizes, combo, Lucky banner (77 combo / ≥400k), BGM play/pause/volume/repeat, Lucky Number 60s/120s — sab pehle jaise chalna chahiye. Existing tests: `GiftComboFastTest`, `GiftEffectOverlayTest`, `ServerErrorMapTest`, `GhostRoomGuardTest` must pass. |
| Batch 1 — Party/Discover wiring (§1): listRooms/search/followedRooms/activeBanners/familyList/createRoom/uploadImage | `ui/party/PartyViewModel.kt`, `PartyScreen.kt`, `ui/discover/DiscoverScreen.kt`, `ui/home/HomeShell.kt` (refresh paths only) | Full CI suite; Mine/Party/Events tabs, My room 190px card, Recents 120px + Clear, followings, banner carousel + dots, Popular/New chips, room open, notification bell/sheet — placeholder data se server data par jaane par bhi layout/taps same rehne chahiye. |
| Batch 1 — Message/DM/Calls wiring (§3): inbox/thread/send/mute/delete/envelopes + push-sync orchestrator | `ui/message/MessageData.kt` (`MessageStore`), `MessageScreen.kt`, `MainActivity.kt` (token), NEW `MessagePushService`-jaisi sync file; `VybeDMessagingService.kt` UNCHANGED (byte-identical hai) | Full CI suite; DM send, envelope create/claim, gift picker, mute/delete sheet, Official feed, notification panel rows + mark-read — sab local behaviour same; push: token ek hi baar register ho (dedup), dobara register nahi. |
| Batch 1 — Family/CP/Social wiring (§5): family + CP + feedback calls | `ui/family/FamilyData.kt` (`FamilyStore`), `FamilyDetailScreen.kt`, `FamilyManageScreens.kt`, `ui/me/CpScreen.kt`, `CpStore.kt`, `FeedbackScreen.kt` | Full CI suite; roles Owner>Manager>Admin>Member + caps table, family create/join/check-in/wheel/vault/weekly, CP request/respond/heartbeat/memories, feedback form — local flows same; sirf data source badle (local → server). |
| Batch 1 — Wallet/Login/Me wiring (§6): wallet, login, weekly, ID-level, invite | `ui/wallet/*`, `ui/login/LoginViewModel.kt`, `ui/me/*Screen.kt`, `data/state/AppState.kt` (profile/refresh only) | Full CI suite; PIN exactly 4 digits + 5 fails → 15-min lock, merchant credential 6–32, diamond exchange 100=60 (multiples of 5), OTP 6-digit, invite 7-digit, Recharge "Coming Soon" (koi purchase call nahi aana chahiye — money rule). |
| Batch 2 — naye screens, pure-local (§1 global search, §3 DirectCallScreen + call settings + ringtone player, §6 PublicProfileScreen, §5 Trends/Wealth/Task screens, §7 score list + rocket level page + join-request review + blacklist page) | NEW files only + **ek** navigation entry point per screen (tab/row/tile); existing screens ke andar targeted insert, poora rewrite nahi | Full CI suite; NavGuard: ek tap = ek hi page (10 baar tap par bhi 1); jis screen se entry aayi wo screen pehle jaise khulti hai; padosi screens ke tests pass. Har naye pure function ke liye naya unit test (jaise `ServerErrorMapTest` pattern). |
| Batch 2 — room ke andar ke builds (§2 mention autocomplete, message cache, auto-scroll, image send, seat reactions, room-info dialog, generic top-banner queue, owner/admin tags; §7 gift count selector, combo timer, ribbon banner, month top-gifter chip, BGM search/import/remove, score list) | `ui/room/RoomScreen.kt`, `RoomViewModel.kt`, `GiftPanel.kt`, `BgmPanel.kt`, `LuckyGiftDisplay.kt` — sirf jude hue composable/function | Full CI suite; gift send flow (1 copy → count selector), combo button, Lucky banner animation (right → 2s hold → left), BGM panel controls, room header (DP/name/online) — inme se kuch bhi pehle se kaam kar raha tha to abhi bhi kaam kare. |
| Batch 3 — numbers fixes (§5 family EXP table, check-in/wheel/tasks; §6 medal tiers; §4 VIP privileges) | `ui/family/FamilyData.kt` (`expForNextLevel`, tasks, wheel), `ModelsFamily.kt`, `ui/me/VipData.kt`, `MedalScreen.kt` — constants + pure functions only | Full CI suite; **dhyaan:** purane tests jo galat values assert karte hain (jaise `level*1000`) wo jaan-bujh kar update honge — update se pehle `grep` se saare callers list karo, koi caller chhupa hua nahi rehna chahiye. Family level-up, weekly tiers (148.5M/315M/765M), eligibility 7,200,000 — inke values Flutter se milne chahiye. |
| Batch 4 — connect-time only (§1/§5 H5 real URLs, §3 notification-tap routing) | `ui/h5/H5Screen.kt`, `MainActivity.kt`, `VybeDApp.kt` | Full CI suite; H5 pages abhi bhi khulte hain (bas URL badla), notification sheet + bell badge same, tap → sahi tab/chat (Flutter me bhi missing tha — parity gap, isliye pehle se kaam kar raha behaviour break nahi hona chahiye). |
| Cross-cutting — shared files (koi bhi fix jo inhe chhooega) | `RoomViewModel.kt`, `HomeShell.kt`, `AppState.kt`, `GiftCatalog.kt`, `GiftEffectOverlay.kt` | Edit se PEHLE `grep` se saare callers/usages list karo; sirf zaroori lines badlo; padosi functions (jo same file me hain par fix se unrelated) ke tests dobara dekho; `git diff --stat` me sirf intended files hone chahiye. |

**Regression-check checklist (har PR, build agent ke liye):** (1) `git diff --stat` — sirf intended files. (2) GitHub CI full suite green (PR CI + main CI) — koi bhi test fail ho to fix karke FULL suite starting se dobara, sirf failing file dobara nahi. (3) Upar wali table ki us batch ki "Regression check" wali cheezein — code se verify karo, andaze se nahi. (4) APK-PEHLE rule — merge ke baad us merge ka APK ready hone do, tabhi agla PR/merge. (5) Koi bhi fix dusri cheez tode to us PR ko merge mat karo — pehle tod-phod wapas lo, phir dobara.
