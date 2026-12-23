package nl.giejay.android.tv.immich.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.ui.components.tvSelectable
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

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class AppScaffoldFocusTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun destinations(): List<NavDestination> = listOf(
        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
        NavDestination(HomeSection.PEOPLE.name, R.string.people),
        NavDestination(HomeSection.RECENT.name, R.string.recent),
        NavDestination(HomeSection.PHOTOS.name, R.string.photos),
        NavDestination(HomeSection.RANDOM.name, R.string.random),
        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
    )

    @Test
    fun pressingLeftFromContentFocusesSelectedNavItemAndAllowsMovingWithinRail() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.PEOPLE.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Left) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.PEOPLE.name}").assertIsFocused()

        // Moving down inside the rail should move to RECENT, not stay stuck on PEOPLE
        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Down) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.RECENT.name}").assertIsFocused()
    }

    @Test
    fun pressingRightFromContentFocusesSelectedNavItemWhenRailIsOnRight() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.ALBUMS.name,
                    navPosition = NavPosition.RIGHT,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 24.dp, bottom = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Right) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()
    }

    @Test
    fun pressingUpFromContentFocusesSelectedNavItemWhenNavIsOnTop() {
        val contentRequester = FocusRequester()
        lateinit var focusManager: FocusManager
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = HomeSection.PHOTOS.name,
                    navPosition = NavPosition.TOP,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 24.dp, top = 24.dp)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle { focusManager.moveFocus(FocusDirection.Up) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.PHOTOS.name}").assertIsFocused()
    }

    @Test
    fun pressingBackWhenNavHasFocusNavigatesToHomeAndKeepsFocusOnNavRail() {
        val selectedNavId = mutableStateOf(HomeSection.ALBUMS.name)
        lateinit var inputModeManager: InputModeManager
        lateinit var backDispatcher: androidx.activity.OnBackPressedDispatcher
        val contentRequester = FocusRequester()

        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            val owner = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!
            backDispatcher = owner.onBackPressedDispatcher
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = destinations(),
                    selectedId = selectedNavId.value,
                    navPosition = NavPosition.LEFT,
                    onSelect = { selectedNavId.value = it },
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .size(120.dp)
                                .focusRequester(contentRequester)
                                .testTag("content_item")
                                .tvSelectable(onClick = {}),
                        )
                    }
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            contentRequester.requestFocus()
        }
        composeRule.onNodeWithTag("content_item").assertIsFocused()

        composeRule.runOnIdle {
            composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.RequestFocus
            )
        }
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()

        composeRule.runOnIdle {
            backDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()
        assertThat(selectedNavId.value).isEqualTo(HOME_OVERVIEW_ID)
        composeRule.onNodeWithTag("nav_item_$HOME_OVERVIEW_ID").assertIsFocused()
    }

    @Test
    fun allTenPrimaryDestinationsAndSettingsFitWithoutClippingOn4kViewport() {
        val fullDestinations = listOf(NavDestination(HOME_OVERVIEW_ID, R.string.home_overview)) +
            HomeSection.entries
                .filter { it.isNavDestination }
                .map { NavDestination(it.name, it.titleRes) }

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = fullDestinations,
                    selectedId = HomeSection.SETTINGS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }
        composeRule.waitForIdle()

        val rootBounds = composeRule.onRoot().getBoundsInRoot()
        val homeNode = composeRule.onNodeWithTag("nav_item_$HOME_OVERVIEW_ID").assertIsDisplayed()
        val partnersNode = composeRule.onNodeWithTag("nav_item_${HomeSection.PARTNERS.name}").assertIsDisplayed()
        val settingsNode = composeRule.onNodeWithTag("nav_item_${HomeSection.SETTINGS.name}").assertIsDisplayed()

        val homeBounds = homeNode.getBoundsInRoot()
        val partnersBounds = partnersNode.getBoundsInRoot()
        val settingsBounds = settingsNode.getBoundsInRoot()

        assertThat(homeBounds.top.value).isAtLeast(0f)
        assertThat(settingsBounds.bottom.value).isAtMost(rootBounds.bottom.value)
        assertThat(partnersBounds.bottom.value).isAtMost(settingsBounds.top.value)
    }

    @Test
    fun pressingBackOnNavRailWithoutHomeNavigatesToTimeline() {
        val noHomeDestinations = listOf(
            NavDestination(HomeSection.SEARCH.name, R.string.photo_search),
            NavDestination(HomeSection.TIMELINE.name, R.string.timeline),
            NavDestination(HomeSection.ALBUMS.name, R.string.albums),
            NavDestination(HomeSection.SETTINGS.name, R.string.settings),
        )
        val selectedNavId = mutableStateOf(HomeSection.ALBUMS.name)
        lateinit var inputModeManager: InputModeManager
        lateinit var backDispatcher: androidx.activity.OnBackPressedDispatcher

        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            val owner = androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!
            backDispatcher = owner.onBackPressedDispatcher
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = noHomeDestinations,
                    selectedId = selectedNavId.value,
                    navPosition = NavPosition.LEFT,
                    onSelect = { selectedNavId.value = it },
                ) {
                    Box(modifier = Modifier.fillMaxSize())
                }
            }
        }

        composeRule.runOnIdle {
            inputModeManager.requestInputMode(InputMode.Keyboard)
            composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").performSemanticsAction(
                androidx.compose.ui.semantics.SemanticsActions.RequestFocus,
            )
        }
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()

        composeRule.runOnIdle { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        assertThat(selectedNavId.value).isEqualTo(HomeSection.TIMELINE.name)
        composeRule.onNodeWithTag("nav_item_${HomeSection.TIMELINE.name}").assertIsFocused()
    }
}
