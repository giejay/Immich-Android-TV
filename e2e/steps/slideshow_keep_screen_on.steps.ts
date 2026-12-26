import assert from 'node:assert/strict'
import { Then, When } from '@cucumber/cucumber'
import { adb } from '@giejay/android-e2e-runner/adb'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byTagMatching, byText, dpadSelect, pressKey, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'

// A window that keeps the screen on makes Android hold this lock; it blocks the screensaver.
// Newer versions add the display to its name ('WindowManager/displayId:0').
function isScreenKeptOn(): boolean {
  const power = adb(process.env.E2E_UDID || undefined, 'shell', 'dumpsys', 'power')
  return /SCREEN_BRIGHT_WAKE_LOCK\s+'WindowManager/.test(power)
}

async function waitForScreenKeptOn(expected: boolean, message: string): Promise<void> {
  await browser.waitUntil(async () => isScreenKeptOn() === expected, { timeout: 5_000, timeoutMsg: message })
}

When('I start playing the slideshow', async () => {
  await dpadSelect(byTagMatching('.*:id/slider_ctrl_slideshow_forward'))
})

When('the slideshow moves on from {string}', async (position: string) => {
  await waitForVisible(byText(position), 10_000)
  await waitForGone(byText(position), 20_000)
  // The slideshow used to stop keeping the screen on once the next photo had settled.
  await browser.pause(1_500)
})

When('I leave the slideshow', async () => {
  for (let i = 0; i < 3 && !(await $(byTag('album_details_screen')).isExisting()); i += 1) {
    await pressKey(Key.Back)
    await browser.pause(1_000)
  }
  assert.ok(await $(byTag('album_details_screen')).isExisting(), 'Expected to be back on the album')
})

Then('the TV keeps the screen on', async () => {
  await waitForScreenKeptOn(true, 'Expected the slideshow to keep the screen on')
})

Then('the TV may start its screensaver', async () => {
  await waitForScreenKeptOn(false, 'Expected nothing to keep the screen on')
})
