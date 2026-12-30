# Redesign architecture plan

Status: **accepted** — decisions recorded in [decisions/](decisions/) (0001–0004).
Design reference: every Bento screen is in [design/bento/](design/bento/README.md) as a PNG plus
its HTML source, with the design tokens. Direction C, "Bento", is the first theme to build; Ambient
(A) and Gallery (B) must be addable later without touching screens.

Engineering rules that apply to all of this live in [AGENTS.md](../../AGENTS.md).
Slice-by-slice progress tracker and detailed implementation specs for remaining phases live in [roadmap.md](roadmap.md).

## Goals

1. A themeable UI: a theme supplies design tokens, a small set of components and a home layout.
   Screens are written once and work under every theme.
2. User customisation: theme, accent colour, navigation position (left / top / right), and which
   home sections and menu entries are shown, in what order.
3. A new photo overlay model (zones instead of left/right lists) for both slideshow and
   screensaver, migrated from today's settings without users losing their setup.
4. Do it incrementally. The app ships after every phase; nothing is a big-bang rewrite.

Non-goals: changing the Immich API layer, the timeline mosaic logic, or the slideshow engine
(pager, ExoPlayer, `TouchImageView`) beyond what the overlay and controls need.

## What exists today (and what we keep)

| Area | Today | Verdict |
|------|-------|---------|
| UI | Leanback fragments (`BrowseSupportFragment`, presenters, `GridFragment`), Navigation component + safe-args | Replaced screen by screen with Compose for TV, hosted in the existing nav graph. |
| Preferences | Sealed `Pref<T, PREF, PREFTYPE>` + `data object` prefs, `PrefScreen`/`PrefCategory` trees, `PreferenceManager` | **Keep.** Small changes proposed below (P1–P3). |
| ViewModels | `ViewModel`s with injected suspend functions returning `Either`, `StateFlow` out (`TimelineViewModel`) | **Keep**, and use it for every new screen. |
| Slider | `mediaslider` module with view / controller / key-event plugins | **Keep the plugin idea**; tighten the contract (P4). |
| Metadata | `MetaDataItem` sealed class (type + align + font size + padding + view inflation + value lookup), two `MetaDataAdapter` `ListView`s, JSON under `meta_data_<SCREEN>_<ALIGN>` | **Replace** with the zone model below (P5). |
| Home menu | Leanback headers; hidden items stored in `HIDDEN_HOME_ITEMS` as translated header names | **Replace** with stable ids (P6). |
| DI | Manual: `ApiClient.getClient(config)`, `PreferenceManager` object | Move to Hilt (P7, ADR 0003). |
| JSON | Gson for API models and stored metadata | Replace with kotlinx.serialization (ADR 0004). |
| Tests | ~30 JVM/Robolectric tests, good coverage of timeline and screensaver loading | Extend with screenshot, API-contract and E2E layers. |

## Target structure

```
app/src/main/java/nl/giejay/android/tv/immich/
  ui/
    theme/          ThemeTokens, AppTheme, ThemeId, ThemeRegistry, LocalAppTheme
    theme/bento/    Bento tokens + component overrides + home renderer
    components/     Default components (MediaCard, PersonAvatar, Chip, Toggle, FocusRing, …)
    shell/          AppScaffold (nav position), NavRail / TopNav, NavDestination
  album/            AlbumsScreen, AlbumDetailsScreen, AlbumsViewModel, AlbumsUiState …
  people/ folders/ settings/ home/ …   (same shape per feature)
  overlay/          OverlayLayout prefs, migration, editor screen
mediaslider/.../overlay/   OverlayLayout model, field resolvers, zone renderer
```

Each feature package holds `XxxScreen.kt` (composable, state in / events out), `XxxViewModel.kt`,
`XxxUiState.kt`. A screen never talks to the API or `PreferenceManager` directly.

## Theme framework

