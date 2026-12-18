import { When } from '@cucumber/cucumber'
import { byTag, byText, dpadSelect } from '@giejay/android-e2e-runner/ui'

When('I cycle the album sort chip', async () => {
  await dpadSelect(byTag('albums_sort_chip'))
  await browser.pause(400)
})

When('I select the first album in the picker', async () => {
  await dpadSelect(byText('Album 04'))
  await browser.pause(400)
})
