import { log } from '@giejay/android-e2e-runner/log'
import { cameraExif, type CameraSettings } from './exif.js'
import { api, immichUrl, type SeededAlbum } from './immich.js'
import { waitForExif } from './portraits.js'
import { syntheticPhoto } from './synthetic_png.js'

// Landscape, so the slideshow never merges the photo with another one.
const WIDTH = 8
const HEIGHT = 6

/** Seeds an album with one photo taken with `settings`, once Immich has read them from the file. */
export async function seedCameraAlbum(
  albumName: string,
  settings: CameraSettings,
  apiKey: string,
  baseUrl = immichUrl(),
): Promise<SeededAlbum> {
  const timestamp = new Date().toISOString()
  const form = new FormData()
  form.append('deviceAssetId', `e2e-camera-${Date.now()}`)
  form.append('deviceId', 'e2e-device')
  form.append('fileCreatedAt', timestamp)
  form.append('fileModifiedAt', timestamp)
  const bytes = syntheticPhoto(WIDTH, HEIGHT, cameraExif(settings))
  form.append('assetData', new Blob([bytes], { type: 'image/png' }), 'camera.png')
  const { id } = await api<{ id: string }>(baseUrl, 'POST', '/assets', form, apiKey)
  await waitForExif(baseUrl, apiKey, id, (exif) => exif?.iso === settings.iso)
  const album = await api<{ id: string; albumName: string }>(
    baseUrl,
    'POST',
    '/albums',
    { albumName, assetIds: [id] },
    apiKey,
  )
  log(`seeded camera album "${albumName}"`)
  return { id: album.id, name: album.albumName, assetIds: [id] }
}
