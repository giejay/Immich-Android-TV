import { Then } from '@cucumber/cucumber'
import { byText, byTextStartingWith, waitForVisible } from '@giejay/android-e2e-runner/ui'

// The header line continues with the date range and place, so only its start is fixed.
Then('the album header shows {string}', async (count: string) => {
  await waitForVisible(byTextStartingWith(count), 15_000)
})

Then('the slideshow shows position {string}', async (position: string) => {
  await waitForVisible(byText(position), 15_000)
})
