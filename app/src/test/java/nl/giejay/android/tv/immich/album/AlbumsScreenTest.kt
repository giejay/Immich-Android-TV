package nl.giejay.android.tv.immich.album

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
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import arrow.core.Either
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.R
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.home.HOME_OVERVIEW_ID
import nl.giejay.android.tv.immich.home.HomeSection
import nl.giejay.android.tv.immich.shared.prefs.AlbumsOrder
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.ui.shell.AppScaffold
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.MediaCardModel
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-television-xhdpi")
class AlbumsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun fixtureState(selectionType: SelectionType? = null): AlbumsUiState = AlbumsUiState(
        items = listOf(
            AlbumGridItem(
                card = MediaCardModel(id = "a1", title = "Portrait photos", selected = selectionType != null),
                assetCount = 3,
                updatedAt = Instant.now(),
            ),
            AlbumGridItem(
                card = MediaCardModel(id = "a2", title = "Hiking 2023"),
                assetCount = 104,
                startDate = LocalDate.of(2023, 6, 1).atStartOfDay(ZoneId.systemDefault()).toInstant(),
            ),
            AlbumGridItem(
                card = MediaCardModel(id = "a3", title = "Shared album"),
                assetCount = 61,
                shared = true,
                ownerName = "Sasha",
            ),
            AlbumGridItem(
                card = MediaCardModel(id = "a4", title = "Studio sessions"),
                assetCount = 28,
            ),
        ),
        totalCount = 4,
        ownedCount = 3,
        sharedCount = 1,
        filter = AlbumFilter.ALL,
        sortOrder = AlbumsOrder.LAST_UPDATED,
        selectionType = selectionType,
        selectedCount = if (selectionType != null) 1 else 0,
        isLoading = false,
    )

    @Test
    fun browseAlbumsRendersGridDispatchesActionsAndMatchesBaseline() {
        val actions = mutableListOf<AlbumsAction>()
        val opened = mutableListOf<Pair<String, String>>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.ALBUMS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    AlbumsScreen(
                        state = fixtureState(),
                        onAction = { actions.add(it) },
                        onOpenAlbum = { id, title -> opened.add(id to title) },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("albums_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Portrait photos").assertIsDisplayed()
        composeRule.onNodeWithText("Shared by Sasha · 61 items").assertIsDisplayed()
        composeRule.onNodeWithText("3 items · updated today").assertIsDisplayed()
        composeRule.onNodeWithText("104 items · Jun 2023").assertIsDisplayed()

        composeRule.onNodeWithTag("albums_filter_SHARED").performClick()
        composeRule.onNodeWithTag("albums_sort_chip").performClick()
        composeRule.onNodeWithTag("album_card_a2").performClick()

        assertThat(actions).containsExactly(
            AlbumsAction.SelectFilter(AlbumFilter.SHARED),
            AlbumsAction.CycleSort,
        ).inOrder()
        assertThat(opened).containsExactly("a2" to "Hiking 2023")

        composeRule.onRoot().captureRoboImage(File("src/test/screenshots/bento_albums.png"))
    }

    @Test
    fun dpadNavigationAcrossAlbumRowAndRailRestoresLastFocusedAlbum() {
        lateinit var inputModeManager: InputModeManager
        val eightAlbums = fixtureState().let { base ->
            base.copy(
                items = base.items + (5..8).map { idx ->
                    AlbumGridItem(card = MediaCardModel(id = "a$idx", title = "Album $idx"), assetCount = idx)
                },
                totalCount = 8,
            )
        }
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AppScaffold(
                    destinations = listOf(
                        NavDestination(HOME_OVERVIEW_ID, R.string.home_overview),
                        NavDestination(HomeSection.ALBUMS.name, R.string.albums),
                        NavDestination(HomeSection.SETTINGS.name, R.string.settings),
                    ),
                    selectedId = HomeSection.ALBUMS.name,
                    navPosition = NavPosition.LEFT,
                    onSelect = {},
                ) {
                    AlbumsScreen(
                        state = eightAlbums,
                        onAction = {},
                        onOpenAlbum = { _, _ -> },
                    )
                }
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()

        // Right from rail enters column 0; 3 more Rights reach column 3 (4th album)
        repeat(4) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("album_card_a4").assertIsFocused()

        // Left from column 3 moves to column 2 (3rd album)
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_a3").assertIsFocused()

        // Return to column 0, move down to row 1 (a5), leave to rail, and return to a5
        repeat(2) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("album_card_a1").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_a5").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_item_${HomeSection.ALBUMS.name}").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_a5").assertIsFocused()
    }

    @Test
    fun pickerModeDispatchesToggleSelectionInsteadOfOpeningAlbum() {
        val actions = mutableListOf<AlbumsAction>()
        val opened = mutableListOf<String>()

        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumsScreen(
                    state = fixtureState(selectionType = SelectionType.SET_SCREENSAVER),
                    onAction = { actions.add(it) },
                    onOpenAlbum = { id, _ -> opened.add(id) },
                )
            }
        }

        composeRule.onNodeWithText("Select albums · 1 selected").assertIsDisplayed()
        composeRule.onNodeWithTag("album_card_a2").performClick()

        assertThat(actions).containsExactly(AlbumsAction.ToggleSelection("a2"))
        assertThat(opened).isEmpty()
    }

    @Test
    fun pickerDpadFocusStaysInPlaceAfterSelectingScrolledAlbum() {
        lateinit var inputModeManager: InputModeManager
        val albums = (1..16).map { idx ->
            Album(
                id = "a$idx",
                albumName = "Album $idx",
                albumThumbnailAssetId = "thumb-$idx",
                updatedAt = Date((17 - idx) * 1_000L),
                endDate = Date((17 - idx) * 1_000L),
                assetCount = idx,
                shared = false,
            )
        }
        val prefs = FakeAppPreferences()
        val viewModel = AlbumsViewModel(
            repository = object : AlbumRepository {
                override suspend fun loadAlbums() = Either.Right(albums)
                override suspend fun loadAlbum(albumId: String) = Either.Left("unused")
                override suspend fun loadAlbumAssets(
                    albumId: String,
                    albumName: String,
                    page: Int,
                    pageCount: Int,
                    order: PhotosOrder,
                    contentType: ContentType,
                    favoritesOnly: Boolean,
                ) = Either.Right(AlbumAssetPage(emptyList(), false))
                override suspend fun loadRandomAlbumAssets(
                    albumId: String,
                    albumName: String,
                    pageCount: Int,
                    contentType: ContentType,
                ) = Either.Right(emptyList<Asset>())
                override suspend fun loadAllAlbumAssets(
                    albumId: String,
                    albumName: String,
                    contentType: ContentType,
                    favoritesOnly: Boolean,
                ) = Either.Right(emptyList<Asset>())
                override suspend fun loadAlbumMonths(albumId: String, favoritesOnly: Boolean) =
                    Either.Right(emptyList<TimeBucketSummary>())
                override suspend fun loadAlbumMonth(albumId: String, month: String, favoritesOnly: Boolean) =
                    Either.Right(emptyList<TimelineAsset>())
            },
            preferences = prefs,
        )
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            val state by viewModel.uiState.collectAsState()
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumsScreen(
                    state = state,
                    onAction = viewModel::onAction,
                    onOpenAlbum = { _, _ -> },
                )
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("album_card_a1")
            .performSemanticsAction(SemanticsActions.RequestFocus)
        composeRule.onNodeWithTag("album_card_a1").assertIsFocused()

        // Navigate down two rows to a9 (row 2, col 0) and select it with D-pad Center.
        repeat(2) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("album_card_a9").assertIsFocused()

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()

        assertThat(prefs.get(SCREENSAVER_ALBUMS)).containsExactly("a9")
        composeRule.onNodeWithTag("album_card_a9").assertIsFocused()

        // Pressing Down continues smoothly to the next row (a13) instead of jumping to item 0.
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_a13").assertIsFocused()
    }

    @Test
    fun returningFromAnAlbumPutsFocusBackOnIt() {
        val opened = mutableListOf<String>()
        val restoration = showScrolledGrid(onOpenAlbum = opened::add)

        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.waitForIdle()
        assertThat(opened).containsExactly("a13")

        // Opening an album destroys the grid's view; pressing Back creates it again from saved state.
        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag("album_card_a13").assertIsFocused()
        composeRule.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_a14").assertIsFocused()
    }

    @Test
    fun recreatingTheGridWithoutOpeningAnAlbumDoesNotTakeFocus() {
        val restoration = showScrolledGrid(onOpenAlbum = {})

        restoration.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag("album_card_a13").assertIsNotFocused()
    }

    /** Four rows of albums with focus on "a13", the first album of the last row. */
    private fun showScrolledGrid(onOpenAlbum: (String) -> Unit): StateRestorationTester {
        lateinit var inputModeManager: InputModeManager
        val albums = (1..16).map { idx ->
            AlbumGridItem(card = MediaCardModel(id = "a$idx", title = "Album $idx"), assetCount = idx)
        }
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve(ThemeId.BENTO, AccentPreset.INDIGO)) {
                AlbumsScreen(
                    state = fixtureState().copy(items = albums, totalCount = albums.size),
                    onAction = {},
                    onOpenAlbum = { id, _ -> onOpenAlbum(id) },
                )
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        composeRule.onNodeWithTag("album_card_a1").performSemanticsAction(SemanticsActions.RequestFocus)
        repeat(3) {
            composeRule.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("album_card_a13").assertIsFocused()
        return restoration
    }
}
