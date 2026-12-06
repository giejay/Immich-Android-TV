import { log } from '@giejay/android-e2e-runner/log'
import { syntheticPhoto } from './synthetic_png.js'

export const immichUrl = (): string => process.env.E2E_IMMICH_URL ?? `http://localhost:${process.env.E2E_IMMICH_PORT ?? '22830'}`
export const deviceServerUrl = (): string => process.env.E2E_SERVER_URL_FROM_DEVICE ?? 'http://localhost:2283'

const E2E_ADMIN_EMAIL = 'e2e@immich.local'
const E2E_ADMIN_PASSWORD = 'immich-e2e-password-123'
const E2E_ADMIN_NAME = 'E2E Admin'

const cachedKeys = new Map<string, string>()

async function api<T>(baseUrl: string, method: string, apiPath: string, body?: unknown, apiKey?: string): Promise<T> {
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
  const people = await api<{ people?: Array<{ id: string }> }>(baseUrl, 'GET', '/people?withHidden=true', undefined, key)
  const personIds = people.people?.map((person) => person.id) ?? []
  if (personIds.length > 0) {
    await api(baseUrl, 'DELETE', '/people', { ids: personIds }, key)
  }
  const albums = await api<Array<{ id: string }>>(baseUrl, 'GET', '/albums', undefined, key)
  for (const album of albums) {
    await api(baseUrl, 'DELETE', `/albums/${album.id}`, undefined, key)
  }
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
  log(`reset Immich library (${personIds.length} people, ${albums.length} albums, ${ids.length} assets removed)`)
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
    const bytes = syntheticPhoto(i + 1)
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

export interface SeededPerson {
  id: string
  name: string
  assetIds: string[]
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
    const bytes = syntheticPhoto(i + 1)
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

  log(`seeded person "${personName}" (${assetIds.length} photos)`)
  return { id: person.id, name: person.name, assetIds }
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
    const bytes = syntheticPhoto(i + 1)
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
