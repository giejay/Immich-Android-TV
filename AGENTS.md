# AGENTS.md

Rules for anyone changing this codebase — human or AI agent. Read this before writing code.
The goal is a codebase that stays small, readable and testable as it grows. When a rule here
conflicts with "getting it done quickly", the rule wins; when a rule seems wrong, raise it in the
PR instead of quietly working around it.

Architecture: [docs/architecture/redesign.md](docs/architecture/redesign.md).
Active slice-by-slice implementation roadmap ("implement next phase"): [docs/architecture/roadmap.md](docs/architecture/roadmap.md).

## Project map

| Path | What lives there |
|------|------------------|
| `app/` | The Android TV app (`nl.giejay.android.tv.immich`), one package per feature: `album`, `assets`, `people`, `timeline`, `screensaver`, `settings`, `home`, … |
| `app/.../api` | Retrofit client and models for the Immich server API. |
| `app/.../shared/prefs` | Typed preferences: `Pref` hierarchy, `PrefScreen`/`PrefCategory` trees, `PreferenceManager`. |
| `mediaslider/` | Slideshow/viewer library module: pager, ExoPlayer, and the plugin system (`plugin/`). Must not depend on `app`. |

Build and test:

```
./gradlew assembleDebug test detekt
```

- Local builds need `app/src/main/res/values/strings-other.xml` (copy
  `app/strings_other.xml.example`) and `app/google-services.json` (copy
  `app/google-services.example`). Both are gitignored.
- **Windows:** KSP's incremental mode fails with "this and base files have different roots" when
  the Gradle cache and the project are on different drives, so `gradle.properties` sets
  `ksp.incremental=false`. Keep it unless KSP fixes the bug.
- detekt rules live in `config/detekt/detekt.yml` (overrides only). Existing findings are frozen in
  each module's `detekt-baseline.xml`; never add new entries to a baseline to get a build green —
  fix the code. Remove entries when you fix old findings.

## Patterns we keep

Follow the existing pattern before inventing a new one. These are the established ones.

- **Typed preferences.** Every setting is a `data object` extending a `Pref` subtype
  (`BooleanPref`, `EnumPref`, `IntListPref`, …) and is read/written through
  `PreferenceManager.get/save`. Settings screens are declared as `PrefScreen` → `PrefCategory`
  → `Pref` trees, not hand-built. Never read `SharedPreferences` with raw string keys.
  Structured settings (lists, layouts) get their own typed `Pref` with a serialised value — not
  ad-hoc keys built in `PreferenceManager`.
- **Stable keys.** A pref key, enum name or JSON field that has shipped is a public contract.
  Renaming one needs a migration and a test for that migration. Never key stored data on
  translated text.
- **Hilt and constructor injection** ([ADR 0003](docs/architecture/decisions/0003-hilt-for-dependency-injection.md)).
  New classes declare dependencies in an `@Inject` constructor. ViewModels are `@HiltViewModel`,
  depend on small interfaces (`AlbumRepository`, `AppPreferences`, …) and expose one `UiState`
  `StateFlow`. Tests construct them with fakes. Older ViewModels that take functions
  (`TimelineViewModel`) move over when rewritten.
- **`Either` for expected failures.** API and loading code returns `arrow.core.Either<String, T>`.
  Exceptions are for bugs, not for "the server said no".
- **Slider plugins** ([ADR 0002](docs/architecture/decisions/0002-slider-plugins-own-state-and-views.md)).
  Slideshow features are `SliderViewPlugin` / `SliderControllerPlugin` / `SliderKeyEventPlugin`
  implementations registered in `PreferenceManager.createEnabledSliderPlugins`. Add a plugin
  rather than growing `MediaSliderController`. A plugin keeps its state in private fields and
  creates its own views in `attachView`.
- **kotlinx.serialization for JSON** ([ADR 0004](docs/architecture/decisions/0004-kotlinx-serialization-replaces-gson.md)).
  New JSON — prefs and API models — is `@Serializable`. Don't add new Gson usage; Gson is being
  removed.
- **Small immutable models.** Configuration and state are `data class`es / sealed hierarchies.
  Prefer `val` and copies over `var` and mutation.

## Code rules

- **Size.** Aim for files under ~300 lines and functions under ~40. A file over 500 lines must not
  grow further: extract first, then add. Known offenders (`TimelineFragment`,
  `MediaSliderController`, `Preferences.kt`) are shrunk opportunistically when touched.
