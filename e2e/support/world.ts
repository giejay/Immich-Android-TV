import { setWorldConstructor, World } from '@cucumber/cucumber'
import type { SeededAlbum, SeededPerson } from './immich.js'

export class ImmichWorld extends World {
  apiKey?: string
  serverUrlFromDevice = 'http://localhost:2283'
  seededAlbums: SeededAlbum[] = []
  seededPeople: SeededPerson[] = []
  seededPhotos: string[] = []
  /** City Immich resolved for the photo seeded by a Places scenario. */
  seededCity?: string
  seededLibraries: Array<{ id: string; assetCount: number }> = []

  requireApiKey(): string {
    if (!this.apiKey) throw new Error('Immich API key is not initialized in ImmichWorld')
    return this.apiKey
  }
}

setWorldConstructor(ImmichWorld)
