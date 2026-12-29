import { Given, Then, When } from '@cucumber/cucumber'
import { $ } from '@wdio/globals'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byText, byTextStartingWith, dpadSelect, isFocusedOn, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import assert from 'node:assert/strict'
import { immichUrl, seedAlbumWithPhotos } from '../support/immich.js'
import { locatePhoto } from '../support/places.js'
import type { ImmichWorld } from '../support/world.js'

function seededResult(world: ImmichWorld): string {
  const id = world.seededAlbums[0]?.assetIds[0]
  assert.ok(id, 'A seeded photo is required')
  return byTag(`photo_search_result_${id}`)
}

When('I open Search from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_SEARCH'))
  await waitForVisible(byTag('photo_search_query'))
})

async function enterFileName(fileName: string): Promise<void> {
  await dpadSelect(byTag('photo_search_in'))
  await dpadSelect(byTextStartingWith('File name'))
  const querySelector = byTag('photo_search_query')
  await dpadSelect(querySelector)
  const query = await $(querySelector)
  await query.setValue(fileName)
  if (await browser.isKeyboardShown()) await pressKey(Key.Back)
}

When('I search for the file name {string}', async (fileName: string) => {
  await enterFileName(fileName)
})

When('I type the file name {string} without submitting', enterFileName)

Then('the seeded photo appears in the search results', async function (this: ImmichWorld) {
  await waitForVisible(seededResult(this))
})

When('I open the seeded photo from the search results', async function (this: ImmichWorld) {
  await dpadSelect(seededResult(this))
  await waitForVisible('android=new UiSelector().resourceIdMatches(".*:id/pager")')
})

Then('the seeded search result has focus', async function (this: ImmichWorld) {
  await browser.waitUntil(() => isFocusedOn(seededResult(this)))
})

Then('the search reports that no photos or videos matched', async () => {
  await waitForVisible(byText('No matching photos or videos.'))
})

function seededPerson(world: ImmichWorld, name: string) {
  const person = world.seededPeople.find((entry) => entry.name === name)
  assert.ok(person, `No seeded person named "${name}"`)
  return person
}

When('I pick {string} in the People filter sheet', async function (this: ImmichWorld, name: string) {
  const person = seededPerson(this, name)
  await dpadSelect(byTag('photo_search_filter_PEOPLE'))
  await waitForVisible(byTag('photo_search_sheet_PEOPLE'))
  // The circle is the focus target; the name label sits below it, outside the focusable node.
  await dpadSelect(byTag(`photo_search_person_${person.id}`))
  await dpadSelect(byTag('photo_search_sheet_show'))
})

Then('the People filter shows {string}', async (name: string) => {
  await waitForVisible(byText(`People · ${name}`))
})

Then('the photos of {string} appear in the search results', async function (this: ImmichWorld, name: string) {
  for (const assetId of seededPerson(this, name).assetIds) {
    await waitForVisible(byTag(`photo_search_result_${assetId}`), 20_000)
  }
})

const GDYNIA = { latitude: 54.5189, longitude: 18.5305 }

Given('the Immich server has a photo taken in Gdynia', async function (this: ImmichWorld) {
  const album = await seedAlbumWithPhotos('Places Album', 1, immichUrl(), this.requireApiKey())
  this.seededAlbums.push(album)
  await locateInGdynia(this, album.assetIds[0])
})

Given('the photos of {string} were taken in Gdynia', async function (this: ImmichWorld, name: string) {
  for (const assetId of seededPerson(this, name).assetIds) await locateInGdynia(this, assetId)
})

async function locateInGdynia(world: ImmichWorld, assetId: string): Promise<void> {
  const { latitude, longitude } = GDYNIA
  world.seededCity = await locatePhoto(assetId, latitude, longitude, immichUrl(), world.requireApiKey())
}

function seededCity(world: ImmichWorld): string {
  assert.ok(world.seededCity, 'A located photo is required')
  return world.seededCity
}

When('I pick the seeded city in the Places filter sheet', async function (this: ImmichWorld) {
  await dpadSelect(byTag('photo_search_filter_PLACES'))
  await waitForVisible(byTag('photo_search_sheet_PLACES'))
  await dpadSelect(byTag(`photo_search_place_${seededCity(this)}`))
  await dpadSelect(byTag('photo_search_sheet_show'))
})

Then('the Places filter shows the seeded city', async function (this: ImmichWorld) {
  await waitForVisible(byText(`Places · ${seededCity(this)}`))
})

Then('the day header shows the seeded city', async function (this: ImmichWorld) {
  await waitForVisible(byTextStartingWith(`${seededCity(this)} · `), 20_000)
})
