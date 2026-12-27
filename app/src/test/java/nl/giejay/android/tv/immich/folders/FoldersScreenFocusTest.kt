package nl.giejay.android.tv.immich.folders

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PARENT = "/library/2023"

/** Where D-pad focus goes on the folder browser: from the nav rail, the preview and the slider (#385). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class FoldersScreenFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(
        FoldersUiState(
            breadcrumbs = listOf(FoldersBreadcrumb("library", "/library"), FoldersBreadcrumb("2023", PARENT)),
            currentPath = PARENT,
            parentName = "library",
            subfolders = List(6) { FolderRow(name = "f$it", fullPath = "$PARENT/f$it") },
            focusedFolderPath = "$PARENT/f1",
            previewFolderName = "f1",
            previewAssets = previewAssets(120),
            canPlay = true,
            isLoadingTree = false,
        ),
    )

    private fun previewAssets(count: Int) = List(count) {
        FolderPreviewAsset("a$it", thumbnailUrl = null, isVideo = false, contentDescription = "a$it.jpg")
    }

    /** Shows the screen in the shell with focus on the nav rail, as it is after another screen closes. */
    private fun showWithFocusOnTheRail() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.FOLDERS.name, R.string.folders),
                    ),
                    selectedId = HomeSection.FOLDERS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    FoldersScreen(state = state, onAction = ::onAction, onOpenAsset = {}, onPlayFolder = {})
                }
            }
        }
        val previewed = state.focusedFolderPath
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        focus("nav_item_${HomeSection.FOLDERS.name}")
        // Keyboard mode gives the first row focus on its own; undo the preview switch that causes.
        composeRule.runOnIdle { state = state.copy(focusedFolderPath = previewed) }
        composeRule.waitForIdle()
    }

    private fun onAction(action: FoldersAction) {
        when (action) {
            is FoldersAction.FocusFolder -> state = state.copy(focusedFolderPath = action.fullPath)
            FoldersAction.ConsumeFocusRequest -> state = state.copy(focusRequest = null)
            else -> Unit
        }
    }

    private fun focus(tag: String) {
        composeRule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    private fun assertFocusedAndPreviewed(tag: String, previewedPath: String?) {
        composeRule.onNodeWithTag(tag).assertIsFocused()
        composeRule.runOnIdle { assertThat(state.focusedFolderPath).isEqualTo(previewedPath) }
    }

    @Test
    fun leftFromThePreviewReturnsToThePreviewedFolder() {
        showWithFocusOnTheRail()
        // Third grid row: level with a lower folder row than the previewed one.
        focus("folder_preview_tile_a10")

        press(Key.DirectionLeft)

        assertFocusedAndPreviewed("folder_row_$PARENT/f1", "$PARENT/f1")
    }

    @Test
    fun leftFromThePreviewOfTheOpenFolderReturnsToTheUpRow() {
        state = state.copy(focusedFolderPath = null)
        showWithFocusOnTheRail()
        focus("folder_preview_tile_a10")

        press(Key.DirectionLeft)

        assertFocusedAndPreviewed("folder_up", null)
    }

    @Test
    fun rightFromTheRailReturnsToThePreviewedFolder() {
        state = state.copy(focusedFolderPath = "$PARENT/f3")
        showWithFocusOnTheRail()

        press(Key.DirectionRight)

        assertFocusedAndPreviewed("folder_row_$PARENT/f3", "$PARENT/f3")
    }

    @Test
    fun returningFromTheSliderFocusesTheLastShownAsset() {
        showWithFocusOnTheRail()

        requestFocus(FolderFocusTarget.Asset("a7"))

        assertFocusedAndPreviewed("folder_preview_tile_a7", "$PARENT/f1")
    }

    @Test
    fun returningFromTheSliderScrollsToAnAssetFurtherDown() {
        showWithFocusOnTheRail()

        requestFocus(FolderFocusTarget.Asset("a97"))

        assertFocusedAndPreviewed("folder_preview_tile_a97", "$PARENT/f1")
    }

    @Test
    fun leftAfterReturningFromTheSliderStillGoesToThePreviewedFolder() {
        showWithFocusOnTheRail()
        requestFocus(FolderFocusTarget.Asset("a10"))

        press(Key.DirectionLeft)

        assertFocusedAndPreviewed("folder_row_$PARENT/f1", "$PARENT/f1")
    }

    private fun requestFocus(target: FolderFocusTarget) {
        composeRule.runOnIdle { state = state.copy(focusRequest = FolderFocusRequest(target)) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertThat(state.focusRequest).isNull() }
    }
}
