import { readFileSync } from 'node:fs'
import path from 'node:path'
import { log } from '@giejay/android-e2e-runner/log'
import { api, immichUrl, seedAlbumWithPhotos, type SeededAlbum } from './immich.js'

const FIXTURES_DIR = path.resolve(import.meta.dirname, '..', 'fixtures')
const TRANSCODE_TIMEOUT_MS = 90_000

/**
 * Both hold 640x360 frames with a -90 degree display matrix. Immich's default policy transcodes
 * HEVC (baking the rotation into the frames) and serves small H.264 files unchanged.
 */
export const VERTICAL_HEVC = 'portrait-hevc-rotated.mp4'
export const VERTICAL_H264 = 'portrait-h264-rotated.mp4'

/** 640x360 H.264 without rotation, long enough to use the controls before it ends. */
const SHORT_LANDSCAPE = 'landscape-15s.mp4'

/** Seeds an album holding one video and waits until playback serves the expected version of it. */
export async function seedVideoAlbum(
  albumName: string,
  fixture: string,
  expectTranscode: boolean,
  apiKey: string,
  baseUrl = immichUrl(),
): Promise<SeededAlbum> {
  const id = await uploadVideo(fixture, new Date(), expectTranscode, apiKey, baseUrl)
  const album = await api<{ id: string; albumName: string }>(baseUrl, 'POST', '/albums', { albumName, assetIds: [id] }, apiKey)
  log(`seeded video album "${albumName}" (${fixture}, transcoded: ${expectTranscode})`)
  return { id: album.id, name: album.albumName, assetIds: [id] }
}

/** Seeds an album that shows a photo, a video and another photo, in that order. */
export async function seedVideoBetweenPhotos(
  albumName: string,
  apiKey: string,
  baseUrl = immichUrl(),
): Promise<SeededAlbum> {
  const album = await seedAlbumWithPhotos(albumName, 2, baseUrl, apiKey)
  // The two photos are taken a minute apart, so this one falls between them.
  const takenAt = new Date(Date.now() - 30_000)
  const id = await uploadVideo(SHORT_LANDSCAPE, takenAt, false, apiKey, baseUrl)
  await api(baseUrl, 'PUT', `/albums/${album.id}/assets`, { ids: [id] }, apiKey)
  log(`added a video between the photos of "${albumName}"`)
  return { ...album, assetIds: [...album.assetIds, id] }
}

async function uploadVideo(
  fixture: string,
  takenAt: Date,
  expectTranscode: boolean,
  apiKey: string,
  baseUrl: string,
): Promise<string> {
  const original = readFileSync(path.join(FIXTURES_DIR, fixture))
  const timestamp = takenAt.toISOString()
  const form = new FormData()
  form.append('deviceAssetId', `e2e-video-${Date.now()}`)
  form.append('deviceId', 'e2e-device')
  form.append('fileCreatedAt', timestamp)
  form.append('fileModifiedAt', timestamp)
  form.append('assetData', new Blob([original], { type: 'video/mp4' }), fixture)
  const { id } = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, apiKey)
  await waitForVideoProcessing(baseUrl, apiKey, id, original, expectTranscode)
  return id
}

async function waitForVideoProcessing(
  baseUrl: string,
  apiKey: string,
  assetId: string,
  original: Buffer,
  expectTranscode: boolean,
): Promise<void> {
  const headers = { 'x-api-key': apiKey }
  const deadline = Date.now() + TRANSCODE_TIMEOUT_MS
  while (Date.now() < deadline) {
    const thumbnail = await fetch(`${baseUrl}/api/assets/${assetId}/thumbnail?size=preview`, { headers })
    await thumbnail.arrayBuffer()
    const playback = await fetch(`${baseUrl}/api/assets/${assetId}/video/playback`, { headers })
    const served = Buffer.from(await playback.arrayBuffer())
    const isTranscoded = playback.ok && !served.equals(original)
    if (thumbnail.ok && playback.ok && isTranscoded === expectTranscode) return
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  throw new Error(
    `Immich did not serve ${expectTranscode ? 'a transcode of' : 'the original'} video ${assetId} within ${TRANSCODE_TIMEOUT_MS} ms`,
  )
}
