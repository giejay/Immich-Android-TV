import { existsSync, readFileSync, writeFileSync } from 'node:fs'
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

// The TV builds its phone sign-in QR from the build-time authentication_url, so e2e
// builds must point it at the stub companion: device port 2284, forwarded to the
// host slot port by adb reverse (see stack.ports.companion). The file is gitignored;
// CI generates the same content in its build step. Runs at config load, i.e. before
// the runner's optional --build-apk step — but NOT before a separately pre-built APK,
// which is why CI patches the file itself before building.
const STRINGS_OTHER = path.join(REPO_ROOT, 'app', 'src', 'main', 'res', 'values', 'strings-other.xml')
const STRINGS_OTHER_EXAMPLE = path.join(REPO_ROOT, 'app', 'strings_other.xml.example')
const EXAMPLE_AUTH_URL = 'https://example.com/authentication_using_phone_url'
const E2E_AUTH_URL = 'http://localhost:2284/'
if (!existsSync(STRINGS_OTHER)) {
  writeFileSync(STRINGS_OTHER, readFileSync(STRINGS_OTHER_EXAMPLE, 'utf8'))
}
const stringsOther = readFileSync(STRINGS_OTHER, 'utf8')
if (stringsOther.includes(EXAMPLE_AUTH_URL)) {
  writeFileSync(STRINGS_OTHER, stringsOther.replace(EXAMPLE_AUTH_URL, E2E_AUTH_URL))
}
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
      // Stub companion (support/companion.ts, in-process): no compose service, the
      // port env vars steer the harness server and the adb reverse to device 2284.
      companion: {
        envVar: 'E2E_COMPANION_PORT',
        urlEnvVar: 'E2E_COMPANION_URL',
        basePort: 22840,
        deviceReversePort: 2284,
      },
    },
    healthcheckUrl: (ports) => `http://localhost:${ports.immich}/api/server/ping`,
  },
})
