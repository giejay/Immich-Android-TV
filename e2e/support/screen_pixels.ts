import { execFileSync } from 'node:child_process'
import { adbExecutable } from '@giejay/android-e2e-runner/adb'

export interface Rgb {
  r: number
  g: number
  b: number
}

export interface ScreenPixels {
  /** Colour at a position given as a fraction (0..1) of the screen's width and height. */
  at(x: number, y: number): Rgb
}

const BYTES_PER_PIXEL = 4
const MAX_SCREENCAP_BYTES = 64 * 1024 * 1024

/** Reads the composed screen as raw RGBA, video layers included, so no image decoder is needed. */
export function captureScreenPixels(): ScreenPixels {
  const udid = process.env.E2E_UDID
  const raw = execFileSync(
    adbExecutable(),
    [...(udid ? ['-s', udid] : []), 'exec-out', 'screencap'],
    { maxBuffer: MAX_SCREENCAP_BYTES, timeout: 30_000 },
  )
  const width = raw.readUInt32LE(0)
  const height = raw.readUInt32LE(4)
  // The header grew from 12 to 16 bytes in Android 9, so derive it from the pixel data's size.
  const headerSize = raw.length - width * height * BYTES_PER_PIXEL
  return {
    at(x, y) {
      const column = Math.floor(x * (width - 1))
      const row = Math.floor(y * (height - 1))
      const offset = headerSize + (row * width + column) * BYTES_PER_PIXEL
      return { r: raw[offset], g: raw[offset + 1], b: raw[offset + 2] }
    },
  }
}
