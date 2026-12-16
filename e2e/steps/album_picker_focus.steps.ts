import assert from 'node:assert/strict'
import { When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { FOCUSED, byTag, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'

const SETTLE_MS = 400

async function currentFocusedTag(): Promise<string> {
  const focused = await $(FOCUSED)
  if (!(await focused.isExisting())) return ''
  return (await focused.getAttribute('resource-id').catch(() => '')) || ''
}

When('I select a lower album in the picker and continue navigating down', async () => {
  await waitForVisible(byTag('albums_grid'), 20_000)

  // Move focus into the album grid if it starts on the toolbar.
  let tag = await currentFocusedTag()
  for (let i = 0; i < 6 && !tag.startsWith('album_card_'); i += 1) {
    await pressKey(Key.Down)
    await browser.pause(SETTLE_MS)
    tag = await currentFocusedTag()
  }
  assert.ok(tag.startsWith('album_card_'), `Expected focus on an album card, got "${tag}"`)
  const firstRowCard = tag

  // Move down one row so we are not on the first visible item.
  await pressKey(Key.Down)
  await browser.pause(SETTLE_MS)
  const secondRowCard = await currentFocusedTag()
  assert.ok(secondRowCard.startsWith('album_card_'), `Expected focus on a second-row album card, got "${secondRowCard}"`)
  assert.notEqual(secondRowCard, firstRowCard, 'Expected Down to advance to the next row')

  // Toggle selection on the second-row card; focus must stay on the same card instead of dropping.
  await pressKey(Key.Center)
  await browser.pause(SETTLE_MS)
  const afterToggle = await currentFocusedTag()
  assert.equal(afterToggle, secondRowCard, `Expected focus to stay on "${secondRowCard}" after toggling, got "${afterToggle}"`)

  // Pressing Down must advance to the third row, not jump back to the first visible album.
  await pressKey(Key.Down)
  await browser.pause(SETTLE_MS)
  const thirdRowCard = await currentFocusedTag()
  assert.ok(thirdRowCard.startsWith('album_card_'), `Expected focus on a third-row album card, got "${thirdRowCard}"`)
  assert.notEqual(thirdRowCard, firstRowCard, 'Focus jumped back to the first row after selecting an album')
  assert.notEqual(thirdRowCard, secondRowCard, 'Expected Down to move past the toggled card')

  // Select the third-row card too so Settings confirms 2 selected albums.
  await pressKey(Key.Center)
  await browser.pause(SETTLE_MS)
})
