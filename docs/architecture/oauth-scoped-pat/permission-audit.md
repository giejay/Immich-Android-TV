# Permission Audit (Task 1): canonical scoped-permission list

Result of Task 1 in [tasks.md](tasks.md). Method: (1) enumerated every Immich request the app
can make from source, (2) read each route's required permission from the server's OpenAPI
`x-immich-permission` extension at tags `v3.0.0`, `v3.4.2` (e2e-pinned,
`e2e/docker-compose.e2e.yml:30`) and `main` (4.0.0-rc.0), (3) verified empirically against a
live v3.4.2 server (`e2e/docker-compose.e2e.yml` stack): minted a key with **only** the frozen
list below, exercised every route, then spot-checked that removing a permission breaks its route.

Supported server range: **v3.0.0+** (`README.md:15`). Permissions are identical across
v3.0.0 → v3.4.2 → main for every route below (verified programmatically).

## Endpoint → permission

| App call site | Request | Permission (all versions) |
|---|---|---|
| `ApiClient.searchPhotos` (metadata path) | `POST /search/metadata` | `asset.read` |
| `ApiClient.searchPhotos` (context path) | `POST /search/smart` | `asset.read` |
| `ApiClient.listAssets(random)` | `POST /search/random` | `asset.read` |
| `ApiClient.listAssetsFromAlbum` → `search()` | `POST /search/metadata` | `asset.read` |
| `ApiClient.listAlbums` | `GET /albums` | `album.read` |
| `ApiClient.getAlbum`, `listAssetsFromAlbum`, album details | `GET /albums/{id}` | `album.read` |
| `ApiClient.getAsset`, `ApiMetaDataProvider` | `GET /assets/{id}` | `asset.read` |
| `ApiClient.updateFavorite` via `slider/FavoriteService.kt` | `PUT /assets/{id}` `{isFavorite}` | `asset.update` |
| `ApiUtil.getThumbnailUrl` (all grids/tiles, Glide `x-api-key` header or `?apiKey=` for channel art) | `GET /assets/{id}/thumbnail` | `asset.view` |
| `ApiUtil.getFileUrl(forceOriginal)`, slider original photos, screensaver | `GET /assets/{id}/original` | `asset.download` |
| `ApiUtil.getFileUrl(VIDEO)`, `TimelineVideoPreviewTile` | `GET /assets/{id}/video/playback` | `asset.view` |
| `ApiClient.listPeople(Response)` | `GET /people` | `person.read` |
| `ApiUtil.getPersonThumbnail` (avatars) | `GET /people/{id}/thumbnail` | `person.read` |
| `ApiClient.getPersonPhotoCount` | `GET /people/{id}/statistics` | `person.statistics` |
| `ApiClient.listMapMarkers` (Places) | `GET /map/markers` | `map.read` |
| `ApiClient.listPartners` | `GET /partners` | `partner.read` |
| `ApiClient.getTimeBuckets`, `getPersonTimelineBuckets` | `GET /timeline/buckets` | `asset.read` |
| `ApiClient.getTimeBucket`, `getPersonTimelineBucket` | `GET /timeline/bucket` | `asset.read` |
| `ApiClient.getMemories` | `GET /memories` | `memory.read` |
| `ApiClient.listFolderPaths` | `GET /view/folder/unique-paths` | `folder.read` |
| `ApiClient.listAssetsForFolder` | `GET /view/folder` | `folder.read` |
| `ServerPinger.check` | `GET /server/ping` | public — no permission |

Call-site sources: `api/service/ApiService.kt:25-95` (all Retrofit routes),
`api/util/ApiUtil.kt:39,63-65,81` (file/thumbnail URLs),
`timeline/TimelineVideoPreviewTile.kt:92-93` (original/playback URLs).
No other Immich requests exist: no HLS endpoint, no `/activities`, `/faces`, `/tags`,
`/libraries`, `/users/me`, or `/auth/status` calls anywhere in `app/` or `mediaslider/`
(grep-verified). Screensaver and home-screen channels reuse the same `ApiClient` routes and
`ApiUtil` URLs above.

## Frozen canonical list (11 permissions)

