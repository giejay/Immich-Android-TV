import { log } from '@giejay/android-e2e-runner/log'
import { demoLibraryTree } from './demo_library.js'
import { syntheticPhoto } from './synthetic_png.js'

const DEFAULT_DEMO_ASSET_COUNT = Object.values(demoLibraryTree).reduce((sum, n) => sum + n, 0)

export const immichUrl = (): string => process.env.E2E_IMMICH_URL ?? `http://localhost:${process.env.E2E_IMMICH_PORT ?? '22830'}`
export const deviceServerUrl = (): string => process.env.E2E_SERVER_URL_FROM_DEVICE ?? 'http://localhost:2283'

const E2E_ADMIN_EMAIL = 'e2e@immich.local'
const E2E_ADMIN_PASSWORD = 'immich-e2e-password-123'
const E2E_ADMIN_NAME = 'E2E Admin'

const cachedKeys = new Map<string, string>()

export async function api<T>(baseUrl: string, method: string, apiPath: string, body?: unknown, apiKey?: string): Promise<T> {
  const headers: Record<string, string> = {}
  if (apiKey) headers['x-api-key'] = apiKey
  if (body !== undefined && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json'
  }
  const res = await fetch(`${baseUrl}/api${apiPath}`, {
    method,
    headers,
    body: body === undefined ? undefined : body instanceof FormData ? body : JSON.stringify(body),
  })
  if (!res.ok) {
    throw new Error(`Immich ${method} ${apiPath} -> HTTP ${res.status}: ${await res.text()}`)
  }
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}

export async function waitForImmichReady(baseUrl = immichUrl(), timeoutMs = 60_000): Promise<void> {
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    try {
      const res = await fetch(`${baseUrl}/api/server/ping`)
      if (res.ok) return
    } catch {
      // retry until timeout
    }
    await new Promise((r) => setTimeout(r, 1000))
  }
  throw new Error(`Immich did not respond on ${baseUrl}/api/server/ping within ${timeoutMs} ms`)
}

