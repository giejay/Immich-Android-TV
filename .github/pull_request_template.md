## Summary
<!-- Briefly describe what this PR changes and why. Link any related issues (e.g. Fixes #123). -->

## Screenshots
<!-- Screenshots you made yourself (adb exec-out screencap -p > name.png) of each changed behaviour or bug fix, as PNG.
Push them to the `pr-screenshots` branch (see "PR screenshots" in AGENTS.md) and embed them with the blob URL:
![what it shows](https://github.com/giejay/Immich-Android-TV/blob/pr-screenshots/<folder>/<file>.png?raw=true)
Write "N/A" only for non-UI changes, and say why. -->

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
- [ ] Screenshots of every changed behaviour or bug fix are included above as PNGs linked from the `pr-screenshots` branch.
