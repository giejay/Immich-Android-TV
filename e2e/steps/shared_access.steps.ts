import assert from 'node:assert/strict'
import { Given, Then } from '@cucumber/cucumber'
import { clearAndLaunchApp } from '@giejay/android-e2e-runner/device'
import { byTag, byText, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { immichUrl } from '../support/immich.js'
import {
  ensureViewerApiKey,
  favoriteAsOwner,
  shareAssetsInAlbumWithViewer,
  shareLibraryWithViewerOutsideTimeline,
  sharePersonWithViewer,
} from '../support/shared_access.js'
import type { ImmichWorld } from '../support/world.js'

const GRID_TIMEOUT_MS = 20_000

Given(
  'the photos of the person {string} are in the album {string} shared with the viewer account',
  async function (this: ImmichWorld, personName: string, albumName: string) {
    const person = this.seededPeople.find((entry) => entry.name === personName)
    assert.ok(person, `No seeded person named "${personName}"`)
    const album = await shareAssetsInAlbumWithViewer(albumName, person.assetIds, immichUrl(), this.requireApiKey())
    this.seededAlbums.push(album)
  },
)

Given('the person {string} is shared with the viewer account', async function (this: ImmichWorld, personName: string) {
  const person = this.seededPeople.find((entry) => entry.name === personName)
  assert.ok(person, `No seeded person named "${personName}"`)
  await sharePersonWithViewer(person.id, immichUrl(), this.requireApiKey())
})

Given('the owner marked the photos of the person {string} as favorite', async function (this: ImmichWorld, personName: string) {
  const person = this.seededPeople.find((entry) => entry.name === personName)
  assert.ok(person, `No seeded person named "${personName}"`)
  await favoriteAsOwner(person.assetIds, immichUrl(), this.requireApiKey())
})

Given('the viewer account has a partner who is not shown in the timeline', async function (this: ImmichWorld) {
  await shareLibraryWithViewerOutsideTimeline(immichUrl(), this.requireApiKey())
})

Given('the app is signed in as the viewer account', async function (this: ImmichWorld) {
  const viewerKey = await ensureViewerApiKey(immichUrl(), this.requireApiKey())
  clearAndLaunchApp({
    extras: {
      e2e_host_name: this.serverUrlFromDevice,
      e2e_api_key: viewerKey,
    },
  })
  await waitForVisible(byText('Albums'), 30_000)
})

Then('the screen shows the photos of the album {string}', async function (this: ImmichWorld, albumName: string) {
  const album = this.seededAlbums.find((entry) => entry.name === albumName)
  assert.ok(album, `No seeded album named "${albumName}"`)
  await expectTiles(album.assetIds)
})

Then('the screen shows the photos of the person {string}', async function (this: ImmichWorld, personName: string) {
  const person = this.seededPeople.find((entry) => entry.name === personName)
  assert.ok(person, `No seeded person named "${personName}"`)
  await expectTiles(person.assetIds)
})

Then('the person page has no photos for this filter', async () => {
  await waitForVisible(byText('No photos or videos match this filter'), GRID_TIMEOUT_MS)
})

async function expectTiles(assetIds: string[]): Promise<void> {
  for (const assetId of assetIds) {
    await waitForVisible(byTag(`asset_tile_${assetId}`), GRID_TIMEOUT_MS)
  }
}
