import { Then, When } from '@cucumber/cucumber'
import { $ } from '@wdio/globals'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byText, dpadSelect, isFocusedOn, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import assert from 'node:assert/strict'
import type { ImmichWorld } from '../support/world.js'

function seededResult(world: ImmichWorld): string {
  const id = world.seededAlbums[0]?.assetIds[0]
  assert.ok(id, 'A seeded photo is required')
  return byTag(`photo_search_result_${id}`)
}

When('I open Search from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_SEARCH'))
  await waitForVisible(byTag('photo_search_query'))
})

async function enterFileName(fileName: string): Promise<void> {
  await dpadSelect(byText('Search type'))
  await dpadSelect(byTag('photo_search_mode_FILE_NAME'))
  await waitForVisible(byText('File name'))
  const querySelector = byTag('photo_search_query')
  await dpadSelect(querySelector)
  const query = await $(querySelector)
  await query.setValue(fileName)
  if (await browser.isKeyboardShown()) await pressKey(Key.Back)
}

When('I search for the file name {string}', async (fileName: string) => {
  await enterFileName(fileName)
  await dpadSelect(byTag('photo_search_submit'))
})

When('I type the file name {string} without submitting', enterFileName)

Then('the seeded photo appears in the search results', async function (this: ImmichWorld) {
  await waitForVisible(seededResult(this))
})

When('I open the seeded photo from the search results', async function (this: ImmichWorld) {
  await dpadSelect(seededResult(this))
  await waitForVisible('android=new UiSelector().resourceIdMatches(".*:id/pager")')
})

Then('the seeded search result has focus', async function (this: ImmichWorld) {
  await browser.waitUntil(() => isFocusedOn(seededResult(this)))
})

Then('the search reports that no photos or videos matched', async () => {
  await waitForVisible(byText('No matching photos or videos.'))
})
