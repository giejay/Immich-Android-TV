package nl.giejay.android.tv.immich.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class PhotoSearchScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun selectsSearchModeFromTheQueryFieldMenu() {
        var state by mutableStateOf(PhotoSearchUiState())
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }

        composeRule.onNodeWithTag("photo_search_in").performClick()
        composeRule.onNodeWithTag("photo_search_mode_OCR").performClick()
        composeRule.onNodeWithText("Search in: OCR").assertIsDisplayed()
        assertThat(state.filters.mode).isEqualTo(PhotoSearchMode.OCR)
    }

    @Test
    fun focusingTheQueryDoesNotEnableEditingUntilCenterIsPressed() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(PhotoSearchUiState(), {}, {}, {}, {}, {})
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        val field = composeRule.onNodeWithTag("photo_search_query")
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.assertIsFocused()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)

        field.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(1)

        field.performKeyInput { pressKey(Key.DirectionDown) }
        field.assertIsNotFocused()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun selectsPeopleWithoutOpeningTheNameFieldAndKeepsSelectionAfterDone() {
        val alex = Person("Alex", UUID.fromString("93cb653f-cd39-4e8d-b480-4c5740db443a"))
        val sam = Person("Sam", UUID.fromString("c805b7a4-d261-4cb7-80e9-dd23e4ef1088"))
        var state by mutableStateOf(PhotoSearchUiState(people = listOf(alex, sam)))
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }

        composeRule.onNodeWithText("People").performClick()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNodeWithText("Alex").performClick()
        composeRule.onNodeWithText("Sam").performClick()
        composeRule.onNodeWithText("People (2)").assertIsDisplayed()
        composeRule.onNodeWithText("Alex").performClick()
        composeRule.onNodeWithText("Done").performClick()
        composeRule.onNodeWithText("People (1)").assertIsDisplayed()
        assertThat(state.filters.people).containsExactly(sam.id)
    }

}
