import path from 'node:path'
import { defineConfig, findNewestApk } from '@giejay/android-e2e-runner/config'
import { gradleWrapper } from '@giejay/android-e2e-runner/orchestrator'

const E2E_DIR = import.meta.dirname
const REPO_ROOT = path.resolve(E2E_DIR, '..')
const APK_DIR = path.join(REPO_ROOT, 'app', 'build', 'outputs', 'apk', 'debug')

export default defineConfig({
  featuresDir: './features',
  steps: ['./steps/**/*.steps.ts', './support/world.ts', './support/hooks.ts'],
  defaultFormFactor: 'tv',
  formFactors: {
    tv: {
      avd: 'Television_4K',
      inputMode: 'dpad',
      appPackage: 'nl.giejay.android.tv.immich',
      appActivity: 'nl.giejay.android.tv.immich.MainActivity',
      apk: () => findNewestApk(APK_DIR, /^ImmichTV-.*\.apk$/, 'ImmichTV-debug.apk'),
      build: {
        command: gradleWrapper,
        args: ['assembleDebug'],
        cwd: '..',
        env: process.platform === 'win32' && !process.env.GRADLE_USER_HOME
          ? { GRADLE_USER_HOME: `${path.parse(REPO_ROOT).root}gradle-home` }
          : undefined,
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
