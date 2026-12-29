import { registerAndroidHooks } from '@giejay/android-e2e-runner/hooks'
import { deviceServerUrl, ensureAdminAndApiKey, immichUrl, resetImmichLibrary } from './immich.js'
import { connectDeviceToServer } from './server_connection.js'
import type { ImmichWorld } from './world.js'

registerAndroidHooks<ImmichWorld>({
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
