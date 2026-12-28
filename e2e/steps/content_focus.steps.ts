import assert from 'node:assert/strict'
import { Given, Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedAlbumWithPhotos } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const SETTLE_MS = 400
const FOCUS_TIMEOUT_MS = 3_000
const MAX_RAIL_ITEMS = 15
// Scrolling back to an element can leave it a pixel or two off; other tiles are much further away.
const POSITION_TOLERANCE_PX = 5

// Seeded 01..08; newest-first sorting renders row 0 as [08..05] and row 1 as [04..01].
const ALBUM_NAMES = Array.from({ length: 8 }, (_, i) => `Album 0${i + 1}`)

let remembered = ''

async function focusedId(): Promise<string> {
  const focused = await $('android=new UiSelector().focused(true)')
  if (!(await focused.isExisting())) return '<none>'
  const rid = await focused.getAttribute('resource-id').catch(() => '')
  const bounds = await focused.getAttribute('bounds').catch(() => '')
  return `${rid}@${bounds}`
}

/** Compares the position too, for elements without an id of their own and to notice a page that jumped. */
function isSameElement(a: string, b: string): boolean {
  const [idA, boundsA = ''] = a.split('@')
  const [idB, boundsB = ''] = b.split('@')
  const edgesA = boundsA.match(/-?\d+/g) ?? []
  const edgesB = boundsB.match(/-?\d+/g) ?? []
  return (
    idA === idB &&
    edgesA.length === edgesB.length &&
    edgesA.every((edge, i) => Math.abs(Number(edge) - Number(edgesB[i])) <= POSITION_TOLERANCE_PX)
  )
}

async function isFocused(tag: string): Promise<boolean> {
  return (await $(byTag(tag)).getAttribute('focused').catch(() => 'false')) === 'true'
}

Given('the Immich server has 8 albums with 1 photo each', async function (this: ImmichWorld) {
  for (const name of ALBUM_NAMES) {
    this.seededAlbums.push(await seedAlbumWithPhotos(name, 1, immichUrl(), this.requireApiKey()))
  }
})

When('I open the home overview from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_HOME'))
  await waitForVisible(byTag('bento_home_feed'), 20_000)
})

When('I move down the navigation rail to Settings', async () => {
  for (let i = 0; i < MAX_RAIL_ITEMS && !(await isFocused('nav_item_SETTINGS')); i += 1) {
    await pressKey(Key.Down)
    await browser.pause(SETTLE_MS)
  }
  assert.ok(await isFocused('nav_item_SETTINGS'), `Could not reach nav_item_SETTINGS; focus is on ${await focusedId()}`)
})

When('I open the focused album and go back', async () => {
  await pressKey(Key.Center)
  await waitForVisible(byTag('album_details_screen'), 20_000)
  await pressKey(Key.Back)
  await waitForVisible(byTag('albums_grid'), 10_000)
})

When('I remember the focused element', async () => {
  remembered = await focusedId()
  assert.notEqual(remembered, '<none>', 'Nothing has focus to remember')
})

Then('the remembered element has focus again', async () => {
  await browser.waitUntil(async () => isSameElement(await focusedId(), remembered), { timeout: FOCUS_TIMEOUT_MS })
    .catch(async () => assert.fail(`Expected focus back on ${remembered}, but it is on ${await focusedId()}`))
})

Then('the album {string} has focus', async (name: string) => {
  const selector = `android=new UiSelector().focused(true).childSelector(new UiSelector().text("${name}"))`
  await browser.waitUntil(async () => $(selector).isExisting(), { timeout: FOCUS_TIMEOUT_MS })
    .catch(async () => assert.fail(`Expected album "${name}" to have focus, but focus is on ${await focusedId()}`))
})
