package nl.giejay.android.tv.immich.home

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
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
import nl.giejay.android.tv.immich.shared.prefs.API_KEY
import nl.giejay.android.tv.immich.shared.prefs.API_KEY_ID
import nl.giejay.android.tv.immich.shared.prefs.APP_THEME
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.NAV_POSITION
import nl.giejay.android.tv.immich.shared.prefs.NavPosition
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_INTERVAL
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_TYPE
import nl.giejay.android.tv.immich.shared.prefs.SHOW_HOME_OVERVIEW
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
        private val stream: Flow<Either<String, HomeSnapshot>>? = null,
    ) : HomeRepository {
        val requestedSectionSets = mutableListOf<Set<HomeSection>>()
        val loadCount: Int get() = requestedSectionSets.size

        override fun loadHomeSnapshot(visibleSections: Set<HomeSection>): Flow<Either<String, HomeSnapshot>> {
            requestedSectionSets += visibleSections
            return stream ?: flow { emit(nextResult) }
        }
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
    fun clearsStoredKeyAndFlagsSessionRevokedOnUnauthorizedError() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to "https://photos.example.com",
                API_KEY.key() to "revoked-secret",
                API_KEY_ID.key() to "revoked-key-id",
            ),
        )
        val repo = FakeHomeRepository(
            Either.Left("Invalid status (401) returned by Immich Server: Invalid API key"),
        )
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.sessionRevoked).isTrue()
        assertThat(prefs.get(API_KEY)).isEmpty()
        assertThat(prefs.get(API_KEY_ID)).isEmpty()
        // Host is kept so manual re-entry stays prefilled.
        assertThat(prefs.get(HOST_NAME)).isEqualTo("https://photos.example.com")
    }

    @Test
    fun keepsStoredKeyOnNonUnauthorizedError() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                API_KEY.key() to "still-valid-secret",
                API_KEY_ID.key() to "still-valid-key-id",
            ),
        )
        val repo = FakeHomeRepository(Either.Left("Server unreachable"))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.sessionRevoked).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Server unreachable")
        assertThat(prefs.get(API_KEY)).isEqualTo("still-valid-secret")
        assertThat(prefs.get(API_KEY_ID)).isEqualTo("still-valid-key-id")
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

    @Test
    fun passesOnlyVisibleSectionsToRepositoryAndReloadsWhenSectionUnhidden() = runTest {
        val prefs = FakeAppPreferences()
        val store = createStore(prefs)
        store.save(
            HomeLayoutDefaults.defaultLayout().map { entry ->
                if (entry.section == HomeSection.SEASONAL || entry.section == HomeSection.FOLDERS) {
                    entry.copy(visible = false)
                } else {
                    entry
                }
            },
        )
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, store)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(repo.requestedSectionSets).hasSize(1)
        assertThat(repo.requestedSectionSets.first()).doesNotContain(HomeSection.SEASONAL)
        assertThat(repo.requestedSectionSets.first()).doesNotContain(HomeSection.FOLDERS)

        store.save(
            HomeLayoutDefaults.defaultLayout().map { entry ->
                if (entry.section == HomeSection.SEASONAL) entry.copy(visible = false) else entry
            },
        )

        assertThat(repo.requestedSectionSets).hasSize(2)
        assertThat(repo.requestedSectionSets.last()).contains(HomeSection.FOLDERS)
        assertThat(repo.requestedSectionSets.last()).doesNotContain(HomeSection.SEASONAL)
    }

    @Test
    fun includesAlbumsWhenAlbumsSectionHiddenButScreensaverUsesAlbums() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                SCREENSAVER_TYPE.key() to ScreenSaverType.ALBUMS,
                SCREENSAVER_ALBUMS.key() to setOf("album-1"),
            ),
        )
        val store = createStore(prefs)
        store.save(
            HomeLayoutDefaults.defaultLayout().map { entry ->
                if (entry.section == HomeSection.ALBUMS) entry.copy(visible = false) else entry
            },
        )
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, store)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(repo.requestedSectionSets.first()).contains(HomeSection.ALBUMS)
    }

    @Test
    fun updatesStateProgressivelyAcrossCoreAndDeferredEmissions() = runTest {
        val prefs = FakeAppPreferences()
        val stream = MutableSharedFlow<Either<String, HomeSnapshot>>(replay = 0)
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()), stream = stream)
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.isLoading).isTrue()

        val core = sampleSnapshot().copy(seasonalAssets = emptyList(), folderPaths = emptyList())
        stream.emit(Either.Right(core))

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(
            viewModel.uiState.value.sections.first { it.sectionId == HomeSection.FOLDERS.name }.subtitle,
        ).isNull()
        assertThat(viewModel.uiState.value.sections.first { it.sectionId == HomeSection.SEASONAL.name }.cards).isEmpty()

        stream.emit(Either.Right(sampleSnapshot()))

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.sections.first { it.sectionId == HomeSection.FOLDERS.name }.subtitle)
            .contains("/library/2025")
        assertThat(state.sections.first { it.sectionId == HomeSection.SEASONAL.name }.cards).hasSize(1)
    }

    @Test
    fun defaultsToTimelineAndSkipsHomeSnapshotWhenHomeOverviewDisabled() = runTest {
        val prefs = FakeAppPreferences(mapOf(SHOW_HOME_OVERVIEW.key() to false))
        val repo = FakeHomeRepository(Either.Right(sampleSnapshot()))
        val viewModel = HomeViewModel(repo, prefs, createStore(prefs))

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val state = viewModel.uiState.value
        assertThat(state.destinations.map { it.id }).doesNotContain(HOME_OVERVIEW_ID)
        assertThat(state.selectedDestinationId).isEqualTo(HomeSection.TIMELINE.name)
        assertThat(state.isLoading).isFalse()
        assertThat(repo.loadCount).isEqualTo(0)

        // Re-enabling Home brings it back in navigation and triggers the initial Home fetch once.
        prefs.save(SHOW_HOME_OVERVIEW, true)

        assertThat(viewModel.uiState.value.destinations.first().id).isEqualTo(HOME_OVERVIEW_ID)
        assertThat(repo.loadCount).isEqualTo(1)
    }

    @Test
    fun respectsLayoutOrderAndFallbacksWhenHomeOverviewDisabled() = runTest {
        val prefs = FakeAppPreferences(mapOf(SHOW_HOME_OVERVIEW.key() to false))
        val store = createStore(prefs)
        val albumsFirst = HomeLayoutDefaults.defaultLayout().sortedBy {
            when (it.section) {
                HomeSection.ALBUMS -> 0
                HomeSection.SEARCH -> 1
                else -> 2
            }
        }
        store.save(albumsFirst)
        val viewModel = HomeViewModel(FakeHomeRepository(Either.Right(sampleSnapshot())), prefs, store)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.selectedDestinationId).isEqualTo(HomeSection.ALBUMS.name)

        // Hiding all browsing sections except Search falls back to Search.
        store.save(
            HomeLayoutDefaults.defaultLayout().map {
                val keep = it.section == HomeSection.SEARCH || !it.section.canHide
                it.copy(visible = keep)
            },
        )
        assertThat(viewModel.uiState.value.selectedDestinationId).isEqualTo(HomeSection.SEARCH.name)

        // Hiding every hideable section falls back to Settings.
        store.save(HomeLayoutDefaults.defaultLayout().map { it.copy(visible = !it.section.canHide) })
        assertThat(viewModel.uiState.value.selectedDestinationId).isEqualTo(HomeSection.SETTINGS.name)
    }
}
