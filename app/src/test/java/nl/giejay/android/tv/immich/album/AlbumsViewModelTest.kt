package nl.giejay.android.tv.immich.album

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.AlbumOwner
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.api.model.TimeBucketSummary
import nl.giejay.android.tv.immich.api.model.TimelineAsset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ALBUMS_SORTING
import nl.giejay.android.tv.immich.shared.prefs.AlbumsOrder
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import nl.giejay.android.tv.immich.shared.prefs.SLIDER_LOAD_EDITED_PHOTO
import org.junit.Rule
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakeAlbumRepository(
        var nextResult: Either<String, List<Album>>,
    ) : AlbumRepository {
        override suspend fun loadAlbums(): Either<String, List<Album>> = nextResult
        override suspend fun loadAlbum(albumId: String): Either<String, Album> = Either.Left("unused")
        override suspend fun loadAlbumAssets(
            albumId: String,
            albumName: String,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, AlbumAssetPage> = Either.Right(AlbumAssetPage(emptyList(), false))
        override suspend fun loadRandomAlbumAssets(
            albumId: String,
            albumName: String,
            pageCount: Int,
            contentType: ContentType,
        ): Either<String, List<Asset>> = Either.Right(emptyList())
        override suspend fun loadAllAlbumAssets(
            albumId: String,
            albumName: String,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, List<Asset>> = Either.Right(emptyList())
        override suspend fun loadAlbumMonths(
            albumId: String,
            favoritesOnly: Boolean,
        ): Either<String, List<TimeBucketSummary>> = Either.Right(emptyList())
        override suspend fun loadAlbumMonth(
            albumId: String,
            month: String,
            favoritesOnly: Boolean,
        ): Either<String, List<TimelineAsset>> = Either.Right(emptyList())
    }

    private fun sampleAlbums(): List<Album> = listOf(
        Album(
            id = "a1",
            albumName = "Zebra Safari",
            albumThumbnailAssetId = "thumb-1",
            updatedAt = Date(1_000),
            endDate = Date(1_000),
            assetCount = 10,
            shared = false,
        ),
        Album(
            id = "a2",
            albumName = "Alps Trip",
            albumThumbnailAssetId = "thumb-2",
            updatedAt = Date(3_000),
            endDate = Date(3_000),
            assetCount = 50,
            shared = true,
            owner = AlbumOwner(id = "u2", name = "Sasha"),
        ),
        Album(
            id = "a3",
            albumName = "City Walk",
            albumThumbnailAssetId = "thumb-3",
            updatedAt = Date(2_000),
            endDate = Date(2_000),
            assetCount = 25,
            shared = false,
        ),
    )

    @Test
    fun loadsAlbumsAppliesSortAndFilterAndBuildsThumbnailUrls() = runTest {
        val prefs = FakeAppPreferences(
            mapOf(
                HOST_NAME.key() to "https://photos.example.com",
                SLIDER_LOAD_EDITED_PHOTO.key() to true,
            ),
        )
        val repo = FakeAlbumRepository(Either.Right(sampleAlbums()))
        val viewModel = AlbumsViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val initial = viewModel.uiState.value
        assertThat(initial.isLoading).isFalse()
        assertThat(initial.totalCount).isEqualTo(3)
        assertThat(initial.ownedCount).isEqualTo(2)
        assertThat(initial.sharedCount).isEqualTo(1)
        // Default sort is LAST_UPDATED (endDate descending): a2 (3000), a3 (2000), a1 (1000)
        assertThat(initial.items.map { it.card.id }).containsExactly("a2", "a3", "a1").inOrder()
        assertThat(initial.items.first().card.thumbnailUrl)
            .isEqualTo("https://photos.example.com/api/assets/thumb-2/thumbnail?size=thumbnail&edited=true")
        assertThat(initial.items.first().ownerName).isEqualTo("Sasha")

        viewModel.onAction(AlbumsAction.SelectFilter(AlbumFilter.SHARED))
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a2")

        viewModel.onAction(AlbumsAction.SelectFilter(AlbumFilter.OWNED))
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a3", "a1").inOrder()

        viewModel.onAction(AlbumsAction.SelectSort(AlbumsOrder.ALPHABETICALLY_A_Z))
        assertThat(prefs.get(ALBUMS_SORTING)).isEqualTo(AlbumsOrder.ALPHABETICALLY_A_Z)
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a3", "a1").inOrder()
    }

    @Test
    fun searchFiltersCaseInsensitivelyAndTheDensityToggleSwitchesTheColumnCount() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val repo = FakeAlbumRepository(Either.Right(sampleAlbums()))
        val viewModel = AlbumsViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.gridColumns).isEqualTo(DEFAULT_ALBUM_GRID_COLUMNS)

        viewModel.onAction(AlbumsAction.SetSearchQuery("ALP"))
        assertThat(viewModel.uiState.value.items.map { it.card.title }).containsExactly("Alps Trip")

        viewModel.onAction(AlbumsAction.SetSearchQuery(""))
        assertThat(viewModel.uiState.value.items).hasSize(3)

        viewModel.onAction(AlbumsAction.ToggleGridDensity)
        assertThat(viewModel.uiState.value.gridColumns).isEqualTo(DENSE_ALBUM_GRID_COLUMNS)

        viewModel.onAction(AlbumsAction.ToggleGridDensity)
        assertThat(viewModel.uiState.value.gridColumns).isEqualTo(DEFAULT_ALBUM_GRID_COLUMNS)
    }

    @Test
    fun pickerModeSortsSelectedAlbumsFirstAndPersistsToggle() = runTest {
        val prefs = FakeAppPreferences(mapOf(SCREENSAVER_ALBUMS.key() to setOf("a1")))
        val repo = FakeAlbumRepository(Either.Right(sampleAlbums()))
        val viewModel = AlbumsViewModel(repo, prefs)
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.selectedCount).isEqualTo(1)
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(viewModel.uiState.value.items.first().card.selected).isTrue()

        // Toggling an album updates its selected flag and count without reshuffling the grid.
        val added = viewModel.toggleSelection("a3")
        assertThat(added).isTrue()
        assertThat(prefs.get(SCREENSAVER_ALBUMS)).containsExactly("a1", "a3")
        assertThat(viewModel.uiState.value.selectedCount).isEqualTo(2)
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(viewModel.uiState.value.items.last().card.selected).isTrue()

        val removed = viewModel.toggleSelection("a1")
        assertThat(removed).isFalse()
        assertThat(prefs.get(SCREENSAVER_ALBUMS)).containsExactly("a3")
        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(viewModel.uiState.value.items.first().card.selected).isFalse()
    }

    @Test
    fun repeatedConfigureSelectionKeepsThePickerOrderFrozen() = runTest {
        val prefs = FakeAppPreferences(mapOf(SCREENSAVER_ALBUMS.key() to setOf("a1")))
        val repo = FakeAlbumRepository(Either.Right(sampleAlbums()))
        val viewModel = AlbumsViewModel(repo, prefs)
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        viewModel.toggleSelection("a3")
        viewModel.configureSelection(SelectionType.SET_SCREENSAVER)

        assertThat(viewModel.uiState.value.items.map { it.card.id }).containsExactly("a1", "a2", "a3").inOrder()
        assertThat(viewModel.uiState.value.items.last().card.selected).isTrue()
    }

    @Test
    fun surfacesErrorAndRecoversOnRefresh() = runTest {
        val prefs = FakeAppPreferences()
        val repo = FakeAlbumRepository(Either.Left("Network error"))
        val viewModel = AlbumsViewModel(repo, prefs)

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        assertThat(viewModel.uiState.value.errorMessage).isEqualTo("Network error")

        repo.nextResult = Either.Right(sampleAlbums())
        viewModel.onAction(AlbumsAction.Refresh)

        assertThat(viewModel.uiState.value.errorMessage).isNull()
        assertThat(viewModel.uiState.value.totalCount).isEqualTo(3)
    }
}
