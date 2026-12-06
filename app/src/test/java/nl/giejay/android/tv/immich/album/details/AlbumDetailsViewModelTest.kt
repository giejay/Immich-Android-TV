package nl.giejay.android.tv.immich.album.details

import arrow.core.Either
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import nl.giejay.android.tv.immich.album.AlbumAssetPage
import nl.giejay.android.tv.immich.album.AlbumRepository
import nl.giejay.android.tv.immich.api.model.Album
import nl.giejay.android.tv.immich.api.model.Asset
import nl.giejay.android.tv.immich.coroutines.CoroutinesTestRule
import nl.giejay.android.tv.immich.shared.prefs.ContentType
import nl.giejay.android.tv.immich.shared.prefs.FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.FakeAppPreferences
import nl.giejay.android.tv.immich.shared.prefs.HOST_NAME
import nl.giejay.android.tv.immich.shared.prefs.PHOTOS_SORTING_FOR_SPECIFIC_ALBUM
import nl.giejay.android.tv.immich.shared.prefs.PhotosOrder
import nl.giejay.android.tv.immich.shared.prefs.SCREENSAVER_ALBUMS
import org.junit.Rule
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumDetailsViewModelTest {

    @get:Rule
    val coroutinesRule = CoroutinesTestRule()

    private class FakeAlbumRepository(
        var album: Album,
        var pages: Map<Int, AlbumAssetPage>,
        var randomAssets: List<Asset> = emptyList(),
    ) : AlbumRepository {
        val loadedOrders = mutableListOf<PhotosOrder>()
        val loadedTypes = mutableListOf<ContentType>()
        val loadedFavorites = mutableListOf<Boolean>()

        override suspend fun loadAlbums(): Either<String, List<Album>> = Either.Right(listOf(album))
        override suspend fun loadAlbum(albumId: String): Either<String, Album> = Either.Right(album)
        override suspend fun loadAlbumAssets(
            albumId: String,
            albumName: String,
            page: Int,
            pageCount: Int,
            order: PhotosOrder,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, AlbumAssetPage> {
            loadedOrders += order
            loadedTypes += contentType
            loadedFavorites += favoritesOnly
            return Either.Right(pages[page] ?: AlbumAssetPage(emptyList(), false))
        }

        override suspend fun loadRandomAlbumAssets(
            albumId: String,
            albumName: String,
            pageCount: Int,
            contentType: ContentType,
        ): Either<String, List<Asset>> = Either.Right(randomAssets)

        override suspend fun loadAllAlbumAssets(
            albumId: String,
            albumName: String,
            contentType: ContentType,
            favoritesOnly: Boolean,
        ): Either<String, List<Asset>> = Either.Right(randomAssets)
    }

    private fun sampleAlbum(): Album = Album(
        id = "alb-1",
        albumName = "Hiking 2023",
        albumThumbnailAssetId = "a1",
        updatedAt = Date(1000),
        assetCount = 3,
    )

    @Test
    fun loadsAlbumAssetsPaginatesAndTogglesPerAlbumPrefsAndScreensaver() = runTest {
        val prefs = FakeAppPreferences(mapOf(HOST_NAME.key() to "https://photos.example.com"))
        val page1 = AlbumAssetPage(
            assets = listOf(
                Asset(id = "a1", type = "IMAGE", fileCreatedAt = Date(1_000_000)),
                Asset(id = "a2", type = "VIDEO", fileCreatedAt = Date(1_000_000)),
            ),
            hasMore = true,
        )
        val page2 = AlbumAssetPage(
            assets = listOf(Asset(id = "a3", type = "IMAGE", fileCreatedAt = Date(2_000_000))),
            hasMore = false,
        )
        val repo = FakeAlbumRepository(sampleAlbum(), mapOf(1 to page1, 2 to page2))
        val viewModel = AlbumDetailsViewModel(repo, prefs)
        viewModel.initialize("alb-1", "Hiking 2023")

        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect() }

        val initial = viewModel.uiState.value
        assertThat(initial.isLoading).isFalse()
        assertThat(initial.photoCount).isEqualTo(1)
        assertThat(initial.videoCount).isEqualTo(1)
        assertThat(initial.hasMore).isTrue()
        assertThat(initial.isScreensaverAlbum).isFalse()

        viewModel.onAction(AlbumDetailsAction.LoadMore)
        assertThat(viewModel.uiState.value.totalLoadedCount).isEqualTo(3)
        assertThat(viewModel.uiState.value.hasMore).isFalse()

        viewModel.onAction(AlbumDetailsAction.ToggleUseAsScreensaver)
        assertThat(viewModel.uiState.value.isScreensaverAlbum).isTrue()
        assertThat(prefs.get(SCREENSAVER_ALBUMS)).containsExactly("alb-1")

        viewModel.onAction(AlbumDetailsAction.CycleContentType)
        assertThat(prefs.get(FILTER_CONTENT_TYPE_FOR_SPECIFIC_ALBUM("alb-1", "Hiking 2023")))
            .isEqualTo(ContentType.IMAGE)

        viewModel.onAction(AlbumDetailsAction.ToggleFavoritesOnly)
        assertThat(prefs.get(FILTER_FAVORITES_ONLY_FOR_SPECIFIC_ALBUM("alb-1"))).isTrue()
        assertThat(repo.loadedFavorites.last()).isTrue()

        viewModel.onAction(AlbumDetailsAction.CycleSort)
        val savedSort = prefs.get(PHOTOS_SORTING_FOR_SPECIFIC_ALBUM("alb-1", "Hiking 2023"))
        assertThat(savedSort).isEqualTo(PhotosOrder.RANDOM)
    }
}
