# Tasks: OAuth sign-in that mints a scoped API key (PAT)

Plan: [plan.md](plan.md). Sizes: XS/S/M/L (files touched). Two repos are involved:
**TV** = this repo, **AUTH** = `giejay/Immich-Android-TV-Authentication` (separate clone).

## Phase 0 — Spike & permission audit (no shipped code)

## Task 1: Audit the canonical scoped-permission list
**Description:** Map every request the app makes to the Immich permission its route requires,
for each supported server version, and freeze the list. Covers all `ApiService` endpoints
(`api/service/ApiService.kt`), Glide/media file URLs (thumbnail/original/video playback via
`?apiKey=`), the favorite toggle `PUT assets/{id}` (`ApiService.kt:56`, via
`slider/FavoriteService.kt`), and screensaver/home-channel requests. Reconcile against `README.md:50-70`
(suspected stale: no `asset.update`).
**Acceptance criteria:**
- [x] Table in the PR/plan appendix: endpoint → server permission → supported versions — see [permission-audit.md](permission-audit.md) (identical across v3.0.0, v3.4.2, main/4.0.0-rc.0)
- [x] Decided whether write access for favorite-toggle is in scope — **IN**: `asset.update` included (sole write permission; rationale in permission-audit.md)
- [x] Frozen list recorded as a named constant (AUTH) + fixture (TV), versions noted — frozen JSON in permission-audit.md is the fixture of record; AUTH constant `TV_API_KEY_PERMISSIONS` landed in Task 3
**Verification:**
- [x] Scoped key with only this list succeeds against a real Immich for every listed endpoint — live v3.4.2 run: 0 permission failures across all 20 routes (thumbnail 404 = async generation in test stack, guard passed; smart search needs ML enabled)
- [x] Removing any one permission demonstrably breaks its endpoint — spot-checked: minus `map.read`/`asset.update` → 403 "Missing required permission" on exactly those routes
**Dependencies:** None. **Files:** audit notes only. **Scope:** S (analysis) + manual verification.
**Findings:** README list reconciled (3 missing added, 9 unused dropped); `PUT /assets/{id}` removed in server v4 → see Task 12.

## Task 2: Spike the OAuth authorize→callback plumbing
**Description:** Against a disposable Immich + Authentik/Keycloak: `POST /api/oauth/authorize`
→ IdP login → redirect → `POST /api/oauth/callback` → session token → `POST /api/api-keys`
(scoped) → `POST /api/auth/logout` → verify key works via `x-api-key`. Resolve: who holds
`state`/PKCE cookies, which redirect URI to register, how to detect "OAuth disabled", and
whether the v4 app-login code exchange (`POST /auth/code` + `POST /auth/exchange`) is viable.
**Acceptance criteria:**
- [x] End-to-end script/manual run documented with exact requests/responses — see [oauth-spike.md](oauth-spike.md) (Immich v3.4.2 + v3.0.0, upstream `e2e-auth-server` mock IdP)
- [x] Companion-vs-browser division of authorize/callback decided — companion server-to-server, explicit state/PKCE in DTOs (no cookies); companion holds state/PKCE keyed by device code; redirect URI = companion https callback (§1–2)
- [x] Minimum supported Immich version decided; permission-name differences recorded — v3.0.0 confirmed end-to-end; differences: api-keys response id nesting, admin-config path (spike-only) (§4)
- [x] Go/no-go for Phase 1 recorded — **GO** (oauth-spike.md, plan.md)
**Verification:**
- [x] Minted scoped key authenticates requests; session token rejected after logout — `x-api-key` 200 on search/albums after logout; old session 401 "Invalid user token"
**Dependencies:** Task 1 (list). **Files:** spike notes/scripts (throwaway). **Scope:** M.
**Findings:** No unauthed OAuth-enabled detection (`oauthButtonText` is constant) — handle authorize 400; wrong state → 500 "Failed to finish oauth"; v4 `/auth/code`+`/auth/exchange` not viable for MVP (absent v3.x, alpha v4, requires existing session). Real Authentik/Keycloak run remains Task 4 verification.

