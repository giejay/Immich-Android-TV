import { adb } from '@giejay/android-e2e-runner/adb'
import { registerAndroidHooks } from '@giejay/android-e2e-runner/hooks'
import { companionPort, ensureCompanionStarted } from './companion.js'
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
  // Stub companion: device port 2284 (baked into the e2e APK's authentication_url)
  // forwards to this slot's companion port on the host.
  adb(process.env.E2E_UDID || undefined, 'reverse', 'tcp:2284', `tcp:${companionPort()}`)
}

registerAndroidHooks<ImmichWorld>({
  async beforeScenario({ world }) {
    await ensureCompanionStarted()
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
