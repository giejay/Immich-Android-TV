import assert from 'node:assert/strict'
import { Given, Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedAlbumWithPhotos } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

// Seeded in order 01..04; default album sort is newest-first so row 0 renders [04, 03, 02, 01].
const ALBUM_NAMES = ['Album 01', 'Album 02', 'Album 03', 'Album 04']
const THIRD_COLUMN_ALBUM = 'Album 02'
const FOURTH_COLUMN_ALBUM = 'Album 01'

async function focusedSummary(): Promise<string> {
  const focused = await $('android=new UiSelector().focused(true)')
  if (!(await focused.isExisting())) return '<none>'
  const rid = await focused.getAttribute('resource-id').catch(() => '')
  const desc = await focused.getAttribute('content-desc').catch(() => '')
  const text = await focused.getAttribute('text').catch(() => '')
  const childTextEl = await $('android=new UiSelector().focused(true).childSelector(new UiSelector().className("android.widget.TextView"))')
  const childText = (await childTextEl.isExisting().catch(() => false))
    ? await childTextEl.getText().catch(() => '')
    : ''
  return `resource-id="${rid}" content-desc="${desc}" text="${text}" childText="${childText}"`
}

Given('the Immich server has 4 albums with 1 photo each', async function (this: ImmichWorld) {
  for (const name of ALBUM_NAMES) {
    const album = await seedAlbumWithPhotos(name, 1, immichUrl(), this.requireApiKey())
    this.seededAlbums.push(album)
  }
})

When('I open the Albums section from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_ALBUMS'))
  await waitForVisible(byText(ALBUM_NAMES[0]), 20_000)
  await waitForVisible(byText(ALBUM_NAMES[3]), 20_000)
})

When('I move right to the 4th album in the first row', async () => {
  // Move from nav rail into col 0, then col 1, col 2, col 3.
  for (let i = 0; i < 4; i += 1) {
    await pressKey(Key.Right)
  }
  await browser.pause(400)
  const summary = await focusedSummary()
  const fourthFocused = await $(
    `android=new UiSelector().focused(true).childSelector(new UiSelector().text("${FOURTH_COLUMN_ALBUM}"))`,
  ).isExisting().catch(() => false)
  assert.ok(
    fourthFocused,
    `Expected 4th album ("${FOURTH_COLUMN_ALBUM}") to be focused before pressing Left, but focused node was: ${summary}`,
  )
})

When('I press left on the remote', async () => {
  await pressKey(Key.Left)
  await browser.pause(400)
})

Then('the 3rd album in the first row is focused', async () => {
  const summary = await focusedSummary()
  const thirdFocused = await $(
    `android=new UiSelector().focused(true).childSelector(new UiSelector().text("${THIRD_COLUMN_ALBUM}"))`,
  ).isExisting().catch(() => false)
  assert.ok(
    thirdFocused,
    `Expected 3rd album ("${THIRD_COLUMN_ALBUM}") to be focused after pressing Left from 4th column, but focused node was: ${summary}`,
  )
})

When('I press left 3 times to return to the navigation rail', async () => {
  for (let i = 0; i < 3; i += 1) {
    await pressKey(Key.Left)
  }
  await browser.pause(400)
})

Then('the Albums navigation item is focused', async () => {
  const summary = await focusedSummary()
  const navAlbums = await $(byTag('nav_item_ALBUMS'))
  const isFocused = (await navAlbums.getAttribute('focused')) === 'true'
  assert.ok(
    isFocused,
    `Expected nav_item_ALBUMS to be focused when returning to the rail, but focused node was: ${summary}`,
  )
})

When('I press right to focus the first album', async () => {
  await pressKey(Key.Right)
  await browser.pause(400)
})

When('I press enter on the remote', async () => {
  await pressKey(Key.Enter)
  await browser.pause(400)
})

Then('the album details header is visible', async () => {
  await waitForVisible(byTag('album_play_slideshow'), 10_000)
})

When('I press back on the remote', async () => {
  await pressKey(Key.Back)
  await browser.pause(400)
})

Then('the Albums screen is visible', async () => {
  await waitForVisible(byTag('albums_grid'), 10_000)
})

Then('the Home navigation item is focused', async () => {
  const summary = await focusedSummary()
  const navHome = await $(byTag('nav_item_HOME'))
  const isFocused = (await navHome.getAttribute('focused')) === 'true'
  assert.ok(
    isFocused,
    `Expected nav_item_HOME to be focused, but focused node was: ${summary}`,
  )
})
