package nl.giejay.android.tv.immich.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class TvFocusModifierTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun shortPressInvokesOnClickOnly() {
        var clicks = 0
        var longClicks = 0
        setTargetContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

        composeRule.onNodeWithTag("target").performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(100L)
            keyUp(Key.DirectionCenter)
        }
        composeRule.waitForIdle()

        assertThat(clicks).isEqualTo(1)
        assertThat(longClicks).isEqualTo(0)
    }

    @Test
    fun holdPastThresholdInvokesOnLongClickWithoutClickingOnRelease() {
        var clicks = 0
        var longClicks = 0
        setTargetContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

        composeRule.onNodeWithTag("target").performKeyInput {
            keyDown(Key.DirectionCenter)
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()
        assertThat(longClicks).isEqualTo(1)

        composeRule.onNodeWithTag("target").performKeyInput {
            keyUp(Key.DirectionCenter)
        }
        composeRule.waitForIdle()

        assertThat(longClicks).isEqualTo(1)
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun orphanKeyUpDoesNotTriggerClick() {
        var clicks = 0
        var longClicks = 0
        setTargetContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

        composeRule.onNodeWithTag("neighbor").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("neighbor").performKeyInput {
            keyDown(Key.DirectionCenter)
        }
        composeRule.onNodeWithTag("target").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("target").performKeyInput {
            keyUp(Key.DirectionCenter)
        }
        composeRule.waitForIdle()

        assertThat(clicks).isEqualTo(0)
        assertThat(longClicks).isEqualTo(0)
    }

    @Test
    fun losingFocusCancelsLongPressTimerAndSuppressesClick() {
        var clicks = 0
        var longClicks = 0
        setTargetContent(onClick = { clicks++ }, onLongClick = { longClicks++ })

        composeRule.onNodeWithTag("target").performKeyInput {
            keyDown(Key.DirectionCenter)
            pressKey(Key.DirectionDown)
        }
        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("neighbor").assertIsFocused()
        assertThat(longClicks).isEqualTo(0)
        assertThat(clicks).isEqualTo(0)
    }

    @Test
    fun disabledTargetCannotFireClicksOrLongClicks() {
        var clicks = 0
        var longClicks = 0
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .testTag("target")
                        .tvSelectable(
                            enabled = false,
                            onLongClick = { longClicks++ },
                            onClick = { clicks++ },
                        ),
                ) {
                    Text("Target")
                }
            }
        }

        composeRule.onNodeWithTag("target").assertIsNotEnabled()
        composeRule.onNodeWithTag("target").performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(600L)
            keyUp(Key.DirectionCenter)
        }
        assertThat(clicks).isEqualTo(0)
        assertThat(longClicks).isEqualTo(0)
    }

    private fun setTargetContent(onClick: () -> Unit, onLongClick: () -> Unit) {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                androidx.compose.foundation.layout.Column {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .testTag("target")
                            .tvSelectable(
                                onLongClick = onLongClick,
                                onClick = onClick,
                            ),
                    ) {
                        Text("Target")
                    }
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .testTag("neighbor")
                            .tvSelectable(onClick = {}),
                    ) {
                        Text("Neighbor")
                    }
                }
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("target").performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("target").assertIsFocused()
    }
}
