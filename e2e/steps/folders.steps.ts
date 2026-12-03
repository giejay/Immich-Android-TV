import { Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import assert from 'node:assert/strict'

const LOAD_TIMEOUT_MS = 20_000
const SETTLE_MS = 400
// The folder cards carry no stable ids or labels, so the section is identified by its grid view.
const GRID = 'android=new UiSelector().className("android.widget.GridView")'

When('I open the Folders section from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_FOLDERS'))
})

Then('the folders grid is shown', async () => {
  await waitForVisible(GRID, LOAD_TIMEOUT_MS)
})

// Entering the grid from the rail focuses the first card, and Center opens it.
When('I open the first folder', async () => {
  await pressKey(Key.Right)
  await browser.pause(SETTLE_MS)
  await pressKey(Key.Center)
  await browser.pause(SETTLE_MS)
})

const MAX_FOLDER_DEPTH = 8
const LOAD_MS = 1_500

async function railIsShowing(): Promise<boolean> {
  return $(byTag('nav_item_FOLDERS')).isExisting().catch(() => false)
}

// Uploads live in nested folders (upload/<user>/xx/yy). In each level the first card is ".." (except
// at the root), so move right to the first real card and open it; at the leaf that card is the photo
// and the slideshow, which has no navigation rail, opens.
When('I drill down through the folders until a photo opens', async () => {
  await waitForVisible(GRID, LOAD_TIMEOUT_MS)
  await pressKey(Key.Right)
  for (let depth = 0; depth < MAX_FOLDER_DEPTH && (await railIsShowing()); depth += 1) {
    await pressKey(Key.Center)
    await browser.pause(LOAD_MS)
    if (!(await railIsShowing())) return
    await pressKey(Key.Right)
    await browser.pause(SETTLE_MS)
  }
  assert.ok(!(await railIsShowing()), 'Expected a photo to open the slideshow, but the folder grid is still showing')
})

Then('the Folders section is shown again', async () => {
  await waitForVisible(byTag('nav_item_FOLDERS'), LOAD_TIMEOUT_MS)
  await waitForVisible(GRID, LOAD_TIMEOUT_MS)
})
