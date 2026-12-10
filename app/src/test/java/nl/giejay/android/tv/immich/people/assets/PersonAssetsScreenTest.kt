package nl.giejay.android.tv.immich.people.assets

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
import nl.giejay.android.tv.immich.album.details.AssetDayGroup
import nl.giejay.android.tv.immich.album.details.AssetGridItem
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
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
class PersonAssetsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureState(): PersonAssetsUiState = PersonAssetsUiState(
        personId = "person-1",
        personName = "Zoe",
        photoCount = 98,
        videoCount = 6,
        dateRangeLabel = "3 – 24 June 2023",
        locationLabel = "Colorado, USA",
        sortOrder = PhotosOrder.OLDEST_NEWEST,
        contentType = ContentType.ALL,
        favoritesOnly = false,
        isScreensaverPerson = false,
        dayGroups = listOf(
            AssetDayGroup(
                key = "2023-06-17",
                dateLabel = "Saturday 17 June",
                placeLabel = "Longs Peak",
                items = listOf(
                    AssetGridItem(id = "a1", thumbnailUrl = null),
                    AssetGridItem(id = "a2", thumbnailUrl = null, isFavorite = true),
                    AssetGridItem(id = "a3", thumbnailUrl = null, isVideo = true),
                    AssetGridItem(id = "a4", thumbnailUrl = null),
                    AssetGridItem(id = "a5", thumbnailUrl = null),
                    AssetGridItem(id = "a6", thumbnailUrl = null),
                ),
            ),
            AssetDayGroup(
                key = "2023-06-18",
                dateLabel = "Sunday 18 June",
                placeLabel = "Estes Park",
                items = listOf(
                    AssetGridItem(id = "b1", thumbnailUrl = null),
                    AssetGridItem(id = "b2", thumbnailUrl = null),
                ),
            ),
        ),
        hasMore = false,
        isLoading = false,
    )

    @Test
    fun personAssetsRendersHeroDayGroupsDispatchesActionsAndMatchesBaseline() {
        val actions = mutableListOf<PersonAssetsAction>()
        val playCalls = mutableListOf<Boolean>()
        val openedAssets = mutableListOf<String>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PersonAssetsScreen(
                    state = fixtureState(),
                    onAction = { actions.add(it) },
                    onPlaySlideshow = { playCalls.add(it) },
                    onOpenAsset = { openedAssets.add(it) },
                )
            }
        }

        composeRule.onNodeWithTag("person_assets_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Zoe").assertIsDisplayed()
        composeRule.onNodeWithText("Saturday 17 June").assertIsDisplayed()
        composeRule.onNodeWithText("Longs Peak · 6 items").assertIsDisplayed()

        composeRule.onNodeWithTag("person_play_slideshow").performClick()
        composeRule.onNodeWithTag("person_shuffle").performClick()
        composeRule.onNodeWithTag("person_sort_chip").performClick()
        composeRule.onNodeWithTag("person_filter_chip").performClick()
        composeRule.onNodeWithTag("person_favorites_chip").performClick()
        composeRule.onNodeWithTag("person_screensaver_chip").performClick()
        composeRule.onNodeWithTag("asset_tile_a2").performClick()

        assertThat(playCalls).containsExactly(false, true).inOrder()
        assertThat(actions).containsExactly(
            PersonAssetsAction.CycleSort,
            PersonAssetsAction.CycleContentType,
            PersonAssetsAction.ToggleFavoritesOnly,
            PersonAssetsAction.ToggleUseInScreensaver,
        ).inOrder()
        assertThat(openedAssets).containsExactly("a2")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_person_assets.png"))
    }

    @Test
    fun initialFocusLandsOnPlaySlideshowAndDownMovesToFirstAsset() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PersonAssetsScreen(
                    state = fixtureState(),
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_play_slideshow").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asset_tile_a1").assertIsFocused()
    }

    @Test
    fun returningFromTheSliderKeepsFocusOnTheRestoredAsset() {
        lateinit var inputModeManager: InputModeManager
        var state by mutableStateOf(fixtureState())
        var focusedAssetId by mutableStateOf<String?>(null)
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PersonAssetsScreen(
                    state = state,
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                    focusedAssetId = focusedAssetId,
                    onFocusedAssetConsumed = { focusedAssetId = null },
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("person_play_slideshow").assertIsFocused()

        // Returning from the slider hands the grid an asset to restore.
        composeRule.runOnIdle { focusedAssetId = "b1" }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asset_tile_b1").assertIsFocused()
        composeRule.runOnIdle { assertThat(focusedAssetId).isNull() }

        // Consuming that id, or any later reload, must not pull focus back to the play button.
        composeRule.runOnIdle { state = fixtureState().copy(isLoading = true, dayGroups = emptyList()) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { state = fixtureState() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_play_slideshow").assertIsNotFocused()
    }

    @Test
    fun reloadingTheGridKeepsFocusOnTheChipThatTriggeredIt() {
        lateinit var inputModeManager: InputModeManager
        var state by mutableStateOf(fixtureState())
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                PersonAssetsScreen(
                    state = state,
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("person_sort_chip")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_sort_chip").assertIsFocused()

        // Sorting reloads from page one while the grid stays mounted, so the chip keeps focus.
        composeRule.runOnIdle { state = fixtureState().copy(isLoading = true) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_sort_chip").assertIsFocused()
        composeRule.runOnIdle { state = fixtureState() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("person_sort_chip").assertIsFocused()
        composeRule.onNodeWithTag("person_play_slideshow").assertIsNotFocused()
    }
}
