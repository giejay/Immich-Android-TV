import assert from 'node:assert/strict'
import { Then } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTagMatching, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'

const CLOCK_SELECTOR = byTagMatching('.*:id/overlay_clock')

Then('the clock overlay remains visible when advancing slides', async () => {
  await waitForVisible(CLOCK_SELECTOR, 10_000)

  // Advance forward and back across transitions and verify the live clock stays visible.
  for (const key of [Key.Right, Key.Left]) {
    await pressKey(key)
    const visibleImmediately = await $(CLOCK_SELECTOR).isDisplayed().catch(() => false)
    assert.ok(visibleImmediately, 'Clock overlay disappeared during slide transition')
    await browser.pause(600)
    await waitForVisible(CLOCK_SELECTOR, 5_000)
  }
})
