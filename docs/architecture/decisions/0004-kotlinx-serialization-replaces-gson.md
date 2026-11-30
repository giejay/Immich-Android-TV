# 0004: kotlinx.serialization replaces Gson

Status: accepted
Date: 2026-11-30

## Context
Gson is used for the Retrofit API models and for stored settings (the metadata layout, via a
hand-written `MetaDataSerializer`). Gson uses reflection, ignores Kotlin nullability and default
values, and needs custom adapters for sealed hierarchies.

## Decision
All new JSON uses kotlinx.serialization (`@Serializable`). Gson is removed entirely:
1. New typed JSON prefs (`JsonPref<T>`, overlay layout, home layout) use kotlinx.serialization
   from the start.
2. The overlay migration reads the old Gson-written metadata JSON with kotlinx `JsonObject`
   parsing, so stored settings don't need Gson either.
3. Retrofit switches to the kotlinx.serialization converter, with a shared `Json` instance
   (`ignoreUnknownKeys = true`, `explicitNulls = false`, `coerceInputValues = true`). This happens
   only after MockWebServer contract tests with recorded Immich v3 responses cover the API models.

## Consequences
- Nullability and defaults in API models become real: a missing non-null field is now an error
  the contract tests catch, instead of a `null` hiding in a non-null Kotlin property.
- Sealed classes serialise without custom adapters.
- The Gson dependency is removed once steps 1–3 are done.
