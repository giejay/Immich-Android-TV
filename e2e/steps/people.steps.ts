import { Given, When } from '@cucumber/cucumber'
import { byTag, byText, dpadSelect, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedPersonWithPhotos } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

Given('the Immich server has a person {string} with {int} photos', async function (this: ImmichWorld, personName: string, count: number) {
  const person = await seedPersonWithPhotos(personName, count, immichUrl(), this.requireApiKey())
  this.seededPeople.push(person)
})

When('I open the People section from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_PEOPLE'))
  await waitForVisible(byTag('people_screen'), 20_000)
  await waitForVisible(byText('Zoe'), 20_000)
  await waitForVisible(byText('Alice'), 20_000)
})

When('I sort people by name A-Z', async () => {
  await dpadSelect(byTag('people_sort_NAME_ASC'))
  await browser.pause(400)
})

When('I open the person {string}', async (personName: string) => {
  await dpadSelect(byText(personName))
  await waitForVisible(byTag('person_assets_screen'), 20_000)
})

When('I toggle Use in screensaver on the person', async () => {
  await dpadSelect(byTag('person_screensaver_chip'))
  await browser.pause(400)
})

When('I select the person {string} in the picker', async (personName: string) => {
  await dpadSelect(byText(personName))
  await browser.pause(400)
})