```kotlin
data class ThemeTokens(
    val colors: ThemeColors,          // background, surface, onSurface, muted, accent, …
    val typography: ThemeTypography,  // display, title, body, label
    val shapes: ThemeShapes,          // card, chip, tile radii
    val spacing: ThemeSpacing,
    val focus: FocusStyle,            // RING, GLOW, OUTLINE (+ scale)
)

interface ThemeComponents {
    @Composable fun MediaCard(model: MediaCardModel, modifier: Modifier)
    @Composable fun PersonAvatar(model: PersonModel, modifier: Modifier)
    @Composable fun NavItem(item: NavDestination, selected: Boolean, modifier: Modifier)
    // Only what genuinely differs between themes. Start with these three; add when a theme needs it.
}

fun interface HomeRenderer {
    @Composable fun Render(sections: List<HomeSectionState>, modifier: Modifier)
}

data class AppTheme(
    val id: ThemeId,
    val tokens: ThemeTokens,
    val components: ThemeComponents,
    val home: HomeRenderer,
)
```

- The active theme is provided through a `CompositionLocal` at the root, built from prefs
  (`THEME`, `ACCENT_COLOR`, `NAV_POSITION`).
- Bento is the first `AppTheme`. Gallery / Ambient later = new tokens, a few component overrides
  and their own `HomeRenderer` (Bento: tile grid, Ambient: hero + rows, Gallery: mosaic).
  No screen code changes.
- `AppScaffold(navPosition, destinations, content)` places a rail left/right or a bar on top.
  The destination list is the same ordered, filtered list the home layout uses.
- The slideshow stays View-based. Its chrome (overlay text, controls) receives a plain
  `SliderStyle` data class (colours, text sizes, accent) mapped from the theme, so `mediaslider`
  never depends on the app's theme code.

**Keep it small:** themes change tokens, a handful of components and the home layout. If a theme
"needs" a different screen structure, that's a design discussion, not a new extension point.

## Photo overlay (zones)

```kotlin
enum class OverlayZone { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT }
enum class FieldSize { SMALL, MEDIUM, LARGE, HEADLINE }
enum class TextBrightness { DIM, SOFT, FULL }

data class OverlayField(
    val type: MetaDataType,
    val size: FieldSize = FieldSize.defaultFor(type),
    val bold: Boolean = true,
    val color: OverlayTextColor = OverlayTextColor.DEFAULT,  // the theme's text colour
    val shadow: Boolean? = null,                             // null follows the layout's readability
    val number: Int = 0,                                     // tells spacers apart
)

data class OverlayLayout(
    val zones: Map<OverlayZone, List<OverlayField>>,
    val textScale: TextScale = TextScale.M,
    val readability: Readability = Readability.SHADOW,   // SHADOW, GLASS, NONE
    val visibility: OverlayVisibility = OverlayVisibility.ALWAYS,
    val textBrightness: TextBrightness = TextBrightness.FULL,
)

fun interface FieldResolver {
    suspend fun resolve(item: SliderItem, position: SlidePosition): String?
}
```

- `MetaDataType` stays the field catalogue (it is already a clean enum). Each type maps to one
  `FieldResolver`; `CLOCK` is rendered live by the renderer, not resolved. A `null` value means
  "skip this field" — that's how "no location for this photo" works.
- The model has no Android views in it. One `OverlayZoneRenderer` (View-based for now) turns a
  zone's resolved values into views and owns all layout.
- Text brightness applies to the whole layout. The preview and player scale the theme text
  or field colour's RGB channels to 60%, 80% or 100%, preserving alpha. Each field keeps its own
  size, weight, colour and shadow when reordered. Existing layouts default to full brightness and bold.
- `MetaDataType.SPACER` is empty space instead of data, and the only type a layout can hold more than
  once. Identify a field by `OverlayField.key`, not by its type. `withoutLooseSpacers` drops spacers
  without a field on both sides, so a field without data leaves no gap.
