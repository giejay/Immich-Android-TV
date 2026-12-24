import { Given, Then, When } from '@cucumber/cucumber'
import { byText } from '@giejay/android-e2e-runner/ui'
import { api, immichUrl } from '../support/immich.js'
import { seedPortraitAlbum } from '../support/portraits.js'
import type { ImmichWorld } from '../support/world.js'

Given(
  'the Immich server has two portrait photos described {string} and two described {string}',
  { timeout: 120_000 },
  async function (this: ImmichWorld, first: string, second: string) {
    this.seededAlbums.push(await seedPortraitAlbum('Portraits', [first, first, second, second], this.requireApiKey()))
  },
)

When('all photos get the description {string} on the server', async function (this: ImmichWorld, description: string) {
  // Long enough for the text of the next photo to have been loaded.
  await browser.pause(2_000)
  for (const id of this.seededAlbums.flatMap((album) => album.assetIds)) {
    await api(immichUrl(), 'PUT', `/assets/${id}`, { description }, this.requireApiKey())
  }
})

Then('the photo overlay shows {string} on both photos', async (text: string) => {
  await browser.waitUntil(async () => (await $$(byText(text)).length) === 2, {
    timeout: 10_000,
    timeoutMsg: `Expected "${text}" on both photos of the slide`,
  })
})
