import assert from 'node:assert/strict'
import { Then } from '@cucumber/cucumber'
import { byTag, byTagMatching, firstMatch, waitForVisible } from '@giejay/android-e2e-runner/ui'
import type { ImmichWorld } from '../support/world.js'

const GRID_TIMEOUT_MS = 20_000
const FOCUS_TIMEOUT_MS = 3_000
const FOCUSED_PHOTO = 'android=new UiSelector().focused(true).resourceIdMatches("asset_tile_.*")'

// The seeded portraits are 6x8.
const WIDTH_PER_HEIGHT = { portraits: 0.75, squares: 1 }
const TOLERANCE = 0.05

Then(/^the photos in the album are (portraits|squares)$/, async (shape: keyof typeof WIDTH_PER_HEIGHT) => {
  const tile = firstMatch(byTagMatching('asset_tile_.*'))
  await waitForVisible(tile, GRID_TIMEOUT_MS)
  const { width, height } = await $(tile).getSize()
  const expected = WIDTH_PER_HEIGHT[shape]
  assert.ok(Math.abs(width / height - expected) < TOLERANCE, `Expected ${shape}, but a tile is ${width}x${height}`)
})

Then('the last photo of the album is on screen', async function (this: ImmichWorld) {
  const assetIds = this.seededAlbums.at(-1)?.assetIds ?? []
  // Seeding decides which end of the album is the newest; the first photo is off screen by now.
  const ends = [assetIds.at(0), assetIds.at(-1)].map((id) => byTag(`asset_tile_${id}`))
  const isShown = async () => (await Promise.all(ends.map((end) => $(end).isExisting()))).some(Boolean)
  await browser.waitUntil(isShown, { timeout: GRID_TIMEOUT_MS, timeoutMsg: 'The end of the album is not on screen' })
})

Then('a photo in the album has focus', async () => {
  await waitForVisible(FOCUSED_PHOTO, FOCUS_TIMEOUT_MS)
})
