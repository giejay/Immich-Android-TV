import { log } from '@giejay/android-e2e-runner/log'
import { api } from './immich.js'

type MapMarker = { id: string; city: string | null; country: string | null }

/**
 * Gives an uploaded photo a GPS position and waits until Immich has reverse-geocoded it, so
 * `/map/markers` (what the Places sheet reads) names its city. Returns that city as Immich spells it.
 */
export async function locatePhoto(
  assetId: string,
  latitude: number,
  longitude: number,
  baseUrl: string,
  apiKey: string,
  timeoutMs = 60_000,
): Promise<string> {
  await api(baseUrl, 'PUT', `/assets/${assetId}`, { latitude, longitude }, apiKey)
  const deadline = Date.now() + timeoutMs
  while (Date.now() < deadline) {
    const markers = await api<MapMarker[]>(baseUrl, 'GET', '/map/markers', undefined, apiKey)
    const city = markers.find((marker) => marker.id === assetId)?.city
    if (city) {
      log(`photo ${assetId} is located in ${city}`)
      return city
    }
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  throw new Error(`Immich did not reverse-geocode ${assetId} within ${timeoutMs} ms`)
}
