package nl.giejay.android.tv.immich.search

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.MapMarker
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.shared.prefs.PreferenceManager
import nl.giejay.android.tv.immich.ui.theme.ImmichTvTheme
import nl.giejay.android.tv.immich.ui.theme.ThemeRegistry
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h540dp-xhdpi")
class PhotoSearchScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** Result tiles and avatars build their thumbnail URLs from the stored server address. */
    @Before
    fun setUp() {
        PreferenceManager.init(ApplicationProvider.getApplicationContext<Context>())
    }

    @Test
    fun selectsSearchModeFromTheQueryFieldMenu() {
        var state by mutableStateOf(PhotoSearchUiState())
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }

        composeRule.onNodeWithTag("photo_search_in").performClick()
        composeRule.onNodeWithTag("photo_search_mode_OCR").performClick()
        composeRule.onNodeWithText("Text in photo").assertIsDisplayed()
        assertThat(state.filters.mode).isEqualTo(PhotoSearchMode.OCR)
    }

    @Test
    fun focusedQueryAsksForOkUntilTypingStarts() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(PhotoSearchUiState(), {}, {}, {}, {}, {})
            }
        }
        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        val hint = composeRule.onNodeWithTag("photo_search_type_hint")
        hint.assertDoesNotExist()

        val field = composeRule.onNodeWithTag("photo_search_query")
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        hint.assertIsDisplayed()

        field.performKeyInput { pressKey(Key.DirectionCenter) }
        hint.assertDoesNotExist()
        composeRule.onNodeWithText("Searches as you type").assertIsDisplayed()

        field.performKeyInput { pressKey(Key.DirectionDown) }
        hint.assertDoesNotExist()
    }

    @Test
    fun focusingTheQueryDoesNotEnableEditingUntilCenterIsPressed() {
        lateinit var inputModeManager: InputModeManager
        composeRule.setContent {
            inputModeManager = LocalInputModeManager.current
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(PhotoSearchUiState(), {}, {}, {}, {}, {})
            }
        }

        composeRule.runOnIdle { inputModeManager.requestInputMode(InputMode.Keyboard) }
        val field = composeRule.onNodeWithTag("photo_search_query")
        field.performSemanticsAction(SemanticsActions.RequestFocus)
        field.assertIsFocused()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)

        field.performKeyInput { pressKey(Key.DirectionCenter) }
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(1)

        field.performKeyInput { pressKey(Key.DirectionDown) }
        field.assertIsNotFocused()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
    }

    @Test
    fun selectsPeopleFromAvatarsAndShowsTheirNamesOnTheFilterChip() {
        val alex = Person("Alex", UUID.fromString("93cb653f-cd39-4e8d-b480-4c5740db443a"))
        val sam = Person("Sam", UUID.fromString("c805b7a4-d261-4cb7-80e9-dd23e4ef1088"))
        var state by mutableStateOf(PhotoSearchUiState(people = listOf(alex, sam)))
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }

        composeRule.onNodeWithTag("photo_search_filter_PEOPLE").performClick()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        composeRule.onNodeWithTag("photo_search_person_${alex.id}").performClick()
        composeRule.onNodeWithTag("photo_search_person_${sam.id}").performClick()
        composeRule.onNodeWithText("People · Alex, Sam").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_search_person_${alex.id}").performClick()
        composeRule.onNodeWithTag("photo_search_sheet_show").performClick()
        composeRule.onNodeWithText("People · Sam").assertIsDisplayed()
        assertThat(state.filters.people).containsExactly(sam.id)
    }

    private fun setScreen(initial: PhotoSearchUiState): () -> PhotoSearchUiState {
        var state by mutableStateOf(initial)
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    state = state,
                    onEdit = { update -> state = state.copy(filters = update(state.filters)) },
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                )
            }
        }
        return { state }
    }

    @Test
    fun suggestionStartsASmartSearchForThatPhrase() {
        val state = setScreen(PhotoSearchUiState(filters = PhotoSearchFilters(mode = PhotoSearchMode.FILE_NAME)))

        composeRule.onNodeWithTag("photo_search_suggestions").assertIsDisplayed()
        composeRule.onNodeWithText("red car").performClick()

        assertThat(state().filters.text).isEqualTo("red car")
        assertThat(state().filters.mode).isEqualTo(PhotoSearchMode.CONTEXT)
    }

    @Test
    fun summarisesResultsWithQueryAndActiveFilters() {
        val sam = Person("Sam", UUID.fromString("c805b7a4-d261-4cb7-80e9-dd23e4ef1088"))
        setScreen(
            PhotoSearchUiState(
                filters = PhotoSearchFilters(
                    text = "cake",
                    people = setOf(sam.id),
                    from = "2024-01-01",
                    to = "2024-12-31",
                ),
                people = listOf(sam),
                assets = listOf(Asset(id = "a", type = "IMAGE"), Asset(id = "b", type = "VIDEO")),
                nextPage = 2,
                searched = true,
            ),
        )

        composeRule.onNodeWithTag("photo_search_summary").assertTextEquals("2+ results for “cake” · Sam · 2024")
        composeRule.onNodeWithText("Date · 2024").assertIsDisplayed()
        composeRule.onNodeWithTag("photo_search_clear_filters").assertIsDisplayed()
    }

    @Test
    fun picksAYearThenNarrowsItToAMonthInTheDateSheet() {
        val state = setScreen(PhotoSearchUiState())

        composeRule.onNodeWithTag("photo_search_filter_DATE").performClick()
        composeRule.onNodeWithTag("photo_search_year_2024").performClick()
        assertThat(state().filters.from to state().filters.to).isEqualTo("2024-01-01" to "2024-12-31")

        composeRule.onNodeWithTag("photo_search_month_6").performClick()
        assertThat(state().filters.from to state().filters.to).isEqualTo("2024-06-01" to "2024-06-30")
    }

    @Test
    fun picksACityCardAndShowsItOnThePlacesChip() {
        val places = searchPlaces(
            listOf(
                MapMarker("g1", "Gdynia", "Pomerania", "Poland"),
                MapMarker("a1", "Amsterdam", "North Holland", "Netherlands"),
            ),
            Random(1),
        )
        val state = setScreen(PhotoSearchUiState(places = places))

        composeRule.onNodeWithTag("photo_search_filter_PLACES").performClick()
        composeRule.onNodeWithTag("photo_search_country_Poland").performClick()
        composeRule.onNodeWithTag("photo_search_place_Amsterdam").assertDoesNotExist()
        composeRule.onNodeWithTag("photo_search_place_Gdynia").performClick()

        assertThat(state().filters.city).isEqualTo("Gdynia")
        assertThat(state().filters.state).isEqualTo("Pomerania")
        composeRule.onNodeWithTag("photo_search_sheet_show").performClick()
        composeRule.onNodeWithText("Places · Gdynia").assertIsDisplayed()
    }

    @Test
    fun asksForPlacesOnlyWhenThePlacesSheetOpens() {
        var requests = 0
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(
                    PhotoSearchUiState(),
                    onEdit = {},
                    onClearFilters = {},
                    onMore = {},
                    onAsset = {},
                    onPlacesOpened = { requests++ },
                )
            }
        }
        composeRule.onNodeWithTag("photo_search_filter_PEOPLE").performClick()
        composeRule.runOnIdle { assertThat(requests).isEqualTo(0) }

        composeRule.onNodeWithTag("photo_search_sheet_show").performClick()
        composeRule.onNodeWithTag("photo_search_filter_PLACES").performClick()
        composeRule.runOnIdle { assertThat(requests).isEqualTo(1) }
        composeRule.onNodeWithText("Loading places…").assertIsDisplayed()
    }

    @Test
    fun saysSoWhenNoPhotoHasALocation() {
        setScreen(PhotoSearchUiState(places = SearchPlaces()))

        composeRule.onNodeWithTag("photo_search_filter_PLACES").performClick()

        composeRule.onNodeWithText("None of your photos have a location yet.").assertIsDisplayed()
    }

    @Test
    fun sheetClearOnlyResetsItsOwnFilter() {
        val sam = Person("Sam", UUID.fromString("c805b7a4-d261-4cb7-80e9-dd23e4ef1088"))
        val state = setScreen(
            PhotoSearchUiState(
                filters = PhotoSearchFilters(people = setOf(sam.id), media = SearchMedia.VIDEO),
                people = listOf(sam),
            ),
        )

        composeRule.onNodeWithTag("photo_search_filter_PEOPLE").performClick()
        composeRule.onNodeWithTag("photo_search_sheet_clear").performClick()

        assertThat(state().filters.people).isEmpty()
        assertThat(state().filters.media).isEqualTo(SearchMedia.VIDEO)
    }

    @Test
    fun keepsLoadingPagesWhileTheLoadedResultsStillFitOnScreen() {
        var loads = 0
        var state by mutableStateOf(
            PhotoSearchUiState(assets = listOf(Asset(id = "a", type = "IMAGE")), nextPage = 2, searched = true),
        )
        composeRule.setContent {
            ImmichTvTheme(theme = ThemeRegistry.resolve()) {
                PhotoSearchScreen(state, onEdit = {}, onClearFilters = {}, onMore = { loads++ }, onAsset = {})
            }
        }
        composeRule.runOnIdle { assertThat(loads).isEqualTo(1) }

        state = state.copy(assets = state.assets + Asset(id = "b", type = "IMAGE"), nextPage = 3)
        composeRule.runOnIdle { assertThat(loads).isEqualTo(2) }

        state = state.copy(assets = state.assets + Asset(id = "c", type = "IMAGE"), nextPage = null)
        composeRule.runOnIdle { assertThat(loads).isEqualTo(2) }
    }
}
