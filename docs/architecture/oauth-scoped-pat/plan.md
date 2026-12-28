# Implementation Plan: OAuth sign-in that mints a scoped API key (PAT)

> Companion task list: [tasks.md](tasks.md). This plan covers the TV app in this repo **and**
> the separate companion auth server ([giejay/Immich-Android-TV-Authentication](https://github.com/giejay/Immich-Android-TV-Authentication),
> referenced from [README.md](../../../README.md) and `app/strings_other.xml.example`).

## Implementation status

- **Phase 0 (Tasks 1–2): done** — permission audit ([permission-audit.md](permission-audit.md)),
  OAuth plumbing spike ([oauth-spike.md](oauth-spike.md), GO verdict).
- **Phase 1 (Tasks 3–5): done** — companion scopes the password flow, completes OAuth
  server-to-server, mints the scoped key (`ImmichAndroidTV-<model>-<code>`), deletes previous
  companion keys, logs the session out, and returns `{host, apiKey, keyId}` over the existing
  polling channel.
- **Phase 2 (Tasks 6–8): done** — TV parses/stores `keyId`, chooser relabelled
  "Sign in by phone (OAuth)" with a manual-entry fallback on the QR screen; verified
  end-to-end on a MiBox4 (QR → OAuth → Home; revoked key → chooser).
- **Phase 3 (Tasks 9–12): done** — key lifecycle (Task 9), e2e OAuth scenario (Task 10),
  docs (Task 11), and PUT→PATCH with PUT fallback (Task 12; PATCH exists on v3.0.0+ despite
  being excluded from the OpenAPI spec, verified in server source and live on v3.4.2).
  The decision-4 deviation below was accepted during implementation (see Tasks 5/9); a real
  Authentik/Keycloak manual run remains outstanding (all live runs used upstream's mock
  `e2e-auth-server` IdP), as do commits/PRs for both repos.

## Overview

Today the TV app authenticates with a long-lived Immich API key entered manually
(`AuthFragmentStep2`) or delivered by the companion auth server after a password login
(`AuthByPhoneFragment`, which currently creates the key with permission `["all"]`).

New flow: the user signs in **with OAuth** (via their phone browser, through Immich's own
OAuth endpoints against the server's configured IdP). That yields a transient Immich session
token, which is used **once** to create a scoped, read-mostly API key. Only that API key
secret is stored on the TV (encrypted, as today). The session token is never persisted;
the session is logged out immediately after the key is minted.

Runtime behavior of the app is unchanged: every call still authenticates with `x-api-key`
(`ApiClientFactory.kt`), so no Bearer-token migration, no expiry handling, and no changes to
Glide/ExoPlayer/screensaver call sites are needed.

## Goals

- Sign in by phone with the user's existing IdP account (works when Immich password login is
  disabled, or the user has no Immich password — OAuth-only accounts).
- The TV holds a **scoped, revocable, rotatable** credential instead of a full session token
  or an `["all"]` key.
- No session token stored on the TV; no password handled by the companion server in this flow.
- Manual server+API-key entry (`AuthFragmentStep2`) and demo mode remain as fallbacks.

## Non-goals

- Multiple accounts / account switching (app remains single-account; see `HOST_NAME`/`API_KEY`
  prefs in `shared/prefs/GeneralPrefs.kt`).
- Storing an OAuth session/access token on the TV and sending `Authorization: Bearer …`.
- Talking to the IdP directly from the TV app (Immich's OAuth is server-mediated with a
  confidential client; the Immich API does not accept raw IdP tokens).
- Removing the password-based companion flow in the same change (see Phase 1 quick win).
- A browser/WebView/Custom-Tab OAuth on the TV itself (TVs generally have no browser).

## Current state (verified against this codebase)

| Piece | Location |
|---|---|
| Sign-in chooser (API key / phone / demo) | `auth/AuthFragmentStep1.kt:41-100` |
| Manual server+key form, saves `HOST_NAME`+`API_KEY` | `auth/AuthFragmentStep2.kt:57-156` |
| Phone flow: register code, QR, poll config, save `host`+`apiKey` | `auth/AuthByPhoneFragment.kt:46-126` |
| Companion client (Retrofit, `authentication_url` base) | `api/AuthenticationClient.kt:16-49` |
| Companion endpoints `POST register-device`, `GET config/{code}` | `api/service/ImmichAuthenticationService.kt:18-24` |
| Credential storage (single pair, encrypted at rest) | `shared/prefs/GeneralPrefs.kt:25-58`, `security/ApiKeyCipher.kt` (AndroidKeyStore AES-GCM) |
| Logged-in gate | `shared/prefs/AppPreferences.kt:26-37`, `MainActivity.kt:175-186` |
| Runtime auth: `x-api-key` interceptor | `api/ApiClientFactory.kt:11-33` |
| Companion server (external repo) | `POST /register-device`, `GET /config/:code`, `POST /username` (password login → creates key with `["all"]`), codes expire after 180s |

## Target flow

```
TV (AuthByPhone-style fragment)          Companion auth server                 Immich                IdP
  │  POST /register-device ───────────────►│                                      │                   │
  │◄── { code } ───────────────────────────│  deviceCodes[code] = {} (180s TTL)   │                   │
  │  QR: <companion>/oauth?code=…          │                                      │                   │
  │  poll GET /config/{code} ─────────────►│                                      │                   │
  │                                        │  phone opens QR ──► GET /oauth?code  │                   │
  │                                        │  POST /api/oauth/authorize ─────────►│── authorize ─────►│
  │                                        │                                      │    user logs in   │
  │                                        │◄── redirect w/ code ─────────────────│◄──────────────────│
  │                                        │  POST /api/oauth/callback ──────────►│                   │
  │                                        │◄── { accessToken (session) } ────────│                   │
  │                                        │  POST /api/api-keys ────────────────►│                   │
  │                                        │    {name, permissions:[scoped]}      │                   │
  │                                        │◄── { secret, id } ───────────────────│                   │
  │                                        │  POST /api/auth/logout ─────────────►│  (session killed) │
  │◄── { status:SUCCESS, configuration:    │  deviceCodes[code]={host,secret,id}  │                   │
  │      {host, apiKey:secret, keyId} } ───│                                      │                   │
  │  save HOST_NAME + API_KEY(secret)      │                                      │                   │
  │  + API_KEY_ID(id), go home             │                                      │                   │
```

Exact placement was resolved by the Task 2 spike — see [oauth-spike.md](oauth-spike.md):
the **companion** calls authorize/callback server-to-server with caller-supplied
`state`/`codeChallenge` (authorize) and explicit `state`/`codeVerifier` (callback), so **no
cookies are needed**; the companion holds state/PKCE in memory keyed by device code
(bound via the `state` value), and the single redirect URI registered at the IdP is the
companion's https callback. Verified end-to-end (authorize→IdP→callback→mint→logout→key
works, session dead) on Immich v3.0.0 and v3.4.2.