- **One responsibility per class.** Data, value resolution, rendering and persistence are separate
  types. A model class does not inflate views; a view does not call the API.
- **Names say what it is.** No `Manager`, `Helper`, `Util` or `Handler` dumping grounds for new
  code. `AlbumRepository`, `OverlayLayoutMigration`, `ClockFieldResolver` — not `MetaDataHelper`.
- **Purposeful abstractions.** Interfaces and sealed classes are welcome when they support the
  planned architecture/roadmap, improve readability, or make adding future features cleaner.
  Avoid dead abstractions that have no clear role in the codebase or roadmap.
- **No dead code.** Don't add commented-out code, unused parameters or TODOs without an issue link.
- **Thin fragments and screens.** A fragment or screen wires state to views and forwards events;
  it holds no business logic and no pile of mutable fields. Focus handling, scrolling maths,
  prefetching and timers live in their own small, tested classes or in the ViewModel.
  `TimelineFragment` (1,180 lines, ~40 functions, ~20 mutable fields) is the example of what not
  to do — see the redesign doc.
- **Generated code gets the same review as handwritten code.** AI-written code is fine;
  unreviewed code is not. If you can't explain a block in the PR, it doesn't go in.
- **Comments explain why**, not what. KDoc on public types in `mediaslider` and on anything with a
  non-obvious contract.
- **No new global state.** No new `object` singletons holding mutable state and no new
  `ImmichApplication.appContext!!` calls. Pass a `Context` or a narrower dependency in. Use
  `@StringRes` ids in models and resolve them where the text is shown.
- **User-facing strings** live in `res/values/strings*.xml` and are translated in the same PR. Add
  every new string to each `values-<language>/strings.xml` of that module, and update the
  translations when the English text changes meaning. Follow the wording a language already uses.
  Text that must not be translated gets `translatable="false"`. This lists what a branch still
  misses; it must print nothing:

  ```
  for res in app/src/main/res mediaslider/mediaslider/src/main/res; do
    git diff --merge-base origin/main -- $res/values/strings.xml |
      sed -nE '/translatable="false"/d; s/^\+.*<(string|plurals) name="([^"]+)".*/\2/p' |
      while read -r name; do
        grep -L "name=\"$name\"" $res/values-*/strings.xml | sed "s/^/$name is missing in /"
      done
  done
  ```
- **Threading.** New async code uses coroutines and `Flow`. Don't add new RxJava usage.
- **Kotlin style.** Official Kotlin style, 4-space indent, trailing commas allowed, no wildcard
  imports. Prefer expression bodies and `when` over long `if` chains.

## UI rules (redesign)

- New and redesigned screens use Compose for TV
  ([ADR 0001](docs/architecture/decisions/0001-compose-for-tv.md)). Don't build new Leanback
  screens; fix bugs in existing ones only.
- Screens are built from the theme's components, never hard-coded colours, sizes or fonts. Tokens
  come from the active theme (see the redesign doc).
- Screens depend on screen state (`UiState` data classes from a ViewModel), not on the API.
- Every focusable element has a visible focus state; every screen is fully usable with D-pad only.
- Navigation entries and home sections use stable ids (`HomeSection` enum), never header text.

## Testing rules

Every change ships with tests at the lowest level that can catch the bug.

| Level | Tooling | Use for |
|-------|---------|---------|
| Unit (JVM) | JUnit 4, Truth, `kotlinx-coroutines-test`, mockito-kotlin | Pure logic, ViewModels, mappers, migrations, value resolvers. |
| Robolectric | Robolectric, AndroidX Test | Prefs round-trips against real `SharedPreferences`, fragments, Compose UI tests. |
| Screenshot | Roborazzi (Robolectric) — *added in redesign phase 0* | Each theme × key screen; catches visual regressions in themes. |
| API contract | OkHttp `MockWebServer` + JSON fixtures in `src/test/resources` — *added in phase 0* | Retrofit models and repositories against recorded Immich responses. |
| End-to-end | Emulator + Immich in Docker (see redesign doc) | Critical journeys (sign-in, browse album, slideshow, screensaver) and every new feature. Executed on every PR. |

