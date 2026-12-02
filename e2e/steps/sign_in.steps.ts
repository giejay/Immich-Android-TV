import { Given, Then, When } from '@cucumber/cucumber'
import { $ } from '@wdio/globals'
import { Key } from '@giejay/android-e2e-runner/keys'
import { byText, dpadSelect, pressKey, waitForVisible } from '@giejay/android-e2e-runner/ui'
import type { ImmichWorld } from '../support/world.js'

Given('the app starts unauthenticated', async () => {
  await waitForVisible(byText('Sign in by API key'))
})

When('I choose to sign in by API key', async () => {
  await dpadSelect(byText('Sign in by API key'))
  await dpadSelect(byText('Continue'))
})

When('I enter the Immich server URL and API key', async function (this: ImmichWorld) {
  await waitForVisible(byText('Server URL (http[s]://…)'))
  await dpadSelect(byText('Server URL (http[s]://…)'))
  const focusedUrl = await $('android=new UiSelector().focused(true)')
  await focusedUrl.setValue(this.serverUrlFromDevice)
  await pressKey(Key.Enter)

  await dpadSelect(byText('API key'))
  const focusedKey = await $('android=new UiSelector().focused(true)')
  await focusedKey.setValue(this.requireApiKey())
  await pressKey(Key.Enter)

  await dpadSelect(byText('Submit'))
})

Then('I land on the home screen', async () => {
  await waitForVisible(byText('Albums'), 30_000)
})
