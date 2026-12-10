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
| **Slice 4.4** | `feature/redesign-phase-4-asset-grids` | **Delete `ThemeId.CLASSIC` & Leanback scaffolding** + Compose Asset Feeds (`PHOTOS`, `RANDOM`, `RECENT`, `SEASONAL`) + `PartnersScreen` | **Done** (#321) |
| **Slice 4.5** | `feature/redesign-phase-4-folders` | Compose two-pane `FoldersScreen` + delete `FolderFragment` & `api.model.Folder` (`VerticalCardGridFragment` follows with `TimelineFragment` in 4b) | **Done** (#322) |
| **Slice 4b** | `feature/redesign-phase-4b-timeline` | Compose `TimelineScreen` rebuild + delete legacy `TimelineFragment` Views, `SectionFragmentHost` & `FocusPreservingHost` | **Done** (#324) |
| **Phase 5** | `feature/redesign-phase-5-slideshow-chrome` | Slideshow controls bar, photo details side sheet, `SliderStyle` wiring, `MediaSliderConfiguration` grouping | **Done** |
| **Phase 5b** | `feature/redesign-phase-5b-ux-polish` | Bento Design-Fidelity & "Calm UX" Polish Pass (tokens, pill radii, button heights & vector icons, Home/Albums/Album details/People/Overlay editor/Settings/Appearance + rich visual-audit demo seeder) | **Done** (#323) |
| **Phase 6** | `feature/redesign-phase-6-second-theme` | Second theme (`Ambient` or `Gallery`) + Roborazzi multi-theme matrix | **Optional** |

---

## Core Architectural Rules & Hardened Patterns (Lessons from Slices 4.1–4.3)

Every remaining slice **must** follow these rules:

1. **NO `ThemeId.CLASSIC` anywhere in the codebase.**
   - **Never** write `if (theme != ThemeId.CLASSIC)` or keep dual Leanback/Compose paths.
   - `ThemeId.CLASSIC` and `ClassicHomeFragment` were deleted in **Slice 4.4 Part A** (#321), together
     with the Leanback settings dialogs. From Slice 4.4 onward, migrating a screen means **deleting**
     its legacy Leanback fragment in the same PR rather than keeping it around!
2. **Focus stability across reloads and slider round-trips.**
   - **Never unmount the grid/toolbar during a filter/sort/refresh reload.** Keep the previous
     `assets` in `LoadState` while `isLoading = true` (only clear `assets` on `ifLeft` error or
     when switching to a different entity/source). Unmounting replaces the toolbar chips with
     `TvLoadingState` and drops D-pad focus off the chip the user just clicked.
   - **One-shot initial focus only.** Never write `LaunchedEffect(state.isLoading, focusedAssetId)`
     without a `var focusPlaced by remember { mutableStateOf(false) }` guard (see
     `InitialPlayFocus` in `PersonAssetsScreen.kt` — and back-port this same fix to
     `AlbumDetailsScreen.kt` when touching `album` or in a small cleanup). Re-requesting focus when
     `focusedAssetId` is consumed or after a reload yanks the D-pad back to Play!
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
     page is never fetched twice or skipped.
4. **Localized errors without `Context` in ViewModels.**
   - ViewModels never hold a `Context`. Return `Either.Left("")` when there is no server message and
     resolve `.ifBlank { stringResource(R.string.xxx_error_title) }` in the Composable.
5. **Size & detekt limits.**
   - Keep every file under ~300 lines, functions under ~40 lines (detekt hard cap: 60 lines per
     method, 11 functions per class). Never add entries to `detekt-baseline.xml`; prune entries from
     `app/detekt-baseline.xml` whenever you delete legacy files referenced there!
6. **Windows / E2E workflow notes.**
   - Use `.\gradlew.bat assembleDebug test detekt :app:verifyRoborazziDebug` as the local gate.
   - Capture screenshots via `cmd /c "adb exec-out screencap -p > screen.png"` (PowerShell `>`
     corrupts binary PNG bytes) and push them **only** to the orphan `pr-screenshots` branch in a
     separate worktree (`../pr-screenshots/<branch-with-dashes>/`), linked with `?raw=true`.

---

## Slice 4.4 — Delete `ThemeId.CLASSIC` + Compose Asset Grids (`PHOTOS`, `RANDOM`, `RECENT`, `SEASONAL`) & `PartnersScreen`

- **Branch:** `feature/redesign-phase-4-asset-grids` (stack on `feature/redesign-phase-4-people`, or
  `main` if `#318`–`#320` have merged).
- **Goal:**
  1. **Part A — Eliminate `ThemeId.CLASSIC` and all Leanback settings/picker dual paths** so zero
     `if (... == ThemeId.CLASSIC)` checks exist anywhere in the codebase.
  2. **Part B — Migrate the 5 grid sections** (`HomeSection.PHOTOS`, `RANDOM`, `RECENT`, `SEASONAL`,
     `PARTNERS`) to Compose for TV and **delete** their legacy Leanback fragments (`AllAssetFragment`,
     `RandomAssetsFragment`, `RecentAssetsFragment`, `SimilarTimeAssetsFragment`,
     `GenericAssetFragment`, `PartnersFragment`). After this slice, only `FOLDERS` (`FolderFragment`)
     and `TIMELINE` (`TimelineFragment`) remain in `SectionFragmentHost`.

### Part A — Complete `ThemeId.CLASSIC` & Legacy Dialog Removal Checklist

Execute this exact cleanup first so the rest of Slice 4.4 builds on pure Compose:

1. **Remove `ThemeId.CLASSIC` from `ThemeTokens.kt`:**
   - Keep `BENTO`, `AMBIENT`, `GALLERY` in `enum class ThemeId`.
   - Stored-pref safety: `APP_THEME.fromPrefValue` in `AppearancePrefs.kt` already resolves
     `ThemeId.entries.firstOrNull { it.name == prefValue } ?: defaultValue` (`ThemeId.BENTO`), so any
     stored `"CLASSIC"` string automatically migrates/falls back to `ThemeId.BENTO`! Add a unit test
     in `PreferencesContractTest.kt` (`storedClassicThemeFallsBackToBento`) verifying `"CLASSIC"` →
     `ThemeId.BENTO`.
   - Remove `<string name="theme_classic">` from `strings.xml` if unused.
2. **Clean up `AppearanceScreen.kt` & `AppearancePreviews.kt`:**
   - Remove `ThemeId.CLASSIC` from `AVAILABLE_THEMES` (`AVAILABLE_THEMES = listOf(ThemeId.BENTO)`
     until Phase 6 adds `AMBIENT`/`GALLERY`, or show `AMBIENT` / `GALLERY` only when registered;
     keeping `listOf(ThemeId.BENTO)` — or hiding the theme row when `AVAILABLE_THEMES.size == 1` vs
     showing `Bento (Current)` — keep `AVAILABLE_THEMES = listOf(ThemeId.BENTO)` so the `Bento`
     preview card stays focusable as `entryRequester`!).
   - Delete `ClassicMiniaturePreview()` and `CLASSIC_*` constants from `AppearancePreviews.kt`.
   - Update `BentoHomeScreenTest.appearanceScreenRendersAndDispatchesActions`,
     `AppearanceViewModelTest.savesThemeAccentAndNavPositionChanges` (use `ThemeId.AMBIENT` or
     `ThemeId.GALLERY` to test `SelectTheme`), `HomeViewModelTest.reactsToThemeAccentAndNavPositionPreferenceChanges`,
     and re-record `app/src/test/screenshots/bento_appearance.png` via `:app:recordRoborazziDebug`
     (the only baseline expected to change, since the `Classic` card disappears!).
3. **Simplify `HomeFragment.kt` to pure Compose:**
   - Delete `ClassicHomeFragment.kt`, `R.id.classic_home_container` (from `res/values/ids.xml`),
     `CLASSIC_HOME_TAG`, `classicContainer`, `syncThemeMode()`, and the `onViewCreated` `useClassic`
     observer.
   - `HomeFragment.onCreateView` now simply returns the `ComposeView` directly (saving ~65 lines in
     `HomeFragment.kt` right away!).
4. **Strip Leanback inheritance & `useCompose` branches from already-migrated fragments:**
   - `AlbumFragment.kt` → becomes a tiny (~60-line) `@AndroidEntryPoint class AlbumFragment : Fragment()`
     that only renders the Compose picker (`AlbumsScreen` configured with `selectionType`); delete all
     `VerticalCardGridFragment` overrides, `useComposePicker`, and `returnTo` dialog navigation.
   - `AlbumDetailsFragment.kt` → becomes a tiny (~90-line) `@AndroidEntryPoint class AlbumDetailsFragment : Fragment()`
     rendering `AlbumDetailsScreen` + `launchAlbumComposeSlider`; delete `GenericAssetFragment`
     superclass, `useCompose`, `createClassicRandomLoader`, and `openPopUpMenu`.
   - `PeopleFragment.kt` → becomes a tiny (~55-line) `@AndroidEntryPoint class PeopleFragment : Fragment()`
     rendering the Compose people picker (`PeopleScreen` configured with `selectionType`); delete all
     `VerticalCardGridFragment` overrides, `useComposePicker`, and `returnTo` dialog navigation.
   - `PersonAssetsFragment.kt` → becomes a tiny (~90-line) `@AndroidEntryPoint class PersonAssetsFragment : Fragment()`
     rendering `PersonAssetsScreen` + `launchPersonComposeSlider`; delete `GenericAssetFragment`
     superclass and `useCompose`.
5. **Replace `SettingsDialogFragment` with direct navigation to `OverlayEditorFragment` and delete all Leanback settings fragments:**
   - Add `<fragment android:id="@+id/overlayEditorFragment" android:name="nl.giejay.android.tv.immich.overlay.OverlayEditorFragment">`
     (with `<argument android:name="screen" app:argType="nl.giejay.android.tv.immich.shared.prefs.MetaDataScreen" android:defaultValue="VIEWER" />`)
     and `<action android:id="@+id/action_global_overlay_editor" app:destination="@id/overlayEditorFragment" />`
     to `res/navigation/nav_graph.xml`.
   - Point `SettingsHubNavigator` (`SettingsCategory.OVERLAY`), `SLIDER_METADATA_CUSTOMIZER`, and
     `SCREENSAVER_METADATA_CUSTOMIZER` to `actionGlobalOverlayEditor(...)`.
   - Remove `dialog` `@+id/settings_dialog_fragment`, `action_global_to_settings_dialog`,
     `@+id/viewSettings`, `action_homeFragment_to_view_settings`, `@+id/allAssetsFragment`, and the
     `returnTo` argument on `albumFragment` / `peopleFragment` from `nav_graph.xml` (and simplify
     `Pref.kt` / `ContentPrefs.kt` / `ChannelPrefs.kt` / `ScreensaverPrefs.kt` where they referenced
     `actionGlobalToSettingsDialog` or `returnTo`).
   - **Delete** these legacy Leanback settings files completely:
     - `SettingsDialogFragment.kt`
     - `SettingsFragment.kt`
     - `SettingsScreenFragment.kt`
     - `PrefSettingsFragment.kt`
     - `AlbumDetailsSettingsFragment.kt` (and `AlbumDetailsSettingsScreen` in `PrefScreens.kt`, updating `PreferencesJvmTest` `screenObjects` count accordingly!)
     - `GenericAssetsSettingsFragment.kt` (and `GenericAssetsSettingsScreen` in `PrefScreens.kt`)

### Part B — Compose Asset Feeds & `PartnersScreen`

#### 1. Why `PARTNERS` Is Separate from `AssetFeed`
- **Four Asset Feeds (`AssetFeedSource`):** `PHOTOS`, `RANDOM`, `RECENT`, and `SEASONAL` all
  display a grid of `Asset`s and open `ImmichMediaSlider` on click / Play / Shuffle. They share one
  UI (`AssetFeedScreen`), one repository (`AssetFeedRepository`), and per-source state managed by
  `AssetFeedViewModel`.
- **Partners (`PartnersScreen`):** Immich's `POST /search/metadata` has **no** `userId` filter for
  another user's library, and `GET /users/{id}/profile-image` requires `userProfileImage.read`
  (not among the required API-key permissions). Selecting a partner navigates to
  `partnerTimelineFragment(userId, userName)`. Therefore `PARTNERS` gets its own small package
  `nl.giejay.android.tv.immich.partners` (`PartnersRepository`, `PartnersUiState`,
  `PartnersViewModel`, `PartnersScreen`).

#### 2. Per-Source Behaviour Matrix (`AssetFeedSource`)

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
| **API call** | `client.listAssets(page, pageCount, random = false, order = if (sort == NEWEST_OLDEST) "desc" else "asc", contentType, isFavorite)` | `client.listAssets(page = 1, pageCount, random = true, contentType, isFavorite)` | `client.recentAssets(page, pageCount, contentType, isFavorite, monthsBack)` | `client.similarAssets(page, pageCount, contentType, isFavorite, yearsBack, periodDays)` |
| **Sort chip?** | **Yes** — cycles `NEWEST_OLDEST` ↔ `OLDEST_NEWEST` (`PhotosOrder.RANDOM` excluded, persisted to `ALL_ASSETS_SORTING`) | **No** (show `Reshuffle` chip instead!) | **No** (show `Reshuffle` chip + subtitle e.g. `"Last %1$d months"`) | **No** (show `Reshuffle` chip + subtitle e.g. `"±%1$d days · %2$d years"`) |
| **Content type chip** | Cycles `ContentType.entries` (`ALL` → `IMAGE` → `VIDEO`), persisted to `FILTER_CONTENT_TYPE` | Same (`FILTER_CONTENT_TYPE`) | Same (`FILTER_CONTENT_TYPE`) | Same (`FILTER_CONTENT_TYPE`) |
| **Favorites chip** | Toggles `ALL_ASSETS_SHOW_FAVORITES_ONLY` (persisted!) — fixes legacy `GenericAssetFragment` bug where `favoritesKey` wasn't observed reactively | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) | Same (`ALL_ASSETS_SHOW_FAVORITES_ONLY`) |
| **Day grouping** | `groupByDay = true` (`AlbumDayGrouper.group`) | `groupByDay = false` (flat 6-col grid) | `groupByDay = false` (shuffled across months) | `groupByDay = false` (shuffled across years) |
| **`hasMore` rule** | `response.canLoadMore` (`nextPage != null`) | `rawCount >= pageCount` (before client-side exclusion filtering!) | `rawCount >= pageCount` | `rawCount >= pageCount` (capped by `uniqueNew.isNotEmpty()`) |
| **Slider media count** | `hideMediaCount = !preferences.get(SLIDER_SHOW_MEDIA_COUNT)` | `hideMediaCount = true` | `hideMediaCount = true` | `hideMediaCount = true` |
| **Extra prefs to observe** | `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `RECENT_ASSETS_MONTHS_BACK`, `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` | `SIMILAR_ASSETS_YEARS_BACK`, `SIMILAR_ASSETS_PERIOD_DAYS`, `EXCLUDE_ASSETS_IN_ALBUM`, `SLIDER_LOAD_EDITED_PHOTO` |

> [!IMPORTANT]
> **Pass `monthsBack` / `yearsBack` / `periodDays` into `ApiClient.recentAssets` & `similarAssets`!**
> Today `ApiClient.recentAssets` and `ApiClient.similarAssets` call `PreferenceManager.get(...)`
> directly inside `ApiClient`. Add explicit parameters (`monthsBack: Int = PreferenceManager.get(RECENT_ASSETS_MONTHS_BACK)`,
> etc.) so `ImmichAssetFeedRepository` passes values from `AppPreferences` and unit/contract tests
> never touch `PreferenceManager`.

#### 3. Exclusion Filtering (`AssetFeedRepository`) & Legacy Fragment Deletion
- Create `app/src/main/java/nl/giejay/android/tv/immich/assets/feed/` (`AssetFeedRepository`,
  `ImmichAssetFeedRepository`, `AssetFeedModule`).
- Filter out `exclude_immich_tv` tagged assets and union of `EXCLUDE_ASSETS_IN_ALBUM` asset IDs
  (cached by `excludedAlbumIds: Set<String>` in `ImmichAssetFeedRepository`, fetched with
  `isFavorite = false` so toggling favorites reuses the cache).
- **Delete** `GenericAssetFragment.kt`, `AllAssetFragment.kt`, `RandomAssetsFragment.kt`,
  `RecentAssetsFragment.kt`, `SimilarTimeAssetsFragment.kt`, and `PartnersFragment.kt`, and remove
  their branches from `HomeSectionFragments.kt` (only `TIMELINE` and `FOLDERS` still return a
  `Fragment` there!).

#### 4. ViewModel Scoping, `AssetFeedScreen` & `PartnersScreen`
- Scope per-source state inside `@HiltViewModel class AssetFeedsViewModel` delegating each
  `AssetFeedSource` to a small internal `AssetSourceController` (<180 lines), lazily initialized
  when that tab is first opened so opening Home doesn't fire 4 search queries at once.
- `AssetFeedScreen.kt`: reuses `AssetGridContent` with `headerContent` (`Play slideshow`,
  `Shuffle` for `PHOTOS` vs `Reshuffle` for `RANDOM`/`RECENT`/`SEASONAL`, `Sort` for `PHOTOS`,
  `Content type`, `★ Favorites`), `.focusEntryTarget` on root (restoring `lastFocusedAssetId`, else
  `playRequester`, else filter chip when empty), and `InitialPlayFocus` one-shot guard.
- `PartnersScreen.kt`: `.testTag("partners_screen")`, header + count, `TvEmptyState` when empty,
  6-column `LazyVerticalGrid` of `ImmichTheme.components.PersonAvatar` monogram cards
  (`thumbnailUrl = null`), navigating to `actionHomeFragmentToPartnerTimelineFragment(id, name)`.
- Extract slider launching out of `HomeFragment.kt` if needed to keep `HomeFragment.kt` well under
  300 lines.

#### 5. Required Tests & Screenshots for Slice 4.4
- **Unit tests:** `PreferencesContractTest.storedClassicThemeFallsBackToBento`,
  `ImmichAssetFeedRepositoryTest` (tag & excluded-album filtering + caching), `AssetFeedsViewModelTest`
  (all 4 sources, reactive pref reloads keeping grid mounted, error clearing, `Reshuffle`,
  pagination stop, slider `loadMore` mutex), `PartnersViewModelTest`.
- **Compose / Roborazzi tests:** `AssetFeedScreenTest` (`bento_asset_feed_photos.png` + chip focus
  retention + slider return focus), `PartnersScreenTest` (`bento_partners.png` + empty state + rail
  focus), updated `bento_appearance.png` (without the `Classic` card).
- **E2E:** Update/verify all existing 16 scenarios + add `e2e/features/asset_feeds.feature` covering
  `Photos` (sort/favorites chips), `Random` (`Reshuffle`), `Recent`, and `Partners` empty/populated
  state.
- **PR screenshots (`pr-screenshots/feature-redesign-phase-4-asset-grids/`):**
  `appearance-no-classic.png`, `photos-feed.png`, `random-feed.png`, `partners-screen.png`.

**As built (#321):** the feed screen does **not** ask for focus when it opens — the nav rail keeps
it while the page loads, and `focusEntryTarget` only redirects a D-pad entry onto `Play`
(`InitialPlayFocus` was removed). The PR screenshots are `partners-grid.png` and
`partners-empty.png`, and the E2E suite is now 19 scenarios / 230 steps.

---

## Slice 4.5 — Compose Two-Pane `FoldersScreen` & Delete `VerticalCardGridFragment`

- **Branch:** `feature/redesign-phase-4-folders`
- **Design reference:** [folders.png](design/bento/folders.png) · [folders.html](design/bento/html/folders.html)
- **Goal:** Replace `FolderFragment` with the two-pane `FoldersScreen`, then **delete**
  `FolderFragment.kt`, `api.model.Folder` (if unused elsewhere), `VerticalCardGridFragment.kt`, and
  `GridFragment.kt`! After this slice, **zero `VerticalCardGridFragment` subclasses exist** in the
  entire project, and only `HomeSection.TIMELINE` remains in `SectionFragmentHost`.

### 1. API & Domain Model (`app/.../folders/`)
- Create immutable tree nodes (`@Immutable data class FolderNode(val name: String, val fullPath: String, val children: List<FolderNode>)`).
- Preserve leading `/` faithfully when building the tree from `GET /view/folder/unique-paths` so
  `GET /view/folder?path=<fullPath>` matches the exact string returned by `unique-paths` (add unit +
  contract tests for both `/usr/...` and relative `upload/...` paths).

### 2. State, Preview Loading & Include-Subfolders (`FoldersViewModel`)
- `FoldersUiState`: `breadcrumbs`, `currentPath`, `parentName` (`"Up to %1$s"`), `subfolders`,
  `focusedFolderPath`, `previewTitle`, `previewAssets`, `includeSubfolders` (aggregates descendant
  `fullPath` assets with session cache), `focusRequest` (when stepping up from `/a/b` to `/a`,
  restores focus onto the `b` row!), `isLoadingTree`, `isLoadingPreview`, `errorMessage`.
- Debounce `focusedFolderPath` changes (`150ms`) with an in-memory per-session `Map<String, List<Asset>>`
  cache; when at a leaf folder or focused on `"Up to ..."`, preview the current folder's own assets.

### 3. Two-Pane Compose Layout & D-Pad Focus (`FoldersScreen.kt`)
- Header: `"Folders"` + breadcrumb pills + `Include subfolders` chip (`BentoSwitch`) + `▶ Play folder`
  `TvPillButton`.
- Left pane (`280.dp`): `"SUBFOLDERS · N"` + `LazyColumn` (`folder_up` + `folder_row_<fullPath>`).
- Right pane (`weight(1f)`): `"PREVIEW · <name>"` + 5-column `LazyVerticalGrid` (`folder_preview_grid`)
  launching `ImmichMediaSlider`.
- Inner `BackHandler(enabled = state.breadcrumbs.isNotEmpty())` steps up one folder level and
  restores focus to the child row before `AppScaffold`'s `BackHandler` steps out to the nav rail.
- Update `e2e/steps/folders.steps.ts` from `android.widget.GridView` to Compose tags while keeping
  all 3 existing scenarios + adding breadcrumb/preview assertions.
- **Delete** `FolderFragment.kt`, `VerticalCardGridFragment.kt`, `GridFragment.kt`, and any now-dead
  Leanback card presenters (`CardPresenter`, etc. — check references first!) and prune their entries
  from `app/detekt-baseline.xml`.

**As built (#322):** `FolderFragment.kt`, `api.model.Folder` and `ApiClient.listFolders()` are
gone, and only `HomeSection.TIMELINE` remains in `SectionFragmentHost`. `VerticalCardGridFragment`
and `GridFragment` stay until 4b: `TimelineFragment` is still their only subclass and keeps using
`VerticalCardGridFragment.BACKGROUND_DEBOUNCE_KEY`, so cutting them now would break Timeline half a
phase early. Folder rows follow the Bento mock: the folder's first photo as the cover, the folder
name and its `24 photos · 2 videos` subtitle, with a photo-count subtitle that costs one assets
request per row (`FolderSummaryStore` runs three at a time, caches per session and reuses the
preview's fetches).

---

## Slice 4b — Compose `TimelineScreen` Rebuild & Delete Legacy Timeline Views

- **Branch:** `feature/redesign-phase-4b-timeline`
- **Goal:** Replace the 1,131-line `TimelineFragment` (for both `HomeSection.TIMELINE` and
  `partnerTimelineFragment`) with a modular, <300-lines-per-file Compose implementation on top of
  the already-tested pure engines (`TimelineMosaicLayoutEngine`, `TimelineMosaicIndex`,
  `TimelineFocusNavigator`, `TimelineScrubberModel`, `TimelineLeaveOff`), and **delete all legacy
  View/Fragment hosting scaffolding**.

### Key Design Requirements for Slice 4b
1. **Single `@HiltViewModel` `TimelineViewModel` + single `@Immutable` `TimelineUiState`:**
   - Consolidate overlapping flows into one `StateFlow<TimelineUiState>`.
   - Support optional `partnerId` / `partnerName` (for `PartnerTimelineFragment`, omitting memories,
     passing `withPartners = null`, and `allowFavorite = false` to `photoSlider`).
   - Observe `SHOW_PARTNER_PHOTOS_IN_TIMELINE` and `SLIDER_LOAD_EDITED_PHOTO` via `AppPreferences`.
2. **Modular Compose files (`app/.../timeline/`):**
   - `TimelineScreen.kt` (<250 lines): header/partner banner, memories row, `LazyColumn` of justified
     mosaic rows, right-edge `TimelineScrubber`.
   - `TimelineScrubber.kt` (<200 lines): `Up`/`Down` previews month, `Center` jumps while keeping
     scrubber focus, `Left` commits jump and focuses mosaic, `Back` cancels uncommitted preview.
   - `TimelineVideoPreviewTile.kt` (<200 lines): muted ExoPlayer preview on video tile focus dwell,
     disposed in `DisposableEffect`.
   - `PartnerTimelineFragment.kt` (~55 lines): standalone `@AndroidEntryPoint Fragment` hosting
     `TimelineScreen` for `partnerTimelineFragment` in `nav_graph.xml`.
3. **Delete all legacy Timeline & Fragment-bridge code:**
   - Delete `SectionFragmentHost.kt`, `HomeSectionFragments.kt`, `FocusPreservingHost.kt`,
     `R.id.shell_section_container`, `TimelineFragment.kt` (1,131 lines!),
     `TimelineMosaicAdapter.kt`, `TimelineMosaicLayoutManager.kt`, `TimelineScrubberView.kt`,
     `TimelineFocusVideoPreview.kt`, `MemoryPresenter.kt`, and unused Leanback XML layouts /
     `androidx.leanback` dependencies (if `AuthFragment*` / `DonateFragment` no longer need them —
     verify before removing the Gradle dependency!).
   - Prune all removed files from `app/detekt-baseline.xml`.
4. **Tests:**
   - Unit tests for consolidated `TimelineViewModel`, Robolectric D-pad journey tests + Roborazzi
     `bento_timeline.png`, and E2E `e2e/features/timeline.feature`.

---

## Phase 5 — Slideshow Chrome & Photo Details Sheet

- **Branch:** `feature/redesign-phase-5-slideshow-chrome`
- **Design references:** [slideshow.png](design/bento/slideshow.png) ·
  [slideshow.html](design/bento/html/slideshow.html) · [details.png](design/bento/details.png) ·
  [details.html](design/bento/html/details.html)
- **Scope:**
  1. **Floating glass controls bar plugin (`ControlsOverlayPlugin` in `mediaslider`):**
     - Appears on D-pad key press (auto-hides while playing), styled from `SliderStyle`.
     - Controls: `Previous`, `Pause / Resume`, `Next`, divider, `Interval`, `Shuffle`, `Details`,
       `Favorite` (when `allowFavorite`), `Overlay`.
  2. **Photo Details side sheet (`PhotoDetailsSheet`):**
     - Right-aligned translucent sheet over paused slideshow: filename & counter + `Paused` badge,
       `When`, `Where` (with coordinates/altitude), `Camera`/EXIF, `People` chips, `Description`,
       `In albums` & folder path, plus bottom actions (`Resume`, `Open album`, `Show folder`,
       `More of <Person>`).
  3. **`MediaSliderConfiguration` cleanup (P8 in `redesign.md`):**
     - Group scalar parameters into immutable `PlaybackConfig`, `ImageConfig`, `EffectsConfig`.
  4. **Build directly to the Bento tokens below (Phase 5b):**
     - Use full-pill (`999px` / `shapes.pill`) `32.dp`-tall buttons, crisp vector icons (never inline
       Unicode symbols), calm translucent surfaces, and the lime default accent (`#C6F432`) so Phase 5
       ships visually aligned on the first try.

---

## Phase 5b — Bento Design-Fidelity & "Calm UX" Polish Pass

- **Branch:** `feature/redesign-phase-5b-ux-polish` (independent of `TimelineScreen` and
  `MediaSlider`, so this can be executed either right after Phase 5 or ahead of it if desired).
- **Design references:** Every mock and HTML/CSS source in [docs/architecture/design/bento/](design/bento/README.md)
  (1920×1080 design px = 2× Android TV `dp`/`sp` at 960×540 dp).
- **Guiding principle — "Calm UX":**
  The Bento mocks feel calm, spacious, and uncrowded. Never clutter rows with per-row action button
  clusters (`▲`, `▼`, red `Remove`), heavy borders around every inactive item, or inconsistent button
  shapes/heights. Every interactive detail below comes directly from comparing the live 4K captures
  against `design/bento/html/*.html`.

### 1. Global Theme Tokens, Shapes, Button Heights & Vector Icons

1. **Default accent → Lime (`#C6F432`):**
   - Change the default from `AccentPreset.INDIGO` to `AccentPreset.LIME` in `AppearancePrefs.kt`
     (`ACCENT_COLOR`), `BentoTheme.kt`, `ThemeRegistry.kt`, `HomeUiState.kt`, and
     `AppearanceUiState.kt`.
   - Align base palette values in `BentoTheme.kt` with `design/bento/README.md` (`#0B0D10`
     background, `#15191F` surface, `#1A1F27` raised, `#232932` surfaceVariant/chip, `#2A313B`
     border).
2. **Full-pill rounding for chips and buttons (`shapes.chip` → pill):**
   - `BentoTheme.kt` currently sets `chip = RoundedCornerShape(8.dp)`, which makes filter/sort/overlay
     chips look boxy compared to the design's `border-radius: 999px`.
   - Update `TvChip` (and `BentoTheme`'s `chip` shape) to full pill (`RoundedCornerShape(50)` /
     `ImmichTheme.shapes.pill`) across People (`Most photos`, `A–Z`, `Show hidden`), Albums, Album
     details, Asset feeds, and Overlay editor.
3. **Button heights & padding (exact 2× design px → dp):**
   - **Hero / primary action buttons** (`TvPillButton` and Album details action bar buttons + Home
     `Play` button): target **`32.dp` height** (`height: 64px` in `album.html` / `home.html`),
     horizontal padding `13.dp` (`26px`), icon-to-label gap `5.dp` (`10px`). Currently `vertical =
     6.dp` renders ~`26.dp`, which is visibly too short.
   - **Filter / sort chips** (`TvChip`): target **`26.dp` height** (`height: 52px` in `albums.html` /
     `people.html`), horizontal padding `12.dp` (`24px`), full pill.
4. **Vector icons in buttons everywhere + fix vertical text-shift bug:**
   - Add an optional `@DrawableRes leadingIcon: Int? = null` (or composable slot) to `TvChip` and
     `TvPillButton`, laid out inside `Row(verticalAlignment = Alignment.CenterVertically,
     horizontalArrangement = Arrangement.spacedBy(5.dp))` with a fixed-size vector `Icon` (`12.dp`–`14.dp`).
   - **Remove all inline Unicode symbols (`"▶ "`, `"★ "`) from button label strings.** Putting `"★ "`
     inside `Text` pulls a fallback-font glyph with taller vertical metrics and visibly shifts the
     entire `Favorites` button/text downward compared to adjacent chips.
   - Place crisp vector icons on every button where the Bento design has one:
     - **Album details:** `Play slideshow` (play), `Shuffle` (shuffle), `Oldest first` / `Newest first`
       (sort), `Favorites` (star), `Use as screensaver` (moon).
     - **Albums:** `Search albums` (search), `Last updated` (sort), grid-density toggle (grid),
       `Shared` badge (people/share glyph).
     - **Home:** `Play` (play), `Random` (shuffle).
     - **Settings & Overlay editor:** leading `≡` grip handles on reorderable rows.

### 2. Navigation Rail & Screen Header Insets (`AppScaffold.kt`, `BentoHomeScreen.kt`)

1. **Calm, unboxed rail icons:**
   - Remove persistent rounded-square outlines around unfocused `NavRailButton`s. Unfocused rail
     items sit bare on the background; only the selected item gets a subtle translucent accent pill
     (`colors.accent.copy(alpha = 0.14f)`, `36.dp × 32.dp`, `10.dp` radius = `72×64px` / `20px` in
     `home.html`) and the focused item gets the focus ring.
2. **Tighter horizontal/top inset ("Tonight" padding):**
   - In `home.html`, the rail occupies `left: 32px; width: 96px` (right edge `128px` = `64.dp`) and
     content starts at `left: 168px` (`84.dp`), leaving a **`20.dp` (`40px`)** gap from the rail —
     not `32.dp` (`spacing.screenHorizontal`), which currently pushes `"Tonight"` too far right.
   - Tighten the header top/left padding (`start = 20.dp` when next to a left rail, `top = 20.dp`–`24.dp`,
     matching `top: 52px` / `left: 168px` in `home.html`).

### 3. Home Screen (`BentoHomeScreen.kt`, `BentoHomeTiles.kt`, `BentoBottomTiles.kt`, `HomeViewModel.kt`)

1. **Fix empty-hero `"BR"` monogram:**
   - When Immich has no memories (`heroCard == null`), `BentoHeroTile` currently passes `url = null`
     and `fallbackLabel = "Browse your library"`, causing `ImmichAsyncImage` to render `"BR"` on a
     dark empty tile.
   - Fall back to a real photo from the library (e.g. first `recentAssets` or `randomAssets`
     thumbnail URL) for the hero backdrop, and **never** render a 2-letter monogram on the hero tile.
   - Ensure the hero `Play` pill uses the same `32.dp` height as other primary action buttons.
2. **Screensaver tile toggle:**
   - Replace the small 28 dp moon badge in `BentoScreensaverTile` with a real on/off pill toggle
     (`32.dp × 18.dp` = `64×36px` in `home.html`) and richer two-line status text (e.g. idle trigger
     + source/interval summary).
3. **Seasonal, Recent & Albums tiles:**
   - **Seasonal:** Show a concrete subtitle (month/year span + count when available) instead of the
     static `"Photos from this time of year"`.
   - **Recent:** Show the `+<N> this week` / recent count pill badge in the top-right corner.
   - **Albums:** Show `"<N> shared with you"` when `sharedCount > 0`, falling back to `"in your library"`.

### 4. Albums Screen (`AlbumsScreen.kt`)

1. **Album search field:** Add the `"Search albums"` pill control top-right (`height = 28.dp`,
   `width = 190.dp`, full pill, leading search vector icon) to filter albums by name.
2. **Grid-density toggle:** Add the grid-density icon button next to the `"Last updated"` sort chip.
3. **Poster-style cards:** Move the album title and subtitle (`"<N> items · <date/year>"` or
   `"Shared by <owner> · <N> items"`) **below** the borderless rounded cover image (`12.dp` radius)
   instead of overlaid inside a filled card; add the share vector glyph to the shared badge.
4. **Full-pill toolbar chips** with a leading sort icon on `"Last updated"`.

### 5. Album Details Screen (`AlbumDetailsScreen.kt`, `AssetGridContent.kt`)

1. **Album title font size:** Increase from `typography.display` (`24.sp`) to **`38.sp`** (`76px`
   in `album.html`, SemiBold, tight tracking) so the hero title has the design's editorial weight.
2. **Full-width 7-column photo grid:** Fix the day-grouped grid layout so tiles fill the entire
   content width in **7 columns** (currently 6 columns stopping ~250 px short of the right margin).
3. **Action bar buttons:** `32.dp` tall full-pill buttons with leading vector icons on every button,
   sort wording `"Oldest first"` / `"Newest first"`, and consistent vertical alignment (no `"★ "`
   baseline shift).
4. **Hero polish:** Lighten the hero gradient scrim so the cover photo is clearly visible, and
   optionally render overlapping face chips in the hero's bottom-right corner when album assets
   include people. Keep the nav rail visible if consistent with `album.png` (or document if
   intentionally full-bleed).

### 6. People Screen (`PeopleScreen.kt`, `DefaultComponents.kt`)

1. **Single-row header with right-aligned pill chips:** Move `Most photos`, `A–Z`, and `Show hidden`
   (all full-pill `26.dp` chips) onto the **right side** of the `"People <count>"` title row
   (`people.html`), instead of left-aligned on a second row underneath the title.
2. **Bare circular avatars + photo counts:** Remove the filled rounded card box around each person
   in `PersonAvatar`; render the circular face image (`110.dp` = `220px`) directly on the page
   background with the focus ring around the circle itself, followed by the person's name and
   **photo count** (`"1,204 photos"`) underneath.
3. **"Unnamed" tile in the grid:** When unnamed faces exist, render an `"Unnamed"` circular group
   tile (person outline icon, `"Unnamed"`, `"<N> faces · name them in Immich"`) in the grid instead
   of a small subtitle line under the header.

### 7. Overlay Editor Refactor (`OverlayEditorScreen.kt`) — "Calm UX"

1. **Full-pill segmented controls:** Replace boxy `8.dp` chips with `999px` pill segmented tracks
   (`#15191F` track, `2.5.dp` inset, active segment `#F2F4F7` with `#0B0D10` text) for:
   - `Layout for` (`Slideshow` | `Screensaver`)
   - `Text size` (`S` | `M` | `L` | **`XL`**)
   - `Readability` (`Soft shadow` | `Glass chip` | `None`)
   - `Visibility` (`Always` | `Fade after 10 s`)
2. **`Screensaver uses same layout` toggle:** Wire the existing `SCREENSAVER_USES_SLIDER_OVERLAY`
   pref as a calm pill toggle in the top-right header (replacing the prominent `Reset defaults`
   button; move reset to a quiet secondary action).
3. **Calm right-hand field list with hamburger grip & long-press reorder:**
   - **Delete the per-row `↑`, `↓`, and loud red `Remove` buttons.**
   - Render each field as a clean `38.dp` (`76px`) rounded row (`9.dp` radius, `#15191F`) with ONLY:
     1. Leading **3-line hamburger/grip icon (`≡`)**.
     2. Field name.
     3. Trailing subtle pill showing size/emphasis (`Small`, `Large · headline`).
   - **D-pad interaction:**
     - **Long-press OK** enters reorder mode for that row: the leading `≡` swaps to an accent `▲▼`
       indicator (`overlay.html` line 114), D-pad `Up`/`Down` moves the field, and `OK`/`Back` exits
       reorder mode.
     - Short-press `OK` opens a clean inline/popover action (cycle size/headline emphasis or remove
       field) — zero bright red buttons on the main canvas.
   - Add the quiet dashed `"+ Add field to this zone"` row underneath the zone's fields, and style
     available fields as calm `1.dp`-bordered full-pill chips (`#2A313B`).
   - Load a real sample photo (or bundled fallback photo when unauthenticated) in the live preview
     instead of an empty gradient.

### 8. Settings Hub & Appearance Refactor (`SettingsHubScreen.kt`, `AppearanceScreen.kt`) — "Calm UX"

1. **Borderless category list:** Remove the outlined borders around every inactive category button in
   the Settings left rail; use borderless `30.dp` (`60px`) rows with subtle raised highlight on the
   selected category and focus ring only on the focused row (`settings.html` / `appearance.html`).
2. **Calm Home & Menu list (hamburger grip + long-press reorder):**
   - Remove the busy per-row `▲` / `▼` buttons and heavy outer pill borders!
   - Each row has: leading **3-line hamburger/grip icon (`≡`)**, section name (with muted `"· hidden"`
     suffix when toggled off), and a pill toggle switch on the right.
   - **Long-press OK** enters reorder mode (swapping `≡` to accent `▲▼`, `Up`/`Down` moves the
     section, `OK`/`Back` drops it). Short-press `OK` toggles visibility.
3. **Flatter, calmer Slideshow settings + Live Preview:**
   - Surface the core slideshow controls (`Interval` `− 8 s +` stepper, `Transition` pill selector
     `Fade | Slide | Ken Burns`, `Merge portrait photos` toggle, `High-resolution thumbnails` toggle,
     and `Photo overlay · Edit layout ›`) directly on one clean Slideshow pane instead of burying them
     two submenus deep.
   - Add the right-hand **Live Preview** card (`settings.png`) that updates live as options change,
     with the quiet `"Press OK to toggle · ◀ to go back"` hint underneath.

### 9. Rich Visual-Audit Demo Seeder (`e2e` / Screenshot Verification)

Whenever running a visual design audit or capturing PR screenshots against the Docker Immich stack,
seed realistic data so no screen shows empty/black placeholders:

- **Recent photos:** Upload assets with `fileCreatedAt` within the **last 7 days** (not only 2022–2023)
  so `Home → Recent` populates all 3 photo thumbnails and its weekly count badge.
- **People thumbnails:** Ensure seeded people actually serve `200 OK` from `GET /people/{id}/thumbnail`
  (assign `featureFaceAssetId` via `PUT /people/{id}` and trigger/wait for Immich's thumbnail/face
  thumbnail job, or verify thumbnail readiness before capturing) so People cards and the Home People
  tile display real face portraits instead of monograms.
- **Memories / Home hero:** Create an `"on_this_day"` memory via `POST /memories` for today's date
  so the Home hero shows a real photo + `"MEMORY · 3 YEARS AGO TODAY"` (and separately verify the
  no-memories fallback shows a library photo, never `"BR"`).
- **Valid non-empty Folders:** Mount a small read-only demo folder tree (e.g.
  `/demo-library/2025/Longs Peak`, `Estes Park`, `Boulder street art`, `Portraits`) into the Immich
  container and scan it via `POST /libraries` + `POST /libraries/{id}/scan` (or enable a storage
  template) so `FoldersScreen` renders real nested folders, real cover thumbnails, real photo counts,
  and a populated 5-column preview grid.
- **Shared album & EXIF metadata:** Verify `PUT /albums/{id}/users` succeeds with a second user so
  `My albums` / `Shared with me` chips and shared badges render, and populate EXIF dates/locations so
  Album details headers and day subtitles show places.

### 10. Required Verification for Phase 5b

- Re-record all affected Roborazzi baselines (`:app:recordRoborazziDebug`) and verify
  `.\gradlew.bat assembleDebug test detekt :app:verifyRoborazziDebug`.
- Add/update unit & Robolectric tests for: lime default accent, long-press reorder mode in both
  `OverlayEditorScreen` and `AppearanceScreen`, `Screensaver uses same layout` toggle, album search,
  people photo counts + `Unnamed` tile, hero fallback without `"BR"`, and 7-column album details.
- Run full E2E suite + capture fresh 4K device screenshots against the rich demo seeder, stack them
  against `docs/architecture/design/bento/*.png`, and push to `pr-screenshots/feature-redesign-phase-5b-ux-polish/`.

### 11. Implementation status (`feature-redesign-phase-5b-ux-polish`)

Implemented, with unit/Robolectric coverage and refreshed Roborazzi baselines:

1. **Tokens, shapes, icons (§1):** lime default accent, the design palette, `shapes.thumbnail`
   (8 dp) for photo tiles while chips/buttons stay full pills, 32 dp primary and 26 dp filter
   heights, `leadingIcon` on `TvChip`/`TvPillButton`, and `ic_bento_*` vectors replacing every
   typographic glyph inside a button (`▶`, `★`, `‹`, `›`) — including the pref rows' link chevron
   and choice caret, which used `›`/`▴`/`▾` text before.
2. **Rail and insets (§2):** bare rail icons, translucent accent pill on the selected item, focus
   ring only on the focused one; the header starts 20 dp after the rail so "Tonight" is not pushed
   right.
3. **Home (§3):** hero never renders a monogram and falls back to the first library photo
   (`heroFallbackThumbnailUrl`), screensaver tile has a real on/off pill toggle plus two-line status,
   seasonal tile shows `"<Month> past"` and the month/year span, Recent shows `+<N> this week`, the
   Albums tile shows `<N> shared with you`, Recent thumbs are landscape and rounded.
4. **Albums (§4):** search pill with a search icon, grid-density button, borderless poster cards,
   `"<N> items · updated today"` / `"… · Jun 2023"` meta, sort icon on `Last updated`.
5. **Album details (§5):** 38 sp title, seven-column day grid, rounded tiles with vector video and
   favorite badges, icon on every action pill, `Oldest first` / `Newest first` wording, lighter hero
   scrim, and no hero monogram for an album without a cover.
6. **People (§6):** one header row with right-aligned pill chips, bare 110 dp circular avatars, photo
   counts grouped per locale (`1,204 photos`, reading Immich 2.x's `assets` field from
   `/people/{id}/statistics`), D-pad Up exit from top-row avatars to the sort pills even on a
   partial row, and the `Unnamed` tile with a two-line `2 faces · name them in Immich` subtitle.
7. **Overlay editor (§7):** pill segmented tracks, `Use slideshow overlay` toggle in the header (always
   visible while editing the slideshow layout), grip rows with long-press reorder instead of
   per-row `▲`/`▼`/`Remove`, dashed `+ Add field` row, `AVAILABLE FIELDS` caption, bundled sample
   photo in the live preview.
8. **Settings (§8):** borderless category rail, Home & Menu rows with a grip, `· hidden` suffix,
   pill toggle and long-press reorder, one flat Slideshow pane (interval stepper, transition pills,
   merge portraits, high-resolution thumbnails, `Photo overlay · Edit layout`) next to the
   `LIVE PREVIEW` card — preview text drawn on the photo, hint underneath — with the design's short
   one-line row descriptions.
9. **Demo seeder (§9):** `e2e/support/demo_library.ts` + `generate_demo_library.ts` generate a nested
   folder tree that `docker-compose.e2e.yml` mounts read-only into the Immich container;
   `e2e/steps/rich_demo.steps.ts` scans it and seeds recent uploads, people and memories.
10. **Folders:** breadcrumbs are calm raised pills (the current segment is no longer a white
    "active filter" chip), each folder row shows its first photo as the cover with the folder glyph
    only for empty folders and while the cover loads, `N photos · M videos` counts, and the
    five-column preview grid.

Verified on unit/Robolectric + detekt + Roborazzi + full 20-scenario E2E on `Television_4K` +
4K screenshots (`pr-screenshots/feature-redesign-phase-5b-ux-polish/`).

Known deviations and follow-ups:

- **Detail screens have no nav rail.** `album.png` keeps the rail, but `AlbumDetailsScreen` and
  `PersonAssetsScreen` are full-screen destinations. Showing it again means hosting those screens
  inside `AppScaffold`; that is a navigation change, so it is a follow-up rather than part of 5b.
- **Hero face chips** (`album.png`, bottom-right of the hero) are not implemented — §5.4 marks them
  optional.
- **Album cards show a single theme preview.** The design's three previews need the second theme,
  which is Phase 6 scope.
- **Legacy theme badges.** `DefaultComponents.MediaCardBadge` still draws `VIDEO`/`★`/`✓` text for
  the non-Bento theme; only the Bento components were polished.

---

## Phase 6 — Second Theme (`Ambient` or `Gallery`)

- **Branch:** `feature/redesign-phase-6-second-theme`
- **Scope:**
  1. Implement the second `AppTheme` (`ThemeId.AMBIENT` — full-bleed hero backdrop + horizontal
     rows, or `ThemeId.GALLERY` — editorial typography + museum mosaic) using **only** `ThemeTokens`,
     `ThemeComponents` overrides, and a new `HomeRenderer`, and add it to `AVAILABLE_THEMES` in
     `AppearanceScreen` with a miniature preview in `AppearancePreviews`.
  2. Add Roborazzi screenshot matrix covering both themes across key screens + E2E theme-switching
     verification.
