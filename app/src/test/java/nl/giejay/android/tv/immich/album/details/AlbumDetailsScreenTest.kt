package nl.giejay.android.tv.immich.album.details

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.PhotoLayout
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
class AlbumDetailsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureState(): AlbumDetailsUiState = AlbumDetailsUiState(
        albumId = "alb-1",
        albumName = "Hiking 2023",
        itemCount = AlbumItemCount.PhotosAndVideos(photos = 98, videos = 6),
        dateRangeLabel = "3 – 24 June 2023",
        locationLabel = "Colorado, USA",
        sortOrder = PhotosOrder.OLDEST_NEWEST,
        contentType = ContentType.ALL,
        favoritesOnly = false,
        isScreensaverAlbum = false,
        dayGroups = listOf(
            AssetDayGroup(
                key = "2023-06-17",
                dateLabel = "Saturday 17 June",
                placeLabel = "Longs Peak",
                items = listOf(
                    AssetGridItem(id = "a1", thumbnailUrl = null, ratio = 4 / 3.0),
                    AssetGridItem(id = "a2", thumbnailUrl = null, ratio = 3 / 4.0, isFavorite = true),
                    AssetGridItem(id = "a3", thumbnailUrl = null, ratio = 16 / 9.0, isVideo = true),
                    AssetGridItem(id = "a4", thumbnailUrl = null, ratio = 3 / 4.0),
                    AssetGridItem(id = "a5", thumbnailUrl = null, ratio = 1.0),
                    AssetGridItem(id = "a6", thumbnailUrl = null, ratio = 4 / 3.0),
                    AssetGridItem(id = "a7", thumbnailUrl = null, ratio = 2.5),
                ),
            ),
            AssetDayGroup(
                key = "2023-06-18",
                dateLabel = "Sunday 18 June",
                placeLabel = "Estes Park",
                items = listOf(
                    AssetGridItem(id = "b1", thumbnailUrl = null, ratio = 3 / 2.0),
                    AssetGridItem(id = "b2", thumbnailUrl = null, ratio = 2 / 3.0),
                ),
            ),
        ),
        totalLoadedCount = 8,
        hasMore = false,
        isLoading = false,
    )

    @Test
    fun albumDetailsRendersHeroDayGroupsDispatchesActionsAndMatchesBaseline() {
        val actions = mutableListOf<AlbumDetailsAction>()
        val playCalls = mutableListOf<Boolean>()
        val openedAssets = mutableListOf<String>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(
                    state = fixtureState(),
                    onAction = { actions.add(it) },
                    onPlaySlideshow = { playCalls.add(it) },
                    onOpenAsset = { openedAssets.add(it) },
                )
            }
        }

        composeRule.onNodeWithTag("album_details_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Hiking 2023").assertIsDisplayed()
        composeRule.onNodeWithText("Saturday 17 June").assertIsDisplayed()
        composeRule.onNodeWithText("Longs Peak · 7 items").assertIsDisplayed()

        composeRule.onNodeWithTag("album_play_slideshow").performClick()
        composeRule.onNodeWithTag("album_shuffle").performClick()
        composeRule.onNodeWithTag("album_screensaver_chip").performClick()
        composeRule.onNodeWithTag("asset_tile_a2").performClick()

        assertThat(playCalls).containsExactly(false, true).inOrder()
        assertThat(actions).containsExactly(
            AlbumDetailsAction.ToggleUseAsScreensaver,
        )
        assertThat(openedAssets).containsExactly("a2")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_album_details.png"))
    }

    @Test
    fun initialFocusLandsOnPlaySlideshowAndDownMovesToFirstAsset() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(
                    state = fixtureState(),
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_play_slideshow").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("asset_tile_a1").assertIsFocused()
    }

    @Test
    fun theDpadWalksThroughTheRowsAndBackUpToTheButtons() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(fixtureState(), onAction = {}, onPlaySlideshow = {}, onOpenAsset = {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        press(Key.DirectionDown)
        composeRule.onNodeWithTag("asset_tile_a1").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        composeRule.onNodeWithTag("asset_tile_b1").assertIsFocused()
        press(Key.DirectionRight)
        composeRule.onNodeWithTag("asset_tile_b2").assertIsFocused()
        repeat(4) { press(Key.DirectionUp) }
        composeRule.onNodeWithTag("album_play_slideshow").assertIsFocused()
    }

    @Test
    fun returningFromAPhotoKeepsTheFocusOnItWhileTheButtonsAreOnScreen() {
        lateinit var inputModeManager: InputModeManager
        var photoToFocus by mutableStateOf<String?>(null)
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(
                    state = fixtureState(),
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                    focusedAssetId = photoToFocus,
                    onFocusedAssetConsumed = { photoToFocus = null },
                )
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }

        composeRule.runOnIdle { photoToFocus = "a2" }

        composeRule.waitForIdle()
        assertThat(photoToFocus).isNull()
        composeRule.onNodeWithTag("asset_tile_a2").assertIsFocused()
        composeRule.onNodeWithTag("album_play_slideshow").assertIsDisplayed()
    }

    @Test
    fun squareLayoutMatchesBaseline() {
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(
                    state = fixtureState().copy(photoLayout = PhotoLayout.SQUARE),
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                )
            }
        }

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_album_details_square.png"))
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    @Test
    fun showsTheAlbumTotalWithoutASplit() {
        showWith(AlbumItemCount.Items(60), dayCount = 60)

        composeRule.onNodeWithText("60 items • 3 – 24 June 2023 • Colorado, USA").assertIsDisplayed()
        composeRule.onNodeWithText("Longs Peak · 60 items").assertIsDisplayed()
    }

    @Test
    fun marksCountsAsALowerBoundWhenTheTotalIsUnknown() {
        showWith(AlbumItemCount.AtLeast(50), dayCount = null)

        composeRule.onNodeWithText("50+ items • 3 – 24 June 2023 • Colorado, USA").assertIsDisplayed()
        composeRule.onNodeWithText("Longs Peak · 7+ items").assertIsDisplayed()
    }

    private fun showWith(itemCount: AlbumItemCount, dayCount: Int?) {
        val state = fixtureState()
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(
                    state = state.copy(
                        itemCount = itemCount,
                        dayGroups = listOf(state.dayGroups.first().copy(itemCount = dayCount)),
                    ),
                    onAction = {},
                    onPlaySlideshow = {},
                    onOpenAsset = {},
                )
            }
        }
    }
}