## Architecture decisions

1. **Mint PAT via Immich, store only the PAT.** Session token lives only in memory of the
   party completing OAuth, is never written to TV storage, logs, or the companion's persisted
   state, and is invalidated with `POST /api/auth/logout` right after key creation.
2. **Runtime auth unchanged.** Stored secret goes into the existing `API_KEY` pref
   (encrypted via `ApiKeyCipher`), so `ApiClientFactory`, Glide (`CustomGlideModule`),
   ExoPlayer headers, screensaver service, and `?apiKey=` URLs keep working untouched.
3. **Store the key `id` too** (new non-secret `API_KEY_ID` string pref, default `""`). The
   secret is returned only once and cannot be re-fetched; the id enables cleanup on re-sign-in
   and future rotate/revoke. It is not a credential and needs no encryption.
4. **Unique key name per device**, e.g. `ImmichAndroidTV-<model>-<short-random>`, generated at
   mint time and stored with the id. Re-sign-in deletes/rotates the previously stored id
   instead of orphaning keys; never delete keys by name prefix alone (could match a user's
   manually created keys).
   *As implemented (Tasks 5/9):* the suffix is the per-sign-in device code (ephemeral, so it
   is not a stable device identity) and cleanup deletes keys matching the companion-specific
   `ImmichAndroidTV` name prefix for the signing-in account — apart from the new key — rather
   than only the previously stored id. The prefix is ours alone (manually created keys are
   named by users in the Immich UI), so this cannot match user-created keys; the accepted
   trade-off is that a second TV on the same account deletes the first TV's companion key.
   The stored `keyId` is still recorded for future per-key operations.
5. **Permission list is code, not prose.** One canonical list (single source of truth in the
   companion server, mirrored in a TV-app constant + test fixture) derived from an audit of
   every endpoint the app calls — Retrofit (`api/service/ApiService.kt`), Glide/ExoPlayer file
   URLs (thumbnails, originals, video playback), and `PUT assets/{id}` (favorite toggle,
   `ApiService.kt:56`, used by `slider/FavoriteService.kt`). **Done in Task 1** — see
   [permission-audit.md](permission-audit.md): 11 permissions, identical across server
   v3.0.0/v3.4.2/main, live-verified; `asset.update` decided IN (sole write permission, for
   the favorite toggle). Finding: `PUT /assets/{id}` is removed in server v4 (PATCH only) —
   tracked as Task 12 in tasks.md.
6. **Scope the existing password flow too** (independent quick win, Phase 1): replace
   `["all"]` with the same canonical list in the companion's `/username` handler.
7. **Fallbacks stay.** Manual key entry and demo mode are untouched. If OAuth is not enabled
   on the user's Immich server, the flow must fail with an actionable message and the user
   falls back to manual entry. Detecting "OAuth enabled" upfront (public server config) vs
   handling `authorize` errors is the mechanism (Task 2 spike: no unauthed flag exists;
   `oauthButtonText` is constant — see oauth-spike.md §3).
8. **Contract extension is additive.** `DeviceConfig` gains optional `keyId` (and the secret
   keeps travelling in the existing `apiKey` field), so old/new companion and TV builds
   interoperate during rollout. Unknown/missing `keyId` ⇒ treated as `""`.

## Alternatives considered

