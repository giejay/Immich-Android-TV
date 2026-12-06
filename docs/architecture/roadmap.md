# Redesign Implementation Roadmap & Slice Specifications

This document is the **single source of truth** for what has shipped in the redesign and the exact
technical specification for each remaining slice.

When the user says **"implement next phase"** (or **"implement next slice"**):
1. Check the **Progress Tracker** below and pick the first slice whose status is **`NEXT`**.
2. Branch off the latest stacked branch (or `main` once the stack merges) using the branch name
   listed for that slice.
3. Read [AGENTS.md](../../AGENTS.md) and [redesign.md](redesign.md) before writing code.
4. When your slice ships (PR opened and green), update its status in the **Progress Tracker** to
   `Done (#PR)` and mark the following slice `NEXT`.

---

## Progress Tracker

| Slice | Branch | Scope | Status |
|-------|--------|-------|--------|
| **Phase 0** | `feature/redesign-phase-0-1` | Guardrails: `AGENTS.md`, `detekt`, Roborazzi, MockWebServer v3 contract tests, Hilt, `kotlinx.serialization`, `@StringRes` prefs, split `Preferences.kt` | **Done** |
| **Phase 1** | `feature/redesign-phase-0-1` | Zone-based `OverlayLayout`, `JsonPref<T>`, `OverlayLayoutMigration`, `OverlayViewPlugin` | **Done** |
| **Phase 2** | `feature/redesign-phase-2` | Compose for TV, `ThemeTokens`/`AppTheme`/Bento, `OverlayEditorScreen`, Gson removed | **Done** |
| **Phase 3** | `feature/redesign-phase-3` | `HomeSection` stable IDs + migration, `AppScaffold` (left/top/right), Bento Home, `AppearanceScreen`, inline `SettingsHubScreen` | **Done** (#314) |
| **Slice 4.1** | `feature/redesign-phase-4-albums` | Compose `AlbumsScreen` + multi-select album picker (`SCREENSAVER_ALBUMS`, `CHANNEL_ALBUMS`, `EXCLUDE_ASSETS_IN_ALBUM`) | **Done** (#318) |
| **Slice 4.2** | `feature/redesign-phase-4-album-details` | Compose `AlbumDetailsScreen`, `AlbumDayGrouper`, reusable `AssetGridContent` | **Done** (#319) |
| **Slice 4.3** | `feature/redesign-phase-4-people` | Compose `PeopleScreen`, `PersonAssetsScreen`, people picker (`SCREENSAVER_PEOPLE`) | **Done** (#320) |
| **Slice 4.4** | `feature/redesign-phase-4-asset-grids` | Compose Asset Feeds (`PHOTOS`, `RANDOM`, `RECENT`, `SEASONAL`) + `PartnersScreen` | **`NEXT`** |
| **Slice 4.5** | `feature/redesign-phase-4-folders` | Compose two-pane `FoldersScreen` (breadcrumbs, subfolder list, live preview grid, include-subfolders) | **Pending** |
| **Slice 4b** | `feature/redesign-phase-4b-timeline` | Compose `TimelineScreen` rebuild over `TimelineMosaicLayoutEngine` / `TimelineMosaicIndex` / `TimelineScrubberModel` (retires `SectionFragmentHost`!) | **Pending** |
| **Phase 5** | `feature/redesign-phase-5-slideshow-chrome` | Slideshow controls bar, photo details side sheet, `SliderStyle` wiring, `MediaSliderConfiguration` grouping | **Pending** |
| **Phase 6** | `feature/redesign-phase-6-second-theme` | Second theme (`Ambient` or `Gallery`), remove `ThemeId.CLASSIC` and all legacy Leanback fragments/dialogs | **Pending** |

---

## Hardened Patterns to Carry Forward (Lessons from Slices 4.1–4.3)

Every remaining screen **must** follow these battle-tested rules so you don't re-introduce bugs
caught in earlier review rounds:

1. **Keep `ThemeId.CLASSIC` working until Phase 6.**
   - `ClassicHomeFragment` instantiates fragments via `HomeSection.createFragment()`. Do **not**
     delete `AllAssetFragment`, `RandomAssetsFragment`, `RecentAssetsFragment`,
     `SimilarTimeAssetsFragment`, `PartnersFragment`, `FolderFragment`, `TimelineFragment`, or
     `GenericAssetsSettingsFragment` in Phase 4 — `ClassicHomeFragment` still uses them.
   - Instead, add each migrated section's `HomeSection.*.name` to `COMPOSE_SECTION_IDS` in
     `HomeFragment.kt` and render the Compose screen directly inside `HomeFragment.SectionContent`.
   - For standalone `nav_graph.xml` destinations (e.g. `partnerTimelineFragment` in Slice 4b), check
     `appPreferences.get(APP_THEME) != ThemeId.CLASSIC` just like `AlbumDetailsFragment` and
     `PersonAssetsFragment`.
2. **Focus stability across reloads and slider round-trips.**
   - **Never unmount the grid/toolbar during a filter/sort/refresh reload.** Keep the previous
     `assets` in `LoadState` while `isLoading = true` (only clear `assets` on `ifLeft` error or
     when switching to a different entity/source). Unmounting replaces the toolbar chips with
     `TvLoadingState` and drops D-pad focus off the chip the user just clicked.
   - **One-shot initial focus only.** Never write `LaunchedEffect(state.isLoading, focusedAssetId)`
     without a `var focusPlaced by remember { mutableStateOf(false) }` guard (see
     `InitialPlayFocus` in `PersonAssetsScreen.kt`). Re-requesting focus when `focusedAssetId` is
     consumed or after a reload yanks the D-pad back to Play!
   - **Nav-rail ↔ content focus entry.** Top-level section screens inside `AppScaffold` must attach
     `Modifier.focusEntryTarget { ... }` on their root container (and on filter/action toolbars) so
     moving Right from the bottom of `NavRail` (or Left from `NavPosition.RIGHT`, or Down from
     `NavPosition.TOP`) lands on the remembered item or primary control — never on whatever item is
     geometrically closest. Do **not** use `Modifier.focusMemory` directly on a `LazyVerticalGrid`
     whose items load asynchronously; use an explicit `remember { mutableMapOf<String, FocusRequester>() }`
     + `lastFocusedId` (see `PeopleScreen.kt` and `AlbumsScreen.kt`).
3. **Pagination resilience & slider `loadMore` concurrency.**
   - Use `AssetResponse.canLoadMore` (`assets.nextPage != null`) for `/search/metadata` endpoints.
     Only `/search/random` (and random-backed helpers) use `response.assets.size >= pageCount`,
     because `/search/random` has no `nextPage`.
   - In `appendAssets`, set `hasMore = hasMore && uniqueNew.isNotEmpty()` so an all-duplicate page
     cannot trigger an infinite prefetch loop in `AssetGridContent`.
   - On `fetchNextPage` failure (`ifLeft`), set `isLoadingMore = false, hasMore = false` so
     `AssetGridContent`'s `snapshotFlow` does not retry a failing page forever.
   - Share a `private val pageLoadMutex = Mutex()` (and `loadJob?.join()` before acquiring it in
     `loadMoreAssetsForSlider()`) between grid prefetch and `MediaSlider` `loadMore` so the same
     page is never fetched twice or skipped. Do **not** wrap `isLoadingMore` in `try/finally` if
     cancelling could leave state inconsistent; `MediaSliderViewModel` is `activityViewModels()`,
     so slider `loadMore` completes cleanly.
4. **Localized errors without `Context` in ViewModels.**
   - ViewModels never hold a `Context`. Return `Either.Left("")` when there is no server message and
     resolve `.ifBlank { stringResource(R.string.xxx_error_title) }` in the Composable.
5. **Size & detekt limits.**
   - Keep every file under ~300 lines, functions under ~40 lines (detekt hard cap: 60 lines per
     method, 11 functions per class). Never add entries to `detekt-baseline.xml`.
6. **Windows / E2E workflow notes.**
   - Use `.\gradlew.bat assembleDebug test detekt :app:verifyRoborazziDebug` as the local gate.
   - Capture screenshots via `cmd /c "adb exec-out screencap -p > screen.png"` (PowerShell `>`
     corrupts binary PNG bytes) and push them **only** to the orphan `pr-screenshots` branch in a
     separate worktree (`../pr-screenshots/<branch-with-dashes>/`), linked with `?raw=true`.

---

## Slice 4.4 — Compose Asset Grids (`PHOTOS`, `RANDOM`, `RECENT`, `SEASONAL`) & `PartnersScreen`

- **Branch:** `feature/redesign-phase-4-asset-grids` (stack on `feature/redesign-phase-4-people`, or
  `main` if `#318`–`#320` have merged).
- **Goal:** Migrate the 5 remaining grid sections (`HomeSection.PHOTOS`, `RANDOM`, `RECENT`,
  `SEASONAL`, `PARTNERS`) from View-based `VerticalCardGridFragment`s to Compose for TV inside
  `HomeFragment`, reusing `AssetGridContent` and `AlbumDayGrouper`. After this slice, only
  `FOLDERS` and `TIMELINE` remain in `SectionFragmentHost`.

### 1. Architecture & Why `PARTNERS` Is Separate from `AssetFeed`

- **Four Asset Feeds (`AssetFeedSource`):** `PHOTOS`, `RANDOM`, `RECENT`, and `SEASONAL` all
  display a grid of `Asset`s and open `ImmichMediaSlider` on click / Play / Shuffle. They share one
  UI (`AssetFeedScreen`), one repository (`AssetFeedRepository`), and per-source state managed by
  `AssetFeedViewModel`.
- **Partners (`PartnersScreen`):** Immich's `POST /search/metadata` has **no** `userId` filter for
  another user's library, and `GET /users/{id}/profile-image` requires `userProfileImage.read`
  (which is not among the required API-key permissions — see comment in
  [PartnersFragment.kt](../../app/src/main/java/nl/giejay/android/tv/immich/partners/PartnersFragment.kt)).
  In this app, selecting a partner navigates to `partnerTimelineFragment(userId, userName)`.
  Therefore `PARTNERS` is **not** an `AssetFeedSource`; it gets its own small, clean package
  `nl.giejay.android.tv.immich.partners` (`PartnersRepository`, `PartnersUiState`,
  `PartnersViewModel`, `PartnersScreen`).

### 2. Per-Source Behaviour Matrix (`AssetFeedSource`)

```kotlin
enum class AssetFeedSource(@StringRes val titleRes: Int) {
    PHOTOS(R.string.photos),
    RANDOM(R.string.random),
    RECENT(R.string.recent),
    SEASONAL(R.string.seasonal),
}
```

| Property | `PHOTOS` | `RANDOM` | `RECENT` | `SEASONAL` |
|----------|----------|----------|----------|------------|
| **API call** | `client.listAssets(page, pageCount, random = false, order = if (sort == NEWEST_OLDEST) "desc" else "asc", contentType, isFavorite)` | `client.listAssets(page = 1, pageCount, random = true, contentType, isFavorite)` | `client.recentAssets(page, pageCount, contentType, isFavorite)` | `client.similarAssets(page, pageCount, contentType, isFavorite)` |
| **Sort chip?** | **Yes** — cycles `NEWEST_OLDEST` ↔ `OLDEST_NEWEST` (`PhotosOrder.RANDOM` excluded, persisted to `ALL_ASSETS_SORTING`) | **No** (already random; show `Reshuffle` chip instead!) | **No** (`ApiClient.recentAssets` fetches random shuffled slices within `RECENT_ASSETS_MONTHS_BACK`; show `Reshuffle` chip + subtitle e.g. `"Last %1$d months"`) | **No** (`ApiClient.similarAssets` fetches random shuffled slices across `SIMILAR_ASSETS_YEARS_BACK` × `SIMILAR_ASSETS_PERIOD_DAYS`; show `Reshuffle` chip + subtitle e.g. `"±%1$d days · %2$d years"`) |
| **Content type chip** | Cycles `ContentType.entries` (`ALL` → `IMAGE` → `VIDEO`), persisted to `FILTER_CONTENT_TYPE` | Same (`FILTER_CONTENT_TYPE`) | Same (`FILTER_CONTENT_TYPE`) | Same (`FILTER_CONTENT_TYPE`) |
| **Favorites chip** | Toggles `ALL_ASSETS_SHOW_FAVORITES_ONLY` (persisted!) — fixes legacy `GenericAssetFragment` bug where `favoritesKey` wasn't observed reactively | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) |
| **Day grouping** | `groupByDay = true` (`AlbumDayGrouper.group`) | `groupByDay = false` (flat 6-col grid) | `groupByDay = false` (assets are shuffled across months) | `groupByDay = false` (assets are shuffled across years; optional follow-up or keep flat so random order is preserved) |
| **`hasMore` rule** | `response.canLoadMore` (`nextPage != null`) | `rawCount >= pageCount` (before client-side exclusion filtering, so 1 excluded photo doesn't kill paging!) | `rawCount >= pageCount` | `response.canLoadMore` (already ORs `responses.any { it.canLoadMore }` in `ApiClient.similarAssets`, where random responses return `true` — use `rawCount >= pageCount` or cap when `uniqueNew.isEmpty()`) |
| **Slider media count** | Respects `!preferences.get(SLIDER_SHOW_MEDIA_COUNT)` (`hideMediaCount = !preferences.get(SLIDER_SHOW_MEDIA_COUNT)`) | `hideMediaCount = true` (matches `GenericAssetFragment.showMediaCount() == false`) | `hideMediaCount = true` | `hideMediaCount = true` |
| **Extra prefs to observe** | `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `RECENT_ASSETS_MONTHS_BACK`, `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `SIMILAR_ASSETS_YEARS_BACK`, `SIMILAR_ASSETS_PERIOD_DAYS`, `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` |

> [!IMPORTANT]
> **Check `ApiClient.recentAssets` & `ApiClient.similarAssets` before calling them from Hilt!**
> Today `ApiClient.recentAssets` (line 200) and `ApiClient.similarAssets` (lines 206, 211–212) read
> `PreferenceManager.get(RECENT_ASSETS_MONTHS_BACK)`, `SIMILAR_ASSETS_YEARS_BACK`, and
> `SIMILAR_ASSETS_PERIOD_DAYS` directly inside `ApiClient`! Pass `monthsBack: Int`,
> `yearsBack: Int`, and `periodDays: Int` as explicit parameters (with default values reading
> `PreferenceManager` so legacy callers keep compiling) so `ImmichAssetFeedRepository` passes the
> values from `AppPreferences` and unit/contract tests don't touch `PreferenceManager`!

### 3. Exclusion Filtering (`AssetFeedRepository`)

Create `app/src/main/java/nl/giejay/android/tv/immich/assets/feed/`:
- `AssetFeedRepository.kt` + `ImmichAssetFeedRepository.kt` + Hilt binding in `AssetFeedModule.kt`.
- **Two exclusion rules** (matching `GenericAssetFragment`):
  1. Tag exclusion: drop any asset where `asset.tags?.any { it.name == "exclude_immich_tv" } == true`.
  2. Excluded albums (`EXCLUDE_ASSETS_IN_ALBUM`): when the `excludedAlbumIds: Set<String>` passed
     in is non-empty, load and cache the union of asset IDs in those albums via
     `apiClient.listAssetsFromAlbum(excludedAlbumIds.toList(), pageCount = MAX_SEARCH_PAGE_SIZE, isFavorite = false)`
     (note: pass `isFavorite = false` when building the excluded-ID cache so toggling favorites doesn't
     require re-fetching excluded albums, and cache keyed on `Set<String>` `excludedAlbumIds` inside
     `ImmichAssetFeedRepository` so paging doesn't re-fetch albums on every page!).
  3. Compute `hasMore` from the **unfiltered** server response (`response.canLoadMore` for `PHOTOS`,
     `response.assets.size >= pageCount` for random-backed feeds) before filtering out excluded
     assets, and rely on `appendAssets`'s `uniqueNew.isNotEmpty()` guard (or fetch up to 1–2
     follow-up pages if a non-final page filters down to 0 visible items).

### 4. ViewModel Scoping Across 4 Nav-Rail Sections (`AssetFeedViewModel`)

Because `HomeFragment` hosts `PHOTOS`, `RANDOM`, `RECENT`, and `SEASONAL` inside the same fragment
scope:
- Either hold a `Map<AssetFeedSource, SourceFeedController>` inside a single `@HiltViewModel`
  `AssetFeedsViewModel` exposing `fun stateFor(source: AssetFeedSource): StateFlow<AssetFeedUiState>`
  and `fun onAction(source: AssetFeedSource, action: AssetFeedAction)` (initializing a source lazily
  the first time `ensureLoaded(source)` is called from `LaunchedEffect(source)`), **or** use Hilt
  `@AssistedInject` `@HiltViewModel(assistedFactory = AssetFeedViewModel.Factory::class)` keyed per
  `source.name` (`hiltViewModel<AssetFeedViewModel, AssetFeedViewModel.Factory>(key = source.name) { it.create(source) }`).
- Check the Hilt version in `gradle/libs.versions.toml` first (`hilt = "2.5x"` +
  `hilt-navigation-compose` or `fragment-ktx`): if `hilt-navigation-compose` is not a dependency, a
  single `@HiltViewModel` delegating per-`AssetFeedSource` to a small internal `AssetSourceRunner`
  class (~150 lines) needs **zero** new Gradle dependencies, keeps each file well under 250 lines,
  preserves scroll/loaded state when switching between `Photos` and `Random` in the nav rail, and is
  trivial to unit-test!
- Whenever shared prefs (`ALL_ASSETS_SORTING` for `PHOTOS`, `FILTER_CONTENT_TYPE`,
  `ALL_ASSETS_SHOW_FAVORITES_ONLY`, `EXCLUDE_ASSETS_IN_ALBUM`, `RECENT_ASSETS_MONTHS_BACK`,
  `SIMILAR_ASSETS_YEARS_BACK`, `SIMILAR_ASSETS_PERIOD_DAYS`) emit a new value **after** a source has
  been initialized, reload that source from page 1 while keeping its current `assets` mounted.

### 5. Compose UI (`AssetFeedScreen.kt`)

Reuse `AssetGridContent` with `headerContent`:
- **Root container:** `Box` / `Column` with `.testTag("asset_feed_${state.source.name}")` and
  `.focusEntryTarget { ... }` that restores `lastFocusedAssetId` (if still in `dayGroups`), else
  `playRequester` when items exist, else `firstFilterChipRequester` when empty (so an empty
  favorites filter can still be turned off with the D-pad!).
- **Header (`AssetFeedHeader`):**
  - Title (`stringResource(state.source.titleRes)`, `ImmichTheme.typography.display`) + optional
    subtitle (`"120 items"` or `"Last 5 months"` / `"±15 days · 10 years"` in `colors.muted`).
  - Action bar (`FlowRow`, matching `AlbumActionBar` / `PersonActionBar`):
    1. `TvPillButton("▶ " + stringResource(R.string.album_play_slideshow), emphasized = true)` —
       tag `"asset_feed_play"`, enabled when `dayGroups.isNotEmpty()`.
    2. For `PHOTOS`: `TvChip(stringResource(R.string.album_shuffle))` — tag `"asset_feed_shuffle"`,
       launches shuffled slideshow.
       For `RANDOM` / `RECENT` / `SEASONAL`: `TvChip(stringResource(R.string.asset_feed_reshuffle))`
       ("Reshuffle") — tag `"asset_feed_reshuffle"`, dispatches `AssetFeedAction.Refresh` to pull a
       fresh random batch.
    3. For `PHOTOS` only: `TvChip(stringResource(state.sortOrder.titleRes))` — tag
       `"asset_feed_sort_chip"`, dispatches `CycleSort`.
    4. `TvChip(stringResource(state.contentType.titleRes))` — tag `"asset_feed_filter_chip"`,
       dispatches `CycleContentType`.
    5. `TvChip("★ " + stringResource(R.string.album_favorites_chip), selected = state.favoritesOnly)`
       — tag `"asset_feed_favorites_chip"`, dispatches `ToggleFavoritesOnly`.
- **Slider launch in `HomeFragment`:**
  - Extract a small helper `HomeAssetSliderLauncher.kt` (so `HomeFragment.kt` stays under 300 lines!
    `HomeFragment.kt` is already 277 lines — extract before adding!).
  - Supports `startAssetId`, `shuffle`, `loadMore = viewModel::loadMoreForSlider`,
    `hideMediaCount`, and `onAssetSelected = { focusedAssetIdState.value = it.ids().firstOrNull() }`.

### 6. Partners Package (`app/.../partners/`)

- `PartnersRepository` / `ImmichPartnersRepository`: wraps `apiClient.listPartners()`, returning
  `Either<String, List<Partner>>`.
- `PartnersUiState`: `items: List<PartnerItem>` (`id`, `name`, `email`), `isLoading`, `errorMessage`.
- `PartnersViewModel` (`@HiltViewModel`): loads on `init`, supports `Refresh` with `loadJob?.cancel()`.
- `PartnersScreen`:
  - `.testTag("partners_screen")`, `.focusEntryTarget` to `lastFocusedPartnerId` or first partner.
  - Header: `stringResource(R.string.partners)` + count subtitle.
  - Empty state: `TvEmptyState(stringResource(R.string.partners_empty))` (replaces the old Leanback
    `Toast`!).
  - 6-column `LazyVerticalGrid` using `ImmichTheme.components.PersonAvatar` with
    `PersonModel(id = partner.id, name = partner.name, thumbnailUrl = null)` — `ImmichAsyncImage`
    automatically renders a crisp themed monogram circle (`partner.name.take(2).uppercase()`) with
    zero unpermitted API calls! Tag each item `"partner_card_${partner.id}"`.
  - Clicking a partner calls `onOpenPartner(partner.id, partner.name)`, which in `HomeFragment`
    navigates to `HomeFragmentDirections.actionHomeFragmentToPartnerTimelineFragment(id, name)`.
- Add `HomeSection.PHOTOS.name`, `RANDOM.name`, `RECENT.name`, `SEASONAL.name`, and `PARTNERS.name`
  to `COMPOSE_SECTION_IDS` in `HomeFragment.kt`.

### 7. Required Tests & Screenshots for Slice 4.4

- **Unit tests:**
  - `ImmichAssetFeedRepositoryTest` or `ApiClientContractTest`: verify `recentAssets` /
    `similarAssets` parameter plumbing, `exclude_immich_tv` tag filtering, and `EXCLUDE_ASSETS_IN_ALBUM`
    caching.
  - `AssetFeedViewModelTest`: covers all 4 `AssetFeedSource`s, sort/content-type/favorites
    persistence & reactive reload (keeping grid mounted while loading, clearing on failed reload),
    `Reshuffle`, duplicate-page & failed-page pagination stop, and `loadMoreForSlider` mutex
    serialization.
  - `PartnersViewModelTest`: load, alphabetical order, empty list, error + retry, cancellation.
- **Compose / Roborazzi tests:**
  - `AssetFeedScreenTest`: renders `PHOTOS` (with sort chip + day groups → baseline
    `bento_asset_feed_photos.png`) and `RANDOM` (with reshuffle chip + flat grid), focus stays on
    chip across reload, empty filter state keeps filter chips focusable, slider return restores
    tile focus.
  - `PartnersScreenTest`: renders monogram partner grid (`bento_partners.png`) + empty state +
    D-pad rail ↔ grid focus restoration.
- **E2E (`e2e/features/asset_feeds.feature`):**
  - Seed photos (including 1 favorite or multiple timestamps), sign in, open `Photos` from nav rail,
    assert `"asset_feed_PHOTOS"` visible, toggle favorites/sort chip, open `Random` and `Recent`
    from nav rail and assert `"asset_feed_RANDOM"` / `"asset_feed_RECENT"` visible, open `Partners`
    and assert `"partners_screen"` (empty state or seeded partner) visible without crashing.
- **PR screenshots (`pr-screenshots/feature-redesign-phase-4-asset-grids/`):**
  - `photos-feed.png`, `random-feed.png`, `partners-screen.png`.

---

## Slice 4.5 — Compose Two-Pane `FoldersScreen`

- **Branch:** `feature/redesign-phase-4-folders`
- **Design reference:** [folders.png](design/bento/folders.png) · [folders.html](design/bento/html/folders.html)
- **Goal:** Replace `FolderFragment` in Bento with the two-pane `FoldersScreen`. After this slice,
  **only `HomeSection.TIMELINE`** remains in `SectionFragmentHost`.

### 1. API & Domain Model (`app/.../folders/`)

- **Do NOT leak mutable cyclic `api.model.Folder` into `UiState`!** `api.model.Folder` has mutable
  `children` and cyclic `parent` pointers (kept only for `FolderFragment` in Classic).
- Create immutable tree nodes in `FoldersRepository`:
  ```kotlin
  @Immutable
  data class FolderNode(
      val name: String,
      val fullPath: String,          // exact string passed to GET /view/folder?path=...
      val children: List<FolderNode>,
  )
  ```
- **Path-building rule:** Verify against `ApiClient.createRootFolder` and Immich's
  `GET /view/folder/unique-paths` response format (some servers return leading `/` paths like
  `/usr/src/app/upload/...`, others relative `upload/...`). Preserve leading `/` faithfully when
  splitting and re-joining so `GET /view/folder?path=<fullPath>` matches the exact string returned
  by `unique-paths`! Add a unit test + contract test covering both leading-slash and relative paths
  (and note that legacy `FolderFragment.kt:59` had a double-wrapped `Item(Item(asset))` bug — avoid
  that completely).
- **Auto-collapse single-child root chains (UX polish for Immich upload paths)?** No — keep real
  segments in breadcrumbs, or optionally auto-step past empty single-child prefixes only if `Back`
  still works predictably. Keeping exact segments with `Up to <parent>` is simplest and matches
  existing `e2e/features/folders.feature` expectations.

### 2. State, Preview Loading & Include-Subfolders (`FoldersViewModel`)

- `FoldersUiState`:
  - `breadcrumbs: List<FolderCrumb>` (`name`, `fullPath`)
  - `currentPath: String` (empty string at virtual root)
  - `parentName: String?` (`null` at root; renders `"Up to %1$s"` row at top of left pane when set)
  - `subfolders: List<FolderListItem>` (`name`, `fullPath`, `childFolderCount`, `previewCount: Int?`)
  - `focusedFolderPath: String?` (which folder's assets are currently shown in the right preview pane)
  - `previewTitle: String`
  - `previewAssets: List<AssetGridItem>`
  - `includeSubfolders: Boolean` (in-memory toggle, default `false`; when `true`, aggregates
    `listAssetsForFolder` across the target folder and its descendant `fullPath`s, capped to a
    sensible concurrency/limit and cached by `fullPath` in the repository/ViewModel session!)
  - `focusRequest: FolderFocusRequest?` (explicit focus handoff when drilling into a child folder or
    stepping `Up` / `Back` to parent: when stepping up from `/a/b` to `/a`, focus lands back on the
    `b` row in `/a`!).
  - `isLoadingTree: Boolean`, `isLoadingPreview: Boolean`, `errorMessage: String?`.
- **Debounced preview:** Moving D-pad Up/Down across the left subfolder list updates
  `focusedFolderPath`; debounce `150ms` before calling `listAssetsForFolder` (with an in-memory
  `Map<String, List<Asset>>` cache per session so revisiting a folder is instant). When a folder has
  **no** subfolders (leaf folder) or the user focuses `"Up to ..."`, show the **current** folder's
  own assets in the right pane!

### 3. Two-Pane Compose Layout & D-Pad Focus (`FoldersScreen.kt`)

- **Header:** `"Folders"` display title + breadcrumb pills (`crumb_0`, `crumb_1`, …) on the left;
  `Include subfolders` toggle chip (with `BentoSwitch`) + emphasized `▶ Play folder` `TvPillButton`
  on the right.
- **Left pane (`280.dp` at 960×540 TV dp, matching `420px` at 1920×1080):**
  - Section label `"SUBFOLDERS · N"`.
  - `LazyColumn` with optional `"Up to <parent>"` row (`testTag("folder_up")`) + subfolder rows
    (`testTag("folder_row_${item.fullPath}")`).
  - Pressing `Center` on a subfolder drills into it (if it has children) or moves focus to its
    preview grid / starts slideshow if it is a leaf with photos.
- **Right pane (`weight(1f)`):**
  - Header `"PREVIEW · <folder name>"` + hint label.
  - 5-column square `LazyVerticalGrid` (`testTag("folder_preview_grid")`) of `AssetSquareTile`s;
    clicking a tile opens `ImmichMediaSlider` starting at that photo across that folder's loaded
    assets.
- **Hierarchical `BackHandler`:**
  - Registered inside `FoldersScreen` (`enabled = state.breadcrumbs.isNotEmpty()`): pressing **Back**
    when `depth > 0` dispatches `FoldersAction.NavigateUp` (restoring focus to the child folder row
    we just left) instead of jumping straight to `AppScaffold`'s nav rail! At `depth == 0`,
    `BackHandler` is disabled so `AppScaffold` handles Back → `nav_item_FOLDERS` → `HOME`.
- **Update E2E (`e2e/features/folders.feature` & `e2e/steps/folders.steps.ts`):**
  - Replace the legacy `android.widget.GridView` selector (`const GRID = ...`) in
    `e2e/steps/folders.steps.ts` with Compose tags (`byTag('folders_screen')`,
    `byTag('folder_preview_grid')`, subfolder rows, Back step-up, and photo slider round-trip) while
    keeping all 3 existing scenarios + adding breadcrumb/preview assertions!

---

## Slice 4b — Compose `TimelineScreen` Rebuild

- **Branch:** `feature/redesign-phase-4b-timeline`
- **Goal:** Replace the 1,131-line `TimelineFragment` (for both `HomeSection.TIMELINE` and
  `partnerTimelineFragment`) with a modular, <300-lines-per-file Compose implementation built on top
  of the **already unit-tested** pure engines:
  - `TimelineMosaicLayoutEngine` (justified row geometry)
  - `TimelineMosaicIndex` & `TimelineFocusNavigator` (spatial neighbor lookup)
  - `TimelineScrubberModel` (year/month tick model)
  - `TimelineLeaveOff` (resume position rules)

### Key Design Requirements for Slice 4b
1. **Single `@HiltViewModel` `TimelineComposeViewModel` + single `@Immutable` `TimelineUiState`:**
   - Consolidate `_buckets`, `_memories`, `_bucketAssets`, `_days`, `_layout`, `_isLoading`,
     `_error` into one `StateFlow<TimelineUiState>`.
   - Support optional `partnerId: String?` / `partnerName: String?` (for `partnerTimelineFragment`,
     where memories are omitted, `withPartners` is `null` per `resolveTimelineWithPartners`, and
     `allowFavorite = false` is passed to `photoSlider`).
   - Observe `SHOW_PARTNER_PHOTOS_IN_TIMELINE` and `SLIDER_LOAD_EDITED_PHOTO` via `AppPreferences`.
2. **Split responsibilities into small files (`app/.../timeline/compose/`):**
   - `TimelineScreen.kt` (<250 lines): header/partner banner, memories row (when own timeline and
     non-empty), `LazyColumn` of justified mosaic rows (`TimelineMosaicRow`), right-edge
     `TimelineScrubber`.
   - `TimelineScrubber.kt` (<200 lines): Compose year/month scrubber (`Up`/`Down` previews month,
     `Center` jumps while keeping scrubber focus, `Left` commits jump and moves focus into the
     mosaic; `Back` cancels preview if un-committed).
   - `TimelineVideoPreviewTile.kt` (<200 lines): optional muted ExoPlayer preview after focus dwell
     on a video cell, cleanly disposed in `DisposableEffect`.
3. **Retire `SectionFragmentHost` & `FocusPreservingHost` from Bento:**
   - Add `HomeSection.TIMELINE.name` to `COMPOSE_SECTION_IDS`. Every `HomeSection` in Bento is now
     100% Compose! Remove the `else -> AndroidView(::createSectionHost)` branch from
     `HomeFragment.SectionContent` (keep `ClassicHomeFragment` untouched until Phase 6).
   - Update `PartnerTimelineFragment` (or `TimelineFragment` when `userId != null`) to render
     `TimelineScreen` when `APP_THEME != CLASSIC`.
4. **Tests:**
   - Unit tests for `TimelineComposeViewModel` (bucket lazy-loading, neighbor prefetch, scrubber
     jump, partner mode, `SHOW_PARTNER_PHOTOS_IN_TIMELINE` reactivity).
   - Robolectric D-pad journey tests + Roborazzi `bento_timeline.png`.
   - E2E `e2e/features/timeline.feature` (browse mosaic, scrub to month, open photo in slider, press
     Back and assert focus returns to the exact mosaic tile).

---

## Phase 5 — Slideshow Chrome & Photo Details Sheet

- **Branch:** `feature/redesign-phase-5-slideshow-chrome`
- **Design references:** [slideshow.png](design/bento/slideshow.png) ·
  [slideshow.html](design/bento/html/slideshow.html) · [details.png](design/bento/details.png) ·
  [details.html](design/bento/html/details.html)
- **Scope:**
  1. **Floating glass controls bar plugin (`ControlsOverlayPlugin` in `mediaslider`):**
     - Appears on D-pad Center/Up/Down key press (auto-hides after inactivity while playing), styled
       from `SliderStyle` (`AppTheme.toSliderStyle()`).
     - Controls: `Previous`, `Pause / Resume` (accent pill), `Next`, divider, `Interval` stepper/chip,
       `Shuffle`, `Details`, `Favorite` (when `allowFavorite`), `Overlay` (opens `OverlayEditor`).
     - Respects `SLIDER_DPAD_SEEK_IN_VIDEO` when a video slide is active.
  2. **Photo Details side sheet (`PhotoDetailsSheet`):**
     - Right-aligned 640px (at 1080p) translucent sheet over paused slideshow showing: filename &
       slide counter + `Paused` badge, `When` (date/time + relative label), `Where` (city/country +
       coordinates/altitude), `Camera` (make/model, focal length, aperture, shutter, ISO,
       dimensions), `People` chips (with face thumbnails), `Description`, `In albums` & folder path.
     - Bottom actions: `Resume`, `Open album`, `Show folder`, `More of <Person>`.
  3. **`MediaSliderConfiguration` cleanup (P8 in `redesign.md`):**
     - Group the ~20 scalar constructor parameters into small immutable config classes
       (`PlaybackConfig`, `ImageConfig`, `EffectsConfig`) while touching `SliderConfigBuilder.kt`.

---

## Phase 6 — Second Theme (`Ambient` or `Gallery`) & Classic Removal

- **Branch:** `feature/redesign-phase-6-second-theme`
- **Scope:**
  1. Implement the second `AppTheme` (`ThemeId.AMBIENT` — full-bleed hero backdrop + horizontal
     rows, or `ThemeId.GALLERY` — editorial typography + museum mosaic) using **only** `ThemeTokens`,
     `ThemeComponents` overrides, and a new `HomeRenderer` — proving zero screen code changes are
     needed.
  2. Add Roborazzi screenshot matrix covering both themes across key screens.
  3. **Delete `ThemeId.CLASSIC` and all legacy Leanback UI:**
     - Migrate `ThemeId.CLASSIC` stored pref values to `ThemeId.BENTO` (with a migration unit test!).
     - Delete `ClassicHomeFragment`, `VerticalCardGridFragment`, `GridFragment`, `SectionFragmentHost`,
       `FocusPreservingHost`, `SettingsDialogFragment` (except any standalone nav route if still
       used, or replace remaining `OverlayEditor` dialog route with a direct Compose fragment),
       `AlbumFragment`'s Leanback superclass, `PeopleFragment`'s Leanback superclass,
       `AllAssetFragment`, `RandomAssetsFragment`, `RecentAssetsFragment`,
       `SimilarTimeAssetsFragment`, `FolderFragment`, `PartnersFragment`, legacy `TimelineFragment`
       Views (`TimelineMosaicAdapter`, `TimelineScrubberView`, `TimelineFocusVideoPreview`),
       `AlbumDetailsSettingsFragment`, and `GenericAssetsSettingsFragment`.
     - Remove unused Leanback layouts/presenters and prune obsolete entries from
       `app/detekt-baseline.xml`.
