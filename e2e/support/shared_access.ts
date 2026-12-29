import { log } from '@giejay/android-e2e-runner/log'
import { api, E2E_VIEWER_EMAIL, E2E_VIEWER_PASSWORD, ensureViewer, shareAlbumWithViewer } from './immich.js'
import type { SeededAlbum } from './immich.js'

/**
 * The permissions the README tells users to grant. The viewer key uses these (not `all`) so the
 * scenarios catch behaviour that only breaks for a restricted, non-admin TV account.
 * `folder.read` is left out: the pinned Immich server rejects it as an unknown permission.
 */
const README_API_KEY_PERMISSIONS = [
  'activity.read',
  'album.download',
  'album.read',
  'archive.read',
  'asset.download',
  'asset.read',
  'asset.view',
  'face.read',
  'library.read',
  'memory.read',
  'partner.read',
  'person.read',
  'session.read',
  'tag.asset',
  'tag.read',
  'timeline.read',
]

const cachedViewerKeys = new Map<string, string>()

/** An API key that belongs to the non-admin viewer account, with only the README permissions. */
export async function ensureViewerApiKey(baseUrl: string, adminKey: string): Promise<string> {
  const cached = cachedViewerKeys.get(baseUrl)
  if (cached) return cached

  await ensureViewer(baseUrl, adminKey)
  const login = await api<{ accessToken: string }>(baseUrl, 'POST', '/auth/login', {
    email: E2E_VIEWER_EMAIL,
    password: E2E_VIEWER_PASSWORD,
  })
  const res = await fetch(`${baseUrl}/api/api-keys`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${login.accessToken}` },
    body: JSON.stringify({ name: 'e2e-viewer', permissions: README_API_KEY_PERMISSIONS }),
  })
  if (!res.ok) {
    throw new Error(`Creating the viewer API key failed: HTTP ${res.status}: ${await res.text()}`)
  }
  const { secret } = (await res.json()) as { secret: string }
  cachedViewerKeys.set(baseUrl, secret)
  return secret
}

/**
 * Puts already-uploaded assets in a new album that is shared with the viewer. The viewer owns
 * nothing and has no partner sharing with the admin, so shared-album membership is the only
 * thing that grants access to these assets.
 */
export async function shareAssetsInAlbumWithViewer(
  albumName: string,
  assetIds: string[],
  baseUrl: string,
  adminKey: string,
): Promise<SeededAlbum> {
  const album = await api<{ id: string; albumName: string }>(
    baseUrl,
    'POST',
    '/albums',
    { albumName, assetIds },
    adminKey,
  )
  await shareAlbumWithViewer(album.id, baseUrl, adminKey)
  log(`put ${assetIds.length} assets in album "${albumName}" shared with the viewer`)
  return { id: album.id, name: album.albumName, assetIds }
}

interface AdminUser {
  id: string
  email: string
  clusterGroupId?: string
}

async function listAdminUsers(baseUrl: string, adminKey: string): Promise<AdminUser[]> {
  const users = await api<AdminUser[] | { users?: AdminUser[] }>(baseUrl, 'GET', '/admin/users', undefined, adminKey)
  return Array.isArray(users) ? users : (users.users ?? [])
}

async function viewerBearer(baseUrl: string): Promise<{ Authorization: string }> {
  const login = await api<{ accessToken: string }>(baseUrl, 'POST', '/auth/login', {
    email: E2E_VIEWER_EMAIL,
    password: E2E_VIEWER_PASSWORD,
  })
  return { Authorization: `Bearer ${login.accessToken}` }
}

/**
 * Immich 3 only lets people be shared between users of the same cluster group, so the admin
 * invites the viewer and the viewer accepts. The group outlives scenarios (only people, albums
 * and assets are reset), hence the early return.
 */
async function ensureSharedClusterGroup(baseUrl: string, adminKey: string): Promise<void> {
  const viewer = await ensureViewer(baseUrl, adminKey)
  const users = await listAdminUsers(baseUrl, adminKey)
  const admin = users.find((user) => user.email !== E2E_VIEWER_EMAIL && user.clusterGroupId)
  const viewerUser = users.find((user) => user.id === viewer.id)
  if (!admin?.clusterGroupId) throw new Error('The admin has no cluster group; is this Immich 3 or newer?')
  if (viewerUser?.clusterGroupId === admin.clusterGroupId) return

  await api(baseUrl, 'PUT', `/cluster-groups/${admin.clusterGroupId}/requests`, { userId: viewer.id }, adminKey)
  const bearer = await viewerBearer(baseUrl)
  const requests = await apiWithHeaders<Array<{ id: string }>>(baseUrl, 'GET', '/cluster-groups/requests', bearer)
  for (const request of requests) {
    await apiWithHeaders(baseUrl, 'POST', `/cluster-groups/requests/${request.id}/accept`, bearer)
  }
}

async function apiWithHeaders<T>(
  baseUrl: string,
  method: string,
  apiPath: string,
  headers: Record<string, string>,
  body?: unknown,
): Promise<T> {
  const res = await fetch(`${baseUrl}/api${apiPath}`, {
    method,
    headers: body === undefined ? headers : { ...headers, 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  if (!res.ok) throw new Error(`Immich ${method} ${apiPath} -> HTTP ${res.status}: ${await res.text()}`)
  const text = await res.text()
  return (text ? JSON.parse(text) : undefined) as T
}

/** Shares the admin's whole library with the viewer, who keeps it out of their own timeline. */
export async function shareLibraryWithViewerOutsideTimeline(baseUrl: string, adminKey: string): Promise<void> {
  const viewer = await ensureViewer(baseUrl, adminKey)
  const admin = await api<{ id: string }>(baseUrl, 'GET', '/users/me', undefined, adminKey)
  await api(baseUrl, 'POST', '/partners', { sharedWithId: viewer.id }, adminKey)
  await apiWithHeaders(baseUrl, 'PUT', `/partners/${admin.id}`, await viewerBearer(baseUrl), { inTimeline: false })
  log(`shared the library with ${E2E_VIEWER_EMAIL}, not shown in their timeline`)
}

/** Marks photos as favorite for the admin, who owns them. Others must not see them as favorites. */
export async function favoriteAsOwner(assetIds: string[], baseUrl: string, adminKey: string): Promise<void> {
  await api(baseUrl, 'PUT', '/assets', { ids: assetIds, isFavorite: true }, adminKey)
}

/** Shares a person read-only with the viewer, so People lists them for the viewer account. */
export async function sharePersonWithViewer(personId: string, baseUrl: string, adminKey: string): Promise<void> {
  await ensureSharedClusterGroup(baseUrl, adminKey)
  const viewer = await ensureViewer(baseUrl, adminKey)
  await api(baseUrl, 'PUT', '/people/users', { personIds: [personId], sharedWithIds: [viewer.id], role: 'read' }, adminKey)
  log(`shared person ${personId} with ${E2E_VIEWER_EMAIL}`)
}
