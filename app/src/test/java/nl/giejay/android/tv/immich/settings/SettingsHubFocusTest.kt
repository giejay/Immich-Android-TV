package nl.giejay.android.tv.immich.settings

import androidx.activity.ComponentActivity
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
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

    private fun showSettings(navPosition: NavPosition = NavPosition.LEFT) {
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
                    selectedId = HomeSection.SETTINGS.name,
                    navPosition = navPosition,
                    onSelect = {},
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
    fun leftFromThePaneReturnsToTheSelectedCategory() {
        showSettings()
        press(Key.DirectionRight)
        press(Key.DirectionDown, times = 3)
        assertFocused("settings_category_SCREENSAVER")

        press(Key.DirectionRight)
        assertFocused("pref_row_screensaver_start_now")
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
        assertFocused("pref_row_view_slideshow_display")

        // As on a TV device: Back goes through the activity's dispatcher, not the focused node.
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("pref_pane_view").assertIsDisplayed()
        assertFocused("pref_row_view_slideshow")
        // At a category's root screen Back is left to the app (leave Settings).
        assertThat(composeRule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()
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

    private fun rowIndexOf(key: String): Int =
        viewModel.uiState.value.sections.flatMap { it.rows }.indexOfFirst { it.key == key }

    private fun rowKeyAt(index: Int): String =
        viewModel.uiState.value.sections.flatMap { it.rows }[index].key
}
