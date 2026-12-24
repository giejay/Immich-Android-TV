import { Then } from '@cucumber/cucumber'
import { byTextMatching, firstMatch, waitForVisible } from '@giejay/android-e2e-runner/ui'

// Two portraits share a slide and each shows its own time, hence firstMatch below.
// The time depends on the emulator's zone, so these check the form; unit tests check the value.
// Character classes instead of \d or groups: Appium does not match those inside a UiSelector.
const DATE_WITH_TIME = '[A-Za-z]+, [0-9]+[a-z]+ [A-Za-z]+ [0-9]{4}, [0-9]+:[0-9]{2}'
const TIME_ONLY = '[0-9]+:[0-9]{2}:[0-9]{2}'

Then('the photo overlay shows the date with the time taken', async () => {
  await waitForVisible(firstMatch(byTextMatching(DATE_WITH_TIME)), 15_000)
})

Then('the photo overlay shows the time taken on its own', async () => {
  await waitForVisible(firstMatch(byTextMatching(TIME_ONLY)), 15_000)
})
