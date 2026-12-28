import { log } from '@giejay/android-e2e-runner/log'
import { api, immichUrl, type SeededAlbum } from './immich.js'
import { syntheticPhoto } from './synthetic_png.js'

// 6x8 is a 0.75 aspect ratio: the app treats it as portrait and merges two of them side by side.
const PORTRAIT_WIDTH = 6
const PORTRAIT_HEIGHT = 8
const METADATA_TIMEOUT_MS = 30_000

interface AssetExif {
  exifInfo?: { exifImageWidth?: number | null; description?: string | null; iso?: number | null } | null
}

/**
 * Seeds an album of portrait photos, one per description, so a slideshow shows them as merged
 * pairs. The description is set only after Immich has extracted the image size: the app needs that
 * size to recognise a portrait, and extraction finishing later must not overwrite the description.
 */
export async function seedPortraitAlbum(
  albumName: string,
  descriptions: string[],
  apiKey: string,
  baseUrl = immichUrl(),
): Promise<SeededAlbum> {
  const now = Date.now()
  const assetIds: string[] = []
  for (const [i, description] of descriptions.entries()) {
    const timestamp = new Date(now - i * 60_000).toISOString()
    const form = new FormData()
    form.append('deviceAssetId', `e2e-portrait-${now}-${i}`)
    form.append('deviceId', 'e2e-device')
    form.append('fileCreatedAt', timestamp)
    form.append('fileModifiedAt', timestamp)
    const bytes = syntheticPhoto(PORTRAIT_WIDTH, PORTRAIT_HEIGHT)
    form.append('assetData', new Blob([bytes], { type: 'image/png' }), `portrait-${i + 1}.png`)
    const { id } = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, apiKey)
    await waitForExif(baseUrl, apiKey, id, (exif) => (exif?.exifImageWidth ?? 0) > 0)
    await api(baseUrl, 'PUT', `/assets/${id}`, { description }, apiKey)
    await waitForExif(baseUrl, apiKey, id, (exif) => exif?.description === description)
    assetIds.push(id)
  }
  const album = await api<{ id: string; albumName: string }>(baseUrl, 'POST', '/albums', { albumName, assetIds }, apiKey)
  log(`seeded portrait album "${albumName}" (${assetIds.length} photos)`)
  return { id: album.id, name: album.albumName, assetIds }
}

export async function waitForExif(
  baseUrl: string,
  apiKey: string,
  assetId: string,
  isReady: (exif: AssetExif['exifInfo']) => boolean,
): Promise<void> {
  const deadline = Date.now() + METADATA_TIMEOUT_MS
  while (Date.now() < deadline) {
    const asset = await api<AssetExif>(baseUrl, 'GET', `/assets/${assetId}`, undefined, apiKey)
    if (isReady(asset.exifInfo)) return
    await new Promise((resolve) => setTimeout(resolve, 500))
  }
  throw new Error(`Immich did not finish the metadata of asset ${assetId} within ${METADATA_TIMEOUT_MS} ms`)
}