### Checkpoint: Phase 0
- [x] Permission list frozen, OAuth plumbing proven, open questions answered (Q4 deployment + Q5 old-key deletion remain for Phase 1/3 by design)
- [ ] Human reviews plan.md decisions before Phase 1

## Phase 1 — Companion auth server (AUTH repo)

## Task 3: Scope the existing password flow (quick win, independent)
**Description:** In AUTH `/username` (`app.js:63-69`), replace `permissions:["all"]`
(currently at `app.js:68`; old list commented out at `app.js:65-67`, key name fixed
`ImmichAndroidTV` at `app.js:64`) with the Task 1 list. Behaviour otherwise unchanged
(note: the handler never logs out the password session after minting — `app.js:58-85`;
adding logout there is optional hardening, not required for scoping).
**Acceptance criteria:**
- [x] Created keys carry exactly the canonical list — AUTH integration test asserts the
  `permissions` sent to `POST /api/api-keys` deep-equal the canonical 11, and a live
  Immich v3.4.2 login-by-phone smoke listed the minted key server-side with exactly those
  11 (`x-api-key` → 200 on `GET /albums`)
- [ ] Manual TV sign-in with such a key passes existing e2e sign-in scenarios — not run
  (no emulator/`adb` in the dev environment; Task 1 already verified this exact key
  against all 20 app routes)
**Verification:**
- [x] Integration test in AUTH repo (`test/password-flow.test.js`, `npm test` — new harness,
  Node built-in runner; covers happy path + invalid code) — 2/2 pass
- [x] Manual login-by-phone smoke against real Immich v3.4.2 (register-device → POST
  `/username` → poll `/config` once → second poll `NOT_FOUND` → key 200, deleted after)
**Dependencies:** Task 1. **Files:** AUTH `app.js`, `package.json` (test script), `test/` (**done**, uncommitted). **Scope:** XS.
**Implementation:** `permissions: ["all"]` + the commented-out old list replaced by a frozen
`TV_API_KEY_PERMISSIONS` constant in `app.js`. Behaviour otherwise unchanged (password
session still not logged out after mint — deferred hardening, see Task 5). Note:
`npm ci` fails on the existing lockfile (some tarballs pinned to a private Azure feed,
401); tests were run with `npm install --package-lock=false` (lockfile untouched).

## Task 4: OAuth completion endpoint in companion
**Description:** Add the phone-facing OAuth entry (per Task 2 decision): start/receive the
redirect for a device `code`, complete Immich `authorize`/`callback` (state+PKCE handled
per spike), appear at the same login page UX users know (email/link variants out of scope).
**Acceptance criteria:**
- [x] Phone browser session ends with an Immich session token held only in server memory —
  callback stored it in an in-memory-only `oauthSessions` map (180s TTL; superseded by
  Task 5, which keeps the token request-local through mint+logout); never rendered,
  persisted, or logged (integration test asserts a
  sentinel token appears in neither the page nor captured server output)
- [x] Invalid/expired `code` (180s TTL) renders the existing error page; no token/secret
  in logs — invalid-code and bad-state posts render `login-oauth` with "Invalid code! …"
  (bad state is rejected *before* calling Immich); expired code takes the same branch
  (integration-covered via the invalid-code path; no 180s wait in tests)
- [x] Redirect URI used is the documented https companion callback (admin-whitelistable) —
  `<COMPANION_PUBLIC_URL>/oauth/callback`, single fixed URI, documented in AUTH
  `README.md` (admin registers it at the IdP); falls back to the request host/proto
  (`x-forwarded-proto` honored) when the env var is unset
**Verification:**
- [x] AUTH integration test with stubbed Immich+IdP (`test/oauth-flow.test.js`:
  authorize→IdP 302→callback happy path asserting redirect URI, code-bound state and
  PKCE verifier↔challenge match; bad-state path; invalid code; OAuth-disabled message;
  token-leak assertions) — 5/5 pass, 7/7 incl. Task 3 tests
