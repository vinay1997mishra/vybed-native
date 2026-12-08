# PIN / HEARTBEAT VERIFY — read the built code, honest verdicts

> **Scope:** VybeD Native Kotlin only (`vinay1997mishra/vybed-native`,
> main HEAD `0e1a6a7`, Phase 9 COMPLETE: 221 `BackendApi` methods,
> 304 unit tests). Read-only reference: Flutter app
> (`~/workspace/vybed-work/apps/mobile`) + Worker
> (`~/workspace/vybed-work/apps/worker/src/`).
> **Method:** read the built Kotlin code and cross-checked every rule
> against the Worker handlers (`index.js`, `role_wallets.js`,
> `transfer_idempotency.js`, `invite_rewards.js`, `tinni_social.js`)
> and the Dart call sites (`wallet_detail_screens.dart`,
> `mine_social_screens.dart`). No live calls — Phase 9 is ready-only
> by design, so "VERIFIED in code" means the typed client / local UI
> matches the Worker contract as written, not a live round-trip.
> Main CI re-checked by this task: run `47987675881` at `0e1a6a7d`
> SUCCESS.
>
> **Verdicts:** **VERIFIED** = rule present in code with evidence.
> **PARTIAL** = present but incomplete / divergent somewhere.
> **NOT BUILT** = no code for it (where it should live is named).
> Two layers are judged separately: **API** = `data/api/` client
> (`ModelsWallet.kt`, `ModelsCp.kt`, `BackendApi.kt`); **UI** = local
> screens/stores in `ui/` (still local-only, no server yet).

## §1 — Role-wallet PIN

| # | Settled rule | API client | Local UI | Evidence |
|---|---|---|---|---|
| 1.1 | Coin-seller PIN exactly 4 digits | **VERIFIED** | **VERIFIED** | API: `ModelsWallet.kt:376-382` (doc: "exactly 4 digits"), `SetRoleWalletCredentialRequest` / `CoinSellerTransferRequest` (`ModelsWallet.kt:385`, `:444`) carry the credential/PIN through; Worker `index.js:10987` `/^\d{4}$/`; `ModelsWalletTest.kt:146-158` decodes `coin_seller_pin_must_be_4_digits`. UI: `RoleWalletStore.kt:79-84` (`length == 4 && all digits`, `numericOnly`, `maxLength = 4`), `RoleWalletScreen.kt:249-252` digits-only filter; `RoleWalletTest.kt` 4-digit cases. |
| 1.2 | Merchant credential 6–32 chars | **VERIFIED** | **VERIFIED (fixed in this PR — was PARTIAL)** | API: `ModelsWallet.kt:376-382` (doc: "6–32 chars"), `BackendApi.kt:527` doc; Worker `index.js:10987` `length>=6 && length<=32` else 400 `merchant_credential_invalid`. UI: `RoleWalletStore.kt:79-84` now `length in 6..32` — **before this PR it was `1..32`** (`isNotEmpty() && <= 32`), and `RoleWalletTest.kt` asserted 1-char `"x"` valid. Fixed here (§5). |
| 1.3 | Changing a set credential needs `old_credential` (403 otherwise) | **VERIFIED** | **VERIFIED** | API: `SetRoleWalletCredentialRequest.oldCredential` nullable (`ModelsWallet.kt:385-397`, omitted on first set); `BackendApi.kt:527`; impl `BackendApi.kt:2346-2347`; `ModelsWalletTest.kt:155-156` decodes `old_credential_required`; Worker `index.js:10999` 403 when set credential changes without it. UI: `RoleWalletStore.kt:164-176` (`setCredential` returns false when set and old does not match); `RoleWalletScreen.kt:237-252` shows the current-credential field first when one is set. |
| 1.4 | 5 failed PIN attempts lock the PIN 15 min (`wallet_credential_locked`) | **VERIFIED** | **PARTIAL** | API: `RoleWalletTransferResponse` doc `ModelsWallet.kt:549-551` ("5 failed PIN attempts lock the PIN for 15 minutes"); `ModelsWalletTest.kt:197-199` decodes `wallet_credential_locked`; Worker `transfer_idempotency.js:21-22` (`PIN_MAX_FAILURES = 5`, `PIN_LOCK_MS = 15*60*1000`), `:158-174` (`recordPinFailure`), `index.js:11112-11113`. The lock is server-side state — the client correctly carries no lock of its own. UI: `RoleWalletStore.verifyCredential` (`:154-155`) is a plain hash compare with **no attempt counting / lockout** — the local offline PIN can be retried without limit. Harmless in practice (the server still locks after 5 failed *transfer* attempts, and the local check gates only the local Send form), but the local behaviour does not mirror the rule. See gap G1. |
| 1.5 | Role-detail 403 `<type>_role_required` for the wrong role | **VERIFIED** | **NOT BUILT** | API: `RoleWalletDetailResponse` doc `ModelsWallet.kt:360-363` ("403 `<type>_role_required` … platform_owner excepted"); `ModelsWalletTest.kt:138-141` decodes `coin_seller_role_required`. UI: `WalletScreen.kt:101,274` shows both role-wallet rows unconditionally — `RoleWalletStore.kt` header itself notes "both wallet rows are shown in the Wallet screen (Flutter gates them by role)". No server role exists locally yet. See gap G2. |
| 1.6 | Withdraw min $3 | **VERIFIED** | **PARTIAL** | API: `WithdrawInviteDollarsResponse` doc `ModelsWallet.kt:1004-1012` ("Minimum $3 (300 cents)"); `InviteSummaryResponse` carries `referral_withdrawal_min_usd_cents` (`ModelsWallet.kt:775`); `BackendApi.kt:584` doc; Worker `invite_rewards.js:13` (`REFERRAL_WITHDRAWAL_MIN_USD_CENTS = 300`), `:630-631` (`withdrawal_below_minimum`). UI: `InviteScreen.kt:168-216` local withdraw form only requires amount `> 0` — no $3 minimum, no provider picker, and its methods (Bank transfer / UPI / PayPal) do not exist in the API (the API pays a coin-seller/merchant *provider*). See gap G3. |
| 1.7 | Provider gets 11,000,000 coins per $1 | **VERIFIED** | **NOT BUILT** | API: `ModelsWallet.kt:770-772` + `:1004-1012` ("11,000,000 coins per $1 (110,000 per cent)"); Worker `invite_rewards.js:14` (`REFERRAL_WITHDRAWAL_COINS_PER_USD_CENT = 110_000`), `:666`. UI: no screen states the rate anywhere. See gap G3. |

