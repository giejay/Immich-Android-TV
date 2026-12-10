package nl.giejay.android.tv.immich.folders

import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.github.takahirom.roborazzi.captureRoboImage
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
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class FoldersScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureState(): FoldersUiState = FoldersUiState(
        breadcrumbs = listOf(
            FoldersBreadcrumb(name = "library", path = "/library"),
            FoldersBreadcrumb(name = "2023", path = "/library/2023"),
        ),
        currentPath = "/library/2023",
        parentName = "library",
        subfolders = listOf(
            FolderRow(
                name = "06 – Colorado",
                fullPath = "/library/2023/06",
                photoCount = 24,
                videoCount = 2,
                hasCounts = true,
                thumbnailUrl = "https://photos.example.com/api/assets/cover-06/thumbnail?size=thumbnail",
            ),
            FolderRow(
                name = "07 – Utah",
                fullPath = "/library/2023/07",
                photoCount = 11,
                videoCount = 0,
                hasCounts = true,
                thumbnailUrl = "https://photos.example.com/api/assets/cover-07/thumbnail?size=thumbnail",
            ),
        ),
        focusedFolderPath = "/library/2023/06",
        previewFolderName = "06 – Colorado",
        previewAssets = listOf(
            FolderPreviewAsset(id = "p1", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_1.jpg"),
            FolderPreviewAsset(id = "p2", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_2.jpg"),
            FolderPreviewAsset(id = "v1", thumbnailUrl = null, isVideo = true, contentDescription = "clip.mp4"),
            FolderPreviewAsset(id = "p3", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_3.jpg"),
            FolderPreviewAsset(id = "p4", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_4.jpg"),
            FolderPreviewAsset(id = "p5", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_5.jpg"),
            FolderPreviewAsset(id = "p6", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_6.jpg"),
            FolderPreviewAsset(id = "p7", thumbnailUrl = null, isVideo = false, contentDescription = "IMG_7.jpg"),
        ),
        canPlay = true,
        isLoadingTree = false,
    )

    private fun rootState(): FoldersUiState = fixtureState().copy(
        breadcrumbs = emptyList(),
        currentPath = "",
        parentName = "",
        subfolders = listOf(FolderRow(name = "library", fullPath = "/library")),
        focusedFolderPath = null,
        previewFolderName = "",
        previewAssets = emptyList(),
        canPlay = false,
    )

    @Test
    fun browseFoldersShowsBreadcrumbsSubfoldersAndPreviewAndMatchesBaseline() {
        val actions = mutableListOf<FoldersAction>()
        val opened = mutableListOf<String>()
        var playCount = 0

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.FOLDERS.name, R.string.folders),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.FOLDERS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    FoldersScreen(
                        state = fixtureState(),
                        onAction = { actions.add(it) },
                        onOpenAsset = { opened.add(it) },
                        onPlayFolder = { playCount += 1 },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("folders_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_crumb_/library").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_crumb_/library/2023").assertIsDisplayed()
        composeRule.onNodeWithText("06 – Colorado").assertIsDisplayed()
        composeRule.onNodeWithText("24 photos · 2 videos").assertIsDisplayed()
        composeRule.onNodeWithText("11 photos").assertIsDisplayed()
        composeRule.onNodeWithText("Preview · 06 – Colorado".uppercase()).assertIsDisplayed()

        composeRule.onNodeWithTag("folder_row_/library/2023/07").performClick()
        composeRule.onNodeWithTag("folder_crumb_/library").performClick()
        composeRule.onNodeWithTag("folders_include_subfolders").performClick()
        composeRule.onNodeWithTag("folders_play").performClick()
        composeRule.onNodeWithTag("folder_preview_tile_p2").performClick()

        assertThat(actions).containsExactly(
            FoldersAction.OpenFolder("/library/2023/07"),
            FoldersAction.NavigateTo("/library"),
            FoldersAction.ToggleIncludeSubfolders,
        ).inOrder()
        assertThat(opened).containsExactly("p2")
        assertThat(playCount).isEqualTo(1)

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_folders.png"))
    }

    @Test
    fun dpadEntryFromTheRailLandsOnTheFirstSubfolderRow() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.FOLDERS.name, R.string.folders),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.FOLDERS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    FoldersScreen(fixtureState(), onAction = {}, onOpenAsset = {}, onPlayFolder = {})
                }
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("nav_item_${HomeSection.FOLDERS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("folder_row_/library/2023/06").assertIsFocused()
    }

    @Test
    fun aFocusRequestRestoresTheRowTheUserSteppedOutOf() {
        var state by mutableStateOf(fixtureState())
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                FoldersScreen(
                    state = state,
                    onAction = { action ->
                        if (action == FoldersAction.ConsumeFocusRequest) {
                            state = state.copy(focusRequest = null)
                        }
                    },
                    onOpenAsset = {},
                    onPlayFolder = {},
                )
            }
        }

        // D-pad focus only moves once the input mode is Keyboard, as it is on a TV remote.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        // Stepping up changes the request on an already composed screen, as it does in the app.
        composeRule.runOnIdle {
            state = state.copy(focusRequest = FolderFocusRequest(FolderFocusTarget.Row("/library/2023/07")))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("folder_row_/library/2023/07").assertIsFocused()
        composeRule.runOnIdle { assertThat(state.focusRequest).isNull() }
    }

    @Test
    fun backStepsUpInsideTheTreeAndOnlyThenFallsThroughToTheShell() {
        val actions = mutableListOf<FoldersAction>()
        val selected = mutableListOf<String>()
        var state by mutableStateOf(fixtureState())
        lateinit var backDispatcherOwner: OnBackPressedDispatcherOwner
        lateinit var inputModeManager: InputModeManager

        composeRule.setContent {
            backDispatcherOwner = checkNotNull(LocalOnBackPressedDispatcherOwner.current)
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.FOLDERS.name, R.string.folders),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.FOLDERS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = { selected.add(it) },
                ) {
                    FoldersScreen(state, onAction = { actions.add(it) }, onOpenAsset = {}, onPlayFolder = {})
                }
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.waitForIdle()
        // Keyboard mode lands focus on the first row, which reports FocusFolder; only the Back
        // presses below are under test.
        actions.clear()
        composeRule.runOnIdle { backDispatcherOwner.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertThat(actions).containsExactly(FoldersAction.StepUp)

        // At the root the screen no longer handles Back; with focus on the rail the shell takes it
        // and leaves for the overview.
        composeRule.runOnIdle { state = rootState() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.FOLDERS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.runOnIdle { backDispatcherOwner.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        assertThat(actions).containsExactly(FoldersAction.StepUp)
        assertThat(selected).containsExactly(HOME_OVERVIEW_ID)
        composeRule.onNodeWithTag("nav_item_$HOME_OVERVIEW_ID").assertIsFocused()
    }

    @Test
    fun aFolderWithoutSubfoldersSaysSoInsteadOfShowingAnEmptyList() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                FoldersScreen(
                    state = fixtureState().copy(subfolders = emptyList()),
                    onAction = {},
                    onOpenAsset = {},
                    onPlayFolder = {},
                )
            }
        }

        composeRule.onNodeWithText("No subfolders").assertIsDisplayed()
        composeRule.onNodeWithTag("folder_up").assertIsDisplayed()
    }

    @Test
    fun anEmptyFolderRowSaysEmptyAndARowWithoutCountsShowsNoSubtitle() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                FoldersScreen(
                    state = fixtureState().copy(
                        focusedFolderPath = null,
                        subfolders = listOf(
                            FolderRow(name = "raw", fullPath = "/library/2023/raw", hasCounts = true),
                            FolderRow(name = "loading", fullPath = "/library/2023/loading"),
                        ),
                    ),
                    onAction = {},
                    onOpenAsset = {},
                    onPlayFolder = {},
                )
            }
        }

        composeRule.onNodeWithText("Empty · 0 photos").assertIsDisplayed()
        // Until the folder's assets have been counted the row stays name-only.
        composeRule.onNodeWithText("0 photos").assertDoesNotExist()
    }
}
