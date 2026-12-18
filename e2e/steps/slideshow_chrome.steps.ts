import { Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import {
  byTag,
  byTagMatching,
  byText,
  dpadSelect,
  firstMatch,
  pressKey,
  waitForGone,
  waitForVisible,
} from '@giejay/android-e2e-runner/ui'

When('I open the slideshow from album {string}', async (albumName: string) => {
  await dpadSelect(byTag('nav_item_ALBUMS'))
  await waitForVisible(byText(albumName), 20_000)
  await dpadSelect(byText(albumName))
  await waitForVisible(byTag('album_details_screen'), 20_000)
  await dpadSelect(firstMatch(byTagMatching('asset_tile_.*')))
  await waitForGone(byTag('album_details_screen'), 15_000)
  await browser.pause(600)
})

When('I open the slideshow controls bar', async () => {
  await pressKey(Key.Center)
  await waitForVisible(byTagMatching('.*:id/slideshow_controls_bar'), 10_000)
})

Then('the slideshow controls bar is visible', async () => {
  await waitForVisible(byTagMatching('.*:id/slideshow_controls_bar'), 10_000)
})

When('I select the slideshow interval pill', async () => {
  await dpadSelect(byTagMatching('.*:id/slider_ctrl_interval'))
  await browser.pause(400)
})

When('I open Photo Details from the controls bar', async () => {
  await dpadSelect(byTagMatching('.*:id/slider_ctrl_details'))
  await waitForVisible(byTag('photo_details_sheet'), 10_000)
})

When('I dismiss Photo Details with Back', async () => {
  await pressKey(Key.Back)
  await waitForGone(byTag('photo_details_sheet'), 10_000)
})

When('I open the Overlay editor from the controls bar', async () => {
  await dpadSelect(byTagMatching('.*:id/slider_ctrl_overlay'))
  await waitForVisible(byTag('overlay_editor_screen'), 10_000)
})
