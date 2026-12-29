import { adb } from '@giejay/android-e2e-runner/adb'
import { registerAndroidHooks } from '@giejay/android-e2e-runner/hooks'
import { deviceServerUrl, ensureAdminAndApiKey, immichUrl, resetImmichLibrary } from './immich.js'
import type { ImmichWorld } from './world.js'

/**
 * The runner sets up `adb reverse` once per run, but an adb reconnect (for example after the
 * UiAutomator2 server crashes on a CI emulator) drops it, and every later scenario then fails with
 * "Failed to connect to localhost:2283". Restoring it before each scenario keeps one hiccup from
 * failing the whole run.
 */
function restoreServerReverse(): void {
  const device = new URL(deviceServerUrl())
  if (device.hostname !== 'localhost') return
  adb(process.env.E2E_UDID || undefined, 'reverse', `tcp:${device.port}`, `tcp:${new URL(immichUrl()).port}`)
}

registerAndroidHooks<ImmichWorld>({
  // On a slow CI emulator, taking a screenshot can drop the adb connection, which fails the scenario.
  // So CI only takes one of a step that failed.
  screenshotEveryStep: !process.env.CI,
  async beforeScenario({ world }) {
    restoreServerReverse()
    const baseUrl = immichUrl()
    const apiKey = await ensureAdminAndApiKey(baseUrl)
    await resetImmichLibrary(baseUrl, apiKey)
    world.apiKey = apiKey
    world.serverUrlFromDevice = deviceServerUrl()
    world.seededAlbums = []
    world.seededPeople = []
    world.seededPhotos = []
    world.seededLibraries = []
  },
})
