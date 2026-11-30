# 0002: Slider plugins own their state and their views

Status: accepted
Date: 2026-11-30

## Context
Plugins are already created fresh for every slider session
(`PreferenceManager.createEnabledSliderPlugins`), yet `SliderViewPlugin<T>` also passes a separate
`state: T?` through every callback, and some plugins keep fields anyway
(`DateOverlayViewPlugin.dateView`). Plugins also look up views by id in the shared slider layout
(`R.id.metadata_view_left/right`), so a plugin's UI isn't removed when the plugin is.

## Decision
- A plugin keeps its state in private fields. `SliderViewPlugin` loses its type parameter and the
  `createState` / `state` arguments.
- A plugin creates the views it needs in `attachView` and keeps references to them. Shared slider
  layouts contain no plugin-specific views.

## Consequences
- Simpler plugin interfaces and no casts.
- Removing a plugin from `createEnabledSliderPlugins` removes its UI completely.
- Existing plugins are migrated in the phase that touches them (overlay in phase 1, the rest in
  phase 5).
