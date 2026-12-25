import assert from 'node:assert/strict'
import { Then, When } from '@cucumber/cucumber'
import {
  byTag,
  byTagMatching,
  byText,
  dpadSelect,
  firstMatch,
  waitForGone,
  waitForVisible,
} from '@giejay/android-e2e-runner/ui'

// Longer than the default slideshow interval, so a slideshow that plays has moved on by then.
const LONGER_THAN_INTERVAL_MS = 10_000

When('I start the slideshow with {string}', async (playButton: string) => {
  await waitForVisible(byTag(playButton), 20_000)
  await dpadSelect(byTag(playButton))
  await waitForGone(byTag(playButton), 15_000)
})

When('I open the first photo in the album grid', async () => {
  await dpadSelect(firstMatch(byTagMatching('asset_tile_.*')))
  await waitForGone(byTag('album_details_screen'), 15_000)
})

Then('the slideshow stays at {string}', async (position: string) => {
  await waitForVisible(byText(position), 10_000)
  await browser.pause(LONGER_THAN_INTERVAL_MS)
  assert.ok(await $(byText(position)).isExisting(), `Expected the opened photo to stay at ${position}`)
})
