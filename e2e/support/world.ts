import { setWorldConstructor, World } from '@cucumber/cucumber'
import type { MintedCompanionKey } from './companion.js'
import type { SeededAlbum, SeededPerson } from './immich.js'

export class ImmichWorld extends World {
  apiKey?: string
  serverUrlFromDevice = 'http://localhost:2283'
  seededAlbums: SeededAlbum[] = []
  seededPeople: SeededPerson[] = []
  seededPhotos: string[] = []
  /** City Immich resolved for the photo seeded by a Places scenario. */
  seededCity?: string
  /** Key minted by the stub companion during a phone sign-in scenario. */
  companionMint?: MintedCompanionKey
  seededLibraries: Array<{ id: string; assetCount: number }> = []

  requireApiKey(): string {
    if (!this.apiKey) throw new Error('Immich API key is not initialized in ImmichWorld')
    return this.apiKey
  }
}

setWorldConstructor(ImmichWorld)
