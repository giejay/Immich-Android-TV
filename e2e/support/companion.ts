import { createServer, type Server } from 'node:http'
import { api, deviceServerUrl, immichUrl } from './immich.js'

/**
 * Stub of the companion auth server (Immich-Android-TV-Authentication) for e2e runs.
 *
 * Implements the exact TV-facing contract — `POST /register-device` returns a
 * device code, `GET /config/:code` hands over `{host, apiKey, keyId}` exactly once —
 * but there is no phone browser or IdP here: the harness completes sign-in by
 * calling `POST /complete`, which mints a real key with the canonical scoped
 * permissions on the e2e Immich (via an admin login, standing in for the OAuth
 * session the real companion would hold) and deletes previously minted companion
 * keys, mirroring the real server's lifecycle. The OAuth authorize/callback
 * plumbing itself is covered by the AUTH repo's integration tests.
 *
 * The permission list below is a copy of the frozen canonical list; the source of
 * truth is docs/architecture/oauth-scoped-pat/permission-audit.md in the TV repo
 * (and TV_API_KEY_PERMISSIONS in the AUTH repo). Keep them in sync.
 */
export const CANONICAL_PERMISSIONS: readonly string[] = [
  'album.read',
  'asset.download',
  'asset.read',
  'asset.update',
  'asset.view',
  'folder.read',
  'map.read',
  'memory.read',
  'partner.read',
  'person.read',
  'person.statistics',
]

export interface MintedCompanionKey {
  keyId: string
  name: string
  permissions: string[]
  secret: string
}

const E2E_ADMIN_EMAIL = 'e2e@immich.local'
const E2E_ADMIN_PASSWORD = 'immich-e2e-password-123'

interface DeviceConfig {
  host: string
  apiKey: string
  keyId: string
}

const pending = new Map<string, { deviceModel?: string }>()
const completed = new Map<string, DeviceConfig>()

let server: Server | undefined

export function companionPort(): number {
  return Number(process.env.E2E_COMPANION_PORT ?? 22840)
}

export function companionUrl(): string {
  return process.env.E2E_COMPANION_URL ?? `http://localhost:${companionPort()}`
}

function sanitizeDeviceModel(model: unknown): string {
  const cleaned = String(model ?? '')
    .replace(/[^A-Za-z0-9-]+/g, '-')
    .replace(/-{2,}/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 40)
  return cleaned || 'TV'
}

function tvApiKeyName(code: string, deviceModel?: string): string {
  return `ImmichAndroidTV-${sanitizeDeviceModel(deviceModel)}-${code}`
}

async function readJsonBody(req: import('node:http').IncomingMessage): Promise<Record<string, unknown>> {
  const chunks: Buffer[] = []
  for await (const chunk of req) chunks.push(chunk as Buffer)
  const text = Buffer.concat(chunks).toString('utf8')
  return text ? (JSON.parse(text) as Record<string, unknown>) : {}
}

async function mintScopedKey(code: string, deviceModel?: string): Promise<MintedCompanionKey> {
  const baseUrl = immichUrl()
  const login = await api<{ accessToken: string }>(baseUrl, 'POST', '/auth/login', {
    email: E2E_ADMIN_EMAIL,
    password: E2E_ADMIN_PASSWORD,
  })
  const auth = { Authorization: `Bearer ${login.accessToken}` }
  const name = tvApiKeyName(code, deviceModel)
  // Direct fetch (not api()): the mint authenticates with the session Bearer token.
  const res = await fetch(`${baseUrl}/api/api-keys`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...auth },
    body: JSON.stringify({ name, permissions: [...CANONICAL_PERMISSIONS] }),
  })
  if (!res.ok) throw new Error(`Mint failed: HTTP ${res.status}: ${await res.text()}`)
  const created = (await res.json()) as { secret: string; id?: string; apiKey?: { id: string } }
  const keyId = created.id ?? created.apiKey?.id
  if (!keyId) throw new Error('Mint response carried no key id')

  // Delete previously minted companion keys (same lifecycle as the real server).
  const listRes = await fetch(`${baseUrl}/api/api-keys`, { headers: auth })
  if (listRes.ok) {
    const keys = (await listRes.json()) as Array<{ id: string; name: string }>
    for (const key of keys) {
      if (key.name.startsWith('ImmichAndroidTV') && key.id !== keyId) {
        await fetch(`${baseUrl}/api/api-keys/${key.id}`, { method: 'DELETE', headers: auth }).catch(() => undefined)
      }
    }
  }
  await fetch(`${baseUrl}/api/auth/logout`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...auth },
    body: JSON.stringify({}),
  }).catch(() => undefined)

  return { keyId, name, permissions: [...CANONICAL_PERMISSIONS], secret: created.secret }
}

export async function ensureCompanionStarted(): Promise<string> {
  if (!server) {
    server = createServer(async (req, res) => {
      const sendJson = (status: number, body: unknown) => {
        res.writeHead(status, { 'Content-Type': 'application/json' })
        res.end(JSON.stringify(body))
      }
      try {
        const url = new URL(req.url ?? '/', 'http://companion')
        if (req.method === 'POST' && url.pathname === '/register-device') {
          const body = await readJsonBody(req)
          let code = ''
          do {
            code = String(Math.floor(100000 + Math.random() * 900000))
          } while (pending.has(code) || completed.has(code))
          pending.set(code, {
            deviceModel: typeof body.deviceModel === 'string' ? body.deviceModel : undefined,
          })
          sendJson(200, { code })
        } else if (req.method === 'GET' && url.pathname.startsWith('/config/')) {
          const code = decodeURIComponent(url.pathname.slice('/config/'.length))
          const configuration = completed.get(code)
          if (configuration) {
            completed.delete(code)
            sendJson(200, { status: 'SUCCESS', configuration })
          } else if (pending.has(code)) {
            sendJson(200, { status: 'NO_CONFIG' })
          } else {
            sendJson(200, { status: 'NOT_FOUND' })
          }
        } else if (req.method === 'POST' && url.pathname === '/complete') {
          const body = await readJsonBody(req)
          const code = String(body.code ?? '')
          const entry = pending.get(code)
          if (!entry) {
            sendJson(404, { message: 'unknown device code' })
            return
          }
          const minted = await mintScopedKey(code, entry.deviceModel)
          completed.set(code, { host: deviceServerUrl(), apiKey: minted.secret, keyId: minted.keyId })
          sendJson(200, minted)
        } else {
          sendJson(404, { message: 'not found' })
        }
      } catch (error) {
        sendJson(500, { message: error instanceof Error ? error.message : String(error) })
      }
    })
    await new Promise<void>((resolve) => server!.listen(companionPort(), resolve))
  }
  return companionUrl()
}
