# Immich Android TV End-to-End Tests

Black-box Appium + WebdriverIO + Cucumber scenarios driven by [`@giejay/android-e2e-runner`](https://github.com/giejay/android-e2e-runner) against an isolated Immich server stack (`docker-compose.e2e.yml`).

## Prerequisites

- Docker, Node 22+, and an Android SDK (`ANDROID_HOME`) with an Android TV AVD (default `Television_4K`).
- First-time setup inside `e2e/`:

```bash
npm install
npm run setup:appium
```

## Running

```bash
# Static checks only (TypeScript, Cucumber dry-run, Compose validation)
npm run test:android -- --static-only

# Build debug APK, start emulators/stack, and run all scenarios across 2 slots
npm run test:android -- --build-apk --slots 2 --start-emulators

# Run one feature or scenario
npm run test:android:suite -- overlay_editor
npm run test:android:single -- "Open a seeded album"

# View failure summary & retry failed scenarios from the latest full run
npm run test:android:report
npm run test:android:retry -- --all
```

## Ports

Slot *i* binds host port `22830 + i` (`E2E_IMMICH_PORT`) for `immich-server`, forwarded to `http://localhost:2283` inside the slot's emulator via `adb reverse`.