## §2 — CP heartbeat

| # | Settled rule | API client | Local UI | Evidence |
|---|---|---|---|---|
| 2.1 | Heartbeat actions start / choose / close / state, A/B choices | **VERIFIED** | **PARTIAL** | API: `cpHeartbeat` `BackendApi.kt:1036` (doc: "`start` / `choose` / `close` / `state`; `choice` `A` / `B` for `choose` only"), `CpHeartbeatRequest` `ModelsCp.kt:418-428` (`choice` sent only for `choose`), impl `:2722-2723`; `ModelsCpTest.kt:189-217` (matched A/A, `invalid_heartbeat_choice`); Worker `tinni_social.js:2507` (choice must be `A`/`B`), `:2541` (`invalid_heartbeat_action`). UI: `CpState.kt:81` (`CP_HEARTBEAT_CHOICES = ["A","B"]`), `:84-111` (`startHeartbeat` → SELECTING, `chooseHeartbeat` A/B-only → WAITING_PARTNER, `closeHeartbeat` → IDLE), `CpStore.kt:120-131`, `CpScreen.kt:479-` panel. Missing locally: no `state` read action (server defaults a missing action to `state`; local never polls), and local `MISMATCHED` vs server `failed` naming. See gap G10. |
| 2.2 | CP request / disconnect-ask / direct disconnect cost 20,000,000 coins each | **VERIFIED** | **NOT BUILT** | API: `ModelsCp.kt:27-34` + `:109-114`; `CpRequestRequest` (`:337`), `CpDisconnectAskRequest` (`:390`), `CpDisconnectRequest` (`:435`) each carry a fresh `idempotency_key` (forward-compat — Worker reads none today, documented in the file header); `BackendApi.kt:1003,1020,1046`; `ModelsCpTest.kt:93-106,155-169,219-230` (`insufficient_coins` on all three); Worker `tinni_social.js:2415,2641,2768` (20,000,000 each). UI: `CpScreen.kt` never mentions the 20M cost anywhere, shows no balance, performs no balance check. See gap G4. |
| 2.3 | No refund on reject / refuse | **VERIFIED** | **NOT BUILT** (by design — no coins move locally) | API: documented contract `ModelsCp.kt:27-34` (request fee stays cut on reject; ask fee stays cut on refuse; cancelling a pending invite via direct disconnect costs nothing extra); `CpRespondRequest` / `CpDisconnectRespondRequest` accept/reject modelled (`ModelsCp.kt:372-`, `:404-`); `cpRespond`/`cpDisconnectRespond` `BackendApi.kt:1010,1029`. UI: local accept/decline only moves local state; no coins exist locally to refund. Nothing to fix until connect. |
| 2.4 | Mutual follows required first | **VERIFIED** | **NOT BUILT** | API: `CpRequestResponse` doc `ModelsCp.kt:350` (`cp_friend_required`); Worker `tinni_social.js:2633`. UI: CP request picker is hardcoded local names `LOCAL_CP_CONTACTS` (`CpScreen.kt:544-551`) with no follow check of any kind. See gap G5. |
| 2.5 | Level target 150M + (level−1)×100M per direction | **VERIFIED** | **NOT BUILT** | API: `CpState.nextLevelTarget` + `level_sending` / `level_receiving` / remaining fields (`ModelsCp.kt:225-240`); formula in file header `:42` ("150,000,000 + (level − 1) * 100,000,000 … in EACH direction"); `ModelsCpTest.kt:43,54` (150,000,000 at Lv.1) and `:303-325` (250,000,000 at Lv.2 = 150M + 100M); Worker `tinni_social.js:2360`. UI: `CpScreen.kt` shows no level, intimacy, target, or progress bars at all. See gap G6. |
| 2.6 | Ring needs active CP + owned ring cosmetic; empty `ring_id` clears it | **VERIFIED** | **PARTIAL** | API: `cpSetRing` `BackendApi.kt:1055` (doc: "Needs an ACTIVE CP and an owned `ring` cosmetic"), impl `:2728-2729` maps `null` → `""`; `CpSetRingRequest` `ModelsCp.kt:450-460` (`ring_id` REQUIRED so `""` is actually sent); `ModelsCpTest.kt:234-265` (`cp_not_active`, `ring_not_owned`, empty-string clear encoding); Worker `tinni_social.js:2808` (`cp_not_active`). UI: ring is a local boolean toggle (`CpScreen.kt:351-357`, `store.cpRingOn()`), no `ring_id`, no owned-ring check, no active-CP check. See gap G7. |
| 2.7 | Disconnect ask times out after 24 h | **VERIFIED** | **PARTIAL** | API: `CpState.disconnectState` (`ModelsCp.kt:265-266`, `"none" / "requested" / "refused" / "timedOut"`), header `:55`; Worker `tinni_social.js:2384` (`RELATION_DISCONNECT_TIMEOUT_MS = 24*60*60*1000`), `:2399-2402` (ask → `timedOut`). UI: the ask/respond flow exists locally (`CpScreen.kt:110-140` confirm dialog, `:280-330` incoming ask + outgoing pending), but `CpStore.kt:108-118` stores only booleans — **no `disconnect_requested_at`** — so a local ask never expires. See gap G8. |
| 2.8 | CP respond (accept / decline invite) | **VERIFIED** | **VERIFIED** | API: `cpRespond` `BackendApi.kt:1010`, `CpRespondRequest.accept` REQUIRED (`ModelsCp.kt:372-`); `ModelsCpTest.kt:121-153`. UI: incoming request shows Accept / Decline (`CpScreen.kt:130-190`); outgoing shows pending + Cancel (`:205-230`). Local-only, as designed. |
| 2.9 | CP memories (list newest-first max 100; add max 500 chars, active CP only) | **VERIFIED** | **PARTIAL** | API: `cpMemories` + `addCpMemory` `BackendApi.kt:1058,1061`, service `:1876,1879`, impl `:2731-2735`; `AddCpMemoryRequest` `ModelsCp.kt:489-496`; header `:71` (max 500 chars, `cp_not_active`); `ModelsCpTest.kt:267-300`. UI: add/list/delete exist locally (`CpScreen.kt:380-460`) but the shape differs — local memories have **title + note** while the server has a single `text` field, and there is **no 500-char limit** locally. (No server delete endpoint exists, so local-only delete is correct.) See gap G9a. |
| 2.10 | CP ranking (active CPs, level then intimacy) | **VERIFIED** | **PARTIAL** | API: `cpRanking` `BackendApi.kt:1064`; `CpRankingRow` `ModelsCp.kt:584` (`nextLevelTarget`, 1-based `rank`); `ModelsCpTest.kt:303-325`; Worker ordering level DESC / intimacy DESC. UI: `CpRankingScreen.kt` honestly shows its empty state until the backend connects (rows are server data, nothing seeded) — but `sortCpRanking` (`CpState.kt:133-137`) orders **intimacy first, then level, then love days**, which would re-sort server rows away from server rank order at connect time. See gap G9b. |

