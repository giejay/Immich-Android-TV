import { existsSync, mkdirSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { syntheticPhotoBuffer } from './synthetic_png.js'

/**
 * Host folder mounted read-only into the Immich container as `/demo-library`. The e2e stack scans
 * it as an external library so the Folders screen shows real, named, non-empty folders instead of
 * Immich's internal `upload/<user>/xx/yy` tree.
 */
export const demoLibraryRoot = join(dirname(fileURLToPath(import.meta.url)), '..', 'demo-library')

/** Path inside the Immich container, matching the compose volume mount. */
export const demoLibraryImportPath = '/demo-library'

/** Folder → number of photos written into it. Names mirror the Bento design's folder cards. */
export const demoLibraryTree: Record<string, number> = {
  '2025/Longs Peak': 6,
  '2025/Estes Park': 4,
  '2025/Boulder street art': 3,
  '2025/Portraits': 3,
  '2024/Alps Trip': 5,
}

/**
 * Writes a deterministic PNG per photo. Runs before `stack:up`, because the container mounts the
 * folder read-only and cannot create it itself. Existing files are kept so re-running is cheap.
 */
export function generateDemoLibrary(): number {
  let seed = 5000
  let written = 0
  for (const [folder, count] of Object.entries(demoLibraryTree)) {
    const directory = join(demoLibraryRoot, folder)
    mkdirSync(directory, { recursive: true })
    for (let index = 1; index <= count; index += 1) {
      seed += 1
      const file = join(directory, `demo-${index}.png`)
      if (existsSync(file)) continue
      writeFileSync(file, syntheticPhotoBuffer(seed))
      written += 1
    }
  }
  return written
}
