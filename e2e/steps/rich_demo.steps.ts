import { Given } from '@cucumber/cucumber'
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
  'the Immich server has a shared album {string} with {int} photos',
  async function (this: ImmichWorld, albumName: string, count: number) {
    const album = await seedAlbumWithPhotos(albumName, count, immichUrl(), this.requireApiKey())
    this.seededAlbums.push(album)
    await shareAlbumWithViewer(album.id, immichUrl(), this.requireApiKey())
  },
)
