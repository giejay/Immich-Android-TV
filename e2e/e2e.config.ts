import path from 'node:path'
import { defineConfig, findNewestApk } from '@giejay/android-e2e-runner/config'
import { gradleWrapper } from '@giejay/android-e2e-runner/orchestrator'
import { generateDemoLibrary } from './support/demo_library.js'

// The stack bind-mounts ./demo-library read-only, and the runner starts the stack itself, so the
// files must exist before then. Without them Docker mounts an empty folder and the Folders scan
// finds nothing (as on a fresh CI checkout). Existing files are kept, so this is cheap.
generateDemoLibrary()

const E2E_DIR = import.meta.dirname
const REPO_ROOT = path.resolve(E2E_DIR, '..')
const APK_DIR = path.join(REPO_ROOT, 'app', 'build', 'outputs', 'apk', 'debug')

export default defineConfig({
  featuresDir: './features',
  // @slow scenarios take minutes each; run them only on request and never in CI.
  excludeTags: ['@wip', '@skip', ...(process.env.E2E_RUN_SLOW === '1' ? [] : ['@slow'])],
  steps: ['./steps/**/*.steps.ts', './support/world.ts', './support/hooks.ts'],
  defaultFormFactor: 'tv',
  formFactors: {
    tv: {
      avd: 'Television_4K',
      inputMode: 'dpad',
      appPackage: 'nl.giejay.android.tv.immich.debug',
      appActivity: 'nl.giejay.android.tv.immich.MainActivity',
      apk: () => findNewestApk(APK_DIR, /^ImmichTV-.*\.apk$/, 'ImmichTV-debug.apk'),
      build: {
        command: gradleWrapper,
        args: ['assembleDebug'],
        cwd: '..',
      },
    },
  },
  stack: {
    composeFile: './docker-compose.e2e.yml',
    projectName: 'immich-tv-e2e',
    buildBeforeSlots: false,
    ports: {
      immich: {
        envVar: 'E2E_IMMICH_PORT',
        urlEnvVar: 'E2E_IMMICH_URL',
        basePort: 22830,
        deviceReversePort: 2283,
      },
    },
    healthcheckUrl: (ports) => `http://localhost:${ports.immich}/api/server/ping`,
  },
})
