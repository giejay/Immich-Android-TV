package nl.giejay.android.tv.immich.assets.feed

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
import androidx.compose.ui.test.assertIsNotFocused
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
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.album.details.AssetGridItem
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
class AssetFeedScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun gridItems(count: Int): List<AssetGridItem> =
        (1..count).map { AssetGridItem(id = "a$it", thumbnailUrl = null) }

    private fun photosState(
        items: List<AssetGridItem> = gridItems(8),
        isLoading: Boolean = false,
    ) = AssetFeedUiState(
        source = AssetFeedSource.PHOTOS,
        dayGroups = listOf(
            AssetDayGroup(
                key = "2024-05-01",
                dateLabel = "1 May 2024",
                placeLabel = null,
                items = items,
            ),
        ),
        hasMore = false,
        isLoading = isLoading,
    )

    /**
     * Shows the feed inside the app shell, so a D-pad move can enter it from the nav rail the way a
     * user does. Keyboard input mode is requested for the tests that press keys.
     */
    private fun showFeed(
        state: () -> AssetFeedUiState,
        keyboard: Boolean = true,
        focusedAssetId: () -> String? = { null },
        onFocusedAssetConsumed: () -> Unit = {},
        onAction: (AssetFeedAction) -> Unit = {},
        onPlaySlideshow: (Boolean) -> Unit = {},
        onOpenAsset: (String) -> Unit = {},
    ) {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.PHOTOS.name, R.string.photos),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.PHOTOS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    AssetFeedScreen(
                        state = state(),
                        onAction = onAction,
                        onPlaySlideshow = onPlaySlideshow,
                        onOpenAsset = onOpenAsset,
                        focusedAssetId = focusedAssetId(),
                        onFocusedAssetConsumed = onFocusedAssetConsumed,
                    )
                }
            }
        }
        if (keyboard) composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    @Test
    fun photosFeedRendersGridDispatchesChipActionsAndMatchesBaseline() {
        val actions = mutableListOf<AssetFeedAction>()
        val slideshows = mutableListOf<Boolean>()
        val opened = mutableListOf<String>()

        showFeed(
            state = { photosState() },
            keyboard = false,
            onAction = { actions.add(it) },
            onPlaySlideshow = { slideshows.add(it) },
            onOpenAsset = { opened.add(it) },
        )
        // The screen no longer claims focus itself; a user who entered the feed sees Play focused.
        composeRule.onNodeWithTag("asset_feed_play").performSemanticsAction(SemanticsActions.RequestFocus)

        composeRule.onNodeWithTag("asset_feed_PHOTOS").assertIsDisplayed()
        composeRule.onNodeWithText("Photos").assertIsDisplayed()

        composeRule.onNodeWithTag("asset_feed_play").performClick()
        composeRule.onNodeWithTag("asset_feed_shuffle").performClick()
        composeRule.onNodeWithTag("asset_feed_sort_chip").performClick()
        composeRule.onNodeWithTag("asset_feed_filter_chip").performClick()
        composeRule.onNodeWithTag("asset_feed_favorites_chip").performClick()
        composeRule.onNodeWithTag("asset_tile_a3").performClick()

        assertThat(slideshows).containsExactly(false, true).inOrder()
        assertThat(actions).containsExactly(
            AssetFeedAction.CycleSort,
            AssetFeedAction.CycleContentType,
            AssetFeedAction.ToggleFavoritesOnly,
        ).inOrder()
        assertThat(opened).containsExactly("a3")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_asset_feed_photos.png"))
    }

    @Test
    fun recentFeedOffersReshuffleInsteadOfSortAndShowsItsEmptyMessage() {
        val actions = mutableListOf<AssetFeedAction>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AssetFeedScreen(
                    state = AssetFeedUiState(
                        source = AssetFeedSource.RECENT,
                        isLoading = false,
                        monthsBack = 6,
                    ),
                    onAction = { actions.add(it) },
                    onPlaySlideshow = { },
                    onOpenAsset = { },
                )
            }
        }

        composeRule.onNodeWithText("Last 6 months").assertIsDisplayed()
        composeRule.onNodeWithText("No photos or videos to show").assertIsDisplayed()
        composeRule.onNodeWithTag("asset_feed_sort_chip").assertDoesNotExist()

        composeRule.onNodeWithTag("asset_feed_reshuffle").performClick()
        assertThat(actions).containsExactly(AssetFeedAction.Reshuffle)
    }

    @Test
    fun reloadingKeepsFocusOnTheChipThatTriggeredIt() {
        var state by mutableStateOf(photosState())

        showFeed(state = { state })

        composeRule.onNodeWithTag("asset_feed_sort_chip")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("asset_feed_sort_chip").assertIsFocused()

        // A chip writes a pref, so the new page arrives while the old grid is still mounted.
        composeRule.runOnIdle { state = state.copy(isLoading = true, hasMore = false) }

        composeRule.onNodeWithTag("asset_feed_sort_chip").assertIsFocused()
    }

    @Test
    fun theFeedDoesNotTakeFocusFromTheNavRailWhenItOpens() {
        showFeed(state = { photosState() }, keyboard = false)

        // The nav rail owns focus while a section loads; grabbing it would make the next Center
        // press start the slideshow instead of opening the selected section's neighbour.
        composeRule.onNodeWithTag("asset_feed_play").assertIsNotFocused()
    }

    @Test
    fun enteringTheFeedFromTheNavRailLandsOnThePlayButton() {
        showFeed(state = { photosState() })
        composeRule.onNodeWithTag("nav_item_${HomeSection.PHOTOS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("nav_item_${HomeSection.PHOTOS.name}").assertIsFocused()

        press(Key.DirectionRight)

        composeRule.onNodeWithTag("asset_feed_play").assertIsFocused()
    }

    @Test
    fun returningFromTheSlideshowFocusesTheLastShownAsset() {
        var consumed = false
        var focusedAssetId by mutableStateOf<String?>(null)

        showFeed(
            state = { photosState() },
            focusedAssetId = { focusedAssetId },
            onFocusedAssetConsumed = {
                consumed = true
                focusedAssetId = null
            },
        )
        composeRule.onNodeWithTag("asset_feed_play").performSemanticsAction(SemanticsActions.RequestFocus)

        // Returning from the slideshow hands the grid the asset that was on screen.
        composeRule.runOnIdle { focusedAssetId = "a5" }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("asset_tile_a5").assertIsFocused()
        composeRule.runOnIdle { assertThat(consumed).isTrue() }
    }
}
