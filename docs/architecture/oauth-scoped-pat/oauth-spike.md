# OAuth Spike (Task 2): authorize→callback→mint→logout plumbing

Result of Task 2 in [tasks.md](tasks.md). Method: disposable Immich + upstream's own mock IdP
(`@immich/e2e-auth-server`, `oidc-provider`, from immich-app/immich `packages/e2e-auth-server`)
driven by a python script playing **companion server** and **phone browser**. Verified on
**Immich v3.4.2** (e2e-pinned) and **Immich v3.0.0** (oldest supported, `README.md:15`).
Not yet verified against a real Authentik/Keycloak — that manual run is Task 4's verification;
upstream Immich itself e2e-tests OAuth against this same mock IdP, so protocol behaviour is
representative.

**Verdict: GO for Phase 1**, with Variant A below as the companion design.

## Proven flow (both Immich versions)

```
companion:  state = random; verifier = random; challenge = S256(verifier)
companion → Immich  POST /api/oauth/authorize
            {redirectUri: "<companion https>/oauth/callback", state, codeChallenge: challenge}
          ← 201 {url: "<idp>/auth?client_id=…&redirect_uri=<companion>&state=…&code_challenge=…&code_challenge_method=S256&response_type=code&scope=openid email profile"}
phone:      GET url → IdP login/consent (human) → 303 redirect to companion callback
          → http://companion.invalid/oauth/callback?code=…&state=…&iss=…
companion → Immich  POST /api/oauth/callback
            {url: "<full callback URL>", state, codeVerifier: verifier}     (no Cookie header)
          ← 201 {accessToken: <session>, userId, userEmail, …}
companion → Immich  POST /api/api-keys   Authorization: Bearer <session>
            {name: "ImmichAndroidTV-…", permissions: [frozen 11 from permission-audit.md]}
          ← 201 {secret, …}
companion → Immich  POST /api/auth/logout  Authorization: Bearer <session>   ← 200 {successful:true}
verify:     old session token → 401 "Invalid user token";  x-api-key=<secret> → 200 (search, albums)
```

## Decisions

### 1. Companion calls authorize/callback; phone browser only visits the IdP
The companion generates `state`+PKCE verifier, calls `POST /oauth/authorize` with them
explicitly (`OAuthConfigDto{redirectUri,state,codeChallenge}`), redirects the phone to the
returned IdP URL, receives the IdP redirect itself, then calls `POST /oauth/callback` with
explicit `{url,state,codeVerifier}`. **No cookies are needed server-to-server** — proven:
Variant A completed with no `Cookie` header on callback (Immich prefers DTO fields over
cookies; `auth.service.ts` `callback()`: `dto.state ?? cookie`, `dto.codeVerifier ?? cookie`).
A cookie-forwarding variant also works (tested) but is strictly more fragile — rejected.

- **Who holds state/PKCE:** companion, in memory only, keyed by the device `code`
  (bind them via the `state` value, e.g. `state = <deviceCode>.<nonce>`, since the IdP
  redirect URI must be a fixed registered string — see §2). Discard after callback/expiry.
- The session token exists only in companion memory between callback and logout; never
  persisted or logged (plan decision 1 stands).

### 2. Redirect URI to register at the IdP: the companion's https callback
`redirectUri` is passed through to the IdP's `redirect_uri` parameter verbatim, so the user
(admin) registers **one** URI per IdP client: `https://<companion-host>/oauth/callback`.
Alternatives rejected: `app.immich:///oauth-callback` (phone browser cannot deliver it to the
companion; only useful with Immich's mobile-override + a custom-tab app) and per-device-code
query variants (IdP exact-match would reject them — hence state-binding in §1).
The Immich server host is **not** known until the user enters it on the companion page
(TV doesn't know it either — that's what sign-in discovers), so the companion page must
collect the server URL first, then call authorize.

### 3. Detecting "OAuth disabled": there is no public flag — attempt and handle 400
- `GET /server/config` (unauthenticated) returns `oauthButtonText: "Login with OAuth"`
  **both when OAuth is disabled and enabled** (default text, not a flag). Do not use it.
- `POST /oauth/authorize` with OAuth disabled → `400 {"message":"OAuth is not enabled"}`.
  Companion action: show actionable error on the phone page ("OAuth is not enabled on this
  server — ask the admin to enable it, or use manual API-key entry on the TV").
- Wrong-host/version failures surface as connection errors/404 on authorize; same treatment.

### 4. Minimum supported version: v3.0.0 confirmed; two response-shape differences
Full authorize→callback→mint→logout→verify ran on v3.0.0 and v3.4.2. Version differences
found (companion must tolerate):
- `POST /api/api-keys` response: v3.0.0 `{secret, apiKey:{id,…}}` (id nested);
  v3.4.2 flat `{id, secret, apiKey:{…}}`. Parse `key.id ?? key.apiKey.id`. (The nested
  `apiKey` object is present in both — existing AUTH code already reads
  `apiKeyResponse.apiKey.name`/`apiKeyResponse.secret`, `app.js:85-87`, so that pattern
  is safe across versions.)
- Authorize `Set-Cookie` handling with explicit state/challenge differs (v3.0.0 sets
  `immich_oauth_state` to the supplied state and verifier to `j:null`); irrelevant under
  Variant A since DTO fields take precedence — another reason to prefer A.
- Admin config endpoint `/system-config` (v3.0.0) vs `/admin/config` (v3.4.2) — only affects
  spike setup; the companion needs no admin endpoints.
Permission names: no differences (Task 1 already verified v3.0.0/v3.4.2/main identical).

### 5. v4 app-login code (`POST /auth/code` + `/auth/exchange`): NOT viable for MVP
- Absent on v3.x (404 on v3.0.0 and v3.4.2 — spike-verified); present only on `main`
  (4.0.0-rc.0) marked `Alpha` (`x-immich-state: Alpha`, history v4.0.0).
- Semantics (main `auth.service.ts:createCode`): requires an **existing session**
  (`if (!auth.session) throw`) — the code is minted *from* a session and exchanged for a
  *new* session. It does not replace the OAuth callback; using it would still require
  someone (phone browser on Immich web origin, or companion) to complete OAuth first.
  Revisit for Phase 2/UI simplification only, after v4 ships stable.

## Negative cases observed
- Wrong `state` on callback → `500 {"message":"Failed to finish oauth"}` (not 400).
  Companion must treat **any** non-201 callback as failure and show an error page;
  no partial config stored.
- After `POST /auth/logout`, the OAuth session token → `401 Invalid user token`, while the
  minted scoped key keeps working (the plan's core safety property, verified).

## Open-item resolutions (from plan.md)
- Q1 (who calls authorize/callback, which redirect URI): **companion, explicit DTOs,
  companion https callback registered at IdP** (§1–2).
- Q3 (detect OAuth enabled): **no unauthed signal; authorize 400 handling** (§3).
- Q4 (companion deployment): still open — maintainer-hosted vs self-hosted is a deployment
  decision for Phase 1 docs; either way the session token transits it briefly (memory only).
- Q5 (delete old key on re-sign-in): still open for Task 5/9; spike confirms the session
  *can* `DELETE /api-keys/{id}` at mint time (admin-session delete used in spike cleanup).
- Minimum version: **v3.0.0** (§4).

## Go / no-go
**GO.** Phase 1 (Tasks 4–5) proceeds with Variant A. Remaining real-world validation before
release: manual run against a real Authentik/Keycloak IdP (Task 4 verification) and IdPs that
strictly exact-match redirect URIs (the documented admin step).
