import assert from 'node:assert/strict'
import { Given, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl, seedPersonWithPhotos } from '../support/immich.js'
import type { SeededPerson } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const SETTLE_MS = 400
const FOCUS_TIMEOUT_MS = 5_000

/**
 * The Bento design puts the name label outside the focusable circle, so D-pad helpers must aim
 * at `person_avatar_<id>` (the circle) rather than the text node below it.
 */
function avatarTagFor(people: SeededPerson[], personName: string): string {
  const person = people.find((entry) => entry.name === personName)
  assert.ok(person, `No seeded person named "${personName}"`)
  return `person_avatar_${person.id}`
}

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
  // Opening People from the rail leaves focus on `nav_item_PEOPLE`. Step Right into the grid,
  // then Up into the sort header (so D-pad reaches the right-aligned pills even on a partial row).
  await pressKey(Key.Right)
  await browser.pause(SETTLE_MS)
  await pressKey(Key.Up)
  await browser.pause(SETTLE_MS)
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

When('I open the person {string}', async function (this: ImmichWorld, personName: string) {
  await dpadSelect(byTag(avatarTagFor(this.seededPeople, personName)))
  await waitForVisible(byTag('person_assets_screen'), 20_000)
})

When('I toggle Use in screensaver on the person', async () => {
  await dpadSelect(byTag('person_screensaver_chip'))
  await browser.pause(SETTLE_MS)
})

When('I toggle Favorites on the person', async () => {
  await dpadSelect(byTag('person_favorites_chip'))
  await browser.pause(SETTLE_MS)
})

When('I select the person {string} in the picker', async function (this: ImmichWorld, personName: string) {
  await dpadSelect(byTag(avatarTagFor(this.seededPeople, personName)))
  await browser.pause(SETTLE_MS)
})
