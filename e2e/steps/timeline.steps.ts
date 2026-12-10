import { When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'

When('I open the Timeline section from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_TIMELINE'))
  await waitForVisible(byTag('timeline_screen'), 20_000)
})

When('I open the first timeline mosaic photo', async () => {
  await waitForVisible(byTag('timeline_mosaic_list'), 20_000)
  // Right moves from rail to timeline content; Down moves off Memories (when present) or onto the mosaic.
  await pressKey(Key.Right)
  await browser.pause(350)
  const memRow = await $(byTag('timeline_memories_row')).isExisting().catch(() => false)
  if (memRow) {
    await pressKey(Key.Down)
    await browser.pause(350)
  }
  await pressKey(Key.Center)
  await browser.pause(600)
})

When('I move right into the timeline scrubber', async () => {
  await waitForVisible(byTag('timeline_scrubber'), 20_000)
  await dpadSelect(byTag('timeline_scrubber'))
})