## §3 — Cross-checks

- **No UI screen calls the API client — CONFIRMED.** `grep BackendApi|ApiClient` over
  `ui/` + `MainActivity.kt` returns exactly one hit: a *comment* in
  `ui/components/UserAvatar.kt:29` mentioning `BackendApi.fileUrl(...)`.
  No `ApiClient.create` call exists anywhere in `ui/`. Phase 9
  ready-only holds.
- **PIN length checks, UI vs API models — MATCH except the one fixed
  here.** Coin-seller 4 digits: UI (`RoleWalletStore.kt:79-84`) =
  API model (`ModelsWallet.kt:376-382`) = Worker. Merchant: UI was
  1–32 vs API model 6–32 — fixed in this PR (§5). No other length
  rule diverges.
- **Heartbeat choices, UI vs API models — MATCH.** UI `["A","B"]`
  (`CpState.kt:81`, enforced at `:92` and `:102`) = API
  (`CpHeartbeatRequest`, `ModelsCp.kt:418-428`) = Worker
  (`tinni_social.js:2507`).
- **Memory shape, UI vs API models — DIVERGES (gap G9a).** Local
  title+note vs server single `text` (max 500). A connect-time
  mapping decision is needed (title+note joined into `text`? or drop
  the title field?).

## §4 — Gaps (design decisions / connect-time work — NOT fixed here)

