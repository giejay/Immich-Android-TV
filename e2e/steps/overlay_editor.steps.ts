import { Then, When } from '@cucumber/cucumber'
import { byTag, byText, dpadSelect, waitForVisible } from '@giejay/android-e2e-runner/ui'

When('I open the Photo Overlay editor from Settings', async () => {
  await dpadSelect(byText('Settings'))
  await dpadSelect(byText('View Settings'))
  await dpadSelect(byText('Slideshow'))
  await dpadSelect(byText('Customize metadata'))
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
