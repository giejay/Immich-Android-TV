import { Given, Then } from '@cucumber/cucumber'
import { adb } from '@giejay/android-e2e-runner/adb'
import { eventually } from '@giejay/android-e2e-runner/ui'
import { captureScreenPixels, type Rgb } from '../support/screen_pixels.js'
import { seedVideoAlbum, VERTICAL_H264, VERTICAL_HEVC } from '../support/videos.js'
import type { ImmichWorld } from '../support/world.js'

const MIN_CHANNEL_GAP = 80
const isBlue = ({ r, b }: Rgb): boolean => b - r > MIN_CHANNEL_GAP
const isOrange = ({ r, b }: Rgb): boolean => r - b > MIN_CHANNEL_GAP

Given(
  'the Immich server has an album {string} with a vertical video it transcodes',
  { timeout: 120_000 },
  async function (this: ImmichWorld, albumName: string) {
    this.seededAlbums.push(await seedVideoAlbum(albumName, VERTICAL_HEVC, true, this.requireApiKey()))
  },
)

Given(
  'the Immich server has an album {string} with a vertical video it serves unchanged',
  { timeout: 120_000 },
  async function (this: ImmichWorld, albumName: string) {
    this.seededAlbums.push(await seedVideoAlbum(albumName, VERTICAL_H264, false, this.requireApiKey()))
  },
)

Then(/^the vertical video plays upright with (blue above orange|orange above blue)$/, async (colours: string) => {
  const [isTopColour, isBottomColour] = colours === 'blue above orange' ? [isBlue, isOrange] : [isOrange, isBlue]
  let seen = ''
  try {
    await eventually(
      `${colours} in the middle of the screen`,
      async () => {
        const screen = captureScreenPixels()
        // Two points per half, left and right of the centre, so a sideways picture cannot pass.
        const top = [screen.at(0.45, 0.35), screen.at(0.55, 0.35)]
        const bottom = [screen.at(0.45, 0.65), screen.at(0.55, 0.65)]
        seen = JSON.stringify({ top, bottom })
        return top.every(isTopColour) && bottom.every(isBottomColour)
      },
      20_000,
    )
  } catch (error) {
    throw new Error(`Vertical video has the wrong colours or rotation, last seen ${seen}`, { cause: error })
  }
})

Then(/^the video is drawn on a (SurfaceView|TextureView)$/, async (expected: string) => {
  // A SurfaceView has its own layer in the compositor; a TextureView is drawn into the app's window.
  const layers = adb(process.env.E2E_UDID || undefined, 'shell', 'dumpsys', 'SurfaceFlinger', '--list')
  const actual = /SurfaceView\[nl\.giejay/.test(layers) ? 'SurfaceView' : 'TextureView'
  if (actual !== expected) throw new Error(`Expected the video on a ${expected}, but it is on a ${actual}`)
})
