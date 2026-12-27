import { Given, Then, When } from '@cucumber/cucumber'
import { clearAndLaunchApp } from '@giejay/android-e2e-runner/device'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedAlbumWithPhotos } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

Given('the Immich server has an album {string} with {int} photos', async function (this: ImmichWorld, albumName: string, count: number) {
  const album = await seedAlbumWithPhotos(albumName, count, immichUrl(), this.requireApiKey())
  this.seededAlbums.push(album)
})

Given('the app is signed in to the Immich server', async function (this: ImmichWorld) {
  clearAndLaunchApp({
    extras: {
      e2e_host_name: this.serverUrlFromDevice,
      e2e_api_key: this.requireApiKey(),
    },
  })
  await waitForVisible(byText('Albums'), 30_000)
})

When('I open the album {string}', async (albumName: string) => {
  await dpadSelect(byText('Albums'))
  await waitForVisible(byText(albumName))
  await dpadSelect(byText(albumName))
})

When('I toggle Use as screensaver on the album details screen', async () => {
  await dpadSelect(byTag('album_screensaver_chip'))
  await browser.pause(400)
})

When('I press {string} on the album details screen', async (tag: string) => {
  await dpadSelect(byTag(tag))
  await browser.pause(400)
})

When('I open the first photo in the album', async () => {
  // Album details hero action bar sits above the day-grouped grid; pressing Down then Center opens the first asset.
  await pressKey(Key.Down)
  await browser.pause(400)
  await pressKey(Key.Center)
})

Then('I pause the slideshow with the remote', async () => {
  await pressKey(Key.MediaPlayPause)
})