| Alternative | Verdict |
|---|---|
| Store OAuth session token on TV, send `Bearer` | Rejected: full-privilege credential, expires/revocable, forces header changes at every `x-api-key` site |
| TV talks directly to IdP (own OIDC client) | Rejected: Immich API doesn't accept IdP tokens; IdP client is confidential/server-side |
| TV browser/Custom Tab OAuth | Rejected for MVP: Android TVs generally have no browser; D-pad-unfriendly |
| Immich v4 app-login code (`POST /auth/code` + `POST /auth/exchange`, PKCE) so TV mints its own PAT | **Evaluated in Task 2 spike: not viable for MVP.** Absent on v3.x (404 verified), alpha on v4, and `createCode` requires an existing session — it cannot replace the OAuth callback, only hand a code from an already-authenticated party. Revisit post-v4-stable |
| Keep companion password flow as the only phone path | Kept as fallback; it cannot serve OAuth-only accounts and handles passwords on a third-party server |

## Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| Session token transits the companion server (full-account credential, briefly) | High | HTTPS-only; memory-only handling; never log/persist; 180s code TTL (existing); logout immediately after mint; Phase-2 auth-code exchange removes the companion from the token path |
| Permission list incomplete ⇒ runtime 403s on some screens | High | Task 1 audit per endpoint; scoped-key smoke test exercising every `ApiService` endpoint + playback + favorite in e2e/manual TV pass before merge |
| Permission names differ across Immich server versions | Medium | Resolved: names identical v3.0.0–main (Task 1); min version v3.0.0 spike-proven incl. api-keys response-shape difference (spike §4) |
| OAuth state/PKCE cookie plumbing in server-to-server authorize→callback | Medium | **Resolved (Task 2):** no cookies needed — companion supplies state/PKCE explicitly in both DTOs (spike-proven on v3.0.0/v3.4.2) |
| Orphaned keys accumulate on re-sign-in/reinstall | Low | Store `keyId`, delete previous key after successful mint; unique per-device key name |
| IdP redirect-URI restrictions (`app.immich:///oauth-callback` rejected by some IdPs) | Medium | Use https companion callback URI (whitelisted once by admin) or Immich's `/api/oauth/mobile-redirect` override; document admin setup |
| User's IdP/Immich has OAuth disabled | Low | Actionable error + manual-entry fallback; detection = authorize `400 OAuth is not enabled` (spike §3) |

## Open questions (resolve in Phase 0)

1. ~~Who calls `authorize`/`callback` — companion server (storing state/codeVerifier per device
   code) or the phone browser (JS-mediated), and which redirect URI is registered?~~
   **Resolved by Task 2:** companion server-to-server with explicit state/PKCE (no cookies),
   state bound to device code; register the companion https callback at the IdP.
   See [oauth-spike.md](oauth-spike.md) §1–2.
2. ~~Minimum supported Immich server version; canonical permission list for that range
   (including whether favorite-toggle write access is in scope for a "scoped" TV key).~~
   **Resolved by Task 1:** supported range is v3.0.0+ (`README.md:15`); the canonical list is
   identical across v3.0.0/v3.4.2/main and `asset.update` is IN — see permission-audit.md.
3. ~~Is there a public/unauthed way to detect "OAuth enabled" on a server before starting?~~
   **Resolved by Task 2:** No — `/server/config`'s `oauthButtonText` is `'Login with OAuth'`
   whether enabled or not. Attempt authorize and handle `400 "OAuth is not enabled"`.
   See oauth-spike.md §3.
4. Companion deployment: maintainer-hosted instance (existing `authentication_url` build-time
   value) vs self-hosted — docs must state which, and that the session token transits it.
   **Addressed by Task 11:** README's "Signing in" section documents self-hosting (Docker,
   `API_KEY`, `COMPANION_PUBLIC_URL`, HTTPS) and states the session token transits the
   companion briefly; which instance a deployment uses remains the operator's choice via the
   build-time `authentication_url`.
5. ~~Should re-sign-in also *delete the old stored key server-side* (needs the session, do it at
   mint time), or leave revocation to the user in Immich web UI?~~
   **Resolved by Tasks 5/9:** delete at mint time, by companion name prefix for the signing-in
   account (see decision 4 note). Revoking the *current* key server-side is handled TV-side:
   the next Home load 401s, credentials are cleared, and the chooser returns.

## Verification strategy

- Unit: config parsing fixtures (old/new companion payloads), `API_KEY_ID` pref contract,
  `validateConfig` saves secret+id, permission-list constant matches fixture.
- Contract: MockWebServer stand-in Immich for key creation is companion-side; TV side tests
  the polling payload via existing Robolectric/fragment tests.
- E2E: extend `e2e/features/sign_in.feature` with a stubbed-companion OAuth scenario
  (phone step simulated at API level); manual-entry scenarios must keep passing.
  Real-IdP run is manual-only (Authentik/Keycloak + Immich in Docker).
- Every PR: `./gradlew assembleDebug test detekt`; screenshots of the new sign-in option and
  QR screen to the `pr-screenshots` branch per [AGENTS.md](../../../AGENTS.md); emulator use
  subject to the no-other-emulator rule in AGENTS.md.
