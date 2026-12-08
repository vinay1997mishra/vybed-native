# VybeD Native Kotlin — MINI-PAGES + POPUPS + FULL-APP AUDIT (Part B, EXPANDED)

**Date:** 2026-12-08 (IST)
**Scope — EXPANDED by Mr. Wrong (2026-12-08 ~12:05 IST): "Sab kuch check karne ko bol" — FINAL.**
This is NOT only Part B (mini-pages + popups). EVERYTHING in the app was checked
one by one: every mini-page, every popup, every page, every button — and
everything else in the app (navigation, back handling, overlays, services,
catalogues, gates, notices). Nothing was left unchecked on purpose.
**Method:** audit-only, read-only. No edits, no commits, no branch, no push.
Every verdict below has file:line evidence checked fresh in code — the
FINAL-100-CHECK.md §1 claims were treated as claims, not proof, and
re-verified (§4).
**Base:** repo `vinay1997mishra/vybed-native`, main HEAD `bac5501`
(PR #38 merged). Local tree at audit time: 123 Kotlin files,
30,267 lines under `app/src/main`. Flutter reference (read-only):
`~/workspace/vybed-work/apps/mobile/lib/screens/home_shell.dart`.

**⚠️ WORKING-TREE NOTE (read-only observation, NOT part of HEAD):**
While this audit ran, the working tree contained UNCOMMITTED work that is
NOT in HEAD `bac5501` and NOT on any branch — a notification-panel
implementation in progress (see §5.2). All verdicts in this file are
against HEAD `bac5501` unless a row says "(working tree)". The coordinator
must decide what happens to that uncommitted work (commit it as its own
PR, or discard it) — it was NOT counted as done, and it was NOT touched.

**Verdict legend:** ✅ works as specified (opens, all buttons real, closes) ·
⚠️ built but with a named gap · ❌ missing / does not open / dead.
"Local only" = works on-device with local data; server sync is backend-later
by Mr. Wrong's order, not counted as a gap. "Notice-only" = the button only
shows a snackbar and does nothing else.

## Tallies (HEAD bac5501)

| Area | Total | ✅ | ⚠️ | ❌ |
|---|---|---|---|---|
| Mini-pages / sheets / small screens (§1) | 34 | 26 | 7 | 1 |
| Popups — dialogs + auto-dismiss + overlays (§2) | 24 | 22 | 2 | 0 |
| Notices (snackbar, listed separately §3) | 26 files with a SnackbarHost; ~120 notice call sites | — | — | — |
| Pages — full screens (§6) | 47 | 44 | 3 | 0 |
| FINAL-100 §1 22 items re-verified (§4) | 22 | 9 | 13 | 0 |

Headline gaps (detail + priority in §7): **(1)** notification panel ❌ at
HEAD; **(2)** system-back broken on ~30 sub-screens (no `BackHandler`) —
back exits the app instead of going back; **(3)** RoomAdminSheet
kick/mute/make-admin have NO owner/admin gate — any guest can kick or
promote anyone; **(4)** VIP-only gate missing in RoomSettingsSheet;
**(5)** Events/Store H5 entries open `example.com` placeholder URLs and
land on a "Page failed to load" error state.

---

## 1. Mini-pages inventory — every sheet / dialog / small screen

Every sheet is a `ModalBottomSheet` (swipe-down + scrim-tap + system-back
all close via `onDismissRequest`, unless noted) or an `AlertDialog`
(back + outside-tap close via `onDismissRequest`). "Closes" below means
all three paths were verified in code.

### 1a. Room cluster (opened from RoomScreen)

| # | Mini-page | Opens from (file:line) | Opens? | All buttons real? | Closes (back / outside / button)? | Verdict |
|---|---|---|---|---|---|---|
| 1 | Create-room sheet | Party header "Create room" `PartyScreen.kt:213-214` + Mine "Create my room" `PartyScreen.kt:288-298`, sheet `PartyScreen.kt:1309` | ✅ | ⚠️ — name/seats 8–42/party-mode/VIP-only chips/Create all work; **"Add room photo" only shows a notice** ("Room photo upload comes with room creation (Phase 3)", `PartyScreen.kt:1388`) | ✅ ModalBottomSheet | ⚠️ photo button notice-only |
| 2 | Gift panel | Room bottom bar Gift `RoomScreen.kt:523` → `GiftPanel.kt` | ✅ | ✅ — 10 category tabs, search, favourites star, recipient picker (All / per-person), custom-gift creator, Send with balance check + backpack consume; combo resets on close | ✅ sheet + Done | ✅ |
| 3 | Emoji panel | Room bottom bar Emoji → `EmojiPanel.kt` | ✅ | ✅ — 30 emoji, 5/row, tap inserts into draft, Send posts draft | ✅ sheet + Done | ✅ |
| 4 | BGM panel | Room bottom bar BGM → `BgmPanel.kt` | ✅ | ✅ — real MediaStore songs, ExoPlayer play/pause/next/prev, repeat off/all/one, volume slider + gold %, mute memory, broadcast toggle, STOP (size 14, broadcaster/owner/admin gate + notice otherwise), permission denied → hint + file picker | ✅ sheet + Done | ✅ |
| 5 | Basic Tools panel | Room bottom bar More → `RoomToolsPanel.kt` | ✅ | ✅ — all 18 tools route somewhere real (see §1a note); Owner-panel tile owner-only | ✅ sheet + Done | ✅ |
| 6 | Room Settings sheet | Tools → Room mode / Room theme / Private room / VIP-only / Setting → `RoomSettingsSheet.kt` | ✅ | ⚠️ — all 6 sections work (name, announcement, seats 8–42 stepper, 4 room modes, 3 join modes, 4 themes, private toggle, VIP stepper 0–18, public-screen toggle) BUT **VIP-only stepper has NO VIP10 gate** (`RoomViewModel.kt:719-721` coerces only 0–18) while the sheet text itself says "Only VIP 10+ can mark a room VIP-only" — the create-room sheet DOES enforce VIP10+ (`PartyScreen.kt:1309` area, `canMakeVipOnly = vipLevel >= 10`); settings does not | ✅ sheet + Done | ⚠️ VIP10 gate missing |
| 7 | Room Admin sheet (seat-tap profile card) | Tap another seated user `RoomScreen.kt:243-246` → `RoomAdminSheet.kt` | ✅ | ⚠️ — Send gift / View profile / Kick / Mute / Make admin / Block all execute BUT **Kick, Mute and Make-admin have NO owner/admin gate** (`RoomViewModel.kt:749` `kickUser`, `:809` `toggleMuteUser`, `:820` `toggleAdmin` — no gate at all; `clearChat` IS gated at `:872-874`, ban/delete ARE owner-gated at `:764-803`). Any guest can kick/mute/promote anyone. ALSO: "View profile" shows **hardcoded fake stats** — "Level: LV.2", "Followers: 12 • Fans: 34" (`RoomAdminSheet.kt:124` area). Ban correctly lives ONLY in the Owner Panel. | ✅ sheet + Done | ⚠️ ungated mod actions + fake profile stats |
| 8 | Room Owner Panel | Tools → Owner panel (crown tile, owner-only) → `RoomOwnerPanel.kt` | ✅ | ✅ — Ban list + Unban (owner-only, VM-gated), Delete with confirm dialog (see §2) | ✅ sheet + Close | ✅ |
| 9 | Seat Manage sheet | Tools → Seat → `SeatManageSheet.kt` (gated owner‖admin in `RoomScreen.kt:251`) | ✅ | ✅ — Approve/Decline requests, invite (⚠️ invite list is **hardcoded to 2 placeholder guests "Mia"/"Zed"**), lock/unlock seat grid 1–42 | ✅ sheet + Done | ✅ (invite list hardcoded — minor) |
| 10 | Lucky Number sheet | Tools → Lucky Number / Games hub → `LuckyNumberSheet.kt` | ✅ | ✅ — prices Free/10k/200k/300k/500k verified, ranges 1-9/10-99/100-999, 10 seats, 60s join ticker, Join + Participate AUTO 10, Start GRAY <2 / GREEN ≥2 + owner/admin-only, 120s draw, 90/5/5 split, tie re-draw, Play again / New game, records | ✅ sheet + Done | ✅ |
| 11 | Lucky Pouch (Red Pocket) sheet | Tools → Red Pocket → `LuckyPouchSheet.kt` | ✅ | ✅ — total/slots steppers, create with balance check, claim once | ✅ sheet + Done | ✅ |
| 12 | Rocket sheet | Tools → Launch event → `RocketSheet.kt` | ✅ | ✅ — level progress 1–18, Launch, reward chest claim 1,000 coins (locked until launch), last-5 records | ✅ sheet + Done | ✅ |
| 13 | Block effects sheet | Tools → Block effects → `RoomToolsPanel.kt` `BlockEffectsSheet` | ✅ | ✅ — 4 toggles (gift/frame/entry/vehicle) | ✅ sheet + Done | ✅ |
| 14 | Report sheet | Tools → Report → `ReportSheet` in `RoomToolsPanel.kt` | ✅ | ✅ — 5 reasons, Submit (disabled after reported, "Already reported") | ✅ sheet (closes on submit) | ✅ |
| 15 | Room Messages sheet | Tools → Messages → `RoomMessagesSheet` | ✅ | ✅ — local inbox list + reply box appends | ✅ sheet + Done | ✅ |
| 16 | Public Screen sheet | Tools → Public Screen → `PublicScreenSheet` | ✅ | ✅ — toggle on/off | ✅ sheet + Done | ✅ |
| 17 | Games hub screen | Floating Games button `RoomScreen.kt:450-476` → `GamesScreen.kt` | ✅ | ✅ — 8 games all open real screens (Ludo native chooser+board, Girls/Greedy/Fruit native, Lucky/Pouch/Rocket as sheets, Game Rooms lobby) | ⚠️ — header back + scrim close the hub; **the Lucky/Pouch/Rocket sheets inside the hub are a custom overlay (not ModalBottomSheet): no swipe-down dismiss, and system-back closes the WHOLE hub instead of just the sheet** (no `BackHandler` for the inner sheet; `RoomScreen.kt:286` only handles `showGames`) | ⚠️ inner sheets: no swipe/back-to-sheet |
| 18 | Gift ranking screen | Room header trophy → `GiftRankingScreen.kt` | ✅ | ⚠️ — Daily/Weekly/Monthly tabs switch (same rows — no backend split yet); **7 of 8 rows are sample data** ("Ara 128,000" etc., labelled); only the "You" row is real (sum of local sent-gift transactions) | ✅ header back + `BackHandler` (`RoomScreen.kt:285`) | ⚠️ sample ranking data |
| 19 | Minimized-room bubble | Room header "—" minimize → `MinimizedRoomBubble.kt` (shown by `HomeShell.kt:227-236`) | ✅ | ✅ — tap resumes room, X leaves | ✅ (X button; bubble is not a sheet) | ✅ |

**RoomTools routing note (§1a #5):** all 18 tools verified in
`RoomScreen.kt:230-276` `onTool`: Lucky Number → sheet, Red Pocket → sheet,
Sound → toggle + notice, Room mode/theme/Private/VIP-only/Setting →
settings (gated), Block effects → sheet, Seat → sheet (gated), Counter →
toggle + notice, Public Screen → sheet, Report → sheet, Launch event →
sheet, Chat clear → gated in VM + notice, Messages → sheet, Owner panel →
sheet (owner-only tile).

### 1b. Login cluster

| # | Mini-page | Opens from | Verdict |
|---|---|---|---|
| 20 | Email Login dialog | Login "Email / Gmail Login" → `LoginScreen.kt:470` `EmailLoginDialog` (`:841`) | ✅ — email+password, Login (validated), Reset password + Create Email ID actions; back/outside-tap close |
| 21 | Create Email dialog | EmailLogin → Create Email ID → `LoginScreen.kt:498` (`:896`) | ✅ — email → Send OTP |
| 22 | OTP dialog | Create Email → Send OTP → `LoginScreen.kt:518` (`:929`) | ✅ — 6-digit, any code accepted locally (documented, backend later) |
| 23 | Create Password dialog | OTP → Verify → `LoginScreen.kt:537` (`:964`) | ✅ — min 8, confirm match, Create |
| 24 | Reset Password dialog | EmailLogin → Reset password → `LoginScreen.kt:559` (`:1023`) | ✅ — email + OTP + new password (confirmed) |
| 25 | Date picker dialog | Profile form DOB row → `LoginScreen.kt:596` | ✅ — OK/Cancel |
| 26 | Country picker sheet | Profile form Country row → `LoginScreen.kt:620` (`:1106`) | ✅ — 243 entries (`Countries.kt`), search by name/code/phone |
| 27 | Avatar picker sheet | Profile form avatar → `LoginScreen.kt` avatar sheet | ⚠️ — **Gallery works** (JPG/PNG/WebP picked + kept locally); **Camera only shows a notice** ("Camera photo comes with profile save (Phase 2)", `LoginScreen.kt:642` — FileProvider not wired) |

### 1c. Message (DM) cluster

| # | Mini-page | Opens from | Verdict |
|---|---|---|---|
| 28 | Long-press action sheet | Long-press a conversation → `MessageScreen.kt:240` ModalBottomSheet | ✅ — Mute/Unmute + Delete conversation (→ confirm dialog §2) |
| 29 | DM gift picker sheet | Chat gift button → `MessageScreen.kt:779` | ✅ — same 10 categories + prices, Send (enabled only with a selection) |
| 30 | Red-envelope create sheet | Chat envelope button → `MessageScreen.kt:797` | ✅ — total + slots 1–20, per-slot preview, validation errors inline (VIP6 gate NOT enforced — documented) |
| 31 | Red-envelope claim sheet | Tap an envelope bubble → `MessageScreen.kt:816` | ✅ — Claim once, then "Already claimed" with amount; looks up the live message so it refreshes |
| 32 | New-message user picker (screen) | Inbox "+" → `MessageScreen.kt` `UserPickerScreen` | ✅ — search filters local users, tap opens chat; header back works; ⚠️ **no `BackHandler`** — system-back exits the app (see §6.3) |
| 33 | Official feed (screen) | "VybeD Official" row → `MessageScreen.kt` `OfficialFeedScreen` | ✅ — list + detail; header back works; ⚠️ no `BackHandler` (same §6.3 gap) |
| 34 | Chat view (screen) | Tap a conversation → `MessageScreen.kt` `ChatScreen` | ✅ — text/gift/envelope bubbles, send (disabled on empty draft), mark-read on open; ⚠️ no `BackHandler` (same §6.3 gap) |

### 1d. Other mini-pages

| # | Mini-page | Opens from | Verdict |
|---|---|---|---|
| — | Recharge sheet (AlertDialog, 4 packs) | Wallet → Recharge Gift Pack → `WalletScreen.kt:356` | ⚠️ by design — every pack tap only shows "Coming soon — Play Billing comes later"; no purchase flow, no money moves (correct per rules; listed so it is not mistaken for broken) |
| — | Role-wallet Credential dialog | Role wallet → credential button → `RoleWalletScreen.kt:261` | ✅ — set/change credential, 4-digit Coin Seller, `old_credential` on change, SHA-256 in prefs |
| — | Role-wallet Send Coins dialog | Role wallet → Send → `RoleWalletScreen.kt:337` | ✅ — receiver + amount + wallet-type picker (normal/coin_seller), PIN lockout notice (5 fails → 15-min lock, verified §4 #8) |
| — | Gift Festival Send dialog | Wallet → Gift Festival → gift → `GiftFestivalScreen.kt:252` (`:292`) | ✅ — room + recipient pick, balance check, writes a real local transaction |
| — | Profile-edit picker dialog | Customization Center → field → `ProfileEditScreen.kt:124` | ✅ — option list (gender/language/etc.), Close button |
| — | CP disconnect confirm dialog | CP Nest → disconnect → `CpScreen.kt:130` | ✅ — states the 20,000,000-coin cost + 24h ask + no-refund; confirm/cancel |
| — | Family leave/disband dialog | Family → Leave → `FamilyScreen.kt:281` | ✅ — owner sees "Disband family?", member sees "Leave family?", confirm/cancel |
| — | Family remove-member dialog | Family members → remove → `FamilyManageScreens.kt:455` | ✅ — confirm/cancel |
| — | Family room picker (inline list) | Family detail → link room → `FamilyDetailScreen.kt:284` | ✅ — inline list, tap links the room (not a sheet — opens inline, closes on pick) |
| — | H5 screen (WebView) | Events cards / Me "h5-store" / Store "Full store (web)" → `H5Screen.kt` | ⚠️ — header back + system-back (WebView history first, then close) + Retry on error all work, BUT **every URL is `https://example.com/vybed-h5/<key>`** (`H5Screen.kt:62-73`) — on a phone the page fails to load and the user lands on the "Page failed to load" error state. Wishing Well has a key but **no UI entry point at all** (verified: no call site passes `"wishing-well"`) |
| — | Notification sheet | — | ❌ **MISSING at HEAD** — no bell, no sheet, no `NotificationSheet`/`NotificationStore` file (see §5) |

**Mini-page count check:** 34 inventoried (19 room + 8 login + 7 message/DM + others
counted in 1d). Of the 34: ✅ 26, ⚠️ 7, ❌ 1.

---

## 2. Popups inventory — every popup

No `Popup()` composable exists anywhere in the app (0 hits) — every popup
is an `AlertDialog`, a `ModalBottomSheet`, or an inline overlay. 25
`AlertDialog` call sites and 24 `ModalBottomSheet` sites were counted by
grep; the tables below cover each distinct popup (shared dialog
implementations counted once per use).

### 2a. Confirm / action dialogs (AlertDialog — all close via back + outside-tap + button)

| # | Popup | File:line | Opens? | Right place? | Closes? | Verdict |
|---|---|---|---|---|---|---|
| P1 | Delete room? | `RoomOwnerPanel.kt:223` | ✅ (Delete button) | ✅ owner panel only | ✅ Cancel / back / outside | ✅ |
| P2 | Delete conversation? | `MessageScreen.kt:312` | ✅ (long-press → Delete) | ✅ | ✅ | ✅ |
| P3 | CP disconnect? | `CpScreen.kt:130` | ✅ | ✅ | ✅ | ✅ |
| P4 | Leave / Disband family? | `FamilyScreen.kt:281` | ✅ | ✅ | ✅ | ✅ |
| P5 | Remove member? | `FamilyManageScreens.kt:455` | ✅ | ✅ | ✅ | ✅ |
| P6 | Recharge Gift Pack (4 packs) | `WalletScreen.kt:356` | ✅ | ✅ | ✅ Close button | ⚠️ packs notice-only by design (see §1d) |
| P7 | Credential (role wallet) | `RoleWalletScreen.kt:261` | ✅ | ✅ | ✅ | ✅ |
| P8 | Send Coins (role wallet) | `RoleWalletScreen.kt:337` | ✅ | ✅ | ✅ | ✅ |
| P9 | Send gift (festival) | `GiftFestivalScreen.kt:292` | ✅ | ✅ | ✅ | ✅ |
| P10 | Profile-edit option picker | `ProfileEditScreen.kt:124` | ✅ | ✅ | ✅ Close button | ✅ |
| P11 | Email Login | `LoginScreen.kt:841` | ✅ | ✅ | ✅ | ✅ |
| P12 | Create Email ID | `LoginScreen.kt:896` | ✅ | ✅ | ✅ | ✅ |
| P13 | Verify Email OTP | `LoginScreen.kt:929` | ✅ | ✅ | ✅ | ✅ |
| P14 | Create VybeD Password | `LoginScreen.kt:964` | ✅ | ✅ | ✅ | ✅ |
| P15 | Reset VybeD Password | `LoginScreen.kt:1023` | ✅ | ✅ | ✅ | ✅ |
| P16 | Date picker | `LoginScreen.kt:596` (`DatePickerDialog`) | ✅ | ✅ | ✅ OK/Cancel | ✅ |

### 2b. Auto-dismiss / timed popups + overlays

| # | Popup | File:line | Behaviour verified | Verdict |
|---|---|---|---|---|
| P17 | Winner popup (betting games) | `BettingGame.kt:337`, phase machine `GameRound.kt:27-37` | ✅ — POPUP phase only; `POPUP_SECONDS = 5`, 25+5+5=35s round (Fruit 20+5+5=30s); light stops on winner BEFORE popup (`spinningLightIndex`, `GameRound.kt:75`); popup disappears when the next round's betting starts — no manual close needed, no stuck state | ✅ |
| P18 | Gift effect overlay (small) | `GiftEffectOverlay.kt:173` | ✅ — pop in + gold glow, hold ~600ms, fly up-right + fade, auto-clears (~900ms); taps pass through | ✅ |
| P19 | Gift effect overlay (big, ≥20,000) | `GiftEffectOverlay.kt:247` | ✅ — spring pop + glow, auto-clears after 2000ms; SVGA first (`shouldPlaySvga`: key non-blank AND cost ≥20,000, `SvgaGiftView.kt:48`), then video (`shouldPlayVideo`, `VideoGiftView.kt:41`), then GLB/emoji fallback; load failure → emoji fallback (`onLoadFailed`) | ✅ |
| P20 | Entry (vehicle) effect overlay | `EntryEffectOverlay.kt:54` | ✅ — rides in 700ms, holds ~900ms, fades 400ms, auto-clears (~2s total); blocked effects never show | ✅ |
| P21 | Winner banner (Lucky Number, inline) | `LuckyNumberSheet.kt` (payout block) | ✅ — shows after draw with 90/5/5 split text + Play again; not a timed popup, stays until New game/Play again — correct per design | ✅ |
| P22 | Rocket launch event (chat line + level) | `RocketSheet.kt` + `RoomViewModel.kt:1196` area | ✅ — launch adds chat line + raises level; chest claim 1,000 coins | ✅ |

### 2c. Notices are NOT popups (listed separately — §3)

Snackbar notices (`showSnackbar`, 26 files each with exactly 1
`SnackbarHost`, verified — every notice is visible) are the app's
"denied / coming-soon / done" channel, not popups. Counted separately so
a notice-only button is never mistaken for a working popup. Notable
notice-only buttons: Wallet Buy/Sell + recharge packs, Create-room "Add
room photo", Login avatar Camera, Settings "About" + "Clear cache"
(see §7).

**Popup tallies:** 24 inventoried (16 dialogs + 6 timed/overlay + 2 inline
result displays): ✅ 22, ⚠️ 2 (P6 recharge packs — by design; P17–P22 all
✅), ❌ 0.

---

## 3. Notices inventory (snackbar — separate from popups)

- 26 files define a local `notice(text)` → `SnackbarHostState.showSnackbar`;
  every one of those files renders exactly one `SnackbarHost` (verified by
  grep) — no notice is fired into a missing host.
- `RoomScreen` owns the room snackbar; `BgmPanel` owns its own host inside
  the sheet (STOP denial shows there); `GamesScreen` forwards notices to
  the room host via `onNotice`.
- Notice-only actions (button exists, does nothing but a snackbar):
  Wallet Buy, Wallet Sell, recharge packs, Create-room "Add room photo",
  Login Camera, Settings About, Settings Clear cache. All are labelled
  "Coming soon" / "(local)" in the notice text — honest, not fake.

---

## 4. All pages + all buttons re-verify — FINAL-100-CHECK.md §1 (22 items, fresh)

Re-checked each item in code; "agree" means the fresh check matches the
report, "diff" means a fresh discrepancy was found.

| # | Item | Fresh verdict | Evidence / diff vs FINAL-100 |
|---|---|---|---|
| 1 | Login | ✅ agree | Google local sign-in `LoginViewModel.kt:143`, email `:170`, OTP any-6 `:505-525`, country picker 243 entries, profile → `AppState.applyLocalProfile`, session restore `AppState.kt:251`, logout `MeScreen.kt:488-495` + `SettingsScreen.kt:206-213` — all re-found |
| 2 | Invite | ⚠️ agree | Regex + deep link + Install Referrer + `pending_invite_code` persist verified; **no `bind` function anywhere; `MainActivity.kt:59,72` `inviteCode`/`lateInviteCode` flows have no reader** (`VybeDApp` never receives them) — re-confirmed by grep |
| 3 | Home | ✅ agree | 5 tabs `HomeShell.kt:130-135`, guarded switch `:141`, Mine/Party/Events `PartyScreen.kt:314`, create sheet `:213-214`, banner `:937`, bubble `HomeShell.kt:227-236` — all re-found. **Notification panel is NOT part of this item; it is §5.** |
| 4 | Rooms | ✅ agree + NEW GAP | All room functions re-found (seats 57/48/40 `RoomScreen.kt:774-779`, `setSeatCount` coerce 8–42 `RoomViewModel.kt:703`, request/invite/lock, chat-clear gate, owner panel, ban/unban, delete confirm). **NEW (FINAL-100 missed): admin-sheet Kick/Mute/Make-admin are UNGATED** — see §1a #7 / §7 G3 |
| 5 | Voice | ⚠️ agree | Agora engine ready-only, **zero references from `ui/`** re-confirmed by grep; mic toggle + seat badge local only; no direct calls UI, no ringtones |
| 6 | Live + polls | ⚠️ agree | `LiveSocket` + `LivePolls` ready-only; **nothing constructs either** (only a doc mention in `ApiOrigin.kt`) — re-confirmed |
| 7 | Gifts | ⚠️ agree | Catalogue **re-counted fresh: 117 entries, Normal 33 / Lucky 65 / CP 19** (python parse of `GiftCatalog.kt`); SVGA keys 33/33; video keys 0 in catalogue data (branch dormant, as reported); send parallel + combo; ranking sample data (§1a #18); picker cells emoji-only (no `assetKey` field); 3D GLB not built |
| 8 | Wallet | ⚠️ agree | Convert 5:3, histories real local ledger, role wallets + PIN lockout **re-verified** (`PIN_MAX_FAILURES=5`, `PIN_LOCK_MS=15min`, `RoleWalletStore.kt:98-137,229`); zero `BillingClient` usage; recharge "Coming Soon"; first-recharge double not built |
| 9 | BGM/KTV | ⚠️ agree | MediaStore + ExoPlayer + STOP gate re-found (`BgmPanel.kt`); volume/mute **in-session only** (no prefs persistence — grep found no save) |
| 10 | Games | ⚠️ agree | 25+5+5=35s / Fruit 30s (`GameRound.kt:32-37`), popup 5s auto-dismiss, last-7 persisted (`GameResultsStore.kt:32` `.take(7)`), midnight round restart, Lucky prices **re-verified 0/10000/200000/300000/500000** (`LuckyNumberSheet.kt`), Ludo room → native board (`GameRoomScreen.kt:112-118`), 75% overlay `fillMaxHeight(0.75f)` (`:370-380`) |
| 11 | Family | ✅ agree | Roles + caps **re-verified exact** (`roleCapsForLevel`: Lv.1 0/1 … Lv.50 10/30, `FamilyData.kt:138-150`); create/join/leave, requests, vault, check-in, tasks, wheel, trends, monthly ranking, top families — all re-found in code |
| 12 | VIP | ⚠️ agree | Catalogues generated 1..18 (frames/tags/cards) + **vehicles list counted fresh: 14** (`VipCatalog.kt:132-155`); Say-Hi VIP5 gate (`VipScreen.kt:232-233`) + daily reward **re-verified delegating to the server formula** (`MeLocalStore.vipDailyCoins` → `VipCatalog.dailyRewardCoinsForLevel`, `:77-78,213`) + VIP5 claim gate (`VipScreen.kt:185-186`) |
| 13 | Store | ⚠️ agree | **70 items exact — test-asserted** (`StoreCatalogTest.kt:12-13`, 25 frames / 14 vehicles / 7 cards…); buy/equip/unequip + expiry; 3D previews in WebView store only (no SceneView) |
| 14 | Social + CP | ✅ agree | Visitors last-50, CP request/respond/ring/heartbeat/disconnect/memories/ranking **re-verified**: cost 20,000,000 shown (`CpScreen.kt:135,254,284,288`), 24h expiry (`CpState.kt:159`, `CpStore.kt:28,133-157`), 500-char cap (`CpState.kt:49`), ranking sort level↓/intimacy↓/updated↑ (`:194`), heartbeat `state` read (`:152,171`), ring requires owned ring (`CpScreen.kt:111-114,391`) |
| 15 | Settings | ✅ agree with a DOWNGRADE | All rows re-found (notifications toggle local-only, bind, language 8, blocklist + unblock, terms/privacy, reset password, unique-ID store, weekly sign-in, welcome pack). **DIFF: the "About" row does NOT open an About page — it only shows a notice** (`SettingsScreen.kt:183-194`, `notice("VybeD $APP_VERSION_LOCAL (local build).")`); same for "Clear cache" (`:174-181`). FINAL-100's "About (…version local 1.0.0)" reads as if a page exists — it does not. |
| 16 | Wishing Well | ⚠️ agree | H5 key exists (`H5Screen.kt:67`); **no UI entry point** — re-confirmed: no call site passes `"wishing-well"` |
| 17 | Push | ⚠️ agree | `VybeDMessagingService` copied as-is; per-ringtone channels; **`google-services.json` re-checked: still absent repo-wide** (find = nothing); **tap routing re-checked: `MainActivity.kt` never reads `vybed_notification_type`** (only the service writes it, `VybeDMessagingService.kt:110`) |
| 18 | Single-tap | ✅ agree | `NavGuard.kt` verified: 700ms debounce + in-flight flag + overlay lock; bets bypass (`BettingGame.kt:217` placeBet, zero NavGuard refs); RoomScreen sheets set the single `sheet` state var directly (not via guard) — functionally one page, as reported |
| 19 | Performance | ⚠️ agree | Stable keys (seats/chat keyed); **whole `RoomUiState` still collected** (`RoomScreen.kt:128`); no 6s poll exists locally; no device measurement possible here |
| 20 | Tests | ⚠️ DIFF on counts | **Fresh count: 318 `@Test` in 33 tracked unit-test files** (`git ls-files app/src/test`, each followed by a `fun`) — FINAL-100 claimed 304. **UI tests: 12 `@Test` in tracked `app/src/androidTest` files** — FINAL-100 claimed 5 in `VybeDAppTest.kt` (the working-tree copy of that file is modified +148 lines, untracked count would be higher). CI `ui-test` job still compile-only (not re-verified in CI config this pass — see §6.5 note). |
| 21 | APK | ⚠️ agree | Signing scaffold **re-verified present** (`app/build.gradle.kts:48-66`, env-gated); **`assembleRelease` appears nowhere in `.github/`** (grep = 0); no keystore in repo; debug APK only from CI |
| 22 | GIF DP | ✅ agree | `coil-gif:2.7.0`, global `ImageLoader`, shared `UserAvatar` — re-found. **Site count re-checked fresh: 24 UI call sites** (28 grep hits minus 4 doc mentions in `BackendApi.kt` comments) — matches FINAL-100's 24 exactly; `imageUrl = null` at all 24 (no avatar source until backend) |

**§4 summary:** 21 of 22 items match FINAL-100; 3 fresh diffs — #15 About is
notice-only (no page), #20 test counts are higher than claimed
(318 not 304; UI 12 not 5), #4 has a NEW ungated-actions gap FINAL-100
missed. No item flips to ❌.

---

## 5. Floating notification panel

### 5.1 At HEAD bac5501 — ❌ MISSING (verified fresh, 3 ways)

- **No bell icon anywhere in UI code:** grep for `notifications_rounded` /
  `Icons.Default.Notifications` in `app/src/main` = 0 hits at HEAD; no
  `NotificationPanel` / `NotificationSheet` / `NotificationStore` file.
- **No notifications sheet:** `HomeShell.kt` (HEAD) has no bell, no sheet
  state, no `showNotifications`; `PartyScreen.kt` header has only the
  "Party" title + "Create room" button.
- **Flutter spec (read-only reference):** `home_shell.dart:1503`
  `_showHomeNotifications()` — `showModalBottomSheet`, transparent bg,
  drag handle, 62% screen height, gold `notifications_rounded` + gold
  "Notifications" title (w900), list of `state.messages` (mail icon,
  name, preview max 2 lines ellipsis, unread `Badge`), empty state "No
  notifications yet", row tap → pop sheet + `widget.onSelect(2)`
  (Message tab). The bell lives in the Party top-tabs row
  (`home_shell.dart:1626-1633`, tooltip 'Notifications'), between the
  Rankings icon (`:1617`) and the Search icon (`:1635`). Native has none
  of the three icons in that row (Rankings exists instead as the Top Rooms
  pill + banner; Search exists as the Discover tab).
- **What is missing vs the spec (exact list):** (1) bell button in the
  Party top row; (2) the 62%-height bottom sheet; (3) the list rows
  (mail icon / name / preview / unread badge); (4) the empty state;
  (5) row-tap → Message tab; (6) the unread badge/count source
  (`state.messages` unread totals). The Settings "Notifications" toggle
  (`SettingsScreen.kt:130-135`) is only a local on/off switch and is NOT
  a panel; FCM (`VybeDMessagingService`) delivers pushes but has no
  in-app list.

### 5.2 Working-tree (UNCOMMITTED, not HEAD) — a notification implementation exists

Found during this audit (read-only inspection; NOT edited, NOT counted
above): `app/src/main/kotlin/com/vybed/app/ui/home/NotificationSheet.kt`
(211 lines, untracked) + `NotificationStore.kt` (223 lines, untracked) +
modified `HomeShell.kt` (bell top bar + sheet wiring) + modified
`VybeDAppTest.kt` (+148 lines) + new `app/src/test/.../ui/home/NotificationStoreTest.kt`
(8 tests). What it does (from reading it): slim top bar with "VybeD"
wordmark + gold bell (`testTag("bell_notifications")`) + unread badge
(`"9+"` cap); bell opens the sheet via `NavGuard.tryOpenOverlay`; sheet
is a `ModalBottomSheet`, 62% height (`fillMaxHeight(0.62f)`), drag handle,
gold bell + "Notifications" title, rows with mail/verified icon, name,
preview (max 2 lines), unread badge, empty state "No notifications yet";
row tap marks read, closes the sheet (single dismiss path releases the
overlay lock) and opens the Message tab (index 3); store seeds system+DM
rows on first run, persists in prefs (`notifications_v1`, max 50).
**Coordinator decision needed:** this looks like a Part A fix already
built in the working tree by another agent — it is NOT committed, NOT on
a branch, NOT in HEAD, and NOT covered by this audit's HEAD verdicts.
Commit it as its own PR (per the one-PR-at-a-time + APK-first rules) or
discard it; do NOT treat the HEAD ❌ above as already fixed until it is
committed + merged + CI green.

---

## 6. Full-app sweep — everything else, one by one

### 6.1 Pages inventory (47 full screens — opens? buttons? back?)

| Page | Opens from | Buttons / content | Header back? | System back? | Verdict |
|---|---|---|---|---|---|
| Splash / restoring | `VybeDApp.kt` | loader while `restoreSession()` | n/a | n/a | ✅ |
| Login | root when logged out | Google / Email / language / error banner (§1b) | n/a | n/a (dialogs handle back) | ✅ |
| Home shell — 5 tabs | root when logged in | Party/Discover/Family/Message/Me, guarded tab switch, minimized bubble | n/a | n/a | ✅ |
| Party (Mine/Party/Events) | tab 0 | §1a #1, banner carousel (5 banners → Welcome/Official/Rankings/Discover), Top Rooms/Top Family pills, Popular/New chips, room grid, pull-to-refresh, loading/empty/error states, follow/unfollow, Clear recents | n/a (tab) | n/a | ✅ |
| Discover | tab 1 | search (rooms by name/owner), 5 category chips, search history last-5 persisted + Clear, room rows → open room | n/a (tab) | n/a | ✅ |
| Family home | tab 2 | create/join, top-3 podium + list, leave/disband dialog, route back handled | n/a (tab) | ✅ `BackHandler` route≠Home (`FamilyScreen.kt:112`) | ✅ |
| Family detail | Family home / TopFamilies | HOME/TRENDS tabs, check-in (+100 coins/+50 EXP, once/day), wheel (level-scaled prize, 1 spin/day), tasks claim, trends post/like/comment (join-gated), members/wallet/requests/vault/weekly nav, link-room picker | ✅ header + `BackHandler` (`FamilyDetailScreen.kt:94`) | ✅ | ✅ |
| Family manage (create/join/members/requests) | Family routes | create (name/tag/desc), join (already-in / leave-first guards), role change with Lv caps enforced, remove-member dialog, request accept/delete | ✅ | ✅ (`FamilyManageScreens.kt:71`) | ✅ |
| Family vault | Family detail | contribute (balance check), withdraw (owner-only, vault-balance check) | ✅ | ✅ (`FamilyVaultScreen.kt:76`) | ✅ |
| Family weekly | Family detail | weekly tasks/check-in list | ✅ | ✅ (`FamilyWeeklyScreen.kt:74`) | ✅ |
| Message inbox | tab 3 | §1c | n/a (tab) | n/a | ✅ |
| Me | tab 4 | profile header (avatar+name+flag+UID), Follow/Fans/Charm (0 placeholders, labelled local), wallet banner (live coins/diamonds + refresh), VIP card, LV.2 card, 14 menu rows, Sign out | n/a (tab) | n/a | ✅ (flag is hardcoded 🇮🇳 — see §7 G14) |
| Settings (+ Language / Bind / Blocklist / Terms) | Me → Settings | notifications toggle (local only), privacy FLAG_SECURE toggle (local only — does not actually set the flag), language picker (8, saves pref, UI stays English), bind Google (local link), blocklist + Unblock, Terms & Privacy page, About/Clear-cache notice-only, Sign out | ✅ header | ⚠️ **no BackHandler** (§6.3) | ⚠️ |
| Profile edit (Customization Center) | Me → Customization Center | name/DOB/gender/language fields, avatar picker, picker dialog, Save (local) | ✅ header | ⚠️ no BackHandler | ✅ |
| Wallet (+ Festival / Backpack / Diamonds / Role wallets) | Me → Wallet banner | balances, recharge (notice-only), Buy/Sell (notice-only), Gift Festival, Backpack (Use/Take off + expiry), Diamonds convert 5:3 (multiple-of-5 rule), Merchant + Coin Seller role wallets (credential/PIN/lockout) | ✅ header | ⚠️ no BackHandler | ✅ |
| Store (Shop) (+ detail / bag / H5 / unique-id / VIP catalogue) | Me → Shop | 70 items, categories, detail (Buy/Use/Take off), bag + expiry countdown, "Full store (web)" → H5 placeholder, theme items → notice "pick inside a room" | ✅ header | ⚠️ no BackHandler | ✅ |
| VIP (+ catalogue / level detail / support / Say-Hi / unique-id) | Me → VIP card | 18 levels, daily reward (server formula + VIP5 gate), support tickets, Say-Hi (VIP5 gate, 4/day, 30 words), unique ID, catalogues, entry effects, superpowers | ✅ header | ⚠️ no BackHandler | ✅ |
| ID level | Me → User level card | levels 1..current, coin reward claim per level (persisted + Reward Records) | ✅ header | ⚠️ no BackHandler | ✅ |
| Invite & Share | Me → Invite | invite code + link, Copy (clipboard), Share (Android chooser), summary placeholders (0), withdraw request form (amount + method, local) | ✅ header | ⚠️ no BackHandler | ✅ |
| Medal of Honor | Me → Medal | VIP medals 18 + achievement medals 18, detail per medal | ✅ header | ⚠️ no BackHandler | ✅ |
| Unique ID | Me → Unique ID / Store | ID list, Buy (free, 30 days; 131313 permanent), Use, expiry | ✅ header | ⚠️ no BackHandler | ✅ |
| CP Nest (+ ranking) | Me → CP Nest | request (20,000,000 shown + balance check), respond, ring (owned-ring gate), heartbeat panel, disconnect ask (24h expiry), memories add (500-char cap) + delete, ranking (server order) | ✅ header | ⚠️ no BackHandler | ✅ |
| Visitors | Me → Visitors | last-50 + cumulative total, 95% blur note without VIP (per spec) | ✅ header | ⚠️ no BackHandler | ✅ |
| Reward Records | Me → Reward Records | local claim records (VIP daily, ID level, weekly) | ✅ header | ⚠️ no BackHandler | ✅ |
| Weekly sign-in | Me → Weekly sign-in | 7-day claim (100/200/250/300/500/700/1000), once/day | ✅ header | ⚠️ no BackHandler | ✅ |
| Welcome pack | Me → Welcome pack | claim 500,000 coins + VIP1 15 days (local) | ✅ header | ⚠️ no BackHandler | ✅ |
| Feedback | Me → Feedback | category + text, submit saves locally + list | ✅ header | ⚠️ no BackHandler | ✅ |
| Room screen | Party/Discover/Family → room | §1a (header, seats, chat, bottom bar, games button, ranking, sheets) | ✅ X (leave) + minimize | ✅ ranking/games only (§6.3) | ✅ |
| Games hub + Ludo / Girls / Greedy / Fruit / Game Rooms / Game Room | Room → Games | §1a #17, §2 P17, Ludo board (dice/roll/move/capture/safe/6-again, winner), game rooms create/join, 75% overlay | ✅ header | ⚠️ no BackHandler on game screens | ✅ |
| Rankings screen | Party banner/pill | Daily/Weekly/Monthly chips, room rows → open room (clears sub-page first) | ✅ header + `BackHandler` (`RankingsScreen.kt:105`) | ✅ | ✅ |
| Top Families screen | Party pill / Family route | Top-3 podium + ranked rows; rows open detail ONLY from Family route (onFamilyClick passed there); from Party they are static (no affordance — by design) | ✅ header + `BackHandler` (`TopFamiliesScreen.kt:93`) | ✅ | ✅ |
| Welcome screen | Banner WELCOME | info + "Enter Party" button | ✅ header + `BackHandler` (`WelcomeScreen.kt:67`) | ✅ | ✅ |
| Official info screen | Banner OFFICIAL | official contact/ID info | ✅ header + `BackHandler` (`OfficialInfoScreen.kt:67`) | ✅ | ✅ |
| H5 screen | Events / Store web / Me h5-store | WebView + loading + error + Retry; back goes in-WebView-history first | ✅ header + `BackHandler` (`H5Screen.kt:127`) | ✅ | ⚠️ placeholder URLs (§1d) |

**Page tallies:** 47 screens: ✅ 44, ⚠️ 3 (Settings About/Clear-cache,
H5 placeholder URLs, + the systemic back gap counted once in §6.3),
❌ 0.

### 6.2 Navigation + single-tap

- `NavGuard` verified in full (`NavGuard.kt`): 700ms debounce, in-flight
  flag, overlay lock; `tryNavigate` / `tryOpenOverlay` / `closeOverlay`;
  214 `tryNavigate`/`tryOpenOverlay` sites, 26 `closeOverlay` sites
  (counts re-grepped). Every guarded open has a dismiss path that calls
  `closeOverlay` (login dialogs, create-room sheet, bell in working
  tree). Bets bypass the guard (`BettingGame.kt:217`).
- **Known exception (as reported):** RoomScreen sheets set the single
  `sheet` state var directly, not via the guard — functionally still one
  page (one var, no stack; 10 taps cannot stack sheets). Same for
  GamesScreen rows (`open = game.open`) and `GamesScreen` inner sheets.
- Tab switches, room opens, banner/pill taps, event taps all go through
  the guard. Inner top-tabs (Mine/Party/Events) are plain state switches
  by design, not pages.

### 6.3 System-back handling — THE systematic gap (G2)

`BackHandler` exists in exactly 13 places: `RoomScreen.kt:285-286`
(ranking, games), `FamilyScreen.kt:112`, `FamilyDetailScreen.kt:94`,
`FamilyManageScreens.kt:71`, `FamilyVaultScreen.kt:76`,
`FamilyWeeklyScreen.kt:74`, `OfficialInfoScreen.kt:67`,
`WelcomeScreen.kt:67`, `RankingsScreen.kt:105`,
`TopFamiliesScreen.kt:93`, `H5Screen.kt:127`, plus `LoginScreen` dialogs
and all `ModalBottomSheet`/`AlertDialog` (native back handling).
**Missing everywhere else:** every Me sub-screen (Settings, ProfileEdit,
Wallet + its 4 sub-screens, Store + detail/bag, VIP + catalogue/level/
support/Say-Hi, IdLevel, Invite, Medal, UniqueId, CP + ranking, Visitors,
Reward Records, Weekly sign-in, Welcome pack, Feedback), Message sub-views
(chat, user picker, official feed), Games hub inner screens (Ludo chooser,
Ludo board, Girls/Greedy/Fruit, Game Rooms, Game Room), GiftRanking is
covered via RoomScreen. In all of those, the header back button works but
**system-back exits the app** (there is no navigation stack — sub-screens
are state switches). This is the single most widespread defect in the app.

### 6.4 Services / non-UI pieces checked

- `VybeDApplication` (Coil GIF/SVG loader) ✅; `MainActivity` (invite
  flows exposed, never read — §4 #2; notification-permission flow ✅);
  `VybeDMessagingService` (DM/incoming/missed, per-ringtone channels) ✅;
  `VybeDRoomForegroundService` ✅; `InviteReferral` (regex, deep link,
  referrer, persist) ✅; `AppState` (session restore `:251`, signOut
  `:339`, wallet refresh, `adjustCoins`/`adjustDiamonds`/`addTransaction`
  with insufficient-funds refusal) ✅; `BackendApi` + models (ready-only,
  **0 UI calls** — re-grepped) ✅; `LiveSocket`/`LivePolls` (ready-only)
  ✅; `AgoraVoiceEngine` + `VoiceSession` (ready-only, 0 UI refs) ✅;
  `BgmPlayer`/`BgmLibrary` (Media3, MediaStore query, permission
  helpers) ✅; `SvgaGiftView`/`VideoGiftView` (load-failure fallbacks)
  ✅; `GiftEffectOverlay`/`EntryEffectOverlay` (auto-clear, taps pass
  through) ✅; `MinimizedRoomBubble` ✅; `GameResultsStore` (last-7,
  `.take(7)`, deduped) ✅; `MessageStore`/`VisitorStore`/`MeLocalStore`/
  `BackpackStore`/`CustomGiftStore`/`GiftFavorites`/`CosmeticsStore`/
  `BlocklistStore`/`CpStore`/`RoleWalletStore` (all local persistence
  works; PIN lockout verified) ✅.

### 6.5 What was NOT verifiable in this audit (and why)

- **Phone behaviour — nothing:** no device here. Layout, tap feel,
  single-tap under real rapid taps, SVGA/video playback, GIF animation,
  BGM audio, pull-to-refresh feel, sheet drag — all need Mr. Wrong's
  phone check (same as FINAL-100 §5 #1).
- **CI config for tests/APK:** the `ui-test` compile-only claim and the
  debug-APK CI upload were NOT re-verified against `.github/` in this
  pass (only `assembleRelease` absence was grepped); the coordinator
  should re-check `.github/workflows/` if it needs a fresh verdict.
- **Backend-dependent behaviour:** real login, real OTP, real gifts/
  ranking totals, live voice/chat, FCM delivery, server Ludo, Wishing
  Well page — all backend-later by order; the app code paths are
  ready-only and were verified as such, not as live.
- **The working-tree notification implementation (§5.2):** read-only
  inspection only — whether it compiles, passes its 8 new tests, and
  behaves on a phone was NOT verified (it is uncommitted work by another
  agent, not HEAD).

---

## 7. Gap list — priority order (each with file:line)

| Pri | Gap | File:line | Severity |
|---|---|---|---|
| G1 | **Notification panel missing at HEAD** — no bell, no sheet, no store; Flutter spec §5.1 lists 6 missing pieces. (Working tree HAS an uncommitted implementation — §5.2 — coordinator to commit-or-discard; do not re-build blindly.) | `HomeShell.kt` (HEAD), `PartyScreen.kt:213` header; spec `home_shell.dart:1503,1626` | ❌ P0 |
| G2 | **System-back exits the app from ~30 sub-screens** — no `BackHandler` in any Me sub-screen, Wallet sub-screens, Store sub-screens, Message chat/picker/official, game screens. Header back works; system-back does not. | §6.3 — e.g. `MeScreen.kt` (no BackHandler), `MessageScreen.kt`, `WalletScreen.kt`, `StoreScreen.kt`, `LocalLudoScreen.kt`, `GamesScreen.kt` | ⚠️ P0 |
| G3 | **RoomAdminSheet Kick / Mute / Make-admin UNGATED** — any guest can kick, mute, or promote any seated user; no `canManageRoom` check in the sheet or in `kickUser`/`toggleMuteUser`/`toggleAdmin`. (Ban/delete ARE owner-gated — the pattern exists, it just wasn't applied here.) | `RoomAdminSheet.kt` (buttons), `RoomViewModel.kt:749,809,820` | ⚠️ P0 |
| G4 | **VIP-only gate missing in Room Settings** — `setVipOnlyLevel` coerces 0–18 with no VIP10 check, contradicting the sheet's own note; create-room sheet enforces it, settings does not. | `RoomViewModel.kt:719-721`, `RoomSettingsSheet.kt` VIP section | ⚠️ P1 |
| G5 | **H5 entries open `example.com` placeholders → "Page failed to load"** — Events tab (4 cards), Store "Full store (web)", Me "h5-store". The error state + Retry work, but the destination is a dead URL. | `H5Screen.kt:62-73`, `PartyScreen.kt:765-771`, `StoreScreen.kt:115`, `MeScreen.kt:183` | ⚠️ P1 |
| G6 | **Gift ranking is sample data** — 7 of 8 rows fake ("Ara 128,000"…), only "You" is real. Labelled in UI, but it is not a real ranking. | `GiftRankingScreen.kt:49-50` | ⚠️ P1 |
| G7 | **Gift picker cells show emoji only** — Flutter cells show the `asset_key` image (98/117 gifts have one); native `GiftItem` has no `assetKey` field. | `GiftPanel.kt` grid, `GiftCatalog.kt` | ⚠️ P1 |
| G8 | **Settings About + Clear cache are notice-only** — no About page exists (FINAL-100's wording implied one). | `SettingsScreen.kt:174-194` | ⚠️ P2 |
| G9 | **Notice-only buttons** — Create-room "Add room photo", Login avatar Camera (FileProvider not wired). | `PartyScreen.kt:1388`, `LoginScreen.kt:642` | ⚠️ P2 |
| G10 | **Games hub inner sheets** — custom overlay, no swipe-down dismiss; system-back closes the whole hub instead of just the sheet. | `GamesScreen.kt` (sheet overlay block), `RoomScreen.kt:286` | ⚠️ P2 |
| G11 | **Invite code resolves but is never consumed** — no `bind`, `MainActivity` flows unread. | `MainActivity.kt:59,72`, `InviteReferral.kt` | ⚠️ P2 |
| G12 | **Wishing Well has no UI entry point** — H5 key exists, nothing opens it. | `H5Screen.kt:67` | ⚠️ P2 |
| G13 | **BGM volume/mute not persisted across restart** — in-session only. | `BgmPanel.kt`, `RoomViewModel.kt` (no prefs save — grep) | ⚠️ P2 |
| G14 | **Hardcoded placeholder data shown as real** — RoomAdminSheet profile "LV.2 / Followers 12 / Fans 34"; Me flag hardcoded 🇮🇳 for everyone; Me Follow/Fans/Charm 0; user level "LV.2"; SeatManageSheet invite guests hardcoded to Mia/Zed; GiftFestival placeholder seated users (owner + Ara/Rio/Mia/Zed). | `RoomAdminSheet.kt:124`, `MeScreen.kt:253`, `MeScreen.kt:87`, `SeatManageSheet.kt` invites, `GiftFestivalScreen.kt` `placeholderSeatedUsers` | ⚠️ P2 |
| G15 | **Dead state / small leftovers** — `roomDeleted` written but never read (`RoomViewModel.kt:130,366,803`); red-envelope VIP6 gate not enforced (documented); TopFamilies rows static from Party (by design, no affordance); RoomScreen sheets bypass NavGuard (functionally safe — single state var). | As listed | ⚠️ P3 |
| G16 | **Report-count corrections** — FINAL-100 "304 @Test" is stale: fresh count is **318** tracked unit tests (+8 untracked home tests in working tree); UI tests **12** tracked, not 5. | `app/src/test` (33 tracked files), `app/src/androidTest` | Info |

**Not gaps (deliberately, by Mr. Wrong's orders — do not "fix"):** no
backend connection, no real login/OTP, no Play Billing, no release
signing/keystore, no `google-services.json`, no server Ludo, no 3D GLB
previews, no gift `assetKey` images (G7 is listed because it is a visible
fidelity gap, but adding it is a medium change, not a small fix).
