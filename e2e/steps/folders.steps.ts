import { Then, When } from '@cucumber/cucumber'
import {
  byTag,
  byTagMatching,
  byTextMatching,
  dpadSelect,
  firstMatch,
  moveFocusTo,
  waitForVisible,
} from '@giejay/android-e2e-runner/ui'
import assert from 'node:assert/strict'

const LOAD_TIMEOUT_MS = 20_000
const LOAD_MS = 1_500

const FOLDERS_SCREEN = byTag('folders_screen')
// Compose test tags are exposed as resource ids, so a match keeps working for any folder path.
const FIRST_FOLDER_ROW = firstMatch(byTagMatching('folder_row_.*'))
const FIRST_BREADCRUMB = firstMatch(byTagMatching('folder_crumb_.*'))
// The row's subtitle is its own TextView: "24 photos · 2 videos", "11 photos", "2 subfolders" or "Empty · 0 photos".
// `[0-9]` rather than `\d`, so the UiSelector literal needs no escaping.
const FOLDER_ROW_COUNTS = byTextMatching('(?s).*[0-9]+ (photo|video|subfolder)s?.*')
const PREVIEW_GRID = byTag('folder_preview_grid')
const FIRST_PREVIEW_TILE = firstMatch(byTagMatching('folder_preview_tile_.*'))
const FOCUSED_PREVIEW_TILE = `${byTagMatching('folder_preview_tile_.*')}.focused(true)`
const MAX_FOLDER_DEPTH = 8

When('I open the Folders section from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_FOLDERS'))
})

Then('the folders grid is shown', async () => {
  await waitForVisible(FOLDERS_SCREEN, LOAD_TIMEOUT_MS)
  await waitForVisible(FIRST_FOLDER_ROW, LOAD_TIMEOUT_MS)
})

Then('the folder breadcrumbs are shown', async () => {
  await waitForVisible(FIRST_BREADCRUMB, LOAD_TIMEOUT_MS)
})

// The subtitle ("24 photos · 2 videos") needs the folder's asset list, so it arrives after the rows.
Then('the first folder row says how many photos and videos it holds', async () => {
  await waitForVisible(FOLDER_ROW_COUNTS, LOAD_TIMEOUT_MS)
})

// Entering the left pane focuses the first subfolder row; Center opens it.
When('I open the first folder', async () => {
  await dpadSelect(FIRST_FOLDER_ROW)
  await browser.pause(LOAD_MS)
})

When('I open the folder {string}', async (path: string) => {
  await dpadSelect(byTag(`folder_row_${path}`), LOAD_TIMEOUT_MS)
  await browser.pause(LOAD_MS)
})

// Focusing a row is what puts its folder in the preview.
When('I preview the folder {string}', async (path: string) => {
  await moveFocusTo(byTag(`folder_row_${path}`), LOAD_TIMEOUT_MS)
  await browser.pause(LOAD_MS)
  await waitForVisible(FIRST_PREVIEW_TILE, LOAD_TIMEOUT_MS)
})

Then('a preview photo has focus', async () => {
  await waitForVisible(FOCUSED_PREVIEW_TILE, LOAD_TIMEOUT_MS)
})

async function railIsShowing(): Promise<boolean> {
  return $(byTag('nav_item_FOLDERS')).isExisting().catch(() => false)
}

// Uploads live in nested folders (upload/<user>/xx/yy). Open the first row of every level; at the
// leaf there are no rows left, so open the first photo of the preview instead, which starts the
// slideshow (it has no navigation rail).
When('I drill down through the folders until a photo opens', async () => {
  await waitForVisible(FOLDERS_SCREEN, LOAD_TIMEOUT_MS)
  for (let depth = 0; depth < MAX_FOLDER_DEPTH && (await railIsShowing()); depth += 1) {
    if (!(await $(FIRST_FOLDER_ROW).isExisting())) break
    await dpadSelect(FIRST_FOLDER_ROW)
    await browser.pause(LOAD_MS)
  }
  await waitForVisible(PREVIEW_GRID, LOAD_TIMEOUT_MS)
  await dpadSelect(FIRST_PREVIEW_TILE)
  await browser.pause(LOAD_MS)
  assert.ok(!(await railIsShowing()), 'Expected a photo to open the slideshow, but the folder screen is still showing')
})

Then('the Folders section is shown again', async () => {
  await waitForVisible(byTag('nav_item_FOLDERS'), LOAD_TIMEOUT_MS)
  await waitForVisible(FOLDERS_SCREEN, LOAD_TIMEOUT_MS)
})
