import assert from 'node:assert/strict'
import { Given, Then, When } from '@cucumber/cucumber'
import { clearAndLaunchApp } from '@giejay/android-e2e-runner/device'
import { byTag, byTagMatching, byText, dpadSelect, waitForGone, waitForVisible } from '@giejay/android-e2e-runner/ui'
import { api, immichUrl } from '../support/immich.js'
import type { ImmichWorld } from '../support/world.js'

const MAX_STARTUP_MS = 10_000

const startTimeByWorld = new WeakMap<ImmichWorld, number>()

Given('the app is signed in with all seeded albums selected for the screensaver', async function (this: ImmichWorld) {
  const albums = await api<Array<{ id: string }>>(immichUrl(), 'GET', '/albums', undefined, this.requireApiKey())
  assert.ok(albums.length >= 60, `Expected at least 60 seeded albums, found ${albums.length}`)
  clearAndLaunchApp({
    extras: {
      e2e_host_name: this.serverUrlFromDevice,
      e2e_api_key: this.requireApiKey(),
      e2e_screensaver_albums: albums.map((a) => a.id).join(','),
    },
  })
  await waitForVisible(byText('Albums'), 30_000)
})

When('I open the Screensaver settings category', async () => {
  await dpadSelect(byTag('nav_item_SETTINGS'))
  await waitForVisible(byTag('settings_hub_screen'))
  await dpadSelect(byTag('settings_category_SCREENSAVER'))
  await waitForVisible(byTag('pref_row_screensaver_albums'))
})

When('I start the screensaver from Settings', async function (this: ImmichWorld) {
  startTimeByWorld.set(this, Date.now())
  await dpadSelect(byTag('pref_row_screensaver_start_now'))
})

Then('the screensaver slider appears quickly', async function (this: ImmichWorld) {
  const startedAt = startTimeByWorld.get(this)
  assert.ok(startedAt !== undefined, 'Expected screensaver start timestamp for this scenario')
  await waitForGone(byTag('settings_hub_screen'), MAX_STARTUP_MS)
  await waitForVisible(byTagMatching('.*:id/pager'), MAX_STARTUP_MS)
  const elapsedMs = Date.now() - startedAt
  console.log(`[screensaver-album-startup] screensaver slider appeared in ${elapsedMs} ms`)
  assert.ok(elapsedMs < MAX_STARTUP_MS, `Screensaver took ${elapsedMs} ms to start (limit ${MAX_STARTUP_MS} ms)`)
})
