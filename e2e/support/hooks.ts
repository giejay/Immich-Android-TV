import { registerAndroidHooks } from '@giejay/android-e2e-runner/hooks'
import { deviceServerUrl, ensureAdminAndApiKey, immichUrl, resetImmichLibrary } from './immich.js'
import { connectDeviceToServer } from './server_connection.js'
import type { ImmichWorld } from './world.js'

registerAndroidHooks<ImmichWorld>({
  // On a slow CI emulator, taking a screenshot can drop the adb connection, which fails the scenario.
  // So CI only takes one of a step that failed.
  screenshotEveryStep: !process.env.CI,
  async beforeScenario({ world }) {
    connectDeviceToServer()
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