- [x] Manual run vs real Immich v3.4.2 + IdP from a (scripted) phone browser: companion
  `/oauth/start` 302 → mock-IdP login/consent → `/oauth/callback` success page;
  redirect URI at the IdP was exactly `http://localhost:5000/oauth/callback` locally
  (https in deployment). Real Authentik/Keycloak run remains a pre-release check
  (IdP used is upstream Immich's own `e2e-auth-server`, as in the Task 2 spike)
**Dependencies:** Task 2; parallel-safe with Task 6 TV model work once payload shape is frozen.
**Files:** AUTH `app.js`, `views/login-oauth.hbs` (+nav links in `views/login.hbs`/`views/login-username.hbs`), `README.md`, `test/oauth-flow.test.js` (**done**, uncommitted). **Scope:** L.
**Implementation (4a+4b):** `GET /oauth` entry page (code + Immich host form) →
`POST /oauth/start` validates the device code, generates state
(`<deviceCode>.<nonce>`) + PKCE verifier/challenge, calls Immich
`POST /oauth/authorize` server-to-server, parks `{host,state,codeVerifier,redirectUri}`
in `oauthPending` (in-memory, 180s), refreshes the device-code window once, and 302s
the phone to the IdP. Authorize 400 "OAuth is not enabled" → actionable phone-page
message (spike §3). `GET /oauth/callback` validates state + device-code liveness,
calls `POST /oauth/callback` with explicit `{url,state,codeVerifier}` and renders the
success message (Task 5 superseded the interim `oauthSessions` hand-off map: the token
now stays request-local in the callback handler through mint→cleanup→logout).
**TTL decision:** if the device code expires during a slow IdP login (MFA),
callback renders "Invalid code! … restart sign-in on the TV" and stores nothing — the
TV has already stopped polling that code, so completing would be wasted work.
Also: `PORT` env override added to `app.js` listen (parallel test files; deployment
flexibility). Minting/logout/config delivery is Task 5, which consumes
`oauthSessions` in this callback handler.

## Task 5: Mint scoped key, return secret+id via existing polling channel
**Description:** After callback: `POST /api/api-keys` with `{name:<unique per device>, permissions:<canonical>}`
using the session token (existing password flow authenticates the mint with the
`immich_access_token` cookie at `app.js:73` — Bearer header also works, spike-proven);
store `deviceCodes[code] = {host, apiKey:<secret>, keyId:<id>}` (extends the current
`{apiKey, host}` shape at `app.js:85`, which `GET /config/:code` returns and deletes at
`app.js:121-141`); `POST /api/auth/logout`;
`GET /config/:code` returns `{status, configuration:{host, apiKey:secret, keyId:id}}` and deletes the code (existing semantics).
**Acceptance criteria:**
- [x] Old stored key for the same device name/id is deleted after successful mint (no
  orphans on re-login) — after minting, the companion lists the account's keys with the
  session and deletes every other `ImmichAndroidTV*`-prefixed key (incl. the password
  flow's fixed-name `ImmichAndroidTV` keys); other apps' keys untouched; best-effort
  (cleanup failure never fails sign-in, and never runs before a successful mint).
  Note keys are per-Immich-user: cleanup covers the signing-in user's keys only
- [x] Session token never persisted/logged; logout called before responding to the
  phone — token stays request-local in the callback handler (Task 4's `oauthSessions`
  hand-off map removed as now unnecessary); logout is awaited after mint/cleanup and
  also after a failed mint, always before the phone page renders
- [x] Mint failure (403/OAuth disabled) → actionable error on phone page, no partial
  config stored — 403/network/no-secret → "Sign-in completed, but creating the TV API
  key failed. Please try again, or use manual API-key entry on the TV.", device code
  stays `NO_CONFIG`; OAuth-disabled is caught earlier at authorize (Task 4)
**Verification:**
- [x] AUTH tests (`test/oauth-flow.test.js`): mint+logout ordering asserted via stub
  call-order log (`callback < mint < listKeys < delete:* < logout`), config returned
  exactly once (second poll `NOT_FOUND`), mint body carries exactly the canonical 11
  under name `ImmichAndroidTV-<deviceCode>` minted with the session Bearer, nested
  v3.0.0 api-keys response shape parsed (`keyId` from `apiKey.id`), mint-failure test
  (logout still called, no cleanup, `NO_CONFIG`) — 8/8 AUTH tests pass incl. Task 3/4
- [x] Manual vs real Immich v3.4.2 + IdP (mock `e2e-auth-server`, OAuth user linked by
  email to the admin account): pre-existing `ImmichAndroidTV` key deleted by the flow
  (old secret → 401), new key listed server-side as `ImmichAndroidTV-<code>` with
  exactly the canonical 11, `x-api-key` → 200, config polled exactly once. Real
  Authentik/Keycloak run remains a pre-release check (as Task 4)
**Dependencies:** Task 4. **Files:** AUTH `app.js`, `README.md`, `test/oauth-flow.test.js` (**done**, uncommitted). **Scope:** M.
**Implementation:** in `GET /oauth/callback`, after the OAuth callback exchange:
`mintTvApiKey` (`POST /api/api-keys`, Bearer session, name `ImmichAndroidTV-<deviceCode>`,
canonical permissions; parses `id ?? apiKey.id`) → `deletePreviousTvApiKeys` (best-effort)
→ store `deviceCodes[code] = {host, apiKey:<secret>, keyId:<id>}` (existing one-shot
polling semantics unchanged) → `logoutSession` → render. Payload shape is now frozen
for Task 6: `{host, apiKey, keyId}` (password flow still sends `{apiKey, host}` —
`keyId` is optional on the TV side).

### Checkpoint: Phase 1
- [x] AUTH tests pass (8/8); manual phone-OAuth→key run works against real Immich v3.4.2 +
  IdP (mock `e2e-auth-server`; real Authentik/Keycloak still a pre-release check)
- [x] Existing password flow still works (Task 3) — no regression (password-flow tests green)

## Phase 2 — TV app (this repo)

## Task 6: Extend device-config model with keyId (TV)
**Description:** Add optional `keyId` to `DeviceConfig` (`api/service/ImmichAuthenticationService.kt:13`)
with a default for backward compatibility with deployed companion instances.
**Acceptance criteria:**
- [x] Old payload (no `keyId`) and new payload both parse; fixtures cover both —
  `DeviceConfig.keyId: String = ""`; explicit JSON null also folds to `""`
  (`ApiJson.coerceInputValues`), and unknown future fields are tolerated
  (`ignoreUnknownKeys`, both already configured on the shared `ApiJson`)
**Verification:**
- [x] Unit test with JSON fixtures: `DeviceConfigTest` (4 tests) against
  `fixtures/auth/device-config-with-key-id.json` (Task 5 OAuth shape) and
  `device-config-without-key-id.json` (deployed-companion shape), decoded with the
  production `ApiJson`; `./gradlew assembleDebug test detekt` BUILD SUCCESSFUL
**Dependencies:** Payload shape frozen in Task 5 (can start against fixture). **Files:** `ImmichAuthenticationService.kt`, `DeviceConfigTest.kt`, `fixtures/auth/*.json` (**done**, uncommitted). **Scope:** S.
**Implementation:** non-null `String` with `""` default (not `String?`) so Task 7 can
persist it directly into the planned `API_KEY_ID` pref whose default is also `""`
(empty = key not minted by this companion / unknown). No call-site changes yet —
`AuthByPhoneFragment` still ignores `keyId` (Task 7 wires persistence).

## Task 7: Persist key id alongside secret (TV)
**Description:** New plain string pref `API_KEY_ID` (key `"apiKeyId"`, default `""`) in
`shared/prefs/GeneralPrefs.kt`; save it in `AuthByPhoneFragment.validateConfig` next to the
existing `HOST_NAME`/`API_KEY` saves; clear it in `PreferenceManager.removeApiSettings()`;
manual sign-in (`AuthFragmentStep2.signIn`) clears it (key not minted by us ⇒ unknown id).
**Acceptance criteria:**
- [x] Pref round-trip + contract test (`PreferencesContractTest`) for the new stable key —
  `API_KEY_ID.key() == "apiKeyId"` pinned in `preservesShippedPreferenceKeys`; Robolectric
  round-trip asserts default `""`, save/get, and plain (unencrypted) storage
- [x] Phone success path stores secret **and** id; manual path stores neither id —
  `AuthByPhoneFragment.validateConfig` saves `API_KEY` + `API_KEY_ID`
  (`config.configuration.keyId`); manual `AuthFragmentStep2.signIn` clears `API_KEY_ID`
  (manually entered key ⇒ unknown id). Same invariant applied to the other two
  credential-overwrite paths found by grep: demo sign-in (`AuthFragmentStep1`) and the
  debug e2e launch extras (`MainActivity`) also clear it, and
  `PreferenceManager.removeApiSettings()` clears it too. (Fragment-level UI tests for
  the one-line saves don't exist for these Leanback fragments; the pref contract +
  round-trip above cover the persistence itself, wiring is by inspection.)
- [x] No session-token storage introduced anywhere — grep audit: zero
  `accessToken`/`sessionToken` references in `app/src/main` or `mediaslider` sources
**Verification:**
- [x] `./gradlew assembleDebug test detekt` BUILD SUCCESSFUL; targeted prefs tests
  (JVM contract 3/3 + Robolectric round-trip 1/1) pass
**Dependencies:** Task 6. **Files:** `GeneralPrefs.kt`, `PreferenceManager.kt`, `AuthByPhoneFragment.kt`, `AuthFragmentStep2.kt`, `Pref.kt` (StringPref title/summary defaults), tests (**done**, uncommitted). **Scope:** M.
**Implementation:** `API_KEY_ID` is a plain `StringPref` (default `""`, key `"apiKeyId"`),
internal only (not in any settings screen); stored plain like `HOST_NAME`, not encrypted
like `API_KEY` — an id alone cannot authenticate. `StringPref` title/summary res params
now default to `0` (matching `StringSetPref`/base `Pref`), so internal string prefs need
no dummy strings. Invariant going forward: `API_KEY_ID` always describes the currently stored `API_KEY`; any path that overwrites `API_KEY` from a non-companion source must clear it.

## Task 8: Sign-in chooser + strings (TV)
**Description:** Add "Sign in by phone (OAuth)" affordance: reuse the existing phone QR screen
(flow already polls `config/{code}`), relabel/clarify that it now completes OAuth on the phone;
keep manual + demo options. All user-facing text via `res/values/strings.xml` (`auth_*` keys),
mirroring existing `auth_sign_in_by_phone*` entries.
**Acceptance criteria:**
- [x] D-pad-only usable choice on `AuthFragmentStep1`; visible focus state — the Leanback
  guided-step chooser was already D-pad native; the phone option is relabelled
  "Sign in by phone (OAuth)". The QR screen previously had *no* focusable element; it now
  has a single focusable manual-fallback `Button` using the existing
  `ErrorActionButton` style (state-list background/text: white when focused).
  Verified on a real MiBox4 (192.168.213.45): D-pad DOWN moves focus to the OAuth
  option, CENTER selects it, RIGHT focuses Continue, CENTER opens the QR screen;
  DOWN focuses the fallback button (white pill, dark text) and CENTER returns to
  the chooser
- [x] OAuth-disabled/server-error states show actionable message and offer manual
  fallback — server-side states are handled on the phone page by the companion
  (Tasks 4/5: "OAuth is not enabled…", mint-failure message). TV side: QR screen gains
  the "Use manual API-key entry instead" button (navigates to the chooser, from where
  API-key sign-in is one choice away), an OAuth hint line under the title, and the
  timeout message now says to go back and choose 'Sign in by API key' if OAuth is
  disabled on the server (timeout still recreates the QR, as before)
- [x] Screenshots (chooser + QR) attached per AGENTS.md `pr-screenshots` process —
  captured on the MiBox4 and pushed to `pr-screenshots` branch, folder `main/`:
  `signin-chooser-oauth.png`, `signin-chooser-oauth-focused.png`,
  `signin-by-phone-qr.png`, `signin-by-phone-qr-button-focused.png`
  (blob URLs: `https://github.com/adolf94/Immich-Android-TV/blob/pr-screenshots/main/<file>?raw=true`)
**Verification:**
- [x] `./gradlew assembleDebug test detekt` BUILD SUCCESSFUL
- [x] Manual run on a real TV (MiBox4, Android 12, `192.168.213.45` via adb): debug APK
  installed, chooser shows "Sign in by phone (OAuth)" with the new description, QR
  screen renders a real QR (local companion at `192.168.213.20:5000`) with the OAuth
  hint and manual-entry button, button focus state visible, activating it returns to
  the chooser. (An earlier emulator attempt was stopped at the user's direction and
  its process killed; all verification above is from the physical TV.)
**Dependencies:** Tasks 6–7. **Files:** `res/values/strings.xml`, `res/layout/fragment_auth_by_phone.xml`, `auth/AuthByPhoneFragment.kt` (**done**, uncommitted; no `AuthFragmentStep1.kt` change needed beyond existing strings). **Scope:** M.
**Implementation:** all user-facing text via `auth_*`/`auth_by_phone_*` keys in
`values/strings.xml` (translations in `values-*` untouched — they keep the prior
wording until re-translated, they do not break). No navigation-graph change: the
fallback button uses the existing global action to the chooser
(`action_global_signInFragment`, popUpTo the QR destination inclusive).

### Checkpoint: Phase 2
- [x] `./gradlew assembleDebug test detekt` green
- [x] Phone-OAuth sign-in lands on Home with a scoped key; manual sign-in
  regression-checked — full end-to-end run on the MiBox4 (192.168.213.45): TV QR →
  companion OAuth (IdP login driven from the host) → scoped key minted → TV polled
  config → landed on Home ("Tonight"); on-device prefs verified via `run-as`:
  `hostName` set, `apiKeyId` non-empty UUID, `apiKey` stored encrypted (`v1:` prefix).
  Screenshot `main/signin-oauth-home.png` pushed to `pr-screenshots`. Manual-entry
  path unchanged (covered by unit tests; chooser regression-checked on device in
  Task 8). IdP was upstream's mock `e2e-auth-server`, not a real Authentik/Keycloak

## Phase 3 — Hardening & docs

## Task 9: Key lifecycle details (AUTH+TV)
**Description:** Unique key naming (`ImmichAndroidTV-<model>-<suffix>`), delete-previous-key on
re-mint (Task 5), and TV-side handling if a previously stored key was revoked server-side
(401 ⇒ clear `API_KEY`+`API_KEY_ID` ⇒ back to sign-in).
**Acceptance criteria:**
- [x] Re-signing-in twice leaves exactly one live minted key for the device — keys are
  named `ImmichAndroidTV-<model>-<deviceCode>` (TV reports `Build.MODEL` via the new
  `RegisterDeviceRequest.deviceModel` body at `register-device`; companion sanitizes
  it, falls back to `TV`; old companions ignore the body). Delete-previous-key cleanup
  (Task 5) matches the shared `ImmichAndroidTV` prefix, so re-minting deletes earlier
  keys including old-naming ones. Verified on the MiBox4: two consecutive sign-ins →
  server-side list for the OAuth user shows exactly one key,
  `ImmichAndroidTV-MIBOX4-<code2>`, with exactly the canonical 11 permissions
- [x] Revoked-key startup path lands on sign-in chooser, not a broken Home — when the
  Home load fails with HTTP 401, `HomeViewModel` clears `API_KEY`+`API_KEY_ID` (host
  kept for manual-entry prefill) and flags `sessionRevoked`; `HomeFragment` navigates
  to the global sign-in chooser. Verified on the MiBox4: sole key deleted server-side →
  relaunch → credentials cleared (checked via `run-as`) → chooser shown
  (`main/signin-revoked-key-chooser.png` on `pr-screenshots`)
**Verification:**
- [x] AUTH tests: dynamic stub key-store with `re-signing-in twice leaves exactly one
  live companion key` (other apps' keys untouched) + model-sanitized naming asserted
  in happy-path and password-flow tests — 9/9 AUTH tests pass. TV: `ApiUtilTest`
  unauthorized-detector cases + `HomeViewModelTest` clear-on-401 / keep-on-other-error
  — `./gradlew assembleDebug test detekt` BUILD SUCCESSFUL
**Dependencies:** Tasks 5, 7. **Scope:** M.
**Implementation:** AUTH: `deviceModels` map (separate from `deviceCodes` — its
`{}`-means-pending shape for `/config` is load-bearing), `sanitizeDeviceModel` /
`tvApiKeyName` helpers used by both OAuth and password mints. TV: 401 detection
centralized in `ApiUtil.isUnauthorizedError` (both rendered forms in
`executeAPICall` errors); clearing is guarded by the API key captured at load start
so a stale 401 can't wipe freshly re-signed-in credentials. Known scope limit:
cleanup is per Immich account (a second TV signing in deletes the first TV's key) —
unchanged from Task 5; per-device scoping would need a stable device id in the
register-device protocol.

## Task 10: E2E coverage (TV)
**Description:** Extend `e2e/features/sign_in.feature`: stubbed-companion OAuth scenario
(API-level phone completion → TV lands Home → assets load with scoped key). Real-IdP coverage
stays manual. Existing manual-entry scenarios unchanged.
**Acceptance criteria:**
- [x] New scenario green in e2e harness (no emulator conflict per AGENTS.md) — ran on the
  real MiBox4 via `E2E_UDID=192.168.213.45:5555` (no emulator/Appium was active; the
  earlier spike stack on :22830 was torn down first). All 4 sign-in scenarios pass
  (3 pre-existing manual-entry + 1 new OAuth)
- [x] Scenario exercises a read endpoint with the scoped key, proving the permission
  list suffices for Home load — TV lands on Home with the minted key, and the harness
  asserts the minted key's permissions == canonical 11 and that `GET /albums` with it
  sees the seeded album
**Implementation:** stub companion in the harness (`e2e/support/companion.ts`): real
TV-facing contract (`POST /register-device` incl. `deviceModel`, `GET /config/:code`
one-shot SUCCESS), but phone completion is API-level — `POST /complete` mints a real
scoped key on the e2e Immich (admin session standing in for the OAuth session),
deletes previous `ImmichAndroidTV*` keys, and serves `{host, apiKey, keyId}` to the
TV's poll. OAuth authorize/callback plumbing stays covered by AUTH integration tests.
**Dependencies:** Task 8. **Files:** `e2e/features/sign_in.feature`, `e2e/steps/sign_in.steps.ts`, `e2e/support/companion.ts` (new), `e2e/support/hooks.ts`, `e2e/support/world.ts`, `e2e/e2e.config.ts`, `.github/workflows/android_e2e.yml` (**done**, uncommitted). **Scope:** M.
**Wiring:** new `companion` stack port (base 22840/slot, `deviceReversePort 2284`);
e2e builds bake `authentication_url=http://localhost:2284/` into `strings-other.xml`
(config generates it locally, CI workflow patches it before its APK build — the
runner's reused-APK path would otherwise keep the example placeholder).
**Verification:** `npm run typecheck` clean; `npm run test:dry` 52 scenarios defined;
single-scenario run green after fixing an eager-body-read bug in the new step;
full `sign_in.feature` run: 4/4 passed on the MiBox4.

## Task 11: Docs & README
**Description:** Update `README.md` (sign-in methods, required-permissions section now points to
the canonical list as source of truth, OAuth admin setup: enable OAuth in Immich, register the
companion https redirect URI, `authentication_url` build-time value), `app/strings_other.xml.example`
comment, and this plan (mark phases done).
**Acceptance criteria:**
- [x] README permissions list generated-from/matching the frozen constant (note the sync
  mechanism) — kept by hand from permission-audit.md (source of truth), with all copies
  named in the README sync note (AUTH `TV_API_KEY_PERMISSIONS`, e2e stub
  `CANONICAL_PERMISSIONS`). Script-verified all four lists identical (11 each)
- [x] Admin setup steps sufficient for a fresh Authentik+Immich+companion+TV install —
  README "Signing in" section: enable OAuth in Immich → register
  `https://<companion-host>/oauth/callback` at the IdP → deploy companion (Docker, `API_KEY`,
  `COMPANION_PUBLIC_URL`, HTTPS) → build TV with `authentication_url` (trailing slash) +
  matching `api_key`; plus fallback paths (password-by-phone caveats, manual key, demo) and
  revoked-key behavior. `strings_other.xml.example` comment carries the same essentials at
  the point of configuration (placeholder value unchanged — e2e/CI patching depends on it)
**Dependencies:** Tasks 1, 10. **Scope:** S.
**Implementation:** README gains the "Signing in" section and sync note, the features table
row is relabelled OAuth, and the build-steps filename typo (`strings_other.xml` →
`strings-other.xml`) is fixed. plan.md gains an Implementation status section (Phases 0–2
done, Phase 3 in progress, Task 12 outstanding, real-IdP run outstanding), the as-implemented
note on decision 4 (prefix cleanup trade-off), and open questions 4–5 resolved/addressed.
**Files:** `README.md`, `app/strings_other.xml.example`, `plan.md`, this file (**done**, uncommitted).

## Task 12: Migrate favorite toggle PUT → PATCH (TV) — found by Task 1
**Description:** Server v4 removes `PUT /assets/{id}` (PATCH remains, same `asset.update`
permission). Change `ApiService.updateAsset` to `@PATCH`, after confirming PATCH exists on
the oldest supported server (v3.0.0 spec lists PUT as deprecated-with-PATCH-replacement).
**Acceptance criteria:**
- [x] Favorite toggle works on v3.0.0 and current server — `ApiService.updateAsset` is now
  `@PATCH`, with `ApiClient.updateFavorite` falling back to the legacy `@PUT` variant only
  on a 404 response. **Spec caveat found during implementation:** the OpenAPI specs hide
  PATCH on v3 (it is `@ApiExcludeEndpoint`), but the v3.0.0 server *source* has
  `@Patch(':id')` with the identical handler, and live v3.4.2 PATCH toggles `isFavorite`
  (200). On main (v4) PATCH is the documented route and PUT is the excluded fallback —
  hence PATCH-first ordering. Minimum supported server therefore stays **v3.0.0**; no
  README compatibility change needed
- [x] README compatibility note updated if minimum version changes — not applicable:
  minimum version unchanged (v3.0.0), verified above
**Verification:**
- [x] `./gradlew assembleDebug test detekt` BUILD SUCCESSFUL; contract tests cover both
  branches (`updateFavoriteUsesPatchWhenServerSupportsIt`, v3 test now expects
  PATCH→404→PUT fallback); `ApiUtil.errorStatusCode` unit-tested (401/404 forms)
- [x] Manual favorite toggle on a real MiBox4 (no emulator) against Immich v3.4.2 with a
  canonical-scoped key: slider heart button → "Added to favorites" toast, server-side
  `isFavorite=true` confirmed via API with both session and scoped key
  (screenshot `main/favorite-toggle-added.png` on `pr-screenshots`)
**Dependencies:** None (independent of OAuth work; do before claiming v4 support).
**Files:** `api/service/ApiService.kt`, `api/ApiClient.kt`, `api/util/ApiUtil.kt`, contract/unit tests (**done**, uncommitted). **Scope:** XS.
**Implementation note:** the Task 9 detector was generalized in the same change —
`ApiUtil.isUnauthorizedError`/`isNotFoundError` replaced by one
`errorStatusCode()` + `STATUS_UNAUTHORIZED`/`STATUS_NOT_FOUND` constants (detekt
TooManyFunctions/MagicNumber), callers updated.

### Checkpoint: Complete
- [ ] `./gradlew assembleDebug test detekt` + e2e green; AUTH repo tests green
- [ ] Manual TV run with real Immich+IdP; before/after screenshots on `pr-screenshots` branch
- [ ] Human review: plan.md status updated, PR(s) link tasks above

## Explicitly deferred / out of scope

- Storing session tokens or Bearer auth in the TV (see plan Alternatives).
- TV-browser OAuth and direct-IdP flows.
- v4 auth-code exchange simplification (`POST /auth/code` + `/auth/exchange`) — revisit after MVP.
- Multiple accounts. Removing the companion password flow.
