import assert from 'node:assert/strict'
import { Given, Then } from '@cucumber/cucumber'
import { byText, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { seedBirthdayMemory } from '../support/birthday_memory.js'
import {
  immichUrl,
  seedAlbumWithPhotos,
  seedExternalLibrary,
  seedLoosePhotos,
  seedOnThisDayMemory,
  shareAlbumWithViewer,
} from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

/**
 * Seeds the rich demo data the design audit and PR screenshots need. Every screen should show a
 * real photo instead of a placeholder, which is what makes the visual comparison honest.
 */

Given('the Immich server has a demo library with nested folders', async function (this: ImmichWorld) {
  const library = await seedExternalLibrary(immichUrl(), this.requireApiKey())
  this.seededLibraries.push(library)
})

Given(
  'the Immich server has an on-this-day memory with {int} photos',
  async function (this: ImmichWorld, count: number) {
    const photos = await seedLoosePhotos(count, immichUrl(), this.requireApiKey())
    this.seededPhotos.push(...photos.assetIds)
    await seedOnThisDayMemory(photos.assetIds, immichUrl(), this.requireApiKey())
  },
)

Given(
  'the Immich server has an on-this-day memory from {int} year(s) ago with {int} photo(s)',
  async function (this: ImmichWorld, yearsAgo: number, count: number) {
    const photos = await seedLoosePhotos(count, immichUrl(), this.requireApiKey())
    this.seededPhotos.push(...photos.assetIds)
    await seedOnThisDayMemory(photos.assetIds, immichUrl(), this.requireApiKey(), yearsAgo)
  },
)

Given(
  'the Immich server has a birthday memory of {string}, born in {int}',
  async function (this: ImmichWorld, personName: string, yearOfBirth: number) {
    const person = this.seededPeople.find((entry) => entry.name === personName)
    assert.ok(person, `No seeded person named "${personName}"`)
    await seedBirthdayMemory(person, yearOfBirth, immichUrl(), this.requireApiKey())
  },
)

Then('the home screen shows memories from this year', async () => {
  await waitForVisible(byText(String(new Date().getFullYear())), 20_000)
})

Then('the home screen shows memories from {int} to {int} year(s) ago', async (oldest: number, newest: number) => {
  const thisYear = new Date().getFullYear()
  await waitForVisible(byText(`${thisYear - oldest} \u2013 ${thisYear - newest}`), 20_000)
})

Given(
  'the Immich server has a shared album {string} with {int} photos',
  async function (this: ImmichWorld, albumName: string, count: number) {
    const album = await seedAlbumWithPhotos(albumName, count, immichUrl(), this.requireApiKey())
    this.seededAlbums.push(album)
    await shareAlbumWithViewer(album.id, immichUrl(), this.requireApiKey())
  },
)
