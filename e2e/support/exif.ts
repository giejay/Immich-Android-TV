export interface CameraSettings {
  lens: string
  focalLength: number
  fNumber: number
  /** The shutter speed is 1/`shutterFraction` second. */
  shutterFraction: number
  iso: number
}

const TIFF_HEADER = Buffer.from([0x4d, 0x4d, 0x00, 0x2a, 0x00, 0x00, 0x00, 0x08]) // big-endian, first IFD at 8
const ENTRY_SIZE = 12
const INLINE_VALUE_SIZE = 4

const ASCII = 2
const SHORT = 3
const LONG = 4
const RATIONAL = 5

interface Entry {
  tag: number
  type: number
  count: number
  value: Buffer
}

const ascii = (tag: number, text: string): Entry => {
  const value = Buffer.from(`${text}\0`, 'ascii')
  return { tag, type: ASCII, count: value.length, value }
}

const short = (tag: number, n: number): Entry => {
  const value = Buffer.alloc(2)
  value.writeUInt16BE(n)
  return { tag, type: SHORT, count: 1, value }
}

const long = (tag: number, n: number): Entry => {
  const value = Buffer.alloc(4)
  value.writeUInt32BE(n)
  return { tag, type: LONG, count: 1, value }
}

const rational = (tag: number, numerator: number, denominator: number): Entry => {
  const value = Buffer.alloc(8)
  value.writeUInt32BE(numerator, 0)
  value.writeUInt32BE(denominator, 4)
  return { tag, type: RATIONAL, count: 1, value }
}

/** One TIFF directory at `offset`, followed by the values that do not fit in their entry. */
function directory(entries: Entry[], offset: number): Buffer {
  const table = Buffer.alloc(2 + entries.length * ENTRY_SIZE + 4)
  table.writeUInt16BE(entries.length, 0)
  const values: Buffer[] = []
  let valueOffset = offset + table.length
  entries.forEach(({ tag, type, count, value }, i) => {
    const at = 2 + i * ENTRY_SIZE
    table.writeUInt16BE(tag, at)
    table.writeUInt16BE(type, at + 2)
    table.writeUInt32BE(count, at + 4)
    if (value.length <= INLINE_VALUE_SIZE) {
      value.copy(table, at + 8)
    } else {
      table.writeUInt32BE(valueOffset, at + 8)
      const padded = Buffer.concat([value, Buffer.alloc(value.length % 2)])
      values.push(padded)
      valueOffset += padded.length
    }
  })
  return Buffer.concat([table, ...values])
}

/** EXIF block for a fixture, so Immich extracts camera settings from it as from a real photo. */
export function cameraExif(settings: CameraSettings): Buffer {
  const exifOffset = TIFF_HEADER.length + directory([long(0x8769, 0)], TIFF_HEADER.length).length
  // Tags must be in ascending order.
  const exif = directory(
    [
      rational(0x829a, 1, settings.shutterFraction),
      rational(0x829d, Math.round(settings.fNumber * 10), 10),
      short(0x8827, settings.iso),
      rational(0x920a, settings.focalLength, 1),
      ascii(0xa434, settings.lens),
    ],
    exifOffset,
  )
  return Buffer.concat([TIFF_HEADER, directory([long(0x8769, exifOffset)], TIFF_HEADER.length), exif])
}
