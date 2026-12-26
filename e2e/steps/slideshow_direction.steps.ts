import { Given, Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTagMatching, byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { seedVideoBetweenPhotos } from '../support/videos.js'
import type { ImmichWorld } from '../support/world.js'

// Longer than the seeded video and the default interval for a photo.
const NEXT_ITEM_TIMEOUT_MS = 25_000

Given(
  'the Immich server has an album {string} with a video between two photos',
  { timeout: 120_000 },
  async function (this: ImmichWorld, albumName: string) {
    this.seededAlbums.push(await seedVideoBetweenPhotos(albumName, this.requireApiKey()))
  },
)

When('I go to the next item, {string}', async (position: string) => {
  await pressKey(Key.Right)
  await waitForVisible(byText(position), 10_000)
})

When(/^I press the slideshow button "(forward|backward)"$/, async (direction: string) => {
  await dpadSelect(byTagMatching(`.*:id/slider_ctrl_slideshow_${direction}`))
})

Then('the slideshow reaches {string}', async (position: string) => {
  await waitForVisible(byText(position), NEXT_ITEM_TIMEOUT_MS)
})
