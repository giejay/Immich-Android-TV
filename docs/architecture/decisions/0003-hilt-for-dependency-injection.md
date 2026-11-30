# 0003: Hilt for dependency injection

Status: accepted
Date: 2026-11-30

## Context
Dependencies are wired by hand: `ApiClient.getClient(config)`, the `PreferenceManager` object and
`ImmichApplication.appContext!!` are reached from anywhere. That makes classes hard to test in
isolation and hides what each class depends on.

## Decision
Use Hilt (with KSP). New classes declare dependencies in an `@Inject` constructor. ViewModels are
`@HiltViewModel` and depend on small interfaces (`AlbumRepository`, `AppPreferences`, …), not on
`ApiClient` or `PreferenceManager` directly. Modules live in a `di` package per layer
(`api/di`, `shared/prefs/di`, …).

## Consequences
- Tests construct classes with fakes; Hilt test rules are only needed for UI/integration tests.
- `PreferenceManager` gets an injectable facade; the `object` remains until all callers move.
- Existing ViewModels that take functions (e.g. `TimelineViewModel`) keep working and move to
  repository interfaces when they are rewritten.
- No new `object` singletons with mutable state and no new `appContext!!` calls.
