package nl.giejay.android.tv.immich.home

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.Memory
import nl.giejay.android.tv.immich.api.model.MemoryData
import nl.giejay.android.tv.immich.api.model.Person
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.screensaver.ScreenSaverType
import nl.giejay.android.tv.immich.shared.prefs.ACCENT_COLOR
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import nl.giejay.android.tv.immich.ui.theme.AccentPreset
import nl.giejay.android.tv.immich.ui.theme.ThemeId
import org.junit.Rule
import org.junit.Test
import java.util.Date
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakeHomeRepository(
        var nextResult: Either<String, HomeSnapshot>,
    ) : HomeRepository {
        override suspend fun loadHomeSnapshot(): Either<String, HomeSnapshot> = nextResult
    }

    private fun createStore(prefs: FakeAppPreferences): HomeLayoutStore =
        HomeLayoutStore(preferences = prefs, titleFor = { it.name })

    private fun sampleSnapshot(): HomeSnapshot {
        val asset = Asset(id = "asset-1", type = "IMAGE", originalFileName = "sunset.jpg")
        val memory = Memory(
            id = "mem-1",
            type = "on_this_day",
            memoryAt = Date(0),
            data = MemoryData(year = 2022),
            assets = listOf(asset),
        )
        val album = Album(
            albumName = "Alps Trip",
            id = "album-1",
            albumThumbnailAssetId = "asset-1",
            updatedAt = Date(0),
            assetCount = 12,
        )
        val person = Person(name = "Alex", id = UUID.fromString("00000000-0000-0000-0000-000000000001"))
        return HomeSnapshot(
            memories = listOf(memory),
            albums = listOf(album),
            people = listOf(person),
            recentAssets = listOf(asset),
            randomAssets = listOf(Asset(id = "random-1", type = "IMAGE", originalFileName = "rand.jpg")),
            seasonalAssets = listOf(Asset(id = "seasonal-1", type = "IMAGE", originalFileName = "season.jpg")),
            folderPaths = listOf("/library/2025", "/library/2024"),
        )
    }

    @Test
    fun loadsHomeSnapshotAndBuildsSectionsForVisibleLayout() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.errorMessage).isNull()
        val albums = state.sections.first { it.sectionId == HomeSection.ALBUMS.name }
        assertThat(albums.cards.map { it.title }).containsExactly("Alps Trip")
        assertThat(albums.cards.first().thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/asset-1/thumbnail?size=thumbnail&edited=false")
        val people = state.sections.first { it.sectionId == HomeSection.PEOPLE.name }
        assertThat(people.people.map { it.name }).containsExactly("Alex")
    }

    @Test
    fun reactsToThemeAccentAndNavPositionPreferenceChanges() = runTest {
        val prefs = FakeAppPreferences()
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        prefs.save(APP_THEME, ThemeId.AMBIENT)
        prefs.save(ACCENT_COLOR, AccentPreset.EMERALD)
        prefs.save(NAV_POSITION, NavPosition.RIGHT)

        val state = viewModel.uiState.value
        assertThat(state.themeId).isEqualTo(ThemeId.AMBIENT)
        assertThat(state.accent).isEqualTo(AccentPreset.EMERALD)
        assertThat(state.navPosition).isEqualTo(NavPosition.RIGHT)
    }

    @Test
    fun surfacesErrorWhenRepositoryFailsAndRecoversOnRefresh() = runTest {
        val prefs = FakeAppPreferences()
        val repo = FakeHomeRepository(Either.Left("Server unreachable"))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Server unreachable")

        repo.nextResult = Either.Right(sampleSnapshot())
        viewModel.refresh()

        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.recentAssets()).hasSize(1)
    }

    @Test
    fun hidesSectionsDisabledInHomeLayoutAndResetsSelectedDestination() = runTest {
        val prefs = FakeAppPreferences()
        val store = createStore(prefs)
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, store)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.selectDestination(HomeSection.RANDOM.name)
        assertThat(viewModel.uiState.value.selectedDestinationId).isEqualTo(HomeSection.RANDOM.name)

        store.save(
            HomeLayoutDefaults.defaultLayout().map {
                if (it.section == HomeSection.RANDOM) it.copy(visible = false) else it
            },
        )

        val state = viewModel.uiState.value
        assertThat(state.destinations.map { it.id }).doesNotContain(HomeSection.RANDOM.name)
        assertThat(state.destinations.map { it.id }).contains(HomeSection.SETTINGS.name)
        assertThat(state.selectedDestinationId).isEqualTo(HOME_OVERVIEW_ID)
    }

    @Test
    fun usesDedicatedRandomAndSeasonalBackdropsAndRespectsLoadEditedPref() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to "https://photos.example.com",
                SLIDER_LOAD_EDITED_PHOTO.key() to true,
            ),
        )
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val state = viewModel.uiState.value
        val random = state.sections.first { it.sectionId == HomeSection.RANDOM.name }
        val seasonal = state.sections.first { it.sectionId == HomeSection.SEASONAL.name }
        assertThat(random.cards.single().thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/random-1/thumbnail?size=thumbnail&edited=true")
        assertThat(seasonal.cards.single().thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/seasonal-1/thumbnail?size=thumbnail&edited=true")
    }

    @Test
    fun reactsToScreensaverIntervalAndLoadEditedPrefChanges() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        prefs.save(SCREENSAVER_INTERVAL, 15)
        prefs.save(SLIDER_LOAD_EDITED_PHOTO, true)

        val state = viewModel.uiState.value
        val settings = state.sections.first { it.sectionId == HomeSection.SETTINGS.name }
        val albums = state.sections.first { it.sectionId == HomeSection.ALBUMS.name }
        assertThat(settings.subtitle).isEqualTo("15")
        assertThat(albums.cards.first().thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/asset-1/thumbnail?size=thumbnail&edited=true")
    }

    @Test
    fun reactsToScreensaverTypeAndAlbumsPrefChangesForSettingsBackdrop() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val snapshot = sampleSnapshot().copy(
            albums = listOf(
                Album(
                    albumName = "Alps Trip",
                    id = "album-1",
                    albumThumbnailAssetId = "asset-1",
                    updatedAt = Date(0),
                    assetCount = 12,
                ),
                Album(
                    albumName = "Beach",
                    id = "album-2",
                    albumThumbnailAssetId = "album-2-cover",
                    updatedAt = Date(0),
                    assetCount = 5,
                ),
            ),
        )
        val repo = FakeHomeRepository(Either.Right(snapshot))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        prefs.save(SCREENSAVER_TYPE, ScreenSaverType.ALBUMS)
        prefs.save(SCREENSAVER_ALBUMS, setOf("album-2"))

        val settings = viewModel.uiState.value.sections.first { it.sectionId == HomeSection.SETTINGS.name }
        assertThat(settings.backdropUrl)
            .isEqualTo("https://photos.example.com/api/assets/album-2-cover/thumbnail?size=thumbnail&edited=false")
    }
}
