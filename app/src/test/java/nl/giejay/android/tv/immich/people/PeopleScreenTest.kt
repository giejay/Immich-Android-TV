package nl.giejay.android.tv.immich.people

import androidx.compose.runtime.Composable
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
import nl.giejay.android.tv.immich.album.SelectionType
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.NavDestination
import nl.giejay.android.tv.immich.ui.theme.PersonModel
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
class PeopleScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun person(
        id: String,
        name: String,
        selected: Boolean = false,
        isHidden: Boolean = false,
        photoCount: Int? = null,
    ) = PersonGridItem(
        person = PersonModel(id = id, name = name, selected = selected, photoCount = photoCount),
        isHidden = isHidden,
    )

    private fun fixtureState(selectionType: SelectionType? = null): PeopleUiState = PeopleUiState(
        items = listOf(
            person("p1", "Zoe", selected = selectionType != null, photoCount = 1204),
            person("p2", "Alice"),
            person("p3", "Marcus"),
            person("p4", "Nora"),
        ),
        totalCount = 4,
        unnamedCount = 2,
        hiddenCount = 1,
        sortOrder = PeopleSortOrder.MOST_PHOTOS,
        showHidden = false,
        selectionType = selectionType,
        selectedCount = if (selectionType != null) 1 else 0,
        isLoading = false,
    )

    @Composable
    private fun PeopleScaffold(state: PeopleUiState, onOpenPerson: (String, String) -> Unit) {
        ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
            AppScaffold(
                destinations = listOf(
                    NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                    NavDestination(HomeSection.PEOPLE.name, R.string.people),
                    NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                ),
                selectedId = HomeSection.PEOPLE.name,
                navPosition = NavPosition.LEFT,
                onSelect = {},
            ) {
                PeopleScreen(
                    state = state,
                    onAction = { },
                    onOpenPerson = onOpenPerson,
                )
            }
        }
    }

    @Test
    fun browsePeopleRendersGridDispatchesActionsAndMatchesBaseline() {
        val actions = mutableListOf<PeopleAction>()
        val opened = mutableListOf<Pair<String, String>>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.PEOPLE.name, R.string.people),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.PEOPLE.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    PeopleScreen(
                        state = fixtureState(),
                        onAction = { actions.add(it) },
                        onOpenPerson = { id, name -> opened.add(id to name) },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("people_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Zoe").assertIsDisplayed()
        composeRule.onNodeWithText("Alice").assertIsDisplayed()
        composeRule.onNodeWithText("1,204 photos").assertIsDisplayed()
        composeRule.onNodeWithTag("people_unnamed_tile").assertIsDisplayed()
        composeRule.onNodeWithText("Unnamed").assertIsDisplayed()
        composeRule.onNodeWithText("2 faces · name them in Immich").assertIsDisplayed()

        composeRule.onNodeWithTag("people_sort_NAME_ASC").performClick()
        composeRule.onNodeWithTag("people_show_hidden").performClick()
        composeRule.onNodeWithTag("person_avatar_p1").performClick()

        assertThat(actions).containsExactly(
            PeopleAction.SelectSort(PeopleSortOrder.NAME_ASC),
            PeopleAction.ToggleShowHidden,
        ).inOrder()
        assertThat(opened).containsExactly("p1" to "Zoe")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_people.png"))
    }

    @Test
    fun dpadUpFromTheGridReachesTheSortPillsWhenTheRowIsNotFull() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            PeopleScaffold(fixtureState()) { _, _ -> }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("person_avatar_p1")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionUp) }
        composeRule.waitForIdle()

        // Four people, six columns: the pills sit above empty space, so the Up exit has to be
        // explicit or the D-pad can never reach the sort.
        composeRule.onNodeWithTag("people_sort_${PeopleSortOrder.MOST_PHOTOS.name}").assertIsFocused()
    }

    @Test
    fun dpadNavigationAcrossPeopleRowAndRailRestoresLastFocusedPerson() {
        lateinit var inputModeManager: InputModeManager
        val sevenPeople = fixtureState().copy(
            items = fixtureState().items + (5..7).map { idx ->
                person("p$idx", "Person $idx")
            },
            totalCount = 7,
        )
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            PeopleScaffold(sevenPeople) { _, _ -> }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("nav_item_${HomeSection.PEOPLE.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("nav_item_${HomeSection.PEOPLE.name}").assertIsFocused()

        // Right from rail enters column 0; 3 more Rights reach column 3 (4th person)
        repeat(4) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("person_avatar_p4").assertIsFocused()

        // Left from column 3 moves to column 2 (3rd person)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_avatar_p3").assertIsFocused()

        // Return to column 0, move down to row 1 (p7), leave to rail, and return to p7
        repeat(2) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("person_avatar_p1").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_avatar_p7").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.PEOPLE.name}").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_avatar_p7").assertIsFocused()
    }

    @Test
    fun pickerModeDispatchesToggleSelectionInsteadOfOpeningPerson() {
        val actions = mutableListOf<PeopleAction>()
        val opened = mutableListOf<Pair<String, String>>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.PEOPLE.name, R.string.people),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.PEOPLE.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    PeopleScreen(
                        state = fixtureState(selectionType = SelectionType.SET_SCREENSAVER),
                        onAction = { actions.add(it) },
                        onOpenPerson = { id, name -> opened.add(id to name) },
                    )
                }
            }
        }

        composeRule.onNodeWithText("Select people · 1 selected").assertIsDisplayed()
        composeRule.onNodeWithTag("person_selected_badge_p1").assertIsDisplayed()
        composeRule.onNodeWithTag("person_selected_badge_p2").assertDoesNotExist()
        composeRule.onNodeWithTag("person_avatar_p2").performClick()

        assertThat(actions).containsExactly(PeopleAction.ToggleSelection("p2"))
        assertThat(opened).isEmpty()
    }

    @Test
    fun pickerModeFocusesTheFirstPersonWhenTheGridArrives() {
        lateinit var inputModeManager: InputModeManager
        var state by mutableStateOf(
            fixtureState(selectionType = SelectionType.SET_SCREENSAVER).copy(
                items = emptyList(),
                isLoading = true,
            ),
        )
        // The picker runs without the app scaffold, so PeopleScreen itself has to claim focus.
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PeopleScreen(
                    state = state,
                    onAction = { },
                    onOpenPerson = { _, _ -> },
                )
            }
        }

        // The picker is opened with the D-pad, so the device is already in keyboard mode.
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.runOnIdle { state = fixtureState(selectionType = SelectionType.SET_SCREENSAVER) }

        composeRule.onNodeWithTag("person_avatar_p1").assertIsFocused()
    }

    @Test
    fun hiddenPersonShowsABadgeOverTheAvatar() {
        val state = fixtureState().copy(
            items = fixtureState().items + person("p5", "Hidden Guy", isHidden = true),
            totalCount = 5,
            showHidden = true,
        )
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PeopleScaffold(state) { _, _ -> }
            }
        }

        composeRule.onNodeWithText("Hidden Guy").assertIsDisplayed()
        composeRule.onNodeWithText("Hidden").assertIsDisplayed()
    }
}
