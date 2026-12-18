import assert from 'node:assert/strict'
import { Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byTagMatching, dpadSelect, pressKey, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'

const SLIDER_TIMEOUT_MS = 15_000
const SETTLE_MS = 1_500

When('I set the seasonal period to 1 day in Content settings', async () => {
  await dpadSelect(byTag('nav_item_SETTINGS'))
  await waitForVisible(byTag('settings_hub_screen'))
  await dpadSelect(byTag('settings_category_VIEW'))
  await waitForVisible(byTag('pref_row_view_content'))
  await dpadSelect(byTag('pref_row_view_content'))
  await waitForVisible(byTag('pref_row_similar_assets_period_days'))
  await dpadSelect(byTag('pref_row_similar_assets_period_days'))
  await waitForVisible(byTag('pref_option_similar_assets_period_days=1'))
  await dpadSelect(byTag('pref_option_similar_assets_period_days=1'))
  await waitForVisible(byTag('pref_row_similar_assets_period_days'))
  await pressKey(Key.Back)
  await waitForVisible(byTag('settings_category_SCREENSAVER'))
})

When('I select the Seasonal screensaver type and start the screensaver', async () => {
  await dpadSelect(byTag('settings_category_SCREENSAVER'))
  await waitForVisible(byTag('pref_row_screensaver_type'))
  await dpadSelect(byTag('pref_row_screensaver_type'))
  await waitForVisible(byTag('pref_option_screensaver_type=SIMILAR_TIME_PERIOD'))
  await dpadSelect(byTag('pref_option_screensaver_type=SIMILAR_TIME_PERIOD'))
  await waitForVisible(byTag('pref_row_screensaver_start_now'))
  await dpadSelect(byTag('pref_row_screensaver_start_now'))
})

Then('the seasonal screensaver slideshow stays visible', async () => {
  await waitForGone(byTag('settings_hub_screen'), SLIDER_TIMEOUT_MS)
  await waitForVisible(byTagMatching('.*:id/pager'), SLIDER_TIMEOUT_MS)
  // Give the screensaver a moment to verify it did not immediately exit with empty assets.
  await browser.pause(SETTLE_MS)
  const pager = await $(byTagMatching('.*:id/pager'))
  assert.ok(await pager.isDisplayed(), 'Expected seasonal screensaver pager to remain displayed')
})