```json
["album.read","asset.download","asset.read","asset.update","asset.view","folder.read","map.read","memory.read","partner.read","person.read","person.statistics"]
```

This JSON is the fixture of record for Task 1's acceptance criteria. Phase 1 (Task 3/5) copies
it verbatim as the named constant in the companion auth server
(`Immich-Android-TV-Authentication`, `app.js`); Phase 2 (Task 6) consumes it as a TV test
fixture. The AUTH repo was inspected locally (separate clone, `main` @ `f929394`,
2026-12-26). **Task 3 has landed** (uncommitted in the AUTH clone): `app.js` now defines
a frozen `TV_API_KEY_PERMISSIONS` constant with exactly this list and
`POST /username` sends it instead of `permissions: ["all"]` (old commented-out list
removed); the key name remains the fixed string `ImmichAndroidTV`, and the password
login session is still never logged out (deferred hardening, Task 5). Verified by an
AUTH integration test (`npm test`, 2/2) and a live Immich v3.4.2 login-by-phone smoke
(minted key listed server-side with exactly the 11 permissions). This file remains the
source of truth if the two ever diverge. `README.md`'s required-permissions section has
been reconciled to this list.

## Decision: `asset.update` is IN

The favorite toggle (`ApiService.kt:56`, `UpdateAssetRequest{isFavorite}` only,
`slider/FavoriteService.kt`) is a shipped feature; `PUT/PATCH /assets/{id}` requires
`asset.update`. It is the **sole write permission** in the list — note it also permits other
asset edits via the same endpoint, since Immich has no favorite-only permission. Excluding it
would silently break favorites for scoped-key users. Revisit only if a favorite-only scope
ever exists server-side.

**Finding for v4:** `PUT /assets/{id}` is deprecated in v3 and **removed in v4** (`main`
spec has only `PATCH`, same `asset.update`). The app must migrate `ApiService.updateAsset`
to `PATCH` before/with v4 server support — tracked as a new Phase-3 task in tasks.md.

## Reconciliation vs README list

README previously listed 17 permissions. Of those, 8 are used (`album.read`, `asset.download`,
`asset.read`, `asset.view`, `folder.read`, `memory.read`, `partner.read`, `person.read`).

Missing (app needs, README omitted — manual-key users hit 403s on these today):
`asset.update` (favorite), `map.read` (Places), `person.statistics` (person photo counts).

Unused by this app (kept in README only if a future feature needs them; removed from the
canonical scoped list): `activity.read`, `album.download`, `archive.read`, `face.read`,
`library.read`, `session.read`, `tag.asset`, `tag.read`, `timeline.read`.
(`timeline.read` specifically: the internal `/timeline/*` routes require `asset.read`.)

## Live verification (Immich v3.4.2, e2e compose stack, 2026-12-26)

Setup: fresh server via `e2e/docker-compose.e2e.yml`, admin signup + login, created key
`ImmichAndroidTV-Audit` with exactly the frozen 11 (201), uploaded a 1px JPEG
(`POST /assets`, multipart field `assetData` + `deviceId`/`deviceAssetId`/`fileCreatedAt`/
`fileModifiedAt`).

With only the scoped key (`x-api-key`): **0 permission failures** across all 20 routes —
200s for search/metadata, search/random, albums list, assets/{id}, `PUT assets/{id}`
(favorite), original, people, map/markers, partners, timeline buckets/bucket, memories,
both folder routes; guard-passing non-403s where expected (unknown album/person → 400/404
access errors, photo → `/video/playback` 404, smart search 400 "not enabled" because the
e2e stack disables ML).

Caveats, both non-permission: (a) `/assets/{id}/thumbnail` returned 404 "Asset media not
found" — thumbnail generation is async and didn't complete in this stack during the run;
the `asset.view` guard passed (a missing permission returns 403, see below). (b)
`POST /search/smart` needs ML enabled server-side regardless of key permissions.

Removal spot-checks (key minus `map.read`+`asset.update`): `GET /map/markers` →
`403 Missing required permission: map.read`; `PUT /assets/{id}` →
`403 Missing required permission: asset.update`; control `GET /assets/{id}` still 200.
Session token after `POST /auth/logout` → 401 (also confirms plan's logout step).
Audit keys deleted and stack torn down afterwards.