- **G1 — Local PIN has no attempt limit / lockout.** `RoleWalletStore.verifyCredential`
  (`:154-155`) is an unlimited hash compare. Server-side the lock is
  enforced on transfers, so this leaks nothing today; a local lockout
  (5 fails → 15 min, mirroring the server) is a small local feature
  for later, if wanted.
- **G2 — Role gating not built in UI.** Both role wallets are shown
  to everyone (`WalletScreen.kt:101,274`); Flutter gates by server
  role. Needs the server role at connect time.
- **G3 — Local invite-withdraw form ≠ API withdraw.** `InviteScreen.kt:168-216`:
  any amount `> 0` (no $3 min), methods Bank/UPI/PayPal (API pays a
  coin-seller/merchant provider), no 11,000,000-coins-per-$1 display.
  The whole local form is a pending-request placeholder; aligning it
  needs the real withdraw flow design at connect time.
- **G4 — CP 20M cost never shown in UI.** `CpScreen.kt` sends requests
  with no cost disclosure or balance check. Copy + balance display
  belong to the connect step.
- **G5 — No mutual-follow check in UI.** CP picker is hardcoded local
  contacts; the server enforces `cp_friend_required`, so a local
  request to a non-mutual would fail at connect time with no
  up-front explanation.
- **G6 — No CP level / intimacy / target progress in UI.** The API
  returns everything (`level_sending`, `level_receiving`,
  `next_level_target`); the screen shows none of it.
- **G7 — Local ring is a boolean, not an owned cosmetic.** No ring
  picker, no ownership check; connect time must map the toggle to
  `cpSetRing(ringId)` with a real owned ring id (or `""` to clear).
- **G8 — Local disconnect ask never times out.** `CpStore` stores no
  `disconnect_requested_at`; a 24 h expiry needs a timestamp +
  expiry check at connect time (server already returns
  `disconnect_state: 'timedOut'`).
- **G9a — CP memory shape mismatch** (title+note vs server `text`,
  no 500-char limit locally) — see §3.
- **G9b — Ranking re-sort order vs server.** `sortCpRanking`
  (`CpState.kt:133-137`) is intimacy-first; the server ranks level
  DESC, intimacy DESC, updated_at ASC. At connect time the screen
  should either trust server order (use the returned `rank`) or the
  local sort should be changed to match — a decision, not a silent
  edit (it changes `CpStateTest.sortCpRanking_ordersByIntimacyThenLevel`).
- **G10 — Heartbeat `state` action + `failed` naming.** Local machine
  has no `state` read and calls the failure phase `MISMATCHED`
  while the server calls it `failed`. Cosmetic until connect, but the
  connect mapping must translate `failed` → `MISMATCHED` (or rename).

## §5 — Fix made in this PR (one clear, small bug)

**Merchant credential minimum was 1 char locally; the Worker and the
API model require 6.** `isValidCredential(MERCHANT, "x")` returned
`true`, so a 1–5 char merchant credential could be saved locally and
would then be rejected by the server with 400
`merchant_credential_invalid` — the local validation disagreed with
the API model it is supposed to mirror.

- `app/src/main/kotlin/com/vybed/app/ui/wallet/RoleWalletStore.kt`:
  merchant branch `isNotEmpty() && length <= 32` → `length in 6..32`;
  header + `isValidCredential` docs updated to 6–32.
- `app/src/main/kotlin/com/vybed/app/ui/wallet/RoleWalletScreen.kt`:
  doc "free text (max 32)" → "free text (6–32 chars)".
- `app/src/test/kotlin/com/vybed/app/ui/wallet/RoleWalletTest.kt`:
  `isValidCredential_merchantIsFreeTextUpTo32` →
  `isValidCredential_merchantIs6To32Chars`; 1-char and 5-char now
  assert false, 6-char asserts true (32/33/empty unchanged).
- No other copies of the rule exist (single validation point,
  `setCredential` → `isValidCredential`).

Everything else in §1–§2 is either VERIFIED as built or a gap in §4
that needs a design decision / backend-connect work — deliberately
not touched here.
