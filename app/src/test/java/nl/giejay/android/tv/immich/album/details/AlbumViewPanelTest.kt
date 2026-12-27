package nl.giejay.android.tv.immich.album.details

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.platform.app.InstrumentationRegistry
import com.github.takahirom.roborazzi.captureScreenRoboImage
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
class AlbumViewPanelTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val actions = mutableListOf<AlbumDetailsAction>()
    private var state by mutableStateOf(albumState())

    @Test
    fun thePanelWalksDownFromTheCurrentSortAndMatchesBaseline() {
        openPanel()

        composeRule.onNodeWithTag("album_sort_OLDEST_NEWEST").assertIsFocused()
        press("album_sort_OLDEST_NEWEST", Key.DirectionDown)
        composeRule.onNodeWithTag("album_group_by_day").assertIsFocused()
        captureScreenRoboImage(File("src/test/screenshots/bento_album_view_panel.png"))

        press("album_group_by_day", Key.Enter)
        press("album_group_by_day", Key.DirectionDown)
        press("album_layout_ORIGINAL", Key.DirectionRight)
        press("album_layout_SQUARE", Key.Enter)
        press("album_layout_SQUARE", Key.DirectionDown)
        press("album_show_VIDEO", Key.Enter)
        press("album_show_VIDEO", Key.DirectionDown)
        press("album_only_favorites", Key.Enter)

        assertThat(actions).containsExactly(
            AlbumDetailsAction.ToggleGroupByDay,
            AlbumDetailsAction.SelectPhotoLayout(PhotoLayout.SQUARE),
            AlbumDetailsAction.SelectContentType(ContentType.VIDEO),
            AlbumDetailsAction.ToggleFavoritesOnly,
        ).inOrder()
    }

    @Test
    fun randomOrderSkipsTheGrouping() {
        state = state.copy(sortOrder = PhotosOrder.RANDOM)
        openPanel()

        composeRule.onNodeWithTag("album_group_by_day").assertIsNotEnabled()
        press("album_sort_RANDOM", Key.DirectionDown)
        composeRule.onNodeWithTag("album_group_by_day").assertExists()
        composeRule.onAllNodesWithTag("album_view_panel").assertCountEquals(1)
        press(focusedLayoutOption(), Key.Enter)
        assertThat(actions.single()).isInstanceOf(AlbumDetailsAction.SelectPhotoLayout::class.java)
    }

    @Test
    fun thePanelStaysOpenWhileANewSortLoadsAndGivesTheFocusBackToTheViewButton() {
        val loaded = state
        openPanel()
        press("album_sort_OLDEST_NEWEST", Key.DirectionRight)
        press("album_sort_NEWEST_OLDEST", Key.Enter)
        assertThat(actions).containsExactly(AlbumDetailsAction.SelectSort(PhotosOrder.NEWEST_OLDEST))

        state = loaded.copy(sortOrder = PhotosOrder.NEWEST_OLDEST, isLoading = true, dayGroups = emptyList())
        composeRule.onNodeWithTag("album_view_button").assertDoesNotExist()
        composeRule.onNodeWithTag("album_sort_NEWEST_OLDEST").assertIsFocused()

        pressBackInPanel()
        composeRule.onNodeWithTag("album_view_panel").assertDoesNotExist()

        state = loaded.copy(sortOrder = PhotosOrder.NEWEST_OLDEST)
        composeRule.onNodeWithTag("album_view_button").assertIsFocused()
    }

    @Test
    fun aPanelThatWouldStickOutMovesBackInsideTheWindow() {
        val window = IntSize(1920, 1080)
        val panel = IntSize(780, 400)
        fun positionFor(button: IntRect) = BelowButton(button, gap = 12)
            .calculatePosition(IntRect.Zero, window, LayoutDirection.Ltr, panel)

        assertThat(positionFor(IntRect(600, 300, 700, 364))).isEqualTo(IntOffset(600, 376))
        assertThat(positionFor(IntRect(1500, 900, 1600, 964))).isEqualTo(IntOffset(1140, 680))
    }

    private fun focusedLayoutOption(): String =
        PhotoLayout.entries.map { "album_layout_${it.name}" }.first { tag ->
            runCatching { composeRule.onNodeWithTag(tag).assertIsFocused() }.isSuccess
        }

    private fun press(tag: String, key: Key) {
        composeRule.onNodeWithTag(tag).assertIsFocused().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    /** Back closes the panel's window, which Compose's own key injection does not go through. */
    private fun pressBackInPanel() {
        val panel = composeRule.onNodeWithTag("album_view_panel").fetchSemanticsNode().root as ViewRootForTest
        composeRule.runOnUiThread {
            listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP).forEach { action ->
                panel.view.rootView.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_BACK))
            }
        }
        composeRule.waitForIdle()
    }

    private fun openPanel() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumDetailsScreen(state, onAction = { actions.add(it) }, onPlaySlideshow = {}, onOpenAsset = {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        // A TV has no touch mode; the panel is a window of its own, which would start in it here.
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        composeRule.waitForIdle()
        press("album_play_slideshow", Key.DirectionRight)
        press("album_shuffle", Key.DirectionRight)
        press("album_view_button", Key.Enter)
    }

    private fun albumState() = AlbumDetailsUiState(
        albumId = "alb-1",
        albumName = "Holiday videos",
        itemCount = AlbumItemCount.PhotosAndVideos(photos = 0, videos = 2),
        dayGroups = listOf("Saturday 12 July 2003", "Sunday 20 July 2003").mapIndexed { index, day ->
            AssetDayGroup(
                key = day,
                dateLabel = day,
                placeLabel = null,
                items = listOf(AssetGridItem(id = "v$index", thumbnailUrl = null, isVideo = true)),
            )
        },
        totalLoadedCount = 2,
        isLoading = false,
    )
}
