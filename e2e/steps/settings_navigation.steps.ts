import assert from 'node:assert/strict'
import { Then, When } from '@cucumber/cucumber'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byTag, byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'

const KEYS: Record<string, number> = {
  up: Key.Up,
  down: Key.Down,
  left: Key.Left,
  right: Key.Right,
  center: Key.Center,
  back: Key.Back,
}

// Compose moves focus a frame or two after the key event; give it time before asserting.
const SETTLE_MS = 400
const FOCUS_TIMEOUT_MS = 3_000

async function press(name: string, times: number): Promise<void> {
  const code = KEYS[name]
  assert.ok(code !== undefined, `Unknown key "${name}"; use one of ${Object.keys(KEYS).join(', ')}`)
  for (let i = 0; i < times; i += 1) {
    await pressKey(code)
    await browser.pause(SETTLE_MS)
  }
}

async function focusedTag(): Promise<string> {
  const focused = await $('android=new UiSelector().focused(true)')
  if (!(await focused.isExisting())) return '<none>'
  return (await focused.getAttribute('resource-id').catch(() => '')) || '<untagged>'
}

When('I open Settings from the navigation rail', async () => {
  await dpadSelect(byTag('nav_item_SETTINGS'))
  await waitForVisible(byTag('settings_hub_screen'))
})

When('I toggle {string}', async (tag: string) => {
  await dpadSelect(byTag(tag))
  await browser.pause(SETTLE_MS)
})

// A real touch, which also switches the device to touch mode: nothing is focused there before a click.
When('I tap {string}', async (tag: string) => {
  await waitForVisible(byTag(tag))
  await $(byTag(tag)).click()
})

When('I press the {string} key', async (name: string) => {
  await press(name, 1)
})

When('I press the {string} key {int} times', async (name: string, times: number) => {
  await press(name, times)
})

Then('{string} has focus', async (tag: string) => {
  const element = await $(byTag(tag))
  await element
    .waitUntil(async () => (await element.getAttribute('focused')) === 'true', { timeout: FOCUS_TIMEOUT_MS })
    .catch(async () => {
      assert.fail(`Expected "${tag}" to have focus, but focus was on ${await focusedTag()}`)
    })
})

Then('{string} shows {string}', async (tag: string, text: string) => {
  const match = await $(byTag(tag)).$(`android=new UiSelector().text("${text}")`)
  assert.ok(await match.isExisting(), `Expected "${tag}" to show "${text}"`)
})

When('I wait for {string} to be visible', async (text: string) => {
  await waitForVisible(byText(text), 20_000)
})

Then('{string} is visible', async (tag: string) => {
  await waitForVisible(byTag(tag), 10_000)
})
