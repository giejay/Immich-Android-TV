package nl.giejay.android.tv.immich.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ENABLED
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_METADATA_CUSTOMIZER
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_ZOOM_EFFECT
import nl.giejay.android.tv.immich.shared.prefs.ViewSlideshowPrefScreen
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

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class SettingsHubFocusTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private val prefs = FakeAppPreferences()
    private val viewModel = SettingsHubViewModel(prefs)
    private var selectedDestination by mutableStateOf(HomeSection.SETTINGS.name)

    private fun showSettings(navPosition: NavPosition = NavPosition.LEFT) {
        selectedDestination = HomeSection.SETTINGS.name
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            val state by viewModel.uiState.collectAsState()
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = selectedDestination,
                    navPosition = navPosition,
                    onSelect = { selectedDestination = it },
                ) {
                    SettingsHubScreen(
                        state = state,
                        appearanceState = AppearanceUiState(),
                        onAppearanceAction = {},
                        onAction = viewModel::onAction,
                        onLaunchCategory = {},
                        onRunPrefAction = {},
                    )
                }
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("nav_item_${HomeSection.SETTINGS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("nav_item_${HomeSection.SETTINGS.name}").assertIsFocused()
    }

    private fun press(key: Key, times: Int = 1) {
        repeat(times) {
            composeRule.onRoot().performKeyInput { pressKey(key) }
            composeRule.waitForIdle()
        }
    }

    private fun tap(tag: String) {
        composeRule.onNodeWithTag(tag).performTouchInput { click() }
        composeRule.waitForIdle()
    }

    private fun assertFocused(tag: String) = composeRule.onNodeWithTag(tag).assertIsFocused()

    @Test
    fun rightFromSettingsNavItemFocusesTheSelectedCategoryNotTheNearestOne() {
        showSettings()

        press(Key.DirectionRight)

        assertFocused("settings_category_APPEARANCE")
    }

    @Test
    fun leftFromSettingsOnRightRailFocusesTheSelectedCategory() {
        showSettings(NavPosition.RIGHT)

        press(Key.DirectionLeft)

        assertFocused("settings_category_APPEARANCE")
    }

    @Test
    fun enteringTheAppearancePaneFocusesTheSelectedTheme() {
        showSettings()
        press(Key.DirectionRight)

        press(Key.DirectionRight)

        assertFocused("appearance_theme_${ThemeId.BENTO.name}")
    }

    @Test
    fun movingFocusOverACategoryShowsItAndLaunchCategoriesDoNot() {
        showSettings()
        press(Key.DirectionRight)

        press(Key.DirectionDown)
        assertFocused("settings_category_VIEW")
        assertThat(viewModel.uiState.value.selected).isEqualTo(SettingsCategory.VIEW)
        composeRule.onNodeWithTag("pref_pane_view").assertIsDisplayed()

        press(Key.DirectionDown)
        assertFocused("settings_category_OVERLAY")
        assertThat(viewModel.uiState.value.selected).isEqualTo(SettingsCategory.VIEW)
    }

    @Test
    fun tappingACategoryShowsItsSettings() {
        showSettings()

        SettingsCategory.entries.filter { it.showsInPane }.reversed().forEach { category ->
            tap("settings_category_${category.name}")

            assertThat(viewModel.uiState.value.selected).isEqualTo(category)
        }
    }

    @Test
    fun tappingAnotherCategoryWhileThePaneHasFocusShowsIt() {
        showSettings()
        press(Key.DirectionRight, times = 2)
        assertFocused("appearance_theme_${ThemeId.BENTO.name}")

        tap("settings_category_VIEW")

        assertThat(viewModel.uiState.value.selected).isEqualTo(SettingsCategory.VIEW)
        composeRule.onNodeWithTag("pref_pane_view").assertIsDisplayed()
    }

    @Test
    fun okOnTheSelectedCategoryEntersItsPane() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        assertFocused("settings_category_VIEW")

        press(Key.Enter)

        assertFocused("pref_row_view_general")
    }

    @Test
    fun theSlideshowPaneShowsTheFlatControlsNextToTheLivePreview() {
        showSettings()
        composeRule.runOnIdle {
            viewModel.onAction(SettingsHubAction.SelectCategory(SettingsCategory.VIEW))
        }
        composeRule.runOnIdle { viewModel.onAction(SettingsHubAction.OpenLink("view_slideshow")) }
        composeRule.waitForIdle()

        // One calm pane: the core controls, the overlay link and the live preview side by side.
        composeRule.onNodeWithTag("pref_pane_${ViewSlideshowPrefScreen.key}").assertIsDisplayed()
        composeRule.onNodeWithTag("slideshow_transition").assertIsDisplayed()
        composeRule.onNodeWithTag("slideshow_live_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_row_${SLIDER_METADATA_CUSTOMIZER.key()}").assertIsDisplayed()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_settings_slideshow.png"))
    }

    @Test
    fun leftFromThePaneReturnsToTheSelectedCategory() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 3)
        assertFocused("settings_category_SCREENSAVER")

        press(Key.DirectionRight)
        // The calm pane opens on its first row: the screen saver switch.
        assertFocused("pref_row_${SCREENSAVER_ENABLED.key()}")
        press(Key.DirectionDown, times = 5)
        press(Key.DirectionLeft)

        assertFocused("settings_category_SCREENSAVER")
    }

    @Test
    fun reenteringThePaneRestoresTheLastFocusedRow() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 3)
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 2)
        assertFocused("pref_row_${rowKeyAt(2)}")

        press(Key.DirectionLeft)
        press(Key.DirectionRight)

        assertFocused("pref_row_${rowKeyAt(2)}")
    }

    @Test
    fun drillingIntoASubScreenAndPressingBackReturnsToTheLink() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        press(Key.DirectionRight)
        assertFocused("pref_row_view_general")

        press(Key.DirectionDown, times = 2)
        assertFocused("pref_row_view_slideshow")
        press(Key.Enter)
        composeRule.onNodeWithTag("pref_pane_view_slideshow").assertIsDisplayed()
        assertFocused("pref_step_down_${SLIDER_INTERVAL.key()}")

        // Back #1: pop sub-screen to View root and restore focus on Slideshow link.
        pressBack()
        composeRule.onNodeWithTag("pref_pane_view").assertIsDisplayed()
        assertFocused("pref_row_view_slideshow")

        // Back #2: step out of root settings pane to the selected category.
        pressBack()
        assertFocused("settings_category_VIEW")

        // Back #3: step out of category list to the nav rail's Settings item.
        pressBack()
        assertFocused("nav_item_${HomeSection.SETTINGS.name}")

        // Back #4: from nav rail on a non-Home destination, return to Home overview.
        pressBack()
        assertThat(selectedDestination).isEqualTo(HOME_OVERVIEW_ID)
        assertFocused("nav_item_$HOME_OVERVIEW_ID")

        // Back #5: on Home overview in the nav rail, Back is released to exit the app.
        assertThat(composeRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
    }

    @Test
    fun steppingTheIntervalAtItsMinimumKeepsFocusOnTheMinusPill() {
        prefs.save(SLIDER_INTERVAL, 1)
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown) // VIEW
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 2) // Slideshow
        press(Key.Enter)
        val minus = "pref_step_down_${SLIDER_INTERVAL.key()}"
        assertFocused(minus)

        press(Key.Enter)

        assertThat(prefs.get(SLIDER_INTERVAL)).isEqualTo(1)
        assertFocused(minus)
    }

    @Test
    fun steppingTheIntervalUpKeepsFocusOnThePlusPill() {
        prefs.save(SLIDER_INTERVAL, 5)
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown) // VIEW
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 2) // Slideshow
        press(Key.Enter)
        val plus = "pref_step_up_${SLIDER_INTERVAL.key()}"
        press(Key.DirectionRight) // move from minus pill to plus pill
        assertFocused(plus)

        press(Key.Enter)

        assertThat(prefs.get(SLIDER_INTERVAL)).isEqualTo(6)
        assertFocused(plus)
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun choosingAnOptionInPlaceSavesItAndKeepsFocusOnTheRow() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 3)
        press(Key.DirectionRight)
        val typeRow = "pref_row_${SCREENSAVER_TYPE.key()}"
        press(Key.DirectionDown, times = rowIndexOf(SCREENSAVER_TYPE.key()))
        assertFocused(typeRow)

        press(Key.Enter)
        assertFocused("pref_option_${choiceOptionKey(SCREENSAVER_TYPE.key(), ScreenSaverType.RECENT.name)}")
        press(Key.DirectionUp, times = 2)
        assertFocused("pref_option_${choiceOptionKey(SCREENSAVER_TYPE.key(), ScreenSaverType.ALBUMS.name)}")
        press(Key.Enter)

        assertThat(prefs.get(SCREENSAVER_TYPE)).isEqualTo(ScreenSaverType.ALBUMS)
        assertFocused(typeRow)
    }

    @Test
    fun viewCategoryShowsPaneHeadingAndPrefRows() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown)

        composeRule.onNodeWithTag("settings_pane_title").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_row_view_general").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_row_view_ordering").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_row_view_slideshow").assertIsDisplayed()
        composeRule.onNodeWithTag("pref_row_view_content").assertIsDisplayed()
    }

    @Test
    fun appearancePaneFitsAllNavCardsWithinViewport() {
        showSettings()

        val rootBounds = composeRule.onRoot().getBoundsInRoot()
        listOf(
            "appearance_nav_${NavPosition.LEFT.name}",
            "appearance_nav_${NavPosition.TOP.name}",
            "appearance_nav_${NavPosition.RIGHT.name}",
            "appearance_reset_home",
        ).forEach { tag ->
            val bounds = composeRule.onNodeWithTag(tag).assertIsDisplayed().getBoundsInRoot()
            assertThat(bounds.right.value).isAtMost(rootBounds.right.value)
        }
    }

    private fun rowIndexOf(key: String): Int =
        viewModel.uiState.value.sections.flatMap { it.rows }.indexOfFirst { it.key == key }

    private fun rowKeyAt(index: Int): String =
        viewModel.uiState.value.sections.flatMap { it.rows }[index].key
}
