import { Given } from '@cucumber/cucumber'
import { seedCameraAlbum } from '../support/camera_photos.js'
import type { ImmichWorld } from '../support/world.js'

Given(
  'the Immich server has an album {string} with a photo taken at 35 mm, f\\/2.8, 1\\/250 s and ISO 400 with the lens {string}',
  { timeout: 60_000 },
  async function (this: ImmichWorld, albumName: string, lens: string) {
    const settings = { lens, focalLength: 35, fNumber: 2.8, shutterFraction: 250, iso: 400 }
    this.seededAlbums.push(await seedCameraAlbum(albumName, settings, this.requireApiKey()))
  },
)
