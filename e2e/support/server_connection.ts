import { adb } from '@giejay/android-e2e-runner/adb'
import { deviceServerUrl, immichUrl } from './immich.js'

const udid = (): string | undefined => process.env.E2E_UDID || undefined

/**
 * The runner sets up `adb reverse` once per run, but an adb reconnect (for example after the
 * UiAutomator2 server crashes on a CI emulator) drops it, and every later scenario then fails with
 * "Failed to connect to localhost:2283". Restoring it before each scenario keeps one hiccup from
 * failing the whole run.
 */
export function connectDeviceToServer(): void {
  const device = new URL(deviceServerUrl())
  if (device.hostname !== 'localhost') return
  adb(udid(), 'reverse', `tcp:${device.port}`, `tcp:${new URL(immichUrl()).port}`)
}

/** Makes the server unreachable for this device only; the next scenario connects it again. */
export function disconnectDeviceFromServer(): void {
  const device = new URL(deviceServerUrl())
  if (device.hostname !== 'localhost') throw new Error(`Cannot cut the connection to ${device.hostname}`)
  adb(udid(), 'reverse', '--remove', `tcp:${device.port}`)
}
