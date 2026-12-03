import { Then, When } from '@cucumber/cucumber'
import { byTag, byText, dpadSelect, waitForVisible } from '@giejay/android-e2e-runner/ui'

When('I open the Photo Overlay editor from Settings', async () => {
  await dpadSelect(byTag('nav_item_SETTINGS'))
  await waitForVisible(byTag('settings_hub_screen'))
  await dpadSelect(byTag('settings_category_OVERLAY'))
  await waitForVisible(byTag('overlay_editor_screen'))
})

When('I select the {string} overlay zone', async (zoneLabel: string) => {
  await dpadSelect(byText(zoneLabel))
})

When('I add the {string} field', async (chipLabel: string) => {
  await dpadSelect(byText(chipLabel))
})

Then('the active zone shows {string}', async (fieldTitle: string) => {
  await waitForVisible(byText(fieldTitle))
})
