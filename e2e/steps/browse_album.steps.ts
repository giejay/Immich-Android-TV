import { Given, Then, When } from '@cucumber/cucumber'
import { clearAndLaunchApp } from '@giejay/android-e2e-runner/device'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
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

When('I open the first photo in the album', async () => {
  // Album details opens with focus inside the grid; pressing Down then Center opens the first asset.
  await pressKey(Key.Down)
  await pressKey(Key.Center)
})

Then('I pause the slideshow with the remote', async () => {
  await pressKey(Key.MediaPlayPause)
})
