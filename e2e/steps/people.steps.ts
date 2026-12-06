import assert from 'node:assert/strict'
import { Given, When } from '@cucumber/cucumber'
import { byTag, byText, dpadSelect, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedPersonWithPhotos } from '../support/immich.js'
import type { SeededPerson } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const SETTLE_MS = 400
const FOCUS_TIMEOUT_MS = 5_000

interface Bounds {
  left: number
  top: number
}

function parseBounds(raw: string | null | undefined): Bounds | null {
  const match = raw ? /\[(\d+),(\d+)]\[\d+,\d+]/.exec(raw) : null
  return match ? { left: Number(match[1]), top: Number(match[2]) } : null
}

/** The seeded person whose avatar sits top-left in the grid, i.e. the first item visually. */
async function firstGridPerson(people: SeededPerson[]): Promise<string> {
  const placed: { name: string; bounds: Bounds }[] = []
  for (const person of people) {
    const avatar = await $(byTag(`person_avatar_${person.id}`))
    if (!(await avatar.isExisting())) continue
    const bounds = parseBounds(await avatar.getAttribute('bounds'))
    if (bounds) placed.push({ name: person.name, bounds })
  }
  placed.sort((a, b) => a.bounds.top - b.bounds.top || a.bounds.left - b.bounds.left)
  return placed[0]?.name ?? '<none>'
}

Given('the Immich server has a person {string} with {int} photos', async function (this: ImmichWorld, personName: string, count: number) {
  const person = await seedPersonWithPhotos(personName, count, immichUrl(), this.requireApiKey())
  this.seededPeople.push(person)
})

When('I open the People section from the navigation rail', async function (this: ImmichWorld) {
  await dpadSelect(byTag('nav_item_PEOPLE'))
  await waitForVisible(byTag('people_screen'), 20_000)
  for (const person of this.seededPeople) {
    await waitForVisible(byTag(`person_avatar_${person.id}`), 20_000)
  }
})

When('I sort people by name A-Z', async function (this: ImmichWorld) {
  await dpadSelect(byTag('people_sort_NAME_ASC'))
  const people = this.seededPeople
  // Photo counts order the default sort (Zoe has more photos than Alice here), so A-Z only
  // holds if the grid's first card is the alphabetically first person.
  const expectedFirst = people
    .map((person) => person.name)
    .sort((a, b) => a.localeCompare(b))[0]
  await browser
    .waitUntil(async () => (await firstGridPerson(people)) === expectedFirst, { timeout: FOCUS_TIMEOUT_MS })
    .catch(async () => {
      const actualFirst = await firstGridPerson(people)
      assert.fail(`Expected the A-Z grid to start with "${expectedFirst}", but the top-left card was "${actualFirst}"`)
    })
})

When('I open the person {string}', async (personName: string) => {
  await dpadSelect(byText(personName))
  await waitForVisible(byTag('person_assets_screen'), 20_000)
})

When('I toggle Use in screensaver on the person', async () => {
  await dpadSelect(byTag('person_screensaver_chip'))
  await browser.pause(SETTLE_MS)
})

When('I select the person {string} in the picker', async (personName: string) => {
  await dpadSelect(byText(personName))
  await browser.pause(SETTLE_MS)
})
