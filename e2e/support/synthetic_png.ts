import { deflateSync } from 'node:zlib'

// Immich de-duplicates uploads by checksum, so seeding the same bytes repeatedly leaves a single
// asset behind. Every fixture therefore gets its own tiny PNG with a distinct solid colour.

const PNG_SIGNATURE = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])
const COLOUR_TYPE_RGB = 2
const BIT_DEPTH = 8
const SIZE = 8

const CRC_TABLE = (() => {
  const table = new Uint32Array(256)
  for (let n = 0; n < 256; n += 1) {
    let value = n
    for (let bit = 0; bit < 8; bit += 1) {
      value = (value & 1) !== 0 ? 0xedb88320 ^ (value >>> 1) : value >>> 1
    }
    table[n] = value >>> 0
  }
  return table
})()

function crc32(bytes: Buffer): number {
  let value = 0xffffffff
  for (const byte of bytes) {
    value = CRC_TABLE[(value ^ byte) & 0xff] ^ (value >>> 8)
  }
  return (value ^ 0xffffffff) >>> 0
}

function chunk(type: string, data: Buffer): Buffer {
  const length = Buffer.alloc(4)
  length.writeUInt32BE(data.length)
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data])
  const crc = Buffer.alloc(4)
  crc.writeUInt32BE(crc32(body))
  return Buffer.concat([length, body, crc])
}

let nextSeed = 0

/**
 * A fixture unique across the whole run. Immich de-duplicates uploads by checksum, so seeding the
 * same bytes twice leaves a single asset behind; every call therefore gets its own solid colour.
 */
export function syntheticPhoto(width = SIZE, height = SIZE, exif?: Buffer): ArrayBuffer {
  nextSeed += 1
  return toArrayBuffer(syntheticPhotoBuffer(nextSeed, width, height, exif))
}

/**
 * The same fixture for a fixed seed, for files written to disk (the external demo library) where
 * the caller needs a stable, repeatable colour per file. `exif` is a TIFF block, see `exif.ts`.
 */
export function syntheticPhotoBuffer(seed: number, width = SIZE, height = SIZE, exif?: Buffer): Buffer {
  const header = Buffer.alloc(13)
  header.writeUInt32BE(width, 0)
  header.writeUInt32BE(height, 4)
  header[8] = BIT_DEPTH
  header[9] = COLOUR_TYPE_RGB

  const rowLength = 1 + width * 3 // one filter byte plus RGB triples
  const pixels = Buffer.alloc(rowLength * height)
  for (let y = 0; y < height; y += 1) {
    const rowStart = y * rowLength + 1
    for (let x = 0; x < width; x += 1) {
      const offset = rowStart + x * 3
      pixels[offset] = (seed * 47) % 256
      pixels[offset + 1] = (seed * 89) % 256
      pixels[offset + 2] = (seed * 131) % 256
    }
  }

  return Buffer.concat([
    PNG_SIGNATURE,
    chunk('IHDR', header),
    ...(exif ? [chunk('eXIf', exif)] : []),
    chunk('IDAT', deflateSync(pixels)),
    chunk('IEND', Buffer.alloc(0)),
  ])
}

function toArrayBuffer(png: Buffer): ArrayBuffer {
  // Hand out a plain ArrayBuffer: Buffer views into a shared pool, which is not a valid BlobPart.
  return png.buffer.slice(png.byteOffset, png.byteOffset + png.byteLength) as ArrayBuffer
}
