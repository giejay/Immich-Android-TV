import { Given, Then } from '@cucumber/cucumber'
import { byText, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { seedPortraitAlbum } from '../support/portraits.js'
import type { ImmichWorld } from '../support/world.js'

Given(
  'the Immich server has an album {string} with portrait photos described {string} and {string}',
  async function (this: ImmichWorld, albumName: string, first: string, second: string) {
    const album = await seedPortraitAlbum(albumName, [first, second], this.requireApiKey())
    this.seededAlbums.push(album)
  },
)

Then('the photo overlay shows {string} and {string}', async (first: string, second: string) => {
  await waitForVisible(byText(first), 15_000)
  await waitForVisible(byText(second), 15_000)
})