- New features always require both new unit tests and new end-to-end tests.
- Every PR must execute unit tests, `detekt`, and end-to-end tests before review.
- **Never use emulators while another one is active.** Before any end-to-end test, emulator start or
  emulator screenshot, run `adb devices` and `pgrep -fa "qemu-system|appium|android-e2e|wdio"`. If
  that shows an emulator, Appium server or test run you did not start yourself in this session, even
  one that looks idle, then:
  - don't run end-to-end tests, start another emulator or connect to the running one, not even on
    other ports or slots;
  - don't wait for it in the background to start a run later;
  - never kill, restart, wipe or reuse it;
  - carry on with everything that needs no emulator (unit tests, `detekt`, `npm run typecheck`,
    `npm run test:dry`) and report clearly which end-to-end tests and screenshots were not run.

  Run them later only when the user says the emulators are free. This rule goes before the ones that
  ask for end-to-end tests or screenshots on every PR.
- Tests are named for behaviour: `migratesLeftAlignedFieldsToBottomLeftZone`, not `test1`.
- Use the existing `CoroutinesTestRule` / `StandardTestDispatcher` setup; no `Thread.sleep`.
- Every stored-format change (pref, JSON) has a migration test from the previous format.
- Don't use the public demo server in automated tests — it is shared and changes. Use it for
  manual smoke testing only.

## PR screenshots

Every PR that changes behaviour or fixes a bug shows it with screenshots in its description. The
e2e runner only saves screenshots when a scenario fails, so make these yourself.

- **What:** run the app on the emulator or a TV and capture each screen the change touches, in the
  state that proves it: the new or changed UI, or, for a bug fix, the screen where it used to
  break (with a "before" shot when that is practical). Capture the whole screen, as PNG:
  `adb exec-out screencap -p > screen.png`. Name files for what they show
  (`settings-screensaver-inline.png`), not `Screenshot1.png`. Non-UI changes say "N/A" and why.
- **Where:** never commit screenshots to the feature branch. Push them to the `pr-screenshots`
  branch, which holds nothing but images, is never merged and has no shared history with the code.
  Use one folder per PR, named after the feature branch with `/` replaced by `-`
  (`feature-redesign-phase-3/`).
- **How:** use a separate worktree so your working tree stays untouched:

  ```
  # first time only, if origin/pr-screenshots does not exist yet
  git worktree add --detach ../pr-screenshots && cd ../pr-screenshots
  git checkout --orphan pr-screenshots && git rm -rf . && git commit --allow-empty -m "Start pr-screenshots"

  # every time
  git fetch origin pr-screenshots && git worktree add ../pr-screenshots pr-screenshots   # skip if it exists
  cd ../pr-screenshots && git pull
  mkdir -p <folder> && cp <your PNGs> <folder>/
  git add <folder> && git commit -m "Screenshots for <folder>" && git push -u origin pr-screenshots
  ```

- **Refer to them** in the PR description with the branch blob URL and `?raw=true`, so GitHub
  renders the image inline:

  ```
  ![Screensaver settings open in place](https://github.com/giejay/Immich-Android-TV/blob/pr-screenshots/<folder>/<file>.png?raw=true)
  ```

  Add one line under each image saying what it shows. Replacing a screenshot after review feedback:
  overwrite the file and push again; the PR picks it up.

## Before you open a PR

- [ ] `./gradlew assembleDebug test detekt` passes locally (unit tests + detekt).
- [ ] End-to-end tests are executed and pass for the PR, or the PR says they were not run because
      another emulator was active (see "Testing rules").
- [ ] PR description has manually made PNG screenshots of every changed behaviour or bug fix,
      pushed to the `pr-screenshots` branch and linked by blob URL (see "PR screenshots").
- [ ] New features always include both new unit tests and new end-to-end tests; changed stored formats have migration tests.
- [ ] No file you touched grew past the size limits; no new singletons, `!!` on app context,
      RxJava, Gson or Leanback screens.
- [ ] Strings are in resources; new prefs follow the `Pref` pattern with stable keys.
- [ ] Every new or changed string is translated in all languages (see "User-facing strings").
- [ ] If you changed or replaced an established pattern, the redesign doc (or an ADR in
      `docs/architecture/decisions/`) says what changed and why.

## Changing a pattern

Patterns here are not sacred, but changes to them are deliberate. If a pattern is getting in the
way, propose the change first (issue or PR description): what is wrong with it, what replaces it,
and how existing code migrates. Once agreed, record it in `docs/architecture/decisions/` and update
this file. Don't introduce a second way of doing the same thing without that.
