## Summary
<!-- Briefly describe what this PR changes and why. Link any related issues (e.g. Fixes #123). -->

## Screenshots
<!-- Include screenshots (or a short recording) showing the changed or added UI. Write "N/A" only for non-UI changes. -->

## Verification
<!-- Describe how you tested this locally (emulator / TV device, Immich server version, scenarios verified). -->

## Checklist

### Code & Understanding
- [ ] I have read and understand every line of code in this PR (AI-assisted code is welcome, unreviewed "vibe-coded" PRs are not).
- [ ] I have read [AGENTS.md](../AGENTS.md) and followed the project's patterns and conventions.
- [ ] I have built and run the app locally at least once to verify the change works as expected.

### Tests & Quality
- [ ] Added/updated **unit tests** (JVM / Robolectric) covering the new feature or bug fix (including migration tests if a stored pref/JSON format changed).
- [ ] Added/updated **end-to-end (`e2e/`) tests** covering the new feature or bug fix.
- [ ] `./gradlew assembleDebug test detekt` passes locally with zero failures.
- [ ] End-to-end tests (`e2e/`) were executed locally and are green.
- [ ] Screenshots covering the changes are included above.