- **Merged portrait pairs:** today the left list follows the main photo and the right list the
  secondary photo. Keep that: left zones resolve against the main item, right zones against the
  secondary item, the centre zone against the main item.
- Prefs: `SLIDER_OVERLAY_LAYOUT` and `SCREENSAVER_OVERLAY_LAYOUT` (typed JSON prefs, see P3) and
  `SCREENSAVER_USES_SLIDER_OVERLAY` (boolean).
- `MediaSliderConfiguration.metaDataConfig` and `showDateTopLeft` are replaced by one
  `overlay: OverlayLayout`. `MetadataViewPlugin` and `DateOverlayViewPlugin` are replaced by one
  `OverlayViewPlugin`.

**Migration** (`OverlayLayoutMigration`, pure function, fully unit-tested):

| From | To |
|------|----|
| `meta_data_<SCREEN>_LEFT` items | `BOTTOM_LEFT`, same order |
| `meta_data_<SCREEN>_RIGHT` items | `BOTTOM_RIGHT`, same order |
| `fontSize` | nearest `FieldSize` (≤16 S, ≤20 M, ≤32 L, else HEADLINE) |
| `padding` | dropped — spacing comes from the theme |
| `showDateTopLeft = true` | `DATE` added to `TOP_LEFT` |
| no stored metadata yet | today's fallback (`get…MetaDataFromOldPrefs`) converted the same way |

Old keys stay untouched for one release so a downgrade still works, then get removed.

## Proposed changes to existing patterns

Each is a proposal. Agreed ones become ADRs in `decisions/`.

**P1 — Pref titles as `@StringRes`.** Every pref calls `ImmichApplication.appContext!!.getString(…)`
while its `data object` initialises. That needs a live app context to even load the class (so
pure JVM tests of prefs are impossible) and freezes the language at first access. Change
`Pref(title: String, summary: String)` to `Pref(@StringRes titleRes, @StringRes summaryRes)` and
resolve where shown. Mechanical change; no stored data affected.

**P2 — Split `Preferences.kt` by feature** (705 lines) into `ScreensaverPrefs.kt`,
`SliderPrefs.kt`, `ViewPrefs.kt`, `HomePrefs.kt`, … in the same package. No behaviour change.

**P3 — `JsonPref<T>` for structured settings.** Today structured data bypasses the `Pref`
pattern (`PreferenceManager.saveMetaData` builds keys by hand). Add a `JsonPref<T>` base with a
default, a serializer and a `migrate(sharedPreferences)` hook, so overlay layout and home layout
are ordinary prefs: `PreferenceManager.get(SLIDER_OVERLAY_LAYOUT)`.

**P4 — Slider plugin contract** *(accepted, ADR 0002)*. Keep plugins, simplify the contract:
- Plugins are already created fresh per slider session (`createEnabledSliderPlugins`), yet
  `SliderViewPlugin<T>` also threads a separate `state: T?` through every callback — and some
  plugins keep fields anyway (`DateOverlayViewPlugin.dateView`). Pick one: plugins own their state
  as private fields; drop the generic `T`.
- Plugins currently find views by ids in the shared slider layout
  (`R.id.metadata_view_left/right`). A plugin should create and own its views in `attachView`, so
  removing a plugin removes its UI.

**P5 — Metadata model split.** Covered above: `MetaDataItem` currently mixes data, JSON
construction, view inflation and value lookup. It becomes `OverlayField` (data) + `FieldResolver`
(values) + `OverlayZoneRenderer` (views).

**P6 — Home layout with stable ids.** `HIDDEN_HOME_ITEMS` stores translated header names, so
switching the TV language un-hides everything. Introduce `enum class HomeSection` (TIMELINE,
MEMORIES, ALBUMS, PHOTOS, PEOPLE, RANDOM, RECENT, SEASONAL, FOLDERS, PARTNERS, …) and
`HOME_LAYOUT: JsonPref<List<HomeSectionSetting>>` (section + visible, in order). One-time
migration maps names in the current locale to ids.

