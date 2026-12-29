import assert from 'node:assert/strict'
import { When } from '@cucumber/cucumber'
import { adb } from '@giejay/android-e2e-runner/adb'

// Android restarts the activity after a size change; wait until it is drawn again.
const RESTART_MS = 2_500

const wmSize = (...args: string[]): string => adb(process.env.E2E_UDID || undefined, 'shell', 'wm', 'size', ...args)

// A TV has no rotation sensor. Swapping its width and height restarts the app like a rotation does.
When('the screen rotates to portrait and back', async () => {
  const sizes = wmSize()
  const override = /Override size: (\d+)x(\d+)/.exec(sizes)
  const size = override ?? /Physical size: (\d+)x(\d+)/.exec(sizes)
  assert.ok(size, `Could not read the screen size from "${sizes}"`)
  try {
    wmSize(`${size[2]}x${size[1]}`)
    await browser.pause(RESTART_MS)
  } finally {
    wmSize(override ? `${size[1]}x${size[2]}` : 'reset')
  }
  await browser.pause(RESTART_MS)
})
