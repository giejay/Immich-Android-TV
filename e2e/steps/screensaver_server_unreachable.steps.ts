import { Then, When } from '@cucumber/cucumber'
import { byTag, byTagMatching, byText, eventually, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { captureScreenPixels } from '../support/screen_pixels.js'
import { connectDeviceToServer, disconnectDeviceFromServer } from '../support/server_connection.js'

// The screensaver tries again every 30 seconds.
const RETRY_TIMEOUT_MS = 45_000
const MIN_PHOTO_BRIGHTNESS = 100

When('I restart the app while the Immich server is unreachable', async () => {
  disconnectDeviceFromServer()
  // Connections that are already open survive the disconnect, so start with a new app process.
  const appPackage = await browser.getCurrentPackage()
  await browser.terminateApp(appPackage)
  await browser.activateApp(appPackage)
  await waitForVisible(byTag('nav_item_SETTINGS'), 30_000)
})

When('the Immich server is reachable again', () => connectDeviceToServer())

Then('the screensaver tells that the photos could not be loaded', async () => {
  await waitForVisible(byText('Could not load assets from Immich'), 15_000)
})

Then('the screensaver replaces the error with photos', async () => {
  await waitForGone(byTagMatching('.*:id/screensaver_error'), RETRY_TIMEOUT_MS)
  // The seeded photos are one bright colour, while the error screen and an empty slider are black.
  await eventually(
    'a photo in the middle of the screen',
    async () => {
      const { r, g, b } = captureScreenPixels().at(0.5, 0.4)
      return Math.max(r, g, b) > MIN_PHOTO_BRIGHTNESS
    },
    15_000,
  )
})