**P7 — Hilt** *(accepted, ADR 0003)*. Hilt modules provide the API client, repositories and an
injectable preferences facade; ViewModels are `@HiltViewModel` and depend on small interfaces.

**P8 (later, low priority) — `MediaSliderConfiguration`.** 25 constructor parameters, several
`var`s. Group into small immutable data classes (`PlaybackConfig`, `ImageConfig`, `EffectsConfig`)
when the overlay change touches it anyway.

## D-pad focus rules

Every screen follows the same three rules; `AppScaffoldFocusTest`, `BentoHomeScreenTest`,
`SettingsHubFocusTest` and the e2e `navigation`, `content_focus` and `settings_navigation` features
pin them.

1. **Entering a menu lands on its selected item**, never on the item geometrically nearest to where
   focus came from. Use `Modifier.focusEntryTarget { requesterOfSelected }` on the menu (nav rail,
   top bar, settings categories).
2. **Entering content returns to the item focused there last**, else its first item:
   `Modifier.focusMemory(firstItem)` (Bento home, Appearance), `PaneFocusState` where a pane also
   moves focus itself (settings prefs), and `FocusPreservingHost` for View-based section fragments.
   Grids inside a lazy container target the entry item explicitly with
   `Modifier.focusEntryTarget { firstItem }` (`AlbumsScreen`, `PeopleScreen`, the asset feeds), since
   the lazy layout is a focus group of its own.
   A content screen never requests focus on first composition: that would take the D-pad away from
   the nav rail the moment the section opens.
   Don't use Compose's `focusRestorer` for this: in the shell it fell back to the nearest item on
   first entry. Both helpers redirect only D-pad entries; an explicit `requestFocus` keeps its target.
3. **When content is replaced under the focused item** (drill-down, collapse), the ViewModel says
   where focus goes next (`PaneFocusRequest`) and the screen moves it there; focus is never left to
   wherever Compose re-homes it.

**`ScreenLinkPref`** (new `Pref` type): a pref that opens another `PrefScreen`. Replaces
`ActionPref` lambdas that navigated to a settings screen by key; the Compose settings hub opens the
target in place, so its `onClick` answers `false` and the renderer does the navigation.

## Cautionary example: the timeline package

The timeline was largely generated and lightly reviewed. It works, but it is the hardest part of
the app to read or change, and it shows what the rules in AGENTS.md are meant to prevent:

- `TimelineFragment` is 1,180 lines with ~40 functions and ~20 mutable fields. It mixes layout,
  D-pad focus routing, scrubber interaction, video preview playback, prefetch timing, memories
  and navigation in one class.
- `TimelineViewModel` (471 lines) holds several overlapping flows (`buckets`, `bucketAssets`,
  `days`, `layout`) instead of one `TimelineUiState`.
- The pure helpers *are* tested (layout engine, mosaic index, scrubber model, leave-off,
  ViewModel), but the fragment, `TimelineMosaicAdapter`, `TimelineScrubberView`,
  `TimelineFocusNavigator` and `TimelineFocusVideoPreview` are not, and that is where the
  tricky behaviour lives.

Plan: rebuild it last (phase 4b) as a Compose screen on top of the already-tested pure pieces
(`TimelineMosaicLayoutEngine`, `TimelineMosaicIndex`, `TimelineScrubberModel`), with:
one `TimelineUiState`; focus/scrub behaviour in small classes with unit tests; video preview as
its own component; Robolectric/Compose UI tests for D-pad journeys (scroll, scrub to a month,
open a photo, return to the same position). Until then: bug fixes only, no new features in
`TimelineFragment`.

## Testing infrastructure

