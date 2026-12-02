package nl.giejay.android.tv.immich.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.settings.AppearanceAction
import nl.giejay.android.tv.immich.settings.AppearanceScreen
import nl.giejay.android.tv.immich.settings.AppearanceUiState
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
import nl.giejay.android.tv.immich.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class BentoHomeScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureUiState(navPosition: NavPosition = NavPosition.LEFT): HomeUiState {
        val destinations = listOf(
            NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
            NavDestination(HomeSection.TIMELINE.name, R.string.timeline),
            NavDestination(HomeSection.ALBUMS.name, R.string.albums),
            NavDestination(HomeSection.PEOPLE.name, R.string.people),
            NavDestination(HomeSection.RECENT.name, R.string.recent),
            NavDestination(HomeSection.SETTINGS.name, R.string.settings),
        )
        val sections = listOf(
            HomeSectionState(
                sectionId = HomeSection.MEMORIES.name,
                titleRes = HomeSection.MEMORIES.titleRes,
                cards = listOf(MediaCardModel(id = "m1", title = "4 years ago · 2022", subtitle = "8 highlights")),
            ),
            HomeSectionState(sectionId = HomeSection.TIMELINE.name, titleRes = HomeSection.TIMELINE.titleRes),
            HomeSectionState(sectionId = HomeSection.PHOTOS.name, titleRes = HomeSection.PHOTOS.titleRes),
            HomeSectionState(sectionId = HomeSection.RANDOM.name, titleRes = HomeSection.RANDOM.titleRes),
            HomeSectionState(
                sectionId = HomeSection.ALBUMS.name,
                titleRes = HomeSection.ALBUMS.titleRes,
                cards = listOf(
                    MediaCardModel(id = "a1", title = "Alps Trip", badge = "24"),
                    MediaCardModel(id = "a2", title = "Kyoto Autumn", badge = "61"),
                ),
            ),
            HomeSectionState(
                sectionId = HomeSection.PEOPLE.name,
                titleRes = HomeSection.PEOPLE.titleRes,
                people = listOf(
                    PersonModel(id = "p1", name = "Alex"),
                    PersonModel(id = "p2", name = "Maya"),
                ),
            ),
            HomeSectionState(sectionId = HomeSection.SETTINGS.name, titleRes = HomeSection.SETTINGS.titleRes),
        )
        return HomeUiState(
            themeId = ThemeId.BENTO,
            accent = AccentPreset.INDIGO,
            navPosition = navPosition,
            destinations = destinations,
            selectedDestinationId = HOME_OVERVIEW_ID,
            sections = sections,
            isLoading = false,
        )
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
        composeRule.onNodeWithTag("bento_hero_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("bento_quick_${HomeSection.TIMELINE.name}").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Alps Trip").assertIsDisplayed()

        composeRule.onNodeWithText("Alps Trip").performClick()
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").performClick()

        assertThat(dispatchedActions.first()).isInstanceOf(HomeAction.OpenCard::class.java)
        assertThat(selectedNav).containsExactly(HomeSection.ALBUMS.name)

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_home_left.png"))

        composeRule.onNodeWithTag("bento_home_feed").performScrollToKey(HomeSection.PEOPLE.name)
        composeRule.onNodeWithText("Alex").assertIsDisplayed()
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
                AppearanceScreen(
                    state = state,
                    onAction = { recordedActions.add(it) },
                )
            }
        }

        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onNodeWithText("Bento").assertIsDisplayed()
        composeRule.onNodeWithText("Classic").assertIsDisplayed()
        composeRule.onNodeWithText("Left").assertIsDisplayed()
        composeRule.onNodeWithText("Top").assertIsDisplayed()
        composeRule.onNodeWithText("Right").assertIsDisplayed()

        composeRule.onNodeWithText("Classic").performClick()
        composeRule.onNodeWithText("Emerald").performClick()
        composeRule.onNodeWithText("Top").performClick()

        assertThat(recordedActions).containsExactly(
            AppearanceAction.SelectTheme(ThemeId.CLASSIC),
            AppearanceAction.SelectAccent(AccentPreset.EMERALD),
            AppearanceAction.SelectNavPosition(NavPosition.TOP),
        ).inOrder()

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_appearance.png"))
    }
}
