import { log } from '@giejay/android-e2e-runner/log'
import { api } from './immich.js'
import type { SeededPerson } from './immich.js'

/** The memory Immich makes for a birthday: its year is the year of birth, not that of the photos. */
export async function seedBirthdayMemory(
  person: SeededPerson,
  yearOfBirth: number,
  baseUrl: string,
  apiKey: string,
): Promise<void> {
  await api(
    baseUrl,
    'POST',
    '/memories',
    {
      type: 'birthday',
      data: { year: yearOfBirth, personId: person.id, personName: person.name },
      memoryAt: new Date().toISOString(),
      assetIds: person.assetIds,
    },
    apiKey,
  )
  log(`seeded a birthday memory of ${person.name}, born in ${yearOfBirth}`)
}
