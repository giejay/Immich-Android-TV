import assert from 'node:assert/strict'
import { Given, Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { FOCUSED, byTag, byText, dpadSelect, moveFocusTo, pressKey, textWithinTag, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedManyAlbums } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const PREFIX = 'Bulk'
const APP_PACKAGE = 'nl.giejay.android.tv.immich.debug'
// Seeded first, so with the default newest-first sort it is the very last card of the grid.
const LAST_ALBUM = `${PREFIX} 0001`
const SCROLL_PAUSE_MS = 120
const CHECK_EVERY_PRESSES = 25
const MAX_PRESSES = 2_000
// The issue reported multi-second hangs before the crash; a healthy grid answers well within this.
const SLOW_PRESS_MS = 3_000

Given(
  'the Immich server has {int} albums sharing one photo',
  { timeout: 10 * 60_000 },
  async function (this: ImmichWorld, count: number) {
    await seedManyAlbums(count, PREFIX, immichUrl(), this.requireApiKey())
  },
)

When('I open the screensaver album picker from Settings', async () => {
  await dpadSelect(byTag('nav_item_SETTINGS'))
  await waitForVisible(byTag('settings_hub_screen'))
  await dpadSelect(byTag('settings_category_SCREENSAVER'))
  await dpadSelect(byTag('pref_row_screensaver_albums'))
  await waitForVisible(byTag('albums_screen'), 60_000)
})

When('I scroll down to the last album in the picker', { timeout: 20 * 60_000 }, async () => {
  let presses = 0
  let slowest = 0
  while (!(await $(byText(LAST_ALBUM)).isExisting())) {
    assert.ok(presses < MAX_PRESSES, `"${LAST_ALBUM}" was not reached after ${presses} presses`)
    for (let i = 0; i < CHECK_EVERY_PRESSES; i += 1) {
      const started = Date.now()
      await pressKey(Key.Down)
      slowest = Math.max(slowest, Date.now() - started)
      await browser.pause(SCROLL_PAUSE_MS)
    }
    presses += CHECK_EVERY_PRESSES
    assert.equal(await driver.getCurrentPackage(), APP_PACKAGE, `The app left the foreground after ${presses} presses`)
  }
  console.log(`[large-album-library] reached "${LAST_ALBUM}" after ${presses} presses; slowest press ${slowest} ms`)
  assert.ok(slowest < SLOW_PRESS_MS, `A D-pad press took ${slowest} ms`)
})

Then('the album picker still responds', async () => {
  assert.equal(await driver.getCurrentPackage(), APP_PACKAGE)
  await waitForVisible(byTag('albums_grid'))
  const focusedTag = (await $(FOCUSED).getAttribute('resource-id').catch(() => null)) ?? ''
  assert.ok(focusedTag.startsWith('album_card_'), `Expected an album card to have focus, got "${focusedTag}"`)
})

When('I search the album picker for {string}', async (query: string) => {
  await moveFocusTo(byTag('albums_search_field'))
  await $(byTag('albums_search_field')).setValue(query)
  // The on-screen keyboard would otherwise take the D-pad presses that move to the result.
  if (await driver.isKeyboardShown()) await driver.hideKeyboard()
  // The query also shows in the search field itself, so look for the card inside the grid.
  await waitForVisible(textWithinTag('albums_grid', query), 20_000)
  await browser.pause(400)
})

When('I pick the album {string} in the picker', async (name: string) => {
  await dpadSelect(textWithinTag('albums_grid', name))
  await browser.pause(400)
})
