package nl.giejay.android.tv.immich.home

import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.settings.AppearanceAction
import nl.giejay.android.tv.immich.settings.AppearanceUiState
import nl.giejay.android.tv.immich.settings.SettingsHubScreen
import nl.giejay.android.tv.immich.settings.SettingsHubUiState
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.HomeAction
import nl.giejay.android.tv.immich.ui.theme.HomeSectionState
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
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
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class BentoHomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureUiState(navPosition: NavPosition = NavPosition.LEFT): HomeUiState =
        HomeUiState(
            themeId = ThemeId.BENTO,
            accent = AccentPreset.INDIGO,
            navPosition = navPosition,
            destinations = fixtureDestinations(),
            selectedDestinationId = HOME_OVERVIEW_ID,
            sections = fixtureSections(),
            clockLabel = "20:41 \u00B7 Mon 30 Nov",
            isLoading = false,
        )

    private fun fixtureDestinations(): List<NavDestination> = listOf(
        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
        NavDestination(HomeSection.PHOTOS.name, R.string.photos),
        NavDestination(HomeSection.PEOPLE.name, R.string.people),
        NavDestination(HomeSection.RANDOM.name, R.string.random),
        NavDestination(HomeSection.SEASONAL.name, R.string.seasonal),
        NavDestination(HomeSection.FOLDERS.name, R.string.folders),
        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
    )

    private fun fixtureSections(): List<HomeSectionState> = listOf(
        HomeSectionState(
            sectionId = HomeSection.MEMORIES.name,
            titleRes = HomeSection.MEMORIES.titleRes,
            cards = listOf(
                MediaCardModel(
                    id = "m1",
                    title = "Summit day, Longs Peak",
                    subtitle = "104 photos",
                    badge = "3 years ago today",
                ),
            ),
        ),
        HomeSectionState(
            sectionId = HomeSection.PEOPLE.name,
            titleRes = HomeSection.PEOPLE.titleRes,
            subtitle = "12",
            people = listOf(
                PersonModel(id = "p1", name = "Gerard"),
                PersonModel(id = "p2", name = "Rachelle"),
                PersonModel(id = "p3", name = "Sasha"),
                PersonModel(id = "p4", name = "Maya"),
            ),
        ),
        HomeSectionState(sectionId = HomeSection.RANDOM.name, titleRes = HomeSection.RANDOM.titleRes),
        HomeSectionState(sectionId = HomeSection.SEASONAL.name, titleRes = HomeSection.SEASONAL.titleRes),
        HomeSectionState(
            sectionId = HomeSection.ALBUMS.name,
            titleRes = HomeSection.ALBUMS.titleRes,
            subtitle = "49",
            cards = listOf(MediaCardModel(id = "a1", title = "Alps Trip", badge = "24")),
        ),
        HomeSectionState(
            sectionId = HomeSection.RECENT.name,
            titleRes = HomeSection.RECENT.titleRes,
            subtitle = "48",
            cards = listOf(
                MediaCardModel(id = "r1", title = "Coast"),
                MediaCardModel(id = "r2", title = "Peak"),
                MediaCardModel(id = "r3", title = "City"),
            ),
        ),
        HomeSectionState(
            sectionId = HomeSection.FOLDERS.name,
            titleRes = HomeSection.FOLDERS.titleRes,
            subtitle = "/library/2025\n/library/2024\n/phone/camera",
        ),
        HomeSectionState(
            sectionId = HomeSection.SETTINGS.name,
            titleRes = HomeSection.SETTINGS.titleRes,
            subtitle = "10",
        ),
    )

    private fun showHomeWithKeyboardFocus(): HomeUiState {
        val state = fixtureUiState(NavPosition.LEFT)
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(state = state, onSelectDestination = {}, onHomeAction = {}, onRetry = {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        return state
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    @Test
    fun enteringHomeFromTheBottomNavItemFocusesTheHeroTileNotTheNearestTile() {
        showHomeWithKeyboardFocus()
        composeRule.onNodeWithTag("nav_item_${HomeSection.SETTINGS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)

        press(Key.DirectionRight)

        composeRule.onNodeWithTag("bento_hero_tile").assertIsFocused()
    }

    @Test
    fun returningFromTheNavRestoresTheLastFocusedTile() {
        showHomeWithKeyboardFocus()
        val albums = "bento_tile_${HomeSection.ALBUMS.name}"
        composeRule.onNodeWithTag(albums).performSemanticsAction(SemanticsActions.RequestFocus)
        press(Key.DirectionLeft)
        composeRule.onNodeWithTag("nav_item_$HOME_OVERVIEW_ID").assertIsFocused()

        press(Key.DirectionRight)

        composeRule.onNodeWithTag(albums).assertIsFocused()
    }

    @Test
    fun bentoHomeLeftNavRendersAndDispatchesActions() {
        val selectedNav = mutableListOf<String>()
        val dispatchedActions = mutableListOf<HomeAction>()
        val state = fixtureUiState(NavPosition.LEFT)

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(
                    state = state,
                    onSelectDestination = { selectedNav.add(it) },
                    onHomeAction = { dispatchedActions.add(it) },
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithTag("app_scaffold_left").assertIsDisplayed()
        composeRule.onNodeWithTag("brand_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("bento_hero_tile").assertIsDisplayed()
        composeRule.onNodeWithText("Tonight").assertIsDisplayed()
        composeRule.onNodeWithText("Summit day, Longs Peak").assertIsDisplayed()
        composeRule.onNodeWithText("49").assertIsDisplayed()
        composeRule.onNodeWithText("/library/2025").assertIsDisplayed()

        composeRule.onNodeWithTag("bento_hero_tile").performClick()
        composeRule.onNodeWithTag("bento_tile_${HomeSection.ALBUMS.name}").performClick()
        composeRule.onNodeWithTag("bento_tile_${HomeSection.SETTINGS.name}").performClick()
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").performClick()

        assertThat(dispatchedActions).containsExactly(
            HomeAction.OpenCard(
                HomeSection.MEMORIES.name,
                state.sections.first().cards.first(),
            ),
            HomeAction.OpenSection(HomeSection.ALBUMS.name),
            HomeAction.OpenScreensaverSettings,
        ).inOrder()
        assertThat(selectedNav).containsExactly(HomeSection.ALBUMS.name)

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_home_left.png"))
    }

    @Test
    fun homeTilesShowTheDesignBadgesAndNeverRenderAHeroMonogram() {
        val sections = fixtureSections().map { section ->
            when (section.sectionId) {
                HomeSection.MEMORIES.name -> section.copy(
                    // The reported bug: a missing memory photo left the hero showing "BR".
                    cards = listOf(MediaCardModel(id = "m1", title = "Browse library")),
                )
                HomeSection.RECENT.name -> section.copy(badgeCount = 12)
                HomeSection.SEASONAL.name -> section.copy(
                    titleFormatRes = R.string.seasonal_title,
                    titleArgs = listOf("July"),
                    subtitleRes = R.string.seasonal_span,
                    subtitleArgs = listOf("July", "2019 \u2013 2025"),
                )
                else -> section
            }
        }
        val state = fixtureUiState().copy(sections = sections)

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(
                    state = state,
                    onSelectDestination = {},
                    onHomeAction = {},
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithText("+12 this week").assertIsDisplayed()
        composeRule.onNodeWithText("in your library").assertIsDisplayed()
        composeRule.onNodeWithText("Every July, 2019 \u2013 2025").assertIsDisplayed()
        composeRule.onNodeWithText("July past").assertIsDisplayed()
        composeRule.onNodeWithText("BR").assertDoesNotExist()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_home_badges.png"))
    }

    @Test
    fun longPressingTheScreensaverTileTogglesIt() {
        val actions = mutableListOf<HomeAction>()
        val state = fixtureUiState()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(
                    state = state,
                    onSelectDestination = {},
                    onHomeAction = { actions.add(it) },
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithTag("bento_tile_${HomeSection.SETTINGS.name}")
            .performTouchInput { longClick() }

        assertThat(actions).containsExactly(HomeAction.ToggleScreensaver)
    }

    @Test
    fun bentoHomeTopNavMatchesRoborazziBaseline() {
        val state = fixtureUiState(NavPosition.TOP)
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(
                    state = state,
                    onSelectDestination = {},
                    onHomeAction = {},
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithTag("app_scaffold_top").assertIsDisplayed()
        composeRule.onNodeWithTag("brand_logo").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_home_top.png"))
    }

    @Test
    fun bentoHomeRightNavMatchesRoborazziBaseline() {
        val state = fixtureUiState(NavPosition.RIGHT)
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                BentoHomeScreen(
                    state = state,
                    onSelectDestination = {},
                    onHomeAction = {},
                    onRetry = {},
                )
            }
        }
        composeRule.onNodeWithTag("app_scaffold_right").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_home_right.png"))
    }

    @Test
    fun appearanceScreenRendersAndDispatchesActions() {
        val recordedActions = mutableListOf<AppearanceAction>()
        val state = AppearanceUiState(
            themeId = ThemeId.BENTO,
            accent = AccentPreset.INDIGO,
            navPosition = NavPosition.LEFT,
            sections = HomeLayoutDefaults.defaultLayout(),
        )

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(state.themeId, state.accent)) {
                SettingsHubScreen(
                    state = SettingsHubUiState(),
                    appearanceState = state,
                    onAppearanceAction = { recordedActions.add(it) },
                    onAction = {},
                    onLaunchCategory = {},
                    onRunPrefAction = {},
                )
            }
        }

        composeRule.onNodeWithTag("settings_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance & home").assertIsDisplayed()
        composeRule.onNodeWithText("Bento").assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertDoesNotExist()
        composeRule.onNodeWithText("Left rail").assertIsDisplayed()
        composeRule.onNodeWithText("Top bar").assertIsDisplayed()
        composeRule.onNodeWithText("Right rail").assertIsDisplayed()

        composeRule.onNodeWithTag("appearance_theme_${ThemeId.BENTO.name}").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_section_$HOME_OVERVIEW_ID").assertIsDisplayed()
        composeRule.onNodeWithTag("appearance_section_$HOME_OVERVIEW_ID").performClick()
        composeRule.onNodeWithTag("appearance_accent_${AccentPreset.EMERALD.name}").performClick()
        composeRule.onNodeWithTag("appearance_nav_${NavPosition.TOP.name}").performClick()

        assertThat(recordedActions).containsExactly(
            AppearanceAction.ToggleHomeOverview,
            AppearanceAction.SelectAccent(AccentPreset.EMERALD),
            AppearanceAction.SelectNavPosition(NavPosition.TOP),
        ).inOrder()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_appearance.png"))
    }
}
