import { Given, Then, When } from '@cucumber/cucumber'
import { byTag, byTagMatching, dpadSelect, firstMatch, moveFocusTo, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedLoosePhotos } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const FEED_TAGS: Record<string, string> = {
  PHOTOS: 'asset_feed_PHOTOS',
  RANDOM: 'asset_feed_RANDOM',
  RECENT: 'asset_feed_RECENT',
  SEASONAL: 'asset_feed_SEASONAL',
  PARTNERS: 'partners_screen',
}

Given('the Immich server has {int} loose photos', async function (this: ImmichWorld, count: number) {
  const seeded = await seedLoosePhotos(count, immichUrl(), this.requireApiKey())
  this.seededPhotos.push(...seeded.assetIds)
})

When('I open the {string} feed from the navigation rail', async (section: string) => {
  const tag = FEED_TAGS[section]
  if (!tag) throw new Error(`Unknown feed section "${section}"`)
  await dpadSelect(byTag(`nav_item_${section}`))
  await waitForVisible(byTag(tag), 20_000)
})

Then('{string} is not visible', async (tag: string) => {
  await waitForGone(byTag(tag), 10_000)
})

When('I focus the first asset in the feed', async () => {
  await moveFocusTo(firstMatch(byTagMatching('asset_tile_.*')))
})

When('I open the first asset in the feed', async () => {
  await dpadSelect(firstMatch(byTagMatching('asset_tile_.*')))
})

Then('the partners empty message is shown', async () => {
  await waitForVisible('android=new UiSelector().textContains("No one is sharing their library")', 10_000)
})
