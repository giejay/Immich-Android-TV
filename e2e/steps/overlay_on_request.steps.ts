import assert from 'node:assert/strict'
import { Then } from '@cucumber/cucumber'
import { byTagMatching, byText, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'

// Every photo in the scenario has a position ("1/3"), which the default overlay shows.
const MEDIA_COUNT = 'android=new UiSelector().textMatches("[0-9]+/[0-9]+")'

Then('the photo overlay is hidden', async () => {
  // The overlay fills in shortly after the photo settles; make sure it does not pop up late.
  await browser.pause(1_500)
  assert.equal(await $(MEDIA_COUNT).isExisting(), false, 'Expected no photo overlay on screen')
  assert.equal(await $(byTagMatching('.*:id/pager')).isDisplayed(), true, 'Expected the photo to still be open')
})

Then('the photo overlay shows {string}', async (text: string) => {
  await waitForVisible(byText(text), 10_000)
})

Then('the slideshow controls bar is hidden', async () => {
  await waitForGone(byTagMatching('.*:id/slideshow_controls_bar'), 10_000)
})
