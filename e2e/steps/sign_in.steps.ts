import assert from 'node:assert/strict'
import { Given, Then, When } from '@cucumber/cucumber'
import { $ } from '@wdio/globals'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { CANONICAL_PERMISSIONS, companionUrl } from '../support/companion.js'
import { api, immichUrl } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

Given('the app starts unauthenticated', async () => {
  await waitForVisible(byText('Sign in by API key'))
})

When('I choose to sign in by API key', async () => {
  await dpadSelect(byText('Sign in by API key'))
  await dpadSelect(byText('Continue'))
})

async function enterServerAndKey(serverUrl: string, apiKey: string): Promise<void> {
  await waitForVisible(byText('Server URL (http[s]://…)'))
  await dpadSelect(byText('Server URL (http[s]://…)'))
  const focusedUrl = await $('android=new UiSelector().focused(true)')
  await focusedUrl.setValue(serverUrl)
  await pressKey(Key.Enter)

  await dpadSelect(byText('API key'))
  const focusedKey = await $('android=new UiSelector().focused(true)')
  await focusedKey.setValue(apiKey)
  await pressKey(Key.Enter)

  await dpadSelect(byText('Submit'))
}

When('I enter the Immich server URL and API key', async function (this: ImmichWorld) {
  await enterServerAndKey(this.serverUrlFromDevice, this.requireApiKey())
})

When(
  'I enter the Immich server URL followed by {string} and the API key',
  async function (this: ImmichWorld, path: string) {
    await enterServerAndKey(`${this.serverUrlFromDevice}${path}`, this.requireApiKey())
  },
)

Then('the sign-in screen reports {string}', async (message: string) => {
  await waitForVisible(byText(message), 15_000)
})

Then('I land on the home screen', async () => {
  await waitForVisible(byText('Albums'), 30_000)
})

// Parentheses are regex groups in Cucumber expressions, hence the escapes.
When('I choose to sign in by phone \\(OAuth\\)', async () => {
  await dpadSelect(byText('Sign in by phone (OAuth)'))
  await dpadSelect(byText('Continue'))
  await waitForVisible(byText('Complete OAuth sign-in in your phone browser'))
})

When('the phone completes OAuth sign-in', async function (this: ImmichWorld) {
  // The QR screen shows the device code ("Or enter the code 123456 on …"); completing
  // sign-in on the phone means handing that code to the stub companion, which mints
  // the scoped key on Immich and serves it to the TV's next config poll.
  const codeLine = await $('android=new UiSelector().textContains("Or enter the code")')
  const text = await codeLine.getText()
  const code = /code (\d{6})/.exec(text)?.[1]
  assert.ok(code, `No device code on the QR screen: ${text}`)
  const res = await fetch(`${companionUrl()}/complete`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ code }),
  })
  const bodyText = await res.text()
  assert.ok(res.ok, `Stub companion /complete failed: HTTP ${res.status}: ${bodyText}`)
  this.companionMint = JSON.parse(bodyText) as ImmichWorld['companionMint']
})

Then('the scoped companion key can read the seeded library', async function (this: ImmichWorld) {
  const mint = this.companionMint
  assert.ok(mint, 'No companion-minted key recorded on the world')
  assert.deepEqual([...mint.permissions].sort(), [...CANONICAL_PERMISSIONS].sort())
  assert.match(mint.name, /^ImmichAndroidTV-.+-\d{6}$/)
  const albums = await api<Array<{ albumName: string }>>(immichUrl(), 'GET', '/albums', undefined, mint.secret)
  const seeded = this.seededAlbums.map((album) => album.name)
  assert.ok(
    albums.some((album) => seeded.includes(album.albumName)),
    `Minted key cannot see seeded albums ${seeded.join(', ')} (saw: ${albums.map((a) => a.albumName).join(', ')})`,
  )
})
