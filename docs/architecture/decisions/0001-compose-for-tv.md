# 0001: New UI is built with Compose for TV

Status: accepted
Date: 2026-11-30

## Context
The redesign needs swappable themes, per-theme home layouts (tile grid, rows, mosaic) and a
navigation that can sit left, top or right. Leanback's fixed browse structure and presenter
model make that hard and it is no longer where Android TV development is heading.

## Decision
New and redesigned screens use Jetpack Compose with `androidx.tv` (tv-material). They are hosted
in the existing Navigation graph through fragments with a `ComposeView`, migrated one screen at a
time. The slideshow engine (`mediaslider`: pager, ExoPlayer, `TouchImageView`) stays View-based;
only its chrome takes a theme-derived `SliderStyle`.

minSdk stays at 24 (it already is); nothing below API 21 is supported.

## Consequences
- Theming through `CompositionLocal`s; screens are written once for all themes.
- Two UI toolkits coexist until the migration is done. The Leanback home stays available as
  "Classic" until all screens are migrated, then Leanback is removed.
- Compose UI tests and Roborazzi screenshots run on Robolectric in normal CI.
