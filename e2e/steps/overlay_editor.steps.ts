import assert from 'node:assert/strict'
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
  // The calm editor keeps the field palette closed behind the dashed "+ Add field" row, so open
  // it first and then pick the chip it reveals.
  await dpadSelect(byTag('overlay_add_field_row'))
  await dpadSelect(byText(chipLabel))
})

Then('the active zone shows {string}', async (fieldTitle: string) => {
  await waitForVisible(byText(fieldTitle))
})

When('I set the overlay text brightness to {int}%', async (percent: number) => {
  await dpadSelect(byText(`${percent}%`))
})

Then('the overlay text brightness is {int}%', async (percent: number) => {
  // Compose exposes the checked segment and its text as parent and child.
  await waitForVisible(`android=new UiSelector().checked(true).childSelector(new UiSelector().text("${percent}%"))`)
})

Then(/^the field uses (bold|regular) text$/, async (weight: string) => {
  const bold = await $(byTag('overlay_field_bold')).getAttribute('checked')
  assert.equal(bold, weight === 'bold' ? 'true' : 'false')
})

Then('the overlay field option {string} is chosen', async (option: string) => {
  await waitForVisible(byTag(`overlay_field_${option}`))
  assert.equal(await $(byTag(`overlay_field_${option}`)).getAttribute('checked'), 'true')
})