export async function ensureAdminAndApiKey(baseUrl = immichUrl()): Promise<string> {
  const existing = cachedKeys.get(baseUrl)
  if (existing) return existing

  await waitForImmichReady(baseUrl)

  const signUpRes = await fetch(`${baseUrl}/api/auth/admin-sign-up`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      email: E2E_ADMIN_EMAIL,
      password: E2E_ADMIN_PASSWORD,
      name: E2E_ADMIN_NAME,
    }),
  })
  if (!signUpRes.ok && signUpRes.status !== 400 && signUpRes.status !== 409) {
    throw new Error(`Immich admin-sign-up failed: HTTP ${signUpRes.status}: ${await signUpRes.text()}`)
  }

  const login = await api<{ accessToken: string }>(baseUrl, 'POST', '/auth/login', {
    email: E2E_ADMIN_EMAIL,
    password: E2E_ADMIN_PASSWORD,
  })
  const keyRes = await fetch(`${baseUrl}/api/api-keys`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${login.accessToken}`,
    },
    body: JSON.stringify({
      name: 'e2e-runner',
      permissions: ['all'],
    }),
  })
  if (!keyRes.ok) {
    throw new Error(`Creating API key failed: HTTP ${keyRes.status}: ${await keyRes.text()}`)
  }
  const created = (await keyRes.json()) as { secret: string }
  cachedKeys.set(baseUrl, created.secret)
  return created.secret
}

export async function resetImmichLibrary(baseUrl = immichUrl(), apiKey?: string): Promise<void> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const libraries = await api<Array<{ id: string }>>(baseUrl, 'GET', '/libraries', undefined, key)
  for (const library of libraries) {
    await api(baseUrl, 'DELETE', `/libraries/${library.id}`, undefined, key)
  }
  const people = await api<{ people?: Array<{ id: string }> }>(baseUrl, 'GET', '/people?withHidden=true', undefined, key)
  const personIds = people.people?.map((person) => person.id) ?? []
  if (personIds.length > 0) {
    await api(baseUrl, 'DELETE', '/people', { ids: personIds }, key)
  }
  const partners = await api<Array<{ id: string }>>(baseUrl, 'GET', '/partners?direction=shared-by', undefined, key)
  for (const partner of partners) {
    await api(baseUrl, 'DELETE', `/partners/${partner.id}`, undefined, key)
  }
  const memories = await api<Array<{ id: string }>>(baseUrl, 'GET', '/memories', undefined, key)
  for (const memory of memories) {
    await api(baseUrl, 'DELETE', `/memories/${memory.id}`, undefined, key)
  }
  const albums = await api<Array<{ id: string }>>(baseUrl, 'GET', '/albums', undefined, key)
  // In parallel: after the large-library scenario there are thousands of albums to remove.
  await inParallel(albums, ALBUM_REQUESTS_IN_FLIGHT, (album) =>
    api(baseUrl, 'DELETE', `/albums/${album.id}`, undefined, key),
  )
  const search = await api<{ assets?: { items?: Array<{ id: string }> } }>(
    baseUrl,
    'POST',
    '/search/metadata',
    { page: 1, size: 1000 },
    key,
  )
  const ids = search.assets?.items?.map((item) => item.id) ?? []
  if (ids.length > 0) {
    await api(baseUrl, 'DELETE', '/assets', { force: true, ids }, key)
  }
  log(
    `reset Immich library (${memories.length} memories, ${personIds.length} people, ${albums.length} albums, ${ids.length} assets removed)`,
  )
}

export interface SeededAlbum {
  id: string
  name: string
  assetIds: string[]
}

export async function seedAlbumWithPhotos(
  albumName: string,
  count: number,
  baseUrl = immichUrl(),
  apiKey?: string,
): Promise<SeededAlbum> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const assetIds: string[] = []
  const now = new Date()

  for (let i = 0; i < count; i += 1) {
    const timestamp = new Date(now.getTime() - i * 60_000).toISOString()
    const bytes = syntheticPhoto()
    const form = new FormData()
    form.append('deviceAssetId', `e2e-${Date.now()}-${i}`)
    form.append('deviceId', 'e2e-device')
    form.append('fileCreatedAt', timestamp)
    form.append('fileModifiedAt', timestamp)
    form.append('assetData', new Blob([bytes], { type: 'image/png' }), `photo-${i + 1}.png`)

    const uploaded = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, key)
    assetIds.push(uploaded.id)
  }

  const album = await api<{ id: string; albumName: string }>(
    baseUrl,
    'POST',
    '/albums',
    { albumName, assetIds },
    key,
  )
  log(`seeded album "${albumName}" (${assetIds.length} photos)`)
  return { id: album.id, name: album.albumName, assetIds }
}

const ALBUM_REQUESTS_IN_FLIGHT = 16

/** Runs `task` for every item with at most `limit` running at once. */
async function inParallel<T>(items: T[], limit: number, task: (item: T) => Promise<unknown>): Promise<void> {
  let next = 0
  const worker = async (): Promise<void> => {
    while (next < items.length) {
      const item = items[next]
      next += 1
      await task(item)
    }
  }
  await Promise.all(Array.from({ length: Math.min(limit, items.length) }, worker))
}

/**
 * Creates `count` albums named `<prefix> 0001` … that all hold the same single photo, to reproduce
 * a library with thousands of albums (#25) without uploading thousands of photos.
 */
export async function seedManyAlbums(
  count: number,
  prefix: string,
  baseUrl = immichUrl(),
  apiKey?: string,
): Promise<string[]> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const first = await seedAlbumWithPhotos(albumNumber(prefix, 1, count), 1, baseUrl, key)
  const names = Array.from({ length: count }, (_, i) => albumNumber(prefix, i + 1, count))
  await inParallel(names.slice(1), ALBUM_REQUESTS_IN_FLIGHT, (albumName) =>
    api(baseUrl, 'POST', '/albums', { albumName, assetIds: first.assetIds }, key),
  )
  log(`seeded ${count} albums named "${prefix} …" sharing one photo`)
  return names
}

function albumNumber(prefix: string, index: number, count: number): string {
  return `${prefix} ${String(index).padStart(String(count).length, '0')}`
}

export interface SeededPerson {
  id: string
  name: string
  assetIds: string[]
  /** True when `GET /people/{id}/thumbnail` served a real crop, not a monogram. */
  thumbnailReady: boolean
}

export async function seedPersonWithPhotos(
  personName: string,
  count: number,
  baseUrl = immichUrl(),
  apiKey?: string,
): Promise<SeededPerson> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const person = await api<{ id: string; name: string }>(baseUrl, 'POST', '/people', { name: personName }, key)
  const assetIds: string[] = []
  const now = new Date()

  for (let i = 0; i < count; i += 1) {
    const timestamp = new Date(now.getTime() - i * 60_000).toISOString()
    const bytes = syntheticPhoto()
    const form = new FormData()
    form.append('deviceAssetId', `e2e-person-${person.id}-${i}`)
    form.append('deviceId', 'e2e-device')
    form.append('fileCreatedAt', timestamp)
    form.append('fileModifiedAt', timestamp)
    form.append('assetData', new Blob([bytes], { type: 'image/png' }), `person-${i + 1}.png`)

    const uploaded = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, key)
    assetIds.push(uploaded.id)
  }

  for (const assetId of assetIds) {
    await api(
      baseUrl,
      'POST',
      '/faces',
      { assetId, personId: person.id, x: 0, y: 0, width: 1, height: 1, imageWidth: 1, imageHeight: 1 },
      key,
    )
  }

  // Without a featured face Immich keeps serving a monogram; the People cards must show a real
  // portrait for the design audit.
  let thumbnailReady = false
  if (assetIds.length > 0) {
    await api(baseUrl, 'PUT', `/people/${person.id}`, { featureFaceAssetId: assetIds[0] }, key)
    const res = await fetch(`${baseUrl}/api/people/${person.id}/thumbnail`, { headers: { 'x-api-key': key } })
    thumbnailReady = res.ok
    if (!thumbnailReady) {
      log(`person ${person.id} thumbnail returned HTTP ${res.status}; card may fall back to monogram`)
    }
  }

  log(`seeded person "${personName}" (${assetIds.length} photos, thumbnail ready: ${thumbnailReady})`)
  return { id: person.id, name: person.name, assetIds, thumbnailReady }
}

/**
 * Creates an `on_this_day` memory for today's month/day so the Home hero shows a real photo and
 * "MEMORY · N YEARS AGO TODAY" instead of the empty fallback.
 */
export async function seedOnThisDayMemory(
  assetIds: string[],
  baseUrl = immichUrl(),
  apiKey?: string,
  yearsAgo = 3,
): Promise<{ id: string }> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const memoryAt = new Date()
  memoryAt.setFullYear(memoryAt.getFullYear() - yearsAgo)
  const memory = await api<{ id: string }>(
    baseUrl,
    'POST',
    '/memories',
    {
      type: 'on_this_day',
      data: { year: memoryAt.getFullYear() },
      memoryAt: memoryAt.toISOString(),
      assetIds,
    },
    key,
  )
  log(`seeded an on-this-day memory (${assetIds.length} photos, ${yearsAgo} years ago)`)
  return { id: memory.id }
}

/**
 * Scans the mounted `/demo-library` folder as an external Immich library. Gives the Folders screen
 * real names, real cover thumbnails and real photo counts.
 */
export async function seedExternalLibrary(
  baseUrl = immichUrl(),
  apiKey?: string,
  importPath = '/demo-library',
  timeoutMs = 60_000,
  minAssets = DEFAULT_DEMO_ASSET_COUNT,
): Promise<{ id: string; assetCount: number }> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const me = await api<{ id: string }>(baseUrl, 'GET', '/users/me', undefined, key)
  const library = await api<{ id: string }>(baseUrl, 'POST', '/libraries', { ownerId: me.id, importPaths: [importPath] }, key)
  await api(baseUrl, 'POST', `/libraries/${library.id}/scan`, undefined, key)

  // Immich 2.x no longer maintains `assetCount` on the library object (it stays 0 after a scan),
  // and `/search/metadata` `total` only counts items in the returned page (`size`), so pass at
  // least `minAssets` to detect when the whole external tree has been indexed.
  const deadline = Date.now() + timeoutMs
  let assetCount = 0
  while (Date.now() < deadline) {
    const found = await api<{ assets: { total: number } }>(
      baseUrl,
      'POST',
      '/search/metadata',
      { libraryId: library.id, size: Math.max(minAssets, 100) },
      key,
    )
    assetCount = found.assets.total
    if (assetCount >= minAssets) break
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  if (assetCount < minAssets) {
    throw new Error(`External library ${importPath} indexed ${assetCount}/${minAssets} assets after ${timeoutMs} ms`)
  }
  log(`scanned external library ${importPath} (${assetCount} assets)`)
  return { id: library.id, assetCount }
}

export const E2E_VIEWER_EMAIL = 'e2e-viewer@immich.local'
export const E2E_VIEWER_PASSWORD = 'immich-e2e-viewer-123'

/** A second, non-admin account so an album can be shared and show its shared badge. */
export async function ensureViewer(baseUrl: string, key: string): Promise<{ id: string }> {
  const users = await listAdminUsers(baseUrl, key)
  const existing = users.find((user) => user.email === E2E_VIEWER_EMAIL)
  if (existing) return existing

  const res = await fetch(`${baseUrl}/api/admin/users`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'x-api-key': key },
    body: JSON.stringify({ email: E2E_VIEWER_EMAIL, password: E2E_VIEWER_PASSWORD, name: 'E2E Viewer' }),
  })
  if (res.ok) {
    return (await res.json()) as { id: string }
  }
  if (res.status !== 409) {
    throw new Error(`Creating the e2e viewer failed: HTTP ${res.status}: ${await res.text()}`)
  }
  const created = (await listAdminUsers(baseUrl, key)).find((user) => user.email === E2E_VIEWER_EMAIL)
  if (!created) throw new Error('The e2e viewer exists but could not be found')
  return created
}

/** Immich has returned both a bare array and a `{ users }` page for this endpoint. */
async function listAdminUsers(baseUrl: string, key: string): Promise<Array<{ id: string; email: string }>> {
  const users = await api<Array<{ id: string; email: string }> | { users?: Array<{ id: string; email: string }> }>(
    baseUrl,
    'GET',
    '/admin/users',
    undefined,
    key,
  )
  return Array.isArray(users) ? users : (users.users ?? [])
}

/** Adds a read-only second user, which is what makes Immich report the album as shared. */
export async function shareAlbumWithViewer(
  albumId: string,
  baseUrl = immichUrl(),
  apiKey?: string,
): Promise<void> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const viewer = await ensureViewer(baseUrl, key)
  await api(baseUrl, 'PUT', `/albums/${albumId}/users`, { albumUsers: [{ userId: viewer.id, role: 'viewer' }] }, key)
  log(`shared album ${albumId} with ${E2E_VIEWER_EMAIL}`)
}
export interface SeededPhotos {
  assetIds: string[]
}

/** Uploads photos that belong to no album, so they only show up in the asset feeds. */
export async function seedLoosePhotos(
  count: number,
  baseUrl = immichUrl(),
  apiKey?: string,
): Promise<SeededPhotos> {
  const key = apiKey ?? (await ensureAdminAndApiKey(baseUrl))
  const assetIds: string[] = []
  const now = new Date()

  for (let i = 0; i < count; i += 1) {
    const timestamp = new Date(now.getTime() - i * 60_000).toISOString()
    const bytes = syntheticPhoto()
    const form = new FormData()
    form.append('deviceAssetId', `e2e-loose-${Date.now()}-${i}`)
    form.append('deviceId', 'e2e-device')
    form.append('fileCreatedAt', timestamp)
    form.append('fileModifiedAt', timestamp)
    form.append('assetData', new Blob([bytes], { type: 'image/png' }), `loose-${i + 1}.png`)

    const uploaded = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, key)
    assetIds.push(uploaded.id)
  }

  log(`seeded ${assetIds.length} loose photos`)
  return { assetIds }
}