- **Per PR (CI `./gradlew test`):** JVM + Robolectric tests, Roborazzi screenshots per theme ×
  key screen (Home, Albums, Album details, Settings, Overlay editor), MockWebServer contract tests
  with Immich JSON fixtures recorded from a v3 server.
- **Nightly E2E:** `e2e/docker-compose.yml` runs a pinned Immich v3 (server, Postgres, Redis;
  machine learning disabled). A seed script creates a user, an API key, albums, people and uploads
  a small set of CC0 fixture photos. GitHub Actions starts an Android TV emulator
  (`reactivecircus/android-emulator-runner`, TV image) pointed at it and runs a handful of
  instrumented journeys: sign in with API key, open album, start and pause slideshow, change an
  overlay zone and see it applied, hide a home section.
- The public demo server is for manual smoke tests only (shared, mutable, outside our control).

## Phases

Each phase is one or a few PRs and leaves the app shippable.

0. **Guardrails** *(done).* AGENTS.md, detekt with a baseline for existing code, Roborazzi, MockWebServer contract tests with
   recorded Immich v3 fixtures, kotlinx.serialization + Hilt set up, P1, P2.
1. **Overlay model** *(done).* P3 (`JsonPref<T>` on kotlinx.serialization), P4 for the overlay plugin, P5,
   migration + tests, `OverlayViewPlugin` in the current slider. Users see the same overlay as
   before, now coming from the new model.
2. **Compose foundation** *(done).* Compose for TV dependency, `ThemeTokens`/`AppTheme`/Bento, base
   components, Roborazzi baselines. First Compose screen: the overlay editor (self-contained,
   high value). Retrofit moves to kotlinx.serialization once contract tests are green; Gson removed.
3. **Shell and home** *(done).* P6, P7, `AppScaffold` with nav position, Bento home, Appearance settings.
4. **Screens** *(in progress — see [roadmap.md](roadmap.md)).* Albums (#318), Album details (#319),
   People + Person assets (#320), the asset feeds (`Photos`, `Random`, `Recent`, `Seasonal`) with
   `Partners` (#321) and the two-pane `Folders` screen (#322, which also deleted `FolderFragment`
   and the `Folder` tree model) are done, along with the inline Settings hub (#314). #321 also deleted
   `ThemeId.CLASSIC`, `ClassicHomeFragment` and the Leanback settings dialogs, so no theme checks or
   dual Leanback paths may come back: every remaining slice **deletes** the legacy fragment of the
   screen it migrates ([roadmap.md](roadmap.md) has the per-slice detail):
   - **Slice 4b (NEXT):** `TimelineScreen` Compose rebuild + delete legacy `TimelineFragment`,
     `VerticalCardGridFragment`, `GridFragment` and `SectionFragmentHost` — see "Cautionary example"
     above. (`TimelineFragment` is `VerticalCardGridFragment`'s last subclass, which is why those two
     outlived slice 4.5.)
5. **Slideshow chrome.** Controls bar, details panel, `SliderStyle` from the theme. P4 and P8
   while in there.
6. **Second theme.** Gallery or Ambient — the real test of the framework.

## Decisions

| # | Question | Decision |
|---|----------|----------|
| Q1 | UI toolkit for new screens | Compose for TV — [ADR 0001](decisions/0001-compose-for-tv.md) |
| Q2 | Slider plugin contract (P4) | Plugins own state and views — [ADR 0002](decisions/0002-slider-plugins-own-state-and-views.md) |
| Q3 | Per-field overlay padding | Dropped in the migration; spacing comes from the theme |
| Q4 | Dependency injection | Hilt — [ADR 0003](decisions/0003-hilt-for-dependency-injection.md) |
| Q5 | JSON library | kotlinx.serialization, Gson removed — [ADR 0004](decisions/0004-kotlinx-serialization-replaces-gson.md) |
| Q6 | Minimum API level | Unchanged at 24 (Compose for TV needs 21+); older devices are not supported |
